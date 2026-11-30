package dev.nightfall.anim;

import dev.nightfall.geom.Extents;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3f;

/** The parts of one figure and the points its joints turn about. */
public final class Model {

    private final List<ModelPart> parts;
    private final Map<Joint, Vector3f> pivots;

    Model(List<ModelPart> parts, Map<Joint, Vector3f> pivots) {
        this.parts = List.copyOf(parts);
        EnumMap<Joint, Vector3f> copy = new EnumMap<>(Joint.class);
        pivots.forEach((joint, pivot) -> copy.put(joint, new Vector3f(pivot)));
        this.pivots = Collections.unmodifiableMap(copy);
    }

    public List<ModelPart> parts() {
        return parts;
    }

    /** A fresh copy of the pivot; the model origin if the joint has none. */
    Vector3f pivot(Joint joint) {
        Vector3f pivot = pivots.get(joint);
        return pivot == null ? new Vector3f() : new Vector3f(pivot);
    }

    /** The same figure with only some of its parts; the pivots stay. */
    public Model only(java.util.function.Predicate<ModelPart> keep) {
        return new Model(parts.stream().filter(keep).toList(), pivots);
    }

    /** How far the posed figure reaches behind, beside and above its origin, at a fit of 1. */
    public Extents extents(Pose pose) {
        float back = 0f;
        float half = 0f;
        float top = 0f;
        for (ModelPart part : parts) {
            for (Vector3f corner : PoseMath.corners(PoseMath.transform(this, part, pose, 1f))) {
                back = Math.max(back, -corner.z);
                half = Math.max(half, Math.abs(corner.x));
                top = Math.max(top, corner.y);
            }
        }
        return new Extents(back, half, top);
    }
}
