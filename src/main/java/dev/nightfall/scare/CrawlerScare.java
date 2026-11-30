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
 * An original pale, twisted creature with long jointed limbs. It skitters back and forth overhead
 * with its head on upside down, then drops into the target's face.
 */
final class CrawlerScare implements Scare {

    private static final int HIT = 34;
    /** Pitch that lays the figure flat overhead, face down and body trailing away. */
    private static final float OVERHEAD = 68f;

    private static final Material PALE = Material.CALCITE;
    private static final Material BONE = Material.BONE_BLOCK;
    private static final Material SHADOW = Material.LIGHT_GRAY_CONCRETE;
    private static final Material BLACK = Material.BLACK_CONCRETE;
    private static final Material HAIR = Material.BLACK_WOOL;
    private static final Material TOOTH = Material.QUARTZ_BLOCK;

    private final Model model = build();

    @Override
    public String id() {
        return "crawler";
    }

    @Override
    public String displayName() {
        return "Ceiling Crawler";
    }

    @Override
    public int defaultDurationTicks() {
        return 76;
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
        var cues = new java.util.ArrayList<SoundCue>();
        cues.add(SoundCue.of(0, "ambient.cave", 1.3f));
        // Pattering steps, silent while it stops to listen
        for (int tick : new int[] {2, 4, 6, 8, 15, 17, 19, 21, 26, 28}) {
            cues.add(SoundCue.of(tick, "entity.spider.step", tick % 4 == 0 ? 0.7f : 0.9f));
        }
        cues.add(SoundCue.of(11, "entity.silverfish.ambient", 0.5f));
        cues.add(SoundCue.of(23, "block.sculk_shrieker.step", 0.6f));
        cues.add(SoundCue.of(30, "block.sculk.charge", 0.5f));
        cues.add(SoundCue.of(HIT, "block.sculk_shrieker.shriek", 1.4f));
        cues.add(SoundCue.of(HIT, "entity.goat.screaming.death", 0.6f));
        cues.add(SoundCue.of(HIT, "entity.ghast.scream", 1.9f));
        cues.add(SoundCue.of(HIT, "entity.warden.sonic_boom", 1.5f));
        cues.add(SoundCue.of(HIT, "entity.fox.screech", 0.5f));
        cues.add(SoundCue.of(HIT + 10, "entity.spider.ambient", 0.5f));
        cues.add(SoundCue.of(HIT + 18, "entity.goat.screaming.death", 0.9f));
        cues.add(SoundCue.of(HIT + 26, "entity.silverfish.ambient", 0.5f));
        return List.copyOf(cues);
    }

    @Override
    public double approachDistance() {
        return 1.8;
    }

    @Override
    public Pose spawnPose(Space space) {
        return overhead(space, -1f, 1f, 0);
    }

    @Override
    public List<Keyframe> keyframes(int durationTicks, Space space) {
        return new Timeline(durationTicks)
                // Skitter across, stop with a head twitch, skitter back, then gather above
                .at(2, 3, overhead(space, -0.4f, 0.92f, 1))
                .at(5, 3, overhead(space, 0.35f, 0.84f, 2))
                .at(8, 3, overhead(space, 1f, 0.78f, 3))
                .at(11, 1, overhead(space, 1f, 0.78f, 3)
                        .with(Joint.HEAD, JointPose.roll(140f)))
                .at(15, 3, overhead(space, 0.45f, 0.68f, 4))
                .at(18, 3, overhead(space, -0.25f, 0.58f, 5))
                .at(21, 3, overhead(space, -0.8f, 0.5f, 6))
                .at(24, 1, overhead(space, -0.8f, 0.5f, 6)
                        .with(Joint.HEAD, JointPose.roll(212f)))
                .at(26, 3, overhead(space, -0.35f, 0.38f, 7))
                .at(29, 3, overhead(space, 0f, 0.26f, 8))
                .at(HIT - 2, 2, overhead(space, 0f, 0.2f, 8).turned(40f, 0f, 0f))
                // The drop
                .at(HIT, 3, face(1.18f, 0f, 0f, 0.66f, 0f, 48f, 0))
                .at(HIT + 4, 2, face(1.12f, 0f, 0f, 0.58f, 38f, 30f, 1))
                .repeat(HIT + 6, 2, (step, strength) -> {
                    float tilt = new float[] {-32f, 8f, 44f, -12f, -46f, 24f}[step % 6];
                    float x = new float[] {0.08f, -0.06f, 0.02f, -0.08f}[step % 4] * strength;
                    float y = step % 3 == 0 ? 0.05f : -0.03f;
                    return face(1.12f, x, y, 0.56f + (step % 4 == 3 ? 0.1f : 0f), tilt * strength,
                            step % 2 == 0 ? 46f : 22f, step);
                })
                .build();
    }

    /**
     * A pose on the ceiling. {@code across} runs from -1 (far left) to 1 (far right), {@code far}
     * from 1 (as far back as allowed) toward 0 (at the resting spot).
     */
    private static Pose overhead(Space space, float across, float far, int step) {
        float recede = Math.min(space.recede(), 1.8f);
        float aside = Math.max(0f, Math.min(space.sideRoom() - 0.9f, 0.85f));
        float height = Math.max(0.35f, Math.min(space.headRoom() - 0.45f, 1.1f));
        float gait = step % 2 == 0 ? 26f : -26f;
        return Pose.scaled(0.78f)
                .at(across * aside, height, -recede * far)
                .turned(OVERHEAD, across * -22f, gait * 0.2f)
                .with(Joint.HEAD, JointPose.roll(180f))
                .with(Joint.LEFT_ARM, JointPose.of(gait, 0f, gait * 0.5f))
                .with(Joint.RIGHT_ARM, JointPose.of(-gait, 0f, gait * 0.5f))
                .with(Joint.LEFT_LEG, JointPose.of(-gait, 0f, -gait * 0.5f))
                .with(Joint.RIGHT_LEG, JointPose.of(gait, 0f, -gait * 0.5f))
                .jaw(8f);
    }

    /** In the face, limbs twitching around the view. */
    private static Pose face(float scale, float x, float y, float z, float tilt, float jaw, int step) {
        float twitch = step % 2 == 0 ? 12f : -12f;
        return Pose.scaled(scale).at(x, y, z)
                .with(Joint.HEAD, JointPose.roll(tilt))
                .jaw(jaw)
                .with(Joint.LEFT_ARM, JointPose.of(-14f + twitch, 0f, -8f - twitch))
                .with(Joint.RIGHT_ARM, JointPose.of(-14f - twitch, 0f, 8f - twitch))
                .with(Joint.LEFT_LEG, JointPose.roll(-twitch))
                .with(Joint.RIGHT_LEG, JointPose.roll(twitch));
    }

    private static Model build() {
        ModelBuilder m = new ModelBuilder()
                .pivot(Joint.HEAD, 0f, -0.06f, -0.14f)
                .pivot(Joint.JAW, 0f, -0.10f, -0.14f)
                .pivot(Joint.LEFT_ARM, -0.22f, -0.58f, -0.34f)
                .pivot(Joint.RIGHT_ARM, 0.22f, -0.58f, -0.34f)
                .pivot(Joint.LEFT_LEG, -0.16f, -1.20f, -0.52f)
                .pivot(Joint.RIGHT_LEG, 0.16f, -1.20f, -0.52f);

        // Gaunt head with hollow eyes and long stringy hair
        m.box(Joint.HEAD, "skull", PALE, 0f, 0.07f, -0.14f, 0.52f, 0.56f, 0.44f)
                .box(Joint.HEAD, "cranium", PALE, 0f, 0.37f, -0.16f, 0.40f, 0.10f, 0.34f)
                .box(Joint.HEAD, "brow_ridge", BONE, 0f, 0.215f, 0.085f, 0.50f, 0.075f, 0.07f)
                .box(Joint.HEAD, "mouth_back", BLACK, 0f, -0.27f, 0.02f, 0.34f, 0.26f, 0.08f)
                .box(Joint.HEAD, "hair_back", HAIR, 0f, 0.14f, -0.39f, 0.56f, 0.56f, 0.08f);
        for (int side : new int[] {-1, 1}) {
            String s = side < 0 ? "_left" : "_right";
            m.box(Joint.HEAD, "eye_pit" + s, BLACK, side * 0.135f, 0.08f, 0.09f, 0.18f, 0.20f, 0.025f)
                    .glow(Joint.HEAD, "eye_spark" + s, Material.REDSTONE_BLOCK,
                            side * 0.12f, 0.065f, 0.108f, 0.04f, 0.04f, 0.012f)
                    .box(Joint.HEAD, "nostril" + s, BLACK, side * 0.035f, -0.075f, 0.085f, 0.025f, 0.09f, 0.012f)
                    .tilted(Joint.HEAD, "cheek" + s, SHADOW,
                            side * 0.19f, -0.07f, 0.082f, 0.06f, 0.17f, 0.012f, 0f, -side * 30f)
                    .strut(Joint.HEAD, "hair_a" + s, HAIR,
                            side * 0.10f, 0.42f, 0.03f, side * 0.29f, 0.14f, 0.11f, 0.045f)
                    .strut(Joint.HEAD, "hair_b" + s, HAIR,
                            side * 0.29f, 0.14f, 0.11f, side * 0.31f, -0.50f, 0.06f, 0.035f)
                    .strut(Joint.HEAD, "hair_c" + s, HAIR,
                            side * 0.27f, 0.30f, -0.12f, side * 0.38f, -0.40f, -0.14f, 0.05f)
                    .strut(Joint.JAW, "jaw_side" + s, PALE,
                            side * 0.22f, -0.14f, -0.08f, side * 0.15f, -0.46f, 0.04f, 0.07f);
        }
        m.strut(Joint.HEAD, "hair_loose", HAIR, 0.03f, 0.43f, 0.04f, 0.09f, -0.02f, 0.13f, 0.022f);
        for (int i = -2; i <= 2; i++) {
            float length = i % 2 == 0 ? 0.10f : 0.065f;
            m.box(Joint.HEAD, "tooth_up_" + (i + 2), TOOTH,
                    i * 0.065f, -0.15f - length / 2f, 0.07f, 0.028f, length, 0.025f);
        }
        for (int i = -2; i <= 1; i++) {
            float length = i % 2 == 0 ? 0.11f : 0.07f;
            m.box(Joint.JAW, "tooth_low_" + (i + 2), TOOTH,
                    i * 0.065f + 0.0325f, -0.44f + length / 2f, 0.075f, 0.028f, length, 0.025f);
        }
        m.box(Joint.JAW, "chin", PALE, 0f, -0.48f, -0.02f, 0.36f, 0.08f, 0.24f);

        // Twisted trunk: each block turned against the one above, with ribs and spine knobs
        m.strut(Joint.BODY, "neck", BONE, 0f, -0.14f, -0.28f, 0.04f, -0.55f, -0.38f, 0.14f)
                .tilted(Joint.BODY, "ribcage", PALE, 0.02f, -0.68f, -0.40f, 0.50f, 0.34f, 0.28f, 8f, 16f)
                .tilted(Joint.BODY, "waist", BONE, -0.06f, -0.98f, -0.46f, 0.26f, 0.30f, 0.20f, 14f, -24f)
                .tilted(Joint.BODY, "pelvis", PALE, 0.04f, -1.22f, -0.52f, 0.40f, 0.20f, 0.26f, 0f, 24f)
                .box(Joint.BODY, "knob_1", BONE, 0.07f, -0.50f, -0.58f, 0.09f, 0.09f, 0.10f)
                .box(Joint.BODY, "knob_2", BONE, -0.01f, -0.80f, -0.62f, 0.09f, 0.09f, 0.10f)
                .box(Joint.BODY, "knob_3", BONE, -0.08f, -1.06f, -0.63f, 0.09f, 0.09f, 0.10f);
        for (int i = 0; i < 3; i++) {
            float y = -0.60f - 0.10f * i;
            m.strut(Joint.BODY, "rib_" + i, SHADOW,
                    -0.20f, y - 0.06f, -0.245f, 0.22f, y + 0.07f, -0.245f, 0.035f);
        }

        // Four limbs bent high like a spider's
        for (int side : new int[] {-1, 1}) {
            String s = side < 0 ? "_left" : "_right";
            Joint arm = side < 0 ? Joint.LEFT_ARM : Joint.RIGHT_ARM;
            Joint leg = side < 0 ? Joint.LEFT_LEG : Joint.RIGHT_LEG;
            m.strut(arm, "upper_arm" + s, PALE,
                            side * 0.22f, -0.58f, -0.34f, side * 0.94f, -0.02f, -0.36f, 0.12f)
                    .box(arm, "elbow" + s, BONE, side * 0.94f, -0.02f, -0.36f, 0.15f, 0.15f, 0.15f)
                    .strut(arm, "forearm" + s, PALE,
                            side * 0.94f, -0.02f, -0.36f, side * 0.74f, -0.80f, 0.12f, 0.09f)
                    .strut(leg, "thigh" + s, PALE,
                            side * 0.16f, -1.20f, -0.52f, side * 0.96f, -0.82f, -0.74f, 0.12f)
                    .box(leg, "knee" + s, BONE, side * 0.96f, -0.82f, -0.74f, 0.15f, 0.15f, 0.15f)
                    .strut(leg, "shin" + s, PALE,
                            side * 0.96f, -0.82f, -0.74f, side * 0.80f, -1.78f, -0.34f, 0.09f);
            for (int claw = -1; claw <= 1; claw++) {
                m.strut(arm, "claw" + s + "_" + (claw + 1), BONE,
                        side * 0.74f, -0.80f, 0.12f,
                        side * 0.70f + claw * 0.10f, -1.03f, 0.25f, 0.035f);
            }
        }
        return m.build();
    }
}
