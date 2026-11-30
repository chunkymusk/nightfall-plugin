package dev.nightfall.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** One session per target, and the no-damage shield that lives and dies with it. */
class SessionsTest {

    private record Run(boolean shieldsTarget) implements Sessions.Session {
    }

    private final Sessions<Run> sessions = new Sessions<>();
    private final UUID target = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();

    @Test
    void theShieldLastsExactlyAsLongAsTheSession() {
        assertTrue(!sessions.isShielded(target));
        Run scene = new Run(true);
        assertTrue(sessions.add(target, scene));
        assertTrue(sessions.isShielded(target));
        assertTrue(!sessions.isShielded(other), "only the target is protected");
        assertSame(scene, sessions.remove(target));
        assertTrue(!sessions.isShielded(target));
        // Ending twice, as quit followed by shutdown would, changes nothing.
        assertNull(sessions.remove(target));
        assertTrue(!sessions.isShielded(target));
    }

    @Test
    void aQuickScareDoesNotShield() {
        sessions.add(target, new Run(false));
        assertTrue(sessions.contains(target));
        assertTrue(!sessions.isShielded(target));
    }

    @Test
    void aSecondSessionIsRefusedAndCannotReplaceTheShield() {
        Run scene = new Run(true);
        sessions.add(target, scene);
        assertTrue(!sessions.add(target, new Run(false)));
        assertSame(scene, sessions.get(target));
        assertTrue(sessions.isShielded(target));
    }

    @Test
    void endingEveryTargetLiftsEveryShield() {
        sessions.add(target, new Run(true));
        sessions.add(other, new Run(true));
        List<UUID> targets = sessions.targets();
        assertEquals(2, targets.size());
        targets.forEach(sessions::remove);
        assertTrue(!sessions.isShielded(target) && !sessions.isShielded(other));
        assertTrue(sessions.targets().isEmpty());
    }
}
