package com.personalfinancehub.investment.price.provider;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Sliding one-minute window that keeps calls to a provider under its free-plan limit.
 */
public class MinuteRateLimiter {

    private final int permitsPerMinute;
    private final Clock clock;
    private final Deque<Instant> calls = new ArrayDeque<>();

    public MinuteRateLimiter(int permitsPerMinute, Clock clock) {
        this.permitsPerMinute = permitsPerMinute;
        this.clock = clock;
    }

    /** Takes a permit if one is free; a limit of 0 or less means unlimited. */
    public synchronized boolean tryAcquire() {
        if (permitsPerMinute <= 0) {
            return true;
        }
        Instant now = clock.instant();
        Instant windowStart = now.minusSeconds(60);
        while (!calls.isEmpty() && !calls.peekFirst().isAfter(windowStart)) {
            calls.pollFirst();
        }
        if (calls.size() >= permitsPerMinute) {
            return false;
        }
        calls.addLast(now);
        return true;
    }
}
