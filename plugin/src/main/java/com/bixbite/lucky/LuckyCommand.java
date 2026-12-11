package com.bixbite.lucky;

import com.bixbite.BixbitePlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * /lucky : aller au lobby Lucky Island (immédiat depuis le hub, avec le délai de téléportation ailleurs) ;
 * /lucky jouer | quitter | defi <joueur> | accepter <joueur> | stats.
 */
final class LuckyCommand implements TabExecutor {

    private final BixbitePlugin plugin;
    private final LuckyWorld world;
    private final LuckyMatches matches;
    private final LuckyLobby lobby;

    LuckyCommand(BixbitePlugin plugin, LuckyWorld world, LuckyMatches matches, LuckyLobby lobby) {
        this.plugin = plugin;
        this.world = world;
        this.matches = matches;
        this.lobby = lobby;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Commande réservée aux joueurs.");
            return true;
        }
        String sub = args.length == 0 ? "" : args[0].toLowerCase();
        boolean here = LuckyWorld.isLucky(player.getWorld());
        switch (sub) {
            case "" -> {
                if (here) {
                    lobby.queue().toggle(player);
                } else if (plugin.getLobbyWorld() != null && plugin.getLobbyWorld().isLobby(player.getWorld())) {
                    lobby.enter(player);
                } else {
                    plugin.getTeleportManager().warmup().start(player, world::lobbySpawn, "Lucky Island");
                }
            }
            case "jouer", "play" -> {
                if (here) {
                    lobby.queue().toggle(player);
                } else {
                    lobby.enter(player);
                }
            }
            case "quitter", "leave", "hub" -> {
                if (here && !matches.inMatch(player)) {
                    lobby.leaveToHub(player);
                } else if (here) {
                    player.sendMessage(Component.text("Impossible de quitter en plein duel.", NamedTextColor.RED));
                }
            }
            case "defi", "duel" -> {
                Player target = args.length >= 2 ? Bukkit.getPlayerExact(args[1]) : null;
                if (!here || target == null) {
                    player.sendMessage(Component.text("Usage (au lobby Lucky Island) : /lucky defi <joueur>", NamedTextColor.RED));
                } else {
                    lobby.queue().challenge(player, target);
                }
            }
            case "accepter", "accept" -> {
                Player from = args.length >= 2 ? Bukkit.getPlayerExact(args[1]) : null;
                if (!here || from == null) {
                    player.sendMessage(Component.text("Usage : /lucky accepter <joueur>", NamedTextColor.RED));
                } else {
                    lobby.queue().accept(player, from);
                }
            }
            default -> player.sendMessage(Component.text("Usage : /lucky [jouer | quitter | defi <joueur> | accepter <joueur>]", NamedTextColor.RED));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("jouer", "quitter", "defi", "accepter").stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }
        if (args.length == 2) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase())).toList();
        }
        return List.of();
    }
}
