package com.retailviya.platform;

import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Runs work in a transaction bound to one tenant. PostgreSQL row-level security reads the binding,
 * so tenant tables are invisible outside this wrapper. The setting is transaction-local and cannot
 * leak to the next user of a pooled connection.
 */
@Component
public class TenantTx {
    private final TransactionTemplate tx;
    private final JdbcClient db;

    TenantTx(PlatformTransactionManager manager, JdbcClient db) {
        this.tx = new TransactionTemplate(manager);
        this.db = db;
    }

    public <T> T run(UUID tenantId, Supplier<T> work) {
        return tx.execute(status -> {
            db.sql("select set_config('app.tenant_id', ?, true)").param(tenantId.toString()).query(String.class).single();
            return work.get();
        });
    }
}
