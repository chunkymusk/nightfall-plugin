package dev.nightfall.runtime;

import dev.nightfall.anim.Keyframe;
import dev.nightfall.anim.Stage;
import dev.nightfall.audio.SoundId;
import dev.nightfall.config.ScarePlan;
import dev.nightfall.config.ScareSettings;
import dev.nightfall.geom.CameraMath;
import dev.nightfall.geom.Clearance;
import dev.nightfall.geom.Extents;
import dev.nightfall.geom.Vec3;
import dev.nightfall.geom.WallFit;
import dev.nightfall.logic.RunScope;
import dev.nightfall.logic.Sessions;
import dev.nightfall.pack.FigureKind;
import dev.nightfall.pack.PackTracker;
import dev.nightfall.scare.Scare;
import dev.nightfall.scare.SoundCue;
import dev.nightfall.scare.Space;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Level;
import net.kyori.adventure.key.Key;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/** Starts, runs and ends the quick scares, which play where the target stands. Main thread only. */
public final class ScareManager {

    /** How far past the figure's own size the side and ceiling rays reach, in blocks. */
    private static final double EXTRA_RANGE = 1.5;
    /** Ticks after the lunge at which the face is pushed right up to the camera. */
    private static final int CLOSE_DELAY = 4;
    private static final double FACE_DISTANCE = 0.5;

    private static final class ActiveScare implements Sessions.Session {
        private final Player target;
        private final World world;
        /** Settings as they were at the start, so a reload cannot change a running scare. */
        private final ScareSettings settings;
        private final ScarePlan plan;
        private final Extents extents;
        private final RunScope<Entity> scope;
        private final ModelFigure figure;
        private final FaceActor face;
        private final ScareEffects effects;
        private final AudioOut audio;
        private final boolean pack;
        private List<Keyframe> keyframes = List.of();
        private WallFit fit;
        private boolean showedTitle;
        private boolean close;
        private int tick;
        private int nextKeyframe;

        private ActiveScare(Player target, ScareSettings settings, ScarePlan plan,
                            RunScope<Entity> scope, FaceActor face, ScareEffects effects,
                            boolean pack) {
            this.target = target;
            this.world = target.getWorld();
            this.settings = settings;
            this.plan = plan;
            this.extents = plan.scare().model().extents(plan.scare().fitPose());
            this.scope = scope;
            this.figure = new ModelFigure(plan.scare().model());
            this.face = face;
            this.effects = effects;
            this.audio = new AudioOut(target, settings.sounds(), pack);
            this.pack = pack;
        }

        @Override
        public boolean shieldsTarget() {
            return false;
        }
    }

    private final Plugin plugin;
    private final Spawns spawns;
    private final PackTracker packs;
    private final NamespacedKey jumpKey;
    private final Sessions<ActiveScare> active = new Sessions<>();

    ScareManager(Plugin plugin, Spawns spawns, PackTracker packs) {
        this.plugin = plugin;
        this.spawns = spawns;
        this.packs = packs;
        this.jumpKey = new NamespacedKey(plugin, "no_jump");
    }

    public boolean isActive(UUID target) {
        return active.contains(target);
    }

    public List<UUID> activeTargets() {
        return active.targets();
    }

    /** @return false if the target already has a scare running or it could not be started */
    public boolean start(Player target, ScarePlan plan, ScareSettings settings) {
        UUID id = target.getUniqueId();
        if (active.contains(id)) {
            return false;
        }
        boolean pack = packs.hasPack(id);
        RunScope<Entity> scope = spawns.newScope();
        Scare scare = plan.scare();
        FigureKind kind = FigureKind.valueOf(scare.id().toUpperCase(Locale.ROOT));
        ActiveScare running = new ActiveScare(target, settings, plan, scope,
                new FaceActor(spawns, scope, target, kind, scare.model(), pack, false),
                new ScareEffects(jumpKey, settings, plan), pack);
        active.add(id, running);
        try {
            int duration = plan.durationTicks();
            Clearance room = look(running);
            running.fit = fit(running, room);
            Space space = space(room, running.fit);
            running.keyframes = scare.keyframes(duration, space);

            running.effects.start(target);
            running.effects.tick(target, 0, scare.darknessOn(0, duration),
                    scare.blindnessOn(0, duration));
            if (!running.figure.spawn(spawns, scope, target, root(target, running.fit),
                    scare.spawnPose(space), (float) running.fit.scale(), ScareLight.LIT,
                    ScareLight.GLOWING, 2)) {
                plugin.getLogger().warning("Could not spawn the " + scare.id()
                        + " scare (another plugin may block it).");
                end(id, EndReason.INTERRUPTED);
                return false;
            }
            if (active.get(id) != running) {
                // Something ended the scare while it was still spawning.
                return false;
            }
            playSounds(running, 0);
            BukkitTask task = plugin.getServer().getScheduler()
                    .runTaskTimer(plugin, () -> tick(id), 1L, 1L);
            scope.onEnd(task::cancel);
            return true;
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to start jumpscare for " + target.getName(),
                    e);
            end(id, EndReason.INTERRUPTED);
            return false;
        }
    }

    private void tick(UUID id) {
        ActiveScare running = active.get(id);
        if (running == null) {
            return;
        }
        try {
            Player target = running.target;
            if (target.isDead()) {
                end(id, EndReason.DIED);
                return;
            }
            if (!target.isOnline() || !target.getWorld().equals(running.world)) {
                end(id, EndReason.INTERRUPTED);
                return;
            }
            int tick = ++running.tick;
            int duration = running.plan.durationTicks();
            if (tick >= duration) {
                end(id, EndReason.COMPLETED);
                return;
            }
            Scare scare = running.plan.scare();
            running.effects.tick(target, tick, scare.darknessOn(tick, duration),
                    scare.blindnessOn(tick, duration));
            playSounds(running, tick);
            running.audio.tick();
            if (running.settings.flash()) {
                TitleFlash.frame(scare.hitTick(), tick).ifPresent(title -> {
                    running.showedTitle = true;
                    target.showTitle(title);
                });
            }
            int sinceClose = tick - scare.hitTick() - CLOSE_DELAY;
            if (sinceClose >= 0) {
                // The lunge has landed: the figure gives way to its face, right in front.
                if (!running.close) {
                    running.close = true;
                    running.figure.release(running.scope);
                }
                running.face.show(0, FACE_DISTANCE + 0.04 * Math.sin(sinceClose * 1.9),
                        0.02 * Math.sin(sinceClose * 2.7), 0.015 * Math.cos(sinceClose * 3.3), true);
                return;
            }
            List<Keyframe> keyframes = running.keyframes;
            if (running.nextKeyframe < keyframes.size()
                    && keyframes.get(running.nextKeyframe).tick() == tick) {
                Keyframe frame = keyframes.get(running.nextKeyframe++);
                running.fit = fit(running, look(running));
                running.figure.animate(frame.pose(), (float) running.fit.scale(),
                        frame.interpolationTicks());
            }
            running.figure.moveTo(root(target, running.fit));
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "Jumpscare failed; cleaning up", e);
            end(id, EndReason.INTERRUPTED);
        }
    }

    /**
     * Removes the entities, effects, sounds, title and task of one scare. Does nothing if it has
     * already ended.
     */
    public void end(UUID id, EndReason reason) {
        ActiveScare running = active.remove(id);
        if (running == null) {
            return;
        }
        // Each step is isolated so that one failure cannot leave the others undone.
        safely("remove entities and task", running.scope::end);
        safely("remove effects",
                () -> running.effects.stop(running.target, reason != EndReason.DIED));
        safely("stop sounds", running.audio::stop);
        if (running.showedTitle) {
            safely("clear title", running.target::clearTitle);
        }
    }

    /**
     * Emergency stop of a quick scare on the target.
     *
     * @return whether something was running
     */
    public boolean stop(Player target) {
        UUID id = target.getUniqueId();
        boolean running = isActive(id);
        end(id, EndReason.STOPPED);
        safely("unblock jumping", () -> clearLeftovers(target));
        return running;
    }

    void endAll(EndReason reason) {
        active.targets().forEach(id -> end(id, reason));
    }

    /** Whether a running quick scare put this entity into the world. */
    boolean owns(UUID entity) {
        return active.targets().stream().anyMatch(id -> active.get(id).scope.owns(entity));
    }

    /** Ends the quick scare, if any, that put this entity into the world. */
    void endOwnerOf(UUID entity) {
        active.targets().stream()
                .filter(id -> active.get(id) != null && active.get(id).scope.owns(entity))
                .forEach(id -> end(id, EndReason.INTERRUPTED));
    }

    /** The entities of one quick scare, empty if there is none. */
    List<Entity> entitiesOf(UUID target) {
        ActiveScare running = active.get(target);
        return running == null ? List.of() : running.scope.entities();
    }

    /** Safety net for a player who joins carrying a leftover jump block. */
    void clearLeftovers(Player player) {
        if (!isActive(player.getUniqueId())) {
            ScareEffects.unblockJumping(player, jumpKey);
        }
    }

    private void safely(String step, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "Jumpscare cleanup step failed: " + step, e);
        }
    }

    /**
     * The scare's own sounds. A listener with the resource pack gets the pack's heartbeat, sting and
     * scream instead, unless the config gives this scare its own sound list.
     */
    private static void playSounds(ActiveScare running, int tick) {
        ScarePlan plan = running.plan;
        if (running.pack && !plan.customSounds()) {
            int hit = plan.scare().hitTick();
            if (tick == 0 || tick == hit / 2) {
                running.audio.play(SoundId.HEARTBEAT, null, 1f, tick == 0 ? 1f : 1.25f);
            }
            if (tick == hit) {
                running.audio.play(SoundId.STING, null, 1f, 1f);
                running.audio.play(SoundId.SCREAM, null, 1f, 1f);
            }
            return;
        }
        for (SoundCue cue : plan.sounds()) {
            // A custom key is silence without the pack, so it is not sent.
            if (cue.tick() == tick
                    && (running.pack || Key.MINECRAFT_NAMESPACE.equals(cue.key().namespace()))) {
                running.audio.raw(cue.key(), null, cue.volume(), cue.pitch());
            }
        }
    }

    /** Casts rays forward from the eye, then left, right and up from where the figure would stand. */
    private static Clearance look(ActiveScare running) {
        Location eye = running.target.getEyeLocation();
        Extents extents = running.extents;
        double approach = running.plan.scare().approachDistance();
        double forward = distance(eye, eye.getDirection(),
                Stage.REST_DISTANCE + extents.back() + approach);

        double scale = WallFit.forwardScale(forward, Stage.REST_DISTANCE, extents.back());
        Vec3 spot = restingSpot(eye, scale);
        Location from = new Location(eye.getWorld(), spot.x(), spot.y(), spot.z());
        Vec3 right = CameraMath.right(eye.getYaw());
        Vector toRight = new Vector(right.x(), right.y(), right.z());
        double sideRange = extents.halfWidth() + EXTRA_RANGE;
        return new Clearance(forward,
                distance(from, toRight.clone().multiply(-1), sideRange),
                distance(from, toRight, sideRange),
                distance(from, new Vector(0, 1, 0), extents.top() + EXTRA_RANGE));
    }

    private static double distance(Location from, Vector direction, double range) {
        RayTraceResult hit = from.getWorld()
                .rayTraceBlocks(from, direction, range, FluidCollisionMode.NEVER, true);
        return hit == null
                ? Double.POSITIVE_INFINITY
                : hit.getHitPosition().distance(from.toVector());
    }

    private static WallFit fit(ActiveScare running, Clearance room) {
        return WallFit.compute(room, running.extents, Stage.REST_DISTANCE,
                running.plan.scare().approachDistance());
    }

    /** The room left around the fitted figure, in its own units. */
    private static Space space(Clearance room, WallFit fit) {
        double side = Math.min(room.left() + fit.shiftRight(), room.right() - fit.shiftRight());
        return new Space((float) fit.maxRecede(),
                (float) Math.max(0.0, side / fit.scale()),
                (float) ((room.up() + fit.shiftDown()) / fit.scale()));
    }

    private static Vec3 restingSpot(Location eye, double scale) {
        return CameraMath.rootPosition(new Vec3(eye.getX(), eye.getY(), eye.getZ()),
                eye.getYaw(), eye.getPitch(), Stage.REST_DISTANCE * scale, Stage.SCREEN_UP * scale);
    }

    /** Where the entities sit: in front of the target's camera, turned to face it. */
    private static Location root(Player target, WallFit fit) {
        Location eye = target.getEyeLocation();
        Vec3 position = restingSpot(eye, fit.scale())
                .add(CameraMath.right(eye.getYaw()).scale(fit.shiftRight()))
                .add(new Vec3(0.0, -fit.shiftDown(), 0.0));
        return new Location(eye.getWorld(), position.x(), position.y(), position.z(),
                CameraMath.facingYaw(eye.getYaw()), CameraMath.facingPitch(eye.getPitch()));
    }
}
