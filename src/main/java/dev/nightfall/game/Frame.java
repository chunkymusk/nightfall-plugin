package dev.nightfall.game;

import dev.nightfall.audio.SoundId;
import dev.nightfall.geom.Vec3;
import java.util.List;

/**
 * What one tick of a scene looks and sounds like. At most one of {@code figure}, {@code arm} and
 * {@code face} is present: there is only ever one creature.
 *
 * @param figure    the creature standing or running in the map, or {@code null}
 * @param arm       its arm reaching round a corner, or {@code null}
 * @param face      its face in front of the camera, or {@code null}
 * @param blindness whether a blindness pulse (or the final fade to black) is on
 * @param slowness  whether the brief slowness at the very end is on
 * @param finished  the scene is over; send the player home
 */
public record Frame(Phase phase, List<Cue> cues, Figure figure, Arm arm, Face face,
                    boolean blindness, boolean slowness, boolean finished) {

    /** Something that happens once. */
    public sealed interface Cue {

        /** @param at where it comes from in map coordinates, or {@code null} for the listener */
        record Sound(SoundId sound, Vec3 at, float volume, float pitch) implements Cue {
        }

        record Lamp(String lamp, boolean lit) implements Cue {
        }

        /** Applies a set piece of the map. */
        record Piece(String piece) implements Cue {
        }

        /** A prop is taken and disappears. */
        record Take(String prop) implements Cue {
        }

        /** Turn the player's view smoothly toward this point, in map coordinates. */
        record Look(Vec3 at) implements Cue {
        }

        /** Every sound still ringing is cut: the silence before the scare. */
        record Hush() implements Cue {
        }

        /** The camera jolts, as when hit. */
        record Shake() implements Cue {
        }
    }

    /**
     * @param appearance changes whenever the creature turns up somewhere new, so that it is spawned
     *                   there rather than slid there
     * @param feet       map coordinates
     * @param yaw        Minecraft yaw it faces
     */
    public record Figure(int appearance, Vec3 feet, float yaw, boolean chasing) {
    }

    /** @param extended whether it is reaching out or drawing back */
    public record Arm(int appearance, String arm, boolean extended) {
    }

    /**
     * @param distance blocks from the eye to the face, always 0.4 to 0.7
     * @param right    small shake, blocks
     * @param up       small shake, blocks
     * @param payoff   false for the few-tick flashes of the build-up
     * @param since    ticks since the finale began, or -1 for a flash; drives the full-screen frames
     */
    public record Face(int appearance, double distance, double right, double up, boolean payoff,
                       int since) {
    }
}
