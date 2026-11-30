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
 * An original tall, thin, faceless figure in a black suit with tendrils. It blinks in and out of
 * view like bad reception, each time somewhere closer, and then is suddenly there.
 */
final class FacelessScare implements Scare {

    private static final int HIT = 32;
    /** How far above eye level the blank head looms before it comes down. */
    private static final float LOOM = 0.45f;

    private static final Material SUIT = Material.BLACK_CONCRETE;
    private static final Material LAPEL = Material.BLACK_WOOL;
    private static final Material BLANK = Material.WHITE_CONCRETE;
    private static final Material SHIRT = Material.WHITE_WOOL;
    private static final Material TIE = Material.RED_NETHER_BRICKS;

    private final Model model = build();

    @Override
    public String id() {
        return "faceless";
    }

    @Override
    public String displayName() {
        return "Faceless Stranger";
    }

    @Override
    public int defaultDurationTicks() {
        return 72;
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
                // Eerie bed with a burst of static each time it blinks
                SoundCue.of(0, "ambient.cave", 0.6f),
                SoundCue.of(0, "entity.enderman.stare", 0.5f),
                SoundCue.of(7, "block.fire.extinguish", 0.6f),
                SoundCue.of(11, "block.sculk_sensor.clicking", 0.6f),
                SoundCue.of(17, "block.fire.extinguish", 0.8f),
                SoundCue.of(21, "block.sculk_sensor.clicking", 0.8f),
                SoundCue.of(26, "block.fire.extinguish", 1.2f),
                SoundCue.of(HIT, "entity.warden.sonic_boom", 0.8f),
                SoundCue.of(HIT, "entity.enderman.scream", 0.5f),
                SoundCue.of(HIT, "entity.elder_guardian.curse", 1.4f),
                SoundCue.of(HIT, "entity.ghast.scream", 0.5f),
                SoundCue.of(HIT + 9, "block.sculk_sensor.clicking", 1.8f),
                SoundCue.of(HIT + 20, "block.fire.extinguish", 0.5f),
                SoundCue.of(HIT + 18, "entity.enderman.scream", 0.7f));
    }

    @Override
    public double approachDistance() {
        return 3.0;
    }

    @Override
    public Pose spawnPose(Space space) {
        return standing(loom(space), 0f, -recede(space), 0f);
    }

    @Override
    public List<Keyframe> keyframes(int durationTicks, Space space) {
        float back = recede(space);
        float aside = Math.max(0f, Math.min(space.sideRoom() - 1.1f, 0.6f));
        float loom = loom(space);
        return new Timeline(durationTicks)
                // Blink out, reappear elsewhere and closer
                .at(7, 0, standing(loom, 0f, -back, 0f).hidden())
                .at(11, 0, standing(loom, -aside, -back * 0.75f, 12f))
                .at(17, 0, standing(loom, -aside, -back * 0.75f, 12f).hidden())
                .at(21, 0, standing(loom, aside, -back * 0.55f, -22f))
                .at(26, 0, standing(loom, aside, -back * 0.55f, -22f).hidden())
                .at(30, 0, standing(loom, 0f, -back * 0.35f, 28f))
                .at(HIT, 3, looming(1.12f, 0f, 0f, 0.58f, 0f, 0f))
                .at(HIT + 4, 2, looming(1.08f, 0f, 0f, 0.5f, -18f, 8f))
                .repeat(HIT + 6, 2, (step, strength) -> {
                    // Jitter like interference, with a single blink partway through
                    float x = new float[] {0.09f, -0.03f, -0.09f, 0.05f, 0.0f}[step % 5] * strength;
                    float y = new float[] {-0.02f, 0.05f, 0.0f, -0.05f}[step % 4] * strength;
                    float tilt = step % 6 < 3 ? 22f : -16f;
                    float writhe = step % 2 == 0 ? 14f : -10f;
                    Pose pose = looming(1.08f, x, y, 0.48f + (step % 3) * 0.05f, tilt * strength, writhe);
                    return step == 7 ? pose.hidden() : pose;
                })
                .build();
    }

    @Override
    public boolean blindnessOn(int tick, int durationTicks) {
        if (tick < 0 || tick >= durationTicks) {
            return false;
        }
        // Faster, uneven flicker during the build-up.
        return tick < HIT ? tick % 7 < 3 : tick % 10 < 2;
    }

    private static float recede(Space space) {
        return Math.min(space.recede(), 3.0f);
    }

    /** Looms less where the ceiling is low. */
    private static float loom(Space space) {
        return Math.max(0f, Math.min(space.headRoom() - 0.5f, LOOM));
    }

    private static Pose standing(float height, float x, float z, float headTilt) {
        return Pose.scaled(0.9f).at(x, height, z)
                .with(Joint.HEAD, JointPose.roll(headTilt))
                .with(Joint.LEFT_EXTRA, JointPose.roll(24f))
                .with(Joint.RIGHT_EXTRA, JointPose.roll(-24f));
    }

    /** Close up, arms opening and tendrils flared around the view. */
    private static Pose looming(float scale, float x, float y, float z, float headTilt, float writhe) {
        return Pose.scaled(scale).at(x, y, z)
                .with(Joint.HEAD, JointPose.of(0f, 0f, headTilt))
                .with(Joint.LEFT_ARM, JointPose.of(-22f, 0f, -34f - writhe * 0.5f))
                .with(Joint.RIGHT_ARM, JointPose.of(-22f, 0f, 34f - writhe * 0.5f))
                .with(Joint.LEFT_EXTRA, JointPose.of(0f, 12f, -10f + writhe))
                .with(Joint.RIGHT_EXTRA, JointPose.of(0f, -12f, 10f + writhe));
    }

    private static Model build() {
        ModelBuilder m = new ModelBuilder()
                .pivot(Joint.HEAD, 0f, -0.44f, -0.08f)
                .pivot(Joint.LEFT_ARM, -0.34f, -0.66f, -0.12f)
                .pivot(Joint.RIGHT_ARM, 0.34f, -0.66f, -0.12f)
                .pivot(Joint.LEFT_EXTRA, -0.15f, -0.95f, -0.28f)
                .pivot(Joint.RIGHT_EXTRA, 0.15f, -0.95f, -0.28f);

        // A blank head: three crossed boxes for a rounded shape and no face at all
        m.glow(Joint.HEAD, "head", BLANK, 0f, 0.02f, -0.07f, 0.48f, 0.62f, 0.44f)
                .glow(Joint.HEAD, "head_wide", BLANK, 0f, 0.0f, -0.075f, 0.58f, 0.44f, 0.38f)
                .glow(Joint.HEAD, "head_tall", BLANK, 0f, 0.03f, -0.08f, 0.36f, 0.76f, 0.34f);

        // Narrow black suit with a white shirt front and a dark red tie
        m.box(Joint.BODY, "neck", BLANK, 0f, -0.46f, -0.10f, 0.13f, 0.24f, 0.13f)
                .box(Joint.BODY, "shoulders", SUIT, 0f, -0.67f, -0.13f, 0.74f, 0.17f, 0.28f)
                .box(Joint.BODY, "chest", SUIT, 0f, -1.00f, -0.13f, 0.50f, 0.52f, 0.26f)
                .box(Joint.BODY, "waist", SUIT, 0f, -1.47f, -0.13f, 0.38f, 0.44f, 0.22f)
                .box(Joint.BODY, "hips", SUIT, 0f, -1.76f, -0.13f, 0.46f, 0.18f, 0.24f)
                .box(Joint.BODY, "shirt", SHIRT, 0f, -0.84f, 0.01f, 0.20f, 0.46f, 0.02f)
                .box(Joint.BODY, "tie_knot", TIE, 0f, -0.66f, 0.035f, 0.09f, 0.08f, 0.03f)
                .box(Joint.BODY, "tie", TIE, 0f, -0.99f, 0.03f, 0.06f, 0.60f, 0.02f);
        for (int side : new int[] {-1, 1}) {
            String s = side < 0 ? "_left" : "_right";
            Joint arm = side < 0 ? Joint.LEFT_ARM : Joint.RIGHT_ARM;
            Joint leg = side < 0 ? Joint.LEFT_LEG : Joint.RIGHT_LEG;
            Joint extra = side < 0 ? Joint.LEFT_EXTRA : Joint.RIGHT_EXTRA;
            m.strut(Joint.BODY, "lapel" + s, LAPEL,
                            side * 0.17f, -0.58f, 0.025f, side * 0.025f, -1.13f, 0.025f, 0.075f)
                    .tilted(Joint.BODY, "collar" + s, SHIRT,
                            side * 0.09f, -0.60f, 0.03f, 0.12f, 0.05f, 0.04f, 0f, side * 28f)
                    // Legs and very long arms
                    .strut(leg, "leg" + s, SUIT,
                            side * 0.13f, -1.80f, -0.13f, side * 0.17f, -3.35f, -0.13f, 0.17f)
                    .strut(arm, "upper_arm" + s, SUIT,
                            side * 0.36f, -0.66f, -0.12f, side * 0.50f, -1.45f, -0.14f, 0.13f)
                    .strut(arm, "forearm" + s, SUIT,
                            side * 0.50f, -1.45f, -0.14f, side * 0.52f, -2.20f, 0.0f, 0.10f)
                    .box(arm, "hand" + s, BLANK, side * 0.52f, -2.27f, 0.01f, 0.11f, 0.16f, 0.07f);
            for (int finger = -1; finger <= 1; finger++) {
                m.strut(arm, "finger" + s + "_" + (finger + 1), BLANK,
                        side * 0.52f + finger * 0.035f, -2.33f, 0.02f,
                        side * 0.52f + finger * 0.085f, -2.64f, 0.06f, 0.025f);
            }
            // Three curling tendrils from the back, thinning toward their tips
            tendril(m, extra, "high" + s, side, new float[][] {
                    {0.18f, -0.72f, -0.30f}, {0.66f, -0.30f, -0.38f},
                    {0.92f, 0.28f, -0.30f}, {0.74f, 0.66f, -0.14f}});
            tendril(m, extra, "mid" + s, side, new float[][] {
                    {0.18f, -1.00f, -0.30f}, {0.80f, -0.90f, -0.36f},
                    {1.14f, -0.48f, -0.24f}, {1.04f, -0.14f, -0.02f}});
            tendril(m, extra, "low" + s, side, new float[][] {
                    {0.16f, -1.30f, -0.30f}, {0.66f, -1.58f, -0.32f},
                    {1.06f, -1.52f, -0.18f}, {1.20f, -1.16f, 0.0f}});
        }
        return m.build();
    }

    private static void tendril(ModelBuilder m, Joint joint, String name, int side, float[][] path) {
        for (int i = 0; i + 1 < path.length; i++) {
            m.strut(joint, "tendril_" + name + "_" + i, SUIT,
                    side * path[i][0], path[i][1], path[i][2],
                    side * path[i + 1][0], path[i + 1][1], path[i + 1][2],
                    0.11f - 0.033f * i);
        }
    }
}
