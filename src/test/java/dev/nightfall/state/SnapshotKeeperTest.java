package dev.nightfall.state;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.nightfall.state.SnapshotKeeper.Restore;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The exit paths of a scene against a fake player: what is on the player, what the server has saved
 * of them, and what is in the snapshot file.
 */
class SnapshotKeeperTest {

    private static final UUID PLAYER = UUID.randomUUID();
    private static final String HOME = "world 12.5 64.0 -3.25 yaw 91.5 pitch -12.0";
    private static final String ITEMS = "sword, 12 bread, boots, shield";

    @TempDir
    Path folder;

    /** What a server keeps of a player. Copied when saved. */
    private record Data(String items, String extras, int level, double health, String mode,
                        List<PlayerSnapshot.Effect> effects, String where, UUID stripped,
                        UUID restored) {
    }

    private static final class FakePlayer implements Subject {
        String items = ITEMS;
        String extras = "diamond on cursor";
        int level = 31;
        double health = 13.5;
        String mode = "SURVIVAL";
        List<PlayerSnapshot.Effect> effects = List.of(new PlayerSnapshot.Effect(
                "minecraft:speed", 1, 600, false, true, true,
                new PlayerSnapshot.Effect("minecraft:speed", 0, -1, true, false, true, null)));
        String where = HOME;
        UUID stripped;
        UUID restored;
        Data saved = data();
        boolean teleportWorks = true;
        double maxHealth = 20;
        boolean failStrip;
        boolean failSave;
        final List<String> acquired = new ArrayList<>();

        Data data() {
            return new Data(items, extras, level, health, mode, effects, where, stripped, restored);
        }

        /** The server crashes and the player comes back as last saved. */
        void crash() {
            items = saved.items();
            extras = saved.extras();
            level = saved.level();
            health = saved.health();
            mode = saved.mode();
            effects = saved.effects();
            where = saved.where();
            stripped = saved.stripped();
            restored = saved.restored();
        }

        void assertBackToNormal() {
            assertEquals(ITEMS, items);
            assertEquals("diamond on cursor", extras);
            assertEquals(31, level);
            assertEquals(13.5, health);
            assertEquals("SURVIVAL", mode);
            assertEquals(2, depth(effects.getFirst()));
            assertEquals(HOME, where);
        }

        private static int depth(PlayerSnapshot.Effect effect) {
            return effect == null ? 0 : 1 + depth(effect.hidden());
        }

        void enterMaps() {
            where = "nightfall_maps";
        }

        @Override
        public UUID id() {
            return PLAYER;
        }

        @Override
        public PlayerSnapshot capture(UUID snapshotId) {
            return new PlayerSnapshot(snapshotId, PLAYER,
                    new PlayerSnapshot.Place(new UUID(1, 2), where, 12.5, 64, -3.25, 91.5f, -12f,
                            0.1, -0.2, 0.3, 2.5f),
                    mode, items.getBytes(StandardCharsets.UTF_8),
                    extras.getBytes(StandardCharsets.UTF_8), 4,
                    new PlayerSnapshot.Experience(level, 0.25f, 1500),
                    new PlayerSnapshot.Vitals(health, 3, 17, 4.5f, 1.25f, -20, 280, 0),
                    new PlayerSnapshot.Abilities(false, false, false), effects);
        }

        @Override
        public void strip(UUID snapshotId) {
            items = "";
            extras = "";
            level = 0;
            health = 20;
            mode = "ADVENTURE";
            effects = List.of();
            stripped = snapshotId;
            if (failStrip) {
                throw new IllegalStateException("half stripped");
            }
        }

        @Override
        public boolean returnTo(PlayerSnapshot snapshot) {
            if (teleportWorks) {
                where = HOME;
            }
            return teleportWorks;
        }

        @Override
        public boolean inMaps() {
            return where.equals("nightfall_maps");
        }

        @Override
        public void applyState(PlayerSnapshot snapshot) {
            if (snapshot.id().equals(stripped) && !items.isEmpty()) {
                acquired.add(items);
            }
            items = new String(snapshot.contents(), StandardCharsets.UTF_8);
            extras = new String(snapshot.extras(), StandardCharsets.UTF_8);
            level = snapshot.experience().level();
            mode = snapshot.gameMode();
            effects = snapshot.effects();
            stripped = null;
        }

        @Override
        public boolean applyHealth(PlayerSnapshot snapshot) {
            health = Math.min(maxHealth, snapshot.vitals().health());
            return health == snapshot.vitals().health();
        }

        @Override
        public UUID restoredMarker() {
            return restored;
        }

        @Override
        public void markRestored(UUID snapshotId) {
            restored = snapshotId;
        }

        @Override
        public void save() {
            if (failSave) {
                throw new IllegalStateException("disk full");
            }
            saved = data();
        }
    }

    private SnapshotKeeper keeper() {
        Logger quiet = Logger.getAnonymousLogger();
        quiet.setUseParentHandlers(false);
        // A new keeper and store, as after a restart: only the files carry over.
        return new SnapshotKeeper(new SnapshotStore(folder.resolve("snapshots")), quiet);
    }

    private FakePlayer inAScene(SnapshotKeeper keeper) {
        FakePlayer player = new FakePlayer();
        assertTrue(keeper.take(player));
        player.enterMaps();
        assertEquals("", player.items);
        assertEquals("", player.extras);
        assertTrue(keeper.isPending(PLAYER));
        return player;
    }

    /** Natural end, /sc stop, cleanup and a plugin disable all use this one restore. */
    @Test
    void endStopAndDisableGiveEverythingBackAndDeleteTheFile() {
        SnapshotKeeper keeper = keeper();
        FakePlayer player = inAScene(keeper);

        assertEquals(Restore.DONE, keeper.restore(player));

        player.assertBackToNormal();
        assertEquals(ITEMS, player.saved.items());
        assertFalse(keeper.isPending(PLAYER));
        assertEquals(Restore.NOTHING, keeper.restore(player));
    }

    @Test
    void quitKeepsTheFileAndRejoinAppliesItAgain() {
        SnapshotKeeper keeper = keeper();
        FakePlayer player = inAScene(keeper);

        keeper.restoreOnQuit(player);
        player.assertBackToNormal();
        assertTrue(keeper.isPending(PLAYER), "deleted before the server had saved the quit");

        // Even if the server lost the quit save, the join puts it right.
        player.items = "";
        player.where = "nightfall_maps";
        assertEquals(Restore.DONE, keeper().restore(player));
        player.assertBackToNormal();
        assertFalse(keeper.isPending(PLAYER));
        assertTrue(player.acquired.isEmpty(), "the restored items were counted twice");
    }

    @Test
    void aNormalRejoinAfterAQuitDoesNotDuplicateItems() {
        SnapshotKeeper keeper = keeper();
        FakePlayer player = inAScene(keeper);
        keeper.restoreOnQuit(player);

        assertEquals(Restore.DONE, keeper().restore(player));

        player.assertBackToNormal();
        assertTrue(player.acquired.isEmpty());
    }

    @Test
    void aCrashDuringTheSceneIsRestoredFromDiskAfterRestart() {
        FakePlayer player = inAScene(keeper());
        player.save(); // an autosave caught them stripped
        player.crash();

        assertEquals(Restore.DONE, keeper().restore(player));

        player.assertBackToNormal();
        assertFalse(keeper().isPending(PLAYER));
    }

    @Test
    void aCrashBeforeTheStrippedPlayerWasSavedIsHarmless() {
        FakePlayer player = inAScene(keeper());
        player.crash(); // comes back with the old inventory

        assertEquals(Restore.DONE, keeper().restore(player));

        player.assertBackToNormal();
        assertTrue(player.acquired.isEmpty());
    }

    @Test
    void aFileLeftAfterASavedRestoreIsNotAppliedAgain() throws IOException {
        SnapshotKeeper keeper = keeper();
        FakePlayer player = inAScene(keeper);
        Path file = folder.resolve("snapshots").resolve(PLAYER + ".yml");
        byte[] copy = Files.readAllBytes(file);
        keeper.restore(player);
        Files.write(file, copy); // as if the delete had been lost
        player.items = "things gathered since";

        assertEquals(Restore.DONE, keeper().restore(player));

        assertEquals("things gathered since", player.items);
        assertFalse(keeper.isPending(PLAYER));
    }

    @Test
    void aFailedTeleportStillReturnsItemsOnceAndRetriesOnlyTheTeleport() {
        SnapshotKeeper keeper = keeper();
        FakePlayer player = inAScene(keeper);
        player.teleportWorks = false;

        assertEquals(Restore.PENDING, keeper.restore(player));
        assertEquals(ITEMS, player.items);
        player.items = "changed after the restore";

        player.teleportWorks = true;
        assertEquals(Restore.DONE, keeper.restore(player));
        assertEquals(HOME, player.where);
        assertEquals("changed after the restore", player.items);
    }

    @Test
    void healthAboveTheCurrentMaximumIsFinishedLater() {
        SnapshotKeeper keeper = keeper();
        FakePlayer player = inAScene(keeper);
        player.maxHealth = 10;

        assertEquals(Restore.PENDING, keeper.restore(player));
        player.maxHealth = 20; // armour modifiers have applied
        assertEquals(Restore.DONE, keeper.restore(player));
        assertEquals(13.5, player.health);
    }

    @Test
    void outstandingHealthCanBeSettled() {
        SnapshotKeeper keeper = keeper();
        FakePlayer player = inAScene(keeper);
        player.maxHealth = 10;
        keeper.restore(player);

        keeper.settleHealth(player);

        assertFalse(keeper.isPending(PLAYER));
        assertEquals(ITEMS, player.items);
    }

    @Test
    void aSecondSceneNeverOverwritesAnUnrestoredSnapshot() {
        SnapshotKeeper keeper = keeper();
        FakePlayer player = inAScene(keeper);

        assertFalse(keeper.take(player));

        keeper.restore(player);
        player.assertBackToNormal();
    }

    @Test
    void nothingIsTakenIfTheSnapshotCannotBeWritten() throws IOException {
        Files.writeString(folder.resolve("snapshots"), "a file where the folder should be");
        FakePlayer player = new FakePlayer();

        assertFalse(keeper().take(player));

        player.assertBackToNormal();
    }

    @Test
    void aHalfFinishedStripIsUndone() {
        FakePlayer player = new FakePlayer();
        player.failStrip = true;

        assertFalse(keeper().take(player));

        player.assertBackToNormal();
    }

    @Test
    void aFailedSaveKeepsTheFile() {
        SnapshotKeeper keeper = keeper();
        FakePlayer player = inAScene(keeper);
        player.failSave = true;

        assertEquals(Restore.FAILED, keeper.restore(player));

        assertTrue(keeper.isPending(PLAYER));
    }

    @Test
    void anUnreadableFileIsKept() throws IOException {
        SnapshotKeeper keeper = keeper();
        FakePlayer player = inAScene(keeper);
        Path file = folder.resolve("snapshots").resolve(PLAYER + ".yml");
        Files.writeString(file, "format: 1\nid: nonsense");

        assertEquals(Restore.FAILED, keeper.restore(player));
        assertFalse(keeper.take(player));

        assertEquals("format: 1\nid: nonsense", Files.readString(file));
    }

    @Test
    void itemsThatArrivedDuringTheSceneAreKept() {
        SnapshotKeeper keeper = keeper();
        FakePlayer player = inAScene(keeper);
        player.items = "given by an admin";

        keeper.restore(player);

        assertEquals(List.of("given by an admin"), player.acquired);
        assertEquals(ITEMS, player.items);
    }

    @Test
    void everyFieldSurvivesTheRoundTripToDisk() throws IOException {
        SnapshotStore store = new SnapshotStore(folder.resolve("round"));
        PlayerSnapshot written = new FakePlayer().capture(UUID.randomUUID());
        store.create(written);

        PlayerSnapshot read = store.load(PLAYER).orElseThrow().snapshot();

        assertEquals(written.id(), read.id());
        assertEquals(written.place(), read.place());
        assertEquals(written.gameMode(), read.gameMode());
        assertArrayEquals(written.contents(), read.contents());
        assertArrayEquals(written.extras(), read.extras());
        assertEquals(written.heldSlot(), read.heldSlot());
        assertEquals(written.experience(), read.experience());
        assertEquals(written.vitals(), read.vitals());
        assertEquals(written.abilities(), read.abilities());
        assertEquals(written.effects(), read.effects());
        assertEquals(List.of(PLAYER), store.players());
        assertThrows(IOException.class, () -> store.create(written));
    }
}
