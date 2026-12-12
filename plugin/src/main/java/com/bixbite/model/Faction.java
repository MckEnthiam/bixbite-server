package com.bixbite.model;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Faction du serveur Bixbite. */
public final class Faction {

    private final String id;
    private String displayName;
    private String color;
    private String icon;
    private long bixbiteBalance;
    private long weeklyPoints;
    private long totalPoints;
    private final boolean isBaseFaction;
    private long createdAtMillis = System.currentTimeMillis();
    // Niveau de faction (phase 7). Absent des anciens JSON : Gson met 0, lu comme niveau 1 par level().
    private int level;
    // Emblème choisi (nom de com.bixbite.cosmetic.Emblem) ; null = défaut (config ou tiré de l'id), aussi la valeur Gson si absent
    private String emblem;
    // Point de téléportation /f home : "monde;x;y;z;yaw;pitch" ; null = aucun, aussi la valeur Gson si absent
    private String home;
    // Souhaits de relation envers d'autres factions (id -> ALLY | ENEMY) ; null = aucun, aussi la valeur Gson si absent
    private Map<String, String> relations;
    // Château (monde castle) : emplacement n° castleSlot ; null = pas encore construit, aussi la valeur Gson si absent
    private Integer castleSlot;
    // Bloc castle valide : jeton de l'objet en circulation ; null = aucun bloc (aussi absent du JSON)
    private Long castleToken;
    // Bloc castle posé : "monde;x;y;z" ; null = pas posé
    private String castleBlock;
    // Vrai si l'objet du bloc castle a été détruit (lave, disparition...) ; null = non
    private Boolean castleDestroyed;
    // Niveau du château (0 à 3) et XP de château gagnée en fin de semaine ; null = 0 (aussi absent du JSON)
    private Integer castleLevel;
    private Integer castleXp;
    // Numéro de la semaine où le cœur du château a été détruit ; null = jamais (aussi absent du JSON)
    private Integer raidedWeek;
    private final Map<UUID, FactionMember> members = new HashMap<>();

    public Faction(String id, String displayName, String color, String icon, boolean isBaseFaction) {
        this(id, displayName, color, icon, isBaseFaction, System.currentTimeMillis());
    }

    public Faction(String id, String displayName, String color, String icon, boolean isBaseFaction, long createdAtMillis) {
        this.id = Objects.requireNonNull(id, "id");
        this.displayName = Objects.requireNonNull(displayName, "displayName");
        this.color = Objects.requireNonNull(color, "color");
        this.icon = Objects.requireNonNull(icon, "icon");
        this.isBaseFaction = isBaseFaction;
        this.createdAtMillis = createdAtMillis > 0 ? createdAtMillis : System.currentTimeMillis();
        this.bixbiteBalance = 0L;
        this.weeklyPoints = 0L;
        this.totalPoints = 0L;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = Objects.requireNonNull(displayName, "displayName");
    }

    public String color() {
        return color;
    }

    public void setColor(String color) {
        this.color = Objects.requireNonNull(color, "color");
    }

    public String icon() {
        return icon;
    }

    public void setIcon(String icon) {
        this.icon = Objects.requireNonNull(icon, "icon");
    }

    public long bixbiteBalance() {
        return bixbiteBalance;
    }

    public void setBixbiteBalance(long bixbiteBalance) {
        this.bixbiteBalance = bixbiteBalance;
    }

    public void addBixbite(long delta) {
        this.bixbiteBalance += delta;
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

    public boolean isBaseFaction() {
        return isBaseFaction;
    }

    public Map<UUID, FactionMember> members() {
        return Collections.unmodifiableMap(members);
    }

    public FactionMember getMember(UUID playerId) {
        return members.get(playerId);
    }

    public void addOrUpdateMember(FactionMember member) {
        members.put(member.playerId(), member);
    }

    public FactionMember removeMember(UUID playerId) {
        return members.remove(playerId);
    }

    public int memberCount() {
        return members.size();
    }

    /** Calcule le nombre de membres actifs ayant atteint le minimum de points requis cette semaine. */
    public int activeMemberCount(long minPoints) {
        if (members.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (FactionMember m : members.values()) {
            if (m.weeklyContribution() >= minPoints) {
                count++;
            }
        }
        return count;
    }

    /** Niveau de la faction, 1 au minimum (0 dans un ancien fichier = niveau 1). */
    public int level() {
        return Math.max(1, level);
    }

    public void setLevel(int level) {
        this.level = Math.max(1, level);
    }

    public long createdAtMillis() {
        return createdAtMillis;
    }

    public void setCreatedAtMillis(long createdAtMillis) {
        this.createdAtMillis = createdAtMillis;
    }

    /** Résout la couleur Adventure (nom prédéfini ou code hexadécimal). */
    public TextColor parseColor() {
        NamedTextColor named = NamedTextColor.NAMES.value(color.toLowerCase());
        if (named != null) {
            return named;
        }
        TextColor hex = TextColor.fromHexString(color);
        return hex != null ? hex : NamedTextColor.WHITE;
    }

    /** Résout le Material de l'icône ou fournit une valeur de secours basique. */
    public Material parseIcon() {
        Material mat = Material.matchMaterial(icon);
        return mat != null ? mat : Material.WHITE_BANNER;
    }

    /** Crée une copie profonde pour les snapshots asynchrones. */
    public String emblem() {
        return emblem;
    }

    public void setEmblem(String emblem) {
        this.emblem = emblem;
    }

    /** Souhait de cette faction envers une autre : "ALLY", "ENEMY" ou null (neutre). */
    public synchronized String relationWish(String factionId) {
        return relations != null ? relations.get(factionId) : null;
    }

    public synchronized void setRelationWish(String factionId, String wish) {
        if (wish == null) {
            if (relations != null) {
                relations.remove(factionId);
            }
            return;
        }
        if (relations == null) {
            relations = new HashMap<>();
        }
        relations.put(factionId, wish);
    }

    public synchronized java.util.Set<String> relationTargets() {
        return relations != null ? java.util.Set.copyOf(relations.keySet()) : java.util.Set.of();
    }

    public String home() {
        return home;
    }

    public void setHome(String home) {
        this.home = home;
    }

    public Integer castleSlot() {
        return castleSlot;
    }

    public void setCastleSlot(Integer castleSlot) {
        this.castleSlot = castleSlot;
    }

    public Long castleToken() {
        return castleToken;
    }

    public void setCastleToken(Long castleToken) {
        this.castleToken = castleToken;
    }

    public String castleBlock() {
        return castleBlock;
    }

    public void setCastleBlock(String castleBlock) {
        this.castleBlock = castleBlock;
    }

    public boolean isCastleDestroyed() {
        return Boolean.TRUE.equals(castleDestroyed);
    }

    public void setCastleDestroyed(boolean destroyed) {
        this.castleDestroyed = destroyed ? Boolean.TRUE : null;
    }

    public int castleLevel() {
        return castleLevel != null ? castleLevel : 0;
    }

    public void setCastleLevel(int level) {
        this.castleLevel = level > 0 ? level : null;
    }

    public boolean raidedDuring(int week) {
        return raidedWeek != null && raidedWeek == week;
    }

    public void setRaidedWeek(int week) {
        this.raidedWeek = week;
    }

    public int castleXp() {
        return castleXp != null ? castleXp : 0;
    }

    public void setCastleXp(int xp) {
        this.castleXp = xp > 0 ? xp : null;
    }

    public Faction copy() {
        Faction copy = new Faction(id, displayName, color, icon, isBaseFaction, createdAtMillis);
        copy.setBixbiteBalance(bixbiteBalance);
        copy.setWeeklyPoints(weeklyPoints);
        copy.setTotalPoints(totalPoints);
        copy.level = level;
        copy.emblem = emblem;
        copy.home = home;
        copy.relations = relations != null ? new HashMap<>(relations) : null;
        copy.castleSlot = castleSlot;
        copy.castleToken = castleToken;
        copy.castleBlock = castleBlock;
        copy.castleDestroyed = castleDestroyed;
        copy.castleLevel = castleLevel;
        copy.castleXp = castleXp;
        copy.raidedWeek = raidedWeek;
        for (FactionMember member : members.values()) {
            copy.addOrUpdateMember(member.copy());
        }
        return copy;
    }
}
