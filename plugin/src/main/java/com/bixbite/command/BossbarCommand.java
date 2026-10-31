package com.bixbite.command;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.PlayerData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Commande joueur /bossbar (ou /bb) permettant de masquer/afficher la barre de temps.
 */
public final class BossbarCommand implements CommandExecutor {

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Seul un joueur peut exécuter cette commande.", NamedTextColor.RED));
            return true;
        }

        BixbitePlugin plugin = BixbitePlugin.getInstance();
        PlayerData pd = plugin.getFactionManager().getPlayerData(player.getUniqueId());
        if (pd == null) {
            pd = plugin.getFactionManager().getOrCreatePlayerData(player.getUniqueId(), player.getName());
        }

        boolean willBeHidden = !pd.isBossbarHidden();
        pd.setBossbarHidden(willBeHidden);

        if (plugin.getWeekManager() != null) {
            plugin.getWeekManager().getBossBar().updatePlayerVisibility(player);
        }

        if (willBeHidden) {
            player.sendMessage(Component.text("Barre de temps masquée. Tapez /bossbar pour la réafficher.", NamedTextColor.GRAY));
        } else {
            player.sendMessage(Component.text("Barre de temps affichée.", NamedTextColor.GREEN));
        }

        plugin.getJsonStorage().saveAsynchronously(plugin.getFactionManager().createSnapshot());
        return true;
    }
}
