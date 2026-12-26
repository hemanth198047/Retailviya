package com.retailviya.inventory;

import java.util.Arrays;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.retailviya.platform.ApiException;
import com.retailviya.platform.CurrentUser;

/** The only writer of stock quantities. Must run inside a TenantTx. */
@Component
public class StockLedger {
    public enum Kind { OPENING, RECEIPT, ADJUSTMENT, DAMAGE, RETURN, SALE }

    private final JdbcClient db;

    StockLedger(JdbcClient db) {
        this.db = db;
    }

    /**
     * Applies a movement once per requestId. The row lock taken by the update serialises concurrent
     * movements on the same product.
     */
    public int move(CurrentUser user, UUID productId, int delta, Kind kind, String reason, UUID requestId) {
        int current = db.sql("select stock_qty from product where id = ? for update").param(productId)
                .query(Integer.class).optional().orElseThrow(() -> ApiException.notFound("Product not found."));
        var earlier = db.sql("select product_id from stock_movement where request_id = ?").param(requestId)
                .query(UUID.class).optional();
        if (earlier.isPresent()) {
            if (!earlier.get().equals(productId)) {
                throw ApiException.conflict("This request id was already used for another product.");
            }
            return current;
        }
        long next = (long) current + delta;
        if (next < 0) {
            throw ApiException.conflict("Stock cannot go below zero. Current quantity is " + current + ".");
        }
        if (next > 1_000_000) {
            throw ApiException.badRequest("Quantity is too large.");
        }
        db.sql("update product set stock_qty = ?, stock_verified = true, updated_at = now() where id = ?")
                .params((int) next, productId).update();
        db.sql("""
                        insert into stock_movement(tenant_id, id, product_id, delta, balance, kind, reason, request_id, user_id)
                        values (?,?,?,?,?,?,?,?,?)""")
                .params(Arrays.asList(user.tenantId(), UUID.randomUUID(), productId, delta, (int) next, kind.name(),
                        reason, requestId, user.id()))
                .update();
        return (int) next;
    }
}
