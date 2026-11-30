package dev.nightfall.geom;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FollowTest {

    @Test
    void movesOnlyWhenTheSpotChanges() {
        Follow follow = new Follow();
        assertTrue(follow.moveTo(1, 64, 2, 90f, 0f), "the first spot is always a move");
        assertTrue(!follow.moveTo(1, 64, 2, 90f, 0f));
        assertTrue(!follow.moveTo(1.0000001, 64, 2, 90.001f, 0f));
        assertTrue(follow.moveTo(1.1, 64, 2, 90f, 0f));
        assertTrue(follow.moveTo(1.1, 64, 2, 95f, 0f), "turning");
        assertTrue(follow.moveTo(1.1, 64, 2, 95f, 3f), "tilting");
        assertTrue(!follow.moveTo(1.1, 64, 2, 95f, 3f));
    }

    @Test
    void slowDriftAddsUp() {
        Follow follow = new Follow();
        follow.moveTo(0, 0, 0, 0f, 0f);
        int moves = 0;
        for (int step = 1; step <= 100; step++) {
            // Each step alone is far too small to send.
            moves += follow.moveTo(step * 0.0001, 0, 0, 0f, 0f) ? 1 : 0;
        }
        assertTrue(moves >= 5 && moves <= 10, "" + moves);
    }
}
