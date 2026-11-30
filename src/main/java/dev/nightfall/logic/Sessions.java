package dev.nightfall.logic;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What is running on whom: at most one session per target. The damage shield is not a separate flag
 * but a property of the running session, so removing the session by any path also lifts it.
 * Main thread only.
 */
public final class Sessions<S extends Sessions.Session> {

    /** One thing running on a target. */
    public interface Session {

        /** Whether the target takes no damage while this runs. */
        boolean shieldsTarget();
    }

    private final Map<UUID, S> running = new HashMap<>();

    /** @return false, changing nothing, if the target already has a session */
    public boolean add(UUID target, S session) {
        return running.putIfAbsent(target, session) == null;
    }

    /** The target's session, or {@code null}. */
    public S get(UUID target) {
        return running.get(target);
    }

    /** Takes the target's session out. @return it, or {@code null} if there was none */
    public S remove(UUID target) {
        return running.remove(target);
    }

    public boolean contains(UUID target) {
        return running.containsKey(target);
    }

    /** A snapshot of who has a session, safe to iterate while sessions end. */
    public List<UUID> targets() {
        return List.copyOf(running.keySet());
    }

    public boolean isShielded(UUID target) {
        S session = running.get(target);
        return session != null && session.shieldsTarget();
    }
}
