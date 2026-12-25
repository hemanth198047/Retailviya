package com.retailviya.identity;

import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.retailviya.platform.ApiException;
import com.retailviya.platform.Audit;
import com.retailviya.platform.CurrentUser;
import com.retailviya.platform.Permission;
import com.retailviya.platform.Role;
import com.retailviya.platform.SessionService;
import com.retailviya.platform.TenantTx;

@RestController
@RequestMapping("/api/v1")
class TeamController {
    record NewUser(@NotBlank @Size(max = 120) String fullName, @NotBlank @Email String email,
                   @NotBlank @Size(min = 10, max = 72) String password, @NotNull Role role) {
    }

    record UserState(boolean active) {
    }

    record Business(@NotBlank @Size(max = 120) String name, @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
                    @NotBlank String timeZone, @Pattern(regexp = "|[1-9][0-9]{7,14}") String whatsapp,
                    boolean catalogueOn) {
    }

    private final JdbcClient db;
    private final PasswordEncoder passwords;
    private final SessionService sessions;
    private final TenantTx tx;
    private final Audit audit;

    TeamController(JdbcClient db, PasswordEncoder passwords, SessionService sessions, TenantTx tx, Audit audit) {
        this.db = db;
        this.passwords = passwords;
        this.sessions = sessions;
        this.tx = tx;
        this.audit = audit;
    }

    @GetMapping("/users")
    List<Map<String, Object>> list(@AuthenticationPrincipal CurrentUser me) {
        me.require(Permission.MANAGE_TASKS);
        return db.sql("select id, full_name, email, role, active from app_user where tenant_id = ? order by full_name")
                .param(me.tenantId()).query().listOfRows();
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> add(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody NewUser body) {
        me.require(Permission.MANAGE_USERS);
        UUID id = UUID.randomUUID();
        String email = body.email().trim().toLowerCase(Locale.ROOT);
        return tx.run(me.tenantId(), () -> {
            if (db.sql("select count(*) from app_user where lower(email) = ?").param(email).query(Long.class).single() > 0) {
                throw ApiException.conflict("An account with that email already exists.");
            }
            db.sql("insert into app_user(id, tenant_id, email, full_name, password_hash, role) values (?,?,?,?,?,?)")
                    .params(id, me.tenantId(), email, body.fullName().trim(), passwords.encode(body.password()),
                            body.role().name())
                    .update();
            audit.record(me, "USER_ADDED", id, body.role().name());
            return Map.of("id", id);
        });
    }

    @PatchMapping("/users/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setActive(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id, @RequestBody UserState body) {
        me.require(Permission.MANAGE_USERS);
        if (id.equals(me.id())) {
            throw ApiException.badRequest("You cannot deactivate your own account.");
        }
        tx.run(me.tenantId(), () -> {
            int n = db.sql("update app_user set active = ? where id = ? and tenant_id = ?")
                    .params(body.active(), id, me.tenantId()).update();
            if (n == 0) {
                throw ApiException.notFound("User not found.");
            }
            if (!body.active()) {
                sessions.revokeAll(id);
            }
            audit.record(me, body.active() ? "USER_ACTIVATED" : "USER_DEACTIVATED", id, null);
            return null;
        });
    }

    @PutMapping("/business")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void business(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody Business b) {
        me.require(Permission.MANAGE_BUSINESS);
        if (!ZoneId.getAvailableZoneIds().contains(b.timeZone())) {
            throw ApiException.badRequest("Unknown time zone.");
        }
        tx.run(me.tenantId(), () -> {
            db.sql("update tenant set name=?, currency=?, time_zone=?, whatsapp=nullif(?,''), catalogue_on=? where id=?")
                    .params(b.name().trim(), b.currency(), b.timeZone(), b.whatsapp() == null ? "" : b.whatsapp(),
                            b.catalogueOn(), me.tenantId())
                    .update();
            audit.record(me, "BUSINESS_UPDATED", me.tenantId(), "catalogueOn=" + b.catalogueOn());
            return null;
        });
    }
}
