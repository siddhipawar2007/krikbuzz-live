package com.krikbuzz.util;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/** Sliding-window limiter, per process. Use a shared store (Redis) when running several instances. */
public final class RateLimiter {

    private final int limit;
    private final long windowMillis;
    private final LongSupplier clock;
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public RateLimiter(int limit, long windowMillis, LongSupplier clock) {
        this.limit = limit;
        this.windowMillis = windowMillis;
        this.clock = clock;
    }

    public boolean tryAcquire(String key) {
        boolean[] allowed = new boolean[1];
        hits.compute(key, (k, q) -> {
            Deque<Long> queue = q == null ? new ArrayDeque<>() : q;
            long now = clock.getAsLong();
            while (!queue.isEmpty() && now - queue.peekFirst() >= windowMillis) queue.pollFirst();
            if (queue.size() < limit) { queue.addLast(now); allowed[0] = true; }
            return queue;
        });
        return allowed[0];
    }

    /** Drops idle keys so the map does not grow for ever. */
    public void purge() {
        long now = clock.getAsLong();
        hits.keySet().forEach(k -> hits.computeIfPresent(k,
                (key, q) -> q.isEmpty() || now - q.peekLast() >= windowMillis ? null : q));
    }
}
