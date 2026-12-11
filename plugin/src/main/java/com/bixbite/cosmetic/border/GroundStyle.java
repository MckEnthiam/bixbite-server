package com.bixbite.cosmetic.border;

import io.papermc.paper.math.BlockPosition;
import io.papermc.paper.math.Position;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Ligne au sol : le bloc de surface de chaque point est remplacé, pour ce joueur seulement, par du béton
 * de la couleur la plus proche. Le monde n'est jamais modifié ; les blocs quittés reprennent leur aspect réel.
 */
final class GroundStyle {

    private static final Object[][] PALETTE = {
            {Material.WHITE_CONCRETE, 0xF9FFFE}, {Material.ORANGE_CONCRETE, 0xF9801D},
            {Material.MAGENTA_CONCRETE, 0xC74EBD}, {Material.LIGHT_BLUE_CONCRETE, 0x3AB3DA},
            {Material.YELLOW_CONCRETE, 0xFED83D}, {Material.LIME_CONCRETE, 0x80C71F},
            {Material.PINK_CONCRETE, 0xF38BAA}, {Material.GRAY_CONCRETE, 0x474F52},
            {Material.LIGHT_GRAY_CONCRETE, 0x9D9D97}, {Material.CYAN_CONCRETE, 0x169C9C},
            {Material.PURPLE_CONCRETE, 0x8932B8}, {Material.BLUE_CONCRETE, 0x3C44AA},
            {Material.BROWN_CONCRETE, 0x835432}, {Material.GREEN_CONCRETE, 0x5E7C16},
            {Material.RED_CONCRETE, 0xB02E26}, {Material.BLACK_CONCRETE, 0x1D1D21},
    };

    /** Blocs factices actuellement affichés, par joueur (monde, positions). */
    private final Map<UUID, Shown> shown = new HashMap<>();

    private record Shown(String world, Map<BlockPosition, BlockData> blocks) {
    }

    void draw(Player player, List<BorderPoint> points) {
        World world = player.getWorld();
        Map<BlockPosition, BlockData> next = new HashMap<>();
        for (BorderPoint point : points) {
            if (!world.isChunkLoaded(point.bx() >> 4, point.bz() >> 4)) {
                continue;
            }
            Block surface = world.getHighestBlockAt(point.bx(), point.bz(), HeightMap.MOTION_BLOCKING_NO_LEAVES);
            if (surface.isLiquid() || surface.getType().isAir()) {
                continue;
            }
            next.put(Position.block(surface.getX(), surface.getY(), surface.getZ()), concrete(point.color()).createBlockData());
        }
        Map<BlockPosition, BlockData> changes = new HashMap<>(next);
        Shown before = shown.remove(player.getUniqueId());
        if (before != null && before.world().equals(world.getName())) {
            for (BlockPosition pos : before.blocks().keySet()) {
                if (!next.containsKey(pos)) {
                    changes.put(pos, world.getBlockAt(pos.blockX(), pos.blockY(), pos.blockZ()).getBlockData());
                }
            }
        }
        if (!next.isEmpty()) {
            shown.put(player.getUniqueId(), new Shown(world.getName(), next));
        }
        if (!changes.isEmpty()) {
            player.sendMultiBlockChange(changes);
        }
    }

    /** Rend l'aspect réel de tous les blocs factices (changement de style, arrêt du plugin). */
    void clearAll() {
        for (Map.Entry<UUID, Shown> entry : shown.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            World world = Bukkit.getWorld(entry.getValue().world());
            if (player == null || world == null || !player.getWorld().equals(world)) {
                continue;
            }
            Map<BlockPosition, BlockData> real = new HashMap<>();
            for (BlockPosition pos : entry.getValue().blocks().keySet()) {
                real.put(pos, world.getBlockAt(pos.blockX(), pos.blockY(), pos.blockZ()).getBlockData());
            }
            player.sendMultiBlockChange(real);
        }
        shown.clear();
    }

    void forget(UUID playerId) {
        shown.remove(playerId);
    }

    private static Material concrete(Color color) {
        Material best = Material.WHITE_CONCRETE;
        long bestDistance = Long.MAX_VALUE;
        for (Object[] entry : PALETTE) {
            int rgb = (int) entry[1];
            long dr = ((rgb >> 16) & 0xFF) - color.getRed();
            long dg = ((rgb >> 8) & 0xFF) - color.getGreen();
            long db = (rgb & 0xFF) - color.getBlue();
            long distance = dr * dr + dg * dg + db * db;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = (Material) entry[0];
            }
        }
        return best;
    }
}
