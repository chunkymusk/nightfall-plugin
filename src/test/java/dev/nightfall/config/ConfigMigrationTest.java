package dev.nightfall.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.nightfall.game.SceneDef;
import dev.nightfall.scare.ScareRegistry;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ConfigMigrationTest {

    /** The parts of a 1.2.0 config.yml that changed. */
    private static final String VERSION_TWO = """
            config-version: 2
            cooldown-seconds: 30
            default-target: Bree
            title:
              flash: false
              enabled: true
              text: "<red>BOO!</red>"
              subtitle: "<gray>Sleep tight.</gray>"
              stay-ticks: 20
            scares:
              mascot:
                duration-ticks: 66
                flash-text: "RAAAH"
              granny:
                duration-ticks: 90
            scenes:
              granny:
                duration-ticks: 900
                slowness-amplifier: 1
                darkness: false
              factory:
                duration-ticks: 1100
                sounds: []
            """;

    private final ScareRegistry registry = ScareRegistry.defaults();
    private final List<String> warnings = new ArrayList<>();

    private static YamlConfiguration yaml(String text) throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(text);
        return config;
    }

    @Test
    void aVersionTwoFileLosesTextAndTheDefaultTarget() throws InvalidConfigurationException {
        YamlConfiguration config = yaml(VERSION_TWO);

        assertFalse(ConfigMigration.upgrade(config, registry).isEmpty());
        // What is written to disk reads back the same.
        YamlConfiguration saved = yaml(config.saveToString());

        for (String gone : List.of("default-target", "title.enabled", "title.text",
                "title.subtitle", "title.stay-ticks", "scares.mascot.flash-text",
                "scenes.granny.slowness-amplifier", "scenes.granny.darkness",
                "scenes.factory.sounds")) {
            assertFalse(saved.isSet(gone), gone);
        }
        ScareSettings s = ScareSettings.from(saved, registry, warnings::add);
        assertTrue(warnings.isEmpty(), warnings.toString());
        assertEquals(30, s.cooldownSeconds());
        assertFalse(s.flash(), "the owner's flash choice is kept");
        assertEquals(66, s.plan(registry.find("mascot").orElseThrow()).durationTicks());
        assertEquals(90, s.plan(registry.find("granny").orElseThrow()).durationTicks());
        assertTrue(s.resourcePack());
        assertTrue(s.allowedUuids().isEmpty());
        for (SceneDef scene : registry.sceneIds().stream()
                .map(id -> registry.findScene(id).orElseThrow()).toList()) {
            assertEquals(SceneDef.DEFAULT_TICKS, s.sceneDuration(scene), scene.id());
        }
    }

    @Test
    void anUnversionedFileGainsTheShortGranny() throws InvalidConfigurationException {
        YamlConfiguration config = yaml("cooldown-seconds: 5");

        ConfigMigration.upgrade(config, registry);

        assertEquals(72, config.getInt("scares.granny.duration-ticks"));
        assertEquals(ConfigMigration.VERSION, config.getInt(ConfigMigration.VERSION_KEY));
    }

    @Test
    void upgradingHappensOnce() throws InvalidConfigurationException {
        YamlConfiguration config = yaml(VERSION_TWO);
        ConfigMigration.upgrade(config, registry);
        // A later, deliberate edit is the owner's business: it is clamped when read, not rewritten.
        config.set("scenes.forest.duration-ticks", 300);

        assertEquals(List.of(), ConfigMigration.upgrade(config, registry));
        assertEquals(300, config.getInt("scenes.forest.duration-ticks"));
        ScareSettings s = ScareSettings.from(config, registry, warnings::add);
        assertEquals(SceneDef.MIN_TICKS,
                s.sceneDuration(registry.findScene("forest").orElseThrow()));
        assertEquals(1, warnings.size(), warnings.toString());
    }

    @Test
    void theShippedFileNeedsNoUpgrade() throws IOException, InvalidConfigurationException {
        try (InputStream in = getClass().getResourceAsStream("/config.yml")) {
            YamlConfiguration shipped = yaml(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            assertEquals(ConfigMigration.VERSION, shipped.getInt(ConfigMigration.VERSION_KEY));
            assertEquals(List.of(), ConfigMigration.upgrade(shipped, registry));
        }
    }

    @Test
    void aVersionThreeFileGetsShortScenesAndTheRenamedScares()
            throws InvalidConfigurationException {
        YamlConfiguration config = yaml("""
                config-version: 3
                cooldown-seconds: 7
                scares:
                  freddy:
                    duration-ticks: 66
                  huggy:
                    duration-ticks: 70
                scenes:
                  granny:
                    duration-ticks: 1800
                """);
        List<String> changes = ConfigMigration.upgrade(config, ScareRegistry.defaults());
        assertFalse(changes.isEmpty());
        assertEquals(4, config.getInt(ConfigMigration.VERSION_KEY));
        assertEquals(66, config.getInt("scares.mascot.duration-ticks"));
        assertEquals(70, config.getInt("scares.plush.duration-ticks"));
        assertFalse(config.isSet("scares.freddy"));
        assertFalse(config.isSet("scares.huggy"));
        assertEquals(SceneDef.DEFAULT_TICKS, config.getInt("scenes.granny.duration-ticks"));
        assertEquals(7, config.getInt("cooldown-seconds"));
    }
}
