package com.retailviya.ai;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.retailviya.platform.ApiException;
import com.retailviya.platform.Audit;
import com.retailviya.platform.CurrentUser;
import com.retailviya.platform.Permission;
import com.retailviya.platform.SessionService;
import com.retailviya.platform.TenantTx;

/** What people see and decide about AI: worker pairing, the queue, and review of every proposal. */
@RestController
@RequestMapping("/api/v1")
class AiController {
    record NewWorker(@NotBlank @Size(max = 80) String name) {
    }

    record Decision(boolean accept) {
    }

    record Cutout(boolean use) {
    }

    record JobAction(@NotNull @Pattern(regexp = "RETRY|CANCEL") String action) {
    }

    private final JdbcClient db;
    private final TenantTx tx;
    private final AiQueue queue;
    private final Audit audit;
    private final SecureRandom random = new SecureRandom();

    AiController(JdbcClient db, TenantTx tx, AiQueue queue, Audit audit) {
        this.db = db;
        this.tx = tx;
        this.queue = queue;
        this.audit = audit;
    }

    @GetMapping("/ai/status")
    Map<String, Object> status(@AuthenticationPrincipal CurrentUser me) {
        me.require(Permission.MANAGE_TASKS);
        return tx.run(me.tenantId(), () -> Map.of(
                "workers", db.sql("""
                        select id, name, capabilities, gpu, last_seen,
                               coalesce(last_seen > now() - interval '6 minutes', false) as online
                        from ai_worker where tenant_id = ? and not revoked order by created_at""")
                        .param(me.tenantId()).query().listOfRows(),
                "jobs", db.sql("select kind, status, count(*) as count, round(avg(duration_ms)) as avg_ms from ai_job group by kind, status")
                        .query().listOfRows(),
                "failures", db.sql("""
                        select j.id, j.kind, j.error, j.attempts, p.sku, p.id as product_id from ai_job j
                        join product p on p.id = j.product_id where j.status = 'FAILED' order by j.finished_at desc limit 50""")
                        .query().listOfRows()));
    }

    /** The token is returned once and only its hash is kept. */
    @PostMapping("/ai/workers")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> pair(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody NewWorker body) {
        me.require(Permission.MANAGE_BUSINESS);
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        UUID id = UUID.randomUUID();
        return tx.run(me.tenantId(), () -> {
            db.sql("insert into ai_worker(id, tenant_id, name, token_hash) values (?,?,?,?)")
                    .params(id, me.tenantId(), body.name().trim(), SessionService.sha256(token)).update();
            int queued = queue.backfill();
            audit.record(me, "AI_WORKER_PAIRED", id, body.name().trim());
            return Map.of("id", id, "token", token, "queued", queued);
        });
    }

    @DeleteMapping("/ai/workers/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revoke(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id) {
        me.require(Permission.MANAGE_BUSINESS);
        tx.run(me.tenantId(), () -> {
            if (db.sql("update ai_worker set revoked = true where id = ? and tenant_id = ?").params(id, me.tenantId()).update() == 0) {
                throw ApiException.notFound("Worker not found.");
            }
            db.sql("update ai_job set status = 'QUEUED', worker_id = null, lease_until = null where status = 'RUNNING' and worker_id = ?")
                    .param(id).update();
            audit.record(me, "AI_WORKER_REVOKED", id, null);
            return null;
        });
    }

    @PostMapping("/ai/jobs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void job(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id, @Valid @RequestBody JobAction body) {
        me.require(Permission.MANAGE_TASKS);
        boolean retry = body.action().equals("RETRY");
        tx.run(me.tenantId(), () -> {
            int n = db.sql(retry
                            ? "update ai_job set status = 'QUEUED', attempts = 0, run_after = now(), error = null, finished_at = null where id = ? and status in ('FAILED','CANCELLED')"
                            : "update ai_job set status = 'CANCELLED', finished_at = now() where id = ? and status in ('QUEUED','RUNNING','FAILED')")
                    .param(id).update();
            if (n == 0) {
                throw ApiException.conflict("That job can no longer be changed.");
            }
            audit.record(me, "AI_JOB_" + body.action(), id, null);
            return null;
        });
    }

    @GetMapping("/products/{id}/ai")
    Map<String, Object> product(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id) {
        return tx.run(me.tenantId(), () -> Map.of(
                "enabled", queue.enabled(me.tenantId()),
                "images", db.sql("""
                        select i.id as image_id, i.use_cutout, a.issues, a.ocr_text, a.has_cutout, a.cutout_warning
                        from product_image i join image_analysis a on a.image_id = i.id
                        where i.product_id = ? order by i.created_at""").param(id).query().listOfRows(),
                "suggestions", db.sql("""
                        select id, field, value, source from ai_suggestion
                        where product_id = ? and status = 'PENDING' order by created_at""").param(id).query().listOfRows(),
                "pending", db.sql("select count(*) from ai_job where product_id = ? and status in ('QUEUED','RUNNING')")
                        .param(id).query(Long.class).single()));
    }

    @PostMapping("/products/{id}/ai")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void describeAgain(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id) {
        me.require(Permission.REVIEW);
        tx.run(me.tenantId(), () -> {
            long images = db.sql("select count(*) from product_image where product_id = ?").param(id).query(Long.class).single();
            if (images == 0) {
                throw ApiException.badRequest("Add a photograph first.");
            }
            if (!queue.enabled(me.tenantId())) {
                throw ApiException.badRequest("No AI worker is paired.");
            }
            queue.describe(me.tenantId(), id);
            return null;
        });
    }

    @PostMapping("/products/{id}/suggestions/{suggestionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void decide(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id, @PathVariable UUID suggestionId,
                @RequestBody Decision decision) {
        me.require(Permission.REVIEW);
        tx.run(me.tenantId(), () -> {
            var product = db.sql("select selling_price from product where id = ? for update").param(id).query().listOfRows()
                    .stream().findFirst().orElseThrow(() -> ApiException.notFound("Product not found."));
            var s = db.sql("select field, value from ai_suggestion where id = ? and product_id = ? and status = 'PENDING'")
                    .params(suggestionId, id).query().listOfRows().stream().findFirst()
                    .orElseThrow(() -> ApiException.conflict("This suggestion has already been handled."));
            String field = (String) s.get("field");
            String value = (String) s.get("value");
            if (decision.accept()) {
                apply(id, field, value, (BigDecimal) product.get("selling_price"));
            }
            db.sql("update ai_suggestion set status = ?, decided_by = ?, decided_at = now() where id = ?")
                    .params(decision.accept() ? "ACCEPTED" : "REJECTED", me.id(), suggestionId).update();
            audit.record(me, decision.accept() ? "AI_ACCEPTED" : "AI_REJECTED", id, field);
            return null;
        });
    }

    /** Column names are fixed here; nothing from the model is ever part of the SQL text. */
    private void apply(UUID productId, String field, String value, BigDecimal sellingPrice) {
        String sql = switch (field) {
            case "title" -> "update product set title = ?, version = version + 1, updated_at = now() where id = ?";
            case "description" -> "update product set description = ?, version = version + 1, updated_at = now() where id = ?";
            case "category" -> "update product set category_id = (select id from category where lower(name) = lower(?)), version = version + 1, updated_at = now() where id = ?";
            case "mrp" -> "update product set mrp = cast(? as numeric), version = version + 1, updated_at = now() where id = ?";
            default -> throw ApiException.badRequest("Unknown suggestion.");
        };
        if (field.equals("mrp") && sellingPrice != null && new BigDecimal(value).compareTo(sellingPrice) < 0) {
            throw ApiException.badRequest("That MRP is below the selling price. Check the label.");
        }
        db.sql(sql).params(value, productId).update();
    }

    @PostMapping("/products/{id}/images/{imageId}/cutout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cutout(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id, @PathVariable UUID imageId,
                @RequestBody Cutout body) {
        me.require(Permission.REVIEW);
        tx.run(me.tenantId(), () -> {
            int n = db.sql("""
                            update product_image set use_cutout = ? where id = ? and product_id = ?
                              and exists (select 1 from image_analysis a where a.image_id = product_image.id and a.has_cutout)""")
                    .params(body.use(), imageId, id).update();
            if (n == 0) {
                throw ApiException.notFound("No background-removed copy for this photograph.");
            }
            audit.record(me, body.use() ? "CUTOUT_CHOSEN" : "ORIGINAL_CHOSEN", id, null);
            return null;
        });
    }
}
