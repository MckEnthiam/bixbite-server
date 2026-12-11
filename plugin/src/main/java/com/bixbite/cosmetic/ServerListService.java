package com.bixbite.cosmetic;

import com.bixbite.BixbitePlugin;
import com.bixbite.event.FlashEventManager;
import com.bixbite.model.Faction;
import com.bixbite.ranking.RankingService;
import com.destroystokyo.paper.event.server.PaperServerListPingEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.CachedServerIcon;

import javax.imageio.ImageIO;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Présentation dans la liste des serveurs : icône (server-icon.png du jar, website/tools/build-pack.py),
 * deux lignes centrées (identité, puis l'actualité : boss, événement ou faction en tête) et infobulle de survol.
 * Le ping arrive hors du thread principal : tout est préparé chaque seconde sur le thread principal.
 * Texte sans pack (la liste des serveurs ne charge pas les packs).
 */
public final class ServerListService implements Listener {

    private static final int LINE_WIDTH = 270;

    private final BixbitePlugin plugin;
    private CachedServerIcon icon;
    private volatile Component motd;
    private volatile List<String> hover = List.of();
    private BukkitTask task;

    public ServerListService(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        if (!plugin.getConfig().getBoolean("server-list.enabled", true)) {
            return;
        }
        try (InputStream in = plugin.getResource("server-icon.png")) {
            icon = in != null ? Bukkit.loadServerIcon(ImageIO.read(in)) : null;
        } catch (Exception e) {
            plugin.getLogger().warning("Icône de serveur illisible : " + e.getMessage());
        }
        refresh();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::refresh, 20L, 20L);
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        HandlerList.unregisterAll(this);
    }

    @EventHandler
    public void onPing(PaperServerListPingEvent event) {
        Component current = motd;
        if (current != null) {
            event.motd(current);
        }
        if (icon != null) {
            event.setServerIcon(icon);
        }
        List<String> lines = hover;
        if (!lines.isEmpty()) {
            event.getListedPlayers().clear();
            for (String line : lines) {
                event.getListedPlayers().add(new PaperServerListPingEvent.ListedPlayerInfo(line, UUID.nameUUIDFromBytes(line.getBytes())));
            }
        }
    }

    /** Thread principal. */
    private void refresh() {
        Component first = Component.text()
                .append(Component.text("»» ", NamedTextColor.DARK_RED, TextDecoration.BOLD))
                .append(Component.text("BIXBITE", NamedTextColor.RED, TextDecoration.BOLD))
                .append(Component.text(" » ", NamedTextColor.DARK_GRAY))
                .append(Component.text("Faction Survie", NamedTextColor.GOLD))
                .append(Component.text(" (1.8 - 26.3)", NamedTextColor.GRAY))
                .build();
        motd = center(first).append(Component.newline()).append(center(news()));
        hover = hoverLines();
    }

    private Component news() {
        if (plugin.getWorldBossManager() != null && plugin.getWorldBossManager().isAlive()) {
            return framed(Component.text("LE BOSS MONDIAL EST APPARU", NamedTextColor.DARK_RED, TextDecoration.BOLD));
        }
        FlashEventManager flash = plugin.getFlashEventManager();
        if (flash != null && flash.active() != null) {
            return framed(Component.text("ÉVÉNEMENT : " + flash.active().label().toUpperCase() + " x" + (long) flash.multiplier(),
                    NamedTextColor.GOLD, TextDecoration.BOLD));
        }
        int week = plugin.getWeekManager().getState().weekNumber();
        List<Faction> ranking = plugin.getRankingService().factionRanking(RankingService.Mode.WEEKLY);
        if (!ranking.isEmpty() && ranking.getFirst().weeklyPoints() > 0) {
            Faction leader = ranking.getFirst();
            return framed(Component.text("SEMAINE " + week + " » ", NamedTextColor.YELLOW, TextDecoration.BOLD)
                    .append(Component.text(leader.displayName().toUpperCase(), leader.parseColor()))
                    .append(Component.text(" EN TÊTE", NamedTextColor.YELLOW)));
        }
        return framed(Component.text("SEMAINE " + week + " : TOUT EST À PRENDRE", NamedTextColor.YELLOW, TextDecoration.BOLD));
    }

    private static Component framed(Component inner) {
        return Component.text("✦ ", NamedTextColor.GOLD).append(inner).append(Component.text(" ✦", NamedTextColor.GOLD));
    }

    private List<String> hoverLines() {
        List<String> lines = new ArrayList<>();
        long minutes = plugin.getWeekManager().getRemainingMillis() / 60_000L;
        lines.add("Semaine " + plugin.getWeekManager().getState().weekNumber() + " : encore " + minutes + " min");
        List<Faction> ranking = plugin.getRankingService().factionRanking(RankingService.Mode.WEEKLY);
        for (int i = 0; i < Math.min(3, ranking.size()); i++) {
            lines.add((i + 1) + ". " + ranking.get(i).displayName() + " - " + ranking.get(i).weeklyPoints() + " pts");
        }
        lines.add(Bukkit.getOnlinePlayers().size() + " joueur(s) en ligne");
        return lines;
    }

    // ------------------------------------------------------------------ centrage (police par défaut, 270 px par ligne)

    private static Component center(Component line) {
        int width = width(line, false);
        int spaces = Math.max(0, (LINE_WIDTH - width) / 2 / 4);
        return Component.text(" ".repeat(spaces)).append(line);
    }

    private static int width(Component component, boolean inheritedBold) {
        TextDecoration.State state = component.decoration(TextDecoration.BOLD);
        boolean bold = state == TextDecoration.State.NOT_SET ? inheritedBold : state == TextDecoration.State.TRUE;
        int total = 0;
        if (component instanceof TextComponent text) {
            for (char c : text.content().toCharArray()) {
                total += charWidth(c) + (bold && c != ' ' ? 1 : 0);
            }
        }
        for (Component child : component.children()) {
            total += width(child, bold);
        }
        return total;
    }

    private static int charWidth(char c) {
        if (c == ' ') {
            return 4;
        }
        if ("!.,:;|i'".indexOf(c) >= 0) {
            return 2;
        }
        if ("l`".indexOf(c) >= 0) {
            return 3;
        }
        if ("It[]".indexOf(c) >= 0) {
            return 4;
        }
        if ("\"()*<>fk{}".indexOf(c) >= 0) {
            return 5;
        }
        if (c == '✦') {
            return 8;
        }
        return 6;
    }
}
