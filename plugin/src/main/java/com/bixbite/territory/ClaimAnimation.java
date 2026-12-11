package com.bixbite.territory;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Faction;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;

/**
 * Animation de revendication, visible par tous : un carré de particules à la couleur de la faction part du bloc
 * du joueur (ou du centre du chunk s'il n'y est pas) et s'agrandit jusqu'aux bords du chunk, puis des colonnes
 * jaillissent aux quatre coins. Les contours habituels reprennent ensuite (BorderRenderer en pause pour ce joueur).
 */
public final class ClaimAnimation {

    private static final int FRAMES = 18;
    private static final long PERIOD = 2L;

    private ClaimAnimation() {
    }

    public static void play(Player player, ChunkPos pos, Faction faction) {
        BixbitePlugin plugin = BixbitePlugin.getInstance();
        World world = Bukkit.getWorld(pos.world());
        if (world == null) {
            return;
        }
        double x0 = pos.x() << 4;
        double z0 = pos.z() << 4;
        Location loc = player.getLocation();
        boolean inside = ChunkPos.of(loc).equals(pos);
        double ox = inside ? loc.getBlockX() + 0.5 : x0 + 8;
        double oz = inside ? loc.getBlockZ() + 0.5 : z0 + 8;
        Particle.DustOptions dust = new Particle.DustOptions(Color.fromRGB(faction.parseColor().value()), 1.6f);
        if (plugin.getBorderRenderer() != null) {
            plugin.getBorderRenderer().pause(player.getUniqueId(), FRAMES * PERIOD + 10);
        }
        int[] frame = {0};
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            double t = (double) (frame[0] + 1) / FRAMES;
            double eased = 1 - Math.pow(1 - t, 3);
            double minX = ox - (ox - x0) * eased;
            double maxX = ox + (x0 + 16 - ox) * eased;
            double minZ = oz - (oz - z0) * eased;
            double maxZ = oz + (z0 + 16 - oz) * eased;
            rectangle(world, minX, maxX, minZ, maxZ, dust);
            if (frame[0] % 3 == 0) {
                world.playSound(new Location(world, ox, loc.getY(), oz), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.7f, 0.6f + 1.2f * (float) t);
            }
            if (++frame[0] >= FRAMES) {
                task.cancel();
                finish(world, x0, z0, ox, oz, loc.getY(), dust);
            }
        }, 0L, PERIOD);
    }

    private static void rectangle(World world, double minX, double maxX, double minZ, double maxZ, Particle.DustOptions dust) {
        for (double x = minX; x <= maxX; x += 0.5) {
            point(world, x, minZ, dust);
            point(world, x, maxZ, dust);
        }
        for (double z = minZ; z <= maxZ; z += 0.5) {
            point(world, minX, z, dust);
            point(world, maxX, z, dust);
        }
    }

    private static void point(World world, double x, double z, Particle.DustOptions dust) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        if (!world.isChunkLoaded(bx >> 4, bz >> 4)) {
            return;
        }
        double y = world.getHighestBlockYAt(bx, bz, HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1.15;
        world.spawnParticle(Particle.DUST, x, y, z, 1, 0, 0, 0, 0, dust);
    }

    /** Colonnes aux quatre coins et son de validation. */
    private static void finish(World world, double x0, double z0, double ox, double oz, double y, Particle.DustOptions dust) {
        double[][] corners = {{x0, z0}, {x0 + 16, z0}, {x0, z0 + 16}, {x0 + 16, z0 + 16}};
        for (double[] c : corners) {
            int bx = (int) Math.floor(c[0]);
            int bz = (int) Math.floor(c[1]);
            double base = world.isChunkLoaded(bx >> 4, bz >> 4)
                    ? world.getHighestBlockYAt(bx, bz, HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1 : y;
            for (double h = 0; h < 6; h += 0.3) {
                world.spawnParticle(Particle.DUST, c[0], base + h, c[1], 1, 0, 0, 0, 0, dust);
            }
            world.spawnParticle(Particle.END_ROD, c[0], base + 0.5, c[1], 12, 0.05, 1.2, 0.05, 0.08);
        }
        Location center = new Location(world, ox, y, oz);
        world.playSound(center, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1f, 1.2f);
        world.playSound(center, Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.4f);
    }
}
