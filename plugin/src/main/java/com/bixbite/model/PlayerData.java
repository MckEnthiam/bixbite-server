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
    private boolean bossbarHidden = false;
    private Boolean sidebarEnabled; // Permet à Gson de lire l'ancien nom de champ si présent
    // Titres (phase 7) : absents des anciens JSON, Gson laisse null, traité comme « aucun titre ».
    private java.util.List<String> titles;
    private String activeTitle;
    private String borderStyle; // null : style par défaut (borders.style), aussi la valeur Gson si absent
    private String skinName; // skin choisi par /skin ; null = aucun (aussi absent du JSON)
    private String skinValue;
    private String skinSignature;
    private String lobbyStash; // inventaire de survie (base64) mis de côté pendant le lobby ; null = rien
    private String survivalLocation;
    private String mount; // monture favorite (MountType) ; null = aucune (aussi absent du JSON)
    private Integer luckyWins;   // Lucky Island 1v1 ; null = 0 (aussi absent du JSON)
    private Integer luckyLosses; // "monde;x;y;z;yaw;pitch", dernière position en survie ; null = jamais allé (aussi absent du JSON)

    public PlayerData(UUID uuid, String lastKnownName, long firstJoinedMillis) {
        this(uuid, lastKnownName, 0L, 0L, firstJoinedMillis, false, false);
    }

    public PlayerData(UUID uuid, String lastKnownName, long weeklyPoints, long totalPoints, long firstJoinedMillis) {
        this(uuid, lastKnownName, weeklyPoints, totalPoints, firstJoinedMillis, false, false);
    }

    public PlayerData(UUID uuid, String lastKnownName, long weeklyPoints, long totalPoints, long firstJoinedMillis, boolean sidebarHidden) {
        this(uuid, lastKnownName, weeklyPoints, totalPoints, firstJoinedMillis, sidebarHidden, false);
    }

    public PlayerData(UUID uuid, String lastKnownName, long weeklyPoints, long totalPoints, long firstJoinedMillis, boolean sidebarHidden, boolean bossbarHidden) {
        this.uuid = Objects.requireNonNull(uuid, "uuid");
        this.lastKnownName = Objects.requireNonNull(lastKnownName, "lastKnownName");
        this.weeklyPoints = weeklyPoints;
        this.totalPoints = totalPoints;
        this.firstJoinedMillis = firstJoinedMillis;
        this.sidebarHidden = sidebarHidden;
        this.bossbarHidden = bossbarHidden;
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

    public boolean isBossbarHidden() {
        return bossbarHidden;
    }

    public void setBossbarHidden(boolean bossbarHidden) {
        this.bossbarHidden = bossbarHidden;
    }

    public boolean isBossbarVisible() {
        return !bossbarHidden;
    }

    public boolean hasTitle(String titleId) {
        return titles != null && titles.contains(titleId);
    }

    /** Ajoute un titre ; renvoie false s'il était déjà débloqué. */
    public synchronized boolean unlockTitle(String titleId) {
        if (titles == null) {
            titles = new java.util.ArrayList<>();
        }
        if (titles.contains(titleId)) {
            return false;
        }
        titles.add(titleId);
        return true;
    }

    public String activeTitle() {
        return activeTitle;
    }

    public void setActiveTitle(String activeTitle) {
        this.activeTitle = activeTitle;
    }

    public String skinName() {
        return skinName;
    }

    public String skinValue() {
        return skinValue;
    }

    public String skinSignature() {
        return skinSignature;
    }

    public void setSkin(String name, String value, String signature) {
        this.skinName = name;
        this.skinValue = value;
        this.skinSignature = signature;
    }

    public String mount() {
        return mount;
    }

    public void setMount(String mount) {
        this.mount = mount;
    }

    public String lobbyStash() {
        return lobbyStash;
    }

    public void setLobbyStash(String lobbyStash) {
        this.lobbyStash = lobbyStash;
    }

    public int luckyWins() {
        return luckyWins != null ? luckyWins : 0;
    }

    public int luckyLosses() {
        return luckyLosses != null ? luckyLosses : 0;
    }

    public void addLuckyResult(boolean won) {
        if (won) {
            luckyWins = luckyWins() + 1;
        } else {
            luckyLosses = luckyLosses() + 1;
        }
    }

    public String survivalLocation() {
        return survivalLocation;
    }

    public void setSurvivalLocation(String survivalLocation) {
        this.survivalLocation = survivalLocation;
    }

    public String borderStyle() {
        return borderStyle;
    }

    public void setBorderStyle(String borderStyle) {
        this.borderStyle = borderStyle;
    }

    public synchronized PlayerData copy() {
        PlayerData copy = new PlayerData(uuid, lastKnownName, weeklyPoints, totalPoints, firstJoinedMillis, sidebarHidden, bossbarHidden);
        copy.titles = titles != null ? new java.util.ArrayList<>(titles) : null;
        copy.activeTitle = activeTitle;
        copy.borderStyle = borderStyle;
        copy.survivalLocation = survivalLocation;
        copy.mount = mount;
        copy.luckyWins = luckyWins;
        copy.luckyLosses = luckyLosses;
        copy.skinName = skinName;
        copy.skinValue = skinValue;
        copy.skinSignature = skinSignature;
        copy.lobbyStash = lobbyStash;
        return copy;
    }
}
