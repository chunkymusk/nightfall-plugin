package dev.nightfall.map;

import dev.nightfall.geom.Vec3;
import dev.nightfall.pack.Overlay;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The blueprint of one walkable map: every block, the places a script refers to by name, and the
 * geometry questions the scene asks (where can one walk, what can be seen). Plain data; the runtime
 * turns it into real blocks in the hidden maps world.
 *
 * <p>Block strings are block data without the {@code minecraft:} namespace, such as
 * {@code dark_oak_stairs[facing=east]}. The floor is at y = 1 and one walks at y = 2.
 */
public final class BlockMap {

    /** The height of the feet of someone walking in a map. */
    public static final int WALK_Y = 2;
    /** Surrounds the whole map; opaque, so that no sky light gets in. */
    public static final String SHELL = "black_concrete";

    private static final Set<String> NOT_COLLIDING = Set.of("air", "cave_air", "light",
            "short_grass", "fern", "dead_bush", "short_dry_grass", "leaf_litter");
    private static final Set<String> SEE_THROUGH = Set.of("iron_bars", "cobweb", "iron_chain",
            "ladder", "lightning_rod");

    /** A named box of cells; both ends are inside. */
    public record Zone(String name, int x1, int z1, int x2, int z2) {

        public boolean contains(double x, double z) {
            return x >= x1 && x < x2 + 1 && z >= z1 && z < z2 + 1;
        }

        /** The middle of the zone's floor. */
        public Vec3 centre() {
            return new Vec3((x1 + x2 + 1) / 2.0, WALK_Y, (z1 + z2 + 1) / 2.0);
        }
    }

    /** A named place to stand, with the direction faced (Minecraft yaw). */
    public record Spot(String name, double x, double y, double z, float yaw) {

        public Vec3 position() {
            return new Vec3(x, y, z);
        }
    }

    /** A block that differs from the blueprint for a while. */
    public record Change(Pos pos, String data) {
    }

    /**
     * A flat resource pack sprite on a wall or floor.
     *
     * @param cell the open cell in front of the surface
     * @param face the way the sprite faces
     */
    public record Decal(Overlay overlay, Pos cell, Face face, float width, float height) {

        /** Where the sprite's middle is: just off the surface behind the cell. */
        public Vec3 centre() {
            double lift = 0.49;
            return new Vec3(cell.x() + 0.5 - face.x * lift, cell.y() + 0.5 - face.y * lift,
                    cell.z() + 0.5 - face.z * lift);
        }
    }

    private final int sizeX;
    private final int sizeY;
    private final int sizeZ;
    private final String[] blocks;
    private final Spot spawn;
    private final Map<String, Zone> zones;
    private final Map<String, Spot> spots;
    private final Map<String, Spot> arms;
    private final Map<String, List<Pos>> lamps;
    private final Map<String, List<Change>> pieces;
    private final List<Decal> decals;
    private final Set<String> steady;
    private final Map<String, List<Pos>> switches;
    private final Map<String, Vec3> props;

    BlockMap(int sizeX, int sizeY, int sizeZ, String[] blocks, Spot spawn, Map<String, Zone> zones,
             Map<String, Spot> spots, Map<String, Spot> arms, Map<String, List<Pos>> lamps,
             Map<String, List<Change>> pieces, List<Decal> decals, Set<String> steady,
             Map<String, List<Pos>> switches, Map<String, Vec3> props) {
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.blocks = blocks.clone();
        this.spawn = spawn;
        this.zones = Collections.unmodifiableMap(zones);
        this.spots = Collections.unmodifiableMap(spots);
        this.arms = Collections.unmodifiableMap(arms);
        this.lamps = Collections.unmodifiableMap(lamps);
        this.pieces = Collections.unmodifiableMap(pieces);
        this.decals = List.copyOf(decals);
        this.steady = Set.copyOf(steady);
        this.switches = Collections.unmodifiableMap(switches);
        this.props = Collections.unmodifiableMap(props);
    }

    public int sizeX() {
        return sizeX;
    }

    public int sizeY() {
        return sizeY;
    }

    public int sizeZ() {
        return sizeZ;
    }

    public Spot spawn() {
        return spawn;
    }

    public Map<String, Zone> zones() {
        return zones;
    }

    public Map<String, Spot> spots() {
        return spots;
    }

    public Map<String, Spot> arms() {
        return arms;
    }

    public Map<String, List<Pos>> lamps() {
        return lamps;
    }

    /**
     * Named set pieces: blocks that change during a scene (a door slams or swings open, a chair
     * turns, a lever is thrown). Applying one sets every block it lists.
     */
    public Map<String, List<Change>> pieces() {
        return pieces;
    }

    /** Lamps that are lit from the start: the pools of light the map is seen by. */
    public Set<String> steady() {
        return steady;
    }

    /** Blocks the player can use (right-click): levers, doors, the table a key lies on. */
    public Map<String, List<Pos>> switches() {
        return switches;
    }

    /** The switch, if any, that a used block belongs to. */
    public java.util.Optional<String> switchAt(Pos pos) {
        return switches.entrySet().stream().filter(e -> e.getValue().contains(pos))
                .map(Map.Entry::getKey).findFirst();
    }

    /** Small things lying in the map that can be taken, such as a key: where each one floats. */
    public Map<String, Vec3> props() {
        return props;
    }

    public List<Decal> decals() {
        return decals;
    }

    public boolean inside(int x, int y, int z) {
        return x >= 0 && y >= 0 && z >= 0 && x < sizeX && y < sizeY && z < sizeZ;
    }

    /** The block data at a cell; everything outside the map counts as shell. */
    public String block(int x, int y, int z) {
        return inside(x, y, z) ? blocks[(y * sizeZ + z) * sizeX + x] : SHELL;
    }

    /** The block's name without its states. */
    public String name(int x, int y, int z) {
        return nameOf(block(x, y, z));
    }

    public static String nameOf(String data) {
        int states = data.indexOf('[');
        return states < 0 ? data : data.substring(0, states);
    }

    /** Whether someone can walk through the cell without being stopped or slowed. */
    public boolean passable(int x, int y, int z) {
        String data = block(x, y, z);
        String name = nameOf(data);
        return NOT_COLLIDING.contains(name) || name.endsWith("_carpet")
                || (name.endsWith("_door") && data.contains("open=true"));
    }

    /** Whether someone fits standing in this cell: room for feet and head, and a floor. */
    public boolean walkable(int x, int y, int z) {
        return inside(x, y, z) && passable(x, y, z) && passable(x, y + 1, z)
                && !passable(x, y - 1, z);
    }

    /** Whether a position on the floor, in map coordinates, can be stood on. */
    public boolean walkableAt(double x, double z) {
        return walkable((int) Math.floor(x), WALK_Y, (int) Math.floor(z));
    }

    /** Whether the cell stops sight. */
    public boolean opaque(int x, int y, int z) {
        String name = name(x, y, z);
        return !passable(x, y, z) && !SEE_THROUGH.contains(name) && !name.endsWith("_fence")
                && !name.endsWith("_pane");
    }

    /** Whether nothing solid lies between two points. */
    public boolean lineOfSight(Vec3 from, Vec3 to) {
        double dx = to.x() - from.x();
        double dy = to.y() - from.y();
        double dz = to.z() - from.z();
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        int steps = (int) Math.ceil(length / 0.2);
        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            if (opaque((int) Math.floor(from.x() + dx * t), (int) Math.floor(from.y() + dy * t),
                    (int) Math.floor(from.z() + dz * t))) {
                return false;
            }
        }
        return true;
    }

    /** How many steps each reachable floor cell is from {@code start}, walking. */
    public Map<Pos, Integer> distances(Pos start) {
        Map<Pos, Integer> distances = new HashMap<>();
        if (!walkable(start.x(), start.y(), start.z())) {
            return distances;
        }
        ArrayDeque<Pos> queue = new ArrayDeque<>();
        distances.put(start, 0);
        queue.add(start);
        while (!queue.isEmpty()) {
            Pos at = queue.remove();
            for (Pos next : neighbours(at)) {
                if (!distances.containsKey(next) && walkable(next.x(), next.y(), next.z())) {
                    distances.put(next, distances.get(at) + 1);
                    queue.add(next);
                }
            }
        }
        return distances;
    }

    /**
     * The shortest walk from one floor cell to another, both ends included.
     *
     * @return an empty list if there is none
     */
    public List<Pos> path(Pos from, Pos to) {
        // Distances from the goal, then downhill from the start.
        Map<Pos, Integer> distances = distances(to);
        Integer left = distances.get(from);
        if (left == null) {
            return List.of();
        }
        List<Pos> path = new ArrayList<>();
        Pos at = from;
        path.add(at);
        while (left > 0) {
            for (Pos next : neighbours(at)) {
                Integer distance = distances.get(next);
                if (distance != null && distance == left - 1) {
                    at = next;
                    break;
                }
            }
            left--;
            path.add(at);
        }
        return List.copyOf(path);
    }

    private static List<Pos> neighbours(Pos at) {
        return List.of(at.offset(1, 0, 0), at.offset(-1, 0, 0), at.offset(0, 0, 1),
                at.offset(0, 0, -1));
    }
}
