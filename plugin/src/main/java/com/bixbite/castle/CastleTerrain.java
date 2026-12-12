package com.bixbite.castle;

import org.bukkit.Material;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.bukkit.util.noise.SimplexOctaveGenerator;

import java.util.List;
import java.util.Random;

/**
 * Terrain du monde castle : plaine douce (hauteur 61 à 67), herbe, terre, pierre, socle ; biome plaines avec les
 * décorations vanilla (arbres, fleurs) et les mobs. Hauteur déterministe (graine fixe), réutilisée pour effacer
 * un château et rendre le terrain d'origine.
 */
final class CastleTerrain extends ChunkGenerator {

    static final int BASE = 64;
    private static final SimplexOctaveGenerator NOISE = new SimplexOctaveGenerator(424242L, 4);

    static {
        NOISE.setScale(1.0 / 160);
    }

    static int height(int x, int z) {
        return BASE + (int) Math.round(NOISE.noise(x, z, 0.5, 0.5, true) * 3);
    }

    /** Bloc naturel du terrain à cette position. */
    static Material natural(int x, int y, int z, int minY) {
        int h = height(x, z);
        if (y == minY) {
            return Material.BEDROCK;
        }
        if (y > h) {
            return Material.AIR;
        }
        if (y == h) {
            return Material.GRASS_BLOCK;
        }
        return y >= h - 3 ? Material.DIRT : Material.STONE;
    }

    @Override
    public void generateNoise(WorldInfo info, Random random, int chunkX, int chunkZ, ChunkData data) {
        int minY = info.getMinHeight();
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = (chunkX << 4) + dx;
                int z = (chunkZ << 4) + dz;
                int h = height(x, z);
                data.setBlock(dx, minY, dz, Material.BEDROCK);
                data.setRegion(dx, minY + 1, dz, dx + 1, h - 3, dz + 1, Material.STONE);
                data.setRegion(dx, h - 3, dz, dx + 1, h, dz + 1, Material.DIRT);
                data.setBlock(dx, h, dz, Material.GRASS_BLOCK);
            }
        }
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo info) {
        return new BiomeProvider() {
            @Override
            public Biome getBiome(WorldInfo worldInfo, int x, int y, int z) {
                return Biome.PLAINS;
            }

            @Override
            public List<Biome> getBiomes(WorldInfo worldInfo) {
                return List.of(Biome.PLAINS);
            }
        };
    }

    @Override
    public boolean shouldGenerateDecorations() {
        return true;
    }

    @Override
    public boolean shouldGenerateMobs() {
        return false;
    }
}
