package com.retailviya.ai;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.retailviya.media.ImageStore;
import com.retailviya.platform.ApiException;
import com.retailviya.platform.SessionService;
import com.retailviya.platform.TenantTx;

/**
 * The API used by a retailer's own AI worker. The worker connects outwards, so the shop computer needs no open
 * port. A token gives access to one business, and only to the photographs of jobs that worker currently holds.
 */
@RestController
@RequestMapping("/api/worker/v1")
class WorkerController {
    static final int MAX_ATTEMPTS = 3;
    static final int LEASE_SECONDS = 300;

    record Worker(UUID id, UUID tenantId) {
    }

    record Claim(@NotNull List<@NotNull String> kinds, @Size(max = 200) String gpu) {
    }

    record Photo(@NotNull Float sharpness, @NotNull Float brightness, @NotNull @Size(max = 10) List<@Size(max = 120) String> issues,
                 @Size(max = 4000) String ocrText, @Size(max = 200) String cutoutWarning,
                 @DecimalMin("0.01") @DecimalMax("10000000") @Digits(integer = 8, fraction = 2) BigDecimal mrp) {
    }

    record Description(@Size(max = 200) String title, @Size(max = 2000) String description, @Size(max = 80) String category) {
    }

    record Result(@Valid Photo photo, @Valid Description description, @Size(max = 80) String model,
                  @Min(0) @Max(86_400_000) int durationMs) {
    }

    record Failure(@NotNull @Size(max = 500) String error) {
    }

    private record Job(UUID id, String kind, UUID productId, UUID imageId, int attempts) {
    }

    private final JdbcClient db;
    private final TenantTx tx;
    private final ImageStore store;

    WorkerController(JdbcClient db, TenantTx tx, ImageStore store) {
        this.db = db;
        this.tx = tx;
        this.store = store;
    }

    @PostMapping("/claim")
    ResponseEntity<Map<String, Object>> claim(@RequestHeader(HttpHeaders.AUTHORIZATION) String auth,
                                              @Valid @RequestBody Claim c) {
        Worker worker = authenticate(auth);
        List<String> kinds = c.kinds().stream().filter(k -> k.equals("PHOTO") || k.equals("DESCRIBE")).distinct().toList();
        db.sql("update ai_worker set last_seen = now(), capabilities = ?, gpu = ? where id = ?")
                .params(Arrays.asList(String.join(",", kinds), c.gpu(), worker.id())).update();
        if (kinds.isEmpty()) {
            return ResponseEntity.noContent().build();
        }
        return tx.run(worker.tenantId(), () -> {
            // A job whose lease ran out belonged to a worker that stopped; give up after repeated attempts.
            db.sql("""
                    update ai_job set status = 'FAILED', error = 'The worker stopped before finishing.', finished_at = now()
                    where status = 'RUNNING' and lease_until < now() and attempts >= ?""").param(MAX_ATTEMPTS).update();
            var job = db.sql("""
                            select id, kind, product_id, image_id, attempts from ai_job
                            where kind = any(string_to_array(?, ','))
                              and ((status = 'QUEUED' and run_after <= now()) or (status = 'RUNNING' and lease_until < now()))
                            order by case kind when 'PHOTO' then 0 else 1 end, created_at
                            limit 1 for update skip locked""")
                    .param(String.join(",", kinds))
                    .query((rs, n) -> new Job(rs.getObject("id", UUID.class), rs.getString("kind"),
                            rs.getObject("product_id", UUID.class), rs.getObject("image_id", UUID.class), rs.getInt("attempts")))
                    .optional().orElse(null);
            if (job == null) {
                return ResponseEntity.noContent().build();
            }
            db.sql("""
                    update ai_job set status = 'RUNNING', attempts = attempts + 1, worker_id = ?, error = null,
                      lease_until = now() + make_interval(secs => ?) where id = ?""")
                    .params(worker.id(), LEASE_SECONDS, job.id()).update();
            var out = new LinkedHashMap<String, Object>();
            out.put("id", job.id());
            out.put("kind", job.kind());
            out.put("leaseSeconds", LEASE_SECONDS);
            out.put("imageIds", job.imageId() != null ? List.of(job.imageId())
                    : db.sql("select id from product_image where product_id = ? order by created_at limit 3")
                    .param(job.productId()).query(UUID.class).list());
            if (job.kind().equals("DESCRIBE")) {
                out.put("categories", db.sql("select name from category order by name limit 200").query(String.class).list());
            }
            return ResponseEntity.ok(out);
        });
    }

    /** The upright, metadata-free copy of a photograph belonging to a job this worker holds. */
    @GetMapping("/jobs/{jobId}/images/{imageId}")
    ResponseEntity<Resource> image(@RequestHeader(HttpHeaders.AUTHORIZATION) String auth, @PathVariable UUID jobId,
                                   @PathVariable UUID imageId) {
        Worker worker = authenticate(auth);
        tx.run(worker.tenantId(), () -> {
            Job job = held(worker, jobId);
            long ok = db.sql("select count(*) from product_image where id = ? and product_id = ?")
                    .params(imageId, job.productId()).query(Long.class).single();
            if (ok == 0 || (job.imageId() != null && !job.imageId().equals(imageId))) {
                throw ApiException.notFound("Photograph not found.");
            }
            return null;
        });
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG)
                .body(new FileSystemResource(store.path(worker.tenantId(), imageId, ImageStore.Variant.display)));
    }

    @PostMapping("/jobs/{jobId}/heartbeat")
    ResponseEntity<Void> heartbeat(@RequestHeader(HttpHeaders.AUTHORIZATION) String auth, @PathVariable UUID jobId) {
        Worker worker = authenticate(auth);
        db.sql("update ai_worker set last_seen = now() where id = ?").param(worker.id()).update();
        tx.run(worker.tenantId(), () -> {
            held(worker, jobId);
            return db.sql("update ai_job set lease_until = now() + make_interval(secs => ?) where id = ?")
                    .params(LEASE_SECONDS, jobId).update();
        });
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/jobs/{jobId}/result")
    ResponseEntity<Void> result(@RequestHeader(HttpHeaders.AUTHORIZATION) String auth, @PathVariable UUID jobId,
                                @Valid @RequestPart("result") Result r,
                                @RequestPart(value = "cutout", required = false) MultipartFile cutout) throws IOException {
        Worker worker = authenticate(auth);
        byte[] png = cutout == null ? null : cutout.getBytes();
        tx.run(worker.tenantId(), () -> {
            Job job = held(worker, jobId);
            if (job.kind().equals("PHOTO")) {
                savePhoto(worker, job, r, png);
            } else {
                saveDescription(worker, job, r);
            }
            db.sql("""
                    update ai_job set status = 'DONE', finished_at = now(), lease_until = null, duration_ms = ?
                    where id = ?""").params(r.durationMs(), jobId).update();
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/jobs/{jobId}/fail")
    ResponseEntity<Void> fail(@RequestHeader(HttpHeaders.AUTHORIZATION) String auth, @PathVariable UUID jobId,
                              @Valid @RequestBody Failure f) {
        Worker worker = authenticate(auth);
        tx.run(worker.tenantId(), () -> {
            Job job = held(worker, jobId);
            boolean dead = job.attempts() >= MAX_ATTEMPTS;
            // Exponential backoff: 1, 2, 4 minutes.
            return db.sql("""
                            update ai_job set status = ?, error = ?, lease_until = null,
                              run_after = now() + make_interval(secs => ?),
                              finished_at = case when cast(? as boolean) then now() end
                            where id = ?""")
                    .params(dead ? "FAILED" : "QUEUED", f.error(), 30 * (1 << job.attempts()), dead, jobId).update();
        });
        return ResponseEntity.noContent().build();
    }

    private void savePhoto(Worker worker, Job job, Result r, byte[] png) {
        Photo photo = r.photo();
        if (photo == null) {
            throw ApiException.badRequest("The photograph result is missing.");
        }
        if (png != null) {
            store.saveCutout(worker.tenantId(), job.imageId(), png);
        }
        db.sql("""
                        insert into image_analysis(tenant_id, image_id, sharpness, brightness, issues, ocr_text, has_cutout, cutout_warning)
                        values (?,?,?,?,?,?,?,?)
                        on conflict (tenant_id, image_id) do update set sharpness = excluded.sharpness,
                          brightness = excluded.brightness, issues = excluded.issues, ocr_text = excluded.ocr_text,
                          has_cutout = excluded.has_cutout, cutout_warning = excluded.cutout_warning""")
                .params(Arrays.asList(worker.tenantId(), job.imageId(), photo.sharpness(), photo.brightness(),
                        String.join("\n", photo.issues()), clean(photo.ocrText()), png != null, photo.cutoutWarning()))
                .update();
        if (photo.mrp() != null) {
            suggest(worker, job.productId(), "mrp", photo.mrp().toPlainString(), "text read from a label");
        }
    }

    private void saveDescription(Worker worker, Job job, Result r) {
        Description d = r.description();
        if (d == null) {
            throw ApiException.badRequest("The description is missing.");
        }
        String source = clean(r.model()).isEmpty() ? "vision model" : clean(r.model());
        suggest(worker, job.productId(), "title", clean(d.title()), source);
        suggest(worker, job.productId(), "description", clean(d.description()), source);
        // Only categories the business already has: a model must not invent new ones.
        db.sql("select name from category where lower(name) = lower(?)").param(clean(d.category())).query(String.class)
                .optional().ifPresent(name -> suggest(worker, job.productId(), "category", name, source));
    }

    private void suggest(Worker worker, UUID productId, String field, String value, String source) {
        if (value.isEmpty()) {
            return;
        }
        db.sql("update ai_suggestion set status = 'SUPERSEDED' where product_id = ? and field = ? and status = 'PENDING'")
                .params(productId, field).update();
        db.sql("insert into ai_suggestion(tenant_id, id, product_id, field, value, source) values (?,?,?,?,?,?)")
                .params(worker.tenantId(), UUID.randomUUID(), productId, field, value, source).update();
    }

    private Job held(Worker worker, UUID jobId) {
        return db.sql("""
                        select id, kind, product_id, image_id, attempts from ai_job
                        where id = ? and worker_id = ? and status = 'RUNNING' for update""")
                .params(jobId, worker.id())
                .query((rs, n) -> new Job(rs.getObject("id", UUID.class), rs.getString("kind"),
                        rs.getObject("product_id", UUID.class), rs.getObject("image_id", UUID.class), rs.getInt("attempts")))
                .optional().orElseThrow(() -> ApiException.conflict("This job is no longer held by this worker."));
    }

    private Worker authenticate(String header) {
        String token = header.startsWith("Bearer ") ? header.substring(7) : "";
        return db.sql("select id, tenant_id from ai_worker where token_hash = ? and not revoked")
                .param(SessionService.sha256(token))
                .query((rs, n) -> new Worker(rs.getObject("id", UUID.class), rs.getObject("tenant_id", UUID.class)))
                .optional().orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Unknown or revoked worker token."));
    }

    private static String clean(String s) {
        return s == null ? "" : s.replace("\u0000", "").strip();
    }
}
