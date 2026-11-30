package dev.nightfall.runtime;

/** Why a scare or scene is ending. Every reason cleans up completely. */
public enum EndReason {
    /** Ran to its end. */
    COMPLETED,
    /** {@code /sc stop} or {@code /sc cleanup}. */
    STOPPED,
    /** World change, blocked teleport, chunk unload or failure. */
    INTERRUPTED,
    /** The target died, so earlier potion effects must not be given back. */
    DIED,
    /** The target is leaving the server. */
    QUIT,
    /** The plugin is being disabled; nothing may be scheduled. */
    DISABLE
}
