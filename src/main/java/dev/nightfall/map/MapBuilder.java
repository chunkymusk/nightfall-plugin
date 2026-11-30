package dev.nightfall.map;

import dev.nightfall.geom.Vec3;
import dev.nightfall.pack.Overlay;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Builds a {@link BlockMap}: the volume starts solid, rooms are carved out of it, then furnished.
 * Carve every room before placing props. The weathering is seeded, so a map is the same every time.
 */
public final class MapBuilder {

    private static final int FLOOR_Y = BlockMap.WALK_Y - 1;
    private static final String AIR = "air";

    private final int sizeX;
    private final int sizeY;
    private final int sizeZ;
    private final String[] blocks;
    private final Random random;
    private final Map<String, BlockMap.Zone> zones = new LinkedHashMap<>();
    private final Map<String, BlockMap.Spot> spots = new LinkedHashMap<>();
    private final Map<String, BlockMap.Spot> arms = new LinkedHashMap<>();
    private final Map<String, List<Pos>> lamps = new LinkedHashMap<>();
    private final Map<String, List<BlockMap.Change>> pieces = new LinkedHashMap<>();
    private final List<BlockMap.Decal> decals = new ArrayList<>();
    private final Set<String> steady = new HashSet<>();
    private final Map<String, List<Pos>> switches = new LinkedHashMap<>();
    private final Map<String, Vec3> props = new LinkedHashMap<>();
    private BlockMap.Spot spawn;
    private int fillLevel;
    private int fillSpacing;

    public MapBuilder(int sizeX, int sizeY, int sizeZ, long seed, Palette filler) {
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.random = new Random(seed);
        this.blocks = new String[sizeX * sizeY * sizeZ];
        fill(0, 0, 0, sizeX - 1, sizeY - 1, sizeZ - 1, filler);
    }

    public MapBuilder set(int x, int y, int z, String data) {
        if (x < 0 || y < 0 || z < 0 || x >= sizeX || y >= sizeY || z >= sizeZ) {
            throw new IllegalArgumentException("Outside the map: " + x + " " + y + " " + z);
        }
        blocks[(y * sizeZ + z) * sizeX + x] = data;
        return this;
    }

    private String get(int x, int y, int z) {
        return blocks[(y * sizeZ + z) * sizeX + x];
    }

    public MapBuilder fill(int x1, int y1, int z1, int x2, int y2, int z2, Palette palette) {
        for (int y = y1; y <= y2; y++) {
            for (int z = z1; z <= z2; z++) {
                for (int x = x1; x <= x2; x++) {
                    set(x, y, z, palette.pick(random));
                }
            }
        }
        return this;
    }

    public MapBuilder fill(int x1, int y1, int z1, int x2, int y2, int z2, String data) {
        return fill(x1, y1, z1, x2, y2, z2, Palette.of(data));
    }

    /**
     * Hollows out a room or passage: a floor, {@code height} cells of air above it, a ceiling, and
     * the wall palette on the solid cells all around.
     */
    public MapBuilder carve(int x1, int z1, int x2, int z2, int height, Palette floor,
                            Palette walls, Palette ceiling) {
        int top = FLOOR_Y + height;
        for (int z = z1 - 1; z <= z2 + 1; z++) {
            for (int x = x1 - 1; x <= x2 + 1; x++) {
                boolean inside = x >= x1 && x <= x2 && z >= z1 && z <= z2;
                if (inside) {
                    set(x, FLOOR_Y, z, floor.pick(random));
                    for (int y = FLOOR_Y + 1; y <= top; y++) {
                        set(x, y, z, AIR);
                    }
                    if (!get(x, top + 1, z).equals(AIR)) {
                        set(x, top + 1, z, ceiling.pick(random));
                    }
                } else {
                    for (int y = FLOOR_Y + 1; y <= top; y++) {
                        if (!get(x, y, z).equals(AIR)) {
                            set(x, y, z, walls.pick(random));
                        }
                    }
                }
            }
        }
        return this;
    }

    /** Scatters non-solid litter over floor cells of a region that are still empty. */
    public MapBuilder litter(int x1, int z1, int x2, int z2, double chance, Palette palette) {
        for (int z = z1; z <= z2; z++) {
            for (int x = x1; x <= x2; x++) {
                if (get(x, BlockMap.WALK_Y, z).equals(AIR)
                        && !get(x, FLOOR_Y, z).equals(AIR) && random.nextDouble() < chance) {
                    set(x, BlockMap.WALK_Y, z, palette.pick(random));
                }
            }
        }
        return this;
    }

    /** Hangs cobwebs high up: along the walls at {@code y}, well above head height. */
    public MapBuilder cobwebs(int x1, int z1, int x2, int z2, int y, double chance) {
        if (y <= BlockMap.WALK_Y + 1) {
            throw new IllegalArgumentException("Cobwebs must stay above head height");
        }
        for (int z = z1; z <= z2; z++) {
            for (int x = x1; x <= x2; x++) {
                boolean edge = x == x1 || x == x2 || z == z1 || z == z2;
                boolean corner = (x == x1 || x == x2) && (z == z1 || z == z2);
                if (get(x, y, z).equals(AIR)
                        && (corner || (edge && random.nextDouble() < chance))) {
                    set(x, y, z, "cobweb");
                }
            }
        }
        return this;
    }

    /** A bed along the z axis, foot at {@code z}, head one further north or south. */
    public MapBuilder bed(String colour, int x, int z, boolean headSouth) {
        String facing = headSouth ? "south" : "north";
        set(x, BlockMap.WALK_Y, z, colour + "_bed[facing=" + facing + ",part=foot]");
        return set(x, BlockMap.WALK_Y, z + (headSouth ? 1 : -1),
                colour + "_bed[facing=" + facing + ",part=head]");
    }

    public MapBuilder spawn(int x, int z, float yaw) {
        spawn = new BlockMap.Spot("spawn", x + 0.5, BlockMap.WALK_Y, z + 0.5, yaw);
        return this;
    }

    public MapBuilder zone(String name, int x1, int z1, int x2, int z2) {
        zones.put(name, new BlockMap.Zone(name, x1, z1, x2, z2));
        return this;
    }

    /** A place a figure may be seen at. */
    public MapBuilder spot(String name, int x, int z) {
        spots.put(name, new BlockMap.Spot(name, x + 0.5, BlockMap.WALK_Y, z + 0.5, 180f));
        return this;
    }

    /** A corner a long arm may reach out from, towards {@code yaw}. */
    public MapBuilder arm(String name, double x, double y, double z, float yaw) {
        arms.put(name, new BlockMap.Spot(name, x, y, z, yaw));
        return this;
    }

    /** A dead lamp that a script may flicker; several positions may share a name. */
    public MapBuilder lamp(String name, int x, int y, int z) {
        set(x, y, z, "redstone_lamp[lit=false]");
        lamps.computeIfAbsent(name, ignored -> new ArrayList<>()).add(new Pos(x, y, z));
        return this;
    }

    /**
     * A decorative door set into a wall, standing open until the script slams it. The cell behind it
     * stays solid, so it never shuts anyone in or out.
     */
    public MapBuilder slamDoor(String name, int x, int z, String wood, String facing) {
        String base = wood + "_door[facing=" + facing + ",hinge=left,";
        set(x, BlockMap.WALK_Y, z, base + "half=lower,open=true]");
        set(x, BlockMap.WALK_Y + 1, z, base + "half=upper,open=true]");
        pieces.put(name, List.of(
                new BlockMap.Change(new Pos(x, BlockMap.WALK_Y, z), base + "half=lower,open=false]"),
                new BlockMap.Change(new Pos(x, BlockMap.WALK_Y + 1, z),
                        base + "half=upper,open=false]")));
        return this;
    }

    /**
     * The way out: a door set into a wall that stands open when the player arrives and slams behind
     * them ({@code name}), can be used (switch {@code name}), and opens again ({@code name_open})
     * once the player has what unlocks it. Behind it is only darkness.
     */
    public MapBuilder exitDoor(String name, int x, int z, String wood, String facing, int behindX,
                               int behindZ) {
        slamDoor(name, x, z, wood, facing);
        String base = wood + "_door[facing=" + facing + ",hinge=left,";
        pieces.put(name + "_open", List.of(
                new BlockMap.Change(new Pos(x, BlockMap.WALK_Y, z), base + "half=lower,open=true]"),
                new BlockMap.Change(new Pos(x, BlockMap.WALK_Y + 1, z),
                        base + "half=upper,open=true]")));
        for (int y = BlockMap.WALK_Y; y <= BlockMap.WALK_Y + 1; y++) {
            set(behindX, y, behindZ, BlockMap.SHELL);
        }
        return use(name, x, BlockMap.WALK_Y, z).use(name, x, BlockMap.WALK_Y + 1, z);
    }

    /** One block of a set piece: what it becomes when the piece is applied. */
    public MapBuilder piece(String name, int x, int y, int z, String data) {
        pieces.computeIfAbsent(name, ignored -> new ArrayList<>())
                .add(new BlockMap.Change(new Pos(x, y, z), data));
        return this;
    }

    /** Makes a block usable: right-clicking it counts as using the switch {@code name}. */
    public MapBuilder use(String name, int x, int y, int z) {
        switches.computeIfAbsent(name, ignored -> new ArrayList<>()).add(new Pos(x, y, z));
        return this;
    }

    /**
     * A lever on a wall, off. Using it throws it: the piece {@code name} turns it on.
     *
     * @param facing the way it points out from the wall
     */
    public MapBuilder lever(String name, int x, int y, int z, String facing) {
        String base = "lever[face=wall,facing=" + facing + ",powered=";
        set(x, y, z, base + "false]");
        return piece(name, x, y, z, base + "true]").use(name, x, y, z);
    }

    /**
     * Something small to take, floating just above a surface; using any of the given blocks (or
     * the cell it floats in) takes it.
     */
    public MapBuilder prop(String name, double x, double y, double z, int[]... blocks) {
        props.put(name, new Vec3(x, y, z));
        use(name, (int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        for (int[] block : blocks) {
            use(name, block[0], block[1], block[2]);
        }
        return this;
    }

    /** Lamps of this name are lit from the start. */
    public MapBuilder steady(String lamp) {
        steady.add(lamp);
        return this;
    }

    /**
     * A dim, invisible fill light over the walkable floor, so the map can be read without being
     * bright: one light block every {@code spacing} cells, two above the floor.
     */
    public MapBuilder fill(int level, int spacing) {
        this.fillLevel = level;
        this.fillSpacing = spacing;
        return this;
    }

    public MapBuilder decal(Overlay overlay, int x, int y, int z, Face face, float width,
                            float height) {
        decals.add(new BlockMap.Decal(overlay, new Pos(x, y, z), face, width, height));
        return this;
    }

    public BlockMap build() {
        // The shell goes on last so that nothing can open a way for light.
        for (int y = 0; y < sizeY; y++) {
            for (int z = 0; z < sizeZ; z++) {
                for (int x = 0; x < sizeX; x++) {
                    if (x == 0 || y == 0 || z == 0 || x == sizeX - 1 || y == sizeY - 1
                            || z == sizeZ - 1) {
                        set(x, y, z, BlockMap.SHELL);
                    }
                }
            }
        }
        connect();
        if (spawn == null) {
            throw new IllegalStateException("No spawn");
        }
        if (fillLevel > 0) {
            glow();
        }
        for (String name : steady) {
            for (Pos pos : lamps.getOrDefault(name, List.of())) {
                set(pos.x(), pos.y(), pos.z(), "redstone_lamp[lit=true]");
            }
        }
        return new BlockMap(sizeX, sizeY, sizeZ, blocks, spawn, zones, spots, arms, lamps, pieces,
                decals, steady, switches, props);
    }

    private void glow() {
        int y = BlockMap.WALK_Y + 2;
        String light = "light[level=" + fillLevel + "]";
        for (int z = 1; z < sizeZ - 1; z++) {
            for (int x = 1; x < sizeX - 1; x++) {
                if (x % fillSpacing != 0 || z % fillSpacing != 0) {
                    continue;
                }
                boolean floor = !get(x, BlockMap.WALK_Y - 1, z).equals(AIR);
                if (floor && get(x, BlockMap.WALK_Y, z).equals(AIR)
                        && get(x, BlockMap.WALK_Y + 1, z).equals(AIR) && get(x, y, z).equals(AIR)) {
                    set(x, y, z, light);
                }
            }
        }
    }

    /** Blocks are placed without physics, so fences, walls and bars are joined up here. */
    private void connect() {
        String[] joined = blocks.clone();
        for (int y = 1; y < sizeY - 1; y++) {
            for (int z = 1; z < sizeZ - 1; z++) {
                for (int x = 1; x < sizeX - 1; x++) {
                    String data = get(x, y, z);
                    boolean wall = data.endsWith("_wall");
                    if (!wall && !data.endsWith("_fence") && !data.equals("iron_bars")
                            && !data.endsWith("_pane")) {
                        continue;
                    }
                    String yes = wall ? "low" : "true";
                    String no = wall ? "none" : "false";
                    joined[(y * sizeZ + z) * sizeX + x] = data
                            + "[north=" + (joins(x, y, z - 1) ? yes : no)
                            + ",south=" + (joins(x, y, z + 1) ? yes : no)
                            + ",east=" + (joins(x + 1, y, z) ? yes : no)
                            + ",west=" + (joins(x - 1, y, z) ? yes : no) + "]";
                }
            }
        }
        System.arraycopy(joined, 0, blocks, 0, blocks.length);
    }

    private boolean joins(int x, int y, int z) {
        String name = BlockMap.nameOf(get(x, y, z));
        if (name.endsWith("_fence") || name.endsWith("_wall") || name.equals("iron_bars")
                || name.endsWith("_pane")) {
            return true;
        }
        // Full cubes take a connection; odd shapes do not.
        return !name.equals(AIR) && !get(x, y, z).contains("[") && !name.equals("cobweb")
                && !name.endsWith("_carpet") && !name.endsWith("_skull")
                && !name.equals("iron_chain");
    }
}
