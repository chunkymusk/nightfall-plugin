package dev.nightfall.game;

import java.util.List;

/**
 * A scripted moment. It happens when the player walks into its zone or uses its switch, and
 * otherwise at its deadline, so that someone who stands still gets it anyway. Flags let one beat
 * depend on what the player chose earlier.
 *
 * @param zone     the map zone that triggers it, or {@code null}
 * @param use      the switch that triggers it when used, or {@code null}
 * @param earliest not before this fraction of the time up to the forced chase
 * @param deadline at this fraction at the latest; {@link #NEVER} means never on time alone
 * @param requires only if this flag is set, or {@code null}
 * @param unless   never once this flag is set, or {@code null}
 */
public record Beat(String name, Phase phase, String zone, String use, double earliest,
                   double deadline, String requires, String unless, List<Action> actions) {

    /** A deadline that never comes: the beat waits for its zone or switch. */
    public static final double NEVER = 2.0;

    public Beat {
        if (earliest < 0 || deadline < earliest || deadline > NEVER) {
            throw new IllegalArgumentException("Bad timing: " + name);
        }
        if (phase != Phase.EXPLORE && phase != Phase.TENSION) {
            throw new IllegalArgumentException("Beats belong to the build-up: " + name);
        }
        actions = List.copyOf(actions);
    }

    /** A beat triggered by a zone or by time. */
    public Beat(String name, Phase phase, String zone, double earliest, double deadline,
                List<Action> actions) {
        this(name, phase, zone, null, earliest, deadline, null, null, actions);
    }
}
