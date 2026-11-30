package dev.nightfall.game;

/**
 * What the director is told about the player each tick, in map coordinates.
 *
 * @param swung    whether they swung their arm since the last tick
 * @param sneaking whether they are crouching
 * @param used     the switch they used since the last tick, or {@code null}
 */
public record Observer(double x, double y, double z, double eyeHeight, float yaw, float pitch,
                       boolean swung, boolean sneaking, String used) {

    /** Standing or walking, touching nothing. */
    public Observer(double x, double y, double z, double eyeHeight, float yaw, float pitch,
                    boolean swung) {
        this(x, y, z, eyeHeight, yaw, pitch, swung, false, null);
    }
}
