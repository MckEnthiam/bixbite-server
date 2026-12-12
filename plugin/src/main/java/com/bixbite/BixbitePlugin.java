package com.bixbite;

import com.bixbite.command.BixbiteCommand;
import com.bixbite.manager.FactionManager;
import com.bixbite.menu.MenuListener;
import com.bixbite.storage.JsonStorage;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class BixbitePlugin extends JavaPlugin {

    private static BixbitePlugin instance;

    private JsonStorage jsonStorage;
    private FactionManager factionManager;
    private com.bixbite.manager.InvitationManager invitationManager;
    private com.bixbite.sidebar.SidebarManager sidebarManager;
    private com.bixbite.points.PointsManager pointsManager;
    private com.bixbite.listener.PointsListener pointsListener;
    private com.bixbite.economy.Currency currency;
    private com.bixbite.week.WeekManager weekManager;
    private BukkitTask autosaveTask;
    private com.bixbite.ranking.RankingService rankingService;
    private com.bixbite.storage.SaveScheduler saveScheduler;
    private com.bixbite.territory.ClaimManager claimManager;
    private com.bixbite.zone.ZoneManager zoneManager;
    private com.bixbite.progression.FactionLevels factionLevels;
    private com.bixbite.progression.FactionChestManager chestManager;
    private com.bixbite.bounty.BountyManager bountyManager;
    private com.bixbite.event.AirdropManager airdropManager;
    private com.bixbite.title.TitleManager titleManager;
    private com.bixbite.event.WorldBossManager worldBossManager;
    private com.bixbite.mission.MissionManager missionManager;
    private com.bixbite.cosmetic.ResourcePackService resourcePackService;
    private com.bixbite.cosmetic.TabListManager tabListManager;
    private com.bixbite.cosmetic.NameTagManager nameTagManager;
    private com.bixbite.cosmetic.ServerListService serverListService;
    private com.bixbite.teleport.TeleportManager teleportManager;
    private com.bixbite.lobby.LobbyWorld lobbyWorld;
    private com.bixbite.lobby.LobbyAmbience lobbyAmbience;
    private com.bixbite.skin.SkinService skinService;
    private com.bixbite.castle.CastleManager castleManager;
    private com.bixbite.lucky.LuckyMode luckyMode;
    private com.bixbite.progression.PlayerLevels playerLevels;
    private com.bixbite.mount.MountManager mountManager;
    private com.bixbite.spawn.SpawnPoint spawnPoint;
    private com.bixbite.auth.AuthManager authManager;
    private com.bixbite.relation.RelationService relationService;
    private com.bixbite.pvp.CombatTagManager combatTagManager;
    private com.bixbite.cosmetic.border.BorderRenderer borderRenderer;
    private com.bixbite.event.FlashEventManager flashEventManager;
    private static final int CONFIG_VERSION = 4;

    public static BixbitePlugin getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;

        // 1. Configuration
        saveDefaultConfig();
        int serverConfigVersion = getConfig().getInt("config-version", 0);
        if (serverConfigVersion < CONFIG_VERSION) {
            getLogger().warning("La configuration Bixbite est ancienne (version " + serverConfigVersion
                    + ", attendue " + CONFIG_VERSION + "). Certaines nouvelles clés peuvent manquer."
                    + " Sauvegardez une copie puis régénérez plugins/Bixbite/config.yml si nécessaire.");
        }

        // 2. Initialisation du stockage et des gestionnaires
        com.bixbite.storage.DataReset.applyIfPending(this);
        this.jsonStorage = new JsonStorage(this);
        this.factionManager = new FactionManager(getLogger());
        this.invitationManager = new com.bixbite.manager.InvitationManager();
        this.sidebarManager = new com.bixbite.sidebar.SidebarManager(this);
        this.currency = new com.bixbite.economy.Currency(this);
        this.weekManager = new com.bixbite.week.WeekManager(this);
        this.rankingService = new com.bixbite.ranking.RankingService(this);
        this.saveScheduler = new com.bixbite.storage.SaveScheduler(this);
        this.factionLevels = new com.bixbite.progression.FactionLevels(this);
        this.titleManager = new com.bixbite.title.TitleManager(this);

        // 3. Chargement des données existantes
        com.bixbite.storage.StorageSnapshot loadedSnapshot = jsonStorage.load();
        factionManager.loadFromSnapshot(loadedSnapshot);
        weekManager.loadState(loadedSnapshot.weekState());

        // 4. Initialisation des factions de base (Aurore, Noone) si absentes
        factionManager.initBaseFactions(getConfig().getConfigurationSection("base-factions"));

        // 4b. Territoire (après les factions : les chunks de factions disparues sont écartés)
        this.claimManager = new com.bixbite.territory.ClaimManager(this);
        this.claimManager.load();
        this.zoneManager = new com.bixbite.zone.ZoneManager(this);
        this.zoneManager.load();
        this.chestManager = new com.bixbite.progression.FactionChestManager(this);
        this.chestManager.load();
        this.bountyManager = new com.bixbite.bounty.BountyManager(this);
        this.bountyManager.load();
        this.missionManager = new com.bixbite.mission.MissionManager(this);
        this.missionManager.load();

        // Sauvegarde initiale synchrone pour garantir la création des fichiers JSON dès le premier run
        jsonStorage.saveSynchronously(factionManager.createSnapshot(weekManager.getState()));

        // 5. Tâche périodique de sauvegarde automatique
        long intervalMinutes = Math.max(1, getConfig().getLong("autosave-interval-minutes", 5));
        long intervalTicks = intervalMinutes * 60L * 20L;
        this.autosaveTask = getServer().getScheduler().runTaskTimer(this, () -> {
            getLogger().info("Sauvegarde automatique périodique des données Bixbite...");
            jsonStorage.saveAsynchronously(factionManager.createSnapshot(weekManager.getState()));
        }, intervalTicks, intervalTicks);

        // 6. Démarrage des gestionnaires (sauvegardes regroupées, sidebar, points, semaine)
        this.saveScheduler.start();
        this.sidebarManager.start();
        this.pointsManager = new com.bixbite.points.PointsManager(this);
        this.pointsManager.start();
        this.weekManager.start();
        this.zoneManager.start();
        this.airdropManager = new com.bixbite.event.AirdropManager(this);
        this.airdropManager.start();
        this.worldBossManager = new com.bixbite.event.WorldBossManager(this);
        this.worldBossManager.start();
        this.missionManager.start();
        this.flashEventManager = new com.bixbite.event.FlashEventManager(this);
        this.flashEventManager.start();
        this.tabListManager = new com.bixbite.cosmetic.TabListManager(this);
        this.tabListManager.start();
        this.nameTagManager = new com.bixbite.cosmetic.NameTagManager(this);
        this.nameTagManager.start();
        this.serverListService = new com.bixbite.cosmetic.ServerListService(this);
        this.serverListService.start();
        this.relationService = new com.bixbite.relation.RelationService(this);
        getServer().getPluginManager().registerEvents(new com.bixbite.pvp.FriendlyFireListener(this), this);
        this.combatTagManager = new com.bixbite.pvp.CombatTagManager(this);
        getServer().getPluginManager().registerEvents(combatTagManager, this);
        this.combatTagManager.start();
        com.bixbite.chat.PrivateMessageCommand privateMessages = new com.bixbite.chat.PrivateMessageCommand();
        for (String name : java.util.List.of("msg", "r")) {
            PluginCommand cmd = getCommand(name);
            if (cmd != null) {
                cmd.setExecutor(privateMessages);
                cmd.setTabCompleter(privateMessages);
            }
        }
        PluginCommand guideCmd = getCommand("guide");
        if (guideCmd != null) {
            guideCmd.setExecutor((sender, command, label, args) -> {
                if (sender instanceof org.bukkit.entity.Player p) {
                    p.openBook(com.bixbite.welcome.GuideBook.book());
                }
                return true;
            });
        }
        this.teleportManager = new com.bixbite.teleport.TeleportManager(this);
        this.lobbyWorld = new com.bixbite.lobby.LobbyWorld(this);
        this.lobbyWorld.load();
        getServer().getPluginManager().registerEvents(new com.bixbite.lobby.LobbyListener(this, lobbyWorld), this);
        this.lobbyAmbience = new com.bixbite.lobby.LobbyAmbience(this, lobbyWorld);
        this.lobbyAmbience.start();
        this.authManager = new com.bixbite.auth.AuthManager(this);
        this.authManager.load();
        getServer().getPluginManager().registerEvents(authManager, this);
        com.bixbite.auth.AuthCommand authCommand = new com.bixbite.auth.AuthCommand(authManager);
        for (String name : new String[]{"register", "login", "changepassword"}) {
            PluginCommand cmd = getCommand(name);
            if (cmd != null) {
                cmd.setExecutor(authCommand);
            }
        }
        this.spawnPoint = new com.bixbite.spawn.SpawnPoint(this);
        this.spawnPoint.load();
        this.castleManager = new com.bixbite.castle.CastleManager(this);
        this.castleManager.load();
        PluginCommand cblockCmd = getCommand("cblock");
        if (cblockCmd != null) {
            com.bixbite.castle.CastleCommand cblock = new com.bixbite.castle.CastleCommand(this, castleManager);
            cblockCmd.setExecutor(cblock);
            cblockCmd.setTabCompleter(cblock);
        }
        this.luckyMode = new com.bixbite.lucky.LuckyMode(this);
        this.luckyMode.load();
        getServer().getPluginManager().registerEvents(new com.bixbite.cosmetic.SfxListener(), this);
        this.playerLevels = new com.bixbite.progression.PlayerLevels(this);
        this.playerLevels.start();
        this.mountManager = new com.bixbite.mount.MountManager(this);
        this.mountManager.start();
        PluginCommand mountCmd = getCommand("monture");
        if (mountCmd != null) {
            com.bixbite.mount.MountCommand mount = new com.bixbite.mount.MountCommand(mountManager);
            mountCmd.setExecutor(mount);
            mountCmd.setTabCompleter(mount);
        }
        this.skinService = new com.bixbite.skin.SkinService(this);
        getServer().getPluginManager().registerEvents(skinService, this);
        PluginCommand skinCmd = getCommand("skin");
        if (skinCmd != null) {
            skinCmd.setExecutor((sender, command, label, args) -> {
                if (!(sender instanceof org.bukkit.entity.Player p)) {
                    sender.sendMessage("Commande réservée aux joueurs.");
                } else if (args.length == 0) {
                    p.sendMessage(net.kyori.adventure.text.Component.text("Usage : /skin <pseudo> | /skin reset", net.kyori.adventure.text.format.NamedTextColor.RED));
                } else if (args[0].equalsIgnoreCase("reset")) {
                    skinService.reset(p);
                } else {
                    skinService.change(p, args[0]);
                }
                return true;
            });
        }
        PluginCommand settingsCmd = getCommand("reglages");
        if (settingsCmd != null) {
            settingsCmd.setExecutor((sender, command, label, args) -> {
                if (sender instanceof org.bukkit.entity.Player p) {
                    new com.bixbite.menu.SettingsMenu(p).open(p);
                }
                return true;
            });
        }
        com.bixbite.teleport.TeleportCommand teleportCommand = new com.bixbite.teleport.TeleportCommand();
        for (String name : java.util.List.of("tpa", "tpahere", "tpaccept", "tpdeny", "spawn", "rtp", "hub")) {
            PluginCommand cmd = getCommand(name);
            if (cmd != null) {
                cmd.setExecutor(teleportCommand);
                cmd.setTabCompleter(teleportCommand);
            }
        }
        this.borderRenderer = new com.bixbite.cosmetic.border.BorderRenderer(this);
        this.borderRenderer.start();
        this.resourcePackService = new com.bixbite.cosmetic.ResourcePackService(this);
        this.resourcePackService.start();

        // 7. Événements et listeners
        this.pointsListener = new com.bixbite.listener.PointsListener(this);
        getServer().getPluginManager().registerEvents(new MenuListener(), this);
        getServer().getPluginManager().registerEvents(new com.bixbite.listener.PlayerConnectionListener(this), this);
        getServer().getPluginManager().registerEvents(new com.bixbite.listener.ChatListener(this), this);
        getServer().getPluginManager().registerEvents(this.pointsListener, this);
        getServer().getPluginManager().registerEvents(new com.bixbite.listener.CurrencyListener(this), this);
        getServer().getPluginManager().registerEvents(new com.bixbite.territory.TerritoryProtectionListener(this), this);
        getServer().getPluginManager().registerEvents(new com.bixbite.territory.TerritoryMoveListener(this), this);
        getServer().getPluginManager().registerEvents(this.chestManager, this);
        getServer().getPluginManager().registerEvents(this.bountyManager, this);
        getServer().getPluginManager().registerEvents(this.airdropManager, this);
        getServer().getPluginManager().registerEvents(this.worldBossManager, this);
        getServer().getPluginManager().registerEvents(new com.bixbite.mission.MissionListener(this), this);
        getServer().getPluginManager().registerEvents(this.resourcePackService, this);

        // 8. Commandes
        PluginCommand fCmd = getCommand("f");
        if (fCmd != null) {
            FactionCommand factionCommand = new FactionCommand();
            fCmd.setExecutor(factionCommand);
            fCmd.setTabCompleter(factionCommand);
        }

        PluginCommand bixbiteCmd = getCommand("bixbite");
        if (bixbiteCmd != null) {
            BixbiteCommand executor = new BixbiteCommand(factionManager, jsonStorage);
            bixbiteCmd.setExecutor(executor);
            bixbiteCmd.setTabCompleter(executor);
        }

        PluginCommand sidebarCmd = getCommand("sidebar");
        if (sidebarCmd != null) {
            sidebarCmd.setExecutor(new com.bixbite.command.SidebarCommand());
        }

        PluginCommand bossbarCmd = getCommand("bossbar");
        if (bossbarCmd != null) {
            bossbarCmd.setExecutor(new com.bixbite.command.BossbarCommand());
        }

        PluginCommand bountyCmd = getCommand("prime");
        if (bountyCmd != null) {
            com.bixbite.command.BountyCommand bountyCommand = new com.bixbite.command.BountyCommand();
            bountyCmd.setExecutor(bountyCommand);
            bountyCmd.setTabCompleter(bountyCommand);
        }

        PluginCommand marketCmd = getCommand("marche");
        if (marketCmd != null) {
            marketCmd.setExecutor((sender, command, label, args) -> {
                if (sender instanceof org.bukkit.entity.Player player) {
                    com.bixbite.model.Faction faction = factionManager.getFactionOf(player.getUniqueId());
                    if (faction != null) {
                        new com.bixbite.menu.MarketMenu(player, faction, null).open(player);
                    }
                } else {
                    sender.sendMessage("Commande réservée aux joueurs.");
                }
                return true;
            });
        }

        PluginCommand packCmd = getCommand("pack");
        if (packCmd != null) {
            packCmd.setExecutor((sender, command, label, args) -> {
                if (sender instanceof org.bukkit.entity.Player player) {
                    if (resourcePackService.isAvailable()) {
                        resourcePackService.offer(player);
                    } else {
                        player.sendMessage(net.kyori.adventure.text.Component.text("Aucun pack disponible.", net.kyori.adventure.text.format.NamedTextColor.GRAY));
                    }
                }
                return true;
            });
        }

        PluginCommand titlesCmd = getCommand("titres");
        if (titlesCmd != null) {
            titlesCmd.setExecutor((sender, command, label, args) -> {
                if (sender instanceof org.bukkit.entity.Player player) {
                    new com.bixbite.menu.TitlesMenu(player).open(player);
                } else {
                    sender.sendMessage("Commande réservée aux joueurs.");
                }
                return true;
            });
        }

        PluginCommand bordersCmd = getCommand("contours");
        if (bordersCmd != null) {
            bordersCmd.setExecutor((sender, command, label, args) -> {
                if (!(sender instanceof org.bukkit.entity.Player player)) {
                    sender.sendMessage("Commande réservée aux joueurs.");
                    return true;
                }
                if (borderRenderer == null || !borderRenderer.isEnabled()) {
                    player.sendMessage(net.kyori.adventure.text.Component.text("Les contours sont désactivés sur ce serveur.", net.kyori.adventure.text.format.NamedTextColor.GRAY));
                    return true;
                }
                com.bixbite.cosmetic.border.BorderStyle style = args.length >= 1 ? com.bixbite.cosmetic.border.BorderStyle.parse(args[0]) : null;
                if (style == null) {
                    new com.bixbite.menu.BordersMenu(player).open(player);
                } else {
                    borderRenderer.setStyle(player, style);
                    player.sendMessage(net.kyori.adventure.text.Component.text("Contours : " + style.label(), net.kyori.adventure.text.format.NamedTextColor.GREEN));
                }
                return true;
            });
            bordersCmd.setTabCompleter((sender, command, label, args) -> args.length == 1
                    ? java.util.Arrays.stream(com.bixbite.cosmetic.border.BorderStyle.values()).map(com.bixbite.cosmetic.border.BorderStyle::id)
                        .filter(id -> id.startsWith(args[0].toLowerCase(java.util.Locale.ROOT))).toList()
                    : java.util.List.of());
        }

        PluginCommand zonesCmd = getCommand("zones");
        if (zonesCmd != null) {
            zonesCmd.setExecutor(new com.bixbite.command.ZonesCommand());
        }

        PluginCommand topCmd = getCommand("top");
        if (topCmd != null) {
            com.bixbite.command.TopCommand executor = new com.bixbite.command.TopCommand();
            topCmd.setExecutor(executor);
            topCmd.setTabCompleter(executor);
        }

        getLogger().info("Bixbite est actif.");
    }

    @Override
    public void onDisable() {
        if (autosaveTask != null) {
            autosaveTask.cancel();
            autosaveTask = null;
        }
        if (saveScheduler != null) {
            saveScheduler.stop();
        }

        // L'état de la semaine est capturé AVANT de libérer le WeekManager : sinon la sauvegarde
        // finale écrivait une semaine neuve (semaine 1, 0 s écoulée) à chaque arrêt du serveur.
        com.bixbite.model.WeekState finalWeekState = weekManager != null ? weekManager.getState() : null;

        if (sidebarManager != null) {
            sidebarManager.stop();
            sidebarManager = null;
        }

        if (pointsManager != null) {
            pointsManager.stop();
            pointsManager = null;
        }

        if (weekManager != null) {
            weekManager.stop();
            weekManager = null;
        }

        if (claimManager != null) {
            claimManager.saveSync();
        }
        if (chestManager != null) {
            chestManager.closeAll();
            chestManager.saveSync();
        }
        if (bountyManager != null) {
            bountyManager.saveSync();
        }
        if (airdropManager != null) {
            airdropManager.stop();
        }
        if (worldBossManager != null) {
            worldBossManager.stop();
        }
        if (flashEventManager != null) {
            flashEventManager.stop();
        }
        if (tabListManager != null) {
            tabListManager.stop();
        }
        if (nameTagManager != null) {
            nameTagManager.stop();
        }
        if (combatTagManager != null) {
            combatTagManager.stop();
        }
        if (lobbyAmbience != null) {
            lobbyAmbience.stop();
        }
        if (luckyMode != null) {
            luckyMode.stop();
        }
        if (mountManager != null) {
            mountManager.stop();
        }
        if (playerLevels != null) {
            playerLevels.stop();
        }
        if (castleManager != null) {
            castleManager.stop();
        }
        if (spawnPoint != null) {
            spawnPoint.stop();
        }
        if (authManager != null) {
            authManager.saveSync();
        }
        if (serverListService != null) {
            serverListService.stop();
        }
        if (borderRenderer != null) {
            borderRenderer.stop();
        }
        if (resourcePackService != null) {
            resourcePackService.stop();
        }
        if (missionManager != null) {
            missionManager.stop();
            missionManager.saveSync();
        }
        if (zoneManager != null) {
            zoneManager.stop();
            zoneManager.saveSync();
        }

        // Sauvegarde finale synchrone obligatoire
        if (jsonStorage != null && factionManager != null) {
            getLogger().info("Sauvegarde finale des données Bixbite...");
            jsonStorage.saveSynchronously(finalWeekState != null
                    ? factionManager.createSnapshot(finalWeekState)
                    : factionManager.createSnapshot());
        }

        getLogger().info("Bixbite est arrêté.");
    }

    /** Met à jour l'affichage d'un joueur dans la liste (tab). */
    public void updatePlayerTabList(org.bukkit.entity.Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        com.bixbite.model.Faction f = factionManager.getFactionOf(player.getUniqueId());
        if (f != null) {
            player.playerListName(net.kyori.adventure.text.Component.text("[" + f.displayName() + "] ", f.parseColor())
                    .append(net.kyori.adventure.text.Component.text(player.getName(), net.kyori.adventure.text.format.NamedTextColor.WHITE)));
        } else {
            player.playerListName(net.kyori.adventure.text.Component.text(player.getName(), net.kyori.adventure.text.format.NamedTextColor.WHITE));
        }
    }

    /** Met à jour immédiatement le tag Tab et la Sidebar d'un joueur suite à un changement de faction/rôle. */
    public void onPlayerFactionChanged(org.bukkit.entity.Player player) {
        updatePlayerTabList(player);
        // Un joueur qui change de faction ne garde pas ouvert le coffre de son ancienne faction
        if (player.getOpenInventory().getTopInventory().getHolder() instanceof com.bixbite.progression.FactionChestHolder chest) {
            com.bixbite.model.Faction current = factionManager.getFactionOf(player.getUniqueId());
            if (current == null || !current.id().equals(chest.factionId())) {
                player.closeInventory();
            }
        }
        if (sidebarManager != null) {
            sidebarManager.update(player);
        }
    }

    public JsonStorage getJsonStorage() {
        return jsonStorage;
    }

    public FactionManager getFactionManager() {
        return factionManager;
    }

    public com.bixbite.manager.InvitationManager getInvitationManager() {
        return invitationManager;
    }

    public com.bixbite.sidebar.SidebarManager getSidebarManager() {
        return sidebarManager;
    }

    public com.bixbite.points.PointsManager getPointsManager() {
        return pointsManager;
    }

    public com.bixbite.listener.PointsListener getPointsListener() {
        return pointsListener;
    }

    public com.bixbite.economy.Currency getCurrency() {
        return currency;
    }

    public com.bixbite.week.WeekManager getWeekManager() {
        return weekManager;
    }

    public com.bixbite.ranking.RankingService getRankingService() {
        return rankingService;
    }

    public com.bixbite.storage.SaveScheduler getSaveScheduler() {
        return saveScheduler;
    }

    public com.bixbite.territory.ClaimManager getClaimManager() {
        return claimManager;
    }

    public com.bixbite.zone.ZoneManager getZoneManager() {
        return zoneManager;
    }

    public com.bixbite.progression.FactionLevels getFactionLevels() {
        return factionLevels;
    }

    public com.bixbite.progression.FactionChestManager getChestManager() {
        return chestManager;
    }

    public com.bixbite.bounty.BountyManager getBountyManager() {
        return bountyManager;
    }

    public com.bixbite.event.AirdropManager getAirdropManager() {
        return airdropManager;
    }

    public com.bixbite.title.TitleManager getTitleManager() {
        return titleManager;
    }

    public com.bixbite.event.WorldBossManager getWorldBossManager() {
        return worldBossManager;
    }

    public com.bixbite.mission.MissionManager getMissionManager() {
        return missionManager;
    }

    public com.bixbite.cosmetic.border.BorderRenderer getBorderRenderer() {
        return borderRenderer;
    }

    public com.bixbite.relation.RelationService getRelationService() {
        return relationService;
    }

    public com.bixbite.pvp.CombatTagManager getCombatTagManager() {
        return combatTagManager;
    }

    public com.bixbite.auth.AuthManager getAuthManager() {
        return authManager;
    }

    public com.bixbite.spawn.SpawnPoint getSpawnPoint() {
        return spawnPoint;
    }

    public com.bixbite.castle.CastleManager getCastleManager() {
        return castleManager;
    }

    public com.bixbite.progression.PlayerLevels getPlayerLevels() {
        return playerLevels;
    }

    public com.bixbite.skin.SkinService getSkinService() {
        return skinService;
    }

    public com.bixbite.lobby.LobbyWorld getLobbyWorld() {
        return lobbyWorld;
    }

    public com.bixbite.teleport.TeleportManager getTeleportManager() {
        return teleportManager;
    }

    public com.bixbite.cosmetic.ResourcePackService getResourcePackService() {
        return resourcePackService;
    }

    public com.bixbite.event.FlashEventManager getFlashEventManager() {
        return flashEventManager;
    }
}
