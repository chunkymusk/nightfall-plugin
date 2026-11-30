package dev.nightfall.game;

import static dev.nightfall.audio.SoundId.BREATH;
import static dev.nightfall.audio.SoundId.CREAK;
import static dev.nightfall.audio.SoundId.DOOR_CREAK;
import static dev.nightfall.audio.SoundId.DRIP;
import static dev.nightfall.audio.SoundId.FOOTSTEPS;
import static dev.nightfall.audio.SoundId.GIGGLE;
import static dev.nightfall.audio.SoundId.KNOCK;
import static dev.nightfall.audio.SoundId.MACHINE;
import static dev.nightfall.audio.SoundId.MUSICBOX;
import static dev.nightfall.audio.SoundId.SCREAM_DISTANT;
import static dev.nightfall.audio.SoundId.THUNDER;
import static dev.nightfall.audio.SoundId.VENT_BANG;
import static dev.nightfall.audio.SoundId.WHISPER;
import static dev.nightfall.game.Action.around;
import static dev.nightfall.game.Action.at;
import static dev.nightfall.game.Action.play;
import static dev.nightfall.game.Phase.EXPLORE;
import static dev.nightfall.game.Phase.TENSION;

import dev.nightfall.game.Action.Arm;
import dev.nightfall.game.Action.Flag;
import dev.nightfall.game.Action.Flash;
import dev.nightfall.game.Action.Flicker;
import dev.nightfall.game.Action.Follow;
import dev.nightfall.game.Action.Glimpse;
import dev.nightfall.game.Action.Hunt;
import dev.nightfall.game.Action.Light;
import dev.nightfall.game.Action.Look;
import dev.nightfall.game.Action.Move;
import dev.nightfall.game.Action.PowerOut;
import dev.nightfall.game.Action.Slam;
import dev.nightfall.game.Action.Take;
import dev.nightfall.geom.Vec3;
import dev.nightfall.map.GrannyHouseMap;
import dev.nightfall.map.HospitalMap;
import dev.nightfall.map.NightForestMap;
import dev.nightfall.map.ToyFactoryMap;
import dev.nightfall.pack.FigureKind;
import java.util.List;

/**
 * The four scenes. Each is a short story on its map: the way in slams shut, a sound draws the
 * player somewhere and the view turns to it, something moves, the key (or a lever) waits in that
 * room, taking it brings the creature, and the player hides or runs for the exit. No scene says or
 * writes anything.
 */
public final class Scenes {

    /** Set when the creature has started its hunt, so that it hunts only once. */
    static final String HUNTED = "hunted";
    /** The flag a key prop sets when taken. */
    static final String KEY = "key";

    private Scenes() {
    }

    public static List<SceneDef> all() {
        return List.of(granny(), factory(), forest(), hospital());
    }

    private static Beat beat(String name, Phase phase, String zone, double earliest,
                             double deadline, Action... actions) {
        return new Beat(name, phase, zone, null, earliest, deadline, null, null,
                List.of(actions));
    }

    /** Happens when the player uses the switch, if the flags allow. */
    private static Beat use(String name, String use, String requires, String unless,
                            Action... actions) {
        return new Beat(name, TENSION, null, use, 0.0, Beat.NEVER, requires, unless,
                List.of(actions));
    }

    /** Happens at its deadline (or in its zone) unless the flag is already set. */
    private static Beat unless(String name, String zone, double earliest, double deadline,
                               String unless, Action... actions) {
        return new Beat(name, TENSION, zone, null, earliest, deadline, null, unless,
                List.of(actions));
    }

    /** Happens at its deadline only if the flag is set. */
    private static Beat requires(String name, double earliest, double deadline, String requires,
                                 Action... actions) {
        return new Beat(name, TENSION, null, null, earliest, deadline, requires, null,
                List.of(actions));
    }

    /** The key beats: taking it the first time starts the hunt; after the hunt it is just taken. */
    private static List<Beat> key(Action... hunt) {
        Action[] first = new Action[hunt.length + 2];
        first[0] = new Take(KEY);
        first[1] = new Flag(HUNTED);
        System.arraycopy(hunt, 0, first, 2, hunt.length);
        return List.of(use("key", KEY, null, HUNTED, first),
                use("key_late", KEY, HUNTED, null, new Take(KEY)));
    }

    private static List<Beat> join(List<Beat> first, Beat... rest) {
        List<Beat> all = new java.util.ArrayList<>(first);
        all.addAll(List.of(rest));
        return all;
    }

    static SceneDef granny() {
        List<Beat> beats = join(key(new PowerOut(16), around(BREATH, 0.6f, 0f, -0.5f),
                        new Hunt("hall_end", "hall_top", 110)),
                beat("shut_in", EXPLORE, null, 0.0, 0.02,
                        new Slam("front"), around(CREAK, 0f, 2f, -3f)),
                beat("lure", EXPLORE, "hall_a", 0.05, 0.12,
                        new Move("parlour_door", DOOR_CREAK), at(MUSICBOX, "parlour_far"),
                        new Look("parlour_far"), new Flicker("parlour", 5)),
                beat("rocking", TENSION, "parlour", 0.12, 0.3,
                        new Move("chair", CREAK), around(WHISPER, 0.7f, 0f, -0.6f),
                        new Flicker("parlour", 3), new Flash(2)),
                beat("upstairs", TENSION, null, 0.2, 0.38,
                        around(FOOTSTEPS, 0f, 3.5f, -1f), new Flash(2)),
                unless("she_comes", null, 0.5, 0.55, HUNTED, new Flag(HUNTED),
                        at(KNOCK, "hall_end"), new Look("hall_end"),
                        new Hunt("hall_end", "hall_top", 110)),
                requires("knocking", 0.7, 0.75, "hid",
                        at(KNOCK, "entry_back"), new Flicker("entry", 4)),
                beat("at_your_ear", TENSION, null, 0.84, 0.9,
                        around(BREATH, 0.35f, 0f, -0.35f), new Flash(2)));
        return new SceneDef("granny", "Granny's House", FigureKind.GRANNY, 0,
                GrannyHouseMap::build, beats, null, 20, "front", KEY, "hide");
    }

    static SceneDef factory() {
        Vec3 overhead = new Vec3(0.0, 3.2, -1.5);
        List<Beat> beats = join(key(new Hunt("hall_corner", "crates", 100),
                        at(GIGGLE, "hall_corner")),
                beat("shut_in", EXPLORE, null, 0.0, 0.02,
                        new Slam("loading"), at(MACHINE, "hall_corner")),
                beat("lure", EXPLORE, "hall_front", 0.04, 0.1,
                        at(MUSICBOX, "door_far", 1.0f), new Look("door_far"),
                        new Move("toy", CREAK), new Flicker("hall_c", 4)),
                use("lights", "lever_lights", null, "chose", new Flag("chose"),
                        new Move("lever_lights", MACHINE), new Light("hall_a", true),
                        new Light("hall_b", true), at(MUSICBOX, "door_far", 0.86f),
                        new Glimpse("door_far", 40)),
                use("power", "lever_power", null, "chose", new Flag("chose"), new Flag(KEY),
                        new Flag(HUNTED), new Move("lever_power", MACHINE), new PowerOut(40),
                        at(MUSICBOX, "dock_mid", 0.6f), new Hunt("hall_corner", "crates", 100)),
                beat("vents", TENSION, null, 0.16, 0.24,
                        new Follow(VENT_BANG, 16, 120, overhead), new Flash(2)),
                beat("reach", TENSION, "hall_mid", 0.22, 0.34,
                        new Arm("arm_left", 40), around(GIGGLE, -2f, 0f, -2f)),
                beat("glitch", TENSION, null, 0.3, 0.42, new Flash(3), new Flicker("hall_c", 3)),
                unless("no_choice", null, 0.45, 0.5, "chose", new Flag("chose"),
                        new Flag(HUNTED), new PowerOut(30), at(MUSICBOX, "dock_mid", 0.7f),
                        new Hunt("hall_corner", "crates", 100)),
                requires("fake_out", 0.7, 0.75, "hid",
                        new Slam("hall"), new Flicker("entry", 4)),
                beat("at_your_ear", TENSION, null, 0.84, 0.9,
                        around(GIGGLE, 0.3f, 0.3f, -0.4f), new Flash(2)));
        return new SceneDef("factory", "Toy Factory", FigureKind.PLUSH, 1,
                ToyFactoryMap::build, beats, null, 12, "loading", KEY, "hide");
    }

    static SceneDef forest() {
        List<Beat> beats = join(key(new PowerOut(14), at(SCREAM_DISTANT, "clearing_far"),
                        new Hunt("clearing_far", "trail_end", 110)),
                beat("shut_in", EXPLORE, null, 0.0, 0.02,
                        new Slam("gate"), play(THUNDER, 0.6f, 0.8f)),
                beat("lure", EXPLORE, "trail", 0.05, 0.12,
                        at(MUSICBOX, "clearing_far", 0.9f), new Look("clearing_far"),
                        new Flicker("clearing", 4)),
                beat("grave", TENSION, "clearing", 0.12, 0.28,
                        new Move("grave", CREAK), around(WHISPER, -0.7f, 0f, -0.5f),
                        new Flash(2)),
                beat("watching", TENSION, null, 0.3, 0.45, new Glimpse("clearing_far", 35)),
                beat("followed", TENSION, null, 0.2, 0.38,
                        around(FOOTSTEPS, 0f, 0f, -5f), new Flash(2)),
                unless("it_comes", null, 0.5, 0.55, HUNTED, new Flag(HUNTED),
                        play(THUNDER, 1f, 0.6f), new Look("clearing_far"),
                        new Hunt("clearing_far", "trail_end", 110)),
                requires("knocking", 0.7, 0.75, "hid",
                        new Slam("gate"), new Flicker("start", 4)),
                beat("at_your_ear", TENSION, null, 0.84, 0.9,
                        around(BREATH, -0.35f, 0f, -0.35f), new Flash(2)));
        return new SceneDef("forest", "Night Forest", FigureKind.FACELESS, 2,
                NightForestMap::build, beats, null, 22, "gate", KEY, "hide");
    }

    static SceneDef hospital() {
        List<Beat> beats = join(key(new PowerOut(14), at(SCREAM_DISTANT, "corridor_end"),
                        new Hunt("corridor_end", "corridor_top", 100)),
                beat("shut_in", EXPLORE, null, 0.0, 0.02,
                        new Slam("reception"), around(DRIP, 2f, 0f, 2f)),
                beat("lure", EXPLORE, "corridor_a", 0.05, 0.12,
                        new Move("ward_door", DOOR_CREAK), at(KNOCK, "ward_b_far"),
                        new Look("ward_b_far"), new Flicker("ward_b", 4)),
                beat("ward_a", TENSION, "ward_a", 0.08, Beat.NEVER,
                        new Move("ward_a_door", DOOR_CREAK), new Flag("wrong_ward"),
                        new Flash(3), new PowerOut(24), around(BREATH, 0.5f, 0f, -0.5f)),
                beat("ward_b", TENSION, "ward_b", 0.08, 0.3,
                        around(WHISPER, 0.8f, 0f, -0.4f), new Flicker("ward_b", 3),
                        new Flash(2)),
                beat("ceiling", TENSION, null, 0.25, 0.4,
                        around(FOOTSTEPS, 0f, 3.5f, 1f), new Flash(2)),
                unless("it_comes", null, 0.5, 0.55, HUNTED, new Flag(HUNTED),
                        at(SCREAM_DISTANT, "corridor_end"), new Look("corridor_end"),
                        new Hunt("corridor_end", "corridor_top", 100)),
                requires("fake_out", 0.7, 0.75, "hid",
                        new Slam("corridor"), new Flicker("reception", 4)),
                beat("at_your_ear", TENSION, null, 0.84, 0.9,
                        around(BREATH, 0.35f, 0f, -0.35f), new Flash(2)));
        return new SceneDef("hospital", "Abandoned Hospital", FigureKind.CRAWLER, 3,
                HospitalMap::build, beats, null, 20, "reception", KEY, "hide");
    }
}
