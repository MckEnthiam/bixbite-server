package com.bixbite.auth;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** /register <mdp> <mdp>, /login <mdp>, /changepassword <ancien> <nouveau>. */
public final class AuthCommand implements CommandExecutor {

    private final AuthManager auth;

    public AuthCommand(AuthManager auth) {
        this.auth = auth;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Commande réservée aux joueurs.");
            return true;
        }
        switch (command.getName()) {
            case "register" -> {
                if (args.length != 2) {
                    usage(player, "/register <mot de passe> <mot de passe>");
                } else {
                    auth.register(player, args[0], args[1]);
                }
            }
            case "login" -> {
                if (args.length != 1) {
                    usage(player, "/login <mot de passe>");
                } else {
                    auth.login(player, args[0]);
                }
            }
            case "changepassword" -> {
                if (args.length != 2) {
                    usage(player, "/changepassword <ancien> <nouveau>");
                } else {
                    auth.changePassword(player, args[0], args[1]);
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private static void usage(Player player, String usage) {
        player.sendMessage(Component.text("Usage : " + usage, NamedTextColor.RED));
    }
}
