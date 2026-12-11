package com.bixbite.listener;

import com.bixbite.BixbitePlugin;
import com.bixbite.manager.FactionManager;
import com.bixbite.model.Faction;
import com.bixbite.model.Role;
import com.bixbite.util.ChatPrompt;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Gère l'affectation automatique au premier join et la mise à jour de la tablist. */
public final class PlayerConnectionListener implements Listener {

    private final BixbitePlugin plugin;

    public PlayerConnectionListener(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.getCurrency().refreshModels(event.getPlayer());
        Player player = event.getPlayer();
        FactionManager fm = plugin.getFactionManager();

        // 1. Initialisation ou mise à jour de la fiche joueur
        fm.getOrCreatePlayerData(player.getUniqueId(), player.getName()).setLastKnownName(player.getName());

        // 2. Affectation automatique à la faction de base la moins peuplée si sans faction
        Faction currentFaction = fm.getFactionOf(player.getUniqueId());
        if (currentFaction == null) {
            Faction leastBase = fm.getLeastPopulatedBaseFaction();
            if (leastBase != null) {
                fm.setPlayerMembership(player.getUniqueId(), leastBase.id(), Role.MEMBER);
                currentFaction = leastBase;

                player.sendMessage(Component.empty());
                player.sendMessage(Component.text("Bienvenue sur Bixbite ! ", NamedTextColor.DARK_RED)
                        .append(Component.text("Vous avez été affecté à la faction de base ", NamedTextColor.GRAY))
                        .append(Component.text(leastBase.displayName(), leastBase.parseColor()))
                        .append(Component.text(".", NamedTextColor.GRAY)));
                player.sendMessage(Component.text("Tapez /f pour ouvrir le menu de votre faction.", NamedTextColor.YELLOW));
                player.sendMessage(Component.empty());

                plugin.getJsonStorage().saveAsynchronously(fm.createSnapshot());
            }
        }

        // 2b. Kit de départ et guide à la toute première connexion
        com.bixbite.welcome.StarterKit.giveIfNew(plugin, player);

        // 3. Mise à jour du nom dans le tab
        plugin.updatePlayerTabList(player);

        // 4. Initialisation de la sidebar
        plugin.getSidebarManager().initPlayer(player);

        // 5. Ajout à la BossBar de la semaine
        if (plugin.getWeekManager() != null) {
            plugin.getWeekManager().getBossBar().addPlayer(player);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getSidebarManager().removePlayer(event.getPlayer());
        if (plugin.getWeekManager() != null) {
            plugin.getWeekManager().getBossBar().removePlayer(event.getPlayer());
        }
        ChatPrompt.cancel(event.getPlayer().getUniqueId(), false);
    }
}
