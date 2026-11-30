package dev.nightfall.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.nightfall.pack.Overlay;
import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.classfile.constantpool.StringEntry;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

/** Rules every map has to follow: real blocks, walkable, closed to light, nothing glowing. */
class MapContractTest {

    private static final Map<String, BlockMap> MAPS = new LinkedHashMap<>();

    static {
        MAPS.put("granny", GrannyHouseMap.build());
        MAPS.put("factory", ToyFactoryMap.build());
        MAPS.put("forest", NightForestMap.build());
        MAPS.put("hospital", HospitalMap.build());
    }

    /** Blocks that give light in some state. */
    private static final List<String> LIGHT_SOURCES = List.of("torch", "lantern", "glowstone",
            "froglight", "sea_lantern", "lava", "shroomlight", "end_rod", "glow", "magma",
            "crying_obsidian", "respawn_anchor", "amethyst_cluster", "amethyst_bud",
            "brewing_stand", "brown_mushroom", "ender_chest", "enchanting_table", "beacon",
            "conduit", "sculk", "end_portal", "nether_portal", "fire", "jack_o", "sea_pickle",
            "dragon_egg", "firefly", "vault", "trial_spawner", "creaking_heart", "copper_bulb");

    private static Pos spawnCell(BlockMap map) {
        return new Pos((int) map.spawn().x(), BlockMap.WALK_Y, (int) map.spawn().z());
    }

    @Test
    void everyBlockExistsInThePaperApi() throws IOException {
        Set<String> blocks = new HashSet<>();
        try (InputStream in = Material.class.getResourceAsStream("/org/bukkit/block/BlockType.class")) {
            for (PoolEntry entry : ClassFile.of().parse(in.readAllBytes()).constantPool()) {
                if (entry instanceof StringEntry text) {
                    blocks.add(text.stringValue());
                }
            }
        }
        assertTrue(blocks.contains("dark_oak_stairs") && !blocks.contains("iron_ingot"));
        Set<String> unknown = new HashSet<>();
        MAPS.values().forEach(map -> forEachName(map, name -> {
            if (!blocks.contains(name)) {
                unknown.add(name);
            }
        }));
        assertEquals(Set.of(), unknown);
    }

    private interface NameVisitor {
        void visit(String name);
    }

    private static void forEachName(BlockMap map, NameVisitor visitor) {
        for (int y = 0; y < map.sizeY(); y++) {
            for (int z = 0; z < map.sizeZ(); z++) {
                for (int x = 0; x < map.sizeX(); x++) {
                    visitor.visit(map.name(x, y, z));
                }
            }
        }
    }

    @Test
    void theShellIsSolidOnAllSixSidesSoNoSkyLightGetsIn() {
        MAPS.forEach((id, map) -> {
            for (int y = 0; y < map.sizeY(); y++) {
                for (int z = 0; z < map.sizeZ(); z++) {
                    for (int x = 0; x < map.sizeX(); x++) {
                        if (x == 0 || y == 0 || z == 0 || x == map.sizeX() - 1
                                || y == map.sizeY() - 1 || z == map.sizeZ() - 1) {
                            assertEquals(BlockMap.SHELL, map.block(x, y, z), id);
                        }
                    }
                }
            }
        });
    }

    /** Dim, not black: a low fill light and a few lamp pools, and nothing else glowing. */
    @Test
    void theOnlyLightIsTheDimFillAndTheLamps() {
        MAPS.forEach((id, map) -> {
            for (int y = 0; y < map.sizeY(); y++) {
                for (int z = 0; z < map.sizeZ(); z++) {
                    for (int x = 0; x < map.sizeX(); x++) {
                        String data = map.block(x, y, z);
                        String name = BlockMap.nameOf(data);
                        if (name.equals("light")) {
                            int level = Integer.parseInt(data.replaceAll("\\D", ""));
                            assertTrue(level >= 3 && level <= 6, id + " " + data);
                            continue;
                        }
                        if (name.equals("redstone_lamp")) {
                            continue;
                        }
                        if (name.equals("campfire") || name.endsWith("candle")
                                || name.endsWith("furnace") || name.equals("smoker")) {
                            assertTrue(data.contains("lit=false"), id + " " + data);
                            continue;
                        }
                        assertTrue(LIGHT_SOURCES.stream().noneMatch(name::contains),
                                id + " " + data);
                    }
                }
            }
        });
    }

    @Test
    void mapsAreLargeDetailedAndWeathered() {
        MAPS.forEach((id, map) -> {
            Set<String> names = new HashSet<>();
            forEachName(map, names::add);
            assertTrue(names.size() >= 20, id + " " + names.size());
            assertTrue(names.contains("cobweb"), id);
            assertTrue(names.stream().anyMatch(n -> n.endsWith("_stairs")), id);
            assertTrue(names.stream().anyMatch(n -> n.endsWith("_slab")
                    || n.endsWith("_trapdoor")), id);
            assertTrue(names.stream().anyMatch(n -> n.endsWith("_wall")
                    || n.endsWith("_fence") || n.equals("iron_bars")), id);
            assertTrue(map.distances(spawnCell(map)).size() >= 350, id + " walkable "
                    + map.distances(spawnCell(map)).size());
        });
    }

    @Test
    void everyZoneSpotAndArmCanBeReachedOnFoot() {
        MAPS.forEach((id, map) -> {
            Map<Pos, Integer> reach = map.distances(spawnCell(map));
            assertFalse(reach.isEmpty(), id + " spawn is blocked");
            List<String> problems = new ArrayList<>();
            map.zones().forEach((name, zone) -> {
                if (reach.keySet().stream().noneMatch(p -> zone.contains(p.x(), p.z()))) {
                    problems.add("zone " + name);
                }
            });
            map.spots().forEach((name, spot) -> {
                Pos cell = new Pos((int) spot.x(), BlockMap.WALK_Y, (int) spot.z());
                if (!reach.containsKey(cell)) {
                    problems.add("spot " + name + " " + map.block(cell.x(), 2, cell.z()) + " / "
                            + map.block(cell.x(), 3, cell.z()));
                }
            });
            map.arms().forEach((name, arm) -> {
                if (!map.passable((int) arm.x(), (int) arm.y(), (int) arm.z())) {
                    problems.add("arm " + name);
                }
            });
            assertEquals(List.of(), problems, id);
        });
    }

    @Test
    void nobodyCanWalkIntoCobwebsOnTheFloor() {
        MAPS.forEach((id, map) -> map.distances(spawnCell(map)).keySet().forEach(p -> {
            assertFalse(map.name(p.x(), p.y(), p.z()).equals("cobweb"), id);
            assertFalse(map.name(p.x(), p.y() + 1, p.z()).equals("cobweb"), id);
        }));
    }

    @Test
    void pathsRunStepByStepBetweenTwoCells() {
        MAPS.forEach((id, map) -> {
            Map<Pos, Integer> reach = map.distances(spawnCell(map));
            Pos far = reach.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow()
                    .getKey();
            List<Pos> path = map.path(far, spawnCell(map));
            assertEquals(reach.get(far) + 1, path.size(), id);
            assertEquals(far, path.getFirst(), id);
            assertEquals(spawnCell(map), path.getLast(), id);
            for (int i = 1; i < path.size(); i++) {
                Pos a = path.get(i - 1);
                Pos b = path.get(i);
                assertEquals(1, Math.abs(a.x() - b.x()) + Math.abs(a.z() - b.z()), id);
                assertTrue(map.walkable(b.x(), b.y(), b.z()), id);
            }
        });
    }

    @Test
    void sightIsBlockedByWallsButNotByAir() {
        BlockMap map = GrannyHouseMap.build();
        var down = map.spots().get("hall_end").position();
        var from = map.spots().get("hall_mid").position();
        assertTrue(map.lineOfSight(from.add(new dev.nightfall.geom.Vec3(0, 1.6, 0)),
                down.add(new dev.nightfall.geom.Vec3(0, 1.6, 0))));
        assertFalse(map.lineOfSight(from.add(new dev.nightfall.geom.Vec3(0, 1.6, 0)),
                map.spots().get("cellar_back").position()));
    }

    @Test
    void overlaysLieOnARealSurfaceWithOpenAirInFront() {
        Set<Overlay> used = EnumSet.noneOf(Overlay.class);
        MAPS.forEach((id, map) -> {
            assertTrue(map.decals().size() >= 8, id);
            for (BlockMap.Decal decal : map.decals()) {
                used.add(decal.overlay());
                Pos cell = decal.cell();
                assertTrue(map.passable(cell.x(), cell.y(), cell.z()),
                        id + " in front of " + decal + " " + map.block(cell.x(), cell.y(), cell.z()));
                Pos behind = cell.offset(-decal.face().x, -decal.face().y, -decal.face().z);
                assertFalse(map.passable(behind.x(), behind.y(), behind.z()),
                        id + " behind " + decal);
            }
        });
        assertTrue(used.containsAll(EnumSet.of(Overlay.BLOOD, Overlay.SCRATCHES, Overlay.GRIME,
                Overlay.CRACKS)));
    }

    @Test
    void lampsArePoolsOfLightAndTheRestFlickerOnly() {
        MAPS.forEach((id, map) -> {
            assertTrue(map.lamps().size() >= 4, id);
            assertTrue(map.steady().size() >= 2, id + " needs pools of light");
            map.lamps().forEach((name, list) -> list.forEach(p -> assertEquals(
                    "redstone_lamp[lit=" + map.steady().contains(name) + "]",
                    map.block(p.x(), p.y(), p.z()), id + " " + name)));
            long fill = 0;
            for (int z = 0; z < map.sizeZ(); z++) {
                for (int x = 0; x < map.sizeX(); x++) {
                    if (map.name(x, BlockMap.WALK_Y + 2, z).equals("light")) {
                        fill++;
                    }
                }
            }
            assertTrue(fill >= 30, id + " fill lights " + fill);
        });
    }

    @Test
    void piecesChangeBlocksOfTheSameKindAndSwitchesAreRealBlocks() {
        MAPS.forEach((id, map) -> {
            assertFalse(map.pieces().isEmpty(), id);
            map.pieces().forEach((name, list) -> list.forEach(change -> {
                Pos p = change.pos();
                String now = map.name(p.x(), p.y(), p.z());
                String then = BlockMap.nameOf(change.data());
                assertTrue(now.equals(then) || now.equals("air") || then.equals("air")
                        || name.equals("toy") || name.equals("grave"), id + " " + name + " "
                        + now + " -> " + then);
            }));
            map.switches().forEach((name, cells) -> cells.forEach(p -> assertTrue(
                    !map.name(p.x(), p.y(), p.z()).equals("air") || map.props().containsKey(name),
                    id + " switch " + name + " at " + p)));
            map.props().forEach((name, at) -> assertTrue(map.passable((int) Math.floor(at.x()),
                    (int) Math.floor(at.y()), (int) Math.floor(at.z())), id + " prop " + name));
        });
    }

    @Test
    void theExitSlamsShutAndOpensOntoDarkness() {
        MAPS.forEach((id, map) -> {
            String exit = map.switches().keySet().stream()
                    .filter(name -> map.pieces().containsKey(name + "_open")).findFirst()
                    .orElseThrow(() -> new AssertionError(id + " has no exit"));
            map.pieces().get(exit).forEach(c -> assertTrue(c.data().contains("open=false"), id));
            map.pieces().get(exit + "_open")
                    .forEach(c -> assertTrue(c.data().contains("open=true"), id));
            Pos door = map.pieces().get(exit).getFirst().pos();
            assertTrue(map.name(door.x(), door.y(), door.z()).endsWith("_door"), id);
        });
    }

    @Test
    void theKeyCanBeReachedOnFoot() {
        MAPS.forEach((id, map) -> {
            Map<Pos, Integer> reach = map.distances(spawnCell(map));
            map.props().forEach((name, at) -> assertTrue(reach.keySet().stream().anyMatch(p ->
                    Math.hypot(p.x() + 0.5 - at.x(), p.z() + 0.5 - at.z()) <= 2.5),
                    id + " " + name));
            map.switches().forEach((name, cells) -> assertTrue(reach.keySet().stream()
                    .anyMatch(p -> Math.hypot(p.x() - cells.getFirst().x(),
                            p.z() - cells.getFirst().z()) <= 2.5), id + " " + name));
        });
    }

    @Test
    void theSameMapIsBuiltEveryTime() {
        BlockMap first = ToyFactoryMap.build();
        BlockMap second = ToyFactoryMap.build();
        for (int y = 0; y < first.sizeY(); y++) {
            for (int z = 0; z < first.sizeZ(); z++) {
                for (int x = 0; x < first.sizeX(); x++) {
                    assertEquals(first.block(x, y, z), second.block(x, y, z));
                }
            }
        }
    }
}
