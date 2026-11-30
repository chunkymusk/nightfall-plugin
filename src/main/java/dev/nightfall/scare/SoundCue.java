package dev.nightfall.scare;

import dev.nightfall.geom.Vec3;
import net.kyori.adventure.key.Key;

/**
 * One sound played to the target at a given tick of a scare.
 *
 * @param origin where it comes from as {@code (right, up, forward)} from the player in blocks, or
 *               {@code null} for a sound at the listener
 */
public record SoundCue(int tick, Key key, float volume, float pitch, Vec3 origin) {

    public SoundCue(int tick, Key key, float volume, float pitch) {
        this(tick, key, volume, pitch, null);
    }

    /** A vanilla sound at full volume. */
    public static SoundCue of(int tick, String vanillaKey, float pitch) {
        return of(tick, vanillaKey, 1f, pitch);
    }

    public static SoundCue of(int tick, String vanillaKey, float volume, float pitch) {
        return new SoundCue(tick, Key.key(Key.MINECRAFT_NAMESPACE, vanillaKey), volume, pitch);
    }

    /** The same sound at another tick. */
    public SoundCue at(int newTick) {
        return new SoundCue(newTick, key, volume, pitch, origin);
    }

    /** The same sound coming from a place around the player. */
    public SoundCue from(float right, float up, float forward) {
        return new SoundCue(tick, key, volume, pitch, new Vec3(right, up, forward));
    }
}
