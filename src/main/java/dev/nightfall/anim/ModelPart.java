package dev.nightfall.anim;

import org.bukkit.Material;

/**
 * One box of a model, drawn as a vanilla block display. Model space: +Y is up, +Z points out of the
 * face toward the viewer, +X is the viewer's right and the origin is the middle of the face.
 * Rotation is about the box centre, roll applied after pitch.
 *
 * @param glows whether the part renders at full brightness so it stands out in the dark
 */
public record ModelPart(String name, Joint joint, Material material,
                        float x, float y, float z,
                        float width, float height, float depth,
                        float pitchDegrees, float rollDegrees,
                        boolean glows) {
}
