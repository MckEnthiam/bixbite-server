package com.bixbite.command;

import com.bixbite.menu.LeaderboardMenu;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;

public final class TopCommand implements CommandExecutor, TabCompleter {

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;
        String target = args.length == 0 ? "menu" : args[0].toLowerCase();
        switch (target) {
            case "factions" -> new LeaderboardMenu(player, LeaderboardMenu.Type.FACTIONS, LeaderboardMenu.Mode.WEEKLY).open(player);
            case "joueurs" -> new LeaderboardMenu(player, LeaderboardMenu.Type.PLAYERS, LeaderboardMenu.Mode.WEEKLY).open(player);
            case "semaines" -> new com.bixbite.menu.HallOfFameMenu(player).open(player);
            default -> new LeaderboardMenu(player, LeaderboardMenu.Type.MAIN, LeaderboardMenu.Mode.WEEKLY).open(player);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return args.length == 1 ? List.of("factions", "joueurs", "semaines") : List.of();
    }
}
