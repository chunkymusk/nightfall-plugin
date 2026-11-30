package dev.nightfall.anim;

/**
 * At {@code tick}, move to {@code pose} over {@code interpolationTicks}; 0 snaps there instantly.
 */
public record Keyframe(int tick, int interpolationTicks, Pose pose) {
}
