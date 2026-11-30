package dev.nightfall.figure;

import static dev.nightfall.anim.Joint.BODY;
import static dev.nightfall.anim.Joint.HEAD;
import static dev.nightfall.anim.Joint.LEFT_ARM;
import static dev.nightfall.anim.Joint.LEFT_LEG;
import static dev.nightfall.anim.Joint.RIGHT_ARM;
import static dev.nightfall.anim.Joint.RIGHT_LEG;
import static org.bukkit.Material.BLACK_CONCRETE;
import static org.bukkit.Material.BLACK_WOOL;
import static org.bukkit.Material.BLUE_TERRACOTTA;
import static org.bukkit.Material.GRAY_WOOL;
import static org.bukkit.Material.LIGHT_GRAY_TERRACOTTA;
import static org.bukkit.Material.OCHRE_FROGLIGHT;
import static org.bukkit.Material.POLISHED_BLACKSTONE;
import static org.bukkit.Material.QUARTZ_BLOCK;
import static org.bukkit.Material.REDSTONE_BLOCK;
import static org.bukkit.Material.WHITE_TERRACOTTA;

import dev.nightfall.anim.Joint;
import dev.nightfall.anim.Model;
import dev.nightfall.anim.ModelBuilder;
import dev.nightfall.pack.FigureKind;
import org.bukkit.Material;

/**
 * The creatures as seen across a dark room by a player without the resource pack: gaunt, thin
 * silhouettes of slanted bars with two small points of light for eyes. The origin is between the
 * feet, +Z is forward.
 */
public final class ShadeModels {

    private ShadeModels() {
    }

    public static Model of(FigureKind kind) {
        return switch (kind) {
            case GRANNY -> granny();
            case PLUSH -> plush();
            case FACELESS -> faceless();
            case CRAWLER -> crawler();
            case MASCOT, TEACHER -> throw new IllegalArgumentException("No scene uses " + kind);
        };
    }

    private static ModelBuilder body() {
        return new ModelBuilder()
                .pivot(HEAD, 0f, 1.75f, 0.1f)
                .pivot(LEFT_ARM, -0.25f, 1.6f, 0f)
                .pivot(RIGHT_ARM, 0.25f, 1.6f, 0f)
                .pivot(LEFT_LEG, -0.15f, 0.95f, 0f)
                .pivot(RIGHT_LEG, 0.15f, 0.95f, 0f);
    }

    /** Two thin legs, a bent spine and long arms ending in splayed fingers. */
    private static void frame(ModelBuilder m, Material flesh, float height, float reach) {
        float hip = height * 0.45f;
        float shoulder = height * 0.76f;
        for (int side : new int[] {-1, 1}) {
            String s = side < 0 ? "_left" : "_right";
            Joint leg = side < 0 ? LEFT_LEG : RIGHT_LEG;
            Joint arm = side < 0 ? LEFT_ARM : RIGHT_ARM;
            m.strut(leg, "shin" + s, flesh, side * 0.2f, 0f, -0.05f,
                            side * 0.17f, hip * 0.5f, 0.08f, 0.09f)
                    .strut(leg, "thigh" + s, flesh, side * 0.17f, hip * 0.5f, 0.08f,
                            side * 0.12f, hip, -0.04f, 0.12f)
                    .strut(arm, "upper_arm" + s, flesh, side * 0.26f, shoulder, 0.05f,
                            side * 0.44f, shoulder - reach * 0.45f, 0.02f, 0.09f)
                    .strut(arm, "forearm" + s, flesh, side * 0.44f, shoulder - reach * 0.45f, 0.02f,
                            side * 0.4f, shoulder - reach, 0.22f, 0.07f);
            for (int finger = -1; finger <= 1; finger++) {
                m.strut(arm, "finger" + finger + s, flesh,
                        side * 0.4f, shoulder - reach, 0.22f,
                        side * 0.4f + 0.07f * finger, shoulder - reach - 0.24f, 0.3f, 0.025f);
            }
        }
        m.strut(BODY, "spine", flesh, 0f, hip, -0.04f, 0f, (hip + shoulder) / 2f, -0.1f, 0.2f)
                .strut(BODY, "back", flesh, 0f, (hip + shoulder) / 2f, -0.1f, 0f, shoulder, 0.08f,
                        0.24f)
                .strut(BODY, "collar", flesh, -0.28f, shoulder, 0.05f, 0.28f, shoulder, 0.05f,
                        0.09f)
                .strut(BODY, "neck", flesh, 0f, shoulder, 0.08f, 0.03f, height * 0.86f, 0.14f,
                        0.08f);
    }

    private static void head(ModelBuilder m, Material skin, Material eye, float y, float size,
                             float eyeSize) {
        m.tilted(HEAD, "skull", skin, 0.03f, y, 0.15f, size, size * 1.15f, size * 0.9f, 8f, 11f)
                .tilted(HEAD, "jaw_line", BLACK_CONCRETE, 0.02f, y - size * 0.38f,
                        0.15f + size * 0.42f, size * 0.55f, size * 0.12f, 0.05f, 8f, 11f);
        for (int side : new int[] {-1, 1}) {
            m.glow(HEAD, "eye" + (side < 0 ? "_left" : "_right"), eye,
                    0.03f + side * size * 0.22f, y + size * 0.06f - side * size * 0.04f,
                    0.15f + size * 0.49f, eyeSize, eyeSize, 0.02f);
        }
    }

    private static Model granny() {
        ModelBuilder m = body();
        frame(m, POLISHED_BLACKSTONE, 1.9f, 0.85f);
        head(m, LIGHT_GRAY_TERRACOTTA, REDSTONE_BLOCK, 1.7f, 0.34f, 0.06f);
        for (int i = 0; i < 7; i++) {
            float x = -0.2f + 0.066f * i;
            m.strut(HEAD, "hair" + i, GRAY_WOOL, x * 0.7f, 1.92f, 0.12f,
                    x * 1.5f, 1.35f - 0.05f * (i % 3), 0.02f + 0.04f * (i % 2), 0.022f);
        }
        for (int i = 0; i < 4; i++) {
            float x = -0.24f + 0.16f * i;
            m.strut(BODY, "rag" + i, BLACK_WOOL, x * 0.5f, 0.95f, -0.02f,
                    x, 0.25f + 0.08f * (i % 2), 0.03f, 0.09f);
        }
        return m.build();
    }

    private static Model plush() {
        ModelBuilder m = body();
        frame(m, BLUE_TERRACOTTA, 2.55f, 1.75f);
        head(m, BLUE_TERRACOTTA, OCHRE_FROGLIGHT, 2.36f, 0.44f, 0.08f);
        for (int i = 0; i < 6; i++) {
            m.box(HEAD, "tooth" + i, QUARTZ_BLOCK, -0.13f + 0.058f * i,
                    2.2f + (i == 0 || i == 5 ? 0.03f : 0f), 0.36f, 0.025f, 0.07f, 0.02f);
        }
        return m.build();
    }

    private static Model faceless() {
        ModelBuilder m = body();
        frame(m, BLACK_CONCRETE, 2.9f, 1.9f);
        head(m, WHITE_TERRACOTTA, BLACK_CONCRETE, 2.68f, 0.32f, 0.04f);
        // It needs one thing that can be picked out in the dark
        m.glow(HEAD, "pale", QUARTZ_BLOCK, 0.03f, 2.72f, 0.3f, 0.1f, 0.14f, 0.02f);
        for (int side : new int[] {-1, 1}) {
            m.strut(BODY, "limb" + side, BLACK_CONCRETE, side * 0.1f, 2.0f, -0.12f,
                    side * 0.8f, 2.45f, -0.3f, 0.035f);
        }
        return m.build();
    }

    private static Model crawler() {
        ModelBuilder m = new ModelBuilder()
                .pivot(HEAD, 0f, 0.6f, 0.35f)
                .pivot(LEFT_ARM, -0.2f, 0.65f, 0.2f)
                .pivot(RIGHT_ARM, 0.2f, 0.65f, 0.2f)
                .pivot(LEFT_LEG, -0.2f, 0.6f, -0.5f)
                .pivot(RIGHT_LEG, 0.2f, 0.6f, -0.5f);
        m.strut(BODY, "back", LIGHT_GRAY_TERRACOTTA, 0f, 0.55f, -0.55f, 0f, 0.82f, -0.1f, 0.26f)
                .strut(BODY, "chest", LIGHT_GRAY_TERRACOTTA, 0f, 0.82f, -0.1f, 0f, 0.62f, 0.3f,
                        0.24f);
        for (int i = 0; i < 5; i++) {
            m.box(BODY, "knuckle" + i, WHITE_TERRACOTTA, 0f,
                    0.98f - Math.abs(i - 2) * 0.07f, -0.4f + 0.15f * i, 0.07f, 0.07f, 0.07f);
        }
        for (int side : new int[] {-1, 1}) {
            String s = side < 0 ? "_left" : "_right";
            Joint arm = side < 0 ? LEFT_ARM : RIGHT_ARM;
            Joint leg = side < 0 ? LEFT_LEG : RIGHT_LEG;
            m.strut(arm, "upper_arm" + s, LIGHT_GRAY_TERRACOTTA, side * 0.16f, 0.65f, 0.2f,
                            side * 0.7f, 0.9f, 0.35f, 0.09f)
                    .strut(arm, "forearm" + s, LIGHT_GRAY_TERRACOTTA, side * 0.7f, 0.9f, 0.35f,
                            side * 0.62f, 0f, 0.75f, 0.07f)
                    .strut(leg, "thigh" + s, LIGHT_GRAY_TERRACOTTA, side * 0.16f, 0.58f, -0.5f,
                            side * 0.65f, 0.95f, -0.65f, 0.11f)
                    .strut(leg, "shin" + s, LIGHT_GRAY_TERRACOTTA, side * 0.65f, 0.95f, -0.65f,
                            side * 0.58f, 0f, -1.0f, 0.08f);
            for (int finger = -1; finger <= 1; finger++) {
                m.strut(arm, "finger" + finger + s, BLACK_CONCRETE, side * 0.62f, 0.03f, 0.75f,
                        side * 0.62f + 0.1f * finger, 0.02f, 0.98f, 0.025f);
            }
        }
        m.tilted(HEAD, "skull", WHITE_TERRACOTTA, 0.04f, 0.58f, 0.47f, 0.3f, 0.32f, 0.28f, 14f,
                        24f)
                .tilted(HEAD, "maw", BLACK_CONCRETE, 0.03f, 0.48f, 0.61f, 0.16f, 0.07f, 0.04f, 14f,
                        24f)
                .glow(HEAD, "eye_left", REDSTONE_BLOCK, -0.03f, 0.63f, 0.625f, 0.045f, 0.045f,
                        0.02f)
                .glow(HEAD, "eye_right", REDSTONE_BLOCK, 0.11f, 0.6f, 0.625f, 0.045f, 0.045f,
                        0.02f);
        return m.build();
    }

    /**
     * A long arm for reaching round a corner. The origin is the shoulder, hidden behind the corner;
     * +Z is the way it reaches.
     */
    public static Model arm() {
        ModelBuilder m = new ModelBuilder();
        m.strut(BODY, "upper", BLUE_TERRACOTTA, 0f, 0f, 0f, 0.12f, -0.18f, 1.15f, 0.16f)
                .strut(BODY, "fore", BLUE_TERRACOTTA, 0.12f, -0.18f, 1.15f, -0.05f, -0.05f, 2.2f,
                        0.12f)
                .strut(BODY, "palm", YELLOW_PALM, -0.05f, -0.05f, 2.2f, -0.06f, -0.12f, 2.45f,
                        0.2f);
        for (int finger = 0; finger < 4; finger++) {
            float x = -0.2f + 0.1f * finger;
            m.strut(BODY, "finger" + finger, YELLOW_PALM, x * 0.6f - 0.05f, -0.12f, 2.45f,
                            x - 0.05f, -0.16f - 0.03f * (finger % 2), 2.72f, 0.05f)
                    .strut(BODY, "claw" + finger, BLACK_CONCRETE, x - 0.05f,
                            -0.16f - 0.03f * (finger % 2), 2.72f, x * 1.15f - 0.05f,
                            -0.32f - 0.03f * (finger % 2), 2.86f, 0.03f);
        }
        return m.build();
    }

    private static final Material YELLOW_PALM = Material.YELLOW_TERRACOTTA;
}
