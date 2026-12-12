package com.bixbite.command;

import com.bixbite.manager.FactionManager;
import com.bixbite.model.Faction;
import com.bixbite.model.FactionMember;
import com.bixbite.model.PlayerData;
import com.bixbite.storage.JsonStorage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Commande d'administration réservée aux opérateurs (/bixbite dump, /bixbite save). */
public final class BixbiteCommand implements CommandExecutor, TabCompleter {

    private final FactionManager factionManager;
    private final JsonStorage jsonStorage;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRENCH);

    public BixbiteCommand(FactionManager factionManager, JsonStorage jsonStorage) {
        this.factionManager = factionManager;
        this.jsonStorage = jsonStorage;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("bixbite.admin")) {
            sender.sendMessage(Component.text("Vous n'avez pas la permission d'utiliser cette commande.", NamedTextColor.RED));
            return true;
        }

        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelp(sender);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "dump" -> handleDump(sender);
            case "save" -> handleSave(sender);
            case "join" -> handleJoin(sender, args);
            case "leave" -> handleLeave(sender, args);
            case "reload" -> handleReload(sender);
            case "points" -> handlePoints(sender, args);
            case "week" -> handleWeek(sender, args);
            case "treasury" -> handleTreasury(sender, args);
            case "territory" -> handleTerritory(sender, args);
            case "reset" -> {
                if (args.length < 2 || !args[1].equalsIgnoreCase("confirm")) {
                    sender.sendMessage(Component.text("Remet à zéro factions, joueurs, argent, points, territoires, coffres, zones, primes, missions et historique."
                            + " Les comptes de connexion et la config sont conservés. Confirmez : /bixbite reset confirm", NamedTextColor.RED));
                } else {
                    try {
                        com.bixbite.storage.DataReset.schedule(com.bixbite.BixbitePlugin.getInstance());
                        sender.sendMessage(Component.text("Remise à zéro programmée : tapez stop puis relancez le serveur."
                                + " Les anciennes données seront rangées dans plugins/Bixbite/backup-<date>/.", NamedTextColor.GOLD));
                    } catch (java.io.IOException e) {
                        sender.sendMessage(Component.text("Impossible de programmer la remise à zéro : " + e.getMessage(), NamedTextColor.RED));
                    }
                }
            }
            case "unregister" -> {
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Usage : /bixbite unregister <pseudo>", NamedTextColor.RED));
                } else if (com.bixbite.BixbitePlugin.getInstance().getAuthManager().unregister(args[1])) {
                    sender.sendMessage(Component.text("Compte de " + args[1] + " supprimé : il devra refaire /register.", NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Component.text("Aucun compte pour " + args[1] + ".", NamedTextColor.RED));
                }
            }
            case "spawn" -> {
                com.bixbite.BixbitePlugin.getInstance().getSpawnPoint().rebuild();
                sender.sendMessage(Component.text("Spawn survie reconstruit.", NamedTextColor.GREEN));
            }
            case "castlemap" -> {
                if (sender instanceof org.bukkit.entity.Player p) {
                    p.getInventory().addItem(com.bixbite.BixbitePlugin.getInstance().getCastleManager().map().create());
                    sender.sendMessage(Component.text("Carte des châteaux donnée.", NamedTextColor.GREEN));
                }
            }
            case "castle" -> {
                com.bixbite.model.Faction target = args.length >= 2
                        ? com.bixbite.BixbitePlugin.getInstance().getFactionManager().getFaction(args[1]) : null;
                if (target == null) {
                    sender.sendMessage(Component.text("Usage : /bixbite castle <idFaction>", NamedTextColor.RED));
                } else {
                    com.bixbite.BixbitePlugin.getInstance().getCastleManager().build(target);
                    sender.sendMessage(Component.text("Château de " + target.displayName() + " reconstruit.", NamedTextColor.GREEN));
                }
            }
            case "playerlevel" -> {
                com.bixbite.progression.PlayerLevels levels = com.bixbite.BixbitePlugin.getInstance().getPlayerLevels();
                int level = -1;
                if (args.length >= 3) {
                    try {
                        level = Integer.parseInt(args[2]);
                    } catch (NumberFormatException ignored) {
                        // usage ci-dessous
                    }
                }
                if (args.length < 3 || level < 1 || level > com.bixbite.progression.PlayerLevels.MAX) {
                    sender.sendMessage(Component.text("Usage : /bixbite playerlevel <joueur> <niveau 1-"
                            + com.bixbite.progression.PlayerLevels.MAX + ">", NamedTextColor.RED));
                } else {
                    OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
                    PlayerData pd = factionManager.getOrCreatePlayerData(target.getUniqueId(), args[1]);
                    // le niveau découle des points cumulés : on les fixe au seuil du niveau voulu
                    pd.setTotalPoints(levels.pointsFor(level));
                    com.bixbite.BixbitePlugin.getInstance().getSaveScheduler().markDirty();
                    sender.sendMessage(Component.text(args[1] + " : niveau " + level + " (" + pd.totalPoints() + " points cumulés).", NamedTextColor.GREEN));
                }
            }
            case "castlelevel" -> {
                com.bixbite.model.Faction target = args.length >= 2
                        ? com.bixbite.BixbitePlugin.getInstance().getFactionManager().getFaction(args[1]) : null;
                int max = com.bixbite.castle.CastleManager.maxLevel();
                if (target == null) {
                    sender.sendMessage(Component.text("Usage : /bixbite castlelevel <idFaction> [niveau 0-" + max + "]", NamedTextColor.RED));
                } else {
                    int level = target.castleLevel() + 1;
                    if (args.length >= 3) {
                        try {
                            level = Integer.parseInt(args[2]);
                        } catch (NumberFormatException e) {
                            level = -1;
                        }
                    }
                    if (level < 0 || level > max) {
                        sender.sendMessage(Component.text("Niveau de château entre 0 et " + max + ".", NamedTextColor.RED));
                    } else {
                        target.setCastleXp(0);
                        com.bixbite.BixbitePlugin.getInstance().getCastleManager().setLevel(target, level);
                        sender.sendMessage(Component.text("Château de " + target.displayName() + " : niveau " + target.castleLevel() + ".", NamedTextColor.GREEN));
                    }
                }
            }
            case "lobby" -> {
                com.bixbite.BixbitePlugin.getInstance().getLobbyWorld().rebuild();
                sender.sendMessage(Component.text("Lobby reconstruit.", NamedTextColor.GREEN));
            }
            case "zone" -> handleZone(sender, args);
            case "level" -> handleLevel(sender, args);
            case "bounty" -> handleBounty(sender, args);
            case "boss" -> {
                com.bixbite.event.WorldBossManager boss = com.bixbite.BixbitePlugin.getInstance().getWorldBossManager();
                if (args.length >= 2 && args[1].equalsIgnoreCase("kill")) {
                    boss.removeBoss();
                    sender.sendMessage(Component.text("Boss mondial retiré.", NamedTextColor.GREEN));
                } else {
                    org.bukkit.Location at = boss.spawn();
                    sender.sendMessage(at != null
                            ? Component.text("Boss mondial en " + at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ() + ".", NamedTextColor.GREEN)
                            : Component.text("Aucun emplacement valide trouvé (voir la console).", NamedTextColor.RED));
                }
            }
            case "event" -> {
                com.bixbite.event.FlashEventManager flash = com.bixbite.BixbitePlugin.getInstance().getFlashEventManager();
                com.bixbite.event.FlashEventManager.Kind kind = args.length >= 2 ? com.bixbite.event.FlashEventManager.parse(args[1]) : null;
                if (args.length >= 2 && kind == null) {
                    sender.sendMessage(Component.text("Usage : /bixbite event [mine|chasse|sang]", NamedTextColor.RED));
                } else {
                    sender.sendMessage(Component.text("Événement lancé : " + flash.startEvent(kind).label(), NamedTextColor.GREEN));
                }
            }
            case "airdrop" -> {
                org.bukkit.Location drop = com.bixbite.BixbitePlugin.getInstance().getAirdropManager().spawnDrop();
                sender.sendMessage(drop != null
                        ? Component.text("Largage lancé en " + drop.getBlockX() + " " + drop.getBlockY() + " " + drop.getBlockZ() + ".", NamedTextColor.GREEN)
                        : Component.text("Aucun emplacement valide trouvé (voir la console).", NamedTextColor.RED));
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(Component.text("--- Commandes Admin Bixbite ---", NamedTextColor.DARK_RED));
        sender.sendMessage(Component.text("/bixbite dump", NamedTextColor.RED)
                .append(Component.text(" : Affiche l'état en mémoire des factions et membres", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite save", NamedTextColor.RED)
                .append(Component.text(" : Force la sauvegarde immédiate sur disque", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite reload", NamedTextColor.RED)
                .append(Component.text(" : Recharge la configuration, les barèmes et la semaine", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite points add|remove|set|get ...", NamedTextColor.RED)
                .append(Component.text(" : Gestion des points de joueur", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite points value <MATERIAL>", NamedTextColor.RED)
                .append(Component.text(" : Affiche la valeur et l'origine d'un bloc", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite week info|end|set <secondes>", NamedTextColor.RED)
                .append(Component.text(" : Gestion du cycle hebdomadaire", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite treasury add|remove|set <faction> <montant>", NamedTextColor.RED)
                .append(Component.text(" : Gestion du trésor d'une faction", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite territory info|claim|unclaim|clear <faction>", NamedTextColor.RED)
                .append(Component.text(" : Territoire (chunk actuel ou faction entière)", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite castle <idFaction>", NamedTextColor.RED)
                .append(Component.text(" : Reconstruit le château d'une faction", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite playerlevel <joueur> <niveau>", NamedTextColor.RED)
                .append(Component.text(" : Fixe le niveau individuel (points cumulés)", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite castlelevel <idFaction> [niveau]", NamedTextColor.RED)
                .append(Component.text(" : Monte (ou fixe) le niveau du château d'une faction", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite reset confirm", NamedTextColor.RED)
                .append(Component.text(" : Remise à zéro des données au prochain démarrage", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite unregister <pseudo>", NamedTextColor.RED)
                .append(Component.text(" : Supprime le mot de passe d'un joueur", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite spawn", NamedTextColor.RED)
                .append(Component.text(" : Reconstruit le kiosque du spawn survie", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite castlemap", NamedTextColor.RED)
                .append(Component.text(" : Se donner une carte des châteaux", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite lobby", NamedTextColor.RED)
                .append(Component.text(" : Reconstruit l'île du lobby", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite zone create <nom> <rayon> | delete|reset <nom> | list", NamedTextColor.RED)
                .append(Component.text(" : Zones à capturer (centrées sur vous)", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite event [mine|chasse|sang]", NamedTextColor.RED)
                .append(Component.text(" : Lance un événement éclair", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite boss [kill]", NamedTextColor.RED)
                .append(Component.text(" : Fait apparaître ou retire le boss mondial", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite airdrop", NamedTextColor.RED)
                .append(Component.text(" : Lance un largage immédiatement", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite bounty clear <joueur>", NamedTextColor.RED)
                .append(Component.text(" : Retire la prime d'un joueur", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite level set <faction> <niveau>", NamedTextColor.RED)
                .append(Component.text(" : Force le niveau d'une faction", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite join <joueur> <faction>", NamedTextColor.RED)
                .append(Component.text(" : Force un joueur à rejoindre une faction", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bixbite leave <joueur>", NamedTextColor.RED)
                .append(Component.text(" : Force un joueur à quitter sa faction (réaffecté en base)", NamedTextColor.GRAY)));
    }

    private void handleReload(CommandSender sender) {
        com.bixbite.BixbitePlugin plugin = com.bixbite.BixbitePlugin.getInstance();
        plugin.reloadConfig();
        if (plugin.getPointsManager() != null && plugin.getPointsManager().getBlockPointsConfig() != null) {
            plugin.getPointsManager().getBlockPointsConfig().reload();
        }
        if (plugin.getWeekManager() != null) {
            plugin.getWeekManager().start();
        }
        plugin.getSidebarManager().start(); // valide le layout et reconstruit les sidebars en ligne
        if (plugin.getAirdropManager() != null) {
            plugin.getAirdropManager().start(); // nouvel intervalle de largage
        }
        if (plugin.getSaveScheduler() != null) {
            plugin.getSaveScheduler().start();
        }
        if (plugin.getResourcePackService() != null) {
            plugin.getResourcePackService().start(); // nouvelle URL de pack, hash recalculé
        }
        if (plugin.getBorderRenderer() != null) {
            plugin.getBorderRenderer().start(); // borders.style relu
        }
        sender.sendMessage(Component.text("Configuration, cycle hebdomadaire, barèmes et sidebars rechargés avec succès.", NamedTextColor.GREEN));
    }

    private void handleDump(CommandSender sender) {
        com.bixbite.BixbitePlugin plugin = com.bixbite.BixbitePlugin.getInstance();
        sender.sendMessage(Component.text("=== Bixbite Dump ===", NamedTextColor.DARK_RED));

        if (plugin.getWeekManager() != null) {
            com.bixbite.week.WeekManager wm = plugin.getWeekManager();
            long remaining = wm.getRemainingMillis();
            long elapsed = wm.getState().elapsedMillis();
            long duration = wm.getDurationMillis();
            sender.sendMessage(Component.text("Semaine en cours : ", NamedTextColor.GOLD)
                    .append(Component.text("Semaine " + wm.getState().weekNumber(), NamedTextColor.YELLOW))
                    .append(Component.text(" | Écoulé: " + com.bixbite.week.WeekBossBar.formatRemainingTime(elapsed), NamedTextColor.GRAY))
                    .append(Component.text(" | Restant: " + com.bixbite.week.WeekBossBar.formatRemainingTime(remaining), NamedTextColor.GREEN))
                    .append(Component.text(" | Durée: " + wm.getDurationMinutes() + " min", NamedTextColor.GRAY)));
        }

        sender.sendMessage(Component.text("Factions (" + factionManager.allFactions().size() + ") :", NamedTextColor.GOLD));

        if (factionManager.allFactions().isEmpty()) {
            sender.sendMessage(Component.text("  (Aucune faction enregistrée)", NamedTextColor.GRAY));
        }

        for (Faction faction : factionManager.allFactions().values()) {
            long activeMinPoints = plugin.getWeekManager() != null ? plugin.getWeekManager().getActiveMinPoints() : 1L;
            Component fHeader = Component.text("• ", NamedTextColor.DARK_GRAY)
                    .append(Component.text(faction.displayName(), faction.parseColor()))
                    .append(Component.text(" [" + faction.id() + "] ", NamedTextColor.GRAY))
                    .append(Component.text(faction.isBaseFaction() ? "(Base) " : "(Custom) ", NamedTextColor.DARK_AQUA))
                    .append(Component.text("Points hebdo: " + faction.weeklyPoints()
                            + " | Membres actifs: " + faction.activeMemberCount(activeMinPoints)
                            + " | Trésor: " + faction.bixbiteBalance() + " ⛃", NamedTextColor.YELLOW));
            sender.sendMessage(fHeader);

            if (faction.members().isEmpty()) {
                sender.sendMessage(Component.text("    - 0 membre", NamedTextColor.GRAY));
            } else {
                for (FactionMember member : faction.members().values()) {
                    OfflinePlayer op = Bukkit.getOfflinePlayer(member.playerId());
                    String name = op.getName() != null ? op.getName() : member.playerId().toString();
                    String dateStr = dateFormat.format(new Date(member.joinedAtMillis()));

                    Component mLine = Component.text("    - " + name, NamedTextColor.WHITE)
                            .append(Component.text(" [" + member.role().title() + "]", NamedTextColor.GREEN))
                            .append(Component.text(" | contribution: " + member.weeklyContribution(), NamedTextColor.YELLOW))
                            .append(Component.text(" (rejoint le " + dateStr + ")", NamedTextColor.DARK_GRAY));
                    sender.sendMessage(mLine);
                }
            }
        }

        sender.sendMessage(Component.text("Joueurs connus (" + factionManager.allPlayers().size() + ") :", NamedTextColor.GOLD));
        for (PlayerData pd : factionManager.allPlayers().values()) {
            Faction f = factionManager.getFactionOf(pd.uuid());
            String fName = f != null ? f.displayName() : "Sans faction";
            Component pLine = Component.text("• " + pd.lastKnownName() + " (" + fName + ")", NamedTextColor.WHITE)
                    .append(Component.text(" - Hebdo: " + pd.weeklyPoints() + " pts | Total: " + pd.totalPoints() + " pts", NamedTextColor.GRAY));
            sender.sendMessage(pLine);
        }
    }

    private void handleJoin(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(Component.text("Usage : /bixbite join <joueur> <faction>", NamedTextColor.RED));
            return;
        }

        String playerName = args[1];
        String factionId = args[2].toLowerCase(Locale.ROOT);

        Faction targetFaction = factionManager.getFaction(factionId);
        if (targetFaction == null) {
            targetFaction = factionManager.getFactionByName(args[2]).orElse(null);
        }

        if (targetFaction == null) {
            sender.sendMessage(Component.text("Faction introuvable : " + args[2], NamedTextColor.RED));
            return;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        if (target.getName() == null && !target.hasPlayedBefore() && !target.isOnline()) {
            sender.sendMessage(Component.text("Joueur introuvable : " + playerName, NamedTextColor.RED));
            return;
        }

        factionManager.getOrCreatePlayerData(target.getUniqueId(), playerName);
        factionManager.setPlayerMembership(target.getUniqueId(), targetFaction.id(), com.bixbite.model.Role.MEMBER);

        Player onlineTarget = target.getPlayer();
        if (onlineTarget != null && onlineTarget.isOnline()) {
            com.bixbite.BixbitePlugin.getInstance().onPlayerFactionChanged(onlineTarget);
            onlineTarget.sendMessage(Component.text("Un administrateur vous a fait rejoindre ", NamedTextColor.GREEN)
                    .append(Component.text(targetFaction.displayName(), targetFaction.parseColor())));
        }

        jsonStorage.saveAsynchronously(factionManager.createSnapshot());
        sender.sendMessage(Component.text("Le joueur " + playerName + " a été placé dans la faction " + targetFaction.displayName(), NamedTextColor.GREEN));
    }

    private void handleLeave(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Component.text("Usage : /bixbite leave <joueur>", NamedTextColor.RED));
            return;
        }

        String playerName = args[1];
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        if (target.getName() == null && !target.hasPlayedBefore() && !target.isOnline()) {
            sender.sendMessage(Component.text("Joueur introuvable : " + playerName, NamedTextColor.RED));
            return;
        }

        factionManager.setPlayerMembership(target.getUniqueId(), null, null);

        // Réaffectation automatique à la base la moins peuplée
        Faction base = factionManager.getLeastPopulatedBaseFaction();
        if (base != null) {
            factionManager.setPlayerMembership(target.getUniqueId(), base.id(), com.bixbite.model.Role.MEMBER);
        }

        Player onlineTarget = target.getPlayer();
        if (onlineTarget != null && onlineTarget.isOnline()) {
            com.bixbite.BixbitePlugin.getInstance().onPlayerFactionChanged(onlineTarget);
            onlineTarget.sendMessage(Component.text("Vous avez été retiré de votre faction par un administrateur.", NamedTextColor.RED));
        }

        jsonStorage.saveAsynchronously(factionManager.createSnapshot());
        sender.sendMessage(Component.text("Le joueur " + playerName + " a quitté sa faction (réaffecté en base).", NamedTextColor.GREEN));
    }

    private void handlePoints(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Component.text("Usage : /bixbite points <add|remove|set|get|value> ...", NamedTextColor.RED));
            return;
        }

        String action = args[1].toLowerCase(Locale.ROOT);

        if (action.equalsIgnoreCase("value")) {
            if (args.length < 3) {
                sender.sendMessage(Component.text("Usage : /bixbite points value <MATERIAL>", NamedTextColor.RED));
                return;
            }
            String matName = args[2].toUpperCase(Locale.ROOT);
            Material mat = Material.matchMaterial(matName);
            if (mat == null) {
                sender.sendMessage(Component.text("Matériau inconnu : " + args[2] + ". Exemple : /bixbite points value DIAMOND_ORE", NamedTextColor.RED));
                return;
            }
            com.bixbite.points.PointsManager pm = com.bixbite.BixbitePlugin.getInstance().getPointsManager();
            com.bixbite.points.BlockPointsConfig.BlockValueInfo info = pm.getBlockPointsConfig().evaluate(mat);
            sender.sendMessage(Component.text("Valeur pour ", NamedTextColor.GOLD)
                    .append(Component.text(mat.name(), NamedTextColor.YELLOW))
                    .append(Component.text(" : ", NamedTextColor.GRAY))
                    .append(Component.text(info.points() + " points", info.points() > 0 ? NamedTextColor.GREEN : NamedTextColor.RED))
                    .append(Component.text(" (origine : " + info.origin() + ")", NamedTextColor.DARK_GRAY)));
            return;
        }

        if (args.length < 3) {
            sender.sendMessage(Component.text("Usage : /bixbite points " + action + " <joueur> [montant]", NamedTextColor.RED));
            return;
        }

        String playerName = args[2];
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        if (target.getName() == null && !target.hasPlayedBefore() && !target.isOnline()) {
            sender.sendMessage(Component.text("Joueur introuvable : " + playerName, NamedTextColor.RED));
            return;
        }

        PlayerData pd = factionManager.getOrCreatePlayerData(target.getUniqueId(), playerName);
        com.bixbite.points.PointsManager pm = com.bixbite.BixbitePlugin.getInstance().getPointsManager();

        if (action.equalsIgnoreCase("get")) {
            Faction f = factionManager.getFactionOf(target.getUniqueId());
            String fName = f != null ? f.displayName() : "Sans faction";
            long fWeekly = f != null ? f.weeklyPoints() : 0L;

            sender.sendMessage(Component.text("=== Points de " + playerName + " ===", NamedTextColor.DARK_RED));
            sender.sendMessage(Component.text("• Semaine : ", NamedTextColor.GRAY)
                    .append(Component.text(pd.weeklyPoints() + " pts", NamedTextColor.YELLOW)));
            sender.sendMessage(Component.text("• Cumulé : ", NamedTextColor.GRAY)
                    .append(Component.text(pd.totalPoints() + " pts", NamedTextColor.YELLOW)));
            sender.sendMessage(Component.text("• Faction (" + fName + ") Semaine : ", NamedTextColor.GRAY)
                    .append(Component.text(fWeekly + " pts", NamedTextColor.YELLOW)));
            return;
        }

        if (args.length < 4) {
            sender.sendMessage(Component.text("Usage : /bixbite points " + action + " <joueur> <montant>", NamedTextColor.RED));
            return;
        }

        int amount;
        try {
            amount = Integer.parseInt(args[3]);
        } catch (NumberFormatException e) {
            sender.sendMessage(Component.text("Montant invalide : " + args[3], NamedTextColor.RED));
            return;
        }

        switch (action) {
            case "add" -> {
                pm.award(target.getUniqueId(), Math.abs(amount), com.bixbite.points.PointsReason.COMMAND);
                sender.sendMessage(Component.text("Ajouté " + Math.abs(amount) + " points à " + playerName, NamedTextColor.GREEN));
            }
            case "remove" -> {
                pm.award(target.getUniqueId(), -Math.abs(amount), com.bixbite.points.PointsReason.COMMAND);
                sender.sendMessage(Component.text("Retiré " + Math.abs(amount) + " points à " + playerName, NamedTextColor.GREEN));
            }
            case "set" -> {
                pm.setWeeklyPoints(target.getUniqueId(), Math.max(0, amount));
                sender.sendMessage(Component.text("Points de la semaine de " + playerName + " définis à " + Math.max(0, amount), NamedTextColor.GREEN));
            }
            default -> sender.sendMessage(Component.text("Action inconnue. Utilisez add, remove, set, get ou value.", NamedTextColor.RED));
        }
    }

    private void handleWeek(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Component.text("Usage : /bixbite week <info|end|set [secondes]>", NamedTextColor.RED));
            return;
        }

        com.bixbite.BixbitePlugin plugin = com.bixbite.BixbitePlugin.getInstance();
        com.bixbite.week.WeekManager wm = plugin.getWeekManager();
        if (wm == null) {
            sender.sendMessage(Component.text("Le gestionnaire de semaine n'est pas actif.", NamedTextColor.RED));
            return;
        }

        String action = args[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "info" -> {
                long remaining = wm.getRemainingMillis();
                long elapsed = wm.getState().elapsedMillis();
                sender.sendMessage(Component.text("=== Cycle Hebdomadaire Bixbite ===", NamedTextColor.DARK_RED));
                sender.sendMessage(Component.text("• Numéro de semaine : ", NamedTextColor.GRAY)
                        .append(Component.text(wm.getState().weekNumber(), NamedTextColor.YELLOW)));
                sender.sendMessage(Component.text("• Durée totale configurée : ", NamedTextColor.GRAY)
                        .append(Component.text(wm.getDurationMinutes() + " minutes", NamedTextColor.WHITE)));
                sender.sendMessage(Component.text("• Temps écoulé : ", NamedTextColor.GRAY)
                        .append(Component.text(com.bixbite.week.WeekBossBar.formatRemainingTime(elapsed), NamedTextColor.AQUA)));
                sender.sendMessage(Component.text("• Temps restant : ", NamedTextColor.GRAY)
                        .append(Component.text(com.bixbite.week.WeekBossBar.formatRemainingTime(remaining), NamedTextColor.GREEN)));
            }
            case "end" -> {
                sender.sendMessage(Component.text("Déclenchement forcé de la séquence de fin de semaine...", NamedTextColor.GOLD));
                wm.triggerWeekEnd();
                sender.sendMessage(Component.text("Fin de semaine exécutée avec succès.", NamedTextColor.GREEN));
            }
            case "set" -> {
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Usage : /bixbite week set <secondes>", NamedTextColor.RED));
                    return;
                }
                long seconds;
                try {
                    seconds = Long.parseLong(args[2]);
                } catch (NumberFormatException e) {
                    sender.sendMessage(Component.text("Nombre de secondes invalide : " + args[2], NamedTextColor.RED));
                    return;
                }
                wm.setRemainingSeconds(seconds);
                sender.sendMessage(Component.text("Temps restant de la semaine " + wm.getState().weekNumber() + " défini à " + seconds + " secondes.", NamedTextColor.GREEN));
            }
            default -> sender.sendMessage(Component.text("Action inconnue. Utilisez info, end ou set.", NamedTextColor.RED));
        }
    }

    private void handleTreasury(CommandSender sender, String[] args) {
        if (args.length < 4) {
            sender.sendMessage(Component.text("Usage : /bixbite treasury <add|remove|set> <idFaction> <montant>", NamedTextColor.RED));
            return;
        }

        String action = args[1].toLowerCase(Locale.ROOT);
        String factionId = args[2].toLowerCase(Locale.ROOT);
        Faction faction = factionManager.getFaction(factionId);
        if (faction == null) {
            sender.sendMessage(Component.text("Faction introuvable : " + args[2], NamedTextColor.RED));
            return;
        }

        long amount;
        try {
            amount = Long.parseLong(args[3]);
        } catch (NumberFormatException e) {
            sender.sendMessage(Component.text("Montant invalide : " + args[3], NamedTextColor.RED));
            return;
        }

        switch (action) {
            case "add" -> {
                faction.addBixbite(Math.abs(amount));
                sender.sendMessage(Component.text("Ajouté " + Math.abs(amount) + " ⛃ au trésor de " + faction.displayName(), NamedTextColor.GREEN));
            }
            case "remove" -> {
                long current = faction.bixbiteBalance();
                long newBalance = Math.max(0L, current - Math.abs(amount));
                faction.setBixbiteBalance(newBalance);
                sender.sendMessage(Component.text("Retiré " + Math.abs(amount) + " ⛃ du trésor de " + faction.displayName() + " (Nouveau solde : " + newBalance + " ⛃)", NamedTextColor.GREEN));
            }
            case "set" -> {
                long clean = Math.max(0L, amount);
                faction.setBixbiteBalance(clean);
                sender.sendMessage(Component.text("Trésor de " + faction.displayName() + " défini à " + clean + " ⛃", NamedTextColor.GREEN));
            }
            default -> {
                sender.sendMessage(Component.text("Action inconnue. Utilisez add, remove ou set.", NamedTextColor.RED));
                return;
            }
        }

        com.bixbite.BixbitePlugin.getInstance().getJsonStorage().saveAsynchronously(factionManager.createSnapshot());
        com.bixbite.BixbitePlugin.getInstance().getSidebarManager().updateAll();
    }

    private void handleTerritory(CommandSender sender, String[] args) {
        com.bixbite.territory.ClaimManager claims = com.bixbite.BixbitePlugin.getInstance().getClaimManager();
        String action = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "info";
        if (action.equals("clear")) {
            if (args.length < 3 || factionManager.getFaction(args[2]) == null) {
                sender.sendMessage(Component.text("Usage : /bixbite territory clear <idFaction>", NamedTextColor.RED));
                return;
            }
            int removed = claims.unclaimAll(factionManager.getFaction(args[2]).id());
            sender.sendMessage(Component.text(removed + " chunk(s) retiré(s) à " + args[2] + ".", NamedTextColor.GREEN));
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Cette action se fait en jeu, sur le chunk où vous êtes.", NamedTextColor.RED));
            return;
        }
        com.bixbite.territory.ChunkPos pos = com.bixbite.territory.ChunkPos.of(player.getLocation());
        switch (action) {
            case "claim" -> {
                Faction target = args.length >= 3 ? factionManager.getFaction(args[2].toLowerCase(Locale.ROOT)) : null;
                if (target == null) {
                    sender.sendMessage(Component.text("Usage : /bixbite territory claim <idFaction>", NamedTextColor.RED));
                    return;
                }
                claims.forceClaim(pos, target);
                com.bixbite.territory.ClaimAnimation.play(player, pos, target);
                sender.sendMessage(Component.text("Chunk " + pos.blockRange() + " donné à " + target.displayName() + ".", NamedTextColor.GREEN));
            }
            case "info" -> {
                Faction owner = claims.ownerAt(pos);
                sender.sendMessage(Component.text("Chunk " + pos.x() + ", " + pos.z() + " (" + pos.world() + ") : ", NamedTextColor.GOLD)
                        .append(owner != null
                                ? Component.text(owner.displayName() + " [" + owner.id() + "]", owner.parseColor())
                                : Component.text(claims.isReserved(pos) ? "zone à capturer" : "libre", NamedTextColor.GRAY)));
            }
            case "unclaim" -> {
                Faction previous = claims.forceUnclaim(pos);
                sender.sendMessage(previous != null
                        ? Component.text("Chunk retiré à " + previous.displayName() + ".", NamedTextColor.GREEN)
                        : Component.text("Ce chunk n'est revendiqué par personne.", NamedTextColor.GRAY));
            }
            default -> sender.sendMessage(Component.text("Usage : /bixbite territory info|claim|unclaim|clear <idFaction>", NamedTextColor.RED));
        }
    }

    private void handleBounty(CommandSender sender, String[] args) {
        if (args.length < 3 || !args[1].equalsIgnoreCase("clear")) {
            sender.sendMessage(Component.text("Usage : /bixbite bounty clear <joueur>", NamedTextColor.RED));
            return;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[2]);
        long removed = com.bixbite.BixbitePlugin.getInstance().getBountyManager().clear(target.getUniqueId());
        sender.sendMessage(removed > 0
                ? Component.text("Prime de " + removed + " Bixbite retirée (non remboursée).", NamedTextColor.GREEN)
                : Component.text("Aucune prime sur ce joueur.", NamedTextColor.GRAY));
    }

    private void handleLevel(CommandSender sender, String[] args) {
        if (args.length < 4 || !args[1].equalsIgnoreCase("set") || factionManager.getFaction(args[2]) == null) {
            sender.sendMessage(Component.text("Usage : /bixbite level set <idFaction> <niveau>", NamedTextColor.RED));
            return;
        }
        int max = com.bixbite.BixbitePlugin.getInstance().getFactionLevels().maxLevel();
        int level;
        try {
            level = Math.max(1, Math.min(max, Integer.parseInt(args[3])));
        } catch (NumberFormatException e) {
            sender.sendMessage(Component.text("Niveau invalide : " + args[3], NamedTextColor.RED));
            return;
        }
        Faction faction = factionManager.getFaction(args[2]);
        faction.setLevel(level);
        jsonStorage.saveAsynchronously(factionManager.createSnapshot());
        com.bixbite.BixbitePlugin.getInstance().getSidebarManager().updateAll();
        sender.sendMessage(Component.text(faction.displayName() + " est maintenant niveau " + level + ".", NamedTextColor.GREEN));
    }

    private void handleZone(CommandSender sender, String[] args) {
        com.bixbite.zone.ZoneManager zones = com.bixbite.BixbitePlugin.getInstance().getZoneManager();
        String action = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "list";
        switch (action) {
            case "create" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("La zone est centrée sur votre position : commande en jeu uniquement.", NamedTextColor.RED));
                    return;
                }
                if (args.length < 4 || !args[2].matches("[a-zA-Z0-9_-]{2,16}")) {
                    sender.sendMessage(Component.text("Usage : /bixbite zone create <nom (2 à 16 caractères)> <rayon>", NamedTextColor.RED));
                    return;
                }
                int radius;
                try {
                    radius = Integer.parseInt(args[3]);
                } catch (NumberFormatException e) {
                    sender.sendMessage(Component.text("Rayon invalide : " + args[3], NamedTextColor.RED));
                    return;
                }
                com.bixbite.zone.CaptureZone zone = zones.create(args[2], player.getLocation(), radius);
                if (zone == null) {
                    sender.sendMessage(Component.text("Une zone porte déjà ce nom.", NamedTextColor.RED));
                    return;
                }
                int freed = 0;
                // Une zone ne peut pas recouvrir un territoire : les chunks touchés sont libérés.
                for (com.bixbite.territory.ChunkPos chunk : chunksAround(zone)) {
                    if (com.bixbite.BixbitePlugin.getInstance().getClaimManager().forceUnclaim(chunk) != null) {
                        freed++;
                    }
                }
                sender.sendMessage(Component.text("Zone " + zone.name() + " créée (rayon " + zone.radius() + ")"
                        + (freed > 0 ? ", " + freed + " chunk(s) de faction libéré(s)." : "."), NamedTextColor.GREEN));
            }
            case "delete" -> sender.sendMessage(args.length >= 3 && zones.delete(args[2])
                    ? Component.text("Zone supprimée.", NamedTextColor.GREEN)
                    : Component.text("Zone introuvable.", NamedTextColor.RED));
            case "reset" -> sender.sendMessage(args.length >= 3 && zones.reset(args[2])
                    ? Component.text("Zone remise à l'état neutre.", NamedTextColor.GREEN)
                    : Component.text("Zone introuvable.", NamedTextColor.RED));
            case "list" -> {
                if (zones.all().isEmpty()) {
                    sender.sendMessage(Component.text("Aucune zone.", NamedTextColor.GRAY));
                }
                for (com.bixbite.zone.CaptureZone zone : zones.all()) {
                    sender.sendMessage(Component.text(zone.name() + " : " + zone.world() + " x " + zone.centerX() + " z " + zone.centerZ()
                            + " rayon " + zone.radius() + " - ", NamedTextColor.GOLD).append(zones.factionName(zone.ownerFactionId())));
                }
            }
            default -> sender.sendMessage(Component.text("Usage : /bixbite zone create|delete|reset|list", NamedTextColor.RED));
        }
    }

    /** Chunks dont le carré englobant touche la zone (filtrés ensuite par l'intersection exacte). */
    private static List<com.bixbite.territory.ChunkPos> chunksAround(com.bixbite.zone.CaptureZone zone) {
        List<com.bixbite.territory.ChunkPos> result = new ArrayList<>();
        int minX = (zone.centerX() - zone.radius()) >> 4;
        int maxX = (zone.centerX() + zone.radius()) >> 4;
        int minZ = (zone.centerZ() - zone.radius()) >> 4;
        int maxZ = (zone.centerZ() + zone.radius()) >> 4;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                com.bixbite.territory.ChunkPos chunk = new com.bixbite.territory.ChunkPos(zone.world(), x, z);
                if (zone.intersects(chunk)) {
                    result.add(chunk);
                }
            }
        }
        return result;
    }

    private void handleSave(CommandSender sender) {
        sender.sendMessage(Component.text("Sauvegarde des données en cours...", NamedTextColor.GRAY));
        jsonStorage.saveSynchronously(factionManager.createSnapshot());
        sender.sendMessage(Component.text("Données Bixbite sauvegardées avec succès sur le disque.", NamedTextColor.GREEN));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("bixbite.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            List<String> completions = new ArrayList<>();
            for (String sub : List.of("dump", "save", "reload", "join", "leave", "points", "week", "treasury", "territory", "lobby", "spawn", "reset", "unregister", "castle", "castlelevel", "playerlevel", "castlemap", "zone", "level", "bounty", "airdrop", "boss", "event")) {
                if (sub.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    completions.add(sub);
                }
            }
            return completions;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("week")) {
            List<String> actions = new ArrayList<>();
            for (String act : List.of("info", "end", "set")) {
                if (act.startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    actions.add(act);
                }
            }
            return actions;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("zone")) {
            return List.of("create", "delete", "reset", "list").stream().filter(a -> a.startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("zone") && (args[1].equalsIgnoreCase("delete") || args[1].equalsIgnoreCase("reset"))) {
            return com.bixbite.BixbitePlugin.getInstance().getZoneManager().all().stream().map(com.bixbite.zone.CaptureZone::name)
                    .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(args[2].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("territory")) {
            return List.of("info", "claim", "unclaim", "clear").stream().filter(a -> a.startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("territory") && (args[1].equalsIgnoreCase("clear") || args[1].equalsIgnoreCase("claim"))) {
            return factionManager.allFactions().keySet().stream().filter(id -> id.startsWith(args[2].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("treasury")) {
            List<String> actions = new ArrayList<>();
            for (String act : List.of("add", "remove", "set")) {
                if (act.startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    actions.add(act);
                }
            }
            return actions;
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("treasury")) {
            List<String> factions = new ArrayList<>();
            for (String fid : factionManager.allFactions().keySet()) {
                if (fid.startsWith(args[2].toLowerCase(Locale.ROOT))) {
                    factions.add(fid);
                }
            }
            return factions;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("points")) {
            List<String> actions = new ArrayList<>();
            for (String act : List.of("add", "remove", "set", "get", "value")) {
                if (act.startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    actions.add(act);
                }
            }
            return actions;
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("points") && args[1].equalsIgnoreCase("value")) {
            String prefix = args[2].toUpperCase(Locale.ROOT);
            List<String> materials = new ArrayList<>();
            for (Material mat : Material.values()) {
                if (mat.isBlock() && mat.name().startsWith(prefix)) {
                    materials.add(mat.name());
                }
            }
            return materials;
        }
        if ((args.length == 2 && (args[0].equalsIgnoreCase("join") || args[0].equalsIgnoreCase("leave")))
                || (args.length == 3 && args[0].equalsIgnoreCase("points"))) {
            String prefix = (args.length == 2 ? args[1] : args[2]).toLowerCase(Locale.ROOT);
            List<String> players = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    players.add(p.getName());
                }
            }
            return players;
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("join")) {
            List<String> factions = new ArrayList<>();
            for (String fid : factionManager.allFactions().keySet()) {
                if (fid.startsWith(args[2].toLowerCase(Locale.ROOT))) {
                    factions.add(fid);
                }
            }
            return factions;
        }
        return List.of();
    }
}
