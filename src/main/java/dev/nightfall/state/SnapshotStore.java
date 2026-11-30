package dev.nightfall.state;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * One file per player under {@code snapshots/}. A file is written completely and forced to disk
 * before it replaces anything, and a file that cannot be read is never deleted or overwritten.
 */
public final class SnapshotStore {

    private static final int FORMAT = 1;
    private static final String SUFFIX = ".yml";

    /**
     * A snapshot on disk and how far its restore has got.
     *
     * @param stateRestored  items, experience and effects are already back, so they must not be
     *                       written over the player a second time
     * @param healthRestored health is back too
     */
    public record Stored(PlayerSnapshot snapshot, boolean stateRestored, boolean healthRestored) {
    }

    private final Path directory;

    public SnapshotStore(Path directory) {
        this.directory = directory;
    }

    public boolean has(UUID player) {
        return Files.exists(file(player));
    }

    /** The players with a snapshot waiting. */
    public List<UUID> players() throws IOException {
        List<UUID> players = new ArrayList<>();
        if (!Files.isDirectory(directory)) {
            return players;
        }
        try (DirectoryStream<Path> files = Files.newDirectoryStream(directory, "*" + SUFFIX)) {
            for (Path file : files) {
                String name = file.getFileName().toString();
                try {
                    players.add(UUID.fromString(name.substring(0, name.length() - SUFFIX.length())));
                } catch (IllegalArgumentException ignored) {
                    // Not one of ours.
                }
            }
        }
        return players;
    }

    /**
     * Writes a new snapshot.
     *
     * @throws IOException if it could not be written, or the player already has one: that one holds
     *                     the real inventory and must not be lost
     */
    public void create(PlayerSnapshot snapshot) throws IOException {
        if (has(snapshot.player())) {
            throw new IOException("There is already a snapshot for " + snapshot.player());
        }
        write(new Stored(snapshot, false, false));
    }

    /** Records how far the restore of an existing snapshot has got. */
    public void update(Stored stored) throws IOException {
        write(stored);
    }

    public Optional<Stored> load(UUID player) throws IOException {
        Path file = file(player);
        if (Files.notExists(file)) {
            return Optional.empty();
        }
        YamlConfiguration yml = new YamlConfiguration();
        try {
            yml.loadFromString(Files.readString(file, StandardCharsets.UTF_8));
            Stored stored = read(yml);
            if (!stored.snapshot().player().equals(player)) {
                throw new IOException("Snapshot " + file + " belongs to another player");
            }
            return Optional.of(stored);
        } catch (InvalidConfigurationException | IllegalArgumentException
                | NullPointerException e) {
            throw new IOException("Snapshot " + file + " cannot be read; it has been left as is", e);
        }
    }

    public void delete(UUID player) throws IOException {
        Files.deleteIfExists(file(player));
    }

    private Path file(UUID player) {
        return directory.resolve(player + SUFFIX);
    }

    private void write(Stored stored) throws IOException {
        Files.createDirectories(directory);
        Path target = file(stored.snapshot().player());
        Path temporary = directory.resolve(stored.snapshot().player() + ".tmp");
        ByteBuffer bytes = StandardCharsets.UTF_8.encode(toYaml(stored).saveToString());
        try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.CREATE,
                StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            while (bytes.hasRemaining()) {
                channel.write(bytes);
            }
            channel.force(true);
        }
        try {
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static YamlConfiguration toYaml(Stored stored) {
        PlayerSnapshot s = stored.snapshot();
        YamlConfiguration yml = new YamlConfiguration();
        yml.set("format", FORMAT);
        yml.set("id", s.id().toString());
        yml.set("player", s.player().toString());
        yml.set("state-restored", stored.stateRestored());
        yml.set("health-restored", stored.healthRestored());
        PlayerSnapshot.Place p = s.place();
        yml.set("place.world-id", p.worldId().toString());
        yml.set("place.world", p.world());
        yml.set("place.x", p.x());
        yml.set("place.y", p.y());
        yml.set("place.z", p.z());
        yml.set("place.yaw", (double) p.yaw());
        yml.set("place.pitch", (double) p.pitch());
        yml.set("place.velocity-x", p.velocityX());
        yml.set("place.velocity-y", p.velocityY());
        yml.set("place.velocity-z", p.velocityZ());
        yml.set("place.fall-distance", (double) p.fallDistance());
        yml.set("game-mode", s.gameMode());
        yml.set("inventory.contents", Base64.getEncoder().encodeToString(s.contents()));
        yml.set("inventory.extras", Base64.getEncoder().encodeToString(s.extras()));
        yml.set("inventory.held-slot", s.heldSlot());
        yml.set("experience.level", s.experience().level());
        yml.set("experience.progress", (double) s.experience().progress());
        yml.set("experience.total", s.experience().total());
        PlayerSnapshot.Vitals v = s.vitals();
        yml.set("vitals.health", v.health());
        yml.set("vitals.absorption", v.absorption());
        yml.set("vitals.food", v.food());
        yml.set("vitals.saturation", (double) v.saturation());
        yml.set("vitals.exhaustion", (double) v.exhaustion());
        yml.set("vitals.fire-ticks", v.fireTicks());
        yml.set("vitals.air", v.air());
        yml.set("vitals.freeze-ticks", v.freezeTicks());
        yml.set("abilities.invulnerable", s.abilities().invulnerable());
        yml.set("abilities.allow-flight", s.abilities().allowFlight());
        yml.set("abilities.flying", s.abilities().flying());
        yml.set("effects.count", s.effects().size());
        for (int i = 0; i < s.effects().size(); i++) {
            write(yml.createSection("effects." + i), s.effects().get(i));
        }
        return yml;
    }

    private static void write(ConfigurationSection section, PlayerSnapshot.Effect effect) {
        section.set("type", effect.type());
        section.set("amplifier", effect.amplifier());
        section.set("duration", effect.duration());
        section.set("ambient", effect.ambient());
        section.set("particles", effect.particles());
        section.set("icon", effect.icon());
        if (effect.hidden() != null) {
            write(section.createSection("hidden"), effect.hidden());
        }
    }

    private static Stored read(ConfigurationSection yml) throws IOException {
        if (yml.getInt("format") != FORMAT) {
            throw new IOException("Unknown snapshot format " + yml.get("format"));
        }
        PlayerSnapshot.Place place = new PlayerSnapshot.Place(
                UUID.fromString(text(yml, "place.world-id")), text(yml, "place.world"),
                number(yml, "place.x"), number(yml, "place.y"), number(yml, "place.z"),
                (float) number(yml, "place.yaw"), (float) number(yml, "place.pitch"),
                number(yml, "place.velocity-x"), number(yml, "place.velocity-y"),
                number(yml, "place.velocity-z"), (float) number(yml, "place.fall-distance"));
        List<PlayerSnapshot.Effect> effects = new ArrayList<>();
        int count = (int) number(yml, "effects.count");
        for (int i = 0; i < count; i++) {
            effects.add(effect(yml.getConfigurationSection("effects." + i)));
        }
        PlayerSnapshot snapshot = new PlayerSnapshot(
                UUID.fromString(text(yml, "id")), UUID.fromString(text(yml, "player")), place,
                text(yml, "game-mode"),
                Base64.getDecoder().decode(text(yml, "inventory.contents")),
                Base64.getDecoder().decode(text(yml, "inventory.extras")),
                (int) number(yml, "inventory.held-slot"),
                new PlayerSnapshot.Experience((int) number(yml, "experience.level"),
                        (float) number(yml, "experience.progress"),
                        (int) number(yml, "experience.total")),
                new PlayerSnapshot.Vitals(number(yml, "vitals.health"),
                        number(yml, "vitals.absorption"), (int) number(yml, "vitals.food"),
                        (float) number(yml, "vitals.saturation"),
                        (float) number(yml, "vitals.exhaustion"),
                        (int) number(yml, "vitals.fire-ticks"), (int) number(yml, "vitals.air"),
                        (int) number(yml, "vitals.freeze-ticks")),
                new PlayerSnapshot.Abilities(yml.getBoolean("abilities.invulnerable"),
                        yml.getBoolean("abilities.allow-flight"),
                        yml.getBoolean("abilities.flying")),
                effects);
        return new Stored(snapshot, yml.getBoolean("state-restored"),
                yml.getBoolean("health-restored"));
    }

    private static PlayerSnapshot.Effect effect(ConfigurationSection section) throws IOException {
        if (section == null) {
            throw new IOException("Snapshot is missing an effect");
        }
        ConfigurationSection hidden = section.getConfigurationSection("hidden");
        return new PlayerSnapshot.Effect(text(section, "type"),
                (int) number(section, "amplifier"), (int) number(section, "duration"),
                section.getBoolean("ambient"), section.getBoolean("particles"),
                section.getBoolean("icon"), hidden == null ? null : effect(hidden));
    }

    /** A value that must be there: a truncated file must fail rather than restore half a player. */
    private static String text(ConfigurationSection section, String path) throws IOException {
        if (section.get(path) instanceof String value) {
            return value;
        }
        throw new IOException("Snapshot is missing " + path);
    }

    private static double number(ConfigurationSection section, String path) throws IOException {
        if (section.get(path) instanceof Number value) {
            return value.doubleValue();
        }
        throw new IOException("Snapshot is missing " + path);
    }
}
