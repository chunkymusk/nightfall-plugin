package dev.nightfall.runtime;

import com.destroystokyo.paper.event.player.PlayerPickupExperienceEvent;
import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerAttemptPickupItemEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerPickupArrowEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;

/**
 * Everything that keeps a scene's target safe and empty-handed, and every way out of a scene that
 * the player or the server can take.
 */
public final class SceneListener implements Listener {

    private final Plugin plugin;
    private final SceneManager scenes;
    private final ScareManager scares;
    private final MapsWorld maps;

    SceneListener(Plugin plugin, SceneManager scenes, ScareManager scares, MapsWorld maps) {
        this.plugin = plugin;
        this.scenes = scenes;
        this.scares = scares;
        this.maps = maps;
    }

    private boolean inScene(Entity entity) {
        return entity instanceof Player && scenes.isActive(entity.getUniqueId());
    }

    private void refuse(Entity who, Cancellable event) {
        if (inScene(who)) {
            event.setCancelled(true);
        }
    }

    // Invulnerable. Late, so that it has the last word over plugins that set damage up.

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player
                && scenes.isShielded(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAttack(EntityDamageByEntityEvent event) {
        refuse(event.getDamager(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onHunger(FoodLevelChangeEvent event) {
        refuse(event.getEntity(), event);
    }

    // No breaking, placing, using, picking up or dropping.

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBreak(BlockBreakEvent event) {
        refuse(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlace(BlockPlaceEvent event) {
        refuse(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        refuse(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBucketFill(PlayerBucketFillEvent event) {
        refuse(event.getPlayer(), event);
    }

    /** Nothing works as usual, but levers, doors and the key tell the scene they were used. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onUse(PlayerInteractEvent event) {
        if (!inScene(event.getPlayer())) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() == org.bukkit.inventory.EquipmentSlot.HAND
                && event.getAction() == org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK
                && event.getClickedBlock() != null) {
            scenes.used(event.getPlayer().getUniqueId(), event.getClickedBlock());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onUseEntity(PlayerInteractEntityEvent event) {
        refuse(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrop(PlayerDropItemEvent event) {
        refuse(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPickup(EntityPickupItemEvent event) {
        refuse(event.getEntity(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAttemptPickup(PlayerAttemptPickupItemEvent event) {
        refuse(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPickupArrow(PlayerPickupArrowEvent event) {
        refuse(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPickupExperience(PlayerPickupExperienceEvent event) {
        refuse(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        refuse(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onConsume(PlayerItemConsumeEvent event) {
        refuse(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        refuse(event.getWhoClicked(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent event) {
        refuse(event.getWhoClicked(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onOpen(InventoryOpenEvent event) {
        refuse(event.getPlayer(), event);
    }

    /** Commands could hand out items or move the target; only this plugin's own stay usable. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String command = event.getMessage().toLowerCase(Locale.ROOT).split(" ", 2)[0];
        if (!command.equals("/sc") && !command.equals("/nightfall:sc")) {
            refuse(event.getPlayer(), event);
        }
    }

    @EventHandler
    public void onSwing(PlayerArmSwingEvent event) {
        scenes.swung(event.getPlayer().getUniqueId());
    }

    // Ways out.

    /** The server saves the player after this event, so they must be restored during it. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        scares.end(event.getPlayer().getUniqueId(), EndReason.QUIT);
        scenes.quit(event.getPlayer());
    }

    /** A tick later, once the player is fully in the world and can be teleported. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        scares.clearLeftovers(event.getPlayer());
        recoverLater(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerPostRespawnEvent event) {
        recoverLater(event.getPlayer().getUniqueId());
    }

    private void recoverLater(UUID id) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            Player player = plugin.getServer().getPlayer(id);
            if (player != null) {
                scenes.recover(player);
            }
        });
    }

    /**
     * A scene's target cannot die of it: a death that gets past the shield is called off and the
     * scene ends. If something else insists, nothing is dropped and the respawn restores them.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (!scenes.isActive(player.getUniqueId())) {
            return;
        }
        event.setCancelled(true);
        event.setKeepInventory(true);
        event.setKeepLevel(true);
        event.getDrops().clear();
        event.setDroppedExp(0);
        endLater(player.getUniqueId(), EndReason.DIED);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onQuickScareDeath(PlayerDeathEvent event) {
        scares.end(event.getEntity().getUniqueId(), EndReason.DIED);
    }

    /** The maps world is entered only by this plugin, and left by a scene's own way home. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        guard(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent event) {
        guard(event);
    }

    private void guard(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        if (maps.isTravelling(player.getUniqueId()) || event.getTo() == null) {
            return;
        }
        boolean into = maps.isMaps(event.getTo().getWorld());
        boolean from = maps.isMaps(event.getFrom().getWorld());
        if (into && !from) {
            event.setCancelled(true);
        } else if (from && !into && scenes.isActive(player.getUniqueId())) {
            // Something is pulling them out: refuse it and send them home properly.
            event.setCancelled(true);
            endLater(player.getUniqueId(), EndReason.INTERRUPTED);
        }
    }

    /** Behind the teleport guard, in case a world change comes some other way. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        if (maps.isTravelling(player.getUniqueId())) {
            return;
        }
        scares.end(player.getUniqueId(), EndReason.INTERRUPTED);
        if (scenes.isActive(player.getUniqueId())) {
            endLater(player.getUniqueId(), EndReason.INTERRUPTED);
        } else if (maps.isMaps(player.getWorld())) {
            recoverLater(player.getUniqueId());
        }
    }

    private void endLater(UUID id, EndReason reason) {
        plugin.getServer().getScheduler().runTask(plugin, () -> scenes.end(id, reason));
    }
}
