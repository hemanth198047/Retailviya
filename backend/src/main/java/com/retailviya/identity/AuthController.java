package com.retailviya.identity;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.retailviya.platform.ApiException;
import com.retailviya.platform.AppProperties;
import com.retailviya.platform.CurrentUser;
import com.retailviya.platform.SessionService;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

@RestController
@RequestMapping("/api/v1/auth")
class AuthController {
    private static final int MAX_ATTEMPTS = 5;

    record Register(@NotBlank @Size(max = 120) String businessName, @NotBlank @Size(max = 120) String fullName,
                    @NotBlank @Email String email, @Size(min = 10, max = 72) @NotBlank String password) {
    }

    record Login(@NotBlank String email, @NotBlank @Size(max = 72) String password) {
    }

    private final JdbcClient db;
    private final PasswordEncoder passwords;
    private final SessionService sessions;
    private final AppProperties props;
    private final TransactionTemplate tx;
    private final String dummyHash;

    AuthController(JdbcClient db, PasswordEncoder passwords, SessionService sessions, AppProperties props,
                   TransactionTemplate tx) {
        this.db = db;
        this.passwords = passwords;
        this.sessions = sessions;
        this.props = props;
        this.tx = tx;
        this.dummyHash = passwords.encode("timing-equaliser");
    }

    @PostMapping("/register")
    ResponseEntity<Map<String, Object>> register(@Valid @RequestBody Register body) {
        if (!props.allowRegistration()) {
            throw ApiException.forbidden("Registration is closed on this server.");
        }
        UUID tenantId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        String email = body.email().trim().toLowerCase(Locale.ROOT);
        tx.executeWithoutResult(s -> {
            if (db.sql("select count(*) from app_user where lower(email) = ?").param(email).query(Long.class).single() > 0) {
                throw ApiException.conflict("An account with that email already exists.");
            }
            db.sql("insert into tenant(id, name, slug) values (?,?,?)")
                    .params(tenantId, body.businessName().trim(), slug(body.businessName()) + "-" + tenantId.toString().substring(0, 6))
                    .update();
            db.sql("insert into app_user(id, tenant_id, email, full_name, password_hash, role) values (?,?,?,?,?,'OWNER')")
                    .params(userId, tenantId, email, body.fullName().trim(), passwords.encode(body.password()))
                    .update();
        });
        return signedIn(userId, HttpStatus.CREATED);
    }

    @PostMapping("/login")
    ResponseEntity<Map<String, Object>> login(@Valid @RequestBody Login body) {
        record Row(UUID id, String hash, boolean active, boolean locked) {
        }
        Row row = db.sql("""
                        select id, password_hash, active, coalesce(locked_until > now(), false) as locked
                        from app_user where lower(email) = ?""")
                .param(body.email().trim().toLowerCase(Locale.ROOT))
                .query((rs, n) -> new Row(rs.getObject("id", UUID.class), rs.getString("password_hash"),
                        rs.getBoolean("active"), rs.getBoolean("locked")))
                .optional().orElse(null);
        boolean matches = passwords.matches(body.password(), row == null ? dummyHash : row.hash());
        if (row != null && row.locked()) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts. Try again in 15 minutes.");
        }
        if (row == null || !matches || !row.active()) {
            if (row != null) {
                db.sql("""
                        update app_user set
                          locked_until = case when failed_attempts + 1 >= ? then now() + interval '15 minutes' end,
                          failed_attempts = case when failed_attempts + 1 >= ? then 0 else failed_attempts + 1 end
                        where id = ?""").params(MAX_ATTEMPTS, MAX_ATTEMPTS, row.id()).update();
            }
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Wrong email or password.");
        }
        db.sql("update app_user set failed_attempts = 0, locked_until = null where id = ?").param(row.id()).update();
        return signedIn(row.id(), HttpStatus.OK);
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(@CookieValue(name = SessionService.COOKIE) String token) {
        sessions.revoke(token);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, sessions.cookie("").toString()).build();
    }

    @GetMapping("/me")
    Map<String, Object> me(@AuthenticationPrincipal CurrentUser user) {
        var business = db.sql("select name, slug, currency, time_zone, whatsapp, catalogue_on from tenant where id = ?")
                .param(user.tenantId()).query().singleRow();
        return Map.of("id", user.id(), "fullName", user.fullName(), "email", user.email(), "role", user.role(),
                "permissions", user.role().permissions(), "business", business);
    }

    private ResponseEntity<Map<String, Object>> signedIn(UUID userId, HttpStatus status) {
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, sessions.cookie(sessions.create(userId)).toString())
                .body(Map.of("id", userId));
    }

    private static String slug(String name) {
        String s = Normalizer.normalize(name, Normalizer.Form.NFKD).toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        return s.isEmpty() ? "store" : s.substring(0, Math.min(s.length(), 40));
    }
}
