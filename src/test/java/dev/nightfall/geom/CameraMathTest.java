package dev.nightfall.geom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CameraMathTest {

    private static final double EPS = 1e-6;
    private static final Vec3 EYE = new Vec3(10.0, 65.62, -4.0);

    private static void assertVec(double x, double y, double z, Vec3 actual) {
        assertEquals(x, actual.x(), EPS, "x");
        assertEquals(y, actual.y(), EPS, "y");
        assertEquals(z, actual.z(), EPS, "z");
    }

    @Test
    void rootIsInFrontForEachCardinalYaw() {
        assertVec(10.0, 65.52, -2.0, CameraMath.rootPosition(EYE, 0f, 0f, 2.0, -0.1));
        assertVec(8.0, 65.52, -4.0, CameraMath.rootPosition(EYE, 90f, 0f, 2.0, -0.1));
        assertVec(10.0, 65.52, -6.0, CameraMath.rootPosition(EYE, 180f, 0f, 2.0, -0.1));
        assertVec(12.0, 65.52, -4.0, CameraMath.rootPosition(EYE, -90f, 0f, 2.0, -0.1));
    }

    @Test
    void lookingStraightDownPutsRootBelowTheEye() {
        // Screen-up then points forward along the yaw direction (+Z for yaw 0).
        assertVec(10.0, 63.62, -3.9, CameraMath.rootPosition(EYE, 0f, 90f, 2.0, 0.1));
    }

    @Test
    void lookingStraightUpPutsRootAboveTheEye() {
        assertVec(10.0, 67.62, -4.1, CameraMath.rootPosition(EYE, 0f, -90f, 2.0, 0.1));
    }

    @Test
    void distanceAndHeightHoldForArbitraryAngles() {
        for (float yaw = -180f; yaw <= 360f; yaw += 37f) {
            for (float pitch = -90f; pitch <= 90f; pitch += 15f) {
                Vec3 forward = CameraMath.forward(yaw, pitch);
                Vec3 up = CameraMath.up(yaw, pitch);
                Vec3 offset = CameraMath.rootPosition(EYE, yaw, pitch, 1.7, -0.05).subtract(EYE);
                assertEquals(1.0, forward.length(), EPS);
                assertEquals(1.0, up.length(), EPS);
                assertEquals(0.0, forward.dot(up), EPS);
                assertEquals(1.7, offset.dot(forward), EPS);
                assertEquals(-0.05, offset.dot(up), EPS);
            }
        }
    }

    @Test
    void rightIsAQuarterTurnClockwiseFromTheView() {
        // Facing +Z (south) the right hand points to -X (west); facing -X it points to -Z.
        assertVec(-1.0, 0.0, 0.0, CameraMath.right(0f));
        assertVec(0.0, 0.0, -1.0, CameraMath.right(90f));
        for (float yaw = -180f; yaw <= 360f; yaw += 37f) {
            Vec3 right = CameraMath.right(yaw);
            assertEquals(0.0, right.dot(CameraMath.forward(yaw, 40f)), EPS);
            assertEquals(1.0, right.length(), EPS);
        }
    }

    @Test
    void modelFacesBackAtTheViewer() {
        for (float yaw = -180f; yaw <= 180f; yaw += 45f) {
            for (float pitch = -90f; pitch <= 90f; pitch += 30f) {
                Vec3 view = CameraMath.forward(yaw, pitch);
                Vec3 front = CameraMath.forward(CameraMath.facingYaw(yaw), CameraMath.facingPitch(pitch));
                assertEquals(-1.0, view.dot(front), EPS);
            }
        }
    }

    @Test
    void facingYawStaysInRange() {
        assertEquals(-180f, CameraMath.facingYaw(0f));
        assertEquals(0f, CameraMath.facingYaw(180f));
        assertEquals(0f, CameraMath.facingYaw(-180f));
        assertEquals(-90f, CameraMath.facingYaw(90f));
        assertEquals(90f, CameraMath.facingYaw(-90f));
        assertEquals(-90f, CameraMath.facingYaw(-630f));
    }

    @Test
    void lookAnglesPointAtTheTarget() {
        float[] south = CameraMath.lookAngles(new Vec3(0, 0, 0), new Vec3(0, 0, 5));
        assertEquals(0f, south[0], 1e-4);
        assertEquals(0f, south[1], 1e-4);
        float[] west = CameraMath.lookAngles(new Vec3(0, 0, 0), new Vec3(-5, 0, 0));
        assertEquals(90f, west[0], 1e-4);
        float[] up = CameraMath.lookAngles(new Vec3(0, 0, 0), new Vec3(0, 5, 5));
        assertEquals(-45f, up[1], 1e-4);
        float[] steep = CameraMath.lookAngles(new Vec3(0, 0, 0), new Vec3(0, -50, 1));
        assertEquals(60f, steep[1], 1e-4, "never pulled to look straight down");
    }

    @Test
    void turnsTakeTheShortWayRound() {
        assertEquals(-20f, CameraMath.wrap(340f), 1e-4);
        assertEquals(20f, CameraMath.wrap(-340f), 1e-4);
        assertEquals(-180f, CameraMath.wrap(180f), 1e-4);
    }

    @Test
    void easingStartsAndStopsGently() {
        assertEquals(0.0, CameraMath.ease(0.0), 1e-9);
        assertEquals(1.0, CameraMath.ease(1.0), 1e-9);
        assertEquals(0.5, CameraMath.ease(0.5), 1e-9);
        assertTrue(CameraMath.ease(0.1) < 0.1 && CameraMath.ease(0.9) > 0.9);
        assertEquals(1.0, CameraMath.ease(3.0), 1e-9);
    }
}
