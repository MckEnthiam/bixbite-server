package com.bixbite.command;

import com.bixbite.BixbitePlugin;
import com.bixbite.bounty.BountyManager;
import com.bixbite.model.PlayerData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** /prime : liste des primes ; /prime <joueur> <montant> : mettre une prime (Bixbite de l'inventaire). */
public final class BountyCommand implements CommandExecutor, TabCompleter {

    private static final int LIST_SIZE = 10;

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        BixbitePlugin plugin = BixbitePlugin.getInstance();
        BountyManager bounties = plugin.getBountyManager();
        if (args.length == 0) {
            list(sender, bounties);
            return true;
        }
        if (!(sender instanceof Player payer)) {
            sender.sendMessage(Component.text("Seul un joueur peut mettre une prime.", NamedTextColor.RED));
            return true;
        }
        if (args.length < 2) {
            payer.sendMessage(Component.text("Usage : /prime <joueur> <montant>", NamedTextColor.RED));
            return true;
        }
        PlayerData target = findPlayer(args[0]);
        if (target == null) {
            payer.sendMessage(Component.text("Joueur inconnu : " + args[0], NamedTextColor.RED));
            return true;
        }
        if (target.uuid().equals(payer.getUniqueId())) {
            payer.sendMessage(Component.text("Impossible de mettre une prime sur vous-même.", NamedTextColor.RED));
            return true;
        }
        int amount;
        try {
            amount = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            payer.sendMessage(Component.text("Montant invalide : " + args[1], NamedTextColor.RED));
            return true;
        }
        if (amount <= 0) {
            payer.sendMessage(Component.text("Le montant doit être positif.", NamedTextColor.RED));
            return true;
        }
        if (!bounties.place(payer, target.uuid(), target.lastKnownName(), amount)) {
            payer.sendMessage(Component.text("Il vous faut " + amount + " Bixbite dans votre inventaire (vous en avez "
                    + plugin.getCurrency().count(payer) + ").", NamedTextColor.RED));
        }
        return true;
    }

    private static void list(CommandSender sender, BountyManager bounties) {
        List<Map.Entry<UUID, Long>> ranking = bounties.ranking();
        if (ranking.isEmpty()) {
            sender.sendMessage(Component.text("Aucune prime en cours. /prime <joueur> <montant> pour en mettre une.", NamedTextColor.GRAY));
            return;
        }
        sender.sendMessage(Component.text("Primes en cours", NamedTextColor.DARK_RED));
        for (int i = 0; i < Math.min(LIST_SIZE, ranking.size()); i++) {
            Map.Entry<UUID, Long> entry = ranking.get(i);
            PlayerData data = BixbitePlugin.getInstance().getFactionManager().getPlayerData(entry.getKey());
            String name = data != null ? data.lastKnownName() : entry.getKey().toString().substring(0, 8);
            sender.sendMessage(Component.text((i + 1) + ". ", NamedTextColor.GRAY)
                    .append(Component.text(name, NamedTextColor.WHITE))
                    .append(Component.text(" : " + entry.getValue() + " Bixbite", NamedTextColor.RED)));
        }
    }

    /** Joueur connu du serveur (en ligne ou non), par pseudo insensible à la casse. */
    private static PlayerData findPlayer(String name) {
        for (PlayerData data : BixbitePlugin.getInstance().getFactionManager().allPlayers().values()) {
            if (data.lastKnownName().equalsIgnoreCase(name)) {
                return data;
            }
        }
        return null;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String label, @NotNull String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
}
