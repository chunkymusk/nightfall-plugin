package dev.nightfall.runtime;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

/**
 * Removes this plugin's entities: leftovers found by their tag, and on command whole runs. Entities
 * of a run that is still going are left alone by the leftover sweeps.
 */
public final class Sweeper {

    private final Plugin plugin;
    private final Spawns spawns;
    private final ScareManager scares;
    private final SceneManager scenes;

    Sweeper(Plugin plugin, Spawns spawns, ScareManager scares, SceneManager scenes) {
        this.plugin = plugin;
        this.spawns = spawns;
        this.scares = scares;
        this.scenes = scenes;
    }

    boolean isLeftover(Entity entity) {
        return spawns.isTagged(entity) && !scares.owns(entity.getUniqueId())
                && !scenes.owns(entity.getUniqueId());
    }

    /** Removes the leftovers among the given entities. */
    int sweep(Collection<? extends Entity> entities) {
        List<Entity> doomed = new ArrayList<>(entities.stream().filter(this::isLeftover).toList());
        for (Entity entity : doomed) {
            entity.eject();
            entity.remove();
        }
        return doomed.size();
    }

    /** Removes leftovers in every loaded world. */
    int sweepWorlds() {
        int removed = 0;
        for (World world : plugin.getServer().getWorlds()) {
            removed += sweep(world.getEntities());
        }
        if (removed > 0) {
            plugin.getLogger().info("Removed " + removed + " leftover jumpscare entities.");
        }
        return removed;
    }

    /** {@code /sc cleanup all}: ends everything running and removes every tagged entity. */
    public int cleanupAll() {
        Set<UUID> removed = new java.util.HashSet<>();
        for (UUID id : scares.activeTargets()) {
            removed.addAll(ids(scares.entitiesOf(id)));
            scares.end(id, EndReason.STOPPED);
        }
        for (UUID id : scenes.activeTargets()) {
            removed.addAll(ids(scenes.entitiesOf(id)));
            scenes.end(id, EndReason.STOPPED);
        }
        return removed.size() + sweepWorlds();
    }

    /**
     * {@code /sc cleanup [radius]}: ends whatever has an entity within the radius and removes the
     * tagged entities there.
     */
    public int cleanupNear(Location centre, double radius) {
        Set<UUID> removed = new java.util.HashSet<>();
        for (UUID id : scares.activeTargets()) {
            if (anyNear(scares.entitiesOf(id), centre, radius)) {
                removed.addAll(ids(scares.entitiesOf(id)));
                scares.end(id, EndReason.STOPPED);
            }
        }
        for (UUID id : scenes.activeTargets()) {
            if (anyNear(scenes.entitiesOf(id), centre, radius)) {
                removed.addAll(ids(scenes.entitiesOf(id)));
                scenes.end(id, EndReason.STOPPED);
            }
        }
        return removed.size() + sweep(centre.getWorld().getEntities().stream()
                .filter(entity -> near(entity, centre, radius)).toList());
    }

    private static boolean anyNear(List<Entity> entities, Location centre, double radius) {
        return entities.stream().anyMatch(entity -> near(entity, centre, radius));
    }

    private static boolean near(Entity entity, Location centre, double radius) {
        return entity.getWorld().equals(centre.getWorld())
                && entity.getLocation().distanceSquared(centre) <= radius * radius;
    }

    private static Set<UUID> ids(List<Entity> entities) {
        return entities.stream().map(Entity::getUniqueId).collect(Collectors.toSet());
    }
}
