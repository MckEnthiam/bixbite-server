package com.bixbite.ranking;

import com.bixbite.BixbitePlugin;
import com.bixbite.manager.FactionManager;
import com.bixbite.model.Faction;
import com.bixbite.model.PlayerData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Source unique des classements hebdomadaires et cumulés. */
public final class RankingService {

    public enum Mode { WEEKLY, TOTAL }

    private final BixbitePlugin plugin;
    private final Object lock = new Object();
    private List<Faction> factionWeekly = List.of();
    private List<Faction> factionTotal = List.of();
    private List<PlayerData> playerWeekly = List.of();
    private List<PlayerData> playerTotal = List.of();
    private boolean dirty = true;

    public RankingService(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    public void invalidate() {
        synchronized (lock) {
            dirty = true;
        }
    }

    private void refresh() {
        synchronized (lock) {
            if (!dirty) return;
            FactionManager manager = plugin.getFactionManager();
            long activeMinimum = plugin.getWeekManager() != null ? plugin.getWeekManager().getActiveMinPoints() : 1L;

            factionWeekly = sortedFactions(manager, Mode.WEEKLY, activeMinimum);
            factionTotal = sortedFactions(manager, Mode.TOTAL, activeMinimum);
            playerWeekly = sortedPlayers(manager, Mode.WEEKLY);
            playerTotal = sortedPlayers(manager, Mode.TOTAL);
            dirty = false;
        }
    }

    private List<Faction> sortedFactions(FactionManager manager, Mode mode, long activeMinimum) {
        List<Faction> factions = new ArrayList<>(manager.allFactions().values());
        factions.sort((left, right) -> {
            long leftPoints = mode == Mode.WEEKLY ? left.weeklyPoints() : left.totalPoints();
            long rightPoints = mode == Mode.WEEKLY ? right.weeklyPoints() : right.totalPoints();
            int result = Long.compare(rightPoints, leftPoints);
            if (result != 0) return result;
            if (mode == Mode.WEEKLY) {
                result = Integer.compare(right.activeMemberCount(activeMinimum), left.activeMemberCount(activeMinimum));
                if (result != 0) return result;
            }
            result = Long.compare(left.createdAtMillis(), right.createdAtMillis());
            return result != 0 ? result : left.id().compareTo(right.id());
        });
        return List.copyOf(factions);
    }

    private List<PlayerData> sortedPlayers(FactionManager manager, Mode mode) {
        List<PlayerData> players = new ArrayList<>(manager.allPlayers().values());
        players.sort((left, right) -> {
            long leftWeek = left.weeklyPoints();
            long rightWeek = right.weeklyPoints();
            long leftTotal = left.totalPoints();
            long rightTotal = right.totalPoints();
            int result = mode == Mode.WEEKLY
                    ? Long.compare(rightWeek, leftWeek)
                    : Long.compare(rightTotal, leftTotal);
            if (result != 0) return result;
            if (mode == Mode.WEEKLY) {
                result = Long.compare(rightTotal, leftTotal);
                if (result != 0) return result;
            }
            result = Long.compare(left.firstJoinedMillis(), right.firstJoinedMillis());
            if (result != 0) return result;
            return left.uuid().compareTo(right.uuid());
        });
        return List.copyOf(players);
    }

    public List<Faction> factionRanking(Mode mode) {
        refresh();
        synchronized (lock) {
            return mode == Mode.WEEKLY ? factionWeekly : factionTotal;
        }
    }

    public List<PlayerData> playerRanking(Mode mode) {
        refresh();
        synchronized (lock) {
            return mode == Mode.WEEKLY ? playerWeekly : playerTotal;
        }
    }

    public int factionRank(String factionId, Mode mode) {
        if (factionId == null) return 0;
        int rank = 1;
        for (Faction faction : factionRanking(mode)) {
            if (faction.id().equals(factionId)) return rank;
            rank++;
        }
        return 0;
    }

    public int playerRank(UUID playerId, Mode mode) {
        if (playerId == null) return 0;
        int rank = 1;
        for (PlayerData player : playerRanking(mode)) {
            if (player.uuid().equals(playerId)) return rank;
            rank++;
        }
        return 0;
    }
}
