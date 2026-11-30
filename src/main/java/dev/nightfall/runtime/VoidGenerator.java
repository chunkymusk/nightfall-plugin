package dev.nightfall.runtime;

import java.util.List;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

/** Generates nothing at all: every block in the maps world is one a map put there. */
final class VoidGenerator extends ChunkGenerator {

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo world) {
        return new BiomeProvider() {
            @Override
            public Biome getBiome(WorldInfo info, int x, int y, int z) {
                return Biome.THE_VOID;
            }

            @Override
            public List<Biome> getBiomes(WorldInfo info) {
                return List.of(Biome.THE_VOID);
            }
        };
    }

    @Override
    public Location getFixedSpawnLocation(World world, java.util.Random random) {
        return new Location(world, 0.5, 200.0, 0.5);
    }

    @Override
    public boolean canSpawn(World world, int x, int z) {
        return false;
    }
}
