package dev.nightfall.runtime;

import dev.nightfall.anim.Model;
import dev.nightfall.anim.Pose;
import dev.nightfall.figure.FaceMath;
import dev.nightfall.geom.CameraMath;
import dev.nightfall.geom.Vec3;
import dev.nightfall.logic.RunScope;
import dev.nightfall.pack.FigureKind;
import dev.nightfall.pack.Overlay;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A creature's face held in front of its viewer's camera, following where they look. With the pack it
 * is one sprite with a second one framing it; without, the head of the figure built from blocks.
 */
final class FaceActor {

    /** Short, so that following the camera is smooth without lagging behind it. */
    static final int GLIDE_TICKS = 2;
    /** How far behind the face the framing sprite hangs. */
    private static final double FRAME_BEHIND = 0.14;
    private static final Display.Brightness PALE = new Display.Brightness(15, 15);
    private static final Display.Brightness DIM = new Display.Brightness(9, 0);

    private final Spawns spawns;
    private final RunScope<Entity> scope;
    private final Player viewer;
    private final FigureKind kind;
    private final Model head;
    private final FaceMath.Fit fit;
    private final boolean pack;
    /** Overlays belong to the maps world only: scenes frame the face, quick scares do not. */
    private final boolean framed;

    private int shown = -1;
    private int age;
    private ModelFigure blocks;
    private ItemDisplay sprite;
    private ItemDisplay frame;

    /**
     * @param figure the full model whose head is used without the pack
     * @param framed whether the pack face gets an overlay behind it; only inside the maps world
     */
    FaceActor(Spawns spawns, RunScope<Entity> scope, Player viewer, FigureKind kind, Model figure,
              boolean pack, boolean framed) {
        this.spawns = spawns;
        this.scope = scope;
        this.viewer = viewer;
        this.kind = kind;
        this.head = FaceMath.head(figure);
        this.fit = FaceMath.fit(head, pose(0));
        this.pack = pack;
        this.framed = framed;
    }

    /**
     * Shows or moves the face; call every tick it is up.
     *
     * @param appearance a new number brings up a fresh face
     * @param payoff     the final scare rather than a flash
     */
    void show(int appearance, double distance, double right, double up, boolean payoff) {
        Location eye = viewer.getEyeLocation();
        if (appearance != shown) {
            hide();
            shown = appearance;
            age = 0;
            spawn(eye, distance, right, up, payoff);
            return;
        }
        age++;
        if (pack) {
            if (sprite != null) {
                sprite.teleport(spriteAt(eye, distance, right, up));
            }
            if (frame != null) {
                frame.teleport(spriteAt(eye, distance + FRAME_BEHIND, 0, 0));
            }
        } else if (blocks != null) {
            blocks.moveTo(rootAt(eye, distance, right, up));
            if (payoff && age % 4 == 0) {
                blocks.animate(pose(age), fit.scale(), 3);
            }
        }
    }

    void hide() {
        if (blocks != null) {
            blocks.release(scope);
            blocks = null;
        }
        if (sprite != null) {
            scope.release(sprite);
            sprite = null;
        }
        if (frame != null) {
            scope.release(frame);
            frame = null;
        }
        shown = -1;
    }

    private void spawn(Location eye, double distance, double right, double up, boolean payoff) {
        if (!pack) {
            blocks = new ModelFigure(head);
            blocks.spawn(spawns, scope, viewer, rootAt(eye, distance, right, up), pose(0),
                    fit.scale(), DIM, PALE, GLIDE_TICKS);
            return;
        }
        float size = FaceMath.SPRITE_SCALE;
        sprite = spawns.spawn(scope, viewer, spriteAt(eye, distance, right, up), ItemDisplay.class,
                Sprites.sprite(kind.faceModel(), Display.Billboard.CENTER,
                        new Vector3f(size, size, size), new Quaternionf(), PALE, GLIDE_TICKS));
        if (!framed) {
            return;
        }
        Overlay around = payoff ? Overlay.VIGNETTE : Overlay.STATIC;
        frame = spawns.spawn(scope, viewer, spriteAt(eye, distance + FRAME_BEHIND, 0, 0),
                ItemDisplay.class, Sprites.sprite(around.model(), Display.Billboard.CENTER,
                        new Vector3f(1.8f, 1.4f, 0.1f), new Quaternionf(), DIM, GLIDE_TICKS));
    }

    /** The jaw works while the face is up. */
    private static Pose pose(int age) {
        return Pose.REST.jaw(age % 8 < 4 ? 34f : 18f);
    }

    private Location rootAt(Location eye, double distance, double right, double up) {
        Vec3 root = FaceMath.root(vector(eye), eye.getYaw(), eye.getPitch(), fit, distance, right,
                up);
        return new Location(eye.getWorld(), root.x(), root.y(), root.z(),
                CameraMath.facingYaw(eye.getYaw()), CameraMath.facingPitch(eye.getPitch()));
    }

    private static Location spriteAt(Location eye, double distance, double right, double up) {
        Vec3 at = FaceMath.sprite(vector(eye), eye.getYaw(), eye.getPitch(), distance, right, up);
        return new Location(eye.getWorld(), at.x(), at.y(), at.z());
    }

    private static Vec3 vector(Location location) {
        return new Vec3(location.getX(), location.getY(), location.getZ());
    }
}
