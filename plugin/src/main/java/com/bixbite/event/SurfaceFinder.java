package com.bixbite.event;

import com.bixbite.BixbitePlugin;
import com.bixbite.territory.ChunkPos;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.concurrent.ThreadLocalRandom;

/** Cherche un emplacement en surface autour du spawn, hors territoire, zone, liquide et bordure. */
public final class SurfaceFinder {

    private static final int ATTEMPTS = 20;

    private SurfaceFinder() {
    }

    /** Monde configuré, ou le premier monde chargé. */
    public static World world(BixbitePlugin plugin, String path) {
        World world = Bukkit.getWorld(plugin.getConfig().getString(path, "world"));
        if (world == null && !Bukkit.getWorlds().isEmpty()) {
            world = Bukkit.getWorlds().get(0);
        }
        return world;
    }

    /** Bloc d'air posé sur un sol solide, ou null après plusieurs essais infructueux. */
    public static Block randomSurface(BixbitePlugin plugin, World world, int radius) {
        Location spawn = world.getSpawnLocation();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int r = Math.max(16, radius);
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            int x = spawn.getBlockX() + random.nextInt(-r, r + 1);
            int z = spawn.getBlockZ() + random.nextInt(-r, r + 1);
            Block ground = world.getHighestBlockAt(x, z);
            Block above = ground.getRelative(0, 1, 0);
            if (ground.isLiquid() || !ground.getType().isSolid() || !above.getType().isAir()
                    || !world.getWorldBorder().isInside(above.getLocation())) {
                continue;
            }
            if (plugin.getClaimManager().ownerAt(above) != null || plugin.getClaimManager().isReserved(ChunkPos.of(above))) {
                continue;
            }
            return above;
        }
        return null;
    }
}
