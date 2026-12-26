package com.retailviya.platform;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, SessionService sessions) throws Exception {
        http
                // CSRF is handled by the SameSite=Strict cookie plus the mandatory custom header below.
                .csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .logout(l -> l.disable())
                .headers(h -> h
                        .contentSecurityPolicy(p -> p.policyDirectives(
                                "default-src 'self'; img-src 'self' data: blob:; style-src 'self' 'unsafe-inline'; "
                                        + "media-src 'self' blob:; frame-ancestors 'none'; base-uri 'self'"))
                        .permissionsPolicyHeader(p -> p.policy("camera=(self), microphone=(self), geolocation=(), payment=()"))
                        .referrerPolicy(r -> r.policy(
                                org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN)))
                .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> write(res, 401, "Please sign in.")))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/register").permitAll()
                        .requestMatchers("/api/public/**").permitAll()
                        // Workers authenticate with their own bearer token inside WorkerController.
                        .requestMatchers("/api/worker/**").permitAll()
                        .requestMatchers("/api/**", "/v3/api-docs/**").authenticated()
                        .anyRequest().permitAll())
                .addFilterBefore(new ApiFilter(sessions), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private static void write(HttpServletResponse res, int status, String message) throws IOException {
        res.setStatus(status);
        res.setContentType("application/problem+json");
        res.getWriter().write("{\"status\":" + status + ",\"detail\":\"" + message + "\"}");
    }

    private static final class ApiFilter extends OncePerRequestFilter {
        private final SessionService sessions;

        ApiFilter(SessionService sessions) {
            this.sessions = sessions;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                throws ServletException, IOException {
            String requestId = UUID.randomUUID().toString().substring(0, 8);
            MDC.put("requestId", requestId);
            res.setHeader("X-Request-Id", requestId);
            try {
                boolean mutating = !List.of("GET", "HEAD", "OPTIONS").contains(req.getMethod());
                if (mutating && req.getRequestURI().startsWith("/api/")
                        && !"retailviya".equals(req.getHeader("X-Requested-With"))) {
                    write(res, 403, "Missing X-Requested-With header.");
                    return;
                }
                if (req.getCookies() != null) {
                    for (Cookie cookie : req.getCookies()) {
                        if (SessionService.COOKIE.equals(cookie.getName())) {
                            sessions.find(cookie.getValue()).ifPresent(user -> SecurityContextHolder.getContext()
                                    .setAuthentication(new UsernamePasswordAuthenticationToken(user, null,
                                            List.of(new SimpleGrantedAuthority("ROLE_" + user.role())))));
                        }
                    }
                }
                chain.doFilter(req, res);
            } finally {
                MDC.remove("requestId");
            }
        }
    }
}
