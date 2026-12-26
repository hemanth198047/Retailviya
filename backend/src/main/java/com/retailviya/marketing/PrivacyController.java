package com.retailviya.marketing;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.retailviya.platform.ApiException;
import com.retailviya.platform.Audit;
import com.retailviya.platform.CurrentUser;
import com.retailviya.platform.Permission;
import com.retailviya.platform.TenantTx;

/** The shop's own privacy notice, and what it needs to answer a customer who asks about their data. */
@RestController
class PrivacyController {
    record Notice(@NotNull @Size(max = 4000) String text) {
    }

    private final JdbcClient db;
    private final TenantTx tx;
    private final Audit audit;

    PrivacyController(JdbcClient db, TenantTx tx, Audit audit) {
        this.db = db;
        this.tx = tx;
        this.audit = audit;
    }

    @GetMapping("/api/v1/privacy")
    Map<String, Object> notice(@AuthenticationPrincipal CurrentUser me) {
        return db.sql("select privacy_notice as text from tenant where id = ?").param(me.tenantId()).query().singleRow();
    }

    @PutMapping("/api/v1/privacy")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void save(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody Notice notice) {
        me.require(Permission.MANAGE_BUSINESS);
        tx.run(me.tenantId(), () -> {
            db.sql("update tenant set privacy_notice = ? where id = ?").params(notice.text().strip(), me.tenantId()).update();
            audit.record(me, "PRIVACY_NOTICE_CHANGED", me.tenantId(), "");
            return null;
        });
    }

    @GetMapping("/api/public/catalogue/{slug}/privacy")
    Map<String, Object> publicNotice(@PathVariable String slug) {
        return db.sql("select privacy_notice as text from tenant where slug = ? and catalogue_on and not suspended").param(slug)
                .query().listOfRows().stream().findFirst()
                .orElseThrow(() -> ApiException.notFound("This catalogue is not available."));
    }

    @GetMapping("/api/v1/customers/{id}/export")
    Map<String, Object> export(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id) {
        me.require(Permission.MANAGE_BUSINESS);
        return tx.run(me.tenantId(), () -> {
            var out = new LinkedHashMap<String, Object>();
            out.put("customer", one(id));
            out.put("consent", db.sql("select granted, source, at from consent_event where customer_id = ? order by at")
                    .param(id).query().listOfRows());
            out.put("orders", db.sql("select number, status, fulfilment, address, total, created_at from shop_order "
                    + "where customer_id = ? order by number").param(id).query().listOfRows());
            out.put("enquiries", db.sql("select message, at from enquiry where customer_id = ? order by at").param(id)
                    .query().listOfRows());
            out.put("points", db.sql("select * from loyalty_entry where customer_id = ?").param(id).query().listOfRows());
            audit.record(me, "CUSTOMER_EXPORTED", id, "");
            return out;
        });
    }

    /** Removes what identifies the person. Order amounts stay, for the shop's accounts. */
    @PostMapping("/api/v1/customers/{id}/erase")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void erase(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id) {
        me.require(Permission.MANAGE_BUSINESS);
        tx.run(me.tenantId(), () -> {
            one(id);
            db.sql("update customer set name = 'Removed customer', phone = ?, marketing_consent = false where id = ?")
                    .params("removed-" + id, id).update();
            db.sql("update shop_order set address = '' where customer_id = ?").param(id).update();
            db.sql("update enquiry set message = '', done = true where customer_id = ?").param(id).update();
            audit.record(me, "CUSTOMER_ERASED", id, "");
            return null;
        });
    }

    private Map<String, Object> one(UUID id) {
        return db.sql("select name, phone, marketing_consent, created_at from customer where id = ?").param(id).query()
                .listOfRows().stream().findFirst().orElseThrow(() -> ApiException.notFound("Customer not found."));
    }
}
