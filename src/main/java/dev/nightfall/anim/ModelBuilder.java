package dev.nightfall.anim;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;
import org.joml.Vector3f;

/** Collects the boxes of a figure. Part names must be unique. */
public final class ModelBuilder {

    private final List<ModelPart> parts = new ArrayList<>();
    private final Set<String> names = new HashSet<>();
    private final Map<Joint, Vector3f> pivots = new EnumMap<>(Joint.class);

    /** The point the joint turns about. */
    public ModelBuilder pivot(Joint joint, float x, float y, float z) {
        pivots.put(joint, new Vector3f(x, y, z));
        return this;
    }

    /** An upright box centred on x, y, z. */
    public ModelBuilder box(Joint joint, String name, Material material,
                            float x, float y, float z, float w, float h, float d) {
        return add(new ModelPart(name, joint, material, x, y, z, w, h, d, 0f, 0f, false));
    }

    /** A box turned about its centre. */
    public ModelBuilder tilted(Joint joint, String name, Material material,
                               float x, float y, float z, float w, float h, float d,
                               float pitch, float roll) {
        return add(new ModelPart(name, joint, material, x, y, z, w, h, d, pitch, roll, false));
    }

    /** An upright box at full brightness. */
    public ModelBuilder glow(Joint joint, String name, Material material,
                             float x, float y, float z, float w, float h, float d) {
        return add(new ModelPart(name, joint, material, x, y, z, w, h, d, 0f, 0f, true));
    }

    /** A turned box at full brightness. */
    public ModelBuilder glowTilted(Joint joint, String name, Material material,
                                   float x, float y, float z, float w, float h, float d,
                                   float pitch, float roll) {
        return add(new ModelPart(name, joint, material, x, y, z, w, h, d, pitch, roll, true));
    }

    /** A square bar running from one point to another, used for limbs and other thin pieces. */
    public ModelBuilder strut(Joint joint, String name, Material material,
                              float x1, float y1, float z1, float x2, float y2, float z2,
                              float thickness) {
        Vector3f along = new Vector3f(x2 - x1, y2 - y1, z2 - z1);
        float length = along.length();
        if (length < 1e-4f) {
            throw new IllegalArgumentException("Strut without length: " + name);
        }
        along.div(length);
        // Pitch then roll that turns the box's height axis (+Y) onto the strut direction.
        float pitch = (float) Math.toDegrees(Math.asin(Math.max(-1f, Math.min(1f, along.z))));
        float roll = (float) Math.toDegrees(Math.atan2(-along.x, along.y));
        return add(new ModelPart(name, joint, material,
                (x1 + x2) / 2f, (y1 + y2) / 2f, (z1 + z2) / 2f,
                thickness, length, thickness, pitch, roll, false));
    }

    public Model build() {
        return new Model(parts, pivots);
    }

    private ModelBuilder add(ModelPart part) {
        if (!names.add(part.name())) {
            throw new IllegalArgumentException("Duplicate model part: " + part.name());
        }
        parts.add(part);
        return this;
    }
}
