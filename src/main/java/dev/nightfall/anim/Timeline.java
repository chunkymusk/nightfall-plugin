package dev.nightfall.anim;

import java.util.ArrayList;
import java.util.List;

/** Builds the keyframes of one scare in tick order, dropping any that fall outside its duration. */
public final class Timeline {

    /** The first animation waits this long so the client has the spawn pose to interpolate from. */
    public static final int FIRST_TICK = 2;

    /** Pose number {@code step} of a repeating motion. Strength falls from 1 toward one half. */
    @FunctionalInterface
    public interface Motion {
        Pose pose(int step, float strength);
    }

    private final int durationTicks;
    private final List<Keyframe> frames = new ArrayList<>();
    private int lastTick = FIRST_TICK - 1;

    public Timeline(int durationTicks) {
        this.durationTicks = durationTicks;
    }

    /** @throws IllegalArgumentException if the tick is not after the previous keyframe */
    public Timeline at(int tick, int interpolationTicks, Pose pose) {
        if (tick <= lastTick) {
            throw new IllegalArgumentException("Keyframe " + tick + " is not after " + lastTick);
        }
        lastTick = tick;
        if (tick < durationTicks) {
            frames.add(new Keyframe(tick, interpolationTicks, pose));
        }
        return this;
    }

    /** Repeats a motion every {@code every} ticks from {@code from} until the scare ends. */
    public Timeline repeat(int from, int every, Motion motion) {
        int step = 0;
        for (int tick = from; tick < durationTicks; tick += every, step++) {
            at(tick, every, motion.pose(step, 1f - 0.5f * tick / durationTicks));
        }
        return this;
    }

    public List<Keyframe> build() {
        return List.copyOf(frames);
    }
}
