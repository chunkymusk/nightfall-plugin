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
 * An original old woman: grey bun, pale face, dark eyes and a nightgown. She limps closer, lunges
 * and swings a bat across the view.
 */
final class GrannyScare implements Scare {

    private static final int HIT = 30;
    private static final int STEP = 5;

    private static final Material SKIN = Material.CALCITE;
    private static final Material CREASE = Material.WHITE_TERRACOTTA;
    private static final Material HAIR = Material.LIGHT_GRAY_WOOL;
    private static final Material GOWN = Material.LIGHT_BLUE_TERRACOTTA;
    private static final Material LACE = Material.WHITE_WOOL;
    private static final Material DARK = Material.BLACK_CONCRETE;
    private static final Material TOOTH = Material.SMOOTH_SANDSTONE;
    private static final Material WOOD = Material.OAK_PLANKS;
    private static final Material GRIP = Material.BLACK_WOOL;

    private final Model model = build();

    @Override
    public String id() {
        return "granny";
    }

    @Override
    public String displayName() {
        return "Night Granny";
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
                // A creaking door, her muttering and shuffling steps
                SoundCue.of(0, "block.wooden_door.open", 0.5f),
                SoundCue.of(4, "entity.warden.heartbeat", 0.7f),
                SoundCue.of(7, "block.wood.step", 0.6f),
                SoundCue.of(12, "entity.witch.ambient", 0.55f),
                SoundCue.of(17, "block.wood.step", 0.6f),
                SoundCue.of(22, "entity.warden.heartbeat", 1.0f),
                SoundCue.of(27, "block.wood.step", 0.7f),
                SoundCue.of(HIT, "entity.goat.screaming.ambient", 0.6f),
                SoundCue.of(HIT, "entity.ghast.scream", 1.3f),
                SoundCue.of(HIT, "entity.witch.celebrate", 0.5f),
                SoundCue.of(HIT, "entity.warden.roar", 1.8f),
                // Bat swings
                SoundCue.of(HIT + 5, "entity.player.attack.sweep", 0.6f),
                SoundCue.of(HIT + 6, "entity.zombie.attack_wooden_door", 1.2f),
                SoundCue.of(HIT + 17, "entity.player.attack.sweep", 0.7f),
                SoundCue.of(HIT + 18, "entity.zombie.attack_wooden_door", 1.4f),
                SoundCue.of(HIT + 20, "entity.goat.screaming.ambient", 0.8f),
                SoundCue.of(HIT + 29, "entity.player.attack.sweep", 0.6f));
    }

    @Override
    public double approachDistance() {
        return 2.8;
    }

    @Override
    public Pose spawnPose(Space space) {
        return creeping(recede(space), 0, 0f);
    }

    @Override
    public List<Keyframe> keyframes(int durationTicks, Space space) {
        float back = recede(space);
        Timeline timeline = new Timeline(durationTicks);
        // Build-up: a slow, lopsided shuffle toward the target
        int step = 1;
        for (int tick = 2; tick + STEP <= HIT; tick += STEP, step++) {
            timeline.at(tick, STEP, creeping(back, step, (float) tick / HIT));
        }
        return timeline
                .at(HIT, 3, windUp(1.15f, 0.42f))
                .at(HIT + 5, 2, swing(1.12f, 0.35f))
                .repeat(HIT + 8, 3, (n, strength) -> {
                    float side = n % 2 == 0 ? 1f : -1f;
                    Pose pose = n % 4 == 3 ? swing(1.12f, 0.36f) : windUp(1.1f, 0.32f);
                    return pose.at(0.07f * side * strength, 0.03f * side * strength, pose.offsetZ())
                            .with(Joint.HEAD, JointPose.of(0f, 0f, 14f * side * strength));
                })
                .build();
    }

    private static float recede(Space space) {
        return Math.min(space.recede(), 2.8f);
    }

    /** Hunched and limping; {@code progress} runs from 0 at the start to 1 at the hit. */
    private static Pose creeping(float recede, int step, float progress) {
        float side = step % 2 == 0 ? 1f : -1f;
        return Pose.scaled(0.9f)
                .at(0.07f * side, step % 2 == 0 ? 0f : -0.07f, -recede * (1f - 0.55f * progress))
                .turned(0f, 0f, 4f * side)
                .with(Joint.BODY, JointPose.pitch(6f))
                .with(Joint.HEAD, JointPose.of(-6f, 0f, 14f * side))
                .jaw(3f);
    }

    /** Bat drawn back high, free hand clawing forward. */
    private static Pose windUp(float scale, float forward) {
        return Pose.scaled(scale).at(0f, 0f, forward).jaw(34f)
                .with(Joint.LEFT_ARM, JointPose.of(-18f, 0f, -22f))
                .with(Joint.RIGHT_ARM, JointPose.of(-12f, 0f, 22f))
                .with(Joint.PROP, JointPose.of(-35f, 0f, -25f));
    }

    /** Bat swept across the front of the face. */
    private static Pose swing(float scale, float forward) {
        return Pose.scaled(scale).at(0f, 0f, forward).jaw(42f)
                .with(Joint.LEFT_ARM, JointPose.of(-10f, 0f, -35f))
                .with(Joint.RIGHT_ARM, JointPose.of(-12f, 0f, -8f))
                .with(Joint.PROP, JointPose.of(40f, 0f, 78f));
    }

    private static Model build() {
        ModelBuilder m = new ModelBuilder()
                .pivot(Joint.BODY, 0f, -1.45f, -0.18f)
                .pivot(Joint.HEAD, 0f, -0.40f, -0.12f)
                .pivot(Joint.JAW, 0f, -0.12f, -0.12f)
                .pivot(Joint.LEFT_ARM, -0.38f, -0.66f, -0.16f)
                .pivot(Joint.RIGHT_ARM, 0.38f, -0.66f, -0.16f)
                .pivot(Joint.PROP, 0.62f, -0.56f, 0.20f);

        // Pale head with grey hair pulled into a bun
        m.box(Joint.HEAD, "head", SKIN, 0f, 0.02f, -0.06f, 0.60f, 0.62f, 0.50f)
                .box(Joint.HEAD, "hair_top", HAIR, 0f, 0.36f, -0.07f, 0.68f, 0.14f, 0.58f)
                .box(Joint.HEAD, "hair_fringe", HAIR, 0f, 0.30f, 0.18f, 0.50f, 0.07f, 0.05f)
                .box(Joint.HEAD, "hair_back", HAIR, 0f, 0.06f, -0.34f, 0.68f, 0.60f, 0.12f)
                .box(Joint.HEAD, "bun", HAIR, 0f, 0.55f, -0.18f, 0.30f, 0.28f, 0.30f)
                .tilted(Joint.HEAD, "bun_twist", HAIR, 0f, 0.55f, -0.179f, 0.26f, 0.26f, 0.29f, 0f, 45f)
                .tilted(Joint.HEAD, "hair_pin", Material.IRON_BLOCK,
                        0.02f, 0.58f, -0.02f, 0.42f, 0.025f, 0.025f, 0f, 24f)
                .box(Joint.HEAD, "forehead_line", CREASE, 0f, 0.22f, 0.192f, 0.34f, 0.016f, 0.012f)
                .box(Joint.HEAD, "mouth_back", DARK, 0f, -0.215f, 0.175f, 0.30f, 0.15f, 0.04f)
                .box(Joint.HEAD, "nose_bridge", CREASE, 0f, -0.01f, 0.22f, 0.08f, 0.17f, 0.07f)
                .box(Joint.HEAD, "nose_hook", CREASE, 0f, -0.095f, 0.25f, 0.11f, 0.07f, 0.09f)
                .box(Joint.HEAD, "tooth_up_left", TOOTH, -0.085f, -0.165f, 0.20f, 0.045f, 0.06f, 0.02f)
                .box(Joint.HEAD, "tooth_up_right", TOOTH, 0.05f, -0.155f, 0.20f, 0.04f, 0.045f, 0.02f);
        for (int side : new int[] {-1, 1}) {
            String s = side < 0 ? "_left" : "_right";
            m.box(Joint.HEAD, "hair_side" + s, HAIR, side * 0.33f, 0.10f, -0.08f, 0.09f, 0.46f, 0.50f)
                    .strut(Joint.HEAD, "strand" + s, HAIR,
                            side * 0.27f, 0.32f, 0.20f, side * 0.38f, -0.34f, 0.17f, 0.035f)
                    .box(Joint.HEAD, "eye" + s, DARK, side * 0.145f, 0.08f, 0.195f, 0.19f, 0.15f, 0.02f)
                    .glow(Joint.HEAD, "glint" + s, Material.SEA_LANTERN,
                            side * 0.12f, 0.07f, 0.207f, 0.035f, 0.035f, 0.012f)
                    .tilted(Joint.HEAD, "brow" + s, HAIR,
                            side * 0.15f, 0.175f, 0.21f, 0.21f, 0.04f, 0.04f, 0f, side * 22f)
                    .tilted(Joint.HEAD, "cheek_line" + s, CREASE,
                            side * 0.18f, -0.12f, 0.192f, 0.022f, 0.17f, 0.012f, 0f, side * 28f);
        }
        m.box(Joint.JAW, "chin", SKIN, 0f, -0.345f, -0.02f, 0.42f, 0.11f, 0.42f)
                .box(Joint.JAW, "lip", CREASE, 0f, -0.285f, 0.19f, 0.30f, 0.025f, 0.03f)
                .box(Joint.JAW, "tooth_low", TOOTH, -0.01f, -0.255f, 0.195f, 0.04f, 0.045f, 0.02f);

        // Nightgown with a lace collar
        m.box(Joint.BODY, "neck", SKIN, 0f, -0.43f, -0.14f, 0.19f, 0.18f, 0.19f)
                .box(Joint.BODY, "collar", LACE, 0f, -0.56f, -0.10f, 0.50f, 0.09f, 0.42f)
                .box(Joint.BODY, "gown_top", GOWN, 0f, -0.90f, -0.18f, 0.66f, 0.62f, 0.36f)
                .box(Joint.BODY, "hunch", GOWN, 0f, -0.68f, -0.40f, 0.74f, 0.38f, 0.22f)
                .box(Joint.BODY, "gown_skirt", GOWN, 0f, -1.37f, -0.18f, 0.80f, 0.34f, 0.44f)
                .box(Joint.BODY, "gown_hem", GOWN, 0f, -1.64f, -0.18f, 0.94f, 0.22f, 0.54f)
                .box(Joint.BODY, "hem_lace", LACE, 0f, -1.77f, -0.18f, 0.96f, 0.05f, 0.56f)
                .box(Joint.BODY, "button_1", LACE, 0f, -0.70f, 0.01f, 0.055f, 0.055f, 0.02f)
                .box(Joint.BODY, "button_2", LACE, 0f, -0.86f, 0.01f, 0.055f, 0.055f, 0.02f)
                .box(Joint.BODY, "button_3", LACE, 0f, -1.02f, 0.01f, 0.055f, 0.055f, 0.02f);

        // Thin arms: the left hand claws, the right hand holds the bat up beside the head
        m.strut(Joint.LEFT_ARM, "upper_left", GOWN, -0.38f, -0.66f, -0.16f, -0.58f, -1.02f, -0.02f, 0.17f)
                .strut(Joint.LEFT_ARM, "fore_left", GOWN, -0.58f, -1.02f, -0.02f, -0.50f, -0.92f, 0.28f, 0.12f)
                .box(Joint.LEFT_ARM, "hand_left", SKIN, -0.49f, -0.90f, 0.33f, 0.14f, 0.12f, 0.11f)
                .strut(Joint.RIGHT_ARM, "upper_right", GOWN, 0.38f, -0.66f, -0.16f, 0.66f, -0.90f, -0.04f, 0.17f)
                .strut(Joint.RIGHT_ARM, "fore_right", GOWN, 0.66f, -0.90f, -0.04f, 0.62f, -0.60f, 0.18f, 0.12f)
                .box(Joint.RIGHT_ARM, "hand_right", SKIN, 0.62f, -0.56f, 0.20f, 0.14f, 0.14f, 0.14f);
        for (int finger = 0; finger < 3; finger++) {
            float x = -0.54f + 0.05f * finger;
            m.strut(Joint.LEFT_ARM, "finger_" + finger, SKIN,
                    x, -0.87f, 0.36f, x - 0.02f + 0.02f * finger, -0.80f, 0.47f, 0.028f);
        }
        m.strut(Joint.PROP, "bat_handle", WOOD, 0.61f, -0.72f, 0.20f, 0.65f, -0.28f, 0.20f, 0.07f)
                .box(Joint.PROP, "bat_knob", GRIP, 0.605f, -0.74f, 0.20f, 0.11f, 0.05f, 0.11f)
                .strut(Joint.PROP, "bat_grip", GRIP, 0.612f, -0.69f, 0.20f, 0.627f, -0.52f, 0.20f, 0.078f)
                .strut(Joint.PROP, "bat_neck", WOOD, 0.648f, -0.30f, 0.20f, 0.675f, -0.04f, 0.19f, 0.11f)
                .strut(Joint.PROP, "bat_barrel", WOOD, 0.672f, -0.08f, 0.19f, 0.75f, 0.50f, 0.18f, 0.16f);
        return m.build();
    }
}
