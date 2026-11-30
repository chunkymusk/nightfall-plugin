package dev.nightfall.pack;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Which players have the resource pack loaded right now. Only a successfully loaded pack counts;
 * everyone else gets the vanilla figures and sounds. Plain Java. Main thread only.
 */
public final class PackTracker {

    /** The name of the only status that means the pack can be used. */
    public static final String LOADED = "SUCCESSFULLY_LOADED";

    /** Stands for a pack whose id the server did not tell us. */
    private static final UUID UNKNOWN = new UUID(0L, 0L);

    private final Map<UUID, Set<UUID>> loaded = new HashMap<>();
    private boolean enabled = true;
    private UUID required;

    /**
     * @param enabled  the {@code resource-pack.enabled} switch
     * @param required the id of the pack that counts, or {@code null} to accept any loaded pack
     */
    public void configure(boolean enabled, UUID required) {
        this.enabled = enabled;
        this.required = required;
    }

    /** Takes in one resource pack status report. */
    public void update(UUID player, UUID pack, String status) {
        UUID key = pack == null ? UNKNOWN : pack;
        if (LOADED.equals(status)) {
            loaded.computeIfAbsent(player, ignored -> new HashSet<>()).add(key);
            return;
        }
        // Declined, failed, discarded or still on its way: this pack is not usable.
        Set<UUID> packs = loaded.get(player);
        if (packs != null) {
            packs.remove(key);
            packs.remove(UNKNOWN);
            if (packs.isEmpty()) {
                loaded.remove(player);
            }
        }
    }

    /** For a player who was already online with a pack when the plugin started to watch. */
    public void seed(UUID player, boolean hasLoadedPack) {
        if (hasLoadedPack) {
            loaded.computeIfAbsent(player, ignored -> new HashSet<>()).add(UNKNOWN);
        }
    }

    public void forget(UUID player) {
        loaded.remove(player);
    }

    /** Whether custom sounds and sprites may be used for this player. */
    public boolean hasPack(UUID player) {
        if (!enabled) {
            return false;
        }
        Set<UUID> packs = loaded.get(player);
        return packs != null && (required == null || packs.contains(required));
    }
}
