package com.retailviya.marketing;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.retailviya.platform.ApiException;
import com.retailviya.platform.CurrentUser;
import com.retailviya.platform.Permission;
import com.retailviya.platform.TenantTx;

/** Brand kit, saved posters and video storyboards, and the content calendar. Pictures are drawn in the browser. */
@RestController
@RequestMapping("/api/v1")
class DesignController {
    private static final String COLOUR = "#[0-9a-fA-F]{6}";

    record Brand(@NotNull @Pattern(regexp = COLOUR) String primaryColor, @NotNull @Pattern(regexp = COLOUR) String accentColor,
                 @NotNull @Size(max = 120) String tagline,
                 @Size(max = 300_000) @Pattern(regexp = "data:image/(png|jpeg);base64,[A-Za-z0-9+/=]+") String logo) {
    }

    record Design(@NotNull @Pattern(regexp = "POSTER|VIDEO") String kind, @NotBlank @Size(max = 120) String name,
                  @NotNull @Size(max = 20_000) String data) {
    }

    record Entry(@Size(max = 120) String campaign, @NotNull LocalDate onDate, @NotBlank @Size(max = 40) String channel,
                 @NotBlank @Size(max = 1000) String caption) {
    }

    record Done(boolean done) {
    }

    private final JdbcClient db;
    private final TenantTx tx;

    DesignController(JdbcClient db, TenantTx tx) {
        this.db = db;
        this.tx = tx;
    }

    @GetMapping("/brand")
    Map<String, Object> brand(@AuthenticationPrincipal CurrentUser me) {
        return tx.run(me.tenantId(), () -> db.sql("select primary_color, accent_color, tagline, logo from brand").query()
                .listOfRows().stream().findFirst()
                .orElseGet(() -> Map.of("primary_color", "#0f5c54", "accent_color", "#e2a100", "tagline", "")));
    }

    @PutMapping("/brand")
    void saveBrand(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody Brand b) {
        me.require(Permission.PUBLISH);
        tx.run(me.tenantId(), () -> db.sql("""
                        insert into brand(tenant_id, primary_color, accent_color, tagline, logo) values (?,?,?,?,?)
                        on conflict (tenant_id) do update set primary_color = excluded.primary_color,
                          accent_color = excluded.accent_color, tagline = excluded.tagline, logo = excluded.logo""")
                .params(Arrays.asList(me.tenantId(), b.primaryColor(), b.accentColor(), b.tagline().trim(), b.logo())).update());
    }

    @GetMapping("/designs")
    List<Map<String, Object>> designs(@AuthenticationPrincipal CurrentUser me, @RequestParam String kind) {
        return tx.run(me.tenantId(), () -> db.sql("select id, name, data from design where kind = ? order by updated_at desc limit 100")
                .param(kind).query().listOfRows());
    }

    @PostMapping("/designs")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> saveDesign(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody Design d) {
        me.require(Permission.PUBLISH);
        UUID id = UUID.randomUUID();
        return tx.run(me.tenantId(), () -> {
            db.sql("insert into design(tenant_id, id, kind, name, data) values (?,?,?,?,?)")
                    .params(me.tenantId(), id, d.kind(), d.name().trim(), d.data()).update();
            return Map.of("id", id);
        });
    }

    @DeleteMapping("/designs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteDesign(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id) {
        me.require(Permission.PUBLISH);
        remove(me, "delete from design where id = ?", id);
    }

    @GetMapping("/calendar")
    List<Map<String, Object>> calendar(@AuthenticationPrincipal CurrentUser me) {
        return tx.run(me.tenantId(), () -> db.sql("""
                select id, campaign, on_date::text as on_date, channel, caption, done from calendar_entry
                order by done, on_date limit 500""").query().listOfRows());
    }

    @PostMapping("/calendar")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> plan(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody Entry e) {
        me.require(Permission.PUBLISH);
        UUID id = UUID.randomUUID();
        return tx.run(me.tenantId(), () -> {
            db.sql("insert into calendar_entry(tenant_id, id, campaign, on_date, channel, caption) values (?,?,?,?,?,?)")
                    .params(me.tenantId(), id, e.campaign() == null ? "" : e.campaign().trim(), e.onDate(), e.channel(), e.caption().trim())
                    .update();
            return Map.of("id", id);
        });
    }

    @PutMapping("/calendar/{id}")
    void done(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id, @RequestBody Done d) {
        me.require(Permission.PUBLISH);
        tx.run(me.tenantId(), () -> {
            if (db.sql("update calendar_entry set done = ? where id = ?").params(d.done(), id).update() == 0) {
                throw ApiException.notFound("Entry not found.");
            }
            return null;
        });
    }

    @DeleteMapping("/calendar/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteEntry(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id) {
        me.require(Permission.PUBLISH);
        remove(me, "delete from calendar_entry where id = ?", id);
    }

    private void remove(CurrentUser me, String sql, UUID id) {
        tx.run(me.tenantId(), () -> {
            if (db.sql(sql).param(id).update() == 0) {
                throw ApiException.notFound("Not found.");
            }
            return null;
        });
    }
}
