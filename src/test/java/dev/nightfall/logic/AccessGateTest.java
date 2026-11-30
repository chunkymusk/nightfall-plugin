package dev.nightfall.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccessGateTest {

    private static final UUID OWNER = UUID.fromString("bdbaa8b6-7f11-49f3-b968-f1eb7ea3a263");
    private static final UUID SECOND = UUID.fromString("f17d0ff9-d2a5-4df0-bc88-83a995af2121");
    private static final UUID CONFIGURED = UUID.fromString("11111111-2222-3333-4444-555555555555");

    @Test
    void bothPlayersAreBuiltIn() {
        assertEquals(OWNER, AccessGate.OWNER);
        assertEquals(SECOND, AccessGate.SECOND_PLAYER);
        assertEquals(Set.of(OWNER, SECOND), AccessGate.builtIn());
        assertTrue(AccessGate.mayUse(OWNER, true, Set.of()));
        assertTrue(AccessGate.mayUse(SECOND, true, Set.of()));
    }

    @Test
    void onlyTheOwnerMayAdminister() {
        assertTrue(AccessGate.mayAdminister(OWNER, true));
        assertFalse(AccessGate.mayAdminister(OWNER, false));
        assertFalse(AccessGate.mayAdminister(SECOND, true));
        assertFalse(AccessGate.mayAdminister(CONFIGURED, true));
    }

    @Test
    void aConfiguredUuidIsAllowedWithThePermission() {
        assertTrue(AccessGate.mayUse(CONFIGURED, true, Set.of(CONFIGURED)));
        assertFalse(AccessGate.mayUse(CONFIGURED, false, Set.of(CONFIGURED)));
    }

    @Test
    void everyoneElseIsRefusedEvenWithThePermission() {
        assertFalse(AccessGate.mayUse(CONFIGURED, true, Set.of()), "an operator is not enough");
        assertFalse(AccessGate.mayUse(UUID.randomUUID(), true, Set.of(CONFIGURED)));
        assertFalse(AccessGate.mayUse(new UUID(0L, 0L), true, Set.of()));
        assertFalse(AccessGate.mayUse(OWNER, false, Set.of()));
        assertFalse(AccessGate.mayUse(SECOND, false, Set.of()));
    }
}
