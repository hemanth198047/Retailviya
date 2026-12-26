package com.retailviya.ai;

import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Adds work for the business's AI worker. Nothing is queued until a worker has been paired, so a business that
 * does not use AI never builds up a backlog. Must run inside a TenantTx.
 */
@Component
public class AiQueue {
    private final JdbcClient db;

    AiQueue(JdbcClient db) {
        this.db = db;
    }

    public void photoAdded(UUID tenantId, UUID productId, UUID imageId) {
        if (enabled(tenantId)) {
            add(tenantId, "PHOTO", productId, imageId);
        }
    }

    public void describe(UUID tenantId, UUID productId) {
        if (enabled(tenantId)) {
            add(tenantId, "DESCRIBE", productId, null);
        }
    }

    /** Queues photographs that were taken before the first worker was paired. */
    int backfill() {
        return db.sql("""
                insert into ai_job(tenant_id, id, kind, product_id, image_id)
                select i.tenant_id, gen_random_uuid(), 'PHOTO', i.product_id, i.id from product_image i
                where not exists (select 1 from image_analysis a where a.image_id = i.id)
                on conflict do nothing""").update();
    }

    boolean enabled(UUID tenantId) {
        return db.sql("select count(*) from ai_worker where tenant_id = ? and not revoked").param(tenantId)
                .query(Long.class).single() > 0;
    }

    private void add(UUID tenantId, String kind, UUID productId, UUID imageId) {
        db.sql("insert into ai_job(tenant_id, id, kind, product_id, image_id) values (?,?,?,?,cast(? as uuid)) on conflict do nothing")
                .params(java.util.Arrays.asList(tenantId, UUID.randomUUID(), kind, productId,
                        imageId == null ? null : imageId.toString()))
                .update();
    }
}
