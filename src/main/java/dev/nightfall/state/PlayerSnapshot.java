package dev.nightfall.state;

import java.util.List;
import java.util.UUID;

/**
 * Everything about a player that a scene changes, as it was just before. Plain data, so that it can
 * be written to disk and tested without a server.
 *
 * @param id       identifies this snapshot; used to tell an already restored file from a pending one
 * @param contents every inventory slot (storage, armour and off hand) in order, serialized
 * @param extras   items that were on the cursor or in a crafting grid, serialized
 */
public record PlayerSnapshot(
        UUID id,
        UUID player,
        Place place,
        String gameMode,
        byte[] contents,
        byte[] extras,
        int heldSlot,
        Experience experience,
        Vitals vitals,
        Abilities abilities,
        List<Effect> effects) {

    /** Where the player stood, and how they were moving. */
    public record Place(UUID worldId, String world, double x, double y, double z, float yaw,
                        float pitch, double velocityX, double velocityY, double velocityZ,
                        float fallDistance) {
    }

    public record Experience(int level, float progress, int total) {
    }

    public record Vitals(double health, double absorption, int food, float saturation,
                         float exhaustion, int fireTicks, int air, int freezeTicks) {
    }

    public record Abilities(boolean invulnerable, boolean allowFlight, boolean flying) {
    }

    /**
     * A potion effect.
     *
     * @param duration ticks left, -1 for infinite
     * @param hidden   the weaker effect of the same type waiting underneath, or {@code null}
     */
    public record Effect(String type, int amplifier, int duration, boolean ambient,
                         boolean particles, boolean icon, Effect hidden) {
    }

    public PlayerSnapshot {
        contents = contents.clone();
        extras = extras.clone();
        effects = List.copyOf(effects);
    }

    @Override
    public byte[] contents() {
        return contents.clone();
    }

    @Override
    public byte[] extras() {
        return extras.clone();
    }
}
