package com.bixbite.cosmetic.border;

import io.papermc.paper.math.BlockPosition;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Blocs factices envoyés à un seul joueur. Le monde n'est jamais modifié : à chaque affichage, les blocs
 * qui ne sont plus montrés reprennent leur aspect réel.
 */
final class FakeBlocks {

    private final Map<UUID, Shown> shown = new HashMap<>();

    private record Shown(String world, Map<BlockPosition, BlockData> blocks) {
    }

    /** Affiche exactement ces blocs factices (et rétablit ceux qui n'y sont plus). */
    void show(Player player, Map<BlockPosition, BlockData> next) {
        World world = player.getWorld();
        Map<BlockPosition, BlockData> changes = new HashMap<>(next);
        Shown before = shown.remove(player.getUniqueId());
        if (before != null && before.world().equals(world.getName())) {
            for (BlockPosition pos : before.blocks().keySet()) {
                if (!next.containsKey(pos)) {
                    changes.put(pos, real(world, pos));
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

    void clear(Player player) {
        if (shown.containsKey(player.getUniqueId())) {
            show(player, Map.of());
        }
    }

    void clearAll() {
        for (UUID id : Map.copyOf(shown).keySet()) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                clear(player);
            }
        }
        shown.clear();
    }

    void forget(UUID playerId) {
        shown.remove(playerId);
    }

    private static BlockData real(World world, BlockPosition pos) {
        return world.getBlockAt(pos.blockX(), pos.blockY(), pos.blockZ()).getBlockData();
    }
}
