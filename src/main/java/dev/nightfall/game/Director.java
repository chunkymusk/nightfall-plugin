package dev.nightfall.game;

import dev.nightfall.audio.SoundId;
import dev.nightfall.game.Frame.Cue;
import dev.nightfall.geom.CameraMath;
import dev.nightfall.geom.Vec3;
import dev.nightfall.map.BlockMap;
import dev.nightfall.map.Pos;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

/**
 * Plays one scene: told where the player is, where they look and what they use, it answers each
 * tick with what they should hear and see. A scene is a short story: a lure, a choice, a hunt the
 * player can hide from, a way out that needs a key, a chase, and a full-screen finale. Walking and
 * using things trigger the script; deadlines make sure it all happens anyway and that the scene
 * never outlasts its length. Plain Java, one instance per run.
 */
public final class Director {

    /** Longest the chase may last before the face comes regardless. */
    public static final int CHASE_TICKS = 100;
    /** How long the finale lasts, from the lunge to black. */
    public static final int PAYOFF_TICKS = 40;
    /** Slowness is on for this long at the very end. */
    public static final int SLOW_TICKS = 20;
    /** The finale ends in this many ticks of black. */
    public static final int FADE_TICKS = 8;
    /** The quiet after the exit opens, before the face comes through it. */
    public static final int ESCAPE_SILENCE = 24;
    public static final double FACE_MIN = 0.4;
    public static final double FACE_MAX = 0.7;
    private static final double FACE_REST = 0.45;
    /** Looking this close to straight at the creature counts as seeing it, in degrees. */
    static final double SEEN_ANGLE = 22.0;
    private static final double SEEN_RANGE = 24.0;
    /** How long it can be looked at before it is gone. */
    static final int SEEN_TICKS = 7;
    /** A swing this close makes it vanish. */
    private static final double SWING_RANGE = 7.0;
    private static final double NEAREST_REAPPEARANCE = 3.5;
    private static final double CAUGHT = 1.6;
    private static final int REAPPEARANCES = 2;
    private static final int PENDING_LIMIT = 80;
    private static final double CHASE_EARLIEST = 0.55;
    /** How far a hunting creature sees, and how wide. */
    static final double HUNT_SIGHT = 10.0;
    private static final double HUNT_FIELD = 70.0;
    private static final double HUNT_TOUCH = 2.0;

    /** A creature standing somewhere. */
    private static final class Standing {
        private final int appearance;
        private final Vec3 feet;
        private final int until;
        private final int reappearances;
        private int seen;

        private Standing(int appearance, Vec3 feet, int until, int reappearances) {
            this.appearance = appearance;
            this.feet = feet;
            this.until = until;
            this.reappearances = reappearances;
        }
    }

    /** A creature waiting for its turn to be seen. */
    private record Pending(int from, String spot, double closerThan, int ticks, int reappearances) {
    }

    /** A creature walking a route, looking for the player. */
    private record Patrol(int appearance, List<Pos> route, int start, int ticks) {
    }

    private record Repeat(int next, int until, Action.Follow follow) {
    }

    private record LampAt(int at, String lamp, boolean lit) {
    }

    private final SceneDef scene;
    private final BlockMap map;
    private final int duration;
    private final int chaseDeadline;
    private final Random random;
    private final Set<String> fired = new HashSet<>();
    private final Set<String> flags = new HashSet<>();
    private final Set<String> lit = new HashSet<>();
    private final List<Repeat> repeats = new ArrayList<>();
    private final List<LampAt> lamps = new ArrayList<>();
    private List<Cue> cues = new ArrayList<>();

    private Phase phase = Phase.EXPLORE;
    private int tick;
    private int lastBeat = -1000;
    private int flashes;
    private int appearances;
    private Standing standing;
    private Pending pending;
    private Patrol patrol;
    private Frame.Arm arm;
    private int armUntil;
    private int flashUntil;
    private int flashAppearance;
    private int blindUntil;
    private int nextHeartbeat = 20;
    private int nextDrone = 4;
    private int nextWhisper;
    private int nextSteps;
    private int nextFlicker = 30;
    private int nextRattle;

    private Vec3 runner;
    private int runnerAppearance;
    private float runnerYaw;
    private int chaseStart;
    private int lastGlitch;
    private int silenceUntil;
    private int payoffStart = -1;
    private boolean escaped;

    public Director(SceneDef scene, BlockMap map, int durationTicks, long seed) {
        this.scene = scene;
        this.map = map;
        this.duration = Math.clamp(durationTicks, SceneDef.MIN_TICKS, SceneDef.MAX_TICKS);
        this.chaseDeadline = duration - CHASE_TICKS
                - Math.max(scene.silenceTicks(), ESCAPE_SILENCE) - PAYOFF_TICKS - 10;
        this.random = new Random(seed);
        this.nextWhisper = 60 + random.nextInt(40);
        this.nextSteps = 50 + random.nextInt(40);
        this.lit.addAll(map.steady());
    }

    public int durationTicks() {
        return duration;
    }

    /** The tick at which the chase starts if nothing has started it sooner. */
    public int chaseDeadline() {
        return chaseDeadline;
    }

    public Phase phase() {
        return phase;
    }

    /** Whether the player got out through the exit before the finale. */
    public boolean escaped() {
        return escaped;
    }

    /** The flags set so far: what the player chose and did. */
    public Set<String> flags() {
        return Set.copyOf(flags);
    }

    /** Advances the scene by one tick. */
    public Frame tick(Observer player) {
        cues = new ArrayList<>();
        if (phase == Phase.DONE) {
            return new Frame(phase, List.of(), null, null, null, false, false, true);
        }
        tick++;
        timers(player);
        if (player.used() != null && phase.ordinal() <= Phase.CHASE.ordinal()) {
            useExit(player);
        }
        switch (phase) {
            case EXPLORE, TENSION -> build(player);
            case CHASE -> chase(player);
            default -> {
            }
        }
        // Checked on its own so that a chase caught this tick shows the face this tick.
        if (phase == Phase.JUMPSCARE && payoffStart < 0 && tick >= silenceUntil) {
            startPayoff();
        }
        finaleShakes();
        if (payoffStart >= 0 && tick >= payoffStart + PAYOFF_TICKS || tick >= duration) {
            phase = Phase.DONE;
            return new Frame(phase, List.of(), null, null, null, false, false, true);
        }
        return frame(player);
    }

    private Frame frame(Observer player) {
        Frame.Face face = null;
        Frame.Figure figure = null;
        boolean slow = false;
        boolean blind = tick < blindUntil;
        if (payoffStart >= 0) {
            int since = tick - payoffStart;
            // It lunges in from the far limit in a few frames, then shudders in place.
            double distance = since < 4
                    ? FACE_MAX - (FACE_MAX - FACE_REST) * since / 4.0
                    : FACE_REST + 0.04 * Math.sin(since * 1.9);
            face = new Frame.Face(flashAppearance, Math.clamp(distance, FACE_MIN, FACE_MAX),
                    0.03 * Math.sin(since * 2.7), 0.025 * Math.cos(since * 3.3), true, since);
            slow = PAYOFF_TICKS - since <= SLOW_TICKS;
            blind = PAYOFF_TICKS - since <= FADE_TICKS;
        } else if (tick < flashUntil) {
            face = new Frame.Face(flashAppearance, 0.55, 0.0, 0.0, false, -1);
        } else if (phase == Phase.CHASE) {
            figure = new Frame.Figure(runnerAppearance, runner, runnerYaw, true);
        } else if (patrol != null) {
            Vec3 at = patrolPosition();
            figure = new Frame.Figure(patrol.appearance(), at, patrolYaw(), false);
        } else if (arm == null && standing != null) {
            figure = new Frame.Figure(standing.appearance, standing.feet,
                    yawTowards(standing.feet, player), false);
        }
        Frame.Arm reaching = face == null && figure == null ? arm : null;
        return new Frame(phase, List.copyOf(cues), figure, reaching, face, blind, slow, false);
    }

    /** Things set going earlier: repeated sounds and lamps. */
    private void timers(Observer player) {
        for (int i = repeats.size() - 1; i >= 0; i--) {
            Repeat repeat = repeats.get(i);
            if (tick >= repeat.until() || phase.ordinal() >= Phase.JUMPSCARE.ordinal()) {
                repeats.remove(i);
            } else if (tick >= repeat.next()) {
                sound(repeat.follow().sound(), around(player, repeat.follow().around()), 1.4f,
                        0.9f + random.nextFloat() * 0.2f);
                repeats.set(i, new Repeat(tick + repeat.follow().everyTicks(), repeat.until(),
                        repeat.follow()));
            }
        }
        for (int i = 0; i < lamps.size(); i++) {
            LampAt change = lamps.get(i);
            if (tick >= change.at()) {
                lamps.remove(i--);
                cues.add(new Cue.Lamp(change.lamp(), change.lit()));
            }
        }
    }

    /** The exit: locked until the key flag is set, then the way out, or so it seems. */
    private void useExit(Observer player) {
        if (scene.exit() == null || !scene.exit().equals(player.used())) {
            return;
        }
        Vec3 door = pieceCentre(scene.exit());
        if (scene.key() != null && !flags.contains(scene.key())) {
            if (tick >= nextRattle) {
                sound(SoundId.LOCKED, door, 1.2f, 1f);
                nextRattle = tick + 25;
            }
            return;
        }
        // It opens onto nothing. Everything goes quiet. The face comes through it.
        escaped = true;
        flags.add("escaped");
        phase = Phase.JUMPSCARE;
        standing = null;
        pending = null;
        patrol = null;
        arm = null;
        flashUntil = 0;
        repeats.clear();
        lamps.clear();
        cues.add(new Cue.Hush());
        cues.add(new Cue.Piece(scene.exit() + "_open"));
        sound(SoundId.DOOR_CREAK, door, 1.4f, 0.8f);
        cues.add(new Cue.Look(door.add(new Vec3(0.0, 0.6, 0.0))));
        silenceUntil = tick + ESCAPE_SILENCE;
    }

    private void build(Observer player) {
        script(player);
        if (phase != Phase.EXPLORE && phase != Phase.TENSION) {
            return;
        }
        boolean zone = scene.chaseZone() != null && inZone(scene.chaseZone(), player);
        if (patrol == null && (tick >= chaseDeadline
                || zone && flashes >= 1 && tick >= chaseDeadline * CHASE_EARLIEST)) {
            startChase(player, chaseSpawn(player, 6, 10));
            return;
        }
        hunt(player);
        if (phase == Phase.CHASE) {
            return;
        }
        creature(player);
        ambience(player);
    }

    /**
     * Beats a switch was used for go at once; otherwise at most one beat a tick, with a breath
     * between them.
     */
    private void script(Observer player) {
        if (player.used() != null) {
            for (Beat beat : scene.beats()) {
                if (player.used().equals(beat.use()) && ready(beat)) {
                    fire(beat, player);
                    return;
                }
            }
        }
        int gap = Math.min(24, chaseDeadline / 18);
        if (tick - lastBeat < gap) {
            return;
        }
        for (Beat beat : scene.beats()) {
            if (!ready(beat) || tick < beat.earliest() * chaseDeadline) {
                continue;
            }
            boolean walkedIn = beat.zone() != null && inZone(beat.zone(), player);
            if (walkedIn || tick >= beat.deadline() * chaseDeadline) {
                fire(beat, player);
                return;
            }
        }
    }

    private boolean ready(Beat beat) {
        return !fired.contains(beat.name())
                && (beat.requires() == null || flags.contains(beat.requires()))
                && (beat.unless() == null || !flags.contains(beat.unless()));
    }

    private void fire(Beat beat, Observer player) {
        fired.add(beat.name());
        lastBeat = tick;
        if (beat.phase() == Phase.TENSION) {
            phase = Phase.TENSION;
        }
        for (Action action : beat.actions()) {
            if (phase == Phase.EXPLORE || phase == Phase.TENSION) {
                perform(action, player);
            }
        }
    }

    private void perform(Action action, Observer player) {
        switch (action) {
            case Action.Play play -> {
                Vec3 at = null;
                if (play.spot() != null) {
                    at = map.spots().get(play.spot()).position().add(new Vec3(0.0, 1.0, 0.0));
                } else if (play.around() != null) {
                    at = around(player, play.around());
                }
                sound(play.sound(), at, play.volume(), play.pitch());
            }
            case Action.Follow follow ->
                    repeats.add(new Repeat(tick + 1, tick + follow.forTicks(), follow));
            case Action.Flicker flicker -> flicker(flicker.lamp(), flicker.ticks());
            case Action.Slam slam -> {
                cues.add(new Cue.Piece(slam.door()));
                sound(SoundId.SLAM, pieceCentre(slam.door()), 1.8f, 1f);
            }
            case Action.Move move -> {
                cues.add(new Cue.Piece(move.piece()));
                if (move.sound() != null) {
                    sound(move.sound(), pieceCentre(move.piece()), 1.4f, 1f);
                }
            }
            case Action.Pulse pulse -> blindUntil = Math.max(blindUntil, tick + pulse.ticks());
            case Action.PowerOut out -> powerOut(out.ticks());
            case Action.Light light -> {
                if (light.lit()) {
                    lit.add(light.lamp());
                } else {
                    lit.remove(light.lamp());
                }
                cues.add(new Cue.Lamp(light.lamp(), light.lit()));
            }
            case Action.Glimpse glimpse -> pending = new Pending(tick, glimpse.spot(),
                    Double.POSITIVE_INFINITY, glimpse.ticks(), 0);
            case Action.Arm reach -> {
                standing = null;
                pending = null;
                arm = new Frame.Arm(++appearances, reach.arm(), true);
                armUntil = tick + reach.ticks();
                sound(SoundId.CREAK, map.arms().get(reach.arm()).position(), 1.4f, 0.8f);
            }
            case Action.Flash flash -> flash(flash.ticks());
            case Action.Look look -> cues.add(new Cue.Look(
                    map.spots().get(look.spot()).position().add(new Vec3(0.0, 1.4, 0.0))));
            case Action.Flag flag -> flags.add(flag.flag());
            case Action.Take take -> {
                flags.add(take.prop());
                cues.add(new Cue.Take(take.prop()));
                sound(SoundId.TAKE, map.props().get(take.prop()), 1f, 1f);
            }
            case Action.Hunt hunt -> {
                Pos from = cell(map.spots().get(hunt.from()).position());
                Pos to = cell(map.spots().get(hunt.to()).position());
                List<Pos> route = map.path(from, to);
                if (!route.isEmpty()) {
                    standing = null;
                    pending = null;
                    arm = null;
                    // A short scene hurries it, so that the hunt is over by the chase deadline.
                    int ticks = Math.max(40, Math.min(hunt.ticks(), chaseDeadline - tick));
                    patrol = new Patrol(++appearances, route, tick, ticks);
                }
            }
        }
    }

    private void flash(int ticks) {
        flashes++;
        flashUntil = tick + ticks;
        flashAppearance = ++appearances;
        // Whatever stood in view is gone when the flash is over.
        standing = null;
        sound(SoundId.GLITCH, null, 0.8f, 1.2f);
    }

    /** Every lit lamp dies, and after a while they stutter back. */
    private void powerOut(int ticks) {
        blindUntil = Math.max(blindUntil, tick + Math.min(ticks, 16));
        sound(SoundId.POWER_DOWN, null, 1f, 1f);
        Set<String> back = new HashSet<>(lit);
        if (back.isEmpty()) {
            back.add(nearestLamp(map.spawn().position()));
        }
        for (String lamp : lit) {
            cues.add(new Cue.Lamp(lamp, false));
        }
        for (String lamp : back) {
            boolean stays = lit.contains(lamp);
            lamps.add(new LampAt(tick + ticks, lamp, true));
            lamps.add(new LampAt(tick + ticks + 3, lamp, false));
            lamps.add(new LampAt(tick + ticks + 6, lamp, stays));
        }
    }

    /** The patrolling creature walks its route and looks for the player. */
    private void hunt(Observer player) {
        if (patrol == null) {
            return;
        }
        int since = tick - patrol.start();
        Vec3 at = patrolPosition();
        if (since % 8 == 0) {
            sound(SoundId.FOOTSTEPS, at, 1.6f, 0.9f + random.nextFloat() * 0.1f);
        }
        if (since % 30 == 15) {
            sound(SoundId.BREATH, at, 1.2f, 0.8f);
        }
        if (spots(at, player)) {
            sound(SoundId.STING, null, 0.7f, 1.3f);
            cues.add(new Cue.Look(at.add(new Vec3(0.0, 1.5, 0.0))));
            Vec3 from = at;
            patrol = null;
            startChase(player, from);
            return;
        }
        if (since >= patrol.ticks()) {
            patrol = null;
            flags.add("hid");
            sound(SoundId.DOOR_CREAK, at, 1f, 0.7f);
        }
    }

    /** Whether the hunting creature at {@code at} notices the player. */
    private boolean spots(Vec3 at, Observer player) {
        boolean hidden = player.sneaking() && scene.hide() != null && inZone(scene.hide(), player);
        if (hidden) {
            return false;
        }
        double distance = Math.hypot(at.x() - player.x(), at.z() - player.z());
        if (distance <= HUNT_TOUCH) {
            return true;
        }
        if (distance > HUNT_SIGHT) {
            return false;
        }
        Vec3 heading = patrolHeading();
        double dx = player.x() - at.x();
        double dz = player.z() - at.z();
        double cos = (heading.x() * dx + heading.z() * dz) / Math.max(1e-6, distance);
        if (Math.toDegrees(Math.acos(Math.clamp(cos, -1.0, 1.0))) > HUNT_FIELD) {
            return false;
        }
        return map.lineOfSight(chest(at), eye(player));
    }

    private Vec3 patrolPosition() {
        List<Pos> route = patrol.route();
        double progress = Math.clamp((tick - patrol.start()) / (double) patrol.ticks(), 0.0, 1.0);
        double index = progress * (route.size() - 1);
        int i = (int) Math.floor(index);
        int j = Math.min(i + 1, route.size() - 1);
        double t = index - i;
        Vec3 a = middle(route.get(i));
        Vec3 b = middle(route.get(j));
        return a.add(b.add(a.scale(-1.0)).scale(t));
    }

    private Vec3 patrolHeading() {
        List<Pos> route = patrol.route();
        double progress = Math.clamp((tick - patrol.start()) / (double) patrol.ticks(), 0.0, 1.0);
        int i = Math.min((int) Math.floor(progress * (route.size() - 1)), route.size() - 2);
        if (i < 0) {
            return new Vec3(0, 0, 1);
        }
        Pos a = route.get(i);
        Pos b = route.get(i + 1);
        return new Vec3(b.x() - a.x(), 0, b.z() - a.z());
    }

    private float patrolYaw() {
        Vec3 heading = patrolHeading();
        return (float) Math.toDegrees(Math.atan2(-heading.x(), heading.z()));
    }

    /** The standing creature: arriving, being looked at, being swung at, leaving. */
    private void creature(Observer player) {
        if (arm != null) {
            if (tick >= armUntil) {
                arm = null;
            } else if (arm.extended() && tick >= armUntil - 12) {
                arm = new Frame.Arm(arm.appearance(), arm.arm(), false);
            }
        }
        if (standing != null) {
            double distance = standing.feet.distance(feet(player));
            if (player.swung() && distance < SWING_RANGE) {
                sound(SoundId.GLITCH, standing.feet, 1.2f, 0.8f);
                comeBack(distance, 10 + random.nextInt(15));
            } else if (sees(player, standing.feet)) {
                if (++standing.seen >= SEEN_TICKS) {
                    sound(SoundId.WHISPER, standing.feet, 1.2f, 1.3f);
                    comeBack(distance, 20 + random.nextInt(25));
                }
            } else if (tick >= standing.until) {
                standing = null;
            }
        }
        if (pending != null && tick >= pending.from() && patrol == null) {
            if (tick > pending.from() + PENDING_LIMIT) {
                pending = null;
            } else if (standing == null && arm == null && tick >= flashUntil) {
                appear(player, pending);
                pending = null;
            }
        }
    }

    /** It goes, and unless it has done so often enough, will turn up nearer. */
    private void comeBack(double distance, int delay) {
        if (standing.reappearances < REAPPEARANCES) {
            pending = new Pending(tick + delay, null, distance - 1.0, 35,
                    standing.reappearances + 1);
        }
        standing = null;
    }

    private void appear(Observer player, Pending next) {
        Optional<Vec3> place = next.spot() == null
                ? closerPlace(player, next.closerThan())
                : sightedPlace(player, next.spot());
        place.ifPresent(feet -> standing = new Standing(++appearances, feet, tick + next.ticks(),
                next.reappearances()));
    }

    /**
     * Where to show the creature for a scripted sighting: the scripted spot if it can be seen from
     * here at a distance, otherwise somewhere that can, toward the edge of view.
     */
    private Optional<Vec3> sightedPlace(Observer player, String name) {
        Vec3 scripted = map.spots().get(name).position();
        if (goodSighting(player, scripted)) {
            return Optional.of(scripted);
        }
        Optional<Vec3> other = candidates(player).stream()
                .filter(place -> goodSighting(player, place))
                .min(Comparator.comparingDouble(place -> Math.abs(viewAngle(player, place) - 35.0)));
        if (other.isPresent()) {
            return other;
        }
        return scripted.distance(feet(player)) >= NEAREST_REAPPEARANCE
                ? Optional.of(scripted) : Optional.empty();
    }

    private boolean goodSighting(Observer player, Vec3 place) {
        double distance = place.distance(feet(player));
        return distance >= 5.0 && distance <= 20.0 && visible(player, place);
    }

    /** Nearer than last time, and preferably where the player is not looking. */
    private Optional<Vec3> closerPlace(Observer player, double closerThan) {
        return candidates(player).stream()
                .filter(place -> {
                    double distance = place.distance(feet(player));
                    return distance >= NEAREST_REAPPEARANCE && distance <= closerThan;
                })
                .max(Comparator.comparingDouble(place -> viewAngle(player, place)
                        + (visible(player, place) ? 30.0 : 0.0)));
    }

    /** The named spots and the floor within walking distance. */
    private List<Vec3> candidates(Observer player) {
        List<Vec3> places = new ArrayList<>();
        map.spots().values().forEach(spot -> places.add(spot.position()));
        standingCell(player).ifPresent(cell -> map.distances(cell).forEach((pos, steps) -> {
            if (steps >= 3 && steps <= 18) {
                places.add(middle(pos));
            }
        }));
        return places;
    }

    /** A low drone, a heartbeat that quickens, whispers and footsteps behind, failing lamps. */
    private void ambience(Observer player) {
        long tension = scene.beats().stream()
                .filter(b -> b.phase() == Phase.TENSION && fired.contains(b.name())).count();
        long total = scene.beats().stream().filter(b -> b.phase() == Phase.TENSION).count();
        double level = total == 0 ? 0 : Math.min(1.0, (double) tension / total);
        if (tick >= nextHeartbeat && phase == Phase.TENSION) {
            sound(SoundId.HEARTBEAT, null, (float) (0.4 + 0.6 * level),
                    (float) (0.85 + 0.35 * level));
            nextHeartbeat = tick + (int) Math.round(36 - 20 * level);
        }
        if (tick >= nextDrone) {
            sound(SoundId.DRONE, null, 0.8f, 1f);
            nextDrone = tick + 200;
        }
        if (tick >= nextWhisper && phase == Phase.TENSION) {
            float side = random.nextBoolean() ? 1f : -1f;
            sound(SoundId.WHISPER, around(player, new Vec3(side * (0.8 + 1.5 * random.nextDouble()),
                    0.2, -0.5 - random.nextDouble())), 1.1f, 0.9f + random.nextFloat() * 0.2f);
            nextWhisper = tick + 70 + random.nextInt(50);
        }
        if (tick >= nextSteps && phase == Phase.TENSION && patrol == null) {
            // Someone walking behind, and stopping when you would turn.
            sound(SoundId.FOOTSTEPS, around(player, new Vec3(random.nextDouble() - 0.5, 0.0,
                    -4.0 - 2 * random.nextDouble())), 1.2f, 0.9f);
            nextSteps = tick + 90 + random.nextInt(60);
        }
        if (tick >= nextFlicker && tick >= blindUntil) {
            flicker(nearestLamp(feet(player)), 3 + random.nextInt(4));
            nextFlicker = tick + 40 + random.nextInt(40);
        }
    }

    private void startChase(Observer player, Vec3 from) {
        phase = Phase.CHASE;
        chaseStart = tick;
        standing = null;
        pending = null;
        patrol = null;
        arm = null;
        flashUntil = 0;
        repeats.clear();
        runner = from;
        runnerAppearance = ++appearances;
        runnerYaw = yawTowards(runner, player);
        sound(SoundId.SCREAM_DISTANT, runner, 2f, 1.2f);
        sound(SoundId.CHASE, null, 1f, 1f);
        nextHeartbeat = tick + 4;
    }

    /** A floor cell behind the player, a short run away. */
    private Vec3 chaseSpawn(Observer player, int near, int far) {
        Optional<Pos> cell = standingCell(player);
        if (cell.isEmpty()) {
            return map.spawn().position();
        }
        Map<Pos, Integer> distances = map.distances(cell.get());
        Comparator<Map.Entry<Pos, Integer>> behind = Comparator
                .comparingInt((Map.Entry<Pos, Integer> e) ->
                        e.getValue() >= near && e.getValue() <= far ? 1 : 0)
                .thenComparingDouble(e -> e.getValue() >= near && e.getValue() <= far
                        ? viewAngle(player, middle(e.getKey()))
                        : -Math.abs(e.getValue() - near))
                // Fixed order for equal choices, so a seeded run repeats.
                .thenComparingInt(e -> e.getKey().x() * 1000 + e.getKey().z());
        return distances.entrySet().stream().max(behind)
                .map(e -> middle(e.getKey()))
                .orElse(map.spawn().position());
    }

    private void chase(Observer player) {
        int since = tick - chaseStart;
        if (player.swung() && since > 15 && tick - lastGlitch > 40
                && runner.distance(feet(player)) < SWING_RANGE) {
            lastGlitch = tick;
            sound(SoundId.GLITCH, runner, 1.4f, 0.7f);
            runner = chaseSpawn(player, 5, 8);
            runnerAppearance = ++appearances;
        }
        double speed = 0.15 + 0.15 * Math.min(1.0, since / 60.0);
        run(player, speed);
        runnerYaw = yawTowards(runner, player);
        if (since % 5 == 0) {
            sound(SoundId.RUSH_STEP, runner, 1.8f, (float) (0.7 + speed));
        }
        if (since % 30 == 4) {
            sound(SoundId.BREATH, null, 1f, 1.2f);
        }
        if (tick >= nextHeartbeat) {
            sound(SoundId.HEARTBEAT, null, 1f, 1.4f);
            nextHeartbeat = tick + Math.max(6, 14 - since / 10);
        }
        double flat = Math.hypot(runner.x() - player.x(), runner.z() - player.z());
        if (since >= 12 && flat <= CAUGHT || since >= CHASE_TICKS) {
            phase = Phase.JUMPSCARE;
            repeats.clear();
            cues.add(new Cue.Hush());
            silenceUntil = tick + scene.silenceTicks();
            // Gone, dark and quiet: the loudest moment comes after nothing.
            blindUntil = tick + scene.silenceTicks() / 2;
        }
    }

    /** Moves the runner along the floor toward the player. */
    private void run(Observer player, double speed) {
        Optional<Pos> from = cellAt(runner.x(), runner.z());
        Optional<Pos> to = standingCell(player);
        if (from.isEmpty() || to.isEmpty()) {
            return;
        }
        List<Pos> path = map.path(from.get(), to.get());
        if (path.isEmpty()) {
            return;
        }
        double left = speed;
        // Head for the next cell, or straight at the player in the last one.
        for (int i = 1; i <= path.size() && left > 1e-6; i++) {
            Vec3 goal = i < path.size() ? middle(path.get(i))
                    : new Vec3(player.x(), BlockMap.WALK_Y, player.z());
            double distance = Math.hypot(goal.x() - runner.x(), goal.z() - runner.z());
            if (distance <= left) {
                runner = goal;
                left -= distance;
            } else {
                runner = runner.add(new Vec3(goal.x() - runner.x(), 0.0, goal.z() - runner.z())
                        .scale(left / distance));
                left = 0;
            }
        }
    }

    private void startPayoff() {
        payoffStart = tick;
        flashAppearance = ++appearances;
        repeats.clear();
        sound(SoundId.STING, null, 1f, 1f);
        sound(SoundId.SCREAM, null, 1f, 1f);
        cues.add(new Cue.Shake());
    }

    /** Shakes during the finale, a few frames apart. */
    private void finaleShakes() {
        if (payoffStart < 0) {
            return;
        }
        int since = tick - payoffStart;
        if (since == 3 || since == 6 || since == 10 || since == 15) {
            cues.add(new Cue.Shake());
        }
    }

    private void flicker(String lamp, int ticks) {
        boolean on = lit.contains(lamp);
        cues.add(new Cue.Lamp(lamp, !on));
        lamps.add(new LampAt(tick + ticks, lamp, on));
        sound(SoundId.FLICKER, lampPosition(lamp), 1f, 1f);
    }

    private String nearestLamp(Vec3 at) {
        return map.lamps().keySet().stream()
                .min(Comparator.comparingDouble(name -> lampPosition(name).distance(at)))
                .orElseThrow();
    }

    private Vec3 lampPosition(String name) {
        Pos pos = map.lamps().get(name).getFirst();
        return new Vec3(pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5);
    }

    private Vec3 pieceCentre(String name) {
        Pos pos = map.pieces().get(name).getFirst().pos();
        return new Vec3(pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5);
    }

    private void sound(SoundId id, Vec3 at, float volume, float pitch) {
        cues.add(new Cue.Sound(id, at, volume, pitch));
    }

    private boolean inZone(String name, Observer player) {
        return map.zones().get(name).contains(player.x(), player.z());
    }

    private static Vec3 feet(Observer player) {
        return new Vec3(player.x(), player.y(), player.z());
    }

    private static Vec3 eye(Observer player) {
        return new Vec3(player.x(), player.y() + player.eyeHeight(), player.z());
    }

    /** A point given as (right, up, forward) from the player, level with the ground. */
    private static Vec3 around(Observer player, Vec3 offset) {
        return eye(player)
                .add(CameraMath.right(player.yaw()).scale(offset.x()))
                .add(new Vec3(0.0, offset.y(), 0.0))
                .add(CameraMath.forward(player.yaw(), 0f).scale(offset.z()));
    }

    /** The middle of the creature, which is what a look is measured against. */
    private static Vec3 chest(Vec3 feet) {
        return feet.add(new Vec3(0.0, 1.3, 0.0));
    }

    /** Degrees between where the player looks and the creature standing at {@code feet}. */
    static double viewAngle(Observer player, Vec3 feet) {
        Vec3 toward = chest(feet).add(eye(player).scale(-1.0));
        Vec3 look = CameraMath.forward(player.yaw(), player.pitch());
        double length = toward.length();
        if (length < 1e-6) {
            return 0.0;
        }
        double cos = (toward.x() * look.x() + toward.y() * look.y() + toward.z() * look.z())
                / length;
        return Math.toDegrees(Math.acos(Math.clamp(cos, -1.0, 1.0)));
    }

    private boolean visible(Observer player, Vec3 feet) {
        return map.lineOfSight(eye(player), chest(feet));
    }

    private boolean sees(Observer player, Vec3 feet) {
        return viewAngle(player, feet) <= SEEN_ANGLE && feet.distance(feet(player)) <= SEEN_RANGE
                && visible(player, feet);
    }

    private static float yawTowards(Vec3 from, Observer player) {
        return (float) Math.toDegrees(Math.atan2(-(player.x() - from.x()), player.z() - from.z()));
    }

    private static Vec3 middle(Pos pos) {
        return new Vec3(pos.x() + 0.5, pos.y(), pos.z() + 0.5);
    }

    private static Pos cell(Vec3 at) {
        return new Pos((int) Math.floor(at.x()), BlockMap.WALK_Y, (int) Math.floor(at.z()));
    }

    private Optional<Pos> cellAt(double x, double z) {
        Pos pos = new Pos((int) Math.floor(x), BlockMap.WALK_Y, (int) Math.floor(z));
        return map.walkable(pos.x(), pos.y(), pos.z()) ? Optional.of(pos) : Optional.empty();
    }

    /** The floor cell under the player, or the nearest one if they are brushing against something. */
    private Optional<Pos> standingCell(Observer player) {
        Optional<Pos> under = cellAt(player.x(), player.z());
        if (under.isPresent()) {
            return under;
        }
        for (int radius = 1; radius <= 3; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    Optional<Pos> near = cellAt(player.x() + dx, player.z() + dz);
                    if (near.isPresent()) {
                        return near;
                    }
                }
            }
        }
        return Optional.empty();
    }
}
