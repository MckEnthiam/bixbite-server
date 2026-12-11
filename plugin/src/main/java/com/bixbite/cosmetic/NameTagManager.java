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
 * de chaque spectateur (celui de sa sidebar). Le scoreboard principal (sidebar masquée) reçoit la version sans icône.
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
            for (Player target : Bukkit.getOnlinePlayers()) {
                wanted.add(apply(board, target, icons));
            }
            for (Team team : Set.copyOf(board.getTeams())) {
                if (team.getName().startsWith(PREFIX) && !wanted.contains(team.getName())) {
                    team.unregister();
                }
            }
        }
    }

    private String apply(Scoreboard board, Player target, boolean icons) {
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
        return name;
    }
}
