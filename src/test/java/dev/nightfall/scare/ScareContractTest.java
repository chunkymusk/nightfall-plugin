package dev.nightfall.scare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.nightfall.anim.Joint;
import dev.nightfall.anim.Keyframe;
import dev.nightfall.anim.ModelPart;
import dev.nightfall.anim.Pose;
import dev.nightfall.anim.PoseMath;
import dev.nightfall.anim.Stage;
import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.classfile.constantpool.StringEntry;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.bukkit.Material;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** Rules every quick scare has to follow. */
class ScareContractTest {

    private static final List<Scare> SCARES = ScareRegistry.defaults().all();

    private static final List<Space> SPACES = List.of(
            Space.OPEN, new Space(0f, 0.6f, 0.5f), new Space(1.2f, 1.0f, 0.9f));

    /** Every pose seen in front of the camera. */
    private static List<Pose> poses(Scare scare, int duration, Space space) {
        List<Pose> poses = new ArrayList<>();
        poses.add(scare.spawnPose(space));
        scare.keyframes(duration, space).forEach(frame -> poses.add(frame.pose()));
        return poses;
    }

    /** The string constants of a Paper API class, read without loading it. */
    private static Set<String> stringConstants(String resource) throws IOException {
        Set<String> strings = new HashSet<>();
        try (InputStream in = Material.class.getResourceAsStream(resource)) {
            for (PoolEntry entry : ClassFile.of().parse(in.readAllBytes()).constantPool()) {
                if (entry instanceof StringEntry text) {
                    strings.add(text.stringValue());
                }
            }
        }
        return strings;
    }

    private static Vector3f centre(Scare scare, ModelPart part, Pose pose) {
        Vector3f sum = new Vector3f();
        for (Vector3f corner : PoseMath.corners(PoseMath.transform(scare.model(), part, pose, 1f))) {
            sum.add(corner);
        }
        return sum.div(8f);
    }

    /** Middle of everything attached to the head. */
    private static Vector3f face(Scare scare, Pose pose) {
        Vector3f sum = new Vector3f();
        int count = 0;
        for (ModelPart part : scare.model().parts()) {
            if (part.joint() == Joint.HEAD) {
                sum.add(centre(scare, part, pose));
                count++;
            }
        }
        return sum.div(count);
    }

    @Test
    void modelsAreDetailedButBoundedAndHaveAHead() {
        for (Scare scare : SCARES) {
            List<ModelPart> parts = scare.model().parts();
            assertTrue(parts.size() >= 20 && parts.size() <= 90, scare.id() + " " + parts.size());
            assertTrue(parts.stream().anyMatch(p -> p.joint() == Joint.HEAD), scare.id());
            assertTrue(parts.stream().anyMatch(ModelPart::glows), scare.id() + " has nothing glowing");
        }
    }

    /** A block display cannot show an item; {@code Material.isBlock()} would need a server. */
    @Test
    void everyPartIsABlock() throws IOException {
        Set<String> blocks = stringConstants("/org/bukkit/block/BlockType.class");
        assertTrue(blocks.contains("brown_wool") && !blocks.contains("iron_ingot"),
                "could not read the block list");
        for (Scare scare : SCARES) {
            for (ModelPart part : scare.model().parts()) {
                assertTrue(blocks.contains(part.material().name().toLowerCase(Locale.ROOT)),
                        scare.id() + " " + part.name() + " " + part.material());
            }
        }
    }

    @Test
    void eachScareHasItsOwnScreamAndSilhouette() {
        long screams = SCARES.stream()
                .map(scare -> scare.defaultSounds().stream()
                        .filter(cue -> cue.tick() == scare.hitTick())
                        .map(cue -> cue.key().asString() + " " + cue.pitch())
                        .collect(java.util.stream.Collectors.toSet()))
                .distinct().count();
        assertEquals(SCARES.size(), screams);
        long shapes = SCARES.stream()
                .map(scare -> scare.model().extents(Pose.REST))
                .distinct().count();
        assertEquals(SCARES.size(), shapes);
    }

    @Test
    void timingLeavesRoomForTheBuildUpAndTheHit() {
        for (Scare scare : SCARES) {
            assertTrue(scare.hitTick() >= 12, scare.id());
            assertTrue(scare.defaultDurationTicks() >= scare.minDurationTicks(), scare.id());
            assertTrue(scare.defaultDurationTicks() <= scare.maxDurationTicks(), scare.id());
        }
    }

    @Test
    void keyframesAreOrderedAndInsideTheDuration() {
        for (Scare scare : SCARES) {
            for (int duration : new int[] {1, 3, scare.minDurationTicks(),
                    scare.defaultDurationTicks(), scare.maxDurationTicks()}) {
                for (Space space : SPACES) {
                    int previous = 1;
                    for (Keyframe frame : scare.keyframes(duration, space)) {
                        assertTrue(frame.tick() > previous, scare.id());
                        assertTrue(frame.tick() < duration, scare.id());
                        assertTrue(frame.interpolationTicks() >= 0, scare.id());
                        previous = frame.tick();
                    }
                }
            }
        }
    }

    @Test
    void theLungeStartsOnTheHitTickAndIsFast() {
        for (Scare scare : SCARES) {
            Keyframe hit = scare.keyframes(scare.defaultDurationTicks(), Space.OPEN).stream()
                    .filter(f -> f.tick() == scare.hitTick()).findFirst().orElseThrow(
                            () -> new AssertionError(scare.id() + " has no keyframe on its hit tick"));
            assertTrue(hit.interpolationTicks() >= 1 && hit.interpolationTicks() <= 4, scare.id());
        }
    }

    @Test
    void theFigureNeverPassesThroughTheCamera() {
        for (Scare scare : SCARES) {
            for (Space space : SPACES) {
                for (Pose pose : poses(scare, scare.maxDurationTicks(), space)) {
                    for (ModelPart part : scare.model().parts()) {
                        for (Vector3f corner : PoseMath.corners(
                                PoseMath.transform(scare.model(), part, pose, 1f))) {
                            assertTrue(corner.z < Stage.REST_DISTANCE - 0.25,
                                    scare.id() + " " + part.name() + " z=" + corner.z);
                        }
                    }
                }
            }
        }
    }

    @Test
    void afterTheLungeTheFaceIsPointBlankAndOnScreen() {
        for (Scare scare : SCARES) {
            for (Space space : SPACES) {
                List<Keyframe> after = scare.keyframes(scare.defaultDurationTicks(), space).stream()
                        .filter(f -> f.tick() >= scare.hitTick()).toList();
                assertTrue(after.size() >= 5, scare.id() + " barely moves after the hit");
                for (Keyframe frame : after) {
                    Vector3f face = face(scare, frame.pose());
                    String where = scare.id() + " tick " + frame.tick() + " face " + face;
                    assertTrue(Math.abs(face.x) < 0.35f, where);
                    assertTrue(Math.abs(face.y) < 0.45f, where);
                    // Less than 1.6 blocks from the eye to the middle of the head.
                    assertTrue(face.z > Stage.REST_DISTANCE - 1.6, where);
                }
                float closest = 0f;
                for (Keyframe frame : after) {
                    for (ModelPart part : scare.model().parts()) {
                        if (part.joint() != Joint.HEAD) {
                            continue;
                        }
                        for (Vector3f corner : PoseMath.corners(
                                PoseMath.transform(scare.model(), part, frame.pose(), 1f))) {
                            closest = Math.max(closest, corner.z);
                        }
                    }
                }
                assertTrue(closest > Stage.REST_DISTANCE - 1.0, scare.id() + " stops at " + closest);
            }
        }
    }

    @Test
    void theFigureStartsNoFartherThanTheRoomAllows() {
        for (Scare scare : SCARES) {
            Pose spawn = scare.spawnPose(new Space(0f, 0.6f, 0.5f));
            assertEquals(0f, spawn.offsetZ(), 1e-4f, scare.id());
        }
    }

    @Test
    void everyScareHasABuildUpAndALayeredHit() {
        for (Scare scare : SCARES) {
            List<SoundCue> sounds = scare.defaultSounds();
            assertTrue(sounds.stream().anyMatch(c -> c.tick() < scare.hitTick()), scare.id());
            assertTrue(sounds.stream().filter(c -> c.tick() == scare.hitTick()).count() >= 3,
                    scare.id());
            for (SoundCue cue : sounds) {
                assertTrue(cue.tick() >= 0 && cue.tick() < scare.defaultDurationTicks(), scare.id());
                assertTrue(cue.pitch() >= 0.5f && cue.pitch() <= 2f, scare.id() + " " + cue);
                assertTrue(cue.volume() > 0f, scare.id());
            }
        }
    }

    /** The pinned Paper API names every vanilla sound as a string constant in {@code Sound}. */
    @Test
    void everySoundKeyExistsInThePaperApi() throws IOException {
        Set<String> known = stringConstants("/org/bukkit/Sound.class");
        assertTrue(known.contains("entity.warden.roar"), "could not read the sound list");
        for (Scare scare : SCARES) {
            for (SoundCue cue : scare.defaultSounds()) {
                assertEquals("minecraft", cue.key().namespace());
                assertTrue(known.contains(cue.key().value()), scare.id() + ": " + cue.key().value());
            }
        }
    }

    @Test
    void blindnessPulsesStartAtOnceAndEndWithTheScare() {
        for (Scare scare : SCARES) {
            int duration = scare.defaultDurationTicks();
            assertTrue(scare.blindnessOn(0, duration), scare.id());
            assertTrue(!scare.blindnessOn(duration, duration), scare.id());
            assertTrue(!scare.blindnessOn(5, duration), scare.id());
        }
    }
}
