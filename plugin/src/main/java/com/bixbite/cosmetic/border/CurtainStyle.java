package com.bixbite.cosmetic.border;

import org.bukkit.Color;
import org.bukkit.HeightMap;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Rideau de particules : colonne qui monte du sol, dont la hauteur ondule le long du bord,
 * couleur de la faction qui scintille vers le blanc, point lumineux au sommet.
 */
final class CurtainStyle {

    private static final double STEP = 0.4;

    void draw(Player player, List<BorderPoint> points, long tick) {
        World world = player.getWorld();
        for (BorderPoint point : points) {
            if (!world.isChunkLoaded(point.bx() >> 4, point.bz() >> 4)) {
                continue;
            }
            double ground = world.getHighestBlockYAt(point.bx(), point.bz(), HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1.0;
            double wave = Math.sin(tick * 0.25 + (point.px() + point.pz()) * 0.35);
            double top = 1.6 + wave * 0.9;
            Particle.DustTransition dust = new Particle.DustTransition(point.color(), lighter(point.color()), 1.1f);
            for (double h = 0.1; h <= top; h += STEP) {
                player.spawnParticle(Particle.DUST_COLOR_TRANSITION, point.px(), ground + h, point.pz(), 1, 0, 0, 0, 0, dust);
            }
            if (wave > 0.85) {
                player.spawnParticle(Particle.END_ROD, point.px(), ground + top + 0.2, point.pz(), 1, 0, 0.02, 0, 0.005);
            }
        }
    }

    private static Color lighter(Color c) {
        return Color.fromRGB((c.getRed() + 255) / 2, (c.getGreen() + 255) / 2, (c.getBlue() + 255) / 2);
    }
}
