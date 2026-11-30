package dev.nightfall.state;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Brings over what the plugin's earlier releases left in their own folder: inventory snapshots
 * still waiting to be restored, and the config. Nothing is ever deleted. A snapshot is copied,
 * read back and compared, and only then is the original moved aside into
 * {@code snapshots-migrated}; if the new folder already has one for the same player, both are
 * kept and the old one is left where it is for an admin to look at.
 */
public final class LegacyMigration {

    /** The folder name of the plugin's releases before it was named Nightfall. */
    public static final String LEGACY_FOLDER = "ToeJumpscare";

    private LegacyMigration() {
    }

    /**
     * @param dataFolder this plugin's folder, {@code plugins/Nightfall}
     * @return what was done and what needs a look, for the log
     */
    public static List<String> run(Path dataFolder) throws IOException {
        List<String> report = new ArrayList<>();
        Path old = dataFolder.resolveSibling(LEGACY_FOLDER);
        if (!Files.isDirectory(old)) {
            return report;
        }
        Files.createDirectories(dataFolder);
        Path oldConfig = old.resolve("config.yml");
        Path config = dataFolder.resolve("config.yml");
        if (Files.isRegularFile(oldConfig) && Files.notExists(config)) {
            Files.copy(oldConfig, config);
            report.add("copied config.yml from " + LEGACY_FOLDER);
        }
        Path from = old.resolve("snapshots");
        if (!Files.isDirectory(from)) {
            return report;
        }
        Path to = dataFolder.resolve("snapshots");
        Path aside = old.resolve("snapshots-migrated");
        try (DirectoryStream<Path> files = Files.newDirectoryStream(from, "*.yml")) {
            for (Path file : files) {
                Path target = to.resolve(file.getFileName());
                if (Files.exists(target)) {
                    report.add("kept " + file + ": a snapshot for the same player already exists"
                            + " in the new folder; check both before deleting either");
                    continue;
                }
                Files.createDirectories(to);
                Path partial = to.resolve(file.getFileName() + ".migrating");
                Files.copy(file, partial, StandardCopyOption.REPLACE_EXISTING);
                if (!Arrays.equals(Files.readAllBytes(file), Files.readAllBytes(partial))) {
                    Files.delete(partial);
                    report.add("could not copy " + file + " intact; left where it is");
                    continue;
                }
                Files.move(partial, target, StandardCopyOption.ATOMIC_MOVE);
                Files.createDirectories(aside);
                Files.move(file, aside.resolve(file.getFileName()),
                        StandardCopyOption.REPLACE_EXISTING);
                report.add("moved snapshot " + file.getFileName() + " from " + LEGACY_FOLDER);
            }
        }
        return report;
    }
}
