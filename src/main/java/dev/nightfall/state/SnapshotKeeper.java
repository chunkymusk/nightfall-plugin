package dev.nightfall.state;

import dev.nightfall.state.SnapshotStore.Stored;
import java.io.IOException;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Takes a player's snapshot before a scene and gives it back afterwards. The rules that keep items
 * safe live here:
 *
 * <ul>
 *   <li>nothing is taken from the player before the snapshot is on disk;</li>
 *   <li>the file is deleted only after the restored player has been saved;</li>
 *   <li>a restore during a quit keeps the file, and the next join applies it again;</li>
 *   <li>a file whose restore the saved player already remembers is stale and is only deleted;</li>
 *   <li>once items are back they are never written over the player a second time.</li>
 * </ul>
 *
 * Main thread only.
 */
public final class SnapshotKeeper {

    public enum Restore {
        /** There was nothing to give back. */
        NOTHING,
        /** Everything is back and the file is gone. */
        DONE,
        /** Something is still outstanding; the file is kept and a later call finishes it. */
        PENDING,
        /** The file could not be read or handled; it is kept for a person to look at. */
        FAILED
    }

    private final SnapshotStore store;
    private final Logger log;

    public SnapshotKeeper(SnapshotStore store, Logger log) {
        this.store = store;
        this.log = log;
    }

    /** Whether the player still has something to get back. */
    public boolean isPending(UUID player) {
        return store.has(player);
    }

    /**
     * Saves the player to disk and then strips them.
     *
     * @return whether the player is now stripped; if not, they have everything they had
     */
    public boolean take(Subject subject) {
        if (store.has(subject.id())) {
            log.warning("Not starting: " + subject.id() + " still has an unrestored snapshot");
            return false;
        }
        PlayerSnapshot snapshot;
        try {
            snapshot = subject.capture(UUID.randomUUID());
            store.create(snapshot);
        } catch (IOException | RuntimeException e) {
            log.log(Level.SEVERE, "Could not save " + subject.id() + "; nothing was taken", e);
            return false;
        }
        try {
            subject.strip(snapshot.id());
            return true;
        } catch (RuntimeException e) {
            log.log(Level.SEVERE, "Could not clear " + subject.id() + "; restoring", e);
            restore(subject);
            return false;
        }
    }

    /** Gives a player who is staying online whatever is still owed to them. */
    public Restore restore(Subject subject) {
        try {
            Optional<Stored> found = store.load(subject.id());
            if (found.isEmpty()) {
                return Restore.NOTHING;
            }
            Stored stored = found.get();
            PlayerSnapshot snapshot = stored.snapshot();
            if (snapshot.id().equals(subject.restoredMarker())) {
                // Restored and saved before; only the file was left over.
                store.delete(subject.id());
                return Restore.DONE;
            }
            boolean returned;
            if (!stored.stateRestored()) {
                // Leave the world first: world plugins may change game mode or inventory on entry.
                returned = attemptReturn(subject, snapshot);
                subject.applyState(snapshot);
            } else {
                // Only send them back if they are still stuck in the maps world.
                returned = !subject.inMaps() || attemptReturn(subject, snapshot);
            }
            boolean healed = stored.healthRestored() || subject.applyHealth(snapshot);
            if (returned && healed) {
                subject.markRestored(snapshot.id());
                subject.save();
                store.delete(subject.id());
                return Restore.DONE;
            }
            subject.save();
            store.update(new Stored(snapshot, true, healed));
            return Restore.PENDING;
        } catch (IOException | RuntimeException e) {
            log.log(Level.SEVERE, "Could not restore " + subject.id()
                    + "; the snapshot file is kept", e);
            return Restore.FAILED;
        }
    }

    /**
     * Gives health up as lost to the lower maximum: used when health alone is still outstanding after
     * several tries, so that an old file does not linger.
     */
    public void settleHealth(Subject subject) {
        try {
            Optional<Stored> found = store.load(subject.id());
            if (found.isPresent() && found.get().stateRestored() && !subject.inMaps()) {
                subject.markRestored(found.get().snapshot().id());
                subject.save();
                store.delete(subject.id());
            }
        } catch (IOException | RuntimeException e) {
            log.log(Level.SEVERE, "Could not finish the restore of " + subject.id(), e);
        }
    }

    /**
     * Restores a player who is leaving. The file is kept whatever happens, because the server saves
     * the player only afterwards; the next join applies it again and then deletes it.
     */
    public void restoreOnQuit(Subject subject) {
        try {
            Optional<Stored> found = store.load(subject.id());
            if (found.isEmpty() || found.get().stateRestored()
                    || found.get().snapshot().id().equals(subject.restoredMarker())) {
                return;
            }
            PlayerSnapshot snapshot = found.get().snapshot();
            attemptReturn(subject, snapshot);
            subject.applyState(snapshot);
            subject.applyHealth(snapshot);
            subject.save();
        } catch (IOException | RuntimeException e) {
            log.log(Level.SEVERE, "Could not restore " + subject.id()
                    + " on quit; it will be done when they return", e);
        }
    }

    /** A failed teleport must never stop the items from coming back. */
    private boolean attemptReturn(Subject subject, PlayerSnapshot snapshot) {
        try {
            return subject.returnTo(snapshot);
        } catch (RuntimeException e) {
            log.log(Level.WARNING, "Could not teleport " + subject.id() + " back", e);
            return false;
        }
    }
}
