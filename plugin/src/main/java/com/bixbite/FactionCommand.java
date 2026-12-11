package com.bixbite;

import com.bixbite.menu.FactionMenu;
import com.bixbite.menu.TerritoryMenu;
import com.bixbite.territory.ChunkPos;
import com.bixbite.territory.ClaimResult;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;

/** /f : ouvre le menu des factions ; raccourcis texte pour le territoire. */
public final class FactionCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = List.of("claim", "unclaim", "carte", "coffre", "missions", "home", "sethome", "embleme", "allie", "ennemi", "neutre", "relations");

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Cette commande est réservée aux joueurs.");
            return true;
        }
        if (args.length == 0) {
            new FactionMenu(player).open(player);
            return true;
        }
        BixbitePlugin plugin = BixbitePlugin.getInstance();
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "claim", "revendiquer" -> {
                ChunkPos pos = ChunkPos.of(player.getLocation());
                ClaimResult result = plugin.getClaimManager().claim(player, pos);
                report(player, result);
                if (result == ClaimResult.CLAIMED) {
                    com.bixbite.territory.ClaimAnimation.play(player, pos, plugin.getFactionManager().getFactionOf(player.getUniqueId()));
                }
            }
            case "unclaim", "abandonner" -> report(player, plugin.getClaimManager().unclaim(player, ChunkPos.of(player.getLocation())));
            case "carte", "map", "territoire" -> new TerritoryMenu(player, () -> new FactionMenu(player).open(player)).open(player);
            case "coffre", "chest" -> plugin.getChestManager().openFor(player);
            case "missions", "mission" -> {
                var faction = plugin.getFactionManager().getFactionOf(player.getUniqueId());
                if (faction != null) {
                    new com.bixbite.menu.MissionsMenu(player, faction, () -> new FactionMenu(player).open(player)).open(player);
                }
            }
            case "allie", "allier", "ally" -> plugin.getRelationService().declare(player, args.length >= 2 ? args[1] : null, com.bixbite.relation.RelationService.ALLY);
            case "ennemi", "enemy" -> plugin.getRelationService().declare(player, args.length >= 2 ? args[1] : null, com.bixbite.relation.RelationService.ENEMY);
            case "neutre", "neutral" -> plugin.getRelationService().declare(player, args.length >= 2 ? args[1] : null, null);
            case "relations", "relation" -> plugin.getRelationService().list(player);
            case "home" -> com.bixbite.teleport.FactionHome.go(player);
            case "sethome" -> com.bixbite.teleport.FactionHome.set(player);
            case "embleme", "emblème", "emblem" -> {
                var faction = plugin.getFactionManager().getFactionOf(player.getUniqueId());
                if (faction != null) {
                    new com.bixbite.menu.EmblemMenu(player, faction, () -> new FactionMenu(player).open(player)).open(player);
                }
            }
            default -> player.sendMessage(Component.text("Usage : /f [claim | unclaim | carte | coffre | missions | home | sethome | embleme | allie | ennemi | neutre | relations]", NamedTextColor.RED));
        }
        return true;
    }

    private static void report(Player player, ClaimResult result) {
        player.sendMessage(Component.text(result.message(), result.success() ? NamedTextColor.GREEN : NamedTextColor.RED));
        BixbitePlugin.getInstance().getSidebarManager().update(player);
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String label, @NotNull String[] args) {
        if (args.length == 2 && List.of("allie", "ennemi", "neutre").contains(args[0].toLowerCase(Locale.ROOT))) {
            String start = args[1].toLowerCase(Locale.ROOT);
            return BixbitePlugin.getInstance().getFactionManager().allFactions().values().stream()
                    .filter(f -> !f.isBaseFaction()).map(com.bixbite.model.Faction::id).filter(id -> id.startsWith(start)).toList();
        }
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return SUBCOMMANDS.stream().filter(sub -> sub.startsWith(prefix)).toList();
    }
}
