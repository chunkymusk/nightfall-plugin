package dev.nightfall.config;

import dev.nightfall.game.SceneDef;
import dev.nightfall.scare.Scare;
import dev.nightfall.scare.ScareRegistry;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Brings an older config.yml up to date, once. Version 3 drops the default target, every title
 * text and the scene settings that no longer exist. Version 4 (1.3.0) gives scenes their new, short
 * length and moves the settings of renamed quick scares to their new ids.
 */
public final class ConfigMigration {

    static final String VERSION_KEY = "config-version";
    static final int VERSION = 4;
    /** Quick scares renamed in 1.3.0: old id, new id. */
    static final java.util.Map<String, String> RENAMED = java.util.Map.of("freddy", "mascot",
            "huggy", "plush", "slender", "faceless", "baldi", "teacher");
    private static final String GRANNY = "granny";

    private ConfigMigration() {
    }

    /**
     * Edits the file's own contents (not merged with any defaults). A file already marked with the
     * current version is left alone, whatever it says.
     *
     * @return what was changed, for the log; empty if nothing was and the file need not be saved
     */
    public static List<String> upgrade(ConfigurationSection file, ScareRegistry registry) {
        int version = file.getInt(VERSION_KEY, 1);
        if (version >= VERSION) {
            return List.of();
        }
        List<String> changes = new ArrayList<>();
        for (var renamed : RENAMED.entrySet()) {
            String from = "scares." + renamed.getKey();
            String to = "scares." + renamed.getValue();
            if (file.isSet(from)) {
                if (!file.isSet(to)) {
                    Object value = file.get(from);
                    if (value instanceof ConfigurationSection section) {
                        file.createSection(to, section.getValues(false));
                    } else {
                        file.set(to, value);
                    }
                    changes.add(from + " -> " + to);
                }
                file.set(from, null);
            }
        }
        remove(file, "default-target", changes);
        for (String key : List.of("enabled", "text", "subtitle", "fade-in-ticks", "stay-ticks",
                "fade-out-ticks")) {
            remove(file, "title." + key, changes);
        }
        for (String id : registry.ids()) {
            remove(file, "scares." + id + ".flash-text", changes);
            remove(file, "scares." + id + ".flash-subtitle", changes);
        }
        for (String id : registry.sceneIds()) {
            for (String key : List.of("slowness-amplifier", "darkness", "sounds", "flash-text",
                    "flash-subtitle")) {
                remove(file, "scenes." + id + "." + key, changes);
            }
            // Scenes are short stories now: every earlier length was too long.
            String length = "scenes." + id + ".duration-ticks";
            if (!file.isSet(length) || file.getInt(length) != SceneDef.DEFAULT_TICKS) {
                changes.add(length + ": " + file.get(length) + " -> " + SceneDef.DEFAULT_TICKS);
                file.set(length, SceneDef.DEFAULT_TICKS);
            }
        }
        addQuickGranny(file, registry.find(GRANNY).orElseThrow(), changes);
        add(file, "allowed-uuids", List.of(), changes);
        add(file, "resource-pack.enabled", true, changes);
        add(file, "resource-pack.id", "", changes);
        file.set(VERSION_KEY, VERSION);
        changes.add(VERSION_KEY + ": " + VERSION);
        return List.copyOf(changes);
    }

    private static void remove(ConfigurationSection file, String path, List<String> changes) {
        if (file.isSet(path)) {
            file.set(path, null);
            changes.add("removed " + path);
        }
    }

    private static void add(ConfigurationSection file, String path, Object value,
                            List<String> changes) {
        if (!file.isSet(path)) {
            file.set(path, value);
            changes.add("added " + path);
        }
    }

    /** Files from before 1.2 may not list the short lunge. */
    private static void addQuickGranny(ConfigurationSection file, Scare granny,
                                       List<String> changes) {
        if (!file.isSet("scares." + GRANNY)) {
            file.set("scares." + GRANNY + ".duration-ticks", granny.defaultDurationTicks());
            changes.add("added scares." + GRANNY);
        }
    }
}
