package dev.nightfall.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class CooldownTrackerTest {

    private static final long TEN_SECONDS = 10_000L;

    private final UUID alice = UUID.randomUUID();
    private final UUID bob = UUID.randomUUID();
    private final CooldownTracker tracker = new CooldownTracker();

    private long remaining(UUID target, long now) {
        return tracker.remainingMillis(target, now, TEN_SECONDS);
    }

    @Test
    void freshTargetIsReady() {
        assertEquals(0L, remaining(alice, 0L));
    }

    @Test
    void targetIsBlockedUntilCooldownElapses() {
        tracker.start(alice, 5_000L);
        assertEquals(10_000L, remaining(alice, 5_000L));
        assertEquals(6_000L, remaining(alice, 9_000L));
        assertEquals(1L, remaining(alice, 14_999L));
        assertEquals(0L, remaining(alice, 15_000L));
    }

    @Test
    void differentTargetIsIndependent() {
        tracker.start(alice, 0L);
        assertEquals(0L, remaining(bob, 1L));
        tracker.start(bob, 4_000L);
        assertEquals(5_000L, remaining(alice, 5_000L));
        assertEquals(9_000L, remaining(bob, 5_000L));
    }

    @Test
    void elapsedCooldownAllowsANewScare() {
        tracker.start(alice, 0L);
        assertEquals(0L, remaining(alice, 10_000L));
        tracker.start(alice, 10_000L);
        assertEquals(10_000L, remaining(alice, 10_000L));
    }

    @Test
    void worksWithNegativeMonotonicClockValues() {
        tracker.start(alice, -50_000L);
        assertEquals(4_000L, remaining(alice, -44_000L));
        assertEquals(0L, remaining(alice, -40_000L));
    }

    @Test
    void zeroOrNegativeCooldownNeverBlocks() {
        tracker.start(alice, 100L);
        for (long length : new long[] {0L, -5L}) {
            assertEquals(0L, tracker.remainingMillis(alice, 100L, length));
        }
    }

    @Test
    void aReloadedCooldownLengthAppliesToARunningCooldown() {
        tracker.start(alice, 0L);
        assertEquals(28_000L, tracker.remainingMillis(alice, 2_000L, 30_000L));
        assertEquals(0L, tracker.remainingMillis(alice, 2_000L, 1_000L));
    }
}
