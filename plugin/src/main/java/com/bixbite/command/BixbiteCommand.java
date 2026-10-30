package com.bixbite.command;

import com.bixbite.manager.FactionManager;
import com.bixbite.model.Faction;
import com.bixbite.model.FactionMember;
import com.bixbite.model.PlayerData;
import com.bixbite.storage.JsonStorage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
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
    }

    private void handleDump(CommandSender sender) {
        sender.sendMessage(Component.text("=== Bixbite Dump ===", NamedTextColor.DARK_RED));
        sender.sendMessage(Component.text("Factions (" + factionManager.allFactions().size() + ") :", NamedTextColor.GOLD));

        if (factionManager.allFactions().isEmpty()) {
            sender.sendMessage(Component.text("  (Aucune faction enregistrée)", NamedTextColor.GRAY));
        }

        for (Faction faction : factionManager.allFactions().values()) {
            Component fHeader = Component.text("• ", NamedTextColor.DARK_GRAY)
                    .append(Component.text(faction.displayName(), faction.parseColor()))
                    .append(Component.text(" [" + faction.id() + "] ", NamedTextColor.GRAY))
                    .append(Component.text(faction.isBaseFaction() ? "(Base) " : "(Custom) ", NamedTextColor.DARK_AQUA))
                    .append(Component.text("Points hebdo: " + faction.weeklyPoints() + " | Total: " + faction.totalPoints(), NamedTextColor.YELLOW));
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
            for (String sub : List.of("dump", "save")) {
                if (sub.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    completions.add(sub);
                }
            }
            return completions;
        }
        return List.of();
    }
}
