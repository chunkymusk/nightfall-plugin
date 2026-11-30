package dev.nightfall.anim;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Turns a model part plus a pose into a block display transformation. */
public final class PoseMath {

    private PoseMath() {
    }

    /**
     * Display transformation for a part. A block display draws the unit cube [0,1]^3, which is
     * scaled, then rotated, then translated.
     */
    public record PartTransform(Vector3f translation, Quaternionf rotation, Vector3f scale) {
    }

    /** @param fit extra uniform scale of the whole scene, used when a wall is close */
    public static PartTransform transform(Model model, ModelPart part, Pose pose, float fit) {
        Vector3f centre = new Vector3f(part.x(), part.y(), part.z());
        Quaternionf rotation = new Quaternionf()
                .rotateZ(radians(part.rollDegrees()))
                .rotateX(radians(part.pitchDegrees()));

        // Innermost joint first: each pivot is given in the model's rest position.
        for (Joint joint = part.joint(); joint != null; joint = joint.parent()) {
            JointPose jointPose = pose.joint(joint);
            if (jointPose.equals(JointPose.REST)) {
                continue;
            }
            Quaternionf turn = jointPose.rotation();
            Vector3f pivot = model.pivot(joint);
            turn.transform(centre.sub(pivot)).add(pivot)
                    .add(jointPose.x(), jointPose.y(), jointPose.z());
            rotation.premul(turn);
        }

        Quaternionf whole = euler(pose.pitch(), pose.yaw(), pose.roll());
        whole.transform(centre);
        rotation.premul(whole);

        centre.mul(pose.scale()).add(pose.offsetX(), pose.offsetY(), pose.offsetZ()).mul(fit);
        Vector3f size = new Vector3f(part.width(), part.height(), part.depth()).mul(pose.scale() * fit);

        Vector3f half = rotation.transform(new Vector3f(size).mul(0.5f));
        Vector3f translation = new Vector3f(centre).sub(half);
        return new PartTransform(translation, rotation, size);
    }

    /** The eight corners of a drawn part, relative to the display entity. */
    public static Vector3f[] corners(PartTransform t) {
        Vector3f[] corners = new Vector3f[8];
        for (int i = 0; i < corners.length; i++) {
            Vector3f corner = new Vector3f(i & 1, (i >> 1) & 1, (i >> 2) & 1).mul(t.scale());
            corners[i] = t.rotation().transform(corner).add(t.translation());
        }
        return corners;
    }

    /** Roll is applied to a point first, then pitch, then yaw. */
    public static Quaternionf euler(float pitch, float yaw, float roll) {
        return new Quaternionf()
                .rotateY(radians(yaw))
                .rotateX(radians(pitch))
                .rotateZ(radians(roll));
    }

    private static float radians(float degrees) {
        return (float) Math.toRadians(degrees);
    }
}
