package dev.nightfall.state;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LegacyMigrationTest {

    @TempDir
    Path plugins;

    private Path old() {
        return plugins.resolve(LegacyMigration.LEGACY_FOLDER);
    }

    private Path data() {
        return plugins.resolve("Nightfall");
    }

    @Test
    void nothingHappensWithoutTheOldFolder() throws IOException {
        assertEquals(List.of(), LegacyMigration.run(data()));
        assertFalse(Files.exists(data()));
    }

    @Test
    void snapshotsMoveOverIntactAndTheOriginalsAreKeptAside() throws IOException {
        Files.createDirectories(old().resolve("snapshots"));
        byte[] bytes = "format: 1\nitems: abc\n".getBytes(StandardCharsets.UTF_8);
        String name = "bdbaa8b6-7f11-49f3-b968-f1eb7ea3a263.yml";
        Files.write(old().resolve("snapshots").resolve(name), bytes);

        List<String> report = LegacyMigration.run(data());

        assertArrayEquals(bytes, Files.readAllBytes(data().resolve("snapshots").resolve(name)));
        assertArrayEquals(bytes,
                Files.readAllBytes(old().resolve("snapshots-migrated").resolve(name)));
        assertFalse(Files.exists(old().resolve("snapshots").resolve(name)));
        assertEquals(1, report.size(), report.toString());
        // Running again changes nothing.
        assertEquals(List.of(), LegacyMigration.run(data()));
    }

    @Test
    void aSnapshotAlreadyInTheNewFolderIsNeverOverwritten() throws IOException {
        String name = "f17d0ff9-d2a5-4df0-bc88-83a995af2121.yml";
        Files.createDirectories(old().resolve("snapshots"));
        Files.createDirectories(data().resolve("snapshots"));
        Files.writeString(old().resolve("snapshots").resolve(name), "old");
        Files.writeString(data().resolve("snapshots").resolve(name), "new");

        List<String> report = LegacyMigration.run(data());

        assertEquals("new", Files.readString(data().resolve("snapshots").resolve(name)));
        assertEquals("old", Files.readString(old().resolve("snapshots").resolve(name)));
        assertTrue(report.getFirst().startsWith("kept"), report.toString());
    }

    @Test
    void theOldConfigIsCopiedOnlyIfThereIsNoNewOne() throws IOException {
        Files.createDirectories(old());
        Files.writeString(old().resolve("config.yml"), "cooldown-seconds: 5\n");
        LegacyMigration.run(data());
        assertEquals("cooldown-seconds: 5\n", Files.readString(data().resolve("config.yml")));

        Files.writeString(data().resolve("config.yml"), "cooldown-seconds: 9\n");
        LegacyMigration.run(data());
        assertEquals("cooldown-seconds: 9\n", Files.readString(data().resolve("config.yml")));
        assertTrue(Files.exists(old().resolve("config.yml")), "never deleted");
    }
}
