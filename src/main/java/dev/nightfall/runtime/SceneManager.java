package dev.nightfall.runtime;

import dev.nightfall.config.ScareSettings;
import dev.nightfall.game.SceneDef;
import dev.nightfall.logic.Sessions;
import dev.nightfall.map.BlockMap;
import dev.nightfall.pack.PackTracker;
import dev.nightfall.scare.Scare;
import dev.nightfall.scare.ScareRegistry;
import dev.nightfall.state.SnapshotKeeper;
import dev.nightfall.state.SnapshotKeeper.Restore;
import dev.nightfall.state.SnapshotStore;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Level;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/** Starts, runs and ends scenes, and makes sure every player gets back what a scene took. */
public final class SceneManager {

    private static final int RESTORE_TRIES = 8;

    private final Plugin plugin;
    private final Spawns spawns;
    private final MapsWorld maps;
    private final SnapshotStore store;
    private final SnapshotKeeper keeper;
    private final PackTracker packs;
    private final ScareRegistry registry;
    private final Supplier<ScareSettings> settings;
    private final Sessions<SceneRun> active = new Sessions<>();
    private final Map<String, BlockMap> blueprints = new HashMap<>();

    SceneManager(Plugin plugin, Spawns spawns, MapsWorld maps, PackTracker packs,
                 ScareRegistry registry, Supplier<ScareSettings> settings) {
        this.plugin = plugin;
        this.spawns = spawns;
        this.maps = maps;
        this.store = new SnapshotStore(plugin.getDataFolder().toPath().resolve("snapshots"));
        this.keeper = new SnapshotKeeper(store, plugin.getLogger());
        this.packs = packs;
        this.registry = registry;
        this.settings = settings;
    }

    public boolean isActive(UUID target) {
        return active.contains(target);
    }

    /** Whether the target of a running scene takes no damage. */
    public boolean isShielded(UUID target) {
        return active.isShielded(target);
    }

    public List<UUID> activeTargets() {
        return active.targets();
    }

    /** Creates the maps world now, so that the first scene does not have to. */
    void prepareWorld() {
        try {
            maps.world();
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "Scenes will not work: no maps world", e);
        }
    }

    /** Logs the players who are still owed an inventory. */
    void reportPending() {
        try {
            for (UUID id : store.players()) {
                plugin.getLogger().warning("A snapshot is waiting for " + id
                        + "; it is restored when they join");
            }
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Could not list the snapshots", e);
        }
    }

    /**
     * Sends a player into a scene.
     *
     * @return why it could not be started; empty if it is running
     */
    public Optional<String> start(Player target, SceneDef scene, int durationTicks) {
        UUID id = target.getUniqueId();
        if (active.contains(id)) {
            return Optional.of("already in a scene");
        }
        if (keeper.isPending(id)) {
            recover(target);
            if (keeper.isPending(id)) {
                return Optional.of("an earlier inventory snapshot has not been restored yet; "
                        + "see the server log");
            }
        }
        if (maps.isMaps(target.getWorld())) {
            return Optional.of("already in the maps world");
        }
        MapsWorld.Site site;
        BlockMap map;
        try {
            map = blueprints.computeIfAbsent(scene.id(), ignored -> scene.map().get());
            Optional<MapsWorld.Site> claimed = maps.claim(scene.slot(), map);
            if (claimed.isEmpty()) {
                return Optional.of("every copy of that map is in use");
            }
            site = claimed.get();
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not open the maps world", e);
            return Optional.of("the maps world is not available; see the server log");
        }
        boolean taken = false;
        try {
            site.build();
            // Dismount and wake before the position is recorded.
            target.leaveVehicle();
            target.eject();
            if (target.isSleeping()) {
                target.wakeup(false);
            }
            target.setGliding(false);
            taken = keeper.take(subject(target));
            if (!taken) {
                site.release();
                return Optional.of("their inventory could not be saved, so nothing was touched; "
                        + "see the server log");
            }
            ScareSettings current = settings.get();
            boolean pack = packs.hasPack(id);
            Scare quick = registry.find(scene.figure().id()).orElseThrow();
            SceneRun run = new SceneRun(target, scene, map, site, durationTicks, spawns,
                    new AudioOut(target, current.sounds(), pack), quick.model(), pack,
                    current.slownessAmplifier() >= 0);
            active.add(id, run);
            if (!site.bringIn(target)) {
                end(id, EndReason.INTERRUPTED);
                return Optional.of("the teleport was blocked");
            }
            run.begin();
            BukkitTask task = plugin.getServer().getScheduler()
                    .runTaskTimer(plugin, () -> tick(id), 1L, 1L);
            run.scope().onEnd(task::cancel);
            return Optional.empty();
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to start a scene for " + target.getName(),
                    e);
            if (active.contains(id)) {
                end(id, EndReason.INTERRUPTED);
            } else {
                if (taken) {
                    restore(target, EndReason.INTERRUPTED);
                }
                site.release();
            }
            return Optional.of("it failed; see the server log");
        }
    }

    private void tick(UUID id) {
        SceneRun run = active.get(id);
        if (run == null) {
            return;
        }
        try {
            Player target = run.player();
            if (target.isDead()) {
                end(id, EndReason.DIED);
            } else if (!target.isOnline()) {
                end(id, EndReason.INTERRUPTED);
            } else if (!target.getWorld().equals(run.site().world())) {
                end(id, EndReason.INTERRUPTED);
            } else if (!run.tick()) {
                end(id, EndReason.COMPLETED);
            }
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "Scene failed; ending it", e);
            end(id, EndReason.INTERRUPTED);
        }
    }

    /**
     * Ends a scene: tasks and entities first, then senses, then the player is sent home with their
     * things. Does nothing if there is none.
     */
    public void end(UUID id, EndReason reason) {
        SceneRun run = active.remove(id);
        if (run == null) {
            return;
        }
        // Each step is isolated so that one failure cannot leave the others undone.
        safely("remove entities and tasks", () -> run.scope().end());
        safely("clear sounds, time, weather and effects", run::clearSenses);
        restore(run.player(), reason);
        safely("release the map", () -> run.site().release());
    }

    private void restore(Player player, EndReason reason) {
        if (player.isDead() || reason != EndReason.QUIT && !player.isOnline()) {
            // Items given to a dead or departed player can be thrown away by the server. The
            // snapshot stays on disk and is restored at the respawn or the next join.
            plugin.getLogger().info("Holding the snapshot of " + player.getName()
                    + " until they are back");
            return;
        }
        safely("restore " + player.getName(), () -> {
            if (reason == EndReason.QUIT) {
                keeper.restoreOnQuit(subject(player));
                return;
            }
            Restore result = keeper.restore(subject(player));
            if (result == Restore.PENDING && reason != EndReason.DISABLE) {
                retry(player.getUniqueId(), 1);
            } else if (result == Restore.FAILED) {
                evict(player);
            }
        });
    }

    /**
     * Gives a player who is not in a scene whatever is still owed to them, and takes them out of the
     * maps world if they are in it. For joins, respawns and plugin start-up.
     */
    public void recover(Player player) {
        // A dead player is restored when they respawn.
        if (active.contains(player.getUniqueId()) || player.isDead()) {
            return;
        }
        Restore result = keeper.restore(subject(player));
        if (result == Restore.PENDING) {
            retry(player.getUniqueId(), 1);
        } else {
            evict(player);
        }
    }

    /** Health may have to wait for armour to apply, a teleport for a world to load. */
    private void retry(UUID id, int attempt) {
        if (!plugin.isEnabled()) {
            return;
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            Player player = plugin.getServer().getPlayer(id);
            if (player == null || active.contains(id) || !keeper.isPending(id)) {
                return;
            }
            Restore result = keeper.restore(subject(player));
            if (result == Restore.PENDING && attempt < RESTORE_TRIES) {
                retry(id, attempt + 1);
            } else if (result == Restore.PENDING) {
                keeper.settleHealth(subject(player));
            }
        }, attempt == 1 ? 2L : 20L * attempt);
    }

    /** Nobody stays in the maps world outside a scene. */
    void evict(Player player) {
        if (!active.contains(player.getUniqueId()) && maps.isMaps(player.getWorld())) {
            safely("move " + player.getName() + " out of the maps world",
                    () -> maps.travel(player, maps.outside()));
        }
    }

    /** The player is leaving: put them back before the server saves them. */
    void quit(Player player) {
        if (active.contains(player.getUniqueId())) {
            end(player.getUniqueId(), EndReason.QUIT);
        } else if (!player.isDead() && keeper.isPending(player.getUniqueId())) {
            safely("restore on quit", () -> keeper.restoreOnQuit(subject(player)));
        }
    }

    /** The target right-clicked a block; the scene decides whether it is one of its switches. */
    void used(UUID id, org.bukkit.block.Block block) {
        SceneRun run = active.get(id);
        if (run != null) {
            run.used(block);
        }
    }

    void swung(UUID id) {
        SceneRun run = active.get(id);
        if (run != null) {
            run.swung();
        }
    }

    /** Whether a running scene put this entity into the world. */
    boolean owns(UUID entity) {
        return active.targets().stream().anyMatch(id -> active.get(id).scope().owns(entity));
    }

    /** The entities of one scene, empty if there is none. */
    List<Entity> entitiesOf(UUID target) {
        SceneRun run = active.get(target);
        return run == null ? List.of() : run.scope().entities();
    }

    void endAll(EndReason reason) {
        active.targets().forEach(id -> end(id, reason));
    }

    private BukkitSubject subject(Player player) {
        return new BukkitSubject(plugin, player, maps);
    }

    private void safely(String step, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "Scene cleanup step failed: " + step, e);
        }
    }
}
