package com.bixbite.lucky;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.Random;

/**
 * Arène d'un duel : deux îles de joueurs du même thème (x = -22 et +22), une île Trésor au centre, deux îlots
 * latéraux, des lucky blocks (éponges) sur chacune, une cage de verre sur chaque point de départ.
 * Boîte de l'arène : x ±HALF_X, y [Y - 40, Y + 40], z ±HALF_Z autour du centre.
 */
final class ArenaBuilder {

    static final int Y = 100;
    static final int HALF_X = 44;
    static final int HALF_Z = 26;
    private static final int SIDE = 22;
    private static final int[][] LUCKY_RING = {{3, -2}, {3, 2}, {0, -3}, {0, 3}, {-2, -2}, {-2, 2}};

    private final World world;
    private final int cx;
    private final int cz;
    private final Random random;
    final IslandTheme theme;

    ArenaBuilder(World world, int cx, int cz, long seed) {
        this.world = world;
        this.cx = cx;
        this.cz = cz;
        this.random = new Random(seed);
        this.theme = IslandTheme.randomPlayable(random);
    }

    /** Point de départ du joueur 0 (ouest) ou 1 (est), tourné vers le centre. */
    Location spawn(int side) {
        int sx = side == 0 ? -SIDE : SIDE;
        return new Location(world, cx + sx + 0.5, Y + 1, cz + 0.5, side == 0 ? -90f : 90f, 0f);
    }

    Location center() {
        return new Location(world, cx + 0.5, Y + 1, cz + 0.5);
    }

    boolean contains(Location location) {
        return location.getWorld() != null && location.getWorld().equals(world)
                && Math.abs(location.getBlockX() - cx) <= HALF_X && Math.abs(location.getBlockZ() - cz) <= HALF_Z
                && location.getY() >= Y - 40 && location.getY() <= Y + 40;
    }

    void build() {
        loadChunks();
        clear();
        for (int side = 0; side < 2; side++) {
            int dir = side == 0 ? -1 : 1;
            int ix = cx + dir * SIDE;
            theme.island(world, ix, Y, cz, 7, random);
            theme.decorate(world, ix + dir * 4, Y, cz + 3, random);
            for (int[] p : LUCKY_RING) {
                lucky(ix + p[0] * -dir, Y + 1, cz + p[1]);
            }
            cage(ix, cz, true);
        }
        IslandTheme.TRESOR.island(world, cx, Y, cz, 4, random);
        IslandTheme.TRESOR.decorate(world, cx, Y, cz, random);
        for (int[] p : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}, {2, 2}, {-2, -2}}) {
            lucky(cx + p[0], Y + 1, cz + p[1]);
        }
        for (int s = -1; s <= 1; s += 2) {
            IslandTheme side = IslandTheme.randomPlayable(random);
            side.island(world, cx, Y - 2, cz + s * 15, 3, random);
            lucky(cx, Y - 1, cz + s * 15);
            lucky(cx + 1, Y - 1, cz + s * 15 + s);
        }
    }

    void openCages() {
        for (int side = 0; side < 2; side++) {
            cage(cx + (side == 0 ? -SIDE : SIDE), cz, false);
        }
    }

    /** Vide la boîte de l'arène (blocs et entités, hors joueurs). */
    void clear() {
        loadChunks();
        for (Entity entity : world.getNearbyEntities(center(), HALF_X, 41, HALF_Z)) {
            if (!(entity instanceof Player)) {
                entity.remove();
            }
        }
        for (int x = -HALF_X; x <= HALF_X; x++) {
            for (int z = -HALF_Z; z <= HALF_Z; z++) {
                for (int y = Y - 40; y <= Y + 40; y++) {
                    Block block = world.getBlockAt(cx + x, y, cz + z);
                    if (!block.getType().isAir()) {
                        block.setType(Material.AIR, false);
                    }
                }
            }
        }
    }

    private void lucky(int x, int y, int z) {
        world.getBlockAt(x, y, z).setType(Material.SPONGE, false);
    }

    private void cage(int x, int z, boolean build) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = 1; dy <= 4; dy++) {
                    boolean wall = dx != 0 || dz != 0 || dy == 4;
                    if (wall && (dy <= 3 || (dx == 0 && dz == 0))) {
                        Block block = world.getBlockAt(x + dx, Y + dy, z + dz);
                        if (build) {
                            block.setType(Material.GLASS, false);
                        } else if (block.getType() == Material.GLASS) {
                            block.setType(Material.AIR, false);
                        }
                    } else if (build && !wall) {
                        world.getBlockAt(x, Y + dy, z).setType(Material.AIR, false);
                    }
                }
            }
        }
    }

    private void loadChunks() {
        for (int x = (cx - HALF_X) >> 4; x <= (cx + HALF_X) >> 4; x++) {
            for (int z = (cz - HALF_Z) >> 4; z <= (cz + HALF_Z) >> 4; z++) {
                world.getChunkAt(x, z).load(true);
            }
        }
    }
}
