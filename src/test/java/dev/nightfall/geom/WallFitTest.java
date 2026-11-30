package dev.nightfall.geom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class WallFitTest {

    private static final double EPS = 1e-9;
    private static final double OPEN = Double.POSITIVE_INFINITY;
    private static final double REST = 1.7;
    /** Reaches 0.5 behind, 0.8 to each side and 0.9 above its origin. */
    private static final Extents MODEL = new Extents(0.5, 0.8, 0.9);

    private static WallFit fit(double forward, double left, double right, double up) {
        return WallFit.compute(new Clearance(forward, left, right, up), MODEL, REST, 2.0);
    }

    @Test
    void openSpaceKeepsFullSizeAndFullApproach() {
        assertEquals(new WallFit(1.0, 2.0, 0.0, 0.0), fit(OPEN, OPEN, OPEN, OPEN));
    }

    @Test
    void wallSlightlyBehindShortensTheApproach() {
        WallFit fit = fit(3.0, OPEN, OPEN, OPEN);
        assertEquals(1.0, fit.scale(), EPS);
        assertEquals(0.8, fit.maxRecede(), EPS);
    }

    @Test
    void closeWallAheadShrinksTheSceneSoItStaysInFront() {
        WallFit fit = fit(1.1, OPEN, OPEN, OPEN);
        assertEquals(0.5, fit.scale(), EPS);
        assertEquals(0.0, fit.maxRecede(), EPS);
    }

    @Test
    void aWallOnOneSideOnlyShiftsTheFigureAway() {
        WallFit fromLeft = fit(OPEN, 0.6, OPEN, OPEN);
        assertEquals(1.0, fromLeft.scale(), EPS);
        assertEquals(0.2, fromLeft.shiftRight(), EPS);

        WallFit fromRight = fit(OPEN, OPEN, 0.6, OPEN);
        assertEquals(-0.2, fromRight.shiftRight(), EPS);
    }

    @Test
    void aVeryCloseSideWallAlsoShrinks() {
        WallFit fit = fit(OPEN, 0.25, OPEN, OPEN);
        assertEquals(0.5, fit.scale(), EPS);
        assertEquals(0.15, fit.shiftRight(), EPS);
    }

    @Test
    void aNarrowCorridorShrinksAndCentres() {
        WallFit fit = fit(OPEN, 0.4, 0.4, OPEN);
        assertEquals(0.5, fit.scale(), EPS);
        assertEquals(0.0, fit.shiftRight(), EPS);
    }

    @Test
    void aLowCeilingLowersTheFigureBeforeShrinkingIt() {
        WallFit slightly = fit(OPEN, OPEN, OPEN, 0.75);
        assertEquals(1.0, slightly.scale(), EPS);
        assertEquals(0.15, slightly.shiftDown(), EPS);

        WallFit low = fit(OPEN, OPEN, OPEN, 0.325);
        assertEquals(0.5, low.scale(), EPS);
        assertEquals(0.125, low.shiftDown(), EPS);
    }

    @Test
    void scaleNeverDropsBelowTheMinimum() {
        WallFit fit = fit(0.0, 0.0, 0.0, 0.0);
        assertEquals(WallFit.MIN_SCALE, fit.scale(), EPS);
        assertEquals(0.0, fit.maxRecede(), EPS);
    }

    @Test
    void wheneverItCanTheFittedFigureStaysClearOfEveryBlock() {
        Random random = new Random(1);
        for (int i = 0; i < 20_000; i++) {
            double forward = random.nextDouble() * 5;
            double left = random.nextDouble() * 2;
            double right = random.nextDouble() * 2;
            double up = random.nextDouble() * 2;
            WallFit fit = fit(forward, left, right, up);
            if (fit.scale() <= WallFit.MIN_SCALE + EPS) {
                continue;
            }
            String where = forward + " " + left + " " + right + " " + up + " -> " + fit;
            assertTrue(fit.scale() * (REST + MODEL.back()) <= forward + EPS, where);
            assertTrue(fit.scale() * MODEL.halfWidth() - fit.shiftRight() <= left + EPS, where);
            assertTrue(fit.scale() * MODEL.halfWidth() + fit.shiftRight() <= right + EPS, where);
            assertTrue(fit.scale() * MODEL.top() - fit.shiftDown() <= up + EPS, where);
        }
    }
}
