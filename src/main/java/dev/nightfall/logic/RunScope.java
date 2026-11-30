package dev.nightfall.logic;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Everything one scare or scene has put into the world: every spawned entity by UUID, and every
 * scheduled task. Ending the scope cancels the tasks first, then removes the entities, and from then
 * on refuses to spawn anything. Plain Java, so the rules can be tested without a server. Main thread
 * only.
 *
 * @param <E> the entity type
 */
public final class RunScope<E> {

    /** What the scope needs to do with an entity. */
    public interface Handle<E> {

        UUID id(E entity);

        /** Puts off every passenger of the entity. */
        void eject(E entity);

        /** Removes the entity from the world. */
        void remove(E entity);
    }

    private final Handle<? super E> handle;
    private final Consumer<RuntimeException> failures;
    private final Map<UUID, E> entities = new LinkedHashMap<>();
    private final List<Runnable> cancellers = new ArrayList<>();
    private boolean ended;

    /** @param failures told about every cleanup step that threw; cleanup carries on regardless */
    public RunScope(Handle<? super E> handle, Consumer<RuntimeException> failures) {
        this.handle = handle;
        this.failures = failures;
    }

    /**
     * Spawns an entity that belongs to this run. It is registered before {@code setup} runs, which
     * in turn runs before the entity enters the world, so a spawn that fails half way is still
     * cleaned up.
     *
     * @param spawner spawns an entity, calling the given consumer on it before adding it to the world
     * @return the entity, or {@code null} if the run has ended (nothing is left in the world)
     */
    public <T extends E> T spawn(Function<Consumer<T>, T> spawner, Consumer<? super T> setup) {
        if (ended) {
            return null;
        }
        T entity = spawner.apply(created -> {
            if (!ended) {
                entities.put(handle.id(created), created);
            }
            setup.accept(created);
        });
        if (ended) {
            // Something ended the run while the entity was being spawned.
            discard(entity);
            return null;
        }
        return entity;
    }

    /**
     * Remembers how to cancel a scheduled task. After the end it is cancelled at once.
     *
     * @return whether the run is still going
     */
    public boolean onEnd(Runnable canceller) {
        if (ended) {
            attempt(canceller);
            return false;
        }
        cancellers.add(canceller);
        return true;
    }

    /** Removes one entity of this run before the run ends. */
    public void release(E entity) {
        if (entities.remove(handle.id(entity)) != null) {
            attempt(() -> handle.eject(entity));
            discard(entity);
        }
    }

    /** The entities registered right now. */
    public List<E> entities() {
        return List.copyOf(entities.values());
    }

    public boolean isEnded() {
        return ended;
    }

    public boolean owns(UUID entity) {
        return entities.containsKey(entity);
    }

    /** How many entities are registered. */
    public int size() {
        return entities.size();
    }

    public boolean isEmpty() {
        return entities.isEmpty() && cancellers.isEmpty();
    }

    /** Cancels every task, then removes every entity. Safe to call more than once. */
    public void end() {
        if (ended) {
            return;
        }
        ended = true;
        List<Runnable> tasks = List.copyOf(cancellers);
        cancellers.clear();
        tasks.forEach(this::attempt);
        List<E> doomed = List.copyOf(entities.values());
        entities.clear();
        // All passengers off first, so that no removal depends on the order of the entities.
        for (E entity : doomed) {
            attempt(() -> handle.eject(entity));
        }
        doomed.forEach(this::discard);
    }

    private void discard(E entity) {
        if (entity != null) {
            attempt(() -> handle.remove(entity));
        }
    }

    /** One failing step must never leave the rest undone. */
    private void attempt(Runnable step) {
        try {
            step.run();
        } catch (RuntimeException e) {
            failures.accept(e);
        }
    }
}
