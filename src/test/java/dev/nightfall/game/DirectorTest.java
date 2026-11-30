package dev.nightfall.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.nightfall.audio.SoundId;
import dev.nightfall.game.Frame.Cue;
import dev.nightfall.geom.Vec3;
import dev.nightfall.map.BlockMap;
import dev.nightfall.map.Pos;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;

class DirectorTest {

    private static final int[] LENGTHS = {SceneDef.MIN_TICKS, SceneDef.DEFAULT_TICKS,
            SceneDef.MAX_TICKS};

    record Run(Director director, List<Frame> frames, List<Observer> players) {

        int first(Phase phase) {
            for (int i = 0; i < frames.size(); i++) {
                if (frames.get(i).phase() == phase) {
                    return i;
                }
            }
            return -1;
        }

        List<Cue.Sound> sounds() {
            return frames.stream().flatMap(f -> f.cues().stream())
                    .filter(Cue.Sound.class::isInstance).map(Cue.Sound.class::cast).toList();
        }

        <T extends Cue> List<T> cues(Class<T> type) {
            return frames.stream().flatMap(f -> f.cues().stream())
                    .filter(type::isInstance).map(type::cast).toList();
        }

        int firstCue(Class<? extends Cue> type) {
            for (int i = 0; i < frames.size(); i++) {
                if (frames.get(i).cues().stream().anyMatch(type::isInstance)) {
                    return i;
                }
            }
            return -1;
        }

        long flashes() {
            return frames.stream().filter(f -> f.face() != null && !f.face().payoff())
                    .mapToInt(f -> f.face().appearance()).distinct().count();
        }
    }

    static Observer standing(Vec3 at, float yaw) {
        return new Observer(at.x(), at.y(), at.z(), 1.62, yaw, 0f, false);
    }

    static Observer using(Vec3 at, String used, boolean sneaking) {
        return new Observer(at.x(), at.y(), at.z(), 1.62, 0f, 0f, false, sneaking, used);
    }

    private static Observer lookingAt(Vec3 at, Vec3 target) {
        double dx = target.x() - at.x();
        double dy = target.y() + 1.3 - (at.y() + 1.62);
        double dz = target.z() - at.z();
        return new Observer(at.x(), at.y(), at.z(), 1.62,
                (float) Math.toDegrees(Math.atan2(-dx, dz)),
                (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))), false);
    }

    /** @param player given the tick and the previous frame, says where the player is */
    static Run run(SceneDef scene, int ticks, BiFunction<Integer, Frame, Observer> player) {
        BlockMap map = scene.map().get();
        Director director = new Director(scene, map, ticks, 7L);
        List<Frame> frames = new ArrayList<>();
        List<Observer> players = new ArrayList<>();
        Frame last = null;
        for (int tick = 1; tick <= SceneDef.MAX_TICKS + 50; tick++) {
            Observer observer = player.apply(tick, last);
            last = director.tick(observer);
            frames.add(last);
            players.add(observer);
            if (last.finished()) {
                return new Run(director, frames, players);
            }
        }
        throw new AssertionError(scene.id() + " never finished");
    }

    static Run camping(SceneDef scene, int ticks) {
        BlockMap.Spot spawn = scene.map().get().spawn();
        return run(scene, ticks, (t, f) -> standing(spawn.position(), spawn.yaw()));
    }

    /** A floor cell next to a switch, where someone using it would stand. */
    static Vec3 beside(BlockMap map, String name) {
        Pos target = map.switches().get(name).getFirst();
        Map<Pos, Integer> reach = map.distances(new Pos((int) map.spawn().x(), 2,
                (int) map.spawn().z()));
        return reach.keySet().stream()
                .min((a, b) -> Double.compare(
                        Math.hypot(a.x() - target.x(), a.z() - target.z()) * 100 + reach.get(a),
                        Math.hypot(b.x() - target.x(), b.z() - target.z()) * 100 + reach.get(b)))
                .map(p -> new Vec3(p.x() + 0.5, 2, p.z() + 0.5)).orElseThrow();
    }

    /** Takes the key at {@code take}, then uses the exit at {@code leave}. */
    static Run escaping(SceneDef scene, int take, int leave) {
        BlockMap map = scene.map().get();
        Vec3 spawn = map.spawn().position();
        Vec3 key = beside(map, Scenes.KEY);
        Vec3 exit = beside(map, scene.exit());
        return run(scene, SceneDef.DEFAULT_TICKS, (t, f) -> {
            if (t < take) {
                return standing(spawn, 0f);
            }
            if (t == take) {
                return using(key, Scenes.KEY, false);
            }
            if (t < leave) {
                return standing(key, 0f);
            }
            return using(exit, t == leave ? scene.exit() : null, false);
        });
    }

    private static List<Run> everyRun() {
        List<Run> runs = new ArrayList<>();
        for (SceneDef scene : Scenes.all()) {
            for (int length : LENGTHS) {
                runs.add(camping(scene, length));
            }
            runs.add(escaping(scene, 60, 90));
        }
        return runs;
    }

    @Test
    void thereAreFourScenesWithTheirOwnMapsAndCreatures() {
        assertEquals(List.of("granny", "factory", "forest", "hospital"),
                Scenes.all().stream().map(SceneDef::id).toList());
        assertEquals(4, Scenes.all().stream().map(SceneDef::slot).distinct().count());
        assertEquals(4, Scenes.all().stream().map(SceneDef::figure).distinct().count());
    }

    @Test
    void scenesAreShort() {
        assertEquals(400, SceneDef.MIN_TICKS, "20 seconds");
        assertEquals(640, SceneDef.MAX_TICKS, "32 seconds");
        assertTrue(SceneDef.DEFAULT_TICKS >= 400 && SceneDef.DEFAULT_TICKS <= 600, "20-30 s");
    }

    @Test
    void everyScriptNamesThingsThatExistOnItsMap() {
        for (SceneDef scene : Scenes.all()) {
            BlockMap map = scene.map().get();
            String id = scene.id();
            assertTrue(scene.chaseZone() == null || map.zones().containsKey(scene.chaseZone()), id);
            assertTrue(map.switches().containsKey(scene.exit()), id + " exit switch");
            assertTrue(map.pieces().containsKey(scene.exit()), id + " exit slams");
            assertTrue(map.pieces().containsKey(scene.exit() + "_open"), id + " exit opens");
            assertTrue(map.zones().containsKey(scene.hide()), id + " hiding place");
            assertTrue(map.props().containsKey(Scenes.KEY) || id.equals("factory"), id + " key");
            assertEquals(scene.beats().size(),
                    scene.beats().stream().map(Beat::name).distinct().count(), id);
            for (Beat beat : scene.beats()) {
                String where = id + " " + beat.name();
                assertTrue(beat.zone() == null || map.zones().containsKey(beat.zone()), where);
                assertTrue(beat.use() == null || map.switches().containsKey(beat.use()), where);
                for (Action action : beat.actions()) {
                    switch (action) {
                        case Action.Play p -> assertTrue(
                                p.spot() == null || map.spots().containsKey(p.spot()), where);
                        case Action.Flicker f ->
                                assertTrue(map.lamps().containsKey(f.lamp()), where);
                        case Action.Light l ->
                                assertTrue(map.lamps().containsKey(l.lamp()), where);
                        case Action.Slam s ->
                                assertTrue(map.pieces().containsKey(s.door()), where);
                        case Action.Move m ->
                                assertTrue(map.pieces().containsKey(m.piece()), where);
                        case Action.Glimpse g ->
                                assertTrue(map.spots().containsKey(g.spot()), where);
                        case Action.Look l -> assertTrue(map.spots().containsKey(l.spot()), where);
                        case Action.Take t -> assertTrue(map.props().containsKey(t.prop()), where);
                        case Action.Hunt h -> {
                            assertTrue(map.spots().containsKey(h.from()), where);
                            assertTrue(map.spots().containsKey(h.to()), where);
                        }
                        case Action.Arm a -> assertTrue(map.arms().containsKey(a.arm()), where);
                        case Action.Flash f ->
                                assertTrue(f.ticks() >= 2 && f.ticks() <= 4, where);
                        default -> {
                        }
                    }
                }
            }
        }
    }

    @Test
    void phasesPlayInOrderAndTheSceneEndsInTime() {
        for (Run run : everyRun()) {
            Phase previous = Phase.EXPLORE;
            for (Frame frame : run.frames()) {
                assertTrue(frame.phase().ordinal() >= previous.ordinal());
                previous = frame.phase();
            }
            assertEquals(Phase.EXPLORE, run.frames().getFirst().phase());
            assertTrue(run.first(Phase.JUMPSCARE) > 0);
            assertTrue(run.frames().getLast().finished());
            assertTrue(run.frames().size() <= run.director().durationTicks(),
                    run.frames().size() + " > " + run.director().durationTicks());
        }
    }

    @Test
    void thereIsNoDeadTime() {
        // Something is heard or seen at least every two seconds, all the way through.
        for (SceneDef scene : Scenes.all()) {
            Run run = camping(scene, SceneDef.DEFAULT_TICKS);
            int quiet = 0;
            int longest = 0;
            int silence = run.first(Phase.JUMPSCARE);
            for (int i = 0; i < silence; i++) {
                Frame frame = run.frames().get(i);
                boolean event = !frame.cues().isEmpty() || frame.figure() != null
                        || frame.face() != null || frame.arm() != null;
                quiet = event ? 0 : quiet + 1;
                longest = Math.max(longest, quiet);
            }
            assertTrue(longest <= 40, scene.id() + " quiet for " + longest + " ticks");
        }
    }

    @Test
    void standingStillStillGetsTheStoryTheHuntAndTheFinale() {
        for (SceneDef scene : Scenes.all()) {
            for (int length : LENGTHS) {
                Run run = camping(scene, length);
                String id = scene.id() + " " + length;
                assertTrue(run.first(Phase.TENSION) > 0, id);
                assertTrue(run.first(Phase.CHASE) > 0, id);
                assertTrue(run.first(Phase.CHASE) <= run.director().chaseDeadline() + 1, id);
                assertTrue(run.flashes() >= 2, id + " " + run.flashes());
                assertFalse(run.director().escaped(), id);
                assertTrue(run.director().flags().contains(Scenes.HUNTED), id);
            }
        }
    }

    @Test
    void theLureTurnsTheViewTowardTheSound() {
        for (SceneDef scene : Scenes.all()) {
            Run run = camping(scene, SceneDef.DEFAULT_TICKS);
            int look = run.firstCue(Cue.Look.class);
            assertTrue(look > 0, scene.id());
            assertTrue(look < run.director().chaseDeadline() * 0.2, scene.id() + " lure at "
                    + look);
            assertTrue(run.frames().get(look).cues().stream()
                    .anyMatch(c -> c instanceof Cue.Sound), scene.id() + " a look needs a sound");
        }
    }

    @Test
    void theWayInSlamsBehindThePlayerAtOnce() {
        for (SceneDef scene : Scenes.all()) {
            Run run = camping(scene, SceneDef.DEFAULT_TICKS);
            int slam = -1;
            for (int i = 0; i < run.frames().size() && slam < 0; i++) {
                if (run.frames().get(i).cues().contains(new Cue.Piece(scene.exit()))) {
                    slam = i;
                }
            }
            assertTrue(slam >= 0 && slam < 20, scene.id() + " " + slam);
        }
    }

    @Test
    void theExitIsLockedWithoutTheKey() {
        for (SceneDef scene : Scenes.all()) {
            BlockMap map = scene.map().get();
            Vec3 exit = beside(map, scene.exit());
            Run run = run(scene, SceneDef.DEFAULT_TICKS,
                    (t, f) -> using(exit, t == 30 ? scene.exit() : null, false));
            assertFalse(run.director().escaped(), scene.id());
            assertTrue(run.frames().get(29).cues().stream().anyMatch(c ->
                    c instanceof Cue.Sound s && s.sound() == SoundId.LOCKED), scene.id());
        }
    }

    @Test
    void takingTheKeyAndReachingTheExitOpensItOntoTheFinale() {
        for (SceneDef scene : Scenes.all()) {
            if (scene.id().equals("factory")) {
                continue;
            }
            Run run = escaping(scene, 40, 60);
            String id = scene.id();
            assertTrue(run.director().escaped(), id);
            assertTrue(run.frames().get(39).cues().contains(new Cue.Take(Scenes.KEY)), id);
            Frame opened = run.frames().get(59);
            assertTrue(opened.cues().contains(new Cue.Piece(scene.exit() + "_open")), id);
            assertTrue(opened.cues().stream().anyMatch(Cue.Hush.class::isInstance), id);
            assertTrue(opened.cues().stream().anyMatch(Cue.Look.class::isInstance), id);
            assertEquals(Phase.JUMPSCARE, opened.phase(), id);
            // Quiet for a moment, then the face.
            for (int i = 60; i < 59 + Director.ESCAPE_SILENCE; i++) {
                Frame frame = run.frames().get(i);
                assertTrue(frame.face() == null && frame.figure() == null, id);
                assertTrue(frame.cues().stream().noneMatch(Cue.Sound.class::isInstance), id);
            }
            Frame face = run.frames().get(59 + Director.ESCAPE_SILENCE);
            assertTrue(face.face() != null && face.face().payoff(), id);
        }
    }

    @Test
    void theFactoryPowerLeverOpensTheWayOutButKillsTheLights() {
        SceneDef factory = Scenes.factory();
        BlockMap map = factory.map().get();
        Vec3 lever = beside(map, "lever_power");
        Vec3 exit = beside(map, factory.exit());
        Run run = run(factory, SceneDef.DEFAULT_TICKS, (t, f) -> t < 50
                ? using(lever, t == 30 ? "lever_power" : null, false)
                : using(exit, t == 50 ? factory.exit() : null, false));
        assertTrue(run.frames().get(29).cues().contains(new Cue.Piece("lever_power")));
        assertTrue(run.frames().get(29).cues().stream()
                .anyMatch(c -> c instanceof Cue.Lamp l && !l.lit()), "the power goes");
        assertTrue(run.director().escaped());
    }

    @Test
    void theFactoryLightsLeverBringsTheLightsUpAndKeepsTheDoorLocked() {
        SceneDef factory = Scenes.factory();
        BlockMap map = factory.map().get();
        Vec3 lever = beside(map, "lever_lights");
        Vec3 exit = beside(map, factory.exit());
        Run run = run(factory, SceneDef.DEFAULT_TICKS, (t, f) -> t < 50
                ? using(lever, t == 30 ? "lever_lights" : null, false)
                : using(exit, t == 50 ? factory.exit() : null, false));
        assertTrue(run.frames().get(29).cues().contains(new Cue.Lamp("hall_a", true)));
        assertTrue(run.frames().get(29).cues().contains(new Cue.Lamp("hall_b", true)));
        assertFalse(run.director().escaped(), "the lights lever does not unlock the door");
        assertTrue(run.director().flags().contains("lights") || run.director().flags()
                .contains("chose"));
    }

    @Test
    void beingSeenDuringTheHuntStartsTheChaseThere() {
        for (SceneDef scene : Scenes.all()) {
            BlockMap map = scene.map().get();
            Action.Hunt hunt = huntOf(scene);
            Vec3 route = map.spots().get(hunt.to()).position();
            Run run = run(scene, SceneDef.DEFAULT_TICKS, (t, f) -> standing(route, 0f));
            int chase = run.first(Phase.CHASE);
            assertTrue(chase > 0, scene.id());
            assertTrue(chase < run.director().chaseDeadline(), scene.id()
                    + " standing in its path should be seen before the deadline: " + chase);
            assertFalse(run.director().flags().contains("hid"), scene.id());
        }
    }

    @Test
    void crouchingInTheHidingPlaceLetsItPass() {
        for (SceneDef scene : Scenes.all()) {
            BlockMap map = scene.map().get();
            BlockMap.Zone hide = map.zones().get(scene.hide());
            Map<Pos, Integer> reach = map.distances(new Pos((int) map.spawn().x(), 2,
                    (int) map.spawn().z()));
            Vec3 spot = reach.keySet().stream().filter(p -> hide.contains(p.x(), p.z()))
                    .min((a, b) -> a.x() * 100 + a.z() - b.x() * 100 - b.z())
                    .map(p -> new Vec3(p.x() + 0.5, 2, p.z() + 0.5)).orElseThrow();
            Run run = run(scene, SceneDef.DEFAULT_TICKS, (t, f) -> using(spot, null, true));
            assertTrue(run.director().flags().contains("hid"), scene.id() + " "
                    + run.director().flags());
        }
    }

    private static Action.Hunt huntOf(SceneDef scene) {
        return scene.beats().stream().flatMap(b -> b.actions().stream())
                .filter(Action.Hunt.class::isInstance).map(Action.Hunt.class::cast)
                .findFirst().orElseThrow();
    }

    @Test
    void thereIsNeverMoreThanOneCreature() {
        for (Run run : everyRun()) {
            for (Frame frame : run.frames()) {
                int shown = (frame.figure() == null ? 0 : 1) + (frame.arm() == null ? 0 : 1)
                        + (frame.face() == null ? 0 : 1);
                assertTrue(shown <= 1, frame.toString());
            }
        }
    }

    @Test
    void theFinaleIsLoudShakesAndFadesToBlack() {
        for (Run run : everyRun()) {
            List<Frame> payoff = run.frames().stream()
                    .filter(f -> f.face() != null && f.face().payoff()).toList();
            assertEquals(Director.PAYOFF_TICKS, payoff.size());
            for (int i = 0; i < payoff.size(); i++) {
                assertEquals(i, payoff.get(i).face().since());
            }
            for (Frame frame : run.frames()) {
                if (frame.face() != null) {
                    assertTrue(frame.face().distance() >= 0.4 && frame.face().distance() <= 0.7);
                }
                assertTrue(!frame.slowness() || frame.face() != null && frame.face().payoff());
            }
            long slow = run.frames().stream().filter(Frame::slowness).count();
            assertTrue(slow > 0 && slow <= Director.SLOW_TICKS, String.valueOf(slow));
            assertTrue(payoff.getLast().blindness(), "it ends in black");
            assertFalse(payoff.getFirst().blindness(), "the face is seen first");
            assertTrue(run.cues(Cue.Shake.class).size() >= 3);
            List<SoundId> ids = run.sounds().stream().map(Cue.Sound::sound).toList();
            assertTrue(ids.contains(SoundId.STING) && ids.contains(SoundId.SCREAM));
            assertTrue(ids.contains(SoundId.DRONE));
            Frame before = run.frames().get(run.frames().size() - 2);
            assertTrue(before.face() != null && before.face().payoff());
        }
    }

    @Test
    void everythingGoesQuietBeforeTheFace() {
        for (SceneDef scene : Scenes.all()) {
            Run run = camping(scene, SceneDef.DEFAULT_TICKS);
            int caught = run.first(Phase.JUMPSCARE);
            assertTrue(run.frames().get(caught).cues().stream()
                    .anyMatch(Cue.Hush.class::isInstance), scene.id() + " no hush");
            for (int i = caught + 1; i < caught + scene.silenceTicks(); i++) {
                Frame frame = run.frames().get(i);
                assertTrue(frame.figure() == null && frame.face() == null, scene.id());
                assertTrue(frame.cues().stream().noneMatch(Cue.Sound.class::isInstance),
                        scene.id() + " made a sound in the silence");
            }
            assertTrue(scene.silenceTicks() >= 10, scene.id());
        }
    }

    @Test
    void theChaseRunsTheCreatureAlongTheFloorToThePlayer() {
        for (SceneDef scene : Scenes.all()) {
            BlockMap map = scene.map().get();
            Run run = camping(scene, SceneDef.DEFAULT_TICKS);
            List<Integer> chase = new ArrayList<>();
            for (int i = 0; i < run.frames().size(); i++) {
                if (run.frames().get(i).phase() == Phase.CHASE) {
                    chase.add(i);
                }
            }
            assertTrue(chase.size() >= 10 && chase.size() <= Director.CHASE_TICKS + 1,
                    scene.id() + " " + chase.size());
            Vec3 previous = null;
            for (int i : chase) {
                Frame.Figure figure = run.frames().get(i).figure();
                assertNotNull(figure, scene.id());
                assertTrue(figure.chasing());
                Vec3 at = figure.feet();
                assertTrue(map.walkable((int) Math.floor(at.x()), 2, (int) Math.floor(at.z())),
                        scene.id() + " " + at);
                if (previous != null) {
                    assertTrue(at.distance(previous) <= 0.33, scene.id() + " jumped");
                }
                previous = at;
            }
        }
    }

    private static SceneDef oneSighting() {
        SceneDef granny = Scenes.granny();
        return new SceneDef("test", "Test", granny.figure(), 0, granny.map(),
                List.of(new Beat("look", Phase.TENSION, null, 0.01, 0.02,
                        List.of(new Action.Glimpse("hall_end", 200)))),
                null, 20, granny.exit(), granny.key(), granny.hide());
    }

    @Test
    void lookingAtItMakesItVanishAndComeBackCloser() {
        Vec3 here = new Vec3(13.5, 2, 12.5);
        Run run = run(oneSighting(), SceneDef.MAX_TICKS, (t, f) -> f == null || f.figure() == null
                ? standing(here, 0f) : lookingAt(here, f.figure().feet()));
        Map<Integer, Integer> frames = new LinkedHashMap<>();
        Map<Integer, Double> distances = new LinkedHashMap<>();
        run.frames().stream().filter(f -> f.figure() != null && !f.figure().chasing())
                .forEach(f -> {
                    frames.merge(f.figure().appearance(), 1, Integer::sum);
                    distances.put(f.figure().appearance(), f.figure().feet().distance(here));
                });
        List<Double> seen = new ArrayList<>(distances.values());
        assertTrue(seen.size() >= 2, "never came back: " + seen);
        assertTrue(frames.values().iterator().next() <= Director.SEEN_TICKS + 1,
                "stood there while stared at: " + frames);
        assertTrue(seen.get(1) < seen.get(0), seen.toString());
        assertTrue(seen.stream().allMatch(d -> d >= 3.5), seen.toString());
        assertTrue(seen.size() <= 3, "keeps coming back: " + seen);
    }

    @Test
    void swingingAtItMakesItGlitchAway() {
        Vec3 here = new Vec3(13.5, 2, 24.5);
        int[] swungAt = {0};
        Run run = run(oneSighting(), SceneDef.MAX_TICKS, (t, f) -> {
            boolean swing = swungAt[0] == 0 && f != null && f.figure() != null;
            if (swing) {
                swungAt[0] = t;
            }
            return new Observer(here.x(), 2, here.z(), 1.62, 180f, 0f, swing);
        });
        Frame struck = run.frames().get(swungAt[0] - 1);
        assertTrue(swungAt[0] > 0);
        assertTrue(struck.figure() == null);
        assertTrue(struck.cues().stream().anyMatch(c -> c instanceof Cue.Sound s
                && s.sound() == SoundId.GLITCH));
    }

    @Test
    void steadyLampsAreLitAgainBeforeTheChase() {
        for (SceneDef scene : Scenes.all()) {
            BlockMap map = scene.map().get();
            Run run = camping(scene, SceneDef.DEFAULT_TICKS);
            Map<String, Boolean> state = new LinkedHashMap<>();
            map.steady().forEach(name -> state.put(name, true));
            int chase = run.first(Phase.CHASE);
            for (int i = 0; i < chase - 12; i++) {
                for (Cue cue : run.frames().get(i).cues()) {
                    if (cue instanceof Cue.Lamp lamp && state.containsKey(lamp.lamp())) {
                        state.put(lamp.lamp(), lamp.lit());
                    }
                }
            }
            assertFalse(map.steady().isEmpty(), scene.id());
            assertTrue(state.values().stream().allMatch(Boolean::booleanValue),
                    scene.id() + " " + state);
        }
    }
}
