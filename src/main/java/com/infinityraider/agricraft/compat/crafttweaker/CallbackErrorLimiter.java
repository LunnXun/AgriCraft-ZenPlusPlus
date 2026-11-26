package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.core.AgriCore;
import crafttweaker.CraftTweakerAPI;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Rate-limits repeated runtime callback error logs per (scope, eventType, origin) key
 * so large farms cannot flood server logs on random ticks.
 */
final class CallbackErrorLimiter {
    private static final int FULL_LOG_THRESHOLD = 3;

    private final Map<String, AtomicLong> counts = new ConcurrentHashMap<>();
    private final AtomicLong totalReported = new AtomicLong();
    private final AtomicLong totalEmitted = new AtomicLong();

    void report(String scope, String eventType, String origin, Throwable error) {
        totalReported.incrementAndGet();
        String key = scope + "|" + eventType + "|" + (origin == null ? "unknown" : origin);
        long count = counts.computeIfAbsent(key, ignored -> new AtomicLong()).incrementAndGet();
        if (!shouldEmit(count)) {
            return;
        }
        totalEmitted.incrementAndGet();
        String summary = error.getMessage() == null ? error.getClass().getSimpleName()
                : error.getClass().getSimpleName() + ": " + error.getMessage();
        String location = origin == null || origin.isEmpty() ? "" : " (" + origin + ")";
        String message;
        if (count <= FULL_LOG_THRESHOLD) {
            message = "Crop callback failed [" + eventType + " @ " + scope + "]" + location
                    + " - rolled back callback changes: " + summary;
        } else {
            message = "Crop callback failed " + count + " times [" + eventType + " @ " + scope + "]" + location
                    + " (rate-limited): " + summary;
        }
        AgriCore.getLogger("agricraft-zenscript").warn(message);
        CraftTweakerAPI.logWarning("[AgriCraft] " + message);
    }

    static boolean shouldEmit(long count) {
        if (count <= FULL_LOG_THRESHOLD) return true;
        if (count == 10L || count == 50L || count == 200L) return true;
        return count >= 1000L && count % 1000L == 0L;
    }

    long getTotalReported() {
        return totalReported.get();
    }

    long getTotalEmitted() {
        return totalEmitted.get();
    }

    void clear() {
        counts.clear();
        totalReported.set(0L);
        totalEmitted.set(0L);
    }
}
