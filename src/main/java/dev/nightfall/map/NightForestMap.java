package dev.nightfall.map;

import static dev.nightfall.map.Face.EAST;
import static dev.nightfall.map.Face.NORTH;
import static dev.nightfall.map.Face.UP;
import static dev.nightfall.map.Face.WEST;

import dev.nightfall.pack.Overlay;

/**
 * A closed wood at night: clearings joined by winding trails in two loops, a ruined cabin, a dry
 * well, old grave markers, and a canopy over everything so that no sky is seen.
 */
public final class NightForestMap {

    private static final int HEIGHT = 9;
    private static final Palette GROUND = Palette.of("4 podzol", "3 coarse_dirt",
            "2 rooted_dirt", "1 mud", "2 moss_block");
    private static final Palette THICKET = Palette.of("5 dark_oak_leaves[persistent=true]",
            "3 spruce_leaves[persistent=true]", "2 dark_oak_log[axis=y]", "1 dark_oak_wood",
            "1 mossy_cobblestone");
    private static final Palette CANOPY = Palette.of("4 dark_oak_leaves[persistent=true]",
            "1 spruce_leaves[persistent=true]");

    private NightForestMap() {
    }

    public static BlockMap build() {
        MapBuilder m = new MapBuilder(45, 14, 62, 3313L, THICKET);
        clearing(m, 18, 2, 26, 9);       // start
        clearing(m, 20, 10, 22, 16);     // trail
        clearing(m, 12, 17, 30, 26);     // first clearing
        clearing(m, 8, 24, 11, 34);      // left trail
        clearing(m, 6, 35, 18, 44);      // cabin
        clearing(m, 19, 38, 28, 40);     // crossing
        clearing(m, 29, 30, 39, 45);     // well
        clearing(m, 31, 22, 34, 29);     // right trail
        clearing(m, 33, 46, 35, 52);     // deep trail
        clearing(m, 16, 51, 32, 58);     // grove
        clearing(m, 12, 45, 14, 54);     // west trail
        clearing(m, 15, 52, 15, 54);

        int[][] trunks = {{19, 7}, {25, 4}, {15, 20}, {25, 19}, {18, 24}, {27, 23}, {9, 38},
                {15, 42}, {23, 39}, {32, 34}, {37, 41}, {31, 43}, {19, 53}, {28, 56}, {24, 53}};
        for (int[] trunk : trunks) {
            tree(m, trunk[0], trunk[1]);
        }
        cabin(m);
        well(m);
        deadfall(m);

        m.slamDoor("cabin", 5, 38, "spruce", "east");

        // Lamps hidden in the canopy: a flicker reads as lightning through the leaves
        m.lamp("start", 21, 11, 5).lamp("clearing", 21, 11, 21).lamp("clearing", 14, 11, 24)
                .lamp("cabin", 12, 11, 39).lamp("well", 34, 11, 38).lamp("grove", 24, 11, 55)
                .lamp("grove", 18, 11, 52);

        m.cobwebs(12, 17, 30, 26, 6, 0.15).cobwebs(6, 35, 18, 44, 5, 0.2)
                .cobwebs(29, 30, 39, 45, 7, 0.15).cobwebs(16, 51, 32, 58, 4, 0.12);

        Palette growth = Palette.of("3 short_grass", "2 fern", "1 dead_bush", "3 leaf_litter",
                "2 moss_carpet");
        m.litter(18, 2, 26, 9, 0.2, growth).litter(12, 17, 30, 26, 0.25, growth)
                .litter(8, 24, 11, 34, 0.2, growth).litter(6, 35, 18, 44, 0.2, growth)
                .litter(29, 30, 39, 45, 0.25, growth).litter(16, 51, 32, 58, 0.25, growth)
                .litter(33, 46, 35, 52, 0.15, growth).litter(12, 45, 14, 54, 0.15, growth);

        // The litter varies, so the ground sprites lie on clear patches set here
        m.set(21, 2, 14, "air").set(22, 2, 55, "air").set(34, 2, 32, "air")
                .decal(Overlay.BLOOD, 21, 2, 14, UP, 1.4f, 1.4f)
                .decal(Overlay.BLOOD, 22, 2, 55, UP, 2.2f, 2.2f)
                .decal(Overlay.GRIME, 34, 2, 32, UP, 2f, 2f);
        m.set(20, 3, 13, "air").set(31, 3, 28, "air").set(8, 3, 29, "air").set(26, 3, 58, "air")
                .decal(Overlay.SCRATCHES, 20, 3, 13, EAST, 1f, 1.6f)
                .decal(Overlay.SCRATCHES, 31, 3, 28, EAST, 1f, 1.6f)
                .decal(Overlay.BLOOD, 8, 3, 29, EAST, 1f, 1.4f)
                .decal(Overlay.CRACKS, 26, 3, 58, NORTH, 1.5f, 1.5f)
                .set(11, 3, 31, "air").decal(Overlay.GRIME, 11, 3, 31, WEST, 1.4f, 1.8f);

        m.zone("start", 18, 2, 26, 9).zone("trail", 20, 10, 22, 16)
                .zone("clearing", 12, 17, 30, 26).zone("left_trail", 8, 27, 11, 34)
                .zone("cabin", 6, 35, 18, 44).zone("crossing", 19, 38, 28, 40)
                .zone("well", 29, 30, 39, 45).zone("right_trail", 31, 22, 34, 29)
                .zone("deep_trail", 33, 46, 35, 52).zone("grove", 16, 51, 32, 58)
                .zone("west_trail", 12, 45, 15, 54);

        m.spot("start_back", 23, 2).spot("trail_end", 21, 16).spot("clearing_far", 29, 25)
                .spot("left_bend", 9, 32).spot("cabin_side", 7, 43).spot("crossing", 25, 39)
                .spot("well_far", 38, 44).spot("right_mid", 32, 26).spot("deep", 34, 50)
                .spot("grove_back", 17, 57).spot("west_deep", 13, 52);

        // The story: the gate shuts behind you; a lullaby from the far side of the clearing, a
        // grave marker that falls; the key to the gate on a stump in the lamplight.
        m.exitDoor("gate", 22, 1, "spruce", "south", 22, 0)
                .set(25, 2, 22, "stripped_spruce_log[axis=y]").set(25, 3, 22, "air")
                .set(25, 4, 22, "air")
                .prop("key", 25.5, 3.15, 22.5, new int[] {25, 2, 22})
                .set(28, 2, 24, "cobblestone_wall").set(28, 3, 24, "cobblestone_wall")
                .piece("grave", 28, 3, 24, "air").piece("grave", 28, 2, 24, "mossy_cobblestone_slab");
        m.zone("hide", 12, 17, 15, 20);
        m.steady("start").steady("clearing").fill(4, 3);

        return m.spawn(22, 3, 0f).build();
    }

    private static void clearing(MapBuilder m, int x1, int z1, int x2, int z2) {
        m.carve(x1, z1, x2, z2, HEIGHT, GROUND, THICKET, CANOPY);
    }

    /** A bare trunk with a crown high above head height. */
    private static void tree(MapBuilder m, int x, int z) {
        for (int y = 2; y <= HEIGHT + 1; y++) {
            m.set(x, y, z, "dark_oak_log[axis=y]");
        }
        m.set(x + 1, 6, z, "dark_oak_fence").set(x - 1, 7, z, "dark_oak_fence")
                .set(x, 8, z + 1, "dark_oak_leaves[persistent=true]")
                .set(x + 1, 9, z, "dark_oak_leaves[persistent=true]")
                .set(x - 1, 9, z, "dark_oak_leaves[persistent=true]")
                .set(x, 9, z - 1, "dark_oak_leaves[persistent=true]")
                .set(x, 10, z + 1, "dark_oak_leaves[persistent=true]");
    }

    private static void cabin(MapBuilder m) {
        for (int x = 7; x <= 11; x++) {
            m.set(x, 2, 41, x == 9 ? "spruce_stairs[facing=south]" : "stripped_spruce_wood");
            if (x != 9 && x != 10) {
                m.set(x, 3, 41, "spruce_planks");
            }
        }
        m.set(7, 4, 41, "spruce_slab").set(11, 3, 42, "spruce_fence").set(11, 2, 42, "spruce_fence")
                .set(8, 3, 42, "cobweb").set(10, 2, 43, "barrel[facing=up]")
                .set(9, 2, 44, "cauldron").set(17, 2, 36, "campfire[lit=false]")
                .set(16, 2, 36, "spruce_stairs[facing=west,half=top]");
    }

    private static void well(MapBuilder m) {
        for (int x = 34; x <= 36; x++) {
            for (int z = 36; z <= 38; z++) {
                if (x != 35 || z != 37) {
                    m.set(x, 2, z, "mossy_cobblestone_wall");
                }
            }
        }
        m.set(35, 2, 37, "cobweb").set(34, 3, 36, "spruce_fence").set(34, 4, 36, "spruce_fence")
                .set(36, 3, 38, "spruce_fence").set(36, 4, 38, "spruce_fence")
                .set(35, 5, 37, "iron_chain[axis=y]");
    }

    /** Fallen logs, stumps and leaning markers. */
    private static void deadfall(MapBuilder m) {
        for (int x = 20; x <= 23; x++) {
            m.set(x, 2, 22, "spruce_log[axis=x]");
        }
        for (int z = 33; z <= 35; z++) {
            m.set(30, 2, z, "stripped_dark_oak_log[axis=z]");
        }
        m.set(14, 2, 25, "stripped_spruce_log[axis=y]").set(28, 2, 18, "mangrove_roots")
                .set(17, 2, 57 - 5, "mossy_stone_brick_wall")
                .set(30, 2, 52, "mossy_stone_brick_wall").set(30, 3, 52, "mossy_stone_brick_slab")
                .set(21, 2, 57, "mossy_stone_brick_wall").set(26, 2, 51, "cobblestone_wall")
                .set(12, 2, 36, "mangrove_roots").set(39, 2, 31, "stripped_spruce_log[axis=y]");
    }
}
