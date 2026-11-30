package dev.nightfall.runtime;

import dev.nightfall.anim.Model;
import dev.nightfall.anim.ModelPart;
import dev.nightfall.anim.Pose;
import dev.nightfall.anim.PoseMath;
import dev.nightfall.geom.Follow;
import dev.nightfall.logic.RunScope;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;

/** The block display entities of one figure. It moves and changes pose smoothly. */
final class ModelFigure {

    /** Ticks the client takes to glide to a new position: within the 2 to 5 that look smooth. */
    static final int GLIDE_TICKS = 3;

    private record Piece(ModelPart part, BlockDisplay display) {
    }

    private final Model model;
    private final List<Piece> pieces = new ArrayList<>();
    private final Follow follow = new Follow();

    ModelFigure(Model model) {
        this.model = model;
    }

    /**
     * Spawns every part at {@code root}.
     *
     * @param lit  brightness of ordinary parts
     * @param glow brightness of the glowing parts
     * @return false if any part was refused; what was spawned belongs to the scope either way
     */
    boolean spawn(Spawns spawns, RunScope<Entity> scope, Player viewer, Location root, Pose pose,
                  float fit, Display.Brightness lit, Display.Brightness glow, int glideTicks) {
        follow.moveTo(root.getX(), root.getY(), root.getZ(), root.getYaw(), root.getPitch());
        for (ModelPart part : model.parts()) {
            BlockDisplay spawned = spawns.spawn(scope, viewer, root, BlockDisplay.class,
                    display -> {
                        display.setBlock(part.material().createBlockData());
                        display.setBrightness(part.glows() ? glow : lit);
                        display.setTeleportDuration(glideTicks);
                        display.setTransformation(transformation(part, pose, fit));
                    });
            if (spawned == null) {
                return false;
            }
            pieces.add(new Piece(part, spawned));
        }
        return true;
    }

    /** Animates every part to the new pose; 0 interpolation ticks snaps there. */
    void animate(Pose pose, float fit, int interpolationTicks) {
        for (Piece piece : pieces) {
            BlockDisplay display = piece.display();
            if (display.isValid()) {
                display.setInterpolationDelay(0);
                display.setInterpolationDuration(interpolationTicks);
                display.setTransformation(transformation(piece.part(), pose, fit));
            }
        }
    }

    /** Glides the figure (never the player) to a new place, if it is one. */
    void moveTo(Location root) {
        if (!follow.moveTo(root.getX(), root.getY(), root.getZ(), root.getYaw(), root.getPitch())) {
            return;
        }
        for (Piece piece : pieces) {
            if (piece.display().isValid()) {
                piece.display().teleport(root);
            }
        }
    }

    /** Removes the figure before its run ends. */
    void release(RunScope<Entity> scope) {
        pieces.forEach(piece -> scope.release(piece.display()));
        pieces.clear();
    }

    private Transformation transformation(ModelPart part, Pose pose, float fit) {
        PoseMath.PartTransform t = PoseMath.transform(model, part, pose, fit);
        return new Transformation(t.translation(), t.rotation(), t.scale(), new Quaternionf());
    }
}
