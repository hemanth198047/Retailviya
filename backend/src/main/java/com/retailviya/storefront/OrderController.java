package com.retailviya.storefront;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.retailviya.inventory.StockLedger;
import com.retailviya.platform.ApiException;
import com.retailviya.platform.Audit;
import com.retailviya.platform.CurrentUser;
import com.retailviya.platform.Permission;
import com.retailviya.platform.TenantTx;

/** Staff side of online orders, enquiries, loyalty points and shop settings. */
@RestController
@RequestMapping("/api/v1")
class OrderController {
    record Settings(boolean storeOn, boolean deliveryOn,
                    @NotNull @DecimalMin("0") @Digits(integer = 6, fraction = 2) BigDecimal deliveryFee,
                    @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal loyaltyRate) {
    }

    record Action(@NotNull @Pattern(regexp = "CONFIRM|FULFIL|CANCEL|PAID|UNPAID") String action) {
    }

    record Points(@Min(-1_000_000) @Max(1_000_000) int points, @NotBlank @Size(max = 200) String reason) {
    }

    private final JdbcClient db;
    private final TenantTx tx;
    private final StockLedger ledger;
    private final Audit audit;

    OrderController(JdbcClient db, TenantTx tx, StockLedger ledger, Audit audit) {
        this.db = db;
        this.tx = tx;
        this.ledger = ledger;
        this.audit = audit;
    }

    @GetMapping("/storefront")
    Map<String, Object> settings(@AuthenticationPrincipal CurrentUser me) {
        return db.sql("select store_on, delivery_on, delivery_fee, loyalty_rate, catalogue_on from tenant where id = ?")
                .param(me.tenantId()).query().singleRow();
    }

    @PutMapping("/storefront")
    void save(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody Settings s) {
        me.require(Permission.MANAGE_BUSINESS);
        tx.run(me.tenantId(), () -> {
            db.sql("update tenant set store_on = ?, delivery_on = ?, delivery_fee = ?, loyalty_rate = ? where id = ?")
                    .params(s.storeOn(), s.deliveryOn(), s.deliveryFee(), s.loyaltyRate(), me.tenantId()).update();
            audit.record(me, "STOREFRONT_CHANGED", me.tenantId(), "online orders " + (s.storeOn() ? "on" : "off"));
            return null;
        });
    }

    @GetMapping("/orders")
    Map<String, Object> list(@AuthenticationPrincipal CurrentUser me) {
        me.require(Permission.MANAGE_TASKS);
        return tx.run(me.tenantId(), () -> Map.of(
                "orders", db.sql("""
                        select o.id, o.number, o.status, o.fulfilment, o.address, o.total, o.paid, o.created_at, o.channel,
                               coalesce(c.name, o.external_ref) as name, coalesce(c.phone, '') as phone,
                               (select string_agg(l.quantity || ' x ' || l.title, ', ') from order_line l where l.order_id = o.id) as items
                        from shop_order o left join customer c on c.id = o.customer_id
                        order by case o.status when 'NEW' then 0 when 'CONFIRMED' then 1 else 2 end, o.created_at desc limit 200""")
                        .query().listOfRows(),
                "enquiries", db.sql("""
                        select e.id, e.message, e.done, e.at, c.name, c.phone, p.title from enquiry e
                        join customer c on c.id = e.customer_id left join product p on p.id = e.product_id
                        order by e.done, e.at desc limit 200""").query().listOfRows()));
    }

    @PostMapping("/orders/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void act(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id, @Valid @RequestBody Action a) {
        me.require(Permission.MANAGE_TASKS);
        me.require(Permission.ADJUST_STOCK);
        tx.run(me.tenantId(), () -> {
            var o = db.sql("select status, customer_id, total, delivery_fee, number from shop_order where id = ? for update")
                    .param(id).query().listOfRows().stream().findFirst()
                    .orElseThrow(() -> ApiException.notFound("Order not found."));
            String status = (String) o.get("status");
            String next = switch (a.action()) {
                case "CONFIRM" -> status.equals("NEW") ? "CONFIRMED" : null;
                case "FULFIL" -> status.equals("CONFIRMED") ? "FULFILLED" : null;
                case "CANCEL" -> status.equals("NEW") || status.equals("CONFIRMED") ? "CANCELLED" : null;
                default -> status.equals("CANCELLED") ? null : status;
            };
            if (next == null) {
                throw ApiException.conflict("That cannot be done with a " + status.toLowerCase() + " order.");
            }
            if (a.action().equals("CONFIRM")) {
                moveStock(me, id, -1, StockLedger.Kind.SALE, "Order " + o.get("number"));
            } else if (a.action().equals("CANCEL") && status.equals("CONFIRMED")) {
                moveStock(me, id, 1, StockLedger.Kind.RETURN, "Cancelled order " + o.get("number"));
            } else if (a.action().equals("FULFIL")) {
                BigDecimal rate = db.sql("select loyalty_rate from tenant where id = ?").param(me.tenantId())
                        .query(BigDecimal.class).single();
                int points = ((BigDecimal) o.get("total")).subtract((BigDecimal) o.get("delivery_fee")).multiply(rate)
                        .divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN).intValueExact();
                if (points > 0 && o.get("customer_id") != null) {
                    db.sql("insert into loyalty_entry(tenant_id, customer_id, points, reason, order_id, user_id) values (?,?,?,?,?,?)")
                            .params(me.tenantId(), o.get("customer_id"), points, "Order " + o.get("number"), id, me.id()).update();
                }
            }
            if (a.action().endsWith("PAID")) {
                db.sql("update shop_order set paid = ? where id = ?").params(a.action().equals("PAID"), id).update();
            } else {
                db.sql("update shop_order set status = ? where id = ?").params(next, id).update();
            }
            audit.record(me, "ORDER_" + a.action(), id, null);
            return null;
        });
    }

    private void moveStock(CurrentUser me, UUID orderId, int sign, StockLedger.Kind kind, String reason) {
        var lines = db.sql("select product_id, quantity from order_line where order_id = ? order by product_id")
                .param(orderId).query().listOfRows();
        for (var line : lines) {
            UUID product = (UUID) line.get("product_id");
            ledger.move(me, product, sign * (Integer) line.get("quantity"), kind, reason,
                    UUID.nameUUIDFromBytes((orderId + ":" + product + ":" + kind).getBytes()));
        }
    }

    @PostMapping("/enquiries/{id}/done")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void done(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id) {
        me.require(Permission.MANAGE_TASKS);
        tx.run(me.tenantId(), () -> {
            if (db.sql("update enquiry set done = true where id = ?").param(id).update() == 0) {
                throw ApiException.notFound("Enquiry not found.");
            }
            return null;
        });
    }

    /** Redeeming points is a negative entry. The balance can never go below zero. */
    @PostMapping("/customers/{id}/points")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void points(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id, @Valid @RequestBody Points p) {
        me.require(Permission.MANAGE_TASKS);
        tx.run(me.tenantId(), () -> {
            if (db.sql("select id from customer where id = ? for update").param(id).query(UUID.class).list().isEmpty()) {
                throw ApiException.notFound("Customer not found.");
            }
            long balance = db.sql("select coalesce(sum(points), 0) from loyalty_entry where customer_id = ?").param(id)
                    .query(Long.class).single();
            if (balance + p.points() < 0) {
                throw ApiException.conflict("The customer has only " + balance + " points.");
            }
            db.sql("insert into loyalty_entry(tenant_id, customer_id, points, reason, user_id) values (?,?,?,?,?)")
                    .params(me.tenantId(), id, p.points(), p.reason().strip(), me.id()).update();
            audit.record(me, "POINTS_CHANGED", id, p.points() + " " + p.reason().strip());
            return null;
        });
    }
}
