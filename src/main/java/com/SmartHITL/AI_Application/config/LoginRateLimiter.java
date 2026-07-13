package com.SmartHITL.AI_Application.config;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple in-memory rate limiter for login attempts.
 * Blocks an IP after 5 failed attempts within 10 minutes.
 * No external dependency required — uses ConcurrentHashMap.
 *
 * Rules:
 *   - Max 5 failed attempts per IP per 10-minute window
 *   - On 6th attempt → blocked for 15 minutes
 *   - Successful login resets the counter for that IP
 */
@Component
public class LoginRateLimiter {

    private static final int    MAX_ATTEMPTS      = 5;
    private static final long   WINDOW_MS         = 10 * 60 * 1000L;  // 10 minutes
    private static final long   BLOCK_DURATION_MS = 15 * 60 * 1000L;  // 15 minutes

    private record AttemptRecord(int count, long windowStart, long blockedUntil) {}

    private final Map<String, AttemptRecord> attempts = new ConcurrentHashMap<>();

    /**
     * Call this BEFORE processing a login request.
     * @throws RuntimeException if the IP is currently rate-limited.
     */
    public void checkLimit(String ip) {
        long now = Instant.now().toEpochMilli();
        AttemptRecord record = attempts.get(ip);

        if (record == null) return; // No history — allow

        // Currently blocked?
        if (record.blockedUntil() > now) {
            long secondsLeft = (record.blockedUntil() - now) / 1000;
            throw new RuntimeException(
                    "TOO_MANY_ATTEMPTS: Too many failed login attempts. " +
                            "Please try again in " + secondsLeft + " seconds."
            );
        }

        // Window expired — reset
        if ((now - record.windowStart()) > WINDOW_MS) {
            attempts.remove(ip);
        }
    }

    /**
     * Call this after a FAILED login attempt.
     */
    public void recordFailure(String ip) {
        long now = Instant.now().toEpochMilli();
        AttemptRecord record = attempts.getOrDefault(ip, new AttemptRecord(0, now, 0));

        // If window expired, start a fresh window
        if ((now - record.windowStart()) > WINDOW_MS) {
            record = new AttemptRecord(0, now, 0);
        }

        int newCount = record.count() + 1;
        long blockedUntil = newCount >= MAX_ATTEMPTS
                ? now + BLOCK_DURATION_MS
                : record.blockedUntil();

        attempts.put(ip, new AttemptRecord(newCount, record.windowStart(), blockedUntil));
    }

    /**
     * Call this after a SUCCESSFUL login — clears the counter.
     */
    public void recordSuccess(String ip) {
        attempts.remove(ip);
    }
}