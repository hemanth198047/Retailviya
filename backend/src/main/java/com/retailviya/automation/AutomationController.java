package com.retailviya.automation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.retailviya.platform.Audit;
import com.retailviya.platform.CurrentUser;
import com.retailviya.platform.Permission;
import com.retailviya.platform.TenantTx;

/** Rules that turn something needing attention into a task for the owner. Nothing is sent outside the system. */
@RestController
@RequestMapping("/api/v1")
class AutomationController {
    enum Kind {
        LOW_STOCK("Make a task when a published product has 2 or fewer left", """
                select 'LOW_STOCK:' || id as key, 'Restock ' || sku || ' ' || title as title from product
                where status = 'PUBLISHED' and stock_qty <= 2"""),
        WAITING_ENQUIRY("Make a task when a customer question has waited a day", """
                select 'ENQUIRY:' || e.id as key, 'Reply to ' || c.name as title from enquiry e
                join customer c on c.id = e.customer_id where not e.done and e.at < now() - interval '1 day'"""),
        NEW_ORDER("Make a task for each order waiting to be confirmed", """
                select 'ORDER:' || id as key, 'Confirm order ' || number as title from shop_order where status = 'NEW'""");

        private final String label;
        private final String finds;

        Kind(String label, String finds) {
            this.label = label;
            this.finds = finds;
        }
    }

    record Toggle(@NotNull Boolean enabled) {
    }

    @Configuration
    @EnableScheduling
    static class Scheduling {
    }

    private static final Logger log = LoggerFactory.getLogger(AutomationController.class);
    private final JdbcClient db;
    private final TenantTx tx;
    private final Audit audit;

    AutomationController(JdbcClient db, TenantTx tx, Audit audit) {
        this.db = db;
        this.tx = tx;
        this.audit = audit;
    }

    @GetMapping("/automations")
    List<Map<String, Object>> list(@AuthenticationPrincipal CurrentUser me) {
        me.require(Permission.MANAGE_TASKS);
        return tx.run(me.tenantId(), () -> {
            var on = db.sql("select kind from automation").query(String.class).set();
            return java.util.Arrays.stream(Kind.values())
                    .map(k -> Map.<String, Object>of("kind", k.name(), "label", k.label, "enabled", on.contains(k.name())))
                    .toList();
        });
    }

    @PutMapping("/automations/{kind}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void set(@AuthenticationPrincipal CurrentUser me, @PathVariable Kind kind, @RequestBody @jakarta.validation.Valid Toggle body) {
        me.require(Permission.MANAGE_BUSINESS);
        tx.run(me.tenantId(), () -> {
            db.sql(body.enabled() ? "insert into automation(tenant_id, kind) values (?,?) on conflict do nothing"
                    : "delete from automation where tenant_id = ? and kind = ?").params(me.tenantId(), kind.name()).update();
            audit.record(me, "AUTOMATION_CHANGED", me.tenantId(), kind.name() + " " + body.enabled());
            return null;
        });
    }

    @PostMapping("/automations/run")
    Map<String, Object> runNow(@AuthenticationPrincipal CurrentUser me) {
        me.require(Permission.MANAGE_TASKS);
        return Map.of("created", apply(me.tenantId()));
    }

    /** What the business uses against what its plan allows. */
    @GetMapping("/plan")
    Map<String, Object> plan(@AuthenticationPrincipal CurrentUser me) {
        me.require(Permission.MANAGE_TASKS);
        return tx.run(me.tenantId(), () -> {
            var out = new LinkedHashMap<>(db.sql("select plan, max_users, max_products, max_ai_jobs from tenant where id = ?")
                    .param(me.tenantId()).query().singleRow());
            out.putAll(db.sql("""
                    select (select count(*) from app_user where tenant_id = ? and active) as users,
                           (select count(*) from product) as products,
                           (select count(*) from ai_job where created_at >= date_trunc('month', now())) as ai_jobs""")
                    .param(me.tenantId()).query().singleRow());
            return out;
        });
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT5M")
    void scheduled() {
        for (UUID tenant : db.sql("select id from tenant where not suspended").query(UUID.class).list()) {
            try {
                apply(tenant);
            } catch (RuntimeException e) {
                log.warn("Automation failed for one business", e);
            }
        }
    }

    private int apply(UUID tenantId) {
        return tx.run(tenantId, () -> {
            var owner = db.sql("select id from app_user where tenant_id = ? and role = 'OWNER' and active order by created_at limit 1")
                    .param(tenantId).query(UUID.class).optional();
            if (owner.isEmpty()) {
                return 0;
            }
            int created = 0;
            for (String name : db.sql("select kind from automation").query(String.class).list()) {
                // A closed task is not raised again for three days.
                created += db.sql("""
                                insert into work_task(tenant_id, id, title, assignee_id, auto_key)
                                select ?, gen_random_uuid(), left(f.title, 200), ?, f.key from (%s) f
                                where not exists (select 1 from work_task w where w.auto_key = f.key
                                  and (w.status = 'OPEN' or w.created_at > now() - interval '3 days'))
                                limit 50 on conflict do nothing""".formatted(Kind.valueOf(name).finds))
                        .params(tenantId, owner.get()).update();
            }
            return created;
        });
    }
}
