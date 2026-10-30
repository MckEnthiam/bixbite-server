package com.bixbite.model;

import java.util.Objects;
import java.util.UUID;

/** Données persistantes d'un joueur. */
public final class PlayerData {

    private final UUID uuid;
    private String lastKnownName;
    private long weeklyPoints;
    private long totalPoints;
    private final long firstJoinedMillis;
    private boolean sidebarEnabled = true;

    public PlayerData(UUID uuid, String lastKnownName, long firstJoinedMillis) {
        this(uuid, lastKnownName, 0L, 0L, firstJoinedMillis, true);
    }

    public PlayerData(UUID uuid, String lastKnownName, long weeklyPoints, long totalPoints, long firstJoinedMillis) {
        this(uuid, lastKnownName, weeklyPoints, totalPoints, firstJoinedMillis, true);
    }

    public PlayerData(UUID uuid, String lastKnownName, long weeklyPoints, long totalPoints, long firstJoinedMillis, boolean sidebarEnabled) {
        this.uuid = Objects.requireNonNull(uuid, "uuid");
        this.lastKnownName = Objects.requireNonNull(lastKnownName, "lastKnownName");
        this.weeklyPoints = weeklyPoints;
        this.totalPoints = totalPoints;
        this.firstJoinedMillis = firstJoinedMillis;
        this.sidebarEnabled = sidebarEnabled;
    }

    public UUID uuid() {
        return uuid;
    }

    public String lastKnownName() {
        return lastKnownName;
    }

    public void setLastKnownName(String lastKnownName) {
        this.lastKnownName = Objects.requireNonNull(lastKnownName, "lastKnownName");
    }

    public long weeklyPoints() {
        return weeklyPoints;
    }

    public void setWeeklyPoints(long weeklyPoints) {
        this.weeklyPoints = weeklyPoints;
    }

    public void addWeeklyPoints(long delta) {
        this.weeklyPoints += delta;
    }

    public long totalPoints() {
        return totalPoints;
    }

    public void setTotalPoints(long totalPoints) {
        this.totalPoints = totalPoints;
    }

    public void addTotalPoints(long delta) {
        this.totalPoints += delta;
    }

    public long firstJoinedMillis() {
        return firstJoinedMillis;
    }

    public boolean isSidebarEnabled() {
        return sidebarEnabled;
    }

    public void setSidebarEnabled(boolean sidebarEnabled) {
        this.sidebarEnabled = sidebarEnabled;
    }

    public PlayerData copy() {
        return new PlayerData(uuid, lastKnownName, weeklyPoints, totalPoints, firstJoinedMillis, sidebarEnabled);
    }
}
