package com.bixbite.cosmetic.border;

import io.papermc.paper.math.BlockPosition;
import io.papermc.paper.math.Position;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Mur de verre teinté de 3 blocs de haut, posé dans l'air au-dessus du sol. Il s'ouvre dans un rayon de
 * 3 blocs autour du joueur : le client croirait sinon à un vrai mur et bloquerait le passage.
 */
final class GlassStyle {

    private static final int HEIGHT = 3;
    private static final double OPEN_RADIUS = 3.0;

    Map<BlockPosition, BlockData> blocks(Player player, List<BorderPoint> points) {
        World world = player.getWorld();
        Location loc = player.getLocation();
        Map<BlockPosition, BlockData> out = new HashMap<>();
        for (BorderPoint point : points) {
            double dx = point.bx() + 0.5 - loc.getX();
            double dz = point.bz() + 0.5 - loc.getZ();
            if (dx * dx + dz * dz < OPEN_RADIUS * OPEN_RADIUS || !world.isChunkLoaded(point.bx() >> 4, point.bz() >> 4)) {
                continue;
            }
            int ground = world.getHighestBlockYAt(point.bx(), point.bz(), HeightMap.MOTION_BLOCKING_NO_LEAVES);
            BlockData glass = DyePalette.material(point.color(), "_STAINED_GLASS").createBlockData();
            for (int h = 1; h <= HEIGHT; h++) {
                if (world.getBlockAt(point.bx(), ground + h, point.bz()).getType().isAir()) {
                    out.put(Position.block(point.bx(), ground + h, point.bz()), glass);
                }
            }
        }
        return out;
    }
}
