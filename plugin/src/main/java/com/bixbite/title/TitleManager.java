package com.bixbite.title;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Faction;
import com.bixbite.model.PlayerData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.UUID;

/** Déblocage et choix des titres ; les données vivent dans PlayerData (titles, activeTitle). */
public final class TitleManager {

    private final BixbitePlugin plugin;

    public TitleManager(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    /** Débloque un titre (sans effet s'il l'est déjà) et prévient le joueur s'il est en ligne. */
    public void unlock(UUID playerId, PlayerTitle title) {
        PlayerData data = plugin.getFactionManager().getPlayerData(playerId);
        if (data == null || !data.unlockTitle(title.name())) {
            return;
        }
        plugin.getSaveScheduler().markDirty();
        Player player = Bukkit.getPlayer(playerId);
        if (player != null) {
            player.sendMessage(Component.text("Titre débloqué : ", NamedTextColor.GOLD)
                    .append(Component.text(title.displayName(), NamedTextColor.YELLOW))
                    .append(Component.text(" (/titres pour l'afficher)", NamedTextColor.GRAY)));
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.6f);
        }
    }

    /** Débloque un titre pour tous les membres d'une faction. */
    public void unlockForMembers(Faction faction, PlayerTitle title) {
        for (UUID member : faction.members().keySet()) {
            unlock(member, title);
        }
    }

    /** Vérifie le seuil du titre Légende après un gain de points. */
    public void checkLegend(PlayerData data) {
        long threshold = plugin.getConfig().getLong("titles.legend-points", 10000L);
        if (threshold > 0 && data.totalPoints() >= threshold && !data.hasTitle(PlayerTitle.LEGEND.name())) {
            unlock(data.uuid(), PlayerTitle.LEGEND);
        }
    }

    /** Titre affiché devant le pseudo dans le chat, ou null. */
    public PlayerTitle activeTitle(UUID playerId) {
        PlayerData data = plugin.getFactionManager().getPlayerData(playerId);
        if (data == null) {
            return null;
        }
        PlayerTitle title = PlayerTitle.parse(data.activeTitle());
        return title != null && data.hasTitle(title.name()) ? title : null;
    }
}
