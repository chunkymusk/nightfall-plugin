package dev.nightfall.map;

import static dev.nightfall.map.Face.EAST;
import static dev.nightfall.map.Face.NORTH;
import static dev.nightfall.map.Face.SOUTH;
import static dev.nightfall.map.Face.UP;
import static dev.nightfall.map.Face.WEST;

import dev.nightfall.pack.Overlay;

/**
 * A rotting house: entry, a long hallway with a parlour, kitchen and bedroom off it, a cross hall,
 * and a cellar room joined back to the cross hall by a second passage.
 */
public final class GrannyHouseMap {

    private static final Palette FLOOR = Palette.of("4 spruce_planks", "3 dark_oak_planks",
            "1 stripped_spruce_wood", "1 mud_bricks", "1 packed_mud");
    private static final Palette WALL = Palette.of("4 spruce_planks", "3 dark_oak_planks",
            "1 mud_bricks", "1 stripped_dark_oak_wood", "1 brown_terracotta", "1 packed_mud");
    private static final Palette CEILING = Palette.of("3 dark_oak_planks", "1 spruce_planks");

    private GrannyHouseMap() {
    }

    public static BlockMap build() {
        MapBuilder m = new MapBuilder(27, 9, 46, 1101L, Palette.of("dark_oak_planks"));
        room(m, 10, 2, 16, 8);          // entry
        room(m, 12, 9, 14, 30);         // hallway
        room(m, 15, 14, 15, 15);
        room(m, 16, 11, 24, 18);        // parlour
        room(m, 11, 19, 11, 20);
        room(m, 2, 15, 10, 23);         // kitchen
        room(m, 15, 25, 15, 26);
        room(m, 16, 22, 24, 29);        // bedroom
        room(m, 4, 31, 22, 33);         // cross hall
        room(m, 6, 34, 7, 34);
        room(m, 4, 35, 12, 43);         // cellar room
        room(m, 13, 40, 22, 41);        // back passage
        room(m, 20, 34, 21, 39);

        entry(m);
        hallway(m);
        parlour(m);
        kitchen(m);
        bedroom(m);
        cellar(m);

        m.exitDoor("front", 9, 5, "dark_oak", "east", 8, 5)
                .slamDoor("hall", 11, 24, "spruce", "east")
                .slamDoor("cross", 3, 32, "dark_oak", "east")
                .slamDoor("bedroom", 25, 24, "spruce", "west");

        m.lamp("entry", 13, 6, 5).lamp("hall_a", 13, 6, 13).lamp("hall_b", 13, 6, 21)
                .lamp("hall_c", 13, 6, 28).lamp("parlour", 20, 6, 14).lamp("kitchen", 6, 6, 19)
                .lamp("bedroom", 20, 6, 25).lamp("cross", 8, 6, 32).lamp("cross", 18, 6, 32)
                .lamp("cellar", 8, 6, 39).lamp("loop", 21, 6, 37);

        m.cobwebs(10, 2, 16, 8, 5, 0.35).cobwebs(16, 11, 24, 18, 5, 0.3)
                .cobwebs(2, 15, 10, 23, 5, 0.25).cobwebs(16, 22, 24, 29, 5, 0.35)
                .cobwebs(4, 35, 12, 43, 5, 0.5).cobwebs(4, 35, 12, 43, 4, 0.15)
                .cobwebs(12, 9, 14, 30, 5, 0.2);

        m.litter(10, 2, 16, 8, 0.05, Palette.of("leaf_litter"))
                .litter(4, 35, 12, 43, 0.08, Palette.of("brown_carpet", "leaf_litter",
                        "short_dry_grass"));

        m.decal(Overlay.GRIME, 14, 3, 10, WEST, 1.6f, 2f)
                .decal(Overlay.SCRATCHES, 12, 3, 15, EAST, 1.2f, 1.2f)
                .decal(Overlay.BLOOD, 14, 3, 20, WEST, 1.2f, 1.4f)
                .decal(Overlay.CRACKS, 12, 4, 27, EAST, 1.5f, 1.5f)
                .decal(Overlay.BLOOD, 13, 2, 26, UP, 1.4f, 1.4f)
                .decal(Overlay.GRIME, 24, 3, 17, WEST, 1.8f, 2f)
                .decal(Overlay.SCRATCHES, 2, 3, 20, EAST, 1.4f, 1.4f)
                .decal(Overlay.CRACKS, 22, 3, 29, NORTH, 1.6f, 1.6f)
                .decal(Overlay.BLOOD, 10, 3, 33, NORTH, 1.2f, 1.6f)
                .decal(Overlay.SCRATCHES, 8, 3, 43, NORTH, 1.5f, 1.5f)
                .decal(Overlay.BLOOD, 7, 2, 39, UP, 1.8f, 1.8f)
                .decal(Overlay.GRIME, 15, 3, 2, SOUTH, 1.4f, 2f);

        m.zone("entry", 10, 2, 16, 8).zone("hall_a", 12, 10, 14, 16)
                .zone("parlour", 16, 11, 24, 18).zone("hall_b", 12, 18, 14, 24)
                .zone("kitchen", 2, 15, 10, 23).zone("bedroom", 16, 22, 24, 29)
                .zone("hall_c", 12, 26, 14, 30).zone("cross", 4, 31, 22, 33)
                .zone("cellar", 4, 35, 12, 43).zone("loop", 20, 34, 22, 41);

        m.spot("entry_back", 11, 2).spot("hall_mid", 13, 20).spot("hall_end", 13, 29)
                .spot("parlour_far", 23, 16).spot("kitchen_corner", 3, 22)
                .spot("bedroom_corner", 23, 28).spot("cross_left", 5, 32)
                .spot("cross_right", 21, 32).spot("cellar_back", 5, 42)
                .spot("loop_corner", 21, 40);

        // The story: a music box in the parlour, its door creaking open, the chair rocking, and the
        // key to the front door on the table. Taking it brings her down the hall.
        String door = "spruce_door[facing=east,hinge=right,";
        m.set(15, 2, 14, door + "half=lower,open=false]").set(15, 3, 14, door + "half=upper,open=false]")
                .piece("parlour_door", 15, 2, 14, door + "half=lower,open=true]")
                .piece("parlour_door", 15, 3, 14, door + "half=upper,open=true]")
                .piece("chair", 18, 2, 14, "dark_oak_stairs[facing=north]")
                .prop("key", 19.5, 3.2, 14.5, new int[] {19, 2, 14});
        m.spot("hall_top", 13, 10).zone("hide", 22, 11, 24, 12);
        m.steady("entry").steady("parlour").steady("hall_b").fill(5, 3);

        return m.spawn(13, 3, 0f).build();
    }

    private static void room(MapBuilder m, int x1, int z1, int x2, int z2) {
        m.carve(x1, z1, x2, z2, 4, FLOOR, WALL, CEILING);
    }

    private static void entry(MapBuilder m) {
        m.set(10, 2, 2, "dark_oak_fence").set(10, 3, 2, "dark_oak_fence")
                .set(10, 4, 2, "cobweb")
                .set(16, 2, 5, "spruce_stairs[facing=east]")
                .set(16, 2, 6, "spruce_stairs[facing=east,half=top]")
                .set(10, 2, 8, "barrel[facing=up]").set(10, 3, 8, "decorated_pot");
        for (int z = 4; z <= 7; z++) {
            m.set(13, 2, z, "brown_carpet");
        }
    }

    private static void hallway(MapBuilder m) {
        // A stopped clock, a table and a toppled chair, never two facing each other
        m.set(14, 2, 12, "stripped_dark_oak_log[axis=y]")
                .set(14, 3, 12, "stripped_dark_oak_log[axis=y]")
                .set(14, 4, 12, "dark_oak_stairs[facing=east]")
                .set(12, 2, 22, "spruce_slab[type=top]").set(12, 3, 22, "candle[lit=false]")
                .set(14, 2, 27, "spruce_stairs[facing=north,half=top]")
                .set(12, 2, 30, "decorated_pot");
        for (int z = 11; z <= 29; z += 6) {
            m.set(12, 5, z, "dark_oak_slab[type=top]").set(13, 5, z, "dark_oak_slab[type=top]")
                    .set(14, 5, z, "dark_oak_slab[type=top]");
        }
    }

    private static void parlour(MapBuilder m) {
        for (int x = 17; x <= 20; x++) {
            m.set(x, 2, 11, "bookshelf").set(x, 3, 11, x % 2 == 0 ? "bookshelf" : "cobweb");
        }
        m.set(24, 2, 13, "campfire[lit=false]").set(24, 2, 12, "mud_brick_wall")
                .set(24, 2, 14, "mud_brick_wall").set(24, 3, 12, "mud_brick_slab")
                .set(24, 3, 14, "mud_brick_slab")
                .set(19, 2, 14, "dark_oak_fence").set(19, 3, 14, "brown_carpet")
                .set(18, 2, 14, "dark_oak_stairs[facing=west]")
                .set(21, 2, 15, "dark_oak_stairs[facing=south,half=top]")
                .set(22, 2, 18, "note_block").set(21, 2, 18, "note_block")
                .set(21, 3, 18, "dark_oak_slab").set(17, 2, 18, "chiseled_bookshelf[facing=north]");
        for (int x = 18; x <= 21; x++) {
            m.set(x, 2, 16, "red_carpet");
        }
    }

    private static void kitchen(MapBuilder m) {
        m.set(3, 2, 15, "barrel[facing=south]").set(4, 2, 15, "smoker[facing=south,lit=false]")
                .set(5, 2, 15, "cauldron").set(6, 2, 15, "crafting_table")
                .set(7, 2, 15, "barrel[facing=up]").set(7, 3, 15, "flower_pot")
                .set(6, 2, 19, "spruce_fence").set(7, 2, 19, "spruce_fence")
                .set(6, 3, 19, "gray_carpet").set(7, 3, 19, "gray_carpet")
                .set(5, 2, 19, "spruce_stairs[facing=west]")
                .set(7, 2, 20, "spruce_stairs[facing=south,half=top]")
                .set(2, 2, 17, "composter").set(2, 2, 18, "water_cauldron[level=1]")
                .set(2, 4, 21, "dark_oak_trapdoor[facing=east,half=top]")
                .set(4, 5, 18, "iron_chain[axis=y]").set(8, 5, 18, "iron_chain[axis=y]")
                .set(4, 4, 18, "iron_chain[axis=y]");
    }

    private static void bedroom(MapBuilder m) {
        m.bed("red", 23, 24, true).bed("white", 17, 28, true)
                .set(24, 2, 22, "chest[facing=west]").set(16, 2, 22, "loom[facing=south]");
        for (int y = 2; y <= 4; y++) {
            m.set(19, y, 29, "dark_oak_planks").set(20, y, 29, "dark_oak_planks");
        }
        m.set(19, 3, 28, "dark_oak_trapdoor[facing=north,open=true]")
                .set(21, 2, 25, "light_gray_carpet").set(20, 2, 26, "light_gray_carpet");
    }

    private static void cellar(MapBuilder m) {
        m.set(11, 2, 35, "barrel[facing=up]").set(12, 2, 35, "barrel[facing=up]")
                .set(12, 3, 35, "barrel[facing=west]").set(12, 2, 36, "barrel[facing=north]")
                .set(11, 3, 35, "skeleton_skull[rotation=3]")
                .set(4, 2, 38, "cauldron").set(4, 2, 39, "composter")
                .set(4, 4, 36, "iron_chain[axis=y]").set(4, 5, 36, "iron_chain[axis=y]")
                .set(7, 2, 38, "mud_brick_slab[type=top]").set(8, 2, 38, "mud_brick_slab[type=top]")
                .set(8, 3, 38, "skeleton_skull[rotation=7]");
        for (int y = 2; y <= 5; y++) {
            m.set(9, y, 43, "iron_bars").set(10, y, 43, "iron_bars");
        }
    }
}
