package com.retailviya.catalog;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.retailviya.ai.AiQueue;
import com.retailviya.platform.ApiException;
import com.retailviya.platform.Audit;
import com.retailviya.platform.CurrentUser;
import com.retailviya.platform.Permission;
import com.retailviya.platform.TenantTx;

/** Product lifecycle: draft, verification, approval, publication. */
@RestController
@RequestMapping("/api/v1/workflow")
class WorkflowController {
    enum Action {
        SUBMIT(Permission.CAPTURE, "VERIFICATION_PENDING", "DRAFT", "CORRECTION_REQUIRED"),
        REJECT(Permission.REVIEW, "CORRECTION_REQUIRED", "VERIFICATION_PENDING", "APPROVED"),
        APPROVE(Permission.REVIEW, "APPROVED", "VERIFICATION_PENDING"),
        PUBLISH(Permission.PUBLISH, "PUBLISHED", "APPROVED"),
        UNPUBLISH(Permission.PUBLISH, "APPROVED", "PUBLISHED"),
        ARCHIVE(Permission.REVIEW, "ARCHIVED", "DRAFT", "CORRECTION_REQUIRED", "VERIFICATION_PENDING", "APPROVED");

        final Permission permission;
        final String to;
        final List<String> from;

        Action(Permission permission, String to, String... from) {
            this.permission = permission;
            this.to = to;
            this.from = List.of(from);
        }
    }

    record Request(@NotNull Action action, @NotEmpty @Size(max = 200) List<@NotNull UUID> ids, @Size(max = 300) String reason) {
    }

    private final JdbcClient db;
    private final TenantTx tx;
    private final ProductRepository products;
    private final Audit audit;
    private final AiQueue ai;

    WorkflowController(JdbcClient db, TenantTx tx, ProductRepository products, Audit audit, AiQueue ai) {
        this.ai = ai;
        this.db = db;
        this.tx = tx;
        this.products = products;
        this.audit = audit;
    }

    /** Each product is handled in its own transaction so one invalid item never fails the batch. */
    @PostMapping
    Map<String, Object> apply(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody Request r) {
        me.require(r.action().permission);
        if (r.action() == Action.REJECT && (r.reason() == null || r.reason().isBlank())) {
            throw ApiException.badRequest("Give a reason so the operator knows what to correct.");
        }
        List<UUID> done = new ArrayList<>();
        List<Map<String, Object>> failed = new ArrayList<>();
        Set<UUID> ids = new LinkedHashSet<>(r.ids());
        for (UUID id : ids) {
            try {
                tx.run(me.tenantId(), () -> {
                    one(me, r, id);
                    return null;
                });
                done.add(id);
            } catch (ApiException e) {
                failed.add(Map.of("id", id, "problem", e.getMessage()));
            }
        }
        return Map.of("done", done, "failed", failed);
    }

    private void one(CurrentUser me, Request r, UUID id) {
        var p = products.lock(id);
        String from = (String) p.get("status");
        if (!r.action().from.contains(from)) {
            throw ApiException.conflict(p.get("sku") + ": cannot " + r.action().name().toLowerCase() + " from " + from);
        }
        if (r.action() == Action.SUBMIT || r.action() == Action.APPROVE || r.action() == Action.PUBLISH) {
            List<String> missing = missing(p, r.action() != Action.SUBMIT);
            if (r.action() == Action.PUBLISH && db.sql("""
                    select count(*) from product_image i join supplier s on s.id = i.supplier_id
                    where i.product_id = ? and not s.image_permission""").param(id).query(Long.class).single() > 0) {
                missing.add("permission to publish the supplier's photographs");
            }
            if (!missing.isEmpty()) {
                throw ApiException.badRequest(p.get("sku") + " is missing: " + String.join(", ", missing));
            }
        }
        String reason = r.reason() == null || r.reason().isBlank() ? null : r.reason().trim();
        db.sql("""
                        update product set status = ?, status_reason = ?, version = version + 1, updated_at = now(),
                          published_at = case when ? = 'PUBLISHED' then now() else published_at end
                        where id = ?""")
                .params(java.util.Arrays.asList(r.action().to, reason, r.action().to, id)).update();
        if (r.action() == Action.SUBMIT) {
            ai.describe(me.tenantId(), id);
        }
        audit.record(me, "STATUS_" + r.action().to, id, from + " -> " + r.action().to + (reason == null ? "" : ": " + reason));
    }

    private static List<String> missing(Map<String, Object> p, boolean needsTitle) {
        List<String> missing = new ArrayList<>();
        if (needsTitle && ((String) p.get("title")).isBlank()) {
            missing.add("title");
        }
        if (p.get("selling_price") == null || ((BigDecimal) p.get("selling_price")).signum() <= 0) {
            missing.add("selling price");
        }
        if (((Number) p.get("image_count")).longValue() == 0) {
            missing.add("photograph");
        }
        if (!Boolean.TRUE.equals(p.get("stock_verified"))) {
            missing.add("stock count");
        }
        return missing;
    }
}
