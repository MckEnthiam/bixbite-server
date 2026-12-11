package com.bixbite.cosmetic.border;

import io.papermc.paper.math.BlockPosition;
import io.papermc.paper.math.Position;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Dalles runiques (pack) : le bloc de surface devient, pour ce joueur, une variante de bloc de commande que le pack
 * redessine en dalle de pierre gravée d'une rune lumineuse (website/tools/identity_visuals.py, RUNE_VARIANTS).
 * Une variante par teinte : 12 états du bloc de commande en chaîne puis 4 du bloc de commande répétitif.
 */
final class RuneStyle {

    private static final String[] FACINGS = {"down", "east", "north", "south", "up", "west"};
    private static final BlockData[] VARIANTS = new BlockData[16];

    static {
        int i = 0;
        for (String conditional : new String[]{"false", "true"}) {
            for (String facing : FACINGS) {
                VARIANTS[i++] = Bukkit.createBlockData("minecraft:chain_command_block[conditional=" + conditional + ",facing=" + facing + "]");
            }
        }
        for (int k = 0; k < 4; k++) {
            VARIANTS[i++] = Bukkit.createBlockData("minecraft:repeating_command_block[conditional=false,facing=" + FACINGS[k] + "]");
        }
    }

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
            out.put(Position.block(surface.getX(), surface.getY(), surface.getZ()), VARIANTS[DyePalette.index(point.color())]);
        }
        return out;
    }
}
