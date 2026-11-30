package dev.nightfall.config;

import dev.nightfall.audio.SoundBank;
import dev.nightfall.game.SceneDef;
import dev.nightfall.scare.Scare;
import dev.nightfall.scare.ScareRegistry;
import dev.nightfall.scare.SoundCue;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.key.Key;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Validated snapshot of config.yml. Out-of-range values are clamped. Only values actually present
 * in the file override a scare's built-in duration and sounds.
 *
 * @param allowedUuids   players allowed besides the ones built in
 * @param flash          whether quick scares flash block bars when they land
 * @param resourcePack   whether players with the pack get its sounds and sprites
 * @param resourcePackId the pack that counts, or {@code null} for any loaded pack
 */
public record ScareSettings(
        int cooldownSeconds,
        Set<UUID> allowedUuids,
        int slownessAmplifier,
        boolean blockJumping,
        boolean darkness,
        boolean blindnessFlicker,
        boolean flash,
        boolean resourcePack,
        UUID resourcePackId,
        SoundBank sounds,
        Map<String, ScarePlan> plans,
        Map<String, Integer> sceneDurations) {

    private static final String SCARES = "scares";
    private static final String SCENES = "scenes";

    /** The plan for a quick scare of the registry this was read with. */
    public ScarePlan plan(Scare scare) {
        ScarePlan plan = plans.get(scare.id());
        if (plan == null) {
            throw new IllegalArgumentException("Unknown scare: " + scare.id());
        }
        return plan;
    }

    /** The longest the scene may run, in ticks. */
    public int sceneDuration(SceneDef scene) {
        return sceneDurations.getOrDefault(scene.id(), SceneDef.DEFAULT_TICKS);
    }

    public static ScareSettings from(ConfigurationSection config, ScareRegistry registry,
                                     Consumer<String> warn) {
        checkIds(config, registry, SCARES, false, warn);
        checkIds(config, registry, SCENES, true, warn);
        int slowness = clamp(config.getInt("effects.slowness-amplifier", 4), -1, 255);
        boolean darkness = config.getBoolean("effects.darkness", true);
        Map<String, ScarePlan> plans = new HashMap<>();
        for (Scare scare : registry.all()) {
            plans.put(scare.id(), readPlan(config, scare, slowness, darkness, warn));
        }
        Map<String, Integer> scenes = new HashMap<>();
        for (String id : registry.sceneIds()) {
            scenes.put(id, duration(config, SCENES + "." + id + ".duration-ticks",
                    SceneDef.DEFAULT_TICKS, SceneDef.MIN_TICKS, SceneDef.MAX_TICKS, warn));
        }

        return new ScareSettings(
                clamp(config.getInt("cooldown-seconds", 10), 0, 86_400),
                uuids(config, warn),
                slowness,
                config.getBoolean("effects.block-jumping", true),
                darkness,
                config.getBoolean("effects.blindness-flicker", true),
                config.getBoolean("title.flash", true),
                config.getBoolean("resource-pack.enabled", true),
                uuid(config.getString("resource-pack.id", ""), "resource-pack.id", warn),
                SoundBank.from(config, warn),
                Map.copyOf(plans),
                Map.copyOf(scenes));
    }

    private static Set<UUID> uuids(ConfigurationSection config, Consumer<String> warn) {
        Set<UUID> uuids = new HashSet<>();
        for (String text : config.getStringList("allowed-uuids")) {
            UUID uuid = uuid(text, "allowed-uuids", warn);
            if (uuid != null) {
                uuids.add(uuid);
            }
        }
        return Set.copyOf(uuids);
    }

    /** A UUID in its full dashed form, or {@code null} for blank or unusable text. */
    private static UUID uuid(String text, String path, Consumer<String> warn) {
        String trimmed = text == null ? "" : text.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        // fromString accepts shortened forms, which would name some other player.
        if (!trimmed.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) {
            warn.accept("config.yml: " + path + ": not a UUID: " + trimmed);
            return null;
        }
        return UUID.fromString(trimmed);
    }

    /** Warns about entries that will never be read. */
    private static void checkIds(ConfigurationSection config, ScareRegistry registry, String section,
                                 boolean scenes, Consumer<String> warn) {
        ConfigurationSection entries = config.getConfigurationSection(section);
        if (entries == null) {
            return;
        }
        for (String id : entries.getKeys(false)) {
            // Lookup is by the exact lower-case id, so that is what the file must use.
            if ((scenes ? registry.sceneIds() : registry.ids()).contains(id)) {
                continue;
            }
            if ((scenes ? registry.ids() : registry.sceneIds()).contains(id)) {
                String right = scenes ? SCARES : SCENES;
                warn.accept("config.yml: '" + section + "." + id + "' is ignored; " + id + " is a "
                        + (scenes ? "quick scare" : "scene") + ", so use '" + right + "." + id + "'");
            } else {
                warn.accept("config.yml: unknown id under '" + section + "': " + id);
            }
        }
    }

    private static int duration(ConfigurationSection config, String path, int otherwise, int min,
                                int max, Consumer<String> warn) {
        if (!config.isSet(path)) {
            return otherwise;
        }
        int wanted = config.getInt(path, otherwise);
        int duration = clamp(wanted, min, max);
        if (duration != wanted) {
            warn.accept("config.yml: " + path + " must be " + min + "-" + max + "; using "
                    + duration);
        }
        return duration;
    }

    private static ScarePlan readPlan(ConfigurationSection config, Scare scare, int slowness,
                                      boolean darkness, Consumer<String> warn) {
        String base = SCARES + "." + scare.id() + ".";
        int duration = duration(config, base + "duration-ticks", scare.defaultDurationTicks(),
                scare.minDurationTicks(), scare.maxDurationTicks(), warn);
        List<SoundCue> sounds = scare.defaultSounds();
        boolean custom = false;
        if (config.isSet(base + "sounds")) {
            if (config.isList(base + "sounds")) {
                sounds = readSounds(config.getMapList(base + "sounds"), scare, duration, warn);
                custom = true;
            } else {
                warn.accept("config.yml: " + base + "sounds must be a list; using the defaults");
            }
        }
        int lastTick = duration - 1;
        sounds = sounds.stream().filter(cue -> cue.tick() <= lastTick).toList();
        return new ScarePlan(scare, duration, sounds, custom, slowness, darkness);
    }

    private static List<SoundCue> readSounds(List<Map<?, ?>> entries, Scare scare, int duration,
                                             Consumer<String> warn) {
        List<SoundCue> sounds = new ArrayList<>();
        for (Map<?, ?> entry : entries) {
            Object name = entry.get("name");
            if (!(name instanceof String text) || text.isBlank() || !Key.parseable(text)) {
                warn.accept("config.yml: skipping a " + scare.id()
                        + " sound with a missing or invalid name: " + name);
                continue;
            }
            int tick = Math.round(number(entry.get("tick"), scare.hitTick()));
            sounds.add(new SoundCue(clamp(tick, 0, duration - 1), Key.key(text),
                    clamp(number(entry.get("volume"), 1f), 0f, 4f),
                    clamp(number(entry.get("pitch"), 1f), 0.5f, 2f)));
        }
        return List.copyOf(sounds);
    }

    private static float number(Object value, float fallback) {
        return value instanceof Number n && Float.isFinite(n.floatValue()) ? n.floatValue() : fallback;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
