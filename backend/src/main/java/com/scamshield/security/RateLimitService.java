package com.scamshield.security;

import com.scamshield.common.ApiException;
import com.scamshield.config.AppProperties;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Simple in-memory sliding-window rate limiter per authenticated user.
 *
 * Interview note:
 * This works cleanly for a single Spring Boot instance. If you scale to
 * multiple replicas behind a load balancer, replace the ConcurrentHashMap
 * with Redis so all instances share the same request counters.
 */
@Service
public class RateLimitService {

    private static final long WINDOW_SECONDS = 60L;

    private final int maxScansPerMinute;
    private final ConcurrentHashMap<UUID, Deque<Instant>> requestLog = new ConcurrentHashMap<>();

    public RateLimitService(AppProperties properties) {
        this.maxScansPerMinute = Math.max(1, properties.rateLimit().scansPerMinute());
    }

    public void checkScanAllowed(UUID userId) {
        Instant now = Instant.now();
        Instant cutoff = now.minusSeconds(WINDOW_SECONDS);

        Deque<Instant> timestamps = requestLog.computeIfAbsent(userId, ignored -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxScansPerMinute) {
                throw new ApiException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "Rate limit exceeded. Please wait a minute before scanning more messages."
                );
            }
            timestamps.addLast(now);
        }
    }
}
