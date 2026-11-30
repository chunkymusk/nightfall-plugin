package dev.nightfall.geom;

/**
 * How far a figure reaches from its origin, in model units.
 *
 * @param back      behind the origin, away from the viewer
 * @param halfWidth to either side
 * @param top       above the origin
 */
public record Extents(double back, double halfWidth, double top) {
}
