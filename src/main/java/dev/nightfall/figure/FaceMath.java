package dev.nightfall.figure;

import dev.nightfall.anim.Joint;
import dev.nightfall.anim.Model;
import dev.nightfall.anim.ModelPart;
import dev.nightfall.anim.Pose;
import dev.nightfall.anim.PoseMath;
import dev.nightfall.geom.CameraMath;
import dev.nightfall.geom.Vec3;
import org.joml.Vector3f;

/** Puts a face right in front of a viewer's eyes and keeps it there. */
public final class FaceMath {

    /** Height of the head as drawn: about nine tenths of the view half a block away. */
    private static final float HEAD_HEIGHT = 0.62f;
    private static final float HEAD_WIDTH = 0.8f;
    /** Scale of the pack's one-block face sprite, which then fills the view at half a block. */
    public static final float SPRITE_SCALE = 0.85f;

    /**
     * How to draw a head.
     *
     * @param scale uniform scale for the whole model
     * @param front how far the nearest point of the scaled head is in front of the model origin
     * @param x     middle of the scaled head, toward the viewer's right of the model origin
     * @param y     middle of the scaled head above the model origin
     */
    public record Fit(float scale, float front, float x, float y) {
    }

    private FaceMath() {
    }

    /** Only the head of a figure, jaw included. */
    public static Model head(Model figure) {
        return figure.only(FaceMath::isHead);
    }

    private static boolean isHead(ModelPart part) {
        return part.joint() == Joint.HEAD || part.joint() == Joint.JAW;
    }

    public static Fit fit(Model head, Pose pose) {
        Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
        Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);
        for (ModelPart part : head.parts()) {
            for (Vector3f corner : PoseMath.corners(PoseMath.transform(head, part, pose, 1f))) {
                min.min(corner);
                max.max(corner);
            }
        }
        float scale = Math.min(HEAD_HEIGHT / (max.y - min.y), HEAD_WIDTH / (max.x - min.x));
        return new Fit(scale, max.z * scale, (min.x + max.x) / 2f * scale,
                (min.y + max.y) / 2f * scale);
    }

    /**
     * Where the head's entities go so that the middle of the face is on the line of sight with its
     * nearest point {@code distance} blocks away. They are to be turned to face the viewer.
     *
     * @param right shake toward the viewer's right, blocks
     * @param up    shake toward the top of the screen, blocks
     */
    public static Vec3 root(Vec3 eye, float yaw, float pitch, Fit fit, double distance,
                            double right, double up) {
        return CameraMath.rootPosition(eye, yaw, pitch, distance + fit.front(), up - fit.y())
                .add(CameraMath.right(yaw).scale(right - fit.x()));
    }

    /** Where a flat face sprite goes. */
    public static Vec3 sprite(Vec3 eye, float yaw, float pitch, double distance, double right,
                              double up) {
        return CameraMath.rootPosition(eye, yaw, pitch, distance, up)
                .add(CameraMath.right(yaw).scale(right));
    }
}
