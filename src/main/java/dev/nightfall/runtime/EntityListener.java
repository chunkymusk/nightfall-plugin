package dev.nightfall.runtime;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;

/**
 * Nobody can hit or use anything this plugin spawned, and stray entities of it are removed as soon
 * as they are seen.
 */
public final class EntityListener implements Listener {

    private final Spawns spawns;
    private final ScareManager scares;
    private final Sweeper sweeper;

    EntityListener(Spawns spawns, ScareManager scares, Sweeper sweeper) {
        this.spawns = spawns;
        this.scares = scares;
        this.sweeper = sweeper;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        if (spawns.isTagged(event.getAttacked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamage(EntityDamageEvent event) {
        if (spawns.isTagged(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamageBy(EntityDamageByEntityEvent event) {
        if (spawns.isTagged(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (spawns.isTagged(event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractAt(PlayerInteractAtEntityEvent event) {
        if (spawns.isTagged(event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    /** A chunk unloading under a quick scare ends it. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesUnload(EntitiesUnloadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (spawns.isTagged(entity)) {
                scares.endOwnerOf(entity.getUniqueId());
                entity.remove();
            }
        }
    }

    /** A tagged entity that no running scare owns is a leftover. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        sweeper.sweep(event.getEntities());
    }
}
