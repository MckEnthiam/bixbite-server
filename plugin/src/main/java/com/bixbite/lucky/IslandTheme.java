package com.bixbite.lucky;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;

import java.util.Random;

/** Types d'îles : surface, sous-couche, roche, bloc de pont donné aux joueurs, décor (arbre, cactus...). */
enum IslandTheme {
    PLAINES("Plaines", Material.GRASS_BLOCK, Material.DIRT, Material.STONE, Material.OAK_PLANKS),
    DESERT("Désert", Material.SAND, Material.SANDSTONE, Material.SANDSTONE, Material.SMOOTH_SANDSTONE),
    NEIGE("Toundra", Material.SNOW_BLOCK, Material.PACKED_ICE, Material.STONE, Material.SPRUCE_PLANKS),
    NETHER("Nether", Material.CRIMSON_NYLIUM, Material.NETHERRACK, Material.BLACKSTONE, Material.CRIMSON_PLANKS),
    END("End", Material.END_STONE, Material.END_STONE, Material.OBSIDIAN, Material.PURPUR_BLOCK),
    CHAMPIGNONS("Champignons", Material.MYCELIUM, Material.DIRT, Material.STONE, Material.RED_TERRACOTTA),
    CERISIER("Cerisiers", Material.GRASS_BLOCK, Material.DIRT, Material.STONE, Material.CHERRY_PLANKS),
    TRESOR("Trésor", Material.GOLD_BLOCK, Material.SMOOTH_QUARTZ, Material.QUARTZ_BLOCK, Material.QUARTZ_BRICKS);

    final String label;
    final Material top;
    final Material sub;
    final Material rock;
    final Material bridge;

    IslandTheme(String label, Material top, Material sub, Material rock, Material bridge) {
        this.label = label;
        this.top = top;
        this.sub = sub;
        this.rock = rock;
        this.bridge = bridge;
    }

    static IslandTheme randomPlayable(Random random) {
        IslandTheme[] playable = {PLAINES, DESERT, NEIGE, NETHER, END, CHAMPIGNONS, CERISIER};
        return playable[random.nextInt(playable.length)];
    }

    /** Île en forme de goutte renversée : surface plate à y, dessous en cône irrégulier. */
    void island(World world, int cx, int y, int cz, int radius, Random random) {
        for (int x = -radius - 1; x <= radius + 1; x++) {
            for (int z = -radius - 1; z <= radius + 1; z++) {
                double d = Math.hypot(x, z) + random.nextDouble() * 0.6;
                if (d > radius + 0.3) {
                    continue;
                }
                int depth = (int) Math.round((radius - d) * 1.3) + 2 + random.nextInt(2);
                for (int k = 0; k < depth; k++) {
                    Material m = k == 0 ? top : k <= 2 ? sub : rock;
                    world.getBlockAt(cx + x, y - k, cz + z).setType(m, false);
                }
            }
        }
    }

    /** Décor posé sur la surface (pied en y + 1). */
    void decorate(World world, int x, int y, int z, Random random) {
        switch (this) {
            case PLAINES -> tree(world, x, y, z, Material.OAK_LOG, Material.OAK_LEAVES, 4);
            case CERISIER -> {
                tree(world, x, y, z, Material.CHERRY_LOG, Material.CHERRY_LEAVES, 4);
                for (int i = 0; i < 6; i++) {
                    int px = x + random.nextInt(5) - 2;
                    int pz = z + random.nextInt(5) - 2;
                    if (world.getBlockAt(px, y + 1, pz).getType().isAir() && world.getBlockAt(px, y, pz).getType() == top) {
                        world.getBlockAt(px, y + 1, pz).setType(Material.PINK_PETALS, false);
                    }
                }
            }
            case NEIGE -> {
                for (int k = 1; k <= 6; k++) {
                    world.getBlockAt(x, y + k, z).setType(Material.SPRUCE_LOG, false);
                }
                for (int k = 2; k <= 7; k++) {
                    int r = k >= 6 ? 0 : (7 - k) / 2 + 1;
                    for (int dx = -r; dx <= r; dx++) {
                        for (int dz = -r; dz <= r; dz++) {
                            if (Math.abs(dx) + Math.abs(dz) <= r + 1 && !(dx == 0 && dz == 0 && k <= 6)) {
                                leaf(world, x + dx, y + k, z + dz, Material.SPRUCE_LEAVES);
                            }
                        }
                    }
                }
            }
            case DESERT -> {
                for (int k = 1; k <= 3; k++) {
                    world.getBlockAt(x, y + k, z).setType(Material.CACTUS, false);
                }
                world.getBlockAt(x + 2, y + 1, z + 1).setType(Material.DEAD_BUSH, false);
            }
            case NETHER -> {
                for (int k = 1; k <= 5; k++) {
                    world.getBlockAt(x, y + k, z).setType(Material.CRIMSON_STEM, false);
                }
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        world.getBlockAt(x + dx, y + 6, z + dz).setType(Math.abs(dx) + Math.abs(dz) == 0
                                ? Material.SHROOMLIGHT : Material.NETHER_WART_BLOCK, false);
                        if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                            world.getBlockAt(x + dx, y + 5, z + dz).setType(Material.NETHER_WART_BLOCK, false);
                        }
                    }
                }
            }
            case END -> {
                for (int k = 1; k <= 4; k++) {
                    world.getBlockAt(x, y + k, z).setType(Material.PURPUR_PILLAR, false);
                }
                world.getBlockAt(x, y + 5, z).setType(Material.END_ROD, false);
                world.getBlockAt(x + 2, y + 1, z - 1).setType(Material.CHORUS_FLOWER, false);
            }
            case CHAMPIGNONS -> {
                for (int k = 1; k <= 4; k++) {
                    world.getBlockAt(x, y + k, z).setType(Material.MUSHROOM_STEM, false);
                }
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        if (Math.abs(dx) + Math.abs(dz) <= 3) {
                            world.getBlockAt(x + dx, y + 5, z + dz).setType(Material.RED_MUSHROOM_BLOCK, false);
                        }
                    }
                }
            }
            case TRESOR -> {
                world.getBlockAt(x, y + 1, z).setType(Material.BEACON, false);
                world.getBlockAt(x, y, z).setType(Material.DIAMOND_BLOCK, false);
            }
        }
    }

    private static void tree(World world, int x, int y, int z, Material log, Material leaves, int height) {
        for (int k = 1; k <= height; k++) {
            world.getBlockAt(x, y + k, z).setType(log, false);
        }
        for (int dy = height - 1; dy <= height + 1; dy++) {
            int r = dy == height + 1 ? 1 : 2;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (!(dx == 0 && dz == 0 && dy <= height) && !(Math.abs(dx) == 2 && Math.abs(dz) == 2)) {
                        leaf(world, x + dx, y + dy, z + dz, leaves);
                    }
                }
            }
        }
    }

    private static void leaf(World world, int x, int y, int z, Material leaves) {
        BlockData data = leaves.createBlockData();
        if (data instanceof Leaves l) {
            l.setPersistent(true);
        }
        world.getBlockAt(x, y, z).setBlockData(data, false);
    }
}
