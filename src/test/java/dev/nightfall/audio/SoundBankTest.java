package dev.nightfall.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.nightfall.pack.FigureKind;
import dev.nightfall.pack.Overlay;
import dev.nightfall.pack.PackTracker;
import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.classfile.constantpool.StringEntry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class SoundBankTest {

    @Test
    void thePackSoundIdsAreExactlyThePublishedOnes() {
        List<String> ids = Arrays.stream(SoundId.values()).filter(SoundId::isPackSound)
                .map(id -> id.defaultKey().asString()).toList();
        assertEquals(List.of(
                "nightfall:ambient.heartbeat", "nightfall:ambient.breath",
                "nightfall:ambient.creak", "nightfall:ambient.drone",
                "nightfall:ambient.whisper", "nightfall:ambient.scream_distant",
                "nightfall:ambient.footsteps", "nightfall:ambient.door_creak",
                "nightfall:ambient.knock", "nightfall:factory.vent_bang",
                "nightfall:factory.musicbox", "nightfall:factory.giggle",
                "nightfall:scare.sting", "nightfall:scare.scream",
                "nightfall:ambient.door_slam", "nightfall:scare.chase"), ids);
    }

    @Test
    void thePackModelIdsAreExactlyThePublishedOnes() {
        assertEquals(List.of("granny", "plush", "mascot", "faceless", "crawler", "teacher"),
                Arrays.stream(FigureKind.values()).map(k -> k.figureModel().value()).toList());
        for (FigureKind kind : FigureKind.values()) {
            assertEquals("nightfall:" + kind.id() + "_face", kind.faceModel().asString());
        }
        assertEquals(List.of("nightfall:overlay_blood", "nightfall:overlay_scratches",
                        "nightfall:overlay_grime", "nightfall:overlay_vignette",
                        "nightfall:overlay_static", "nightfall:overlay_cracks"),
                Arrays.stream(Overlay.values()).map(o -> o.model().asString()).toList());
    }

    @Test
    void withoutThePackTheVanillaStandInPlays() {
        SoundBank bank = SoundBank.defaults();
        for (SoundId id : SoundId.values()) {
            assertTrue(bank.resolve(id, false, 1f, 1f).stream()
                    .allMatch(l -> l.key().namespace().equals("minecraft")), id.id());
        }
        assertEquals("nightfall:scare.scream",
                bank.resolve(SoundId.SCREAM, true, 1f, 1f).getFirst().key().asString());
        assertEquals(1, bank.resolve(SoundId.SCREAM, true, 1f, 1f).size());
        // A vanilla-only sound is the same with the pack.
        assertEquals(bank.resolve(SoundId.THUNDER, false, 1f, 1f),
                bank.resolve(SoundId.THUNDER, true, 1f, 1f));
    }

    @Test
    void configKeysMayBeVanillaOrCustom() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("sound-keys.ambient.breath", "minecraft:entity.cat.hiss");
        config.set("sound-keys.ambient.knock", "mypack:knock");
        config.set("sound-keys.ambient.creak", "Not A Key");
        List<String> warnings = new ArrayList<>();

        SoundBank bank = SoundBank.from(config, warnings::add);

        for (boolean pack : new boolean[] {true, false}) {
            assertEquals("minecraft:entity.cat.hiss",
                    bank.resolve(SoundId.BREATH, pack, 1f, 1f).getFirst().key().asString());
        }
        assertEquals("mypack:knock",
                bank.resolve(SoundId.KNOCK, true, 1f, 1f).getFirst().key().asString());
        assertEquals(SoundId.KNOCK.fallback(), bank.resolve(SoundId.KNOCK, false, 1f, 1f));
        assertEquals(SoundId.CREAK.defaultKey(), bank.key(SoundId.CREAK));
        assertEquals(1, warnings.size(), warnings.toString());
    }

    @Test
    void pitchStaysInRangeSoTheMusicBoxCanWarpDown() {
        float last = SoundBank.defaults().resolve(SoundId.MUSICBOX, false, 1f, 0.55f)
                .getLast().pitch();
        assertEquals(0.5f, last);
    }

    @Test
    void everyVanillaStandInExistsInThePaperApi() throws IOException {
        Set<String> known = new HashSet<>();
        try (InputStream in = Material.class.getResourceAsStream("/org/bukkit/Sound.class")) {
            for (PoolEntry entry : ClassFile.of().parse(in.readAllBytes()).constantPool()) {
                if (entry instanceof StringEntry text) {
                    known.add(text.stringValue());
                }
            }
        }
        assertTrue(known.contains("entity.warden.roar"));
        for (SoundId id : SoundId.values()) {
            for (SoundId.Layer layer : id.fallback()) {
                assertTrue(known.contains(layer.key().value()), id.id() + " " + layer.key());
            }
        }
    }

    @Test
    void onlyASuccessfullyLoadedPackCountsAndPerPlayer() {
        PackTracker packs = new PackTracker();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID pack = UUID.randomUUID();
        for (String status : new String[] {"ACCEPTED", "DOWNLOADED", "DECLINED",
                "FAILED_DOWNLOAD", "INVALID_URL", "FAILED_RELOAD", "DISCARDED"}) {
            packs.update(a, pack, status);
            assertFalse(packs.hasPack(a), status);
        }
        packs.update(a, pack, PackTracker.LOADED);
        assertTrue(packs.hasPack(a));
        assertFalse(packs.hasPack(b));
        packs.update(a, pack, "DISCARDED");
        assertFalse(packs.hasPack(a));
        packs.update(a, pack, PackTracker.LOADED);
        packs.forget(a);
        assertFalse(packs.hasPack(a));
    }

    @Test
    void theSwitchAndTheRequiredPackIdAreRespected() {
        PackTracker packs = new PackTracker();
        UUID player = UUID.randomUUID();
        UUID ours = UUID.randomUUID();
        packs.update(player, UUID.randomUUID(), PackTracker.LOADED);
        packs.configure(false, null);
        assertFalse(packs.hasPack(player));
        packs.configure(true, ours);
        assertFalse(packs.hasPack(player));
        packs.update(player, ours, PackTracker.LOADED);
        assertTrue(packs.hasPack(player));
        // Another pack failing does not take ours away.
        packs.update(player, UUID.randomUUID(), "DECLINED");
        assertTrue(packs.hasPack(player));
        packs.configure(true, null);
        assertTrue(packs.hasPack(player));
    }
}
