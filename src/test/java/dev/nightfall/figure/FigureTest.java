package dev.nightfall.figure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.nightfall.anim.Model;
import dev.nightfall.anim.ModelPart;
import dev.nightfall.anim.Pose;
import dev.nightfall.anim.PoseMath;
import dev.nightfall.game.SceneDef;
import dev.nightfall.game.Scenes;
import dev.nightfall.geom.CameraMath;
import dev.nightfall.geom.Vec3;
import dev.nightfall.scare.Scare;
import dev.nightfall.scare.ScareRegistry;
import java.util.List;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class FigureTest {

    @Test
    void everySceneCreatureHasAThinFallbackShapeWithEyes() {
        for (SceneDef scene : Scenes.all()) {
            Model shade = ShadeModels.of(scene.figure());
            assertTrue(shade.parts().size() >= 20 && shade.parts().size() <= 60, scene.id());
            assertTrue(shade.parts().stream().anyMatch(ModelPart::glows), scene.id());
            // Little of it shines: it is a shape in the dark.
            assertTrue(shade.parts().stream().filter(ModelPart::glows).count() <= 3, scene.id());
            var extents = shade.extents(Pose.REST);
            assertTrue(extents.top() > 0.8f && extents.top() < 3.2f, scene.id() + " " + extents);
        }
        assertTrue(ShadeModels.arm().extents(Pose.REST).halfWidth() < 0.6f);
    }

    /** The nearest point of every head, at every look angle, is 0.4 to 0.7 blocks from the eye. */
    @Test
    void theFaceSitsPointBlankOnTheLineOfSight() {
        List<Scare> scares = ScareRegistry.defaults().all();
        Vec3 eye = new Vec3(10.0, 65.62, -4.0);
        for (Scare scare : scares) {
            Model head = FaceMath.head(scare.model());
            assertTrue(head.parts().size() >= 3, scare.id());
            Pose pose = Pose.REST.jaw(30f);
            FaceMath.Fit fit = FaceMath.fit(head, pose);
            for (float[] look : new float[][] {{0, 0}, {137, 55}, {-91, -70}}) {
                for (double distance : new double[] {0.4, 0.5, 0.7}) {
                    Vec3 root = FaceMath.root(eye, look[0], look[1], fit, distance, 0, 0);
                    Vec3 forward = CameraMath.forward(look[0], look[1]);
                    Vec3 up = CameraMath.up(look[0], look[1]);
                    Vec3 right = CameraMath.right(look[0]);
                    double nearest = Double.POSITIVE_INFINITY;
                    double low = 0;
                    double high = 0;
                    for (ModelPart part : head.parts()) {
                        for (Vector3f c : PoseMath.corners(
                                PoseMath.transform(head, part, pose, fit.scale()))) {
                            // The entity is turned back to the viewer: its +Z points at the eye.
                            Vec3 world = root.add(right.scale(c.x)).add(up.scale(c.y))
                                    .add(forward.scale(-c.z)).subtract(eye);
                            nearest = Math.min(nearest, world.dot(forward));
                            low = Math.min(low, world.dot(up));
                            high = Math.max(high, world.dot(up));
                        }
                    }
                    assertEquals(distance, nearest, 1e-3, scare.id());
                    assertTrue(Math.abs(low + high) < 0.02, scare.id() + " not centred");
                    assertTrue(high - low > 0.3 && high - low < 0.7, scare.id() + " " + (high - low));
                }
            }
        }
    }

    @Test
    void theSpriteGoesStraightAhead() {
        Vec3 at = FaceMath.sprite(new Vec3(0, 0, 0), 0f, 0f, 0.5, 0, 0);
        assertEquals(0.0, at.distance(new Vec3(0, 0, 0.5)), 1e-9);
    }
}
