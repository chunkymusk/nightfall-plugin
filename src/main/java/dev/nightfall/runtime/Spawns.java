package dev.nightfall.runtime;

import dev.nightfall.logic.RunScope;
import dev.nightfall.pack.PackIds;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * The only way this plugin puts an entity into a world: registered with its run, tagged, never saved,
 * hidden from everyone but its viewer, and refused once the run has ended.
 */
final class Spawns {

    private final Plugin plugin;
    private final NamespacedKey tag;
    /** The tag of the plugin's releases before it was named Nightfall. */
    private final NamespacedKey legacy;

    Spawns(Plugin plugin) {
        this.plugin = plugin;
        this.tag = new NamespacedKey(PackIds.NAMESPACE, "jumpscare");
        this.legacy = new NamespacedKey(PackIds.LEGACY_NAMESPACE, "jumpscare");
    }

    /**
     * Whether this plugin spawned the entity, in this run, an earlier one, or under the tag of an
     * earlier release, so that an update leaves nothing behind.
     */
    boolean isTagged(Entity entity) {
        return entity.getPersistentDataContainer().has(tag)
                || entity.getPersistentDataContainer().has(legacy);
    }

    RunScope<Entity> newScope() {
        return new RunScope<>(new RunScope.Handle<Entity>() {
            @Override
            public UUID id(Entity entity) {
                return entity.getUniqueId();
            }

            @Override
            public void eject(Entity entity) {
                entity.eject();
            }

            @Override
            public void remove(Entity entity) {
                entity.remove();
            }
        }, failure -> plugin.getLogger().log(Level.SEVERE, "A cleanup step failed", failure));
    }

    /**
     * @return the display, or {@code null} if the run has ended or the server refused the entity
     */
    <T extends Display> T spawn(RunScope<Entity> scope, Player viewer, Location at, Class<T> type,
                                Consumer<? super T> setup) {
        T spawned = scope.<T>spawn(configure -> at.getWorld().spawn(at, type, configure), display -> {
            // Tagged and hidden before anything else, and before it enters the world.
            display.getPersistentDataContainer()
                    .set(tag, PersistentDataType.STRING, viewer.getUniqueId().toString());
            display.setPersistent(false);
            display.setVisibleByDefault(false);
            setup.accept(display);
        });
        if (spawned == null || !spawned.isValid()) {
            return null;
        }
        viewer.showEntity(plugin, spawned);
        return spawned;
    }
}
