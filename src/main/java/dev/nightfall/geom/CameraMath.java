package dev.nightfall.geom;

/**
 * Math for placing the animatronic in front of a viewer. Uses Minecraft angle conventions:
 * yaw 0 faces +Z, yaw 90 faces -X, positive pitch looks down.
 */
public final class CameraMath {

    private CameraMath() {
    }

    /** Unit vector along the view direction. */
    public static Vec3 forward(float yaw, float pitch) {
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        return new Vec3(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
    }

    /** Unit vector pointing to the top of the viewer's screen. */
    public static Vec3 up(float yaw, float pitch) {
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        return new Vec3(-Math.sin(y) * Math.sin(p), Math.cos(p), Math.cos(y) * Math.sin(p));
    }

    /** Horizontal unit vector toward the viewer's right. */
    public static Vec3 right(float yaw) {
        double y = Math.toRadians(yaw);
        return new Vec3(-Math.cos(y), 0.0, -Math.sin(y));
    }

    /**
     * World position of the model origin: {@code distance} blocks along the view direction, then
     * {@code screenUp} blocks toward the top of the screen (negative is lower).
     */
    public static Vec3 rootPosition(Vec3 eye, float yaw, float pitch, double distance, double screenUp) {
        return eye.add(forward(yaw, pitch).scale(distance)).add(up(yaw, pitch).scale(screenUp));
    }

    /** Entity yaw that turns the model's front (+Z) back toward the viewer, in [-180, 180). */
    public static float facingYaw(float viewerYaw) {
        float yaw = (viewerYaw + 180f) % 360f;
        if (yaw >= 180f) {
            yaw -= 360f;
        } else if (yaw < -180f) {
            yaw += 360f;
        }
        return yaw;
    }

    /** Entity pitch that tilts the model's front back toward the viewer. */
    public static float facingPitch(float viewerPitch) {
        return -viewerPitch;
    }

    /** The yaw and pitch that look from {@code eye} straight at {@code target}. */
    public static float[] lookAngles(Vec3 eye, Vec3 target) {
        double dx = target.x() - eye.x();
        double dy = target.y() - eye.y();
        double dz = target.z() - eye.z();
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        return new float[] {yaw, Math.clamp(pitch, -60f, 60f)};
    }

    /** An angle difference brought into [-180, 180), so a turn takes the short way round. */
    public static float wrap(float degrees) {
        float wrapped = (degrees + 180f) % 360f;
        if (wrapped < 0f) {
            wrapped += 360f;
        }
        return wrapped - 180f;
    }

    /** Smooth start and stop for a turn: 0 at t = 0, 1 at t = 1, flat at both ends. */
    public static double ease(double t) {
        double c = Math.clamp(t, 0.0, 1.0);
        return c * c * (3.0 - 2.0 * c);
    }
}
