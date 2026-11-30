package dev.nightfall.anim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.nightfall.geom.Extents;
import org.bukkit.Material;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class PoseMathTest {

    private static final float EPS = 1e-4f;
    private static final Material ANY = Material.STONE;

    private static final Model MODEL = new ModelBuilder()
            .pivot(Joint.HEAD, 0f, -0.5f, 0f)
            .pivot(Joint.JAW, 0f, -0.2f, -0.2f)
            .pivot(Joint.RIGHT_ARM, 0.5f, -0.5f, 0f)
            .pivot(Joint.PROP, 0.5f, -1.5f, 0f)
            .box(Joint.HEAD, "skull", ANY, 0f, 0f, 0f, 1f, 1f, 0.5f)
            .box(Joint.JAW, "jaw", ANY, 0f, -0.3f, 0.2f, 0.4f, 0.1f, 0.2f)
            .strut(Joint.RIGHT_ARM, "arm", ANY, 0.5f, -0.5f, 0f, 0.5f, -1.5f, 0f, 0.2f)
            .box(Joint.PROP, "stick", ANY, 0.5f, -1.5f, 0f, 0.1f, 0.1f, 0.1f)
            .build();

    private static ModelPart part(String name) {
        return MODEL.parts().stream().filter(p -> p.name().equals(name)).findFirst().orElseThrow();
    }

    /** Where the centre of the drawn unit cube ends up. */
    private static Vector3f centre(String name, Pose pose, float fit) {
        PoseMath.PartTransform t = PoseMath.transform(MODEL, part(name), pose, fit);
        Vector3f half = new Vector3f(t.scale()).mul(0.5f);
        return t.rotation().transform(half).add(t.translation());
    }

    private static void assertAt(float x, float y, float z, Vector3f actual) {
        assertEquals(x, actual.x, EPS, "x");
        assertEquals(y, actual.y, EPS, "y");
        assertEquals(z, actual.z, EPS, "z");
    }

    @Test
    void restPoseDrawsPartsWhereTheyAreModelled() {
        for (ModelPart p : MODEL.parts()) {
            assertAt(p.x(), p.y(), p.z(), centre(p.name(), Pose.REST, 1f));
        }
    }

    @Test
    void strutRunsBetweenItsEndPoints() {
        Model model = new ModelBuilder()
                .strut(Joint.BODY, "limb", ANY, 0.1f, 0.2f, 0.3f, -0.7f, 0.9f, -0.4f, 0.1f)
                .build();
        PoseMath.PartTransform t = PoseMath.transform(model, model.parts().get(0), Pose.REST, 1f);
        Vector3f s = t.scale();
        Vector3f bottom = t.rotation().transform(new Vector3f(s.x / 2f, 0f, s.z / 2f)).add(t.translation());
        Vector3f top = t.rotation().transform(new Vector3f(s.x / 2f, s.y, s.z / 2f)).add(t.translation());
        assertAt(0.1f, 0.2f, 0.3f, bottom);
        assertAt(-0.7f, 0.9f, -0.4f, top);
    }

    @Test
    void openingTheJawLowersItsFrontOnly() {
        Pose open = Pose.REST.jaw(30f);
        assertTrue(centre("jaw", open, 1f).y < part("jaw").y() - 0.1f);
        assertAt(0f, 0f, 0f, centre("skull", open, 1f));
    }

    @Test
    void positivePitchSwingsAHangingLimbAwayAndPositiveRollSwingsItToPlusX() {
        Pose raised = Pose.REST.with(Joint.RIGHT_ARM, JointPose.pitch(-90f));
        assertAt(0.5f, -0.5f, 0.5f, centre("arm", raised, 1f));
        Pose spread = Pose.REST.with(Joint.RIGHT_ARM, JointPose.roll(90f));
        assertAt(1.0f, -0.5f, 0f, centre("arm", spread, 1f));
    }

    @Test
    void childJointsFollowTheirParents() {
        // The prop hangs from the arm, the jaw from the head, and everything from the body.
        Pose raised = Pose.REST.with(Joint.RIGHT_ARM, JointPose.pitch(-90f));
        assertAt(0.5f, -0.5f, 1f, centre("stick", raised, 1f));
        Pose nod = Pose.REST.with(Joint.HEAD, JointPose.REST.moved(0f, 0.25f, 0f));
        assertEquals(part("jaw").y() + 0.25f, centre("jaw", nod, 1f).y, EPS);
        Pose lifted = Pose.REST.with(Joint.BODY, JointPose.REST.moved(0f, 1f, 0f));
        assertEquals(part("stick").y() + 1f, centre("stick", lifted, 1f).y, EPS);
    }

    @Test
    void wholeFigureTurnsAboutTheOrigin() {
        Pose turned = Pose.REST.turned(0f, 0f, 180f);
        assertAt(0f, 0.3f, 0.2f, centre("jaw", turned, 1f));
    }

    @Test
    void scaleOffsetAndFitApplyToTheWholeScene() {
        Pose pose = Pose.scaled(2f).at(0f, 0f, -2f);
        assertEquals((part("jaw").z() * 2f - 2f) * 0.5f, centre("jaw", pose, 0.5f).z, EPS);
        assertEquals(part("jaw").width(), PoseMath.transform(MODEL, part("jaw"), pose, 0.5f).scale().x, EPS);
    }

    @Test
    void extentsCoverEveryCorner() {
        Extents extents = MODEL.extents(Pose.REST);
        assertEquals(0.5, extents.top(), EPS);
        assertEquals(0.25, extents.back(), EPS);
        assertEquals(0.6, extents.halfWidth(), EPS);
    }

    @Test
    void duplicatePartNamesAreRejected() {
        ModelBuilder builder = new ModelBuilder().box(Joint.BODY, "a", ANY, 0, 0, 0, 1, 1, 1);
        assertThrows(IllegalArgumentException.class,
                () -> builder.box(Joint.BODY, "a", ANY, 0, 0, 0, 1, 1, 1));
    }

    @Test
    void timelineDropsFramesPastTheEndAndRejectsDisorder() {
        Timeline timeline = new Timeline(10).at(2, 1, Pose.REST).at(12, 1, Pose.REST);
        assertEquals(1, timeline.build().size());
        assertThrows(IllegalArgumentException.class, () -> timeline.at(5, 1, Pose.REST));
        assertThrows(IllegalArgumentException.class, () -> new Timeline(10).at(1, 1, Pose.REST));
    }
}
