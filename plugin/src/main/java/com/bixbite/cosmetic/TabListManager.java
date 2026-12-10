package com.bixbite.cosmetic;

import com.bixbite.BixbitePlugin;
import com.bixbite.event.FlashEventManager;
import com.bixbite.model.Faction;
import com.bixbite.ranking.RankingService;
import com.bixbite.week.WeekBossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

/** En-tête et pied de la liste des joueurs (Tab), rafraîchis chaque seconde. Supporté par tous les clients depuis la 1.8. */
public final class TabListManager {

    private final BixbitePlugin plugin;
    private BukkitTask task;

    public TabListManager(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::refreshAll, 20L, 20L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendPlayerListHeaderAndFooter(Component.empty(), Component.empty());
        }
    }

    private void refreshAll() {
        if (!plugin.getConfig().getBoolean("tablist.enabled", true)) {
            return;
        }
        Component header = header(false);
        Component packHeader = header(true);
        for (Player player : Bukkit.getOnlinePlayers()) {
            boolean pack = Glyphs.enabled(player);
            player.sendPlayerListHeaderAndFooter(pack ? packHeader : header, footer(player, pack));
        }
    }

    private Component header(boolean pack) {
        Component week = Component.empty();
        if (plugin.getWeekManager() != null) {
            week = Component.text("Semaine " + plugin.getWeekManager().getState().weekNumber(), NamedTextColor.GOLD)
                    .append(Component.text(" » ", NamedTextColor.DARK_GRAY))
                    .append(Component.text(WeekBossBar.formatRemainingTime(plugin.getWeekManager().getRemainingMillis()), NamedTextColor.WHITE));
            if (plugin.getWeekManager().getDoublePoints().isActive()) {
                week = week.append(Component.text("  points x2", NamedTextColor.LIGHT_PURPLE));
            }
        }
        Component lines = Component.text()
                .append(pack ? Glyphs.icon(Glyphs.LOGO) : Component.text("B I X B I T E", NamedTextColor.DARK_RED, TextDecoration.BOLD))
                .append(Component.newline())
                .append(week)
                .build();
        FlashEventManager flash = plugin.getFlashEventManager();
        if (flash != null && flash.active() != null) {
            lines = lines.append(Component.newline()).append(Component.text(flash.active().label() + " x"
                    + format(flash.multiplier()) + " » " + WeekBossBar.formatRemainingTime(flash.remainingMillis()), NamedTextColor.YELLOW));
        }
        return Component.newline().append(lines).append(Component.newline());
    }

    private Component footer(Player player, boolean pack) {
        Faction faction = plugin.getFactionManager().getFactionOf(player.getUniqueId());
        Component line = Component.empty();
        if (faction != null) {
            int rank = plugin.getRankingService().factionRank(faction.id(), RankingService.Mode.WEEKLY);
            Component rankPart = pack && rank <= 3
                    ? Component.text("  ").append(Glyphs.medal(rank)).append(Component.text("  "))
                    : Component.text("  #" + rank + "  ", NamedTextColor.GRAY);
            Component money = pack
                    ? Component.text("  ").append(Glyphs.icon(Glyphs.GEM)).append(Component.text(" " + faction.bixbiteBalance(), NamedTextColor.RED))
                    : Component.text("  " + faction.bixbiteBalance() + " Bixbite", NamedTextColor.RED);
            line = Component.text(faction.displayName(), faction.parseColor())
                    .append(rankPart)
                    .append(Component.text(faction.weeklyPoints() + " pts", NamedTextColor.WHITE))
                    .append(money);
        }
        return Component.newline().append(line).append(Component.newline())
                .append(Component.text(Bukkit.getOnlinePlayers().size() + " en ligne", NamedTextColor.DARK_GRAY))
                .append(Component.newline());
    }

    private static String format(double value) {
        return value == Math.floor(value) ? String.valueOf((long) value) : String.valueOf(value);
    }
}
