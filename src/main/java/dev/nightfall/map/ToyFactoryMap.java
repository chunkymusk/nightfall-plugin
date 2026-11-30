package dev.nightfall.map;

import static dev.nightfall.map.Face.EAST;
import static dev.nightfall.map.Face.NORTH;
import static dev.nightfall.map.Face.SOUTH;
import static dev.nightfall.map.Face.UP;
import static dev.nightfall.map.Face.WEST;

import dev.nightfall.pack.Overlay;

/**
 * A derelict toy factory: a loading entry, a tall main hall with dead conveyors, crates, broken
 * toys, a catwalk and ducts overhead, side corridors with blind corners, an assembly passage into a
 * storage maze, a loading dock, and a back way that loops round to the hall.
 */
public final class ToyFactoryMap {

    private static final Palette FLOOR = Palette.of("4 gray_concrete",
            "2 cracked_deepslate_tiles", "1 polished_andesite", "1 cobbled_deepslate",
            "1 waxed_oxidized_cut_copper");
    private static final Palette PAINT = Palette.of("2 red_terracotta", "2 yellow_terracotta",
            "2 light_blue_terracotta", "1 lime_terracotta", "2 mud_bricks",
            "2 cracked_stone_bricks", "1 packed_mud", "1 tuff");
    private static final Palette GRIM = Palette.of("3 deepslate_bricks",
            "2 cracked_deepslate_bricks", "1 tuff_bricks", "1 waxed_weathered_cut_copper",
            "1 red_terracotta", "1 mud_bricks");
    private static final Palette ROOF = Palette.of("3 deepslate_tiles", "1 tuff_bricks",
            "1 cracked_deepslate_tiles");
    private static final Palette CRATE = Palette.of("4 barrel[facing=up]",
            "2 stripped_spruce_wood", "1 yellow_terracotta", "1 barrel[facing=north]",
            "1 composter");
    private static final String DUCT = "waxed_weathered_copper_grate";

    private ToyFactoryMap() {
    }

    public static BlockMap build() {
        MapBuilder m = new MapBuilder(41, 13, 60, 2207L, Palette.of("deepslate_bricks"));
        m.carve(6, 10, 34, 30, 7, FLOOR, PAINT, ROOF);          // main hall
        room(m, 18, 2, 22, 9, 4);                               // loading entry
        room(m, 2, 14, 4, 26, 4);                               // left corridor
        room(m, 5, 14, 5, 15, 3);
        room(m, 5, 25, 5, 26, 3);
        room(m, 36, 14, 38, 26, 4);                             // right corridor
        room(m, 35, 14, 35, 15, 3);
        room(m, 35, 25, 35, 26, 3);
        room(m, 19, 31, 21, 42, 4);                             // assembly passage
        m.carve(8, 43, 32, 53, 5, FLOOR, GRIM, ROOF);           // storage
        room(m, 33, 50, 38, 52, 4);                             // the back way
        room(m, 36, 27, 38, 49, 4);
        room(m, 19, 54, 21, 54, 4);
        room(m, 14, 55, 26, 57, 4);                             // loading dock

        entry(m);
        conveyors(m);
        crates(m);
        toys(m);
        overhead(m);
        corridors(m);
        storage(m);

        m.exitDoor("loading", 17, 5, "iron", "east", 16, 5)
                .slamDoor("hall", 5, 20, "dark_oak", "east")
                .slamDoor("dock", 13, 56, "iron", "east");

        m.lamp("entry", 20, 6, 5)
                .lamp("hall_a", 13, 9, 14).lamp("hall_a", 27, 9, 14)
                .lamp("hall_b", 13, 9, 22).lamp("hall_b", 27, 9, 22)
                .lamp("hall_c", 20, 9, 28)
                .lamp("left", 3, 6, 20).lamp("right", 37, 6, 20)
                .lamp("assembly", 20, 6, 36)
                .lamp("storage", 11, 7, 48).lamp("storage", 23, 7, 48).lamp("storage", 29, 7, 48)
                .lamp("back", 37, 6, 38).lamp("dock", 20, 6, 56);

        m.cobwebs(6, 10, 34, 30, 8, 0.25).cobwebs(8, 43, 32, 53, 6, 0.3)
                .cobwebs(2, 14, 4, 26, 5, 0.25).cobwebs(36, 27, 38, 49, 5, 0.2)
                .cobwebs(14, 55, 26, 57, 5, 0.2);
        m.litter(6, 10, 34, 30, 0.035, Palette.of("gray_carpet", "red_carpet", "yellow_carpet",
                        "light_blue_carpet"))
                .litter(8, 43, 32, 53, 0.04, Palette.of("gray_carpet", "brown_carpet"));

        decals(m);

        m.zone("entry", 18, 2, 22, 9).zone("hall_front", 6, 10, 34, 16)
                .zone("hall_mid", 6, 17, 34, 23).zone("hall_back", 6, 24, 34, 30)
                .zone("left", 2, 14, 4, 26).zone("right", 36, 14, 38, 26)
                .zone("assembly", 19, 31, 21, 42).zone("storage", 8, 43, 32, 53)
                .zone("back_way", 36, 27, 38, 52).zone("dock", 14, 55, 26, 57);

        m.spot("entry_back", 22, 2).spot("door_far", 20, 29).spot("hall_corner", 33, 29)
                .spot("crates", 9, 22).spot("left_deep", 3, 24).spot("right_deep", 37, 16)
                .spot("assembly_end", 20, 41).spot("storage_west", 9, 50)
                .spot("storage_east", 29, 45).spot("back_bend", 37, 48).spot("dock_mid", 20, 56);

        // Corners a long arm can come round, each pointing into the room beyond
        m.arm("arm_left", 5.6, 3.4, 14.2, -90f).arm("arm_right", 35.4, 3.4, 25.8, 90f)
                .arm("arm_assembly", 19.2, 3.6, 30.8, 180f)
                .arm("arm_storage", 21.8, 3.5, 43.2, 0f);

        // The story: a music box plays at the far end and a toy topples. Two levers by the door:
        // one brings the lights up, the other opens the loading door but kills the power. With the
        // lights on, the key lies on the crates.
        m.lever("lever_lights", 15, 3, 10, "south").lever("lever_power", 25, 3, 10, "south")
                .piece("toy", 26, 3, 28, "air").piece("toy", 27, 2, 28, "target")
                .prop("key", 22.5, 4.15, 21.5, new int[] {22, 3, 21}, new int[] {22, 3, 20});
        m.zone("hide", 6, 22, 9, 27);
        m.steady("entry").steady("hall_c").fill(5, 3);

        return m.spawn(20, 3, 0f).build();
    }

    private static void room(MapBuilder m, int x1, int z1, int x2, int z2, int height) {
        m.carve(x1, z1, x2, z2, height, FLOOR, GRIM, ROOF);
    }

    private static void entry(MapBuilder m) {
        m.set(18, 2, 3, "barrel[facing=up]").set(18, 2, 4, "barrel[facing=up]")
                .set(18, 3, 3, "barrel[facing=east]").set(22, 2, 7, "stripped_spruce_wood")
                .set(22, 3, 7, "decorated_pot").set(18, 5, 8, "iron_chain[axis=y]")
                .set(22, 5, 4, "iron_chain[axis=y]");
    }

    private static void conveyors(MapBuilder m) {
        for (int x : new int[] {11, 29}) {
            for (int z = 12; z <= 28; z++) {
                // A gap to cross by
                if (z == 19 || z == 20) {
                    continue;
                }
                m.set(x, 2, z, "polished_blackstone_slab[type=top]");
                if (z % 4 == 0) {
                    m.set(x, 3, z, z % 8 == 0 ? "barrel[facing=up]" : "light_blue_terracotta");
                }
                if (z % 5 == 0) {
                    m.set(x, 4, z, "iron_chain[axis=y]");
                }
            }
            // Stamping presses at the end of each belt
            m.set(x, 4, 27, "piston[facing=down,extended=false]").set(x, 5, 27, "anvil")
                    .set(x - 1, 2, 29, "waxed_oxidized_cut_copper")
                    .set(x - 1, 3, 29, "observer[facing=south]")
                    .set(x, 2, 29, "blast_furnace[facing=north,lit=false]");
        }
        for (int x : new int[] {16, 24}) {
            for (int z : new int[] {16, 24}) {
                for (int y = 2; y <= 8; y++) {
                    m.set(x, y, z, y % 3 == 0 ? "waxed_exposed_cut_copper"
                            : "waxed_oxidized_cut_copper");
                }
                m.set(x + 1, 2, z, "deepslate_brick_stairs[facing=west]")
                        .set(x - 1, 8, z, "deepslate_brick_stairs[facing=east,half=top]");
            }
        }
    }

    private static void crates(MapBuilder m) {
        m.fill(7, 2, 19, 8, 3, 21, CRATE).set(7, 4, 20, "barrel[facing=up]")
                .fill(32, 2, 18, 33, 3, 19, CRATE).set(33, 4, 18, "stripped_spruce_wood")
                .fill(31, 2, 27, 32, 2, 28, CRATE).fill(7, 2, 28, 8, 3, 29, CRATE)
                .fill(26, 2, 11, 27, 2, 12, CRATE).set(26, 3, 12, "barrel[facing=up]")
                .fill(13, 2, 11, 14, 2, 11, CRATE).fill(22, 2, 20, 22, 3, 21, CRATE);
    }

    /** Outsized broken toys: blocks, a toppled drum, a burst box and the music box. */
    private static void toys(MapBuilder m) {
        m.set(14, 2, 27, "lime_wool").set(15, 2, 27, "red_wool").set(14, 3, 27, "yellow_wool")
                .set(15, 2, 28, "blue_glazed_terracotta[facing=north]")
                .set(25, 2, 28, "magenta_glazed_terracotta[facing=east]")
                .set(26, 2, 28, "white_wool").set(26, 3, 28, "target")
                .set(20, 2, 30, "jukebox").set(19, 2, 30, "note_block")
                .set(21, 2, 30, "note_block").set(20, 3, 30, "oak_trapdoor[facing=north]")
                .set(14, 2, 19, "red_wool").set(18, 2, 13, "orange_glazed_terracotta[facing=west]")
                .set(31, 2, 13, "purple_wool").set(32, 2, 13, "decorated_pot")
                .set(8, 2, 13, "yellow_wool").set(8, 3, 13, "cyan_glazed_terracotta[facing=south]");
    }

    /** A catwalk, ducts for something to crawl through, and hanging cables. */
    private static void overhead(MapBuilder m) {
        for (int z = 10; z <= 30; z++) {
            m.set(6, 5, z, "polished_blackstone_slab[type=top]")
                    .set(7, 5, z, "polished_blackstone_slab[type=top]").set(7, 6, z, "iron_bars");
            m.set(20, 7, z, z % 6 == 0 ? "waxed_oxidized_copper" : DUCT);
        }
        for (int x = 8; x <= 34; x++) {
            m.set(x, 7, 20, x % 7 == 0 ? "waxed_oxidized_copper" : DUCT);
        }
        for (int z = 2; z <= 9; z++) {
            m.set(20, 5, z, z == 5 ? "waxed_oxidized_copper" : DUCT);
        }
        int[][] cables = {{13, 17}, {27, 23}, {23, 12}, {18, 26}, {30, 16}, {10, 24}};
        for (int[] cable : cables) {
            for (int y = 8; y >= 5; y--) {
                if (y > 5 || cable[0] % 2 == 0) {
                    m.set(cable[0], y, cable[1], "iron_chain[axis=y]");
                }
            }
        }
    }

    private static void corridors(MapBuilder m) {
        m.set(2, 2, 19, "barrel[facing=up]").set(2, 2, 22, "stripped_spruce_wood")
                .set(2, 3, 22, "barrel[facing=east]").set(4, 5, 18, "iron_chain[axis=y]")
                .set(38, 2, 20, "barrel[facing=up]").set(38, 2, 21, "composter")
                .set(36, 5, 19, "iron_chain[axis=y]")
                .set(19, 2, 34, "polished_blackstone_slab[type=top]")
                .set(19, 3, 34, "barrel[facing=up]")
                .set(21, 2, 38, "piston[facing=west,extended=false]")
                .set(21, 4, 33, "iron_chain[axis=y]").set(19, 5, 39, DUCT).set(20, 5, 39, DUCT)
                .set(21, 5, 39, DUCT)
                .set(38, 2, 33, "barrel[facing=up]").set(36, 2, 42, "cauldron")
                .set(38, 2, 44, "stripped_spruce_wood");
        for (int z = 28; z <= 48; z += 2) {
            m.set(37, 5, z, DUCT);
        }
    }

    private static void storage(MapBuilder m) {
        m.fill(14, 2, 43, 14, 4, 50, CRATE).fill(20, 2, 46, 20, 4, 53, CRATE)
                .fill(26, 2, 43, 26, 4, 50, CRATE)
                .fill(10, 2, 46, 11, 2, 46, CRATE).fill(30, 2, 48, 31, 3, 48, CRATE)
                .set(17, 2, 49, "red_wool").set(23, 2, 47, "lime_wool")
                .set(8, 2, 43, "decorated_pot").set(32, 2, 43, "target")
                .set(23, 5, 51, "iron_chain[axis=y]").set(23, 6, 51, "iron_chain[axis=y]")
                .set(17, 5, 45, "iron_chain[axis=y]").set(17, 6, 45, "iron_chain[axis=y]")
                .set(14, 2, 57, "barrel[facing=up]").set(26, 2, 57, "barrel[facing=up]")
                .set(25, 2, 57, "composter");
    }

    private static void decals(MapBuilder m) {
        m.decal(Overlay.GRIME, 10, 3, 10, SOUTH, 2.5f, 2.5f)
                .decal(Overlay.BLOOD, 30, 3, 10, SOUTH, 1.8f, 2f)
                .decal(Overlay.CRACKS, 34, 4, 22, WEST, 3f, 3f)
                .decal(Overlay.SCRATCHES, 6, 3, 17, EAST, 1.8f, 1.8f)
                .decal(Overlay.SCRATCHES, 28, 3, 30, NORTH, 2f, 2f)
                .decal(Overlay.BLOOD, 17, 3, 30, NORTH, 1.5f, 2f)
                .decal(Overlay.BLOOD, 20, 2, 18, UP, 2f, 2f)
                .decal(Overlay.GRIME, 25, 2, 23, UP, 2.5f, 2.5f)
                .decal(Overlay.CRACKS, 2, 3, 17, EAST, 1.6f, 1.6f)
                .decal(Overlay.SCRATCHES, 38, 3, 24, WEST, 1.4f, 1.4f)
                .decal(Overlay.BLOOD, 19, 3, 40, EAST, 1.2f, 1.5f)
                .decal(Overlay.GRIME, 17, 3, 53, NORTH, 2f, 2f)
                .decal(Overlay.BLOOD, 38, 3, 36, WEST, 1.5f, 1.5f)
                .decal(Overlay.SCRATCHES, 17, 3, 57, NORTH, 1.8f, 1.8f);
    }
}
