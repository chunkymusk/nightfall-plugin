package dev.nightfall.anim;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Whole-figure pose. Immutable; the {@code with} style methods return copies.
 *
 * @param scale   uniform scale about the model origin
 * @param offsetX shift toward the viewer's right (+) in model units
 * @param offsetY vertical shift in model units
 * @param offsetZ shift toward (+) or away from (-) the viewer in model units
 * @param pitch   rotation of the whole figure about the origin, see {@link JointPose}
 * @param yaw     see {@code pitch}
 * @param roll    see {@code pitch}
 * @param joints  joints that differ from rest
 */
public record Pose(float scale, float offsetX, float offsetY, float offsetZ,
                   float pitch, float yaw, float roll, Map<Joint, JointPose> joints) {

    /** Scale used to hide a figure; a scale of exactly zero would give a degenerate transform. */
    public static final float HIDDEN_SCALE = 0.001f;

    public static final Pose REST = scaled(1f);

    public Pose {
        EnumMap<Joint, JointPose> copy = new EnumMap<>(Joint.class);
        copy.putAll(joints);
        joints = Collections.unmodifiableMap(copy);
    }

    public static Pose scaled(float scale) {
        return new Pose(scale, 0f, 0f, 0f, 0f, 0f, 0f, Map.of());
    }

    public Pose at(float x, float y, float z) {
        return new Pose(scale, x, y, z, pitch, yaw, roll, joints);
    }

    public Pose turned(float newPitch, float newYaw, float newRoll) {
        return new Pose(scale, offsetX, offsetY, offsetZ, newPitch, newYaw, newRoll, joints);
    }

    public Pose hidden() {
        return new Pose(HIDDEN_SCALE, offsetX, offsetY, offsetZ, pitch, yaw, roll, joints);
    }

    public Pose with(Joint joint, JointPose pose) {
        EnumMap<Joint, JointPose> copy = new EnumMap<>(Joint.class);
        copy.putAll(joints);
        copy.put(joint, pose);
        return new Pose(scale, offsetX, offsetY, offsetZ, pitch, yaw, roll, copy);
    }

    /** Opens the jaw by this many degrees; 0 is closed. */
    public Pose jaw(float degrees) {
        return with(Joint.JAW, JointPose.pitch(degrees));
    }

    public JointPose joint(Joint joint) {
        return joints.getOrDefault(joint, JointPose.REST);
    }
}
