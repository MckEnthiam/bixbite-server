package com.bixbite.cosmetic.border;

import io.papermc.paper.math.BlockPosition;
import io.papermc.paper.math.Position;
import org.bukkit.HeightMap;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Ligne au sol : le bloc de surface de chaque point devient du béton de la couleur de la faction. */
final class GroundStyle {

    Map<BlockPosition, BlockData> blocks(Player player, List<BorderPoint> points) {
        World world = player.getWorld();
        Map<BlockPosition, BlockData> out = new HashMap<>();
        for (BorderPoint point : points) {
            if (!world.isChunkLoaded(point.bx() >> 4, point.bz() >> 4)) {
                continue;
            }
            Block surface = world.getHighestBlockAt(point.bx(), point.bz(), HeightMap.MOTION_BLOCKING_NO_LEAVES);
            if (surface.isLiquid() || surface.getType().isAir()) {
                continue;
            }
            out.put(Position.block(surface.getX(), surface.getY(), surface.getZ()),
                    DyePalette.material(point.color(), "_CONCRETE").createBlockData());
        }
        return out;
    }
}
