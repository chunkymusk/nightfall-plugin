package dev.nightfall.runtime;

import dev.nightfall.pack.PackTracker;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

/** Notes which players have a resource pack loaded. The plugin never sends a pack itself. */
public final class PackListener implements Listener {

    private final PackTracker packs;

    PackListener(PackTracker packs) {
        this.packs = packs;
    }

    /** For a pack that finished loading before the plugin could hear about it. */
    void seed(Player player) {
        packs.seed(player.getUniqueId(), player.getResourcePackStatus()
                == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onStatus(PlayerResourcePackStatusEvent event) {
        packs.update(event.getPlayer().getUniqueId(), event.getID(), event.getStatus().name());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        seed(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        packs.forget(event.getPlayer().getUniqueId());
    }
}
