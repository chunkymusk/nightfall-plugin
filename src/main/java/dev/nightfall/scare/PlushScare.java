package dev.nightfall.scare;

import dev.nightfall.anim.Joint;
import dev.nightfall.anim.JointPose;
import dev.nightfall.anim.Keyframe;
import dev.nightfall.anim.Model;
import dev.nightfall.anim.ModelBuilder;
import dev.nightfall.anim.Pose;
import dev.nightfall.anim.Timeline;
import java.util.List;
import org.bukkit.Material;

/**
 * An original tall, shaggy blue creature with very long arms and a wide red-lipped grin. Its arms
 * open slowly, fly wide, then snap shut around the view together with its teeth.
 */
final class PlushScare implements Scare {

    private static final int HIT = 26;
    /** Ticks between two snaps after the first. */
    private static final int SNAP_EVERY = 10;

    private static final Material FUR = Material.BLUE_WOOL;
    private static final Material SHAG = Material.BLUE_CONCRETE_POWDER;
    private static final Material PAW = Material.BLUE_TERRACOTTA;
    private static final Material BLACK = Material.BLACK_CONCRETE;
    private static final Material LIP = Material.RED_CONCRETE;
    private static final Material TOOTH = Material.QUARTZ_BLOCK;

    private final Model model = build();

    @Override
    public String id() {
        return "plush";
    }

    @Override
    public String displayName() {
        return "Blue Hugger";
    }

    @Override
    public int defaultDurationTicks() {
        return 68;
    }

    @Override
    public int hitTick() {
        return HIT;
    }

    @Override
    public Model model() {
        return model;
    }

    @Override
    public List<SoundCue> defaultSounds() {
        return List.of(
                // A slow, sour music box
                SoundCue.of(0, "block.note_block.chime", 0.8f),
                SoundCue.of(5, "block.note_block.chime", 0.7f),
                SoundCue.of(10, "block.note_block.chime", 0.75f),
                SoundCue.of(10, "entity.warden.heartbeat", 0.8f),
                SoundCue.of(16, "block.note_block.chime", 0.55f),
                SoundCue.of(19, "entity.warden.heartbeat", 1.1f),
                SoundCue.of(HIT, "entity.ravager.roar", 1.3f),
                SoundCue.of(HIT, "entity.goat.screaming.hurt", 0.5f),
                SoundCue.of(HIT, "entity.warden.roar", 0.8f),
                SoundCue.of(HIT, "entity.fox.screech", 0.7f),
                // Snaps
                SoundCue.of(HIT + 7, "entity.evoker_fangs.attack", 0.7f),
                SoundCue.of(HIT + 7, "entity.hoglin.attack", 0.6f),
                SoundCue.of(HIT + 7 + SNAP_EVERY, "entity.evoker_fangs.attack", 0.9f),
                SoundCue.of(HIT + 7 + 2 * SNAP_EVERY, "entity.evoker_fangs.attack", 0.8f),
                SoundCue.of(HIT + 7 + 2 * SNAP_EVERY, "entity.goat.screaming.hurt", 0.8f),
                SoundCue.of(HIT + 7 + 3 * SNAP_EVERY, "entity.evoker_fangs.attack", 0.7f));
    }

    @Override
    public double approachDistance() {
        return 2.6;
    }

    /** Sized with the arms half open, as they are for most of the scare. */
    @Override
    public Pose fitPose() {
        return arms(Pose.REST, 0f, 40f);
    }

    @Override
    public Pose spawnPose(Space space) {
        return arms(Pose.scaled(0.9f).at(0f, 0.15f, -recede(space))
                .with(Joint.HEAD, JointPose.roll(18f)), 0f, 4f);
    }

    @Override
    public List<Keyframe> keyframes(int durationTicks, Space space) {
        float back = recede(space);
        // Keep the spread arms out of nearby side walls.
        float wide = space.sideRoom() >= 1.8f ? 112f : space.sideRoom() >= 1.3f ? 75f : 45f;
        return new Timeline(durationTicks)
                // Build-up: head lolls while the arms rise and open
                .at(2, 10, arms(Pose.scaled(0.9f).at(0f, 0.12f, -back * 0.85f)
                        .with(Joint.HEAD, JointPose.roll(-22f)).jaw(5f), 0f, 22f))
                .at(13, 11, arms(Pose.scaled(0.92f).at(0f, 0.08f, -back * 0.65f)
                        .with(Joint.HEAD, JointPose.roll(28f)).jaw(10f), -8f, 55f))
                .at(HIT, 3, open(1.1f, 0.52f, 0f, 0f, wide))
                .at(HIT + 7, 2, snap(1.1f, 0.4f))
                .repeat(HIT + 9, 2, (step, strength) -> {
                    float side = step % 2 == 0 ? 1f : -1f;
                    // Every fifth step is another snap; the arms reopen in between.
                    if (step % (SNAP_EVERY / 2) == SNAP_EVERY / 2 - 1) {
                        return snap(1.1f, 0.43f);
                    }
                    return open(1.08f, 0.45f, 0.07f * side * strength, 10f * side * strength, wide);
                })
                .build();
    }

    private static float recede(Space space) {
        return Math.min(space.recede(), 2.6f);
    }

    /** Mirrored arm pose; positive spread opens the arms outward. */
    private static Pose arms(Pose pose, float pitch, float spread) {
        return pose.with(Joint.LEFT_ARM, JointPose.of(pitch, 0f, -spread))
                .with(Joint.RIGHT_ARM, JointPose.of(pitch, 0f, spread));
    }

    private static Pose open(float scale, float forward, float shake, float tilt, float spread) {
        return arms(Pose.scaled(scale).at(shake, shake * 0.4f, forward).jaw(36f)
                .with(Joint.HEAD, JointPose.roll(tilt)), -10f, spread);
    }

    private static Pose snap(float scale, float forward) {
        // The arms close up and over, so both hands clamp in beside the face.
        return arms(Pose.scaled(scale).at(0f, -0.17f, forward + 0.06f).jaw(-2f), 5f, 141f);
    }

    private static Model build() {
        ModelBuilder m = new ModelBuilder()
                .pivot(Joint.HEAD, 0f, -0.42f, -0.18f)
                .pivot(Joint.JAW, 0f, -0.02f, -0.20f)
                .pivot(Joint.LEFT_ARM, -0.30f, -0.66f, -0.22f)
                .pivot(Joint.RIGHT_ARM, 0.30f, -0.66f, -0.22f)
                // Only the factory chase moves the legs.
                .pivot(Joint.LEFT_LEG, -0.16f, -1.66f, -0.24f)
                .pivot(Joint.RIGHT_LEG, 0.16f, -1.66f, -0.24f);

        m.box(Joint.HEAD, "head", FUR, 0f, 0.10f, -0.17f, 0.96f, 0.66f, 0.52f)
                .box(Joint.HEAD, "crown", SHAG, 0f, 0.47f, -0.18f, 0.78f, 0.12f, 0.44f)
                .strut(Joint.HEAD, "tuft_middle", SHAG, 0.0f, 0.50f, -0.12f, 0.05f, 0.76f, -0.08f, 0.09f)
                .strut(Joint.HEAD, "tuft_left", SHAG, -0.14f, 0.50f, -0.14f, -0.30f, 0.68f, -0.12f, 0.08f)
                .strut(Joint.HEAD, "tuft_right", SHAG, 0.16f, 0.50f, -0.16f, 0.28f, 0.64f, -0.20f, 0.07f)
                .box(Joint.HEAD, "mouth_back", Material.NETHER_WART_BLOCK,
                        0f, -0.19f, 0.07f, 0.80f, 0.26f, 0.06f)
                .box(Joint.HEAD, "lip_top", LIP, 0f, -0.035f, 0.14f, 0.52f, 0.085f, 0.09f);
        for (int side : new int[] {-1, 1}) {
            String s = side < 0 ? "_left" : "_right";
            m.box(Joint.HEAD, "puff" + s, SHAG, side * 0.51f, 0.04f, -0.18f, 0.13f, 0.46f, 0.42f)
                    .box(Joint.HEAD, "eye" + s, TOOTH, side * 0.22f, 0.23f, 0.10f, 0.24f, 0.24f, 0.025f)
                    .box(Joint.HEAD, "pupil" + s, BLACK, side * 0.21f, 0.22f, 0.12f, 0.16f, 0.17f, 0.02f)
                    .glow(Joint.HEAD, "glint" + s, Material.SEA_LANTERN,
                            side * 0.18f, 0.265f, 0.135f, 0.045f, 0.045f, 0.012f)
                    // The grin curls up at the corners
                    .tilted(Joint.HEAD, "lip_top_corner" + s, LIP,
                            side * 0.37f, 0.005f, 0.13f, 0.28f, 0.085f, 0.085f, 0f, side * 24f)
                    .tilted(Joint.JAW, "lip_low_corner" + s, LIP,
                            side * 0.37f, -0.275f, 0.13f, 0.30f, 0.085f, 0.085f, 0f, side * 34f);
        }
        for (int i = -3; i <= 3; i++) {
            float x = i * 0.095f;
            float length = i % 2 == 0 ? 0.12f : 0.085f;
            m.box(Joint.HEAD, "tooth_up_" + (i + 3), TOOTH,
                    x, -0.075f - length / 2f + Math.abs(i) * 0.008f, 0.145f, 0.045f, length, 0.03f);
        }
        for (int i = -3; i <= 2; i++) {
            float x = i * 0.095f + 0.0475f;
            float length = i % 2 == 0 ? 0.08f : 0.11f;
            m.box(Joint.JAW, "tooth_low_" + (i + 3), TOOTH,
                    x, -0.29f + length / 2f, 0.14f, 0.045f, length, 0.03f);
        }
        m.box(Joint.JAW, "lip_low", LIP, 0f, -0.32f, 0.14f, 0.52f, 0.085f, 0.09f)
                .box(Joint.JAW, "jaw", FUR, 0f, -0.39f, -0.13f, 0.74f, 0.11f, 0.48f)
                .box(Joint.JAW, "tongue", Material.MAGENTA_TERRACOTTA,
                        0f, -0.315f, 0.02f, 0.30f, 0.04f, 0.20f);

        // Tall, narrow body
        m.box(Joint.BODY, "neck", FUR, 0f, -0.48f, -0.24f, 0.26f, 0.20f, 0.24f)
                .box(Joint.BODY, "chest", FUR, 0f, -0.86f, -0.24f, 0.60f, 0.58f, 0.34f)
                .box(Joint.BODY, "chest_shag", SHAG, 0f, -0.80f, -0.05f, 0.30f, 0.32f, 0.05f)
                .box(Joint.BODY, "belly", FUR, 0f, -1.34f, -0.24f, 0.46f, 0.40f, 0.28f)
                .box(Joint.BODY, "hips", SHAG, 0f, -1.60f, -0.24f, 0.50f, 0.18f, 0.30f);
        for (int side : new int[] {-1, 1}) {
            String s = side < 0 ? "_left" : "_right";
            Joint arm = side < 0 ? Joint.LEFT_ARM : Joint.RIGHT_ARM;
            Joint leg = side < 0 ? Joint.LEFT_LEG : Joint.RIGHT_LEG;
            m.strut(leg, "leg" + s, FUR,
                            side * 0.16f, -1.66f, -0.24f, side * 0.20f, -2.85f, -0.24f, 0.19f)
                    .box(leg, "foot" + s, PAW, side * 0.21f, -2.93f, -0.14f, 0.28f, 0.15f, 0.42f)
                    .box(arm, "shoulder" + s, SHAG, side * 0.36f, -0.67f, -0.23f, 0.20f, 0.22f, 0.26f)
                    .strut(arm, "upper_arm" + s, FUR,
                            side * 0.36f, -0.68f, -0.22f, side * 0.60f, -1.34f, -0.20f, 0.16f)
                    .strut(arm, "forearm" + s, FUR,
                            side * 0.60f, -1.34f, -0.20f, side * 0.66f, -2.02f, -0.08f, 0.14f)
                    .box(arm, "hand" + s, PAW, side * 0.67f, -2.13f, -0.06f, 0.30f, 0.26f, 0.17f);
            for (int finger = -1; finger <= 1; finger++) {
                m.strut(arm, "finger" + s + "_" + (finger + 1), PAW,
                        side * 0.67f + finger * 0.09f, -2.22f, -0.05f,
                        side * 0.67f + finger * 0.15f, -2.46f, 0.02f, 0.065f);
            }
        }
        return m.build();
    }
}
