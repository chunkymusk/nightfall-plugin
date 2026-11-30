package dev.nightfall.audio;

import dev.nightfall.audio.SoundId.Layer;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.kyori.adventure.key.Key;
import org.bukkit.configuration.ConfigurationSection;

/** Which key each sound uses, and what one listener actually hears for it. */
public final class SoundBank {

    /** Config section holding replacement keys. */
    public static final String SECTION = "sound-keys";

    private final Map<SoundId, Key> keys;

    private SoundBank(Map<SoundId, Key> keys) {
        this.keys = keys;
    }

    public static SoundBank defaults() {
        Map<SoundId, Key> keys = new EnumMap<>(SoundId.class);
        for (SoundId id : SoundId.values()) {
            keys.put(id, id.defaultKey());
        }
        return new SoundBank(keys);
    }

    public static SoundBank from(ConfigurationSection config, Consumer<String> warn) {
        SoundBank bank = defaults();
        for (SoundId id : SoundId.values()) {
            String path = SECTION + "." + id.id();
            if (!config.isSet(path)) {
                continue;
            }
            String text = config.getString(path, "");
            if (text.isBlank() || !Key.parseable(text)) {
                warn.accept("config.yml: " + path + " is not a sound key; using " + id.defaultKey());
            } else {
                bank.keys.put(id, Key.key(text));
            }
        }
        return bank;
    }

    public Key key(SoundId id) {
        return keys.get(id);
    }

    /**
     * What to play for one listener. A custom (non-vanilla) key is used only for a listener with the
     * resource pack; without it the vanilla stand-in plays. A vanilla key set in the config replaces
     * the stand-in for everyone.
     *
     * @param volume multiplies the volume of every layer
     * @param pitch  multiplies the pitch of every layer; the result stays within 0.5 to 2
     */
    public List<Layer> resolve(SoundId id, boolean hasPack, float volume, float pitch) {
        Key key = keys.get(id);
        boolean custom = !Key.MINECRAFT_NAMESPACE.equals(key.namespace());
        List<Layer> layers;
        if (custom) {
            layers = hasPack ? List.of(new Layer(0, key, 1f, 1f)) : id.fallback();
        } else {
            layers = key.equals(id.defaultKey()) ? id.fallback() : List.of(new Layer(0, key, 1f, 1f));
        }
        return layers.stream()
                .map(layer -> new Layer(layer.delay(), layer.key(), layer.volume() * volume,
                        Math.clamp(layer.pitch() * pitch, 0.5f, 2f)))
                .toList();
    }
}
