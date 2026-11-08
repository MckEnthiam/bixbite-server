package com.bixbite.economy;

import com.bixbite.BixbitePlugin;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;

/** Calcule les gains de fin de semaine à partir du rang final. */
public final class RewardCalculator {

    private RewardCalculator() {}

    public static long multiplier(BixbitePlugin plugin, int rank) {
        FileConfiguration config = plugin.getConfig();
        if (rank <= 0) return 0L;
        List<Integer> configured = config.getIntegerList("economy.rank-multipliers");
        if (configured == null || configured.isEmpty()) {
            configured = List.of(10, 5, 2);
        }
        if (rank <= configured.size()) return Math.max(0L, configured.get(rank - 1));
        return Math.max(0L, config.getLong("economy.default-multiplier", 1L));
    }

    public static long reward(BixbitePlugin plugin, int rank, long weeklyPoints) {
        if (weeklyPoints <= 0L) return 0L;
        return weeklyPoints * multiplier(plugin, rank);
    }
}
