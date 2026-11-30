package dev.nightfall.anim;

import org.joml.Quaternionf;

/**
 * Rotation of a joint about its pivot, followed by a shift in model units.
 *
 * <p>Positive pitch tips the top of a part toward the viewer (so a hanging limb swings away and a
 * jaw drops). Positive roll moves a hanging limb toward +X. Positive yaw turns the front toward +X.
 */
public record JointPose(float pitch, float yaw, float roll, float x, float y, float z) {

    public static final JointPose REST = new JointPose(0f, 0f, 0f, 0f, 0f, 0f);

    public static JointPose of(float pitch, float yaw, float roll) {
        return new JointPose(pitch, yaw, roll, 0f, 0f, 0f);
    }

    public static JointPose pitch(float degrees) {
        return of(degrees, 0f, 0f);
    }

    public static JointPose roll(float degrees) {
        return of(0f, 0f, degrees);
    }

    public JointPose moved(float dx, float dy, float dz) {
        return new JointPose(pitch, yaw, roll, dx, dy, dz);
    }

    Quaternionf rotation() {
        return PoseMath.euler(pitch, yaw, roll);
    }
}
