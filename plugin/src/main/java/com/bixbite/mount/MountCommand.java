package com.bixbite.mount;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;

/** /monture : l'écurie ; /monture appeler : la favorite ; /monture renvoyer. */
public final class MountCommand implements TabExecutor {

    private final MountManager mounts;

    public MountCommand(MountManager mounts) {
        this.mounts = mounts;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Commande réservée aux joueurs.");
            return true;
        }
        String sub = args.length == 0 ? "" : args[0].toLowerCase();
        switch (sub) {
            case "appeler", "call" -> {
                MountType type = mounts.favorite(player);
                if (type == null) {
                    new MountMenu(player, mounts).open(player);
                    return true;
                }
                String error = mounts.summon(player, type);
                if (error != null) {
                    player.sendMessage(Component.text(error, NamedTextColor.RED));
                }
            }
            case "renvoyer", "dismiss" -> mounts.dismiss(player);
            default -> new MountMenu(player, mounts).open(player);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return args.length == 1 ? List.of("appeler", "renvoyer").stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList() : List.of();
    }
}
