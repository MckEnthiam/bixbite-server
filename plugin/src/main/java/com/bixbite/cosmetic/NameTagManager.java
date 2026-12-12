package com.bixbite.cosmetic;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Faction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.HashSet;
import java.util.Set;

/**
 * Noms au-dessus des têtes (et dans le Tab) : couleur de la faction pour tous ; emblème de faction et icône de
 * rôle devant le nom pour les joueurs dont le pack est chargé. Une équipe par joueur affiché, sur le scoreboard
 * de chaque spectateur (celui de sa sidebar). Couleur verte pour un allié du spectateur, rouge pour un ennemi.
 * Le scoreboard principal (sidebar masquée, partagé) reçoit la version sans icône ni relation.
 */
public final class NameTagManager {

    private static final String PREFIX = "bxn";

    private final BixbitePlugin plugin;
    private BukkitTask task;

    public NameTagManager(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void tick() {
        Scoreboard main = Bukkit.getScoreboardManager().getMainScoreboard();
        Set<Scoreboard> done = new HashSet<>();
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            Scoreboard board = viewer.getScoreboard();
            boolean icons = board != main && Glyphs.enabled(viewer);
            if (board == main && !done.add(board)) {
                continue;
            }
            Set<String> wanted = new HashSet<>();
            Faction viewerFaction = board == main ? null : plugin.getFactionManager().getFactionOf(viewer.getUniqueId());
            for (Player target : Bukkit.getOnlinePlayers()) {
                wanted.add(apply(board, target, icons, viewerFaction));
            }
            for (Team team : Set.copyOf(board.getTeams())) {
                if (team.getName().startsWith(PREFIX) && !wanted.contains(team.getName())) {
                    team.unregister();
                }
            }
        }
    }

    private String apply(Scoreboard board, Player target, boolean icons, Faction viewerFaction) {
        String name = PREFIX + target.getUniqueId().toString().replace("-", "").substring(0, 12);
        Team team = board.getTeam(name);
        if (team == null) {
            team = board.registerNewTeam(name);
        }
        if (!team.hasEntry(target.getName())) {
            team.addEntry(target.getName());
        }
        Faction faction = plugin.getFactionManager().getFactionOf(target.getUniqueId());
        NamedTextColor color = faction != null ? NamedTextColor.nearestTo(faction.parseColor()) : NamedTextColor.WHITE;
        // Vu par un joueur d'une autre faction : vert pour un allié, rouge pour un ennemi
        com.bixbite.relation.Relation relation = plugin.getRelationService().between(viewerFaction, faction);
        if (relation == com.bixbite.relation.Relation.ALLY || relation == com.bixbite.relation.Relation.ENEMY) {
            color = relation.color();
        }
        Component prefix = Component.empty();
        if (icons && faction != null) {
            prefix = Glyphs.emblem(faction).append(Component.space())
                    .append(Glyphs.role(plugin.getFactionManager().getRoleOf(target.getUniqueId()))).append(Component.space());
        }
        if (!team.hasColor() || !color.equals(team.color())) { // color() lève une exception sur une équipe sans couleur
            team.color(color);
        }
        if (!prefix.equals(team.prefix())) {
            team.prefix(prefix);
        }
        // niveau individuel après le pseudo (au-dessus de la tête et dans le Tab)
        com.bixbite.progression.PlayerLevels levels = plugin.getPlayerLevels();
        Component suffix = levels == null ? Component.empty()
                : Component.text(" Niv." + levels.level(target), NamedTextColor.YELLOW);
        if (!suffix.equals(team.suffix())) {
            team.suffix(suffix);
        }
        return name;
    }
}
