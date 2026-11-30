package dev.nightfall.runtime;

import dev.nightfall.geom.Vec3;
import dev.nightfall.map.BlockMap;
import dev.nightfall.map.Pos;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;

/**
 * The hidden void world the maps are built in. It is the only world this plugin ever places a block
 * in, and the only way in or out is {@link #travel}.
 */
final class MapsWorld {

    static final String NAME = "nightfall_maps";
    private static final int BASE_Y = 64;
    /** Far enough apart that players in two maps never see anything of each other. */
    private static final int SPACING = 512;
    /** How many players can be in the same scene at once. */
    private static final int COPIES = 4;
    private static final long MIDNIGHT = 18_000L;

    private final Plugin plugin;
    private final Set<UUID> travelling = new HashSet<>();
    private final Set<Long> taken = new HashSet<>();
    private final Map<String, BlockData> blockData = new HashMap<>();

    MapsWorld(Plugin plugin) {
        this.plugin = plugin;
    }

    boolean isMaps(World world) {
        return world != null && world.getName().equals(NAME);
    }

    /**
     * The maps world, created or loaded if need be.
     *
     * @throws IllegalStateException if the server will not provide it
     */
    World world() {
        World world = plugin.getServer().getWorld(NAME);
        if (world == null) {
            world = new WorldCreator(NAME)
                    .environment(World.Environment.NORMAL)
                    .generator(new VoidGenerator())
                    .generateStructures(false)
                    .createWorld();
        }
        if (world == null) {
            throw new IllegalStateException("The world " + NAME + " could not be created");
        }
        quieten(world);
        return world;
    }

    private static void quieten(World world) {
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.SPAWN_MONSTERS, false);
        world.setGameRule(GameRules.SPAWN_PATROLS, false);
        world.setGameRule(GameRules.SPAWN_PHANTOMS, false);
        world.setGameRule(GameRules.SPAWN_WANDERING_TRADERS, false);
        world.setGameRule(GameRules.SPAWN_WARDENS, false);
        world.setGameRule(GameRules.SPAWNER_BLOCKS_WORK, false);
        world.setGameRule(GameRules.RAIDS, false);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.RANDOM_TICK_SPEED, 0);
        world.setGameRule(GameRules.MOB_GRIEFING, false);
        world.setGameRule(GameRules.SPREAD_VINES, false);
        world.setGameRule(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0);
        world.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
        world.setGameRule(GameRules.SHOW_DEATH_MESSAGES, false);
        world.setGameRule(GameRules.ALLOW_ENTERING_NETHER_USING_PORTALS, false);
        world.setDifficulty(Difficulty.PEACEFUL);
        world.setTime(MIDNIGHT);
        world.setStorm(true);
        world.setThundering(true);
        world.setWeatherDuration(Integer.MAX_VALUE);
        world.setThunderDuration(Integer.MAX_VALUE);
    }

    /** Whether the plugin itself is moving this player right now. */
    boolean isTravelling(UUID player) {
        return travelling.contains(player);
    }

    /** The plugin's own teleport, which the guards of the maps world let through. */
    boolean travel(Player player, Location to) {
        boolean added = travelling.add(player.getUniqueId());
        try {
            return player.teleport(to, PlayerTeleportEvent.TeleportCause.PLUGIN);
        } finally {
            if (added) {
                travelling.remove(player.getUniqueId());
            }
        }
    }

    /** Somewhere safe in the normal world, for someone who should not be in the maps world. */
    Location outside() {
        return plugin.getServer().getRespawnWorld().getSpawnLocation().add(0.5, 0.0, 0.5);
    }

    /** A free place for a copy of a map, or empty if all of them are in use. */
    Optional<Site> claim(int slot, BlockMap map) {
        World world = world();
        for (int copy = 0; copy < COPIES; copy++) {
            long key = slot * (long) COPIES + copy;
            if (taken.add(key)) {
                return Optional.of(new Site(world, map, key, slot * SPACING, copy * SPACING));
            }
        }
        return Optional.empty();
    }

    /** One copy of a map in the world. */
    final class Site {

        private final World world;
        private final BlockMap map;
        private final long key;
        private final int originX;
        private final int originZ;

        private Site(World world, BlockMap map, long key, int originX, int originZ) {
            this.world = world;
            this.map = map;
            this.key = key;
            this.originX = originX;
            this.originZ = originZ;
        }

        World world() {
            return world;
        }

        /** Sets every block of the map, which also clears away whatever an earlier run changed. */
        void build() {
            forEachChunk((x, z) -> world.addPluginChunkTicket(x, z, plugin));
            for (int y = 0; y < map.sizeY(); y++) {
                for (int z = 0; z < map.sizeZ(); z++) {
                    for (int x = 0; x < map.sizeX(); x++) {
                        place(new Pos(x, y, z), map.block(x, y, z));
                    }
                }
            }
            BoundingBox box = new BoundingBox(originX, BASE_Y, originZ, originX + map.sizeX(),
                    BASE_Y + map.sizeY(), originZ + map.sizeZ());
            for (Entity entity : world.getNearbyEntities(box)) {
                if (!(entity instanceof Player)) {
                    entity.remove();
                }
            }
        }

        void lamp(String name, boolean lit) {
            map.lamps().getOrDefault(name, java.util.List.of())
                    .forEach(pos -> place(pos, "redstone_lamp[lit=" + lit + "]"));
        }

        void piece(String name) {
            map.pieces().getOrDefault(name, java.util.List.of())
                    .forEach(change -> place(change.pos(), change.data()));
        }

        /** Lets the chunks go and makes the place available again. */
        void release() {
            forEachChunk((x, z) -> world.removePluginChunkTicket(x, z, plugin));
            taken.remove(key);
        }

        /** Map cell of a world block, or empty if it is not in this copy. */
        java.util.Optional<Pos> cellOf(org.bukkit.block.Block block) {
            if (!block.getWorld().equals(world)) {
                return java.util.Optional.empty();
            }
            Pos pos = new Pos(block.getX() - originX, block.getY() - BASE_Y,
                    block.getZ() - originZ);
            return map.inside(pos.x(), pos.y(), pos.z()) ? java.util.Optional.of(pos)
                    : java.util.Optional.empty();
        }

        /** World coordinates of a point given in map coordinates. */
        Vec3 position(Vec3 local) {
            return new Vec3(originX + local.x(), BASE_Y + local.y(), originZ + local.z());
        }

        Location location(Vec3 local, float yaw, float pitch) {
            Vec3 at = position(local);
            return new Location(world, at.x(), at.y(), at.z(), yaw, pitch);
        }

        /** Map coordinates of a world location. */
        Vec3 local(Location at) {
            return new Vec3(at.getX() - originX, at.getY() - BASE_Y, at.getZ() - originZ);
        }

        Location spawn() {
            return location(map.spawn().position(), map.spawn().yaw(), 0f);
        }

        /** Teleports a player to the map's entrance. */
        boolean bringIn(Player player) {
            return travel(player, spawn());
        }

        /** Physics is off, so doors, lamps and bars stay exactly as drawn. */
        private void place(Pos pos, String data) {
            BlockData block = blockData.computeIfAbsent(data,
                    text -> plugin.getServer().createBlockData("minecraft:" + text));
            world.getBlockAt(originX + pos.x(), BASE_Y + pos.y(), originZ + pos.z())
                    .setBlockData(block, false);
        }

        private interface ChunkVisitor {
            void visit(int x, int z);
        }

        private void forEachChunk(ChunkVisitor visitor) {
            for (int x = originX >> 4; x <= (originX + map.sizeX() - 1) >> 4; x++) {
                for (int z = originZ >> 4; z <= (originZ + map.sizeZ() - 1) >> 4; z++) {
                    visitor.visit(x, z);
                }
            }
        }
    }
}
