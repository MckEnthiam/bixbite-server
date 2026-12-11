package com.bixbite.cosmetic.border;

import org.bukkit.HeightMap;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Esprits (pack) : des runes rouges s'élèvent lentement du bord (particule « âme de sculk » redessinée par le pack),
 * au-dessus d'un liseré de poussière à la couleur de la faction.
 */
final class SpiritStyle {

    void draw(Player player, List<BorderPoint> points, long tick) {
        World world = player.getWorld();
        int i = 0;
        for (BorderPoint point : points) {
            i++;
            if (!world.isChunkLoaded(point.bx() >> 4, point.bz() >> 4)) {
                continue;
            }
            double ground = world.getHighestBlockYAt(point.bx(), point.bz(), HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1.05;
            player.spawnParticle(Particle.DUST, point.px(), ground, point.pz(), 1, 0, 0, 0, 0,
                    new Particle.DustOptions(point.color(), 0.9f));
            if ((i + tick) % 3 == 0) {
                player.spawnParticle(Particle.SCULK_SOUL, point.px(), ground + 0.2, point.pz(), 0, 0, 1, 0, 0.035);
            }
        }
    }
}
