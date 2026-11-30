package dev.nightfall.map;

import static dev.nightfall.map.Face.EAST;
import static dev.nightfall.map.Face.NORTH;
import static dev.nightfall.map.Face.SOUTH;
import static dev.nightfall.map.Face.UP;
import static dev.nightfall.map.Face.WEST;

import dev.nightfall.pack.Overlay;

/**
 * An abandoned hospital: reception, a long corridor with two wards and a theatre, a cross passage,
 * the morgue, and two service passages that loop back.
 */
public final class HospitalMap {

    private static final Palette FLOOR = Palette.of("4 light_gray_concrete",
            "3 white_terracotta", "1 cracked_stone_bricks", "1 tuff", "1 polished_diorite");
    private static final Palette WALL = Palette.of("5 white_terracotta",
            "2 light_gray_terracotta", "1 mossy_stone_bricks", "1 cracked_stone_bricks",
            "1 calcite", "1 pale_moss_block");
    private static final Palette CEILING = Palette.of("3 smooth_stone", "1 tuff_bricks",
            "1 cracked_stone_bricks");

    private HospitalMap() {
    }

    public static BlockMap build() {
        MapBuilder m = new MapBuilder(35, 8, 58, 4421L, Palette.of("stone_bricks"));
        room(m, 13, 2, 21, 9);          // reception
        room(m, 15, 10, 19, 40);        // main corridor
        room(m, 14, 15, 14, 16);
        room(m, 3, 12, 13, 20);         // ward A
        room(m, 20, 21, 20, 22);
        room(m, 21, 18, 31, 26);        // ward B
        room(m, 14, 30, 14, 31);
        room(m, 3, 27, 13, 35);         // theatre
        room(m, 15, 41, 19, 41);
        room(m, 5, 42, 29, 44);         // cross passage
        room(m, 16, 45, 18, 46);
        room(m, 8, 47, 26, 54);         // morgue
        room(m, 27, 27, 29, 41);        // east service passage
        room(m, 5, 36, 7, 41);          // west service passage

        reception(m);
        corridor(m);
        wards(m);
        theatre(m);
        morgue(m);

        m.exitDoor("reception", 12, 5, "iron", "east", 11, 5)
                .slamDoor("corridor", 20, 33, "iron", "west")
                .slamDoor("morgue", 7, 50, "iron", "east");

        m.lamp("reception", 17, 6, 5).lamp("corridor_a", 17, 6, 13)
                .lamp("corridor_b", 17, 6, 23).lamp("corridor_c", 17, 6, 34)
                .lamp("ward_a", 8, 6, 16).lamp("ward_b", 26, 6, 22).lamp("theatre", 8, 6, 31)
                .lamp("cross", 11, 6, 43).lamp("cross", 23, 6, 43)
                .lamp("morgue", 13, 6, 50).lamp("morgue", 21, 6, 50)
                .lamp("loop", 28, 6, 35).lamp("loop", 6, 6, 39);

        m.cobwebs(13, 2, 21, 9, 5, 0.2).cobwebs(3, 12, 13, 20, 5, 0.25)
                .cobwebs(21, 18, 31, 26, 5, 0.25).cobwebs(3, 27, 13, 35, 5, 0.2)
                .cobwebs(8, 47, 26, 54, 5, 0.3).cobwebs(15, 10, 19, 40, 5, 0.1);
        m.litter(15, 10, 19, 40, 0.04, Palette.of("white_carpet", "light_gray_carpet"))
                .litter(13, 2, 21, 9, 0.08, Palette.of("white_carpet", "gray_carpet"));

        // Clear patches for the sprites that lie where litter may have fallen
        m.set(17, 2, 27, "air").set(15, 3, 25, "air").set(19, 3, 12, "air")
                .set(19, 3, 37, "air").set(15, 3, 38, "air").set(20, 3, 3, "air")
                .decal(Overlay.BLOOD, 17, 2, 27, UP, 1.8f, 1.8f)
                .decal(Overlay.GRIME, 15, 3, 25, EAST, 2f, 2f)
                .decal(Overlay.BLOOD, 19, 3, 12, WEST, 1.3f, 1.6f)
                .decal(Overlay.SCRATCHES, 19, 3, 37, WEST, 1.5f, 1.5f)
                .decal(Overlay.CRACKS, 15, 3, 38, EAST, 1.6f, 2f)
                .decal(Overlay.GRIME, 20, 3, 2, SOUTH, 1.5f, 2f)
                .decal(Overlay.SCRATCHES, 3, 3, 18, EAST, 1.4f, 1.4f)
                .decal(Overlay.CRACKS, 31, 3, 20, WEST, 1.8f, 1.8f)
                .decal(Overlay.BLOOD, 8, 2, 33, UP, 1.6f, 1.6f)
                .decal(Overlay.BLOOD, 12, 3, 27, SOUTH, 1.4f, 1.6f)
                .decal(Overlay.GRIME, 10, 3, 44, NORTH, 2f, 2f)
                .decal(Overlay.SCRATCHES, 8, 3, 52, EAST, 1.6f, 1.6f)
                .decal(Overlay.BLOOD, 20, 2, 52, UP, 2f, 2f);

        m.zone("reception", 13, 2, 21, 9).zone("corridor_a", 15, 10, 19, 19)
                .zone("ward_a", 3, 12, 13, 20).zone("corridor_b", 15, 20, 19, 29)
                .zone("ward_b", 21, 18, 31, 26).zone("theatre", 3, 27, 13, 35)
                .zone("corridor_c", 15, 30, 19, 41).zone("cross", 5, 42, 29, 44)
                .zone("morgue", 8, 47, 26, 54).zone("loop", 27, 28, 29, 41);

        m.spot("reception_back", 20, 2).spot("corridor_mid", 17, 21)
                .spot("corridor_end", 17, 39).spot("ward_a_far", 3, 16)
                .spot("ward_b_far", 31, 22).spot("theatre_far", 3, 34)
                .spot("cross_left", 6, 43).spot("cross_right", 28, 43)
                .spot("morgue_back", 9, 52).spot("loop_mid", 28, 34).spot("loop_left", 6, 38);

        // The story: knocking from ward B as its door swings open. Two wards, two doors: the key
        // to the front door lies in ward B; ward A only wastes the light. Taking the key brings it
        // crawling up the corridor.
        String wardB = "dark_oak_door[facing=west,hinge=left,";
        String wardA = "dark_oak_door[facing=east,hinge=right,";
        m.set(20, 2, 21, wardB + "half=lower,open=false]").set(20, 3, 21, wardB + "half=upper,open=false]")
                .piece("ward_door", 20, 2, 21, wardB + "half=lower,open=true]")
                .piece("ward_door", 20, 3, 21, wardB + "half=upper,open=true]")
                .set(14, 2, 15, wardA + "half=lower,open=false]").set(14, 3, 15, wardA + "half=upper,open=false]")
                .piece("ward_a_door", 14, 2, 15, wardA + "half=lower,open=true]")
                .piece("ward_a_door", 14, 3, 15, wardA + "half=upper,open=true]")
                .set(30, 2, 24, "smooth_stone_slab[type=top]").set(30, 3, 24, "air")
                .prop("key", 30.5, 3.15, 24.5, new int[] {30, 2, 24});
        m.spot("corridor_top", 17, 11).zone("hide", 29, 18, 31, 19);
        m.steady("reception").steady("corridor_b").steady("ward_b").fill(5, 3);

        return m.spawn(17, 3, 0f).build();
    }

    private static void room(MapBuilder m, int x1, int z1, int x2, int z2) {
        m.carve(x1, z1, x2, z2, 4, FLOOR, WALL, CEILING);
    }

    private static void reception(MapBuilder m) {
        for (int x = 19; x <= 21; x++) {
            m.set(x, 2, 6, "smooth_quartz_stairs[facing=north,half=top]");
        }
        m.set(20, 3, 6, "flower_pot").set(13, 2, 3, "birch_stairs[facing=west]")
                .set(13, 2, 4, "birch_stairs[facing=west]")
                .set(13, 2, 7, "birch_stairs[facing=south,half=top]")
                .set(21, 2, 9, "chiseled_bookshelf[facing=west]")
                .set(21, 3, 9, "bookshelf").set(13, 2, 9, "decorated_pot");
    }

    private static void corridor(MapBuilder m) {
        // A gurney, a drip stand and a fallen cabinet
        m.set(15, 2, 18, "smooth_stone_slab[type=top]").set(15, 2, 19, "smooth_stone_slab[type=top]")
                .set(15, 3, 19, "white_carpet")
                .set(19, 2, 26, "iron_bars").set(19, 3, 26, "iron_bars")
                .set(19, 2, 17, "iron_trapdoor[facing=west,half=bottom,open=false]")
                .set(15, 2, 33, "barrel[facing=east]").set(19, 2, 29, "cauldron");
        for (int z = 12; z <= 39; z += 9) {
            m.set(15, 5, z, "iron_chain[axis=y]").set(19, 5, z + 3, "iron_chain[axis=y]");
        }
    }

    private static void wards(MapBuilder m) {
        for (int x : new int[] {4, 7, 10}) {
            m.bed("white", x, 13, false).bed("white", x, 19, true);
        }
        for (int x : new int[] {24, 27, 30}) {
            m.bed("white", x, 19, false);
        }
        m.bed("white", 24, 25, true).bed("light_gray", 30, 25, true);
        for (int y = 2; y <= 4; y++) {
            m.set(6, y, 12, "iron_bars").set(6, y, 13, "iron_bars").set(9, y, 20, "iron_bars")
                    .set(9, y, 19, "iron_bars").set(26, y, 18, "iron_bars")
                    .set(26, y, 19, "iron_bars");
        }
        m.set(12, 2, 12, "cauldron").set(22, 2, 26, "composter")
                .set(8, 2, 16, "birch_stairs[facing=east,half=top]")
                .set(26, 2, 23, "iron_trapdoor[facing=north,half=bottom,open=false]");
    }

    private static void theatre(MapBuilder m) {
        m.set(7, 2, 31, "smooth_stone_slab[type=top]").set(8, 2, 31, "smooth_stone_slab[type=top]")
                .set(9, 2, 31, "smooth_stone_slab[type=top]").set(8, 3, 31, "red_carpet")
                .set(3, 2, 27, "water_cauldron[level=1]").set(4, 2, 27, "cauldron")
                .set(12, 2, 35, "grindstone[face=floor]").set(13, 2, 35, "anvil")
                .set(13, 2, 27, "chiseled_bookshelf[facing=west]")
                .set(8, 5, 31, "iron_chain[axis=y]").set(8, 4, 31, "heavy_weighted_pressure_plate")
                .set(10, 2, 29, "iron_bars").set(10, 3, 29, "iron_bars");
    }

    private static void morgue(MapBuilder m) {
        for (int x = 9; x <= 25; x += 2) {
            m.set(x, 2, 54, "iron_trapdoor[facing=north,half=bottom,open=true]")
                    .set(x, 3, 54, x % 6 == 1
                            ? "iron_trapdoor[facing=north,half=bottom,open=true]" : "air");
        }
        for (int x : new int[] {11, 17, 23}) {
            m.set(x, 2, 50, "polished_andesite_slab[type=top]")
                    .set(x, 2, 51, "polished_andesite_slab[type=top]")
                    .set(x, 3, 50, x == 17 ? "skeleton_skull[rotation=8]" : "white_carpet");
        }
        m.set(26, 2, 47, "cauldron").set(8, 2, 47, "barrel[facing=up]");
    }
}
