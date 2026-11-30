package dev.nightfall.runtime;

import dev.nightfall.geom.CameraMath;
import dev.nightfall.geom.Vec3;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Turns a player's view smoothly toward a point, as if their head turned to a sound: an eased
 * yaw/pitch turn spread over a few ticks, never a snap. A small turn is left alone.
 */
final class CameraPull {

    /** About half a second. */
    static final int TICKS = 10;
    /** Turns smaller than this are not worth taking the camera for. */
    private static final float SMALL = 12f;

    private final Player player;
    private float fromYaw;
    private float fromPitch;
    private float deltaYaw;
    private float deltaPitch;
    private int age = -1;

    CameraPull(Player player) {
        this.player = player;
    }

    /** Starts a turn toward a world point. */
    void toward(Vec3 target) {
        Location eye = player.getEyeLocation();
        float[] angles = CameraMath.lookAngles(new Vec3(eye.getX(), eye.getY(), eye.getZ()),
                target);
        float dy = CameraMath.wrap(angles[0] - eye.getYaw());
        float dp = angles[1] - eye.getPitch();
        if (Math.abs(dy) < SMALL && Math.abs(dp) < SMALL) {
            return;
        }
        fromYaw = eye.getYaw();
        fromPitch = eye.getPitch();
        deltaYaw = dy;
        deltaPitch = dp;
        age = 0;
    }

    /** Applies the next step of a turn in progress. */
    void tick() {
        if (age < 0) {
            return;
        }
        age++;
        double eased = CameraMath.ease(age / (double) TICKS);
        player.setRotation(fromYaw + (float) (deltaYaw * eased),
                fromPitch + (float) (deltaPitch * eased));
        if (age >= TICKS) {
            age = -1;
        }
    }

    void cancel() {
        age = -1;
    }
}
