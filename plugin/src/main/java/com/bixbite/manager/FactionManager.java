package com.bixbite.manager;

import com.bixbite.model.Faction;
import com.bixbite.model.FactionMember;
import com.bixbite.model.PlayerData;
import com.bixbite.model.Role;
import com.bixbite.model.WeekRecord;
import com.bixbite.storage.StorageSnapshot;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/** Gestionnaire en mémoire des factions, joueurs et de l'historique Bixbite. */
public final class FactionManager {

    private final Logger logger;
    private final Map<String, Faction> factions = new ConcurrentHashMap<>();
    private final Map<UUID, PlayerData> players = new ConcurrentHashMap<>();
    private final List<WeekRecord> history = Collections.synchronizedList(new ArrayList<>());
    private final List<String> baseFactionOrder = Collections.synchronizedList(new ArrayList<>());

    // Index inversé dérivé en mémoire : UUID -> factionId
    private final Map<UUID, String> playerFactionIndex = new ConcurrentHashMap<>();

    // Abonnés prévenus quand une faction disparaît (territoire, coffre...) pour purger leurs données
    private final List<java.util.function.Consumer<String>> removalListeners = new java.util.concurrent.CopyOnWriteArrayList<>();
    private final List<java.util.function.Consumer<Faction>> creationListeners = new java.util.concurrent.CopyOnWriteArrayList<>();

    public FactionManager(Logger logger) {
        this.logger = logger;
    }

    /** Charge un snapshot en mémoire et reconstruit l'index inversé. */
    public void loadFromSnapshot(StorageSnapshot snapshot) {
        factions.clear();
        players.clear();
        history.clear();
        playerFactionIndex.clear();

        for (Map.Entry<String, Faction> entry : snapshot.factions().entrySet()) {
            Faction faction = entry.getValue();
            factions.put(entry.getKey().toLowerCase(Locale.ROOT), faction);
            for (UUID memberId : faction.members().keySet()) {
                playerFactionIndex.put(memberId, faction.id());
            }
        }

        players.putAll(snapshot.players());
        history.addAll(snapshot.history());

        logger.info("Données Bixbite chargées : " + factions.size() + " faction(s), "
                + players.size() + " joueur(s), " + history.size() + " semaine(s) d'historique.");
    }

    /** Initialise les factions de base définies dans la configuration si elles n'existent pas encore. */
    public synchronized void initBaseFactions(ConfigurationSection baseFactionsSection) {
        if (baseFactionsSection == null) {
            return;
        }

        baseFactionOrder.clear();
        for (String key : baseFactionsSection.getKeys(false)) {
            String lowerKey = key.toLowerCase(Locale.ROOT);
            baseFactionOrder.add(lowerKey);

            if (factions.containsKey(lowerKey)) {
                continue; // Déjà présente, pas de duplication
            }

            ConfigurationSection fSec = baseFactionsSection.getConfigurationSection(key);
            if (fSec == null) {
                continue;
            }

            String displayName = fSec.getString("display-name", key);
            String color = fSec.getString("color", "WHITE");
            String icon = fSec.getString("icon", "WHITE_BANNER");

            Faction baseFaction = new Faction(lowerKey, displayName, color, icon, true);
            factions.put(lowerKey, baseFaction);
            logger.info("Faction de base créée : " + displayName + " (" + lowerKey + ", couleur=" + color + ")");
        }
    }

    /** Récupère une faction par son identifiant unique. */
    public Faction getFaction(String id) {
        if (id == null) return null;
        return factions.get(id.toLowerCase(Locale.ROOT));
    }

    /** Récupère une faction par son nom d'affichage (insensible à la casse). */
    public Optional<Faction> getFactionByName(String name) {
        if (name == null) return Optional.empty();
        return factions.values().stream()
                .filter(f -> f.displayName().equalsIgnoreCase(name))
                .findFirst();
    }

    /** Récupère la faction à laquelle appartient un joueur, ou null. */
    public Faction getFactionOf(UUID playerId) {
        if (playerId == null) return null;
        String factionId = playerFactionIndex.get(playerId);
        return factionId != null ? factions.get(factionId) : null;
    }

    /** Récupère le rôle d'un joueur dans sa faction, ou null s'il n'en a pas. */
    public Role getRoleOf(UUID playerId) {
        Faction faction = getFactionOf(playerId);
        if (faction == null) return null;
        FactionMember member = faction.getMember(playerId);
        return member != null ? member.role() : null;
    }

    /**
     * Point d'entrée UNIQUE pour modifier l'appartenance d'un joueur à une faction.
     * Si factionId est null, le joueur quitte sa faction actuelle.
     */
    public synchronized boolean setPlayerMembership(UUID playerId, String targetFactionId, Role role) {
        Objects.requireNonNull(playerId, "playerId");

        // 1. Quitter l'ancienne faction si nécessaire
        String currentFactionId = playerFactionIndex.get(playerId);
        if (currentFactionId != null) {
            Faction currentFaction = factions.get(currentFactionId);
            if (currentFaction != null) {
                FactionMember removed = currentFaction.removeMember(playerId);
                playerFactionIndex.remove(playerId);

                if (removed != null && removed.role() == Role.LEADER) {
                    // Succession automatique : le membre le plus ancien devient chef
                    promoteOldestMemberToLeader(currentFaction);
                }

                // Si la faction se vide et n'est pas une faction de base, elle est supprimée
                if (currentFaction.memberCount() == 0 && !currentFaction.isBaseFaction()) {
                    factions.remove(currentFaction.id().toLowerCase(Locale.ROOT));
                    logger.info("Faction supprimée (0 membre) : " + currentFaction.displayName());
                    notifyRemoval(currentFaction.id());
                }
            } else {
                playerFactionIndex.remove(playerId);
            }
        }

        // Si la cible est null, il s'agissait simplement de quitter
        if (targetFactionId == null) {
            invalidateRanking();
            return true;
        }

        // 2. Rejoindre la nouvelle faction
        Faction target = getFaction(targetFactionId);
        if (target == null) {
            return false;
        }

        Role actualRole = role != null ? role : Role.MEMBER;
        FactionMember newMember = new FactionMember(playerId, actualRole, System.currentTimeMillis());
        target.addOrUpdateMember(newMember);
        playerFactionIndex.put(playerId, target.id());
        invalidateRanking();
        return true;
    }

    /** Modifie le rôle d'un membre. Si promu LEADER, l'ancien chef est rétrogradé OFFICIER. */
    public synchronized boolean setPlayerRole(UUID playerId, Role newRole) {
        Faction faction = getFactionOf(playerId);
        if (faction == null) return false;

        FactionMember member = faction.getMember(playerId);
        if (member == null) return false;

        if (newRole == Role.LEADER) {
            for (FactionMember other : faction.members().values()) {
                if (other.role() == Role.LEADER && !other.playerId().equals(playerId)) {
                    other.setRole(Role.OFFICER);
                }
            }
        }

        member.setRole(newRole);
        return true;
    }

    /** Crée une nouvelle faction avec le créateur en tant que chef. */
    public synchronized Faction createFaction(String id, String displayName, String color, String icon, UUID creatorId) {
        String lowerId = id.toLowerCase(Locale.ROOT);
        if (factions.containsKey(lowerId)) {
            return null;
        }

        Faction faction = new Faction(lowerId, displayName, color, icon, false);
        factions.put(lowerId, faction);

        if (creatorId != null) {
            setPlayerMembership(creatorId, lowerId, Role.LEADER);
        }

        logger.info("Nouvelle faction créée : " + displayName + " par " + creatorId);
        for (java.util.function.Consumer<Faction> listener : creationListeners) {
            try {
                listener.accept(faction);
            } catch (RuntimeException e) {
                logger.log(java.util.logging.Level.WARNING, "Erreur après la création de la faction " + lowerId, e);
            }
        }
        return faction;
    }

    /** Dissout une faction (impossible pour les factions de base). */
    public synchronized boolean disbandFaction(String factionId) {
        Faction faction = getFaction(factionId);
        if (faction == null || faction.isBaseFaction()) {
            return false;
        }

        for (UUID memberId : faction.members().keySet()) {
            playerFactionIndex.remove(memberId);
        }
        factions.remove(faction.id().toLowerCase(Locale.ROOT));
        logger.info("Faction dissoute manuellement : " + faction.displayName());
        notifyRemoval(faction.id());
        return true;
    }

    /** Récupère ou crée la fiche d'un joueur. */
    public synchronized PlayerData getOrCreatePlayerData(UUID uuid, String name) {
        return players.computeIfAbsent(uuid, id -> new PlayerData(id, name, System.currentTimeMillis()));
    }

    /** Récupère la fiche d'un joueur (si existante). */
    public PlayerData getPlayerData(UUID uuid) {
        return players.get(uuid);
    }

    /**
     * Ajoute des points à un joueur ET à sa faction (semaine en cours + cumul).
     */
    public synchronized void addPoints(UUID playerId, long points) {
        PlayerData data = players.get(playerId);
        if (data != null) {
            data.addWeeklyPoints(points);
            data.addTotalPoints(points);
        }

        Faction faction = getFactionOf(playerId);
        if (faction != null) {
            faction.addWeeklyPoints(points);
            faction.addTotalPoints(points);
        }
    }

    /** Sélectionne la faction de base la moins peuplée (égalité : ordre de config.yml). */
    public synchronized Faction getLeastPopulatedBaseFaction() {
        return baseFactionOrder.stream()
                .map(factions::get)
                .filter(Objects::nonNull)
                .min(Comparator.comparingInt(Faction::memberCount))
                .orElse(null);
    }

    public Map<String, Faction> allFactions() {
        return Collections.unmodifiableMap(factions);
    }

    public Map<UUID, PlayerData> allPlayers() {
        return Collections.unmodifiableMap(players);
    }

    public List<WeekRecord> history() {
        return history;
    }

    public synchronized void addWeekRecord(WeekRecord record) {
        if (record != null) {
            history.add(record);
        }
    }

    /** Crée un snapshot complet immuable prêt pour l'écriture disque. */
    public synchronized StorageSnapshot createSnapshot() {
        com.bixbite.model.WeekState ws = null;
        if (com.bixbite.BixbitePlugin.getInstance() != null && com.bixbite.BixbitePlugin.getInstance().getWeekManager() != null) {
            ws = com.bixbite.BixbitePlugin.getInstance().getWeekManager().getState();
        }
        return new StorageSnapshot(factions, players, history, ws);
    }

    public synchronized StorageSnapshot createSnapshot(com.bixbite.model.WeekState weekState) {
        return new StorageSnapshot(factions, players, history, weekState);
    }

    /** Abonne un module aux créations de faction (appelé sur le thread de la création, le thread principal). */
    public void addCreationListener(java.util.function.Consumer<Faction> listener) {
        creationListeners.add(Objects.requireNonNull(listener, "listener"));
    }

    /** Abonne un module aux suppressions de faction (reçoit l'identifiant de la faction supprimée). */
    public void addRemovalListener(java.util.function.Consumer<String> listener) {
        removalListeners.add(Objects.requireNonNull(listener, "listener"));
    }

    private void notifyRemoval(String factionId) {
        for (java.util.function.Consumer<String> listener : removalListeners) {
            try {
                listener.accept(factionId);
            } catch (RuntimeException e) {
                logger.log(java.util.logging.Level.WARNING, "Erreur lors de la purge des données de la faction " + factionId, e);
            }
        }
    }

    private void promoteOldestMemberToLeader(Faction faction) {
        faction.members().values().stream()
                .min(Comparator.comparingLong(FactionMember::joinedAtMillis))
                .ifPresent(oldest -> {
                    oldest.setRole(Role.LEADER);
                    logger.info("Succession dans " + faction.displayName() + " : "
                            + oldest.playerId() + " est promu Chef.");
                });
    }

    private void invalidateRanking() {
        com.bixbite.BixbitePlugin plugin = com.bixbite.BixbitePlugin.getInstance();
        if (plugin != null && plugin.getRankingService() != null) {
            plugin.getRankingService().invalidate();
        }
    }
}
