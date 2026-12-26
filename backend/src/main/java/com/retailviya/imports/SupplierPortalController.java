package com.retailviya.imports;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.retailviya.platform.ApiException;
import com.retailviya.platform.Audit;
import com.retailviya.platform.CurrentUser;
import com.retailviya.platform.Permission;
import com.retailviya.platform.RateLimit;
import com.retailviya.platform.SessionService;
import com.retailviya.platform.TenantTx;

/** A private link through which a supplier leaves price lists and photographs. Nothing is imported by itself. */
@RestController
class SupplierPortalController {
    private static final int MAX_WAITING = 10;

    private final JdbcClient db;
    private final TenantTx tx;
    private final Audit audit;
    private final RateLimit limit;
    private final SecureRandom random = new SecureRandom();

    SupplierPortalController(JdbcClient db, TenantTx tx, Audit audit, RateLimit limit) {
        this.db = db;
        this.tx = tx;
        this.audit = audit;
        this.limit = limit;
    }

    @PostMapping("/api/v1/suppliers/{id}/link")
    Map<String, Object> createLink(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id) {
        me.require(Permission.MANAGE_TASKS);
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        return tx.run(me.tenantId(), () -> {
            db.sql("""
                            insert into supplier_link(tenant_id, supplier_id, token_hash, expires_at)
                            values (?,?,?, now() + interval '30 days')
                            on conflict (tenant_id, supplier_id) do update set token_hash = excluded.token_hash, expires_at = excluded.expires_at""")
                    .params(me.tenantId(), id, SessionService.sha256(token)).update();
            audit.record(me, "SUPPLIER_LINK_CREATED", id, "");
            var slug = db.sql("select slug from tenant where id = ?").param(me.tenantId()).query(String.class).single();
            return Map.of("path", "/supply/" + slug + "/" + token);
        });
    }

    @DeleteMapping("/api/v1/suppliers/{id}/link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revoke(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id) {
        me.require(Permission.MANAGE_TASKS);
        tx.run(me.tenantId(), () -> {
            db.sql("delete from supplier_link where supplier_id = ?").param(id).update();
            audit.record(me, "SUPPLIER_LINK_REVOKED", id, "");
            return null;
        });
    }

    @GetMapping("/api/v1/supplier-uploads")
    List<Map<String, Object>> uploads(@AuthenticationPrincipal CurrentUser me) {
        me.require(Permission.REVIEW);
        return tx.run(me.tenantId(), () -> db.sql("""
                select u.id, u.file_name, u.at, s.name as supplier, length(u.content) as bytes
                from supplier_upload u join supplier s on s.id = u.supplier_id order by u.at desc""").query().listOfRows());
    }

    @GetMapping("/api/v1/supplier-uploads/{id}")
    ResponseEntity<byte[]> download(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id) {
        me.require(Permission.REVIEW);
        var file = tx.run(me.tenantId(), () -> db.sql("select file_name, content from supplier_upload where id = ?").param(id)
                .query().listOfRows());
        if (file.isEmpty()) {
            throw ApiException.notFound("File not found.");
        }
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + file.getFirst().get("file_name") + "\"")
                .body((byte[]) file.getFirst().get("content"));
    }

    @DeleteMapping("/api/v1/supplier-uploads/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id) {
        me.require(Permission.REVIEW);
        tx.run(me.tenantId(), () -> db.sql("delete from supplier_upload where id = ?").param(id).update());
    }

    @GetMapping("/api/public/supplier/{slug}/{token}")
    Map<String, Object> page(@PathVariable String slug, @PathVariable String token, HttpServletRequest request) {
        return withLink(slug, token, (tenant, link) -> Map.of("business", link.get("business"), "supplier", link.get("supplier")));
    }

    @PostMapping("/api/public/supplier/{slug}/{token}")
    @ResponseStatus(HttpStatus.CREATED)
    void send(@PathVariable String slug, @PathVariable String token, @RequestParam("file") MultipartFile file,
              HttpServletRequest request) throws IOException {
        limit.check(request.getRemoteAddr());
        String name = String.valueOf(file.getOriginalFilename()).replaceAll("[^\\p{L}\\p{M}\\p{N} ._-]", "_");
        if (!name.toLowerCase(Locale.ROOT).matches(".{1,120}\\.(csv|xlsx|pdf|zip|jpg|jpeg|png)")) {
            throw ApiException.badRequest("Send a CSV, XLSX, PDF, ZIP, JPEG or PNG file.");
        }
        byte[] content = file.getBytes();
        withLink(slug, token, (tenant, link) -> {
            if (db.sql("select count(*) from supplier_upload where supplier_id = ?").param(link.get("supplier_id"))
                    .query(Long.class).single() >= MAX_WAITING) {
                throw ApiException.conflict("Earlier files are still waiting. Ask the shop to collect them.");
            }
            db.sql("insert into supplier_upload(tenant_id, id, supplier_id, file_name, content) values (?,?,?,?,?)")
                    .params(tenant, UUID.randomUUID(), link.get("supplier_id"), name, content).update();
            return null;
        });
    }

    private <T> T withLink(String slug, String token, BiFunction<UUID, Map<String, Object>, T> work) {
        var tenant = db.sql("select id from tenant where slug = ? and not suspended").param(slug).query(UUID.class).optional()
                .orElseThrow(() -> ApiException.notFound("This link is not valid."));
        return tx.run(tenant, () -> {
            var link = db.sql("""
                            select l.supplier_id, s.name as supplier, t.name as business from supplier_link l
                            join supplier s on s.id = l.supplier_id join tenant t on t.id = l.tenant_id
                            where l.token_hash = ? and l.expires_at > now()""")
                    .param(SessionService.sha256(token)).query().listOfRows();
            if (link.isEmpty()) {
                throw ApiException.notFound("This link is not valid or has expired.");
            }
            return work.apply(tenant, link.getFirst());
        });
    }
}
