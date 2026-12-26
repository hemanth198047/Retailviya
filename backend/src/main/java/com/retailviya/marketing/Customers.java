package com.retailviya.marketing;

import java.util.Arrays;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.retailviya.platform.ApiException;

/** One customer per phone number in a business. Must run inside a TenantTx. */
@Component
public class Customers {
    private final JdbcClient db;

    Customers(JdbcClient db) {
        this.db = db;
    }

    public static String phone(String raw) {
        String digits = raw == null ? "" : raw.replaceAll("[\\s()+-]", "");
        if (!digits.matches("[0-9]{10,15}")) {
            throw ApiException.badRequest("Enter a phone number with 10 to 15 digits.");
        }
        return digits.length() == 10 ? "91" + digits : digits;
    }

    /** Returns the customer for this phone, creating one. An existing name is never overwritten. */
    public UUID upsert(UUID tenantId, String name, String phone) {
        db.sql("insert into customer(tenant_id, id, name, phone) values (?,?,?,?) on conflict (tenant_id, phone) do nothing")
                .params(tenantId, UUID.randomUUID(), name.strip(), phone).update();
        return db.sql("select id from customer where phone = ?").param(phone).query(UUID.class).single();
    }

    public void consent(UUID tenantId, UUID customerId, boolean granted, String source, UUID userId) {
        db.sql("update customer set marketing_consent = ? where id = ?").params(granted, customerId).update();
        db.sql("insert into consent_event(tenant_id, customer_id, granted, source, user_id) values (?,?,?,?,cast(? as uuid))")
                .params(Arrays.asList(tenantId, customerId, granted, source, userId == null ? null : userId.toString()))
                .update();
    }
}
