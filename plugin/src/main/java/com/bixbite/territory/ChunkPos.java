package com.bixbite.territory;

import org.bukkit.Location;
import org.bukkit.block.Block;

import java.util.List;

/** Position d'un chunk (monde + coordonnées de chunk). Clé de stockage : "monde;x;z". */
public record ChunkPos(String world, int x, int z) {

    public static ChunkPos of(Location location) {
        return new ChunkPos(location.getWorld().getName(), location.getBlockX() >> 4, location.getBlockZ() >> 4);
    }

    public static ChunkPos of(Block block) {
        return new ChunkPos(block.getWorld().getName(), block.getX() >> 4, block.getZ() >> 4);
    }

    /** Relit une clé "monde;x;z" ; renvoie null si elle est mal formée. */
    public static ChunkPos parse(String key) {
        if (key == null) {
            return null;
        }
        int last = key.lastIndexOf(';');
        int middle = last > 0 ? key.lastIndexOf(';', last - 1) : -1;
        if (middle <= 0) {
            return null;
        }
        try {
            return new ChunkPos(key.substring(0, middle),
                    Integer.parseInt(key.substring(middle + 1, last)),
                    Integer.parseInt(key.substring(last + 1)));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public String key() {
        return world + ";" + x + ";" + z;
    }

    public ChunkPos offset(int dx, int dz) {
        return new ChunkPos(world, x + dx, z + dz);
    }

    /** Les 4 voisins directs (nord, sud, est, ouest). */
    public List<ChunkPos> neighbours() {
        return List.of(offset(0, -1), offset(0, 1), offset(1, 0), offset(-1, 0));
    }

    /** Coordonnées bloc du coin nord-ouest, pour l'affichage. */
    public String blockRange() {
        return "x " + (x << 4) + " à " + ((x << 4) + 15) + ", z " + (z << 4) + " à " + ((z << 4) + 15);
    }
}
