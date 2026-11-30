package dev.nightfall.map;

/** The direction a flat overlay faces: away from the block it lies on. */
public enum Face {
    NORTH(0, 0, -1), SOUTH(0, 0, 1), EAST(1, 0, 0), WEST(-1, 0, 0), UP(0, 1, 0);

    public final int x;
    public final int y;
    public final int z;

    Face(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }
}
