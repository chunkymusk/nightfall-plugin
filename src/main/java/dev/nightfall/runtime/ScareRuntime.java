package dev.nightfall.runtime;

import dev.nightfall.config.ScareSettings;
import dev.nightfall.pack.PackTracker;
import dev.nightfall.scare.ScareRegistry;
import java.util.List;
import java.util.function.Supplier;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;

/** Everything that runs on the server, wired together. */
public final class ScareRuntime {

    private final PackTracker packs = new PackTracker();
    private final ScareManager scares;
    private final SceneManager scenes;
    private final Sweeper sweeper;
    private final Plugin plugin;
    private final PackListener packListener;
    private final List<Listener> listeners;

    public ScareRuntime(Plugin plugin, ScareRegistry registry, Supplier<ScareSettings> settings) {
        this.plugin = plugin;
        Spawns spawns = new Spawns(plugin);
        MapsWorld maps = new MapsWorld(plugin);
        this.scares = new ScareManager(plugin, spawns, packs);
        this.scenes = new SceneManager(plugin, spawns, maps, packs, registry, settings);
        this.sweeper = new Sweeper(plugin, spawns, scares, scenes);
        this.packListener = new PackListener(packs);
        this.listeners = List.of(new EntityListener(spawns, scares, sweeper),
                new SceneListener(plugin, scenes, scares, maps), new MapsWorldListener(maps),
                packListener);
        configure(settings.get());
    }

    /** Takes in the settings that are not read afresh by each run. */
    public void configure(ScareSettings settings) {
        packs.configure(settings.resourcePack(), settings.resourcePackId());
    }

    public void enable() {
        listeners.forEach(listener ->
                plugin.getServer().getPluginManager().registerEvents(listener, plugin));
        scenes.prepareWorld();
        // Leftovers from a crash or failed cleanup; chunks loaded later are covered by a listener.
        sweeper.sweepWorlds();
        scenes.reportPending();
        plugin.getServer().getOnlinePlayers().forEach(player -> {
            packListener.seed(player);
            scares.clearLeftovers(player);
            scenes.recover(player);
        });
    }

    /** Ends everything and gives everyone their things back before the plugin goes. */
    public void disable() {
        scenes.endAll(EndReason.DISABLE);
        scares.endAll(EndReason.DISABLE);
        sweeper.sweepWorlds();
    }

    public ScareManager scares() {
        return scares;
    }

    public SceneManager scenes() {
        return scenes;
    }

    public Sweeper sweeper() {
        return sweeper;
    }
}
