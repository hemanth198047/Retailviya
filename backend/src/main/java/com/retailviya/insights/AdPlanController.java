package com.retailviya.insights;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.retailviya.platform.ApiException;
import com.retailviya.platform.Audit;
import com.retailviya.platform.CurrentUser;
import com.retailviya.platform.Permission;
import com.retailviya.platform.TenantTx;

/** A record of intended advertising. The owner approves a budget; this system never places an ad or spends money. */
@RestController
@RequestMapping("/api/v1/ads")
class AdPlanController {
    record Plan(@NotBlank @Size(max = 120) String name, @NotBlank @Size(max = 60) String platform, UUID productId,
                @NotBlank @Size(max = 1000) String copy, @NotNull @DecimalMin("1") @Digits(integer = 8, fraction = 2) BigDecimal budget,
                @NotNull LocalDate startsOn, @NotNull LocalDate endsOn) {
    }

    record Step(@NotNull @Pattern(regexp = "APPROVE|FINISH|CANCEL") String action,
                @DecimalMin("0") @Digits(integer = 8, fraction = 2) BigDecimal spent, @Min(0) Integer enquiries, @Min(0) Integer orders) {
    }

    private final JdbcClient db;
    private final TenantTx tx;
    private final Audit audit;

    AdPlanController(JdbcClient db, TenantTx tx, Audit audit) {
        this.db = db;
        this.tx = tx;
        this.audit = audit;
    }

    @GetMapping
    List<Map<String, Object>> list(@AuthenticationPrincipal CurrentUser me) {
        me.require(Permission.MANAGE_TASKS);
        return tx.run(me.tenantId(), () -> db.sql("""
                select id, name, platform, product_id, copy, budget, starts_on::text as starts_on, ends_on::text as ends_on,
                       status, spent, enquiries, orders from ad_plan order by created_at desc limit 100""").query().listOfRows());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> create(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody Plan p) {
        me.require(Permission.MANAGE_TASKS);
        if (p.endsOn().isBefore(p.startsOn())) {
            throw ApiException.badRequest("The end date is before the start date.");
        }
        UUID id = UUID.randomUUID();
        return tx.run(me.tenantId(), () -> {
            db.sql("""
                            insert into ad_plan(tenant_id, id, name, platform, product_id, copy, budget, starts_on, ends_on)
                            values (?,?,?,?, cast(? as uuid), ?,?,?,?)""")
                    .params(me.tenantId(), id, p.name().strip(), p.platform().strip(),
                            p.productId() == null ? null : p.productId().toString(), p.copy().strip(), p.budget(), p.startsOn(),
                            p.endsOn())
                    .update();
            audit.record(me, "AD_PLANNED", id, p.budget().toPlainString());
            return Map.of("id", id);
        });
    }

    @PostMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void act(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id, @Valid @RequestBody Step step) {
        me.require(step.action().equals("APPROVE") ? Permission.MANAGE_BUSINESS : Permission.MANAGE_TASKS);
        tx.run(me.tenantId(), () -> {
            int changed = switch (step.action()) {
                case "APPROVE" -> db.sql("""
                                update ad_plan set status = 'APPROVED', approved_by = ?, approved_at = now()
                                where id = ? and status = 'DRAFT'""").params(me.id(), id).update();
                case "CANCEL" -> db.sql("update ad_plan set status = 'CANCELLED' where id = ? and status in ('DRAFT','APPROVED')")
                        .param(id).update();
                default -> {
                    if (step.spent() == null) {
                        throw ApiException.badRequest("Enter what was actually spent.");
                    }
                    yield db.sql("update ad_plan set status = 'FINISHED', spent = ?, enquiries = ?, orders = ? "
                                    + "where id = ? and status = 'APPROVED'")
                            .params(step.spent(), step.enquiries(), step.orders(), id).update();
                }
            };
            if (changed == 0) {
                throw ApiException.conflict("This plan has moved on. Reload the page.");
            }
            audit.record(me, "AD_" + step.action(), id, "");
            return null;
        });
    }
}
