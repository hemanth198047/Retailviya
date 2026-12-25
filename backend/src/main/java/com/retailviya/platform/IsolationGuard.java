package com.retailviya.platform;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Refuses to run with a database role that would silently bypass tenant row-level security. */
@Component
class IsolationGuard implements ApplicationRunner {
    private final JdbcClient db;

    IsolationGuard(JdbcClient db) {
        this.db = db;
    }

    @Override
    public void run(ApplicationArguments args) {
        boolean unsafe = db.sql("select rolsuper or rolbypassrls from pg_roles where rolname = current_user")
                .query(Boolean.class).single();
        if (unsafe) {
            throw new IllegalStateException("DB_APP_USER must not be a superuser or have BYPASSRLS.");
        }
    }
}
