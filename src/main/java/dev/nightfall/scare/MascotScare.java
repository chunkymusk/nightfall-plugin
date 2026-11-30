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
 * An original animatronic bear with a top hat. It creeps closer with its head cocking from side to
 * side, then charges with arms raised and snaps its jaw.
 */
final class MascotScare implements Scare {

    private static final int HIT = 20;

    private static final Material FUR = Material.BROWN_WOOL;
    private static final Material FUR_DARK = Material.BROWN_TERRACOTTA;
    private static final Material MUZZLE = Material.WHITE_TERRACOTTA;
    private static final Material BLACK = Material.BLACK_CONCRETE;
    private static final Material RED = Material.RED_CONCRETE;
    private static final Material TOOTH = Material.QUARTZ_BLOCK;
    private static final Material METAL = Material.IRON_BLOCK;

    private final Model model = build();

    @Override
    public String id() {
        return "mascot";
    }

    @Override
    public String displayName() {
        return "Animatronic Bear";
    }

    @Override
    public int defaultDurationTicks() {
        return 60;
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
                SoundCue.of(0, "ambient.cave", 0.8f),
                SoundCue.of(1, "entity.warden.heartbeat", 0.8f),
                SoundCue.of(9, "entity.warden.heartbeat", 0.9f),
                SoundCue.of(15, "entity.warden.heartbeat", 1.1f),
                SoundCue.of(HIT, "entity.warden.roar", 1.3f),
                SoundCue.of(HIT, "entity.warden.sonic_boom", 1.0f),
                SoundCue.of(HIT, "entity.ghast.scream", 0.7f),
                SoundCue.of(HIT, "entity.fox.screech", 0.55f),
                // The jaw snaps
                SoundCue.of(HIT + 9, "entity.fox.screech", 0.8f),
                SoundCue.of(HIT + 9, "entity.evoker_fangs.attack", 0.6f),
                SoundCue.of(HIT + 17, "entity.evoker_fangs.attack", 0.7f),
                SoundCue.of(HIT + 25, "entity.evoker_fangs.attack", 0.6f),
                SoundCue.of(HIT + 33, "entity.evoker_fangs.attack", 0.7f));
    }

    @Override
    public double approachDistance() {
        return 2.4;
    }

    @Override
    public Pose spawnPose(Space space) {
        return Pose.scaled(0.75f).at(0f, 0f, -recede(space)).jaw(4f);
    }

    @Override
    public List<Keyframe> keyframes(int durationTicks, Space space) {
        float back = recede(space);
        return new Timeline(durationTicks)
                // Build-up: creep forward while the head cocks one way, then the other
                .at(2, 8, Pose.scaled(0.78f).at(0f, 0f, -back * 0.9f).jaw(4f)
                        .with(Joint.HEAD, JointPose.roll(16f)))
                .at(11, 6, Pose.scaled(0.8f).at(0f, 0f, -back * 0.75f).jaw(10f)
                        .with(Joint.HEAD, JointPose.roll(-18f)))
                .at(HIT, 3, lunge(1.15f, 0.4f, 46f))
                .at(HIT + 3, 2, lunge(1.08f, 0.28f, 30f))
                .repeat(HIT + 5, 2, (step, strength) -> {
                    float side = step % 2 == 0 ? 1f : -1f;
                    float bob = step % 4 < 2 ? 1f : -1f;
                    boolean snap = step % 4 == 2;
                    return lunge(1.08f, snap ? 0.4f : 0.28f, snap ? 2f : 32f)
                            .at(0.08f * side * strength, 0.04f * bob * strength, snap ? 0.4f : 0.28f)
                            .with(Joint.HEAD, JointPose.of(0f, 5f * side, 9f * side * strength));
                })
                .build();
    }

    private static float recede(Space space) {
        return Math.min(space.recede(), 2.4f);
    }

    /** Charging pose with both paws raised beside the head. */
    private static Pose lunge(float scale, float forward, float jaw) {
        return Pose.scaled(scale).at(0f, 0f, forward).jaw(jaw)
                .with(Joint.LEFT_ARM, JointPose.of(-35f, 0f, -45f))
                .with(Joint.RIGHT_ARM, JointPose.of(-35f, 0f, 45f));
    }

    private static Model build() {
        ModelBuilder m = new ModelBuilder()
                .pivot(Joint.HEAD, 0f, -0.45f, -0.22f)
                .pivot(Joint.JAW, 0f, -0.22f, -0.15f)
                .pivot(Joint.LEFT_ARM, -0.60f, -0.78f, -0.26f)
                .pivot(Joint.RIGHT_ARM, 0.60f, -0.78f, -0.26f);

        // Skull
        m.box(Joint.HEAD, "skull", FUR, 0f, 0.08f, -0.15f, 0.92f, 0.72f, 0.56f)
                .box(Joint.HEAD, "cheeks", FUR, 0f, 0.0f, -0.16f, 1.04f, 0.46f, 0.50f)
                .box(Joint.HEAD, "wire", METAL, 0.31f, 0.40f, 0.132f, 0.12f, 0.04f, 0.02f);

        for (int side : new int[] {-1, 1}) {
            String s = side < 0 ? "_left" : "_right";
            // Angry brows, then glowing eyes: black socket, froglight iris, end rod pupil
            m.tilted(Joint.HEAD, "brow" + s, FUR_DARK, side * 0.22f, 0.315f, 0.15f,
                            0.34f, 0.08f, 0.09f, 0f, side * 16f)
                    .box(Joint.HEAD, "eye_socket" + s, BLACK,
                            side * 0.22f, 0.17f, 0.135f, 0.24f, 0.19f, 0.03f)
                    .glow(Joint.HEAD, "eye_iris" + s, Material.OCHRE_FROGLIGHT,
                            side * 0.22f, 0.17f, 0.155f, 0.13f, 0.11f, 0.03f)
                    .glowTilted(Joint.HEAD, "eye_rod" + s, Material.END_ROD,
                            side * 0.22f, 0.17f, 0.19f, 0.45f, 0.07f, 0.45f, 90f, 0f);
            // Round ears
            m.box(Joint.HEAD, "ear_wide" + s, FUR, side * 0.46f, 0.52f, -0.18f, 0.30f, 0.22f, 0.12f)
                    .box(Joint.HEAD, "ear_tall" + s, FUR,
                            side * 0.46f, 0.52f, -0.181f, 0.22f, 0.30f, 0.119f)
                    .box(Joint.HEAD, "ear_inner" + s, MUZZLE,
                            side * 0.46f, 0.52f, -0.115f, 0.16f, 0.16f, 0.02f);
        }

        // Black top hat
        m.box(Joint.HEAD, "hat_brim", BLACK, 0f, 0.47f, -0.12f, 0.52f, 0.05f, 0.46f)
                .box(Joint.HEAD, "hat_crown", BLACK, 0f, 0.64f, -0.14f, 0.32f, 0.30f, 0.30f)
                .box(Joint.HEAD, "hat_band", RED, 0f, 0.53f, -0.14f, 0.33f, 0.06f, 0.31f);

        // Round snout from three stepped boxes
        m.box(Joint.HEAD, "snout_wide", MUZZLE, 0f, -0.075f, 0.22f, 0.50f, 0.17f, 0.22f)
                .box(Joint.HEAD, "snout_mid", MUZZLE, 0f, -0.075f, 0.215f, 0.42f, 0.23f, 0.25f)
                .box(Joint.HEAD, "snout_tall", MUZZLE, 0f, -0.075f, 0.21f, 0.30f, 0.27f, 0.28f)
                .box(Joint.HEAD, "nose", BLACK, 0f, 0.025f, 0.37f, 0.17f, 0.09f, 0.06f)
                .box(Joint.HEAD, "nose_tip", BLACK, 0f, -0.035f, 0.36f, 0.07f, 0.05f, 0.05f);

        // Upper teeth, with longer fangs on the outside
        m.box(Joint.HEAD, "tooth_up_1", TOOTH, -0.075f, -0.245f, 0.30f, 0.06f, 0.08f, 0.04f)
                .box(Joint.HEAD, "tooth_up_2", TOOTH, 0.0f, -0.245f, 0.31f, 0.06f, 0.08f, 0.04f)
                .box(Joint.HEAD, "tooth_up_3", TOOTH, 0.075f, -0.245f, 0.30f, 0.06f, 0.08f, 0.04f)
                .box(Joint.HEAD, "fang_up_left", TOOTH, -0.165f, -0.25f, 0.28f, 0.055f, 0.13f, 0.045f)
                .box(Joint.HEAD, "fang_up_right", TOOTH, 0.165f, -0.25f, 0.28f, 0.055f, 0.13f, 0.045f)
                .box(Joint.HEAD, "mouth_back", Material.NETHER_WART_BLOCK,
                        0f, -0.33f, -0.02f, 0.58f, 0.30f, 0.10f);

        // Lower jaw, modelled closed; the animation swings it open
        m.box(Joint.JAW, "jaw", FUR, 0f, -0.36f, 0.09f, 0.62f, 0.13f, 0.46f)
                .box(Joint.JAW, "chin", FUR_DARK, 0f, -0.44f, 0.07f, 0.44f, 0.07f, 0.38f)
                .box(Joint.JAW, "tongue", Material.RED_WOOL, 0f, -0.29f, 0.08f, 0.30f, 0.025f, 0.34f)
                .box(Joint.JAW, "tooth_low_1", TOOTH, -0.19f, -0.26f, 0.29f, 0.05f, 0.09f, 0.04f)
                .box(Joint.JAW, "tooth_low_2", TOOTH, -0.09f, -0.265f, 0.30f, 0.055f, 0.075f, 0.04f)
                .box(Joint.JAW, "tooth_low_3", TOOTH, 0.0f, -0.265f, 0.30f, 0.055f, 0.075f, 0.04f)
                .box(Joint.JAW, "tooth_low_4", TOOTH, 0.09f, -0.265f, 0.30f, 0.055f, 0.075f, 0.04f)
                .box(Joint.JAW, "tooth_low_5", TOOTH, 0.19f, -0.26f, 0.29f, 0.05f, 0.09f, 0.04f);

        // Torso
        m.box(Joint.BODY, "neck", METAL, 0f, -0.50f, -0.27f, 0.30f, 0.30f, 0.25f)
                .box(Joint.BODY, "chest", FUR, 0f, -1.0f, -0.28f, 1.0f, 0.72f, 0.46f)
                .box(Joint.BODY, "belly", MUZZLE, 0f, -1.05f, -0.035f, 0.56f, 0.52f, 0.05f)
                .box(Joint.BODY, "bowtie_knot", BLACK, 0f, -0.70f, -0.015f, 0.09f, 0.09f, 0.06f);
        for (int side : new int[] {-1, 1}) {
            String s = side < 0 ? "_left" : "_right";
            Joint arm = side < 0 ? Joint.LEFT_ARM : Joint.RIGHT_ARM;
            m.tilted(Joint.BODY, "bowtie" + s, RED, side * 0.12f, -0.70f, -0.025f,
                            0.17f, 0.13f, 0.04f, 0f, side * 10f)
                    .box(arm, "shoulder" + s, FUR_DARK, side * 0.62f, -0.82f, -0.28f, 0.28f, 0.32f, 0.34f)
                    .box(arm, "arm" + s, FUR, side * 0.66f, -1.18f, -0.22f, 0.21f, 0.46f, 0.22f)
                    .box(arm, "paw" + s, FUR_DARK, side * 0.66f, -1.49f, -0.20f, 0.27f, 0.20f, 0.27f)
                    .box(arm, "claw" + s, METAL, side * 0.66f, -1.61f, -0.10f, 0.20f, 0.08f, 0.05f);
        }
        return m.build();
    }
}
