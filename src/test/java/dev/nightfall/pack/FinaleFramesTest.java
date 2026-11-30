package dev.nightfall.pack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.nightfall.game.Director;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class FinaleFramesTest {

    @Test
    void theFaceLungesFillsTheScreenFlashesAndCutsToBlack() {
        List<String> frames = new ArrayList<>();
        for (int since = 0; since < Director.PAYOFF_TICKS; since++) {
            frames.add(FinaleFrames.frame(FigureKind.GRANNY, since));
        }
        assertEquals(List.of("granny_1", "granny_2", "granny_3"), frames.subList(0, 3));
        assertTrue(frames.contains("granny_4"), "a red flash");
        assertTrue(frames.contains("static_1") && frames.contains("static_2"), "static");
        assertEquals("black", frames.getLast());
        assertTrue(FinaleFrames.BLACK_FROM >= Director.PAYOFF_TICKS - Director.FADE_TICKS,
                "black overlay and blindness line up");
        for (int since = FinaleFrames.BLACK_FROM; since < Director.PAYOFF_TICKS; since++) {
            assertEquals("black", frames.get(since));
        }
    }

    @Test
    void overlaysAreInThePackNamespace() {
        for (FigureKind kind : FigureKind.values()) {
            assertEquals("nightfall:misc/jumpscare/" + kind.id() + "_1",
                    FinaleFrames.overlay(kind, 0).asString());
        }
    }
}
