package com.retailviya.storefront;

import java.util.HashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.retailviya.platform.ApiException;

/** A small per-address limit on anonymous orders and enquiries. Held in memory by this one server. */
@Component
class RateLimit {
    private static final int LIMIT = 20;
    private static final long WINDOW_MS = 600_000;
    private final Map<String, long[]> seen = new HashMap<>();

    synchronized void check(String address) {
        long now = System.currentTimeMillis();
        if (seen.size() > 10_000) {
            seen.values().removeIf(v -> now - v[0] > WINDOW_MS);
        }
        long[] entry = seen.computeIfAbsent(address, a -> new long[]{now, 0});
        if (now - entry[0] > WINDOW_MS) {
            entry[0] = now;
            entry[1] = 0;
        }
        if (++entry[1] > LIMIT) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many requests. Try again later or contact the shop.");
        }
    }
}
