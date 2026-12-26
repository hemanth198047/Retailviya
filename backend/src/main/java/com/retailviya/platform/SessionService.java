package com.retailviya.platform;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import org.springframework.http.ResponseCookie;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Opaque, revocable server-side sessions. Only the hash of a token is stored. */
@Service
public class SessionService {
    public static final String COOKIE = "rv_session";
    private final JdbcClient db;
    private final AppProperties props;
    private final SecureRandom random = new SecureRandom();

    SessionService(JdbcClient db, AppProperties props) {
        this.db = db;
        this.props = props;
    }

    public String create(UUID userId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        db.sql("delete from user_session where expires_at < now()").update();
        db.sql("insert into user_session(token_hash, user_id, expires_at) values (?,?, now() + make_interval(hours => ?))")
                .params(sha256(token), userId, props.sessionHours()).update();
        return token;
    }

    public Optional<CurrentUser> find(String token) {
        return db.sql("""
                        select u.id, u.tenant_id, u.role, u.full_name, u.email from user_session s
                        join app_user u on u.id = s.user_id join tenant t on t.id = u.tenant_id
                        where s.token_hash = ? and s.expires_at > now() and u.active and not t.suspended""")
                .param(sha256(token))
                .query((rs, n) -> new CurrentUser(rs.getObject("id", UUID.class), rs.getObject("tenant_id", UUID.class),
                        Role.valueOf(rs.getString("role")), rs.getString("full_name"), rs.getString("email")))
                .optional();
    }

    public void revoke(String token) {
        db.sql("delete from user_session where token_hash = ?").param(sha256(token)).update();
    }

    public void revokeAll(UUID userId) {
        db.sql("delete from user_session where user_id = ?").param(userId).update();
    }

    public ResponseCookie cookie(String token) {
        return ResponseCookie.from(COOKIE, token).httpOnly(true).secure(props.cookieSecure()).sameSite("Strict").path("/")
                .maxAge(token.isEmpty() ? Duration.ZERO : Duration.ofHours(props.sessionHours())).build();
    }

    public static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
