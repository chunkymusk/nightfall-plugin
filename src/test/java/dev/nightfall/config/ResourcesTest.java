package dev.nightfall.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.nightfall.audio.SoundId;
import dev.nightfall.game.SceneDef;
import dev.nightfall.logic.AccessGate;
import dev.nightfall.scare.Scare;
import dev.nightfall.scare.ScareRegistry;
import dev.nightfall.scare.SoundCue;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ResourcesTest {

    private final ScareRegistry registry = ScareRegistry.defaults();
    private final List<String> warnings = new ArrayList<>();

    private static YamlConfiguration resource(String name) throws IOException {
        try (InputStream in = ResourcesTest.class.getResourceAsStream(name)) {
            assertNotNull(in, name);
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                return YamlConfiguration.loadConfiguration(reader);
            }
        }
    }

    private ScareSettings read(YamlConfiguration config) {
        return ScareSettings.from(config, registry, warnings::add);
    }

    private ScarePlan mascot(ScareSettings settings) {
        return settings.plan(registry.find("mascot").orElseThrow());
    }

    private SceneDef scene(String id) {
        return registry.findScene(id).orElseThrow();
    }

    @Test
    void shippedConfigLoadsWithTheBuiltInDefaults() throws IOException {
        YamlConfiguration config = resource("/config.yml");
        ScareSettings s = read(config);

        assertTrue(warnings.isEmpty(), warnings.toString());
        assertEquals(10, s.cooldownSeconds());
        assertEquals(4, s.slownessAmplifier());
        assertTrue(s.blockJumping() && s.darkness() && s.blindnessFlicker() && s.flash());
        assertTrue(s.allowedUuids().isEmpty());
        assertTrue(s.resourcePack(), "the pack switch is on by default");
        assertEquals(null, s.resourcePackId());
        assertFalse(config.isSet("default-target"));
        for (Scare scare : registry.all()) {
            assertEquals(scare.defaultDurationTicks(),
                    config.getInt("scares." + scare.id() + ".duration-ticks"), scare.id());
            assertEquals(scare.defaultSounds(), s.plan(scare).sounds(), scare.id());
            assertFalse(s.plan(scare).customSounds(), scare.id());
        }
        for (String id : registry.sceneIds()) {
            assertEquals(SceneDef.DEFAULT_TICKS,
                    config.getInt("scenes." + id + ".duration-ticks"), id);
            assertEquals(SceneDef.DEFAULT_TICKS, s.sceneDuration(scene(id)), id);
        }
        for (SoundId sound : SoundId.values()) {
            assertEquals(sound.defaultKey(), s.sounds().key(sound));
        }
    }

    @Test
    void everySoundNameIsListedInTheShippedConfig() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/config.yml")) {
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8)
                    .replaceAll("\\R# ", " ");
            for (SoundId sound : SoundId.values()) {
                assertTrue(text.contains(sound.id()), sound.id());
            }
        }
    }

    @Test
    void scenesRunTwentyToThirtyTwoSeconds() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("scenes.granny.duration-ticks", 9000);
        config.set("scenes.factory.duration-ticks", 72);
        config.set("scenes.forest.duration-ticks", 500);

        ScareSettings s = read(config);

        assertEquals(640, s.sceneDuration(scene("granny")));
        assertEquals(400, s.sceneDuration(scene("factory")));
        assertEquals(500, s.sceneDuration(scene("forest")));
        assertEquals(2, warnings.size(), warnings.toString());
    }

    @Test
    void thePackCanBeSwitchedOffAndPinnedToOneId() {
        UUID pack = UUID.randomUUID();
        YamlConfiguration config = new YamlConfiguration();
        config.set("resource-pack.enabled", false);
        config.set("resource-pack.id", pack.toString());

        ScareSettings s = read(config);

        assertFalse(s.resourcePack());
        assertEquals(pack, s.resourcePackId());
    }

    @Test
    void allowedUuidsMustBeFullUuids() {
        UUID friend = UUID.randomUUID();
        YamlConfiguration config = new YamlConfiguration();
        config.set("allowed-uuids", List.of(friend.toString(), "Bree", "1-2-3-4-5", " "));

        ScareSettings s = read(config);

        assertEquals(Set.of(friend), s.allowedUuids());
        assertEquals(2, warnings.size(), warnings.toString());
    }

    @Test
    void entriesInTheWrongSectionAreReportedAndIgnored() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("scares.factory.duration-ticks", 72);
        config.set("scenes.mascot.duration-ticks", 700);

        ScareSettings s = read(config);

        assertEquals(SceneDef.DEFAULT_TICKS, s.sceneDuration(scene("factory")));
        assertEquals(mascot(s).scare().defaultDurationTicks(), mascot(s).durationTicks());
        assertEquals(2, warnings.size(), warnings.toString());
    }

    @Test
    void theShortGrannyAndTheHouseSceneAreConfiguredSeparately() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("scares.granny.duration-ticks", 90);
        config.set("scenes.granny.duration-ticks", 600);
        ScareSettings s = read(config);

        assertEquals(90, s.plan(registry.find("granny").orElseThrow()).durationTicks());
        assertEquals(600, s.sceneDuration(scene("granny")));
        assertTrue(warnings.isEmpty(), warnings.toString());
    }

    @Test
    void scareSectionsOverrideDurationAndSounds() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("scares.mascot.duration-ticks", 90);
        config.set("scares.mascot.sounds", List.of(
                Map.of("name", "entity.warden.roar"),
                Map.of("name", "minecraft:ambient.cave", "tick", 0, "pitch", 0.6),
                Map.of("name", "minecraft:entity.ghast.scream", "tick", 500)));

        ScarePlan plan = mascot(read(config));

        assertEquals(90, plan.durationTicks());
        assertTrue(plan.customSounds());
        assertEquals(List.of(plan.scare().hitTick(), 0, 89),
                plan.sounds().stream().map(SoundCue::tick).toList());
        assertEquals(0.6f, plan.sounds().get(1).pitch());
        assertTrue(warnings.isEmpty(), warnings.toString());
    }

    @Test
    void anEmptySoundListSilencesOneScare() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("scares.mascot.sounds", List.of());
        ScarePlan plan = mascot(read(config));
        assertTrue(plan.sounds().isEmpty() && plan.customSounds());
    }

    @Test
    void badValuesAreClampedOrSkipped() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("cooldown-seconds", -4);
        config.set("effects.slowness-amplifier", -9);
        config.set("scares.mascot.duration-ticks", 100_000);
        config.set("scares.mascot.sounds", List.of(
                Map.of("name", "Not A Key!"),
                Map.of("volume", 1.0),
                Map.of("name", "entity.warden.roar", "volume", -1, "pitch", 9)));
        config.set("scares.nobody.duration-ticks", 40);

        ScareSettings s = read(config);

        assertEquals(0, s.cooldownSeconds());
        assertEquals(-1, s.slownessAmplifier());
        ScarePlan plan = mascot(s);
        assertEquals(plan.scare().maxDurationTicks(), plan.durationTicks());
        assertEquals(1, plan.sounds().size());
        assertEquals(0f, plan.sounds().get(0).volume());
        assertEquals(2f, plan.sounds().get(0).pitch());
        // Unknown scare, clamped duration and two bad sounds.
        assertEquals(4, warnings.size(), warnings.toString());
    }

    @Test
    void aTooShortDurationKeepsTheHit() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("scares.mascot.duration-ticks", 1);
        ScarePlan plan = mascot(read(config));
        assertEquals(plan.scare().minDurationTicks(), plan.durationTicks());
    }

    /** Defaults merged in from the jar must not count as the server owner's overrides. */
    @Test
    void jarDefaultsAreNotTreatedAsOverrides() throws IOException {
        YamlConfiguration config = new YamlConfiguration();
        YamlConfiguration defaults = resource("/config.yml");
        defaults.set("scares.mascot.duration-ticks", 123);
        config.setDefaults(defaults);

        ScarePlan plan = mascot(read(config));

        assertEquals(plan.scare().defaultDurationTicks(), plan.durationTicks());
    }

    @Test
    void pluginYmlDeclaresVersionCommandsAliasAndOpPermission() throws IOException {
        YamlConfiguration yml = resource("/plugin.yml");
        assertEquals("Nightfall", yml.getString("name"));
        assertEquals("1.3.0", yml.getString("version"));
        assertEquals("Nightfall", yml.getString("name"));
        assertEquals("26.3", yml.getString("api-version"));
        assertEquals("dev.nightfall.NightfallPlugin", yml.getString("main"));
        var commands = yml.getConfigurationSection("commands");
        assertNotNull(commands);
        assertEquals(Set.of("sc", "fnaf"), commands.getKeys(false));
        assertEquals(List.of("animatronic"), yml.getStringList("commands.fnaf.aliases"));
        for (String command : commands.getKeys(false)) {
            assertEquals(AccessGate.PERMISSION, yml.getString("commands." + command + ".permission"));
        }
        String usage = yml.getString("commands.sc.usage", "");
        registry.ids().forEach(id -> assertTrue(usage.contains(id), "usage is missing " + id));
        registry.sceneIds().forEach(id -> assertTrue(usage.contains(id), "usage is missing " + id));
        for (String form : List.of("/sc [scare] [player]", "/sc scene [name] [player]",
                "/sc stop [player]", "/sc cleanup [radius|all]", "/sc reload", "@s")) {
            assertTrue(usage.contains(form), "usage is missing " + form);
        }
        // Permission names contain dots, so walk the section instead of using a path.
        var permissions = yml.getConfigurationSection("permissions");
        assertNotNull(permissions);
        assertEquals("op", permissions.getString(AccessGate.PERMISSION + ".default"));
    }
}
