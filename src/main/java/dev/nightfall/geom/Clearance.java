package dev.nightfall.geom;

/**
 * Distances in blocks to the nearest solid block, or {@link Double#POSITIVE_INFINITY} when there is
 * none in range.
 *
 * @param forward from the eye along the view
 * @param left    from the figure's resting spot toward the viewer's left
 * @param right   from the figure's resting spot toward the viewer's right
 * @param up      from the figure's resting spot straight up
 */
public record Clearance(double forward, double left, double right, double up) {
}
