package dev.nightfall.scare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.nightfall.game.SceneDef;
import dev.nightfall.game.Scenes;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ScareRegistryTest {

    private static final List<String> IDS =
            List.of("mascot", "granny", "faceless", "teacher", "plush", "crawler");
    private static final List<String> SCENE_IDS =
            List.of("granny", "factory", "forest", "hospital");

    private final ScareRegistry registry = ScareRegistry.defaults();

    @Test
    void quickScaresAndScenesAreSeparate() {
        assertEquals(IDS, registry.ids());
        assertEquals(SCENE_IDS, registry.sceneIds());
        for (String id : SCENE_IDS) {
            SceneDef scene = registry.findScene(id).orElseThrow();
            assertSame(scene, registry.findScene(id.toUpperCase(Locale.ROOT)).orElseThrow());
        }
        for (String id : IDS) {
            assertTrue(registry.find(id).orElseThrow().defaultDurationTicks() <= 80, id);
        }
        assertTrue(registry.find("factory").isEmpty());
        assertTrue(registry.findScene("mascot").isEmpty());
    }

    @Test
    void grannyIsBothTheShortLungeAndTheHouseScene() {
        Scare lunge = registry.find("granny").orElseThrow();
        assertTrue(lunge instanceof GrannyScare);
        assertEquals(72, lunge.defaultDurationTicks());
        assertEquals("Granny's House", registry.findScene("granny").orElseThrow().displayName());
    }

    /** Each scene borrows the face of the quick scare with its creature's name. */
    @Test
    void everySceneCreatureHasAQuickScareForItsFace() {
        for (String id : SCENE_IDS) {
            String creature = registry.findScene(id).orElseThrow().figure().id();
            assertTrue(registry.find(creature).isPresent(), id + " " + creature);
        }
    }

    @Test
    void allListsTheQuickScaresInOrder() {
        assertEquals(IDS, registry.all().stream().map(Scare::id).toList());
        registry.all().forEach(s -> assertTrue(!s.displayName().isBlank()));
    }

    @Test
    void lookupIgnoresCase() {
        Scare mascot = registry.find("mascot").orElseThrow();
        assertSame(mascot, registry.find("MASCOT").orElseThrow());
        assertSame(mascot, registry.find("MaScOt").orElseThrow());
    }

    @Test
    void unknownIdsAreEmpty() {
        for (String id : new String[] {"", "steve", "mascot ", "reload", "stop", "scene",
                "cleanup", "fred"}) {
            assertTrue(registry.find(id).isEmpty(), id);
            assertTrue(registry.findScene(id).isEmpty(), id);
        }
    }

    @Test
    void randomPicksOnlyQuickScaresAndRandomSceneOnlyScenes() {
        Random random = new Random(7);
        Set<String> quick = new HashSet<>();
        Set<String> scenes = new HashSet<>();
        for (int i = 0; i < 500; i++) {
            Scare scare = registry.random(random);
            assertSame(scare, registry.find(scare.id()).orElseThrow());
            quick.add(scare.id());
            SceneDef scene = registry.randomScene(random);
            assertSame(scene, registry.findScene(scene.id()).orElseThrow());
            scenes.add(scene.id());
        }
        assertEquals(Set.copyOf(IDS), quick);
        assertEquals(Set.copyOf(SCENE_IDS), scenes);
    }

    @Test
    void duplicatesAndAnEmptyRegistryFailCleanly() {
        assertThrows(IllegalArgumentException.class, () -> registry.register(new MascotScare()));
        assertThrows(IllegalArgumentException.class,
                () -> registry.register(Scenes.all().getFirst()));
        assertThrows(IllegalStateException.class, () -> new ScareRegistry().random(new Random()));
        assertThrows(IllegalStateException.class,
                () -> new ScareRegistry().randomScene(new Random()));
    }
}
