package dev.nightfall.map;

/** A block position inside a map. */
public record Pos(int x, int y, int z) {

    public Pos offset(int dx, int dy, int dz) {
        return new Pos(x + dx, y + dy, z + dz);
    }
}
