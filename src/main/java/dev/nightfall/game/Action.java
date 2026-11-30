package dev.nightfall.game;

import dev.nightfall.audio.SoundId;
import dev.nightfall.geom.Vec3;

/** One thing a scripted moment does. Scenes have sound and sight only: no action shows text. */
public sealed interface Action {

    /**
     * A sound.
     *
     * @param around where it comes from as {@code (right, up, forward)} from the player, or
     *               {@code null}
     * @param spot   or the name of a place in the map it comes from, or {@code null}; with neither,
     *               it is heard at the listener
     */
    record Play(SoundId sound, float volume, float pitch, Vec3 around, String spot)
            implements Action {
    }

    /** A sound repeated every few ticks from a place that moves with the player. */
    record Follow(SoundId sound, int everyTicks, int forTicks, Vec3 around) implements Action {
    }

    /** A lamp catches for a moment; a steady lamp dies for a moment instead. */
    record Flicker(String lamp, int ticks) implements Action {
    }

    /** A door set in the wall bangs shut. */
    record Slam(String door) implements Action {
    }

    /** A set piece moves: a door swings, a chair turns, a lever is thrown. */
    record Move(String piece, SoundId sound) implements Action {
    }

    /** A pulse of blindness. */
    record Pulse(int ticks) implements Action {
    }

    /** Every lamp goes out, then they stutter back. */
    record PowerOut(int ticks) implements Action {
    }

    /** Lamps of this name stay lit (or dark) from now on. */
    record Light(String lamp, boolean lit) implements Action {
    }

    /** The creature is seen standing somewhere for at most this long. */
    record Glimpse(String spot, int ticks) implements Action {
    }

    /** A long arm reaches round a corner. */
    record Arm(String arm, int ticks) implements Action {
    }

    /** The face, in the player's face, for a few ticks. */
    record Flash(int ticks) implements Action {
    }

    /** The player's view turns smoothly toward a named spot, as if drawn to a sound. */
    record Look(String spot) implements Action {
    }

    /** Sets a flag that later beats may require or avoid. */
    record Flag(String flag) implements Action {
    }

    /** The player takes a prop (a key): it disappears from the map and sets a flag of its name. */
    record Take(String prop) implements Action {
    }

    /**
     * The creature walks from one spot to another. If it sees the player on the way, the chase
     * starts there and then; if it does not, it is gone and the flag {@code hid} is set.
     */
    record Hunt(String from, String to, int ticks) implements Action {
    }

    static Play play(SoundId sound) {
        return new Play(sound, 1f, 1f, null, null);
    }

    static Play play(SoundId sound, float volume, float pitch) {
        return new Play(sound, volume, pitch, null, null);
    }

    static Play around(SoundId sound, float right, float up, float forward) {
        return new Play(sound, 1f, 1f, new Vec3(right, up, forward), null);
    }

    static Play at(SoundId sound, String spot) {
        return new Play(sound, 1.6f, 1f, null, spot);
    }

    static Play at(SoundId sound, String spot, float pitch) {
        return new Play(sound, 1.6f, pitch, null, spot);
    }
}
