package dev.nightfall.geom;

/**
 * Decides whether a group of display entities has to be moved at all, so that nothing is sent while
 * the spot stays the same.
 */
public final class Follow {

    /** Movements smaller than this (in blocks, squared) are not worth a packet. */
    private static final double STILL_SQUARED = 1.0e-6;
    /** Turns smaller than this are not worth a packet either. */
    private static final float STILL_DEGREES = 0.01f;

    private boolean placed;
    private double x;
    private double y;
    private double z;
    private float yaw;
    private float pitch;

    /**
     * Compares with the spot last accepted, so that slow drift adds up instead of being lost.
     *
     * @return whether the group has to move there; if so, that is now the accepted spot
     */
    public boolean moveTo(double toX, double toY, double toZ, float toYaw, float toPitch) {
        if (placed) {
            double dx = toX - x;
            double dy = toY - y;
            double dz = toZ - z;
            if (dx * dx + dy * dy + dz * dz <= STILL_SQUARED
                    && Math.abs(toYaw - yaw) <= STILL_DEGREES
                    && Math.abs(toPitch - pitch) <= STILL_DEGREES) {
                return false;
            }
        }
        placed = true;
        x = toX;
        y = toY;
        z = toZ;
        yaw = toYaw;
        pitch = toPitch;
        return true;
    }
}
