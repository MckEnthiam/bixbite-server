package com.bixbite.sidebar;

import com.bixbite.BixbitePlugin;
import com.bixbite.manager.FactionManager;
import com.bixbite.model.Faction;
import com.bixbite.model.Role;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Fournisseur extensible de placeholders pour la sidebar. */
public final class SidebarPlaceholderContext {

    private final Player player;

    public SidebarPlaceholderContext(Player player) {
        this.player = Objects.requireNonNull(player, "player");
    }

    /** Calcule la table des correspondances de placeholders actuels pour le joueur. */
    public Map<String, String> resolvePlaceholders() {
        Map<String, String> map = new HashMap<>();

        FactionManager fm = BixbitePlugin.getInstance().getFactionManager();
        Faction faction = fm.getFactionOf(player.getUniqueId());
        Role role = fm.getRoleOf(player.getUniqueId());

        // Placeholders de base (Phase 2)
        map.put("player", player.getName());
        map.put("faction", faction != null ? faction.displayName() : "Sans faction");

        // Couleur de la faction adaptée à MiniMessage (ex: gold, dark_gray, ou hex)
        String colorTag = "white";
        if (faction != null) {
            String col = faction.color().toLowerCase(Locale.ROOT);
            if (col.startsWith("#")) {
                colorTag = col;
            } else {
                colorTag = col.replace('-', '_');
            }
        }
        map.put("faction_color", colorTag);

        map.put("role", role != null ? role.title() : "Aucun");
        map.put("members", faction != null ? String.valueOf(faction.memberCount()) : "0");
        String factionPointsWeek = faction != null ? String.valueOf(faction.weeklyPoints()) : "0";
        map.put("points_week", factionPointsWeek); // ancien nom, conservé pour les configs existantes
        map.put("faction_points_week", factionPointsWeek);
        map.put("online", String.valueOf(Bukkit.getOnlinePlayers().size()));

        // Points du joueur (Phase 3)
        com.bixbite.model.PlayerData pd = fm.getPlayerData(player.getUniqueId());
        map.put("player_points_week", String.valueOf(pd != null ? pd.weeklyPoints() : 0));
        com.bixbite.progression.PlayerLevels levels = com.bixbite.BixbitePlugin.getInstance().getPlayerLevels();
        map.put("player_level", String.valueOf(levels != null ? levels.level(pd) : 1));
        map.put("player_points_total", String.valueOf(pd != null ? pd.totalPoints() : 0));

        // Trésor et Semaine (Phase 4)
        map.put("treasury", faction != null ? String.valueOf(faction.bixbiteBalance()) : "0");
        com.bixbite.week.WeekManager wm = BixbitePlugin.getInstance().getWeekManager();
        if (wm != null) {
            map.put("week_number", String.valueOf(wm.getState().weekNumber()));
            map.put("week_time_left", com.bixbite.week.WeekBossBar.formatRemainingTime(wm.getRemainingMillis()));
            map.put("week_bonus", wm.getDoublePoints().isActive() ? " <light_purple>" + wm.getDoublePoints().label() : "");
        } else {
            map.put("week_number", "1");
            map.put("week_time_left", "0s");
            map.put("week_bonus", "");
        }

        map.put("faction_level", faction != null ? String.valueOf(faction.level()) : "1");

        // Territoire (Phase 6)
        com.bixbite.territory.ClaimManager claims = BixbitePlugin.getInstance().getClaimManager();
        if (claims != null) {
            Faction zoneOwner = claims.ownerAt(player.getLocation());
            map.put("zone", zoneOwner != null ? "<" + colorTagOf(zoneOwner) + ">" + zoneOwner.displayName() : "<gray>Libre");
            map.put("claims", faction != null && !faction.isBaseFaction() ? String.valueOf(claims.countFor(faction.id())) : "-");
            map.put("claims_max", faction != null && !faction.isBaseFaction() ? String.valueOf(claims.maxClaimsFor(faction)) : "-");
        } else {
            map.put("zone", "<gray>Libre");
            map.put("claims", "-");
            map.put("claims_max", "-");
        }

        map.put("faction_rank", faction != null ? String.valueOf(BixbitePlugin.getInstance().getRankingService().factionRank(faction.id(), com.bixbite.ranking.RankingService.Mode.WEEKLY)) : "-");
        map.put("player_rank", String.valueOf(BixbitePlugin.getInstance().getRankingService().playerRank(player.getUniqueId(), com.bixbite.ranking.RankingService.Mode.WEEKLY)));

        return map;
    }

    /** Nom de balise MiniMessage de la couleur d'une faction (gold, dark_gray, #aabbcc...). */
    private static String colorTagOf(Faction faction) {
        String col = faction.color().toLowerCase(Locale.ROOT);
        return col.startsWith("#") ? col : col.replace('-', '_');
    }

    /** Applique les placeholders sur un texte modèle. */
    public String apply(String template, Map<String, String> placeholders) {
        if (template == null || template.isEmpty()) {
            return "";
        }
        String result = template;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            result = result.replace("<" + entry.getKey() + ">", entry.getValue());
        }
        return result;
    }
}
