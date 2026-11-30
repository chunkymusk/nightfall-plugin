package dev.nightfall.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class RunScopeTest {

    /** A stand-in for an entity in a stand-in world. */
    private static final class Fake {
        private final UUID id = UUID.randomUUID();
        private final String name;
        private boolean refusesRemoval;

        private Fake(String name) {
            this.name = name;
        }
    }

    private final Set<Fake> world = new LinkedHashSet<>();
    private final List<String> log = new ArrayList<>();
    private final List<RuntimeException> failures = new ArrayList<>();
    private final RunScope<Fake> scope = new RunScope<>(new RunScope.Handle<Fake>() {
        @Override
        public UUID id(Fake entity) {
            return entity.id;
        }

        @Override
        public void eject(Fake entity) {
            log.add("eject " + entity.name);
        }

        @Override
        public void remove(Fake entity) {
            if (entity.refusesRemoval) {
                throw new IllegalStateException(entity.name);
            }
            log.add("remove " + entity.name);
            world.remove(entity);
        }
    }, failures::add);

    private Function<Consumer<Fake>, Fake> adding(String name) {
        return configure -> {
            Fake entity = new Fake(name);
            configure.accept(entity);
            world.add(entity);
            return entity;
        };
    }

    private Fake spawn(String name) {
        return scope.spawn(adding(name), entity -> { });
    }

    @Test
    void endingCancelsTasksThenEjectsThenRemovesEverything() {
        Fake anchor = spawn("anchor");
        spawn("part");
        scope.onEnd(() -> log.add("cancel"));
        assertTrue(scope.owns(anchor.id));
        assertEquals(2, scope.size());

        scope.end();

        assertEquals(List.of("cancel", "eject anchor", "eject part", "remove anchor",
                "remove part"), log);
        assertTrue(scope.isEmpty() && scope.isEnded());
        assertTrue(world.isEmpty());
    }

    @Test
    void endingTwiceDoesNothingMore() {
        spawn("part");
        scope.end();
        int steps = log.size();
        scope.end();
        assertEquals(steps, log.size());
        assertTrue(scope.isEmpty());
    }

    @Test
    void nothingSpawnsAfterTheEnd() {
        scope.end();
        boolean[] asked = {false};

        Fake late = scope.spawn(configure -> {
            asked[0] = true;
            return adding("late").apply(configure);
        }, entity -> { });

        assertNull(late);
        assertFalse(asked[0], "the world must not even be asked");
        assertTrue(world.isEmpty() && scope.isEmpty());
    }

    @Test
    void aTaskScheduledAfterTheEndIsCancelledAtOnce() {
        scope.end();
        assertFalse(scope.onEnd(() -> log.add("cancel")));
        assertEquals(List.of("cancel"), log);
        assertTrue(scope.isEmpty());
    }

    @Test
    void aSpawnThatFailsHalfWayIsStillCleanedUp() {
        spawn("first");
        assertThrows(IllegalStateException.class, () -> scope.spawn(configure -> {
            Fake entity = new Fake("broken");
            configure.accept(entity);
            world.add(entity);
            throw new IllegalStateException("blocked after entering the world");
        }, entity -> { }));
        assertThrows(IllegalArgumentException.class, () -> scope.spawn(adding("badly set up"),
                entity -> {
                    throw new IllegalArgumentException("setup");
                }));

        scope.end();

        assertTrue(world.isEmpty(), "left: " + world.size());
        assertTrue(scope.isEmpty());
    }

    @Test
    void anEntitySpawnedWhileTheRunEndsIsRemovedAgain() {
        spawn("first");
        Fake late = scope.spawn(configure -> {
            Fake entity = adding("late").apply(configure);
            scope.end();
            return entity;
        }, entity -> { });

        assertNull(late);
        assertTrue(world.isEmpty() && scope.isEmpty());
    }

    @Test
    void oneFailingRemovalDoesNotStopTheRest() {
        spawn("first");
        Fake stubborn = spawn("stubborn");
        spawn("last");
        stubborn.refusesRemoval = true;
        scope.onEnd(() -> {
            throw new IllegalStateException("cancel failed");
        });

        scope.end();

        assertEquals(Set.of(stubborn), world, "only what refused is left, for the tag sweep");
        assertEquals(2, failures.size());
        assertTrue(scope.isEmpty());
    }

    @Test
    void anEntityReleasedEarlyIsRemovedOnceAndForgotten() {
        Fake gone = spawn("gone");
        spawn("stays");

        scope.release(gone);
        scope.release(gone);

        assertEquals(List.of("eject gone", "remove gone"), log);
        assertEquals(1, scope.size());
        scope.end();
        assertTrue(world.isEmpty() && scope.isEmpty());
    }

    @Test
    void spawnReturnsTheEntityWhileRunning() {
        assertNotNull(spawn("part"));
    }
}
