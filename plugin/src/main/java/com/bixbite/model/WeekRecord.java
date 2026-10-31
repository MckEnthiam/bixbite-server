package com.bixbite.model;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Enregistrement d'une semaine passée pour le Hall of Fame. */
public final class WeekRecord {

    public record FactionPodiumEntry(int rank, String factionId, String displayName, String color, long points, int activeMembers, long rewardBixbite) {
        public FactionPodiumEntry(String factionId, String displayName, String color, long points, long rewardBixbite) {
            this(1, factionId, displayName, color, points, 0, rewardBixbite);
        }
    }
    public record PlayerPodiumEntry(UUID playerId, String playerName, long points) {}

    private final int weekNumber;
    private final long endedAtMillis;
    private final List<FactionPodiumEntry> topFactions;
    private final List<PlayerPodiumEntry> topPlayers;

    public WeekRecord(int weekNumber, long endedAtMillis, List<FactionPodiumEntry> topFactions, List<PlayerPodiumEntry> topPlayers) {
        this.weekNumber = weekNumber;
        this.endedAtMillis = endedAtMillis;
        this.topFactions = topFactions != null ? List.copyOf(topFactions) : Collections.emptyList();
        this.topPlayers = topPlayers != null ? List.copyOf(topPlayers) : Collections.emptyList();
    }

    public int weekNumber() {
        return weekNumber;
    }

    public long endedAtMillis() {
        return endedAtMillis;
    }

    public List<FactionPodiumEntry> topFactions() {
        return topFactions;
    }

    public List<PlayerPodiumEntry> topPlayers() {
        return topPlayers;
    }
}
