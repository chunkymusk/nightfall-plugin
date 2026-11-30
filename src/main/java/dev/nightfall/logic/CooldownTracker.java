package dev.nightfall.logic;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Per-target cooldown, shared by every scare: only the target counts. The caller supplies the time
 * in milliseconds from any monotonic clock, and the cooldown length currently configured, so a
 * reload applies to cooldowns already running. Not thread-safe; used from the server main thread
 * only.
 */
public final class CooldownTracker {

    private final Map<UUID, Long> startedAt = new HashMap<>();

    /** Milliseconds left before this target may be scared again, or 0 if ready. */
    public long remainingMillis(UUID target, long nowMillis, long cooldownMillis) {
        Long start = startedAt.get(target);
        if (start == null) {
            return 0L;
        }
        return Math.max(0L, cooldownMillis - (nowMillis - start));
    }

    /** Starts the cooldown for this target. */
    public void start(UUID target, long nowMillis) {
        startedAt.put(target, nowMillis);
    }
}
