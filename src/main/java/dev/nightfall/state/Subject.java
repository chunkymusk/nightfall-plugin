package dev.nightfall.state;

import java.util.UUID;

/** What the snapshot keeper needs to do with a player. The server implementation wraps a Player. */
public interface Subject {

    UUID id();

    /**
     * Reads the player as they are now, changing nothing that cannot be undone.
     *
     * @throws IllegalStateException if the player cannot be snapshotted safely right now
     */
    PlayerSnapshot capture(UUID snapshotId);

    /**
     * Empties every inventory slot, experience and effects, and sets the scene's game mode. Marks
     * the player, in their own saved data, as stripped for this snapshot.
     */
    void strip(UUID snapshotId);

    /**
     * Teleports back to exactly where the snapshot was taken.
     *
     * @return whether the player is there now
     */
    boolean returnTo(PlayerSnapshot snapshot);

    /** Whether the player is in the hidden maps world. */
    boolean inMaps();

    /**
     * Puts back inventory, held slot, game mode, abilities, experience, effects and vitals other
     * than health, and removes the stripped mark. If the player still carries the mark of this
     * snapshot, anything in their inventory arrived during the scene and is kept as well.
     */
    void applyState(PlayerSnapshot snapshot);

    /**
     * Sets health as far as the current maximum allows.
     *
     * @return whether the full saved health could be set
     */
    boolean applyHealth(PlayerSnapshot snapshot);

    /** The id of the last snapshot fully restored, from the player's saved data, or {@code null}. */
    UUID restoredMarker();

    void markRestored(UUID snapshotId);

    /** Writes the player's data to disk now. */
    void save();
}
