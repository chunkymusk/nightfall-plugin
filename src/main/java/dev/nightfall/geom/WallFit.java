package dev.nightfall.geom;

/**
 * Keeps a figure out of walls and ceilings. Scaling size and distance by the same factor keeps the
 * on-screen appearance unchanged while pulling the figure toward the eye; a small sideways or
 * downward shift is tried first so it does not shrink more than necessary.
 *
 * @param scale      factor for distance and model size, in [{@link #MIN_SCALE}, 1]
 * @param maxRecede  how far behind its resting spot the figure may start, in model units
 * @param shiftRight blocks to move toward the viewer's right, negative for left
 * @param shiftDown  blocks to lower the figure
 */
public record WallFit(double scale, double maxRecede, double shiftRight, double shiftDown) {

    public static final double MIN_SCALE = 0.25;
    /** Largest sideways shift in model units; more would push the face off centre. */
    public static final double MAX_SIDE_SHIFT = 0.3;
    /** Largest downward shift in model units. */
    public static final double MAX_DOWN_SHIFT = 0.25;

    /**
     * Scale needed for the wall ahead alone. This decides where the side and ceiling rays start.
     *
     * @param forward        distance from the eye to the first solid block along the view
     * @param restDistance   nominal eye-to-origin distance
     * @param modelBackDepth how far the model extends behind its origin
     */
    public static double forwardScale(double forward, double restDistance, double modelBackDepth) {
        return clampScale(forward / (restDistance + modelBackDepth));
    }

    /**
     * @param room            distances to the surrounding blocks
     * @param model           size of the figure
     * @param restDistance    nominal eye-to-origin distance
     * @param preferredRecede starting offset when there is plenty of room
     */
    public static WallFit compute(Clearance room, Extents model, double restDistance,
                                  double preferredRecede) {
        double half = model.halfWidth();
        double near = Math.min(room.left(), room.right());
        double scale = Math.min(
                forwardScale(room.forward(), restDistance, model.back()),
                Math.min(
                        // The whole width must fit between the walls...
                        ratio(room.left() + room.right(), 2 * half),
                        Math.min(
                                // ...without shifting further than allowed away from the nearer one.
                                ratio(near, half - MAX_SIDE_SHIFT),
                                ratio(room.up(), model.top() - MAX_DOWN_SHIFT))));
        scale = clampScale(scale);

        double reach = half * scale;
        double shift = 0.0;
        if (room.left() + room.right() < 2 * reach) {
            // Only possible at the minimum scale: sit in the middle of the gap.
            shift = (room.right() - room.left()) / 2;
        } else if (room.left() < reach) {
            shift = reach - room.left();
        } else if (room.right() < reach) {
            shift = room.right() - reach;
        }
        shift = clamp(shift, -MAX_SIDE_SHIFT * scale, MAX_SIDE_SHIFT * scale);
        double down = clamp(model.top() * scale - room.up(), 0.0, MAX_DOWN_SHIFT * scale);

        double behind = room.forward() / scale - (restDistance + model.back());
        return new WallFit(scale, clamp(behind, 0.0, preferredRecede), shift, down);
    }

    /** This fit, scaled toward the eye if needed so that the scale is no more than {@code limit}. */
    public WallFit atMost(double limit) {
        if (scale <= limit) {
            return this;
        }
        double ratio = limit / scale;
        return new WallFit(limit, maxRecede, shiftRight * ratio, shiftDown * ratio);
    }

    /** {@code available / needed}, unlimited when nothing is needed. */
    private static double ratio(double available, double needed) {
        return needed > 0 ? available / needed : Double.POSITIVE_INFINITY;
    }

    private static double clampScale(double scale) {
        return clamp(scale, MIN_SCALE, 1.0);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
