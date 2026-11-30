package dev.nightfall;

import dev.nightfall.audio.SoundId;
import dev.nightfall.command.ScareCommand;
import dev.nightfall.config.ConfigMigration;
import dev.nightfall.config.ScarePlan;
import dev.nightfall.config.ScareSettings;
import dev.nightfall.runtime.ScareRuntime;
import dev.nightfall.scare.ScareRegistry;
import dev.nightfall.scare.SoundCue;
import dev.nightfall.state.LegacyMigration;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.stream.Stream;
import net.kyori.adventure.key.Key;
import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class NightfallPlugin extends JavaPlugin {

    private final ScareRegistry registry = ScareRegistry.defaults();
    private ScareSettings settings;
    private ScareRuntime runtime;

    @Override
    public void onEnable() {
        try {
            LegacyMigration.run(getDataFolder().toPath()).forEach(getLogger()::info);
        } catch (IOException e) {
            getLogger().log(Level.SEVERE, "Could not bring over the files of the earlier release;"
                    + " any snapshots there are untouched", e);
        }
        saveDefaultConfig();
        upgradeConfig();
        readSettings();
        runtime = new ScareRuntime(this, registry, () -> settings);

        ScareCommand executor = new ScareCommand(registry, () -> settings, this::reload, runtime);
        for (String name : List.of("sc", "fnaf")) {
            PluginCommand command = Objects.requireNonNull(getCommand(name), "command missing: " + name);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }
        runtime.enable();
    }

    @Override
    public void onDisable() {
        if (runtime != null) {
            runtime.disable();
        }
    }

    /**
     * Reads config.yml again. A file that cannot be parsed leaves the current settings in place.
     * Scares already running keep the settings they started with.
     */
    private ScareCommand.ReloadResult reload() {
        saveDefaultConfig();
        try {
            // reloadConfig() would silently fall back to the defaults on a broken file.
            new YamlConfiguration().load(new File(getDataFolder(), "config.yml"));
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().log(Level.WARNING, "config.yml could not be read; keeping the old settings", e);
            return new ScareCommand.ReloadResult(false,
                    "config.yml could not be read; keeping the old settings. See the server log.");
        }
        upgradeConfig();
        reloadConfig();
        int warnings = readSettings();
        runtime.configure(settings);
        return new ScareCommand.ReloadResult(true, warnings == 0
                ? "Nightfall config reloaded."
                : "Nightfall config reloaded with " + warnings + " warning(s). See the server log.");
    }

    /**
     * Rewrites an older config.yml once, keeping the original as config.yml.old (or, if that name
     * is taken, config.yml.v2.old). A file that cannot be read or backed up is left exactly as it
     * is.
     */
    private void upgradeConfig() {
        File file = new File(getDataFolder(), "config.yml");
        YamlConfiguration contents = new YamlConfiguration();
        try {
            contents.load(file);
            List<String> changes = ConfigMigration.upgrade(contents, registry);
            if (changes.isEmpty()) {
                return;
            }
            Path backup = file.toPath().resolveSibling("config.yml.old");
            if (Files.exists(backup)) {
                backup = file.toPath().resolveSibling("config.yml.v2.old");
            }
            if (Files.notExists(backup)) {
                Files.copy(file.toPath(), backup);
            }
            contents.save(file);
            getLogger().info("Upgraded config.yml (original kept as " + backup.getFileName()
                    + "): " + String.join("; ", changes));
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().log(Level.WARNING, "config.yml could not be upgraded", e);
        }
    }

    /** @return the number of problems found and logged */
    private int readSettings() {
        List<String> warnings = new ArrayList<>();
        ScareSettings read = ScareSettings.from(getConfig(), registry, warnings::add);
        warnings.addAll(unknownSounds(read));
        warnings.forEach(getLogger()::warning);
        settings = read;
        return warnings.size();
    }

    /** A misspelled vanilla sound plays nothing at all, so say so in the log. */
    private static List<String> unknownSounds(ScareSettings settings) {
        var sounds = RegistryAccess.registryAccess().getRegistry(RegistryKey.SOUND_EVENT);
        Stream<Key> keys = Stream.concat(
                settings.plans().values().stream().map(ScarePlan::sounds)
                        .flatMap(List::stream).map(SoundCue::key),
                java.util.Arrays.stream(SoundId.values()).map(id -> settings.sounds().key(id)));
        Set<String> unknown = new TreeSet<>();
        keys.filter(key -> key.namespace().equals(Key.MINECRAFT_NAMESPACE))
                .filter(key -> sounds.get(new NamespacedKey(key.namespace(), key.value())) == null)
                .forEach(key -> unknown.add(key.asString()));
        return unknown.stream().map(key -> "Unknown vanilla sound: " + key).toList();
    }
}
