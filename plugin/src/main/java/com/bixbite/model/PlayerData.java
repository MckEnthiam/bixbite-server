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
    private boolean sidebarHidden = false;
    private Boolean sidebarEnabled; // Permet à Gson de lire l'ancien nom de champ si présent

    public PlayerData(UUID uuid, String lastKnownName, long firstJoinedMillis) {
        this(uuid, lastKnownName, 0L, 0L, firstJoinedMillis, false);
    }

    public PlayerData(UUID uuid, String lastKnownName, long weeklyPoints, long totalPoints, long firstJoinedMillis) {
        this(uuid, lastKnownName, weeklyPoints, totalPoints, firstJoinedMillis, false);
    }

    public PlayerData(UUID uuid, String lastKnownName, long weeklyPoints, long totalPoints, long firstJoinedMillis, boolean sidebarHidden) {
        this.uuid = Objects.requireNonNull(uuid, "uuid");
        this.lastKnownName = Objects.requireNonNull(lastKnownName, "lastKnownName");
        this.weeklyPoints = weeklyPoints;
        this.totalPoints = totalPoints;
        this.firstJoinedMillis = firstJoinedMillis;
        this.sidebarHidden = sidebarHidden;
    }

    /** Migre l'ancien champ sidebarEnabled vers sidebarHidden si présent dans le JSON. */
    public void migrateLegacyFields() {
        if (sidebarEnabled != null) {
            this.sidebarHidden = !sidebarEnabled;
            this.sidebarEnabled = null;
        }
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

    public boolean isSidebarHidden() {
        return sidebarHidden;
    }

    public void setSidebarHidden(boolean sidebarHidden) {
        this.sidebarHidden = sidebarHidden;
    }

    public boolean isSidebarVisible() {
        return !sidebarHidden;
    }

    public PlayerData copy() {
        return new PlayerData(uuid, lastKnownName, weeklyPoints, totalPoints, firstJoinedMillis, sidebarHidden);
    }
}
