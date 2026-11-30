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
 * An original bald teacher in spectacles and a green shirt. Each ruler slap on the palm brings him
 * a step closer, then he charges.
 */
final class TeacherScare implements Scare {

    private static final int HIT = 28;
    /** Ticks on which the ruler starts coming down during the build-up. */
    private static final int[] SLAPS = {5, 12, 19, 24};

    private static final Material SKIN = Material.WHITE_TERRACOTTA;
    private static final Material NOSE = Material.PINK_TERRACOTTA;
    private static final Material SHIRT = Material.GREEN_WOOL;
    private static final Material TROUSERS = Material.GRAY_WOOL;
    private static final Material BLACK = Material.BLACK_CONCRETE;
    private static final Material WHITE = Material.QUARTZ_BLOCK;
    private static final Material LIP = Material.RED_TERRACOTTA;
    private static final Material RULER = Material.BAMBOO_PLANKS;

    private final Model model = build();

    @Override
    public String id() {
        return "teacher";
    }

    @Override
    public String displayName() {
        return "Strict Teacher";
    }

    @Override
    public int defaultDurationTicks() {
        return 70;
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
        cues.add(SoundCue.of(0, "block.bell.resonate", 0.7f));
        cues.add(SoundCue.of(2, "entity.warden.heartbeat", 0.8f));
        // The slap lands two ticks after the ruler starts to fall.
        for (int i = 0; i < SLAPS.length; i++) {
            slap(cues, SLAPS[i] + 2, 1.4f + 0.2f * i);
        }
        cues.add(SoundCue.of(HIT, "entity.goat.screaming.prepare_ram", 0.8f));
        cues.add(SoundCue.of(HIT, "entity.warden.roar", 1.7f));
        cues.add(SoundCue.of(HIT, "entity.fox.screech", 0.9f));
        cues.add(SoundCue.of(HIT, "entity.ghast.scream", 1.6f));
        // Impact of each chop during the charge.
        for (int tick = HIT + 14; tick <= HIT + 38; tick += 8) {
            slap(cues, tick, 1.8f);
        }
        cues.add(SoundCue.of(HIT + 20, "entity.goat.screaming.hurt", 0.7f));
        return List.copyOf(cues);
    }

    private static void slap(List<SoundCue> cues, int tick, float pitch) {
        cues.add(SoundCue.of(tick, "block.bamboo_wood.break", pitch));
        cues.add(SoundCue.of(tick, "entity.player.attack.crit", pitch));
    }

    @Override
    public double approachDistance() {
        return 2.8;
    }

    @Override
    public Pose spawnPose(Space space) {
        return ready(recede(space), 0);
    }

    @Override
    public List<Keyframe> keyframes(int durationTicks, Space space) {
        float back = recede(space);
        Timeline timeline = new Timeline(durationTicks);
        for (int i = 0; i < SLAPS.length; i++) {
            // Raise the ruler (the first one is already raised), then slap and jump closer
            if (i > 0) {
                int raise = Math.max(SLAPS[i] - 3, SLAPS[i - 1] + 2);
                timeline.at(raise, SLAPS[i] - raise, ready(back, i));
            }
            timeline.at(SLAPS[i], 2, ready(back, i + 1)
                    .with(Joint.PROP, JointPose.roll(108f))
                    .with(Joint.HEAD, JointPose.roll(i % 2 == 0 ? 12f : -12f))
                    .jaw(14f));
        }
        return timeline
                .at(HIT, 3, charge(1.15f, 0f, 0f, 0.55f, 0))
                .at(HIT + 4, 2, charge(1.1f, 0f, 0f, 0.47f, 1))
                .repeat(HIT + 6, 2, (step, strength) -> {
                    float side = step % 2 == 0 ? 1f : -1f;
                    return charge(1.1f, 0.06f * side * strength, step % 2 == 0 ? 0.07f : -0.05f,
                            0.45f + (step % 4 == 2 ? 0.08f : 0f), step);
                })
                .build();
    }

    private static float recede(Space space) {
        return Math.min(space.recede(), 2.8f);
    }

    /** Standing with the ruler held high, {@code steps} slaps into the approach. */
    private static Pose ready(float recede, int steps) {
        return Pose.scaled(0.9f)
                .at(0f, steps % 2 == 0 ? 0f : 0.05f, -recede * (1f - 0.14f * steps))
                .with(Joint.PROP, JointPose.roll(-12f))
                .jaw(0f);
    }

    /** Running at the viewer; the ruler chops down on every fourth step. */
    private static Pose charge(float scale, float x, float y, float z, int step) {
        boolean chop = step % 4 == 3;
        float stride = step % 2 == 0 ? 32f : -32f;
        return Pose.scaled(scale).at(x, y, z)
                .jaw(step % 2 == 0 ? 32f : 16f)
                .with(Joint.HEAD, JointPose.roll(step % 4 < 2 ? 7f : -7f))
                .with(Joint.LEFT_ARM, JointPose.of(-14f, 0f, -28f))
                .with(Joint.RIGHT_ARM, JointPose.of(chop ? -8f : -16f, 0f, chop ? 4f : 30f))
                .with(Joint.PROP, chop ? JointPose.of(35f, 0f, 62f) : JointPose.of(-12f, 0f, -30f))
                .with(Joint.LEFT_LEG, JointPose.pitch(stride))
                .with(Joint.RIGHT_LEG, JointPose.pitch(-stride));
    }

    private static Model build() {
        ModelBuilder m = new ModelBuilder()
                .pivot(Joint.HEAD, 0f, -0.42f, -0.12f)
                .pivot(Joint.JAW, 0f, -0.10f, -0.12f)
                .pivot(Joint.LEFT_ARM, -0.44f, -0.66f, -0.16f)
                .pivot(Joint.RIGHT_ARM, 0.44f, -0.66f, -0.16f)
                .pivot(Joint.PROP, 0.54f, -0.62f, 0.28f)
                .pivot(Joint.LEFT_LEG, -0.18f, -1.50f, -0.16f)
                .pivot(Joint.RIGHT_LEG, 0.18f, -1.50f, -0.16f);

        // Bald domed head
        m.box(Joint.HEAD, "skull", SKIN, 0f, 0.07f, -0.12f, 0.66f, 0.66f, 0.52f)
                .box(Joint.HEAD, "dome", SKIN, 0f, 0.45f, -0.13f, 0.52f, 0.12f, 0.42f)
                .box(Joint.HEAD, "crown", SKIN, 0f, 0.54f, -0.14f, 0.32f, 0.08f, 0.28f)
                .glow(Joint.HEAD, "shine", WHITE, -0.07f, 0.585f, -0.07f, 0.10f, 0.012f, 0.09f)
                .box(Joint.HEAD, "nose", NOSE, 0f, -0.04f, 0.19f, 0.11f, 0.17f, 0.10f)
                .box(Joint.HEAD, "mouth_back", BLACK, 0f, -0.23f, 0.14f, 0.42f, 0.15f, 0.025f)
                .box(Joint.HEAD, "lip_top", LIP, 0f, -0.145f, 0.158f, 0.46f, 0.028f, 0.02f)
                .box(Joint.HEAD, "teeth_top", WHITE, 0f, -0.182f, 0.16f, 0.36f, 0.05f, 0.015f)
                .box(Joint.HEAD, "gap_1", BLACK, -0.06f, -0.182f, 0.17f, 0.012f, 0.05f, 0.008f)
                .box(Joint.HEAD, "gap_2", BLACK, 0.06f, -0.182f, 0.17f, 0.012f, 0.05f, 0.008f)
                .box(Joint.HEAD, "bridge", BLACK, 0f, 0.11f, 0.185f, 0.08f, 0.02f, 0.02f);
        for (int side : new int[] {-1, 1}) {
            String s = side < 0 ? "_left" : "_right";
            float x = side * 0.165f;
            m.box(Joint.HEAD, "ear" + s, SKIN, side * 0.37f, 0.02f, -0.14f, 0.09f, 0.22f, 0.14f)
                    // Staring eyes behind square spectacles
                    .glow(Joint.HEAD, "eye" + s, WHITE, x, 0.09f, 0.148f, 0.19f, 0.15f, 0.015f)
                    .box(Joint.HEAD, "pupil" + s, BLACK, x - side * 0.02f, 0.085f, 0.162f, 0.04f, 0.04f, 0.012f)
                    .box(Joint.HEAD, "rim_top" + s, BLACK, x, 0.18f, 0.175f, 0.26f, 0.03f, 0.025f)
                    .box(Joint.HEAD, "rim_bottom" + s, BLACK, x, 0.0f, 0.175f, 0.26f, 0.025f, 0.025f)
                    .box(Joint.HEAD, "rim_in" + s, BLACK, x - side * 0.12f, 0.09f, 0.175f, 0.025f, 0.19f, 0.025f)
                    .box(Joint.HEAD, "rim_out" + s, BLACK, x + side * 0.12f, 0.09f, 0.175f, 0.025f, 0.19f, 0.025f)
                    .tilted(Joint.HEAD, "brow" + s, BLACK,
                            side * 0.17f, 0.275f, 0.16f, 0.25f, 0.055f, 0.04f, 0f, side * 24f);
        }
        m.box(Joint.JAW, "chin", SKIN, 0f, -0.345f, -0.09f, 0.52f, 0.12f, 0.46f)
                .box(Joint.JAW, "teeth_low", WHITE, 0f, -0.285f, 0.148f, 0.30f, 0.035f, 0.015f)
                .box(Joint.JAW, "lip_low", LIP, 0f, -0.31f, 0.147f, 0.42f, 0.022f, 0.02f);

        // Green shirt and grey trousers
        m.box(Joint.BODY, "neck", SKIN, 0f, -0.45f, -0.15f, 0.22f, 0.16f, 0.22f)
                .box(Joint.BODY, "torso", SHIRT, 0f, -0.97f, -0.17f, 0.80f, 0.76f, 0.38f)
                .box(Joint.BODY, "placket", Material.GREEN_CONCRETE, 0f, -0.98f, 0.025f, 0.07f, 0.70f, 0.015f)
                .box(Joint.BODY, "button_1", BLACK, 0f, -0.78f, 0.04f, 0.04f, 0.04f, 0.012f)
                .box(Joint.BODY, "button_2", BLACK, 0f, -0.98f, 0.04f, 0.04f, 0.04f, 0.012f)
                .box(Joint.BODY, "button_3", BLACK, 0f, -1.18f, 0.04f, 0.04f, 0.04f, 0.012f)
                .box(Joint.BODY, "pocket", Material.GREEN_CONCRETE, -0.23f, -0.85f, 0.028f, 0.18f, 0.17f, 0.015f)
                .box(Joint.BODY, "pen", LIP, -0.26f, -0.75f, 0.045f, 0.025f, 0.12f, 0.02f)
                .box(Joint.BODY, "belt", BLACK, 0f, -1.38f, -0.17f, 0.74f, 0.08f, 0.37f)
                .box(Joint.BODY, "hips", TROUSERS, 0f, -1.50f, -0.17f, 0.68f, 0.18f, 0.34f);
        for (int side : new int[] {-1, 1}) {
            String s = side < 0 ? "_left" : "_right";
            Joint leg = side < 0 ? Joint.LEFT_LEG : Joint.RIGHT_LEG;
            m.tilted(Joint.BODY, "collar" + s, WHITE,
                            side * 0.14f, -0.60f, 0.02f, 0.20f, 0.08f, 0.04f, 0f, side * 28f)
                    .strut(leg, "leg" + s, TROUSERS,
                            side * 0.18f, -1.52f, -0.17f, side * 0.20f, -2.30f, -0.17f, 0.24f)
                    .box(leg, "shoe" + s, BLACK, side * 0.20f, -2.36f, -0.08f, 0.26f, 0.14f, 0.42f);
        }

        // Left palm held out; right hand holds the ruler upright
        m.strut(Joint.LEFT_ARM, "sleeve_left", SHIRT, -0.44f, -0.66f, -0.16f, -0.62f, -1.02f, -0.02f, 0.19f)
                .strut(Joint.LEFT_ARM, "fore_left", SKIN, -0.62f, -1.02f, -0.02f, -0.32f, -0.94f, 0.24f, 0.12f)
                .box(Joint.LEFT_ARM, "palm_left", SKIN, -0.26f, -0.92f, 0.29f, 0.18f, 0.08f, 0.17f)
                .strut(Joint.RIGHT_ARM, "sleeve_right", SHIRT, 0.44f, -0.66f, -0.16f, 0.70f, -0.90f, -0.02f, 0.19f)
                .strut(Joint.RIGHT_ARM, "fore_right", SKIN, 0.70f, -0.90f, -0.02f, 0.56f, -0.66f, 0.24f, 0.12f)
                .box(Joint.RIGHT_ARM, "hand_right", SKIN, 0.54f, -0.62f, 0.27f, 0.15f, 0.15f, 0.14f)
                .box(Joint.PROP, "ruler", RULER, 0.54f, -0.17f, 0.36f, 0.13f, 1.08f, 0.03f);
        for (int mark = 0; mark < 7; mark++) {
            float width = mark % 2 == 0 ? 0.07f : 0.04f;
            m.box(Joint.PROP, "mark_" + mark, BLACK,
                    0.605f - width / 2f, -0.46f + 0.12f * mark, 0.378f, width, 0.015f, 0.008f);
        }
        return m.build();
    }
}
