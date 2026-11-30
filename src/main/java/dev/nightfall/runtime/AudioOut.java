package dev.nightfall.runtime;

import dev.nightfall.audio.SoundBank;
import dev.nightfall.audio.SoundId;
import dev.nightfall.geom.Vec3;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.sound.SoundStop;

/**
 * Everything one run plays to its one listener: layered sounds with delays, and all of it stopped
 * when the run ends. Call {@link #tick} once a tick.
 */
public final class AudioOut {

    /**
     * Vanilla plays next to nothing in the Master category, so stopping a sound there by name does
     * not cut off the same sound coming from a real mob.
     */
    private static final Sound.Source SOURCE = Sound.Source.MASTER;

    private record Queued(int due, Key key, float volume, float pitch, Vec3 at) {
    }

    private final Audience listener;
    private final SoundBank bank;
    private final boolean pack;
    private final List<Queued> queue = new ArrayList<>();
    private final Set<Key> played = new LinkedHashSet<>();
    private int now;
    private boolean stopped;

    public AudioOut(Audience listener, SoundBank bank, boolean pack) {
        this.listener = listener;
        this.bank = bank;
        this.pack = pack;
    }

    /** @param at world coordinates the sound comes from, or {@code null} for the listener */
    public void play(SoundId id, Vec3 at, float volume, float pitch) {
        for (SoundId.Layer layer : bank.resolve(id, pack, volume, pitch)) {
            if (layer.delay() == 0) {
                raw(layer.key(), at, layer.volume(), layer.pitch());
            } else if (!stopped) {
                queue.add(new Queued(now + layer.delay(), layer.key(), layer.volume(),
                        layer.pitch(), at));
            }
        }
    }

    /** Plays one key now. */
    public void raw(Key key, Vec3 at, float volume, float pitch) {
        if (stopped) {
            return;
        }
        played.add(key);
        Sound sound = Sound.sound(key, SOURCE, volume, pitch);
        if (at == null) {
            listener.playSound(sound, Sound.Emitter.self());
        } else {
            listener.playSound(sound, at.x(), at.y(), at.z());
        }
    }

    public void tick() {
        now++;
        for (int i = 0; i < queue.size(); i++) {
            Queued next = queue.get(i);
            if (next.due() <= now) {
                queue.remove(i--);
                raw(next.key(), next.at(), next.volume(), next.pitch());
            }
        }
    }

    /**
     * Cuts every sound still ringing and anything still waiting, but keeps playing what comes
     * next: the silence before the scare.
     */
    public void hush() {
        queue.clear();
        for (Key key : played) {
            listener.stopSound(SoundStop.namedOnSource(key, SOURCE));
        }
        played.clear();
    }

    /** Stops everything played so far and anything still waiting. Safe to call more than once. */
    public void stop() {
        stopped = true;
        queue.clear();
        for (Key key : played) {
            listener.stopSound(SoundStop.namedOnSource(key, SOURCE));
        }
        played.clear();
    }
}
