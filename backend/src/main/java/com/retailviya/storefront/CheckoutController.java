package com.retailviya.storefront;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.retailviya.marketing.Customers;
import com.retailviya.platform.RateLimit;
import com.retailviya.platform.ApiException;
import com.retailviya.platform.TenantTx;

/**
 * Anonymous orders and enquiries. No money is taken: payment happens at pickup or delivery. Prices come from the
 * catalogue, never from the browser, and stock is only deducted when staff confirm the order.
 */
@RestController
@RequestMapping("/api/public/catalogue/{slug}")
class CheckoutController {
    record Line(@NotNull UUID productId, @Min(1) @Max(20) int quantity) {
    }

    record Order(@NotNull UUID requestId, @NotBlank @Size(max = 120) String name, @NotBlank @Size(max = 20) String phone,
                 @NotNull @Pattern(regexp = "PICKUP|DELIVERY") String fulfilment, @Size(max = 500) String address,
                 Boolean marketingConsent, @NotEmpty @Size(max = 30) List<@Valid @NotNull Line> lines) {
    }

    record Enquiry(@NotBlank @Size(max = 120) String name, @NotBlank @Size(max = 20) String phone, UUID productId,
                   @NotBlank @Size(max = 1000) String message) {
    }

    private final JdbcClient db;
    private final TenantTx tx;
    private final Customers customers;
    private final RateLimit limit;

    CheckoutController(JdbcClient db, TenantTx tx, Customers customers, RateLimit limit) {
        this.db = db;
        this.tx = tx;
        this.customers = customers;
        this.limit = limit;
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> order(@PathVariable String slug, @Valid @RequestBody Order o, HttpServletRequest http) {
        limit.check(http.getRemoteAddr());
        String phone = Customers.phone(o.phone());
        boolean delivery = o.fulfilment().equals("DELIVERY");
        if (delivery && (o.address() == null || o.address().isBlank())) {
            throw ApiException.badRequest("Enter the delivery address.");
        }
        Map<String, Object> shop = shop(slug);
        UUID tenant = (UUID) shop.get("id");
        if (delivery && !(Boolean) shop.get("delivery_on")) {
            throw ApiException.badRequest("This shop does not deliver. Choose pickup.");
        }
        return tx.run(tenant, () -> {
            long number = db.sql("select next_order from tenant where id = ? for update").param(tenant).query(Long.class).single();
            var repeat = db.sql("select number, total from shop_order where request_id = ?").param(o.requestId()).query().listOfRows();
            if (!repeat.isEmpty()) {
                return repeat.getFirst();
            }
            Map<UUID, Integer> wanted = new TreeMap<>();
            o.lines().forEach(l -> wanted.merge(l.productId(), l.quantity(), Integer::sum));
            boolean isNew = db.sql("select count(*) from customer where phone = ?").param(phone).query(Long.class).single() == 0;
            UUID customer = customers.upsert(tenant, o.name(), phone);
            if (db.sql("select count(*) from shop_order where customer_id = ? and status = 'NEW'").param(customer)
                    .query(Long.class).single() >= 5) {
                throw ApiException.conflict("There are already several orders waiting for this number. Please contact the shop.");
            }
            BigDecimal total = BigDecimal.ZERO;
            List<Object[]> lines = new ArrayList<>();
            for (var line : wanted.entrySet()) {
                var p = db.sql("""
                                select title, selling_price, stock_qty from product
                                where id = ? and status = 'PUBLISHED' and selling_price is not null""")
                        .param(line.getKey()).query().listOfRows().stream().findFirst()
                        .orElseThrow(() -> ApiException.badRequest("A product in your cart is no longer available."));
                if ((Integer) p.get("stock_qty") < line.getValue() || line.getValue() > 20) {
                    throw ApiException.conflict("Not enough stock of " + p.get("title") + ".");
                }
                BigDecimal price = (BigDecimal) p.get("selling_price");
                total = total.add(price.multiply(BigDecimal.valueOf(line.getValue())));
                lines.add(new Object[]{line.getKey(), p.get("title"), price, line.getValue()});
            }
            BigDecimal fee = delivery ? (BigDecimal) shop.get("delivery_fee") : BigDecimal.ZERO;
            total = total.add(fee);
            UUID id = UUID.randomUUID();
            db.sql("""
                            insert into shop_order(tenant_id, id, request_id, number, customer_id, fulfilment, address, delivery_fee, total)
                            values (?,?,?,?,?,?,?,?,?)""")
                    .params(tenant, id, o.requestId(), number, customer, o.fulfilment(), delivery ? o.address().strip() : "",
                            fee, total)
                    .update();
            for (Object[] l : lines) {
                db.sql("insert into order_line(tenant_id, order_id, product_id, title, price, quantity) values (?,?,?,?,?,?)")
                        .params(Arrays.asList(tenant, id, l[0], l[1], l[2], l[3])).update();
            }
            db.sql("update tenant set next_order = ? where id = ?").params(number + 1, tenant).update();
            // Only for a new number, so an order can never undo someone's earlier withdrawal.
            if (isNew && Boolean.TRUE.equals(o.marketingConsent())) {
                customers.consent(tenant, customer, true, "Web checkout, phone number not verified", null);
            }
            return Map.of("number", number, "total", total);
        });
    }

    @PostMapping("/enquiries")
    @ResponseStatus(HttpStatus.CREATED)
    void enquire(@PathVariable String slug, @Valid @RequestBody Enquiry e, HttpServletRequest http) {
        limit.check(http.getRemoteAddr());
        String phone = Customers.phone(e.phone());
        UUID tenant = (UUID) shop(slug).get("id");
        tx.run(tenant, () -> {
            if (db.sql("select count(*) from enquiry where not done").query(Long.class).single() >= 500) {
                throw ApiException.conflict("The shop cannot take more enquiries here. Please call.");
            }
            UUID customer = customers.upsert(tenant, e.name(), phone);
            db.sql("""
                            insert into enquiry(tenant_id, id, customer_id, product_id, message) values (?,?,?,
                              (select id from product where id = cast(? as uuid) and status = 'PUBLISHED'),?)""")
                    .params(Arrays.asList(tenant, UUID.randomUUID(), customer,
                            e.productId() == null ? null : e.productId().toString(), e.message().strip()))
                    .update();
            return null;
        });
    }

    private Map<String, Object> shop(String slug) {
        return db.sql("select id, delivery_on, delivery_fee from tenant where slug = ? and catalogue_on and store_on and not suspended")
                .param(slug).query().listOfRows().stream().findFirst()
                .orElseThrow(() -> ApiException.notFound("This shop is not taking online orders."));
    }
}
