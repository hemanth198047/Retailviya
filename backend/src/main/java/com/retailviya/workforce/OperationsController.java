package com.retailviya.workforce;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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

/** Assignments, dashboard numbers and export. All figures are counted from stored rows. */
@RestController
@RequestMapping("/api/v1")
class OperationsController {
    record NewTask(@NotBlank @Size(max = 200) String title, @Size(max = 60) String locationCode, @NotNull UUID assigneeId,
                   @Min(1) Integer targetCount, LocalDate dueDate) {
    }

    record TaskState(@NotNull @Pattern(regexp = "OPEN|DONE|CANCELLED") String status) {
    }

    private final JdbcClient db;
    private final TenantTx tx;
    private final Audit audit;

    OperationsController(JdbcClient db, TenantTx tx, Audit audit) {
        this.db = db;
        this.tx = tx;
        this.audit = audit;
    }

    @GetMapping("/dashboard")
    Map<String, Object> dashboard(@AuthenticationPrincipal CurrentUser me) {
        return tx.run(me.tenantId(), () -> {
            var totals = db.sql("""
                    select count(*) as total,
                      count(*) filter (where status = 'DRAFT') as draft,
                      count(*) filter (where status = 'VERIFICATION_PENDING') as verification_pending,
                      count(*) filter (where status = 'CORRECTION_REQUIRED') as correction_required,
                      count(*) filter (where status = 'APPROVED') as approved,
                      count(*) filter (where status = 'PUBLISHED') as published,
                      count(*) filter (where status <> 'ARCHIVED' and selling_price is null) as missing_price,
                      count(*) filter (where status <> 'ARCHIVED' and title = '') as missing_title,
                      count(*) filter (where status <> 'ARCHIVED' and not exists
                          (select 1 from product_image i where i.product_id = p.id)) as missing_photo
                    from product p""").query().singleRow();
            // "Today" follows the business time zone.
            var team = !me.can(Permission.MANAGE_TASKS) ? List.of() : db.sql("""
                            select u.full_name,
                              count(p.id) filter (where (p.created_at at time zone t.time_zone)::date = (now() at time zone t.time_zone)::date) as captured_today,
                              count(p.id) as captured,
                              count(p.id) filter (where p.status in ('APPROVED','PUBLISHED')) as approved,
                              count(p.id) filter (where p.status = 'CORRECTION_REQUIRED') as to_correct
                            from app_user u join tenant t on t.id = u.tenant_id
                            left join product p on p.created_by = u.id
                            where u.tenant_id = ? group by u.id, u.full_name order by u.full_name""")
                    .param(me.tenantId()).query().listOfRows();
            return Map.of("totals", totals, "team", team);
        });
    }

    @GetMapping("/tasks")
    List<Map<String, Object>> tasks(@AuthenticationPrincipal CurrentUser me) {
        boolean all = me.can(Permission.MANAGE_TASKS);
        return tx.run(me.tenantId(), () -> db.sql("""
                        select w.id, w.title, w.location_code, w.target_count, w.due_date, w.status, u.full_name as assignee
                        from work_task w join app_user u on u.id = w.assignee_id
                        where (cast(? as boolean) or w.assignee_id = ?) and w.status <> 'CANCELLED'
                        order by w.status desc, w.due_date nulls last, w.created_at""")
                .params(all, me.id()).query().listOfRows());
    }

    @PostMapping("/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> addTask(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody NewTask t) {
        me.require(Permission.MANAGE_TASKS);
        UUID id = UUID.randomUUID();
        return tx.run(me.tenantId(), () -> {
            long member = db.sql("select count(*) from app_user where id = ? and tenant_id = ? and active")
                    .params(t.assigneeId(), me.tenantId()).query(Long.class).single();
            if (member == 0) {
                throw ApiException.badRequest("Unknown employee.");
            }
            db.sql("""
                            insert into work_task(tenant_id, id, title, location_code, assignee_id, target_count, due_date)
                            values (?,?,?,?,?,?,?)""")
                    .params(Arrays.asList(me.tenantId(), id, t.title().trim(), t.locationCode(), t.assigneeId(),
                            t.targetCount(), t.dueDate()))
                    .update();
            audit.record(me, "TASK_ASSIGNED", id, t.title());
            return Map.of("id", id);
        });
    }

    @PatchMapping("/tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setTask(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id, @Valid @RequestBody TaskState s) {
        tx.run(me.tenantId(), () -> {
            int n = db.sql("update work_task set status = ? where id = ? and (cast(? as boolean) or assignee_id = ?)")
                    .params(s.status(), id, me.can(Permission.MANAGE_TASKS), me.id()).update();
            if (n == 0) {
                throw ApiException.notFound("Task not found.");
            }
            audit.record(me, "TASK_" + s.status(), id, null);
            return null;
        });
    }

    @GetMapping("/export/products.csv")
    ResponseEntity<String> export(@AuthenticationPrincipal CurrentUser me) {
        me.require(Permission.REVIEW);
        return tx.run(me.tenantId(), () -> {
            StringBuilder csv = new StringBuilder(
                    "sku,barcode,title,description,category,mrp,selling_price,cost_price,quantity,location,status\r\n");
            db.sql("""
                    select p.sku, p.barcode, p.title, p.description, c.name, p.mrp, p.selling_price, p.cost_price,
                           p.stock_qty, p.location_code, p.status
                    from product p left join category c on c.id = p.category_id order by p.sku""")
                    .query(rs -> {
                        for (int i = 1; i <= 11; i++) {
                            csv.append(i > 1 ? "," : "").append(cell(rs.getString(i)));
                        }
                        csv.append("\r\n");
                    });
            audit.record(me, "PRODUCTS_EXPORTED", null, null);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, "text/csv; charset=utf-8")
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=products.csv")
                    .body(csv.toString());
        });
    }

    /** Quotes a CSV cell and defuses values a spreadsheet would run as a formula. */
    static String cell(String value) {
        if (value == null) {
            return "";
        }
        if (!value.isEmpty() && "=+-@\t\r".indexOf(value.charAt(0)) >= 0) {
            value = "'" + value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
