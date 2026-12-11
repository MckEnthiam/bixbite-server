package com.bixbite.chat;

import com.bixbite.BixbitePlugin;
import com.bixbite.cosmetic.Glyphs;
import com.bixbite.model.Faction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** /msg <joueur> <message> et /r <message> : messages privés au format Bixbite (emblème et couleur de faction). */
public final class PrivateMessageCommand implements CommandExecutor, TabCompleter {

    private final Map<UUID, UUID> lastPartner = new HashMap<>();

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Commande réservée aux joueurs.");
            return true;
        }
        boolean reply = command.getName().equals("r");
        Player target;
        String text;
        if (reply) {
            UUID partner = lastPartner.get(player.getUniqueId());
            target = partner != null ? Bukkit.getPlayer(partner) : null;
            text = String.join(" ", args);
            if (target == null) {
                player.sendMessage(Component.text("Personne à qui répondre.", NamedTextColor.RED));
                return true;
            }
        } else {
            target = args.length >= 1 ? Bukkit.getPlayerExact(args[0]) : null;
            text = args.length >= 2 ? String.join(" ", Arrays.copyOfRange(args, 1, args.length)) : "";
            if (target == null) {
                player.sendMessage(Component.text("Usage : /msg <joueur en ligne> <message>", NamedTextColor.RED));
                return true;
            }
        }
        if (text.isBlank()) {
            player.sendMessage(Component.text("Message vide.", NamedTextColor.RED));
            return true;
        }
        if (target.equals(player)) {
            player.sendMessage(Component.text("Vous ne pouvez pas vous écrire.", NamedTextColor.RED));
            return true;
        }
        Component body = Component.text(" : ", NamedTextColor.DARK_GRAY).append(Component.text(text, NamedTextColor.WHITE));
        player.sendMessage(Component.text("Moi → ", NamedTextColor.GRAY).append(name(target, player)).append(body));
        target.sendMessage(name(player, target).append(Component.text(" → Moi", NamedTextColor.GRAY)).append(body));
        target.playSound(target.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 0.6f, 1.6f);
        lastPartner.put(player.getUniqueId(), target.getUniqueId());
        lastPartner.put(target.getUniqueId(), player.getUniqueId());
        return true;
    }

    /** Nom d'un joueur tel que le voit le lecteur : emblème (si pack) et couleur de sa faction. */
    private static Component name(Player who, Player viewer) {
        Faction faction = BixbitePlugin.getInstance().getFactionManager().getFactionOf(who.getUniqueId());
        if (faction == null) {
            return Component.text(who.getName(), NamedTextColor.WHITE);
        }
        Component name = Component.text(who.getName(), faction.parseColor());
        return Glyphs.enabled(viewer) ? Glyphs.emblem(faction).append(Component.space()).append(name) : name;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (command.getName().equals("msg") && args.length == 1) {
            String start = args[0].toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(start) && !n.equals(sender.getName())).toList();
        }
        return List.of();
    }
}
