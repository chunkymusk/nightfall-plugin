package dev.nightfall.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.nightfall.audio.SoundBank;
import dev.nightfall.audio.SoundId;
import dev.nightfall.scare.Scare;
import dev.nightfall.scare.ScareRegistry;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.sound.SoundStop;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.title.TitlePart;
import org.junit.jupiter.api.Test;

/** Sounds, the wordless flash, and the rule that scenes write nothing. */
class PresentationTest {

    private static final class Listener implements Audience {
        private final List<String> played = new ArrayList<>();
        private final List<String> stopped = new ArrayList<>();

        @Override
        public void playSound(Sound sound, Sound.Emitter emitter) {
            played.add(sound.name().asString());
        }

        @Override
        public void playSound(Sound sound, double x, double y, double z) {
            played.add(sound.name().asString() + " at " + x);
        }

        @Override
        public void stopSound(SoundStop stop) {
            assertEquals(Sound.Source.MASTER, stop.source());
            stopped.add(stop.sound().asString());
        }
    }

    @Test
    void delayedLayersPlayOnTheirTickAndOnlyPlayedSoundsAreStoppedOnce() {
        Listener listener = new Listener();
        AudioOut audio = new AudioOut(listener, SoundBank.defaults(), false);

        audio.play(SoundId.BREATH, null, 1f, 1f);
        assertEquals(1, listener.played.size());
        for (int tick = 0; tick < 14; tick++) {
            audio.tick();
        }
        assertEquals(2, listener.played.size());
        audio.raw(Key.key("minecraft:ambient.cave"), null, 1f, 1f);
        audio.stop();
        audio.stop();

        assertEquals(List.of("minecraft:entity.warden.sniff", "minecraft:ambient.cave"),
                listener.stopped);
    }

    @Test
    void nothingPlaysAfterTheStopNotEvenWhatWasWaiting() {
        Listener listener = new Listener();
        AudioOut audio = new AudioOut(listener, SoundBank.defaults(), false);
        audio.play(SoundId.MUSICBOX, null, 1f, 1f);
        audio.stop();
        int heard = listener.played.size();

        for (int tick = 0; tick < 80; tick++) {
            audio.tick();
        }
        audio.play(SoundId.SCREAM, null, 1f, 1f);

        assertEquals(heard, listener.played.size());
    }

    @Test
    void aListenerWithThePackGetsThePackKey() {
        Listener listener = new Listener();
        new AudioOut(listener, SoundBank.defaults(), true).play(SoundId.GIGGLE, null, 1f, 1f);
        assertEquals(List.of("nightfall:factory.giggle"), listener.played);
    }

    /** Records what reaches the screen. */
    private static String shown(Title title) {
        PlainTextComponentSerializer plain = PlainTextComponentSerializer.plainText();
        Component top = title.title();
        Component bottom = title.subtitle();
        return plain.serialize(top) + plain.serialize(bottom);
    }

    @Test
    void theQuickScareFlashIsTwoFramesOfBarsWithoutAnyWords() {
        Scare scare = ScareRegistry.defaults().find("mascot").orElseThrow();
        List<Integer> ticks = new ArrayList<>();
        for (int tick = 0; tick < 100; tick++) {
            var title = TitleFlash.frame(scare.hitTick(), tick);
            if (title.isPresent()) {
                ticks.add(tick);
                assertTrue(shown(title.get()).chars().allMatch(c -> c == '█'));
            }
        }
        int first = scare.hitTick() + TitleFlash.DELAY;
        assertEquals(List.of(first, first + 3), ticks);
    }

    @Test
    void movingThingsGlideForTwoToFiveTicks() {
        for (int ticks : new int[] {ModelFigure.GLIDE_TICKS, FaceActor.GLIDE_TICKS}) {
            assertTrue(ticks >= 2 && ticks <= 5, String.valueOf(ticks));
        }
    }

    /** Nothing a scene runs through may write to a screen or chat. */
    @Test
    void noSceneCodeSendsTextTitlesBarsOrMessages() throws IOException {
        List<String> writes = List.of("sendMessage", "sendActionBar", "showTitle",
                "sendTitlePart", "showBossBar", "sendPlayerListHeader", "sendTitle", "broadcast");
        List<Path> sceneCode = new ArrayList<>();
        Path root = Path.of("src/main/java/dev/nightfall");
        for (String folder : List.of("game", "map", "figure", "state", "audio", "pack")) {
            try (Stream<Path> files = Files.list(root.resolve(folder))) {
                files.forEach(sceneCode::add);
            }
        }
        for (String file : List.of("SceneRun", "SceneManager", "SceneListener", "MapsWorld",
                "MapsWorldListener", "FaceActor", "AudioOut", "BukkitSubject", "Sprites")) {
            sceneCode.add(root.resolve("runtime/" + file + ".java"));
        }
        assertTrue(sceneCode.size() > 30);
        for (Path file : sceneCode) {
            String source = Files.readString(file, StandardCharsets.UTF_8);
            writes.forEach(call -> assertTrue(!source.contains(call + "("),
                    file.getFileName() + " calls " + call));
        }
    }
}
