package com.retailviya.platform;

import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Append-only audit trail. Call inside a {@link TenantTx} so it commits with the change it records. */
@Component
public class Audit {
    private final JdbcClient db;

    Audit(JdbcClient db) {
        this.db = db;
    }

    public void record(CurrentUser user, String action, UUID entityId, String detail) {
        db.sql("insert into audit_event(tenant_id, user_id, action, entity_id, detail) values (?,?,?,?,?)")
                .params(java.util.Arrays.asList(user.tenantId(), user.id(), action, entityId, detail))
                .update();
    }
}
