package dev.nightfall.scare;

/**
 * Room around the figure when a scare starts, in model units, so that its approach can adapt.
 *
 * @param recede   how far behind its resting spot it may start
 * @param sideRoom distance from the origin to the nearer side wall
 * @param headRoom distance from the origin to the ceiling
 */
public record Space(float recede, float sideRoom, float headRoom) {

    /** Plenty of room in every direction. */
    public static final Space OPEN = new Space(16f, 16f, 16f);
}
