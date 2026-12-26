package com.retailviya.marketing;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.retailviya.platform.ApiException;
import com.retailviya.platform.Audit;
import com.retailviya.platform.CurrentUser;
import com.retailviya.platform.Permission;
import com.retailviya.platform.TenantTx;

/** Catalogues made from chosen products, and the customer list with its consent record. */
@RestController
@RequestMapping("/api/v1")
class SharingController {
    record NewCollection(@NotBlank @Size(max = 120) String name, @NotNull @Pattern(regexp = "GRID|LIST|PRICELIST") String template,
                         @NotEmpty @Size(max = 200) List<@NotNull UUID> productIds) {
    }

    record NewCustomer(@NotBlank @Size(max = 120) String name, @NotBlank @Size(max = 20) String phone) {
    }

    record Consent(boolean granted, @NotBlank @Size(max = 200) String source) {
    }

    private final JdbcClient db;
    private final TenantTx tx;
    private final Customers customers;
    private final Audit audit;

    SharingController(JdbcClient db, TenantTx tx, Customers customers, Audit audit) {
        this.db = db;
        this.tx = tx;
        this.customers = customers;
        this.audit = audit;
    }

    @GetMapping("/collections")
    List<Map<String, Object>> collections(@AuthenticationPrincipal CurrentUser me) {
        return tx.run(me.tenantId(), () -> db.sql("""
                        select c.id, c.name, c.template, cardinality(c.product_ids) as products,
                               (select count(*) from product p where p.id = any(c.product_ids) and p.status = 'PUBLISHED') as published
                        from collection c order by c.created_at desc""").query().listOfRows());
    }

    @PostMapping("/collections")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> create(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody NewCollection c) {
        me.require(Permission.PUBLISH);
        UUID id = UUID.randomUUID();
        String ids = new HashSet<>(c.productIds()).stream().map(UUID::toString).collect(Collectors.joining(","));
        return tx.run(me.tenantId(), () -> {
            long known = db.sql("select count(*) from product where id = any(cast(string_to_array(?, ',') as uuid[]))")
                    .param(ids).query(Long.class).single();
            if (known != new HashSet<>(c.productIds()).size()) {
                throw ApiException.badRequest("Some products were not found.");
            }
            db.sql("insert into collection(tenant_id, id, name, template, product_ids) values (?,?,?,?,cast(string_to_array(?, ',') as uuid[]))")
                    .params(me.tenantId(), id, c.name().trim(), c.template(), ids).update();
            audit.record(me, "CATALOGUE_CREATED", id, c.name().trim());
            return Map.of("id", id);
        });
    }

    @DeleteMapping("/collections/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id) {
        me.require(Permission.PUBLISH);
        tx.run(me.tenantId(), () -> {
            if (db.sql("delete from collection where id = ?").param(id).update() == 0) {
                throw ApiException.notFound("Catalogue not found.");
            }
            audit.record(me, "CATALOGUE_DELETED", id, null);
            return null;
        });
    }

    /** Customer details are personal data, so only managers and owners see them. */
    @GetMapping("/customers")
    List<Map<String, Object>> list(@AuthenticationPrincipal CurrentUser me) {
        me.require(Permission.MANAGE_TASKS);
        return tx.run(me.tenantId(), () -> db.sql("""
                select c.id, c.name, c.phone, c.marketing_consent, c.created_at,
                  (select count(*) from shop_order o where o.customer_id = c.id and o.status = 'FULFILLED') as orders,
                  (select coalesce(sum(o.total), 0) from shop_order o where o.customer_id = c.id and o.status = 'FULFILLED') as spent,
                  (select max(o.created_at) from shop_order o where o.customer_id = c.id and o.status = 'FULFILLED') as last_order,
                  (select coalesce(sum(l.points), 0) from loyalty_entry l where l.customer_id = c.id) as points
                from customer c
                order by c.created_at desc limit 2000""").query().listOfRows());
    }

    @PostMapping("/customers")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> add(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody NewCustomer c) {
        me.require(Permission.MANAGE_TASKS);
        String phone = Customers.phone(c.phone());
        return tx.run(me.tenantId(), () -> Map.of("id", customers.upsert(me.tenantId(), c.name(), phone)));
    }

    @PostMapping("/customers/{id}/consent")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void consent(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id, @Valid @RequestBody Consent c) {
        me.require(Permission.MANAGE_TASKS);
        tx.run(me.tenantId(), () -> {
            if (db.sql("select count(*) from customer where id = ?").param(id).query(Long.class).single() == 0) {
                throw ApiException.notFound("Customer not found.");
            }
            customers.consent(me.tenantId(), id, c.granted(), c.source().trim(), me.id());
            audit.record(me, c.granted() ? "CONSENT_GIVEN" : "CONSENT_WITHDRAWN", id, c.source().trim());
            return null;
        });
    }
}
