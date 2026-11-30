package dev.nightfall.scare;

import dev.nightfall.anim.Keyframe;
import dev.nightfall.anim.Model;
import dev.nightfall.anim.Pose;
import java.util.List;

/**
 * One kind of jumpscare. Plain data and math: the runtime does the spawning, effects, sounds and
 * cleanup. Every scare builds up until {@link #hitTick()}, then lunges at the camera.
 *
 * <p>To add one, implement this interface and register it in {@link ScareRegistry#defaults()}.
 */
public interface Scare {

    /** Shortest time between the hit and the end of a scare. */
    int MIN_TICKS_AFTER_HIT = 20;

    /** Stable lower-case id used by the command and the config. */
    String id();

    String displayName();

    int defaultDurationTicks();

    /** Tick on which the figure lunges. */
    int hitTick();

    default int minDurationTicks() {
        return hitTick() + MIN_TICKS_AFTER_HIT;
    }

    /** Longest it may be configured to run. */
    default int maxDurationTicks() {
        return 200;
    }

    /** Whether the darkness effect is on at this tick. */
    default boolean darknessOn(int tick, int durationTicks) {
        return tick >= 0 && tick < durationTicks;
    }

    Model model();

    /** Layered sounds; those at {@link #hitTick()} are the scream. */
    List<SoundCue> defaultSounds();

    /** How far behind its resting spot the figure would like to start, in model units. */
    double approachDistance();

    /** The pose whose size is used to keep the figure out of walls and ceilings. */
    default Pose fitPose() {
        return Pose.REST;
    }

    /** Pose the figure spawns in. */
    Pose spawnPose(Space space);

    /** Keyframes after the spawn pose, in ascending tick order, all before the duration. */
    List<Keyframe> keyframes(int durationTicks, Space space);

    /** Whether a blindness pulse is on at this tick. */
    default boolean blindnessOn(int tick, int durationTicks) {
        return tick >= 0 && tick < durationTicks && tick % 10 < 3;
    }
}
