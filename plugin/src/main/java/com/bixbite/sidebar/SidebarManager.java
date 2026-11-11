package com.bixbite.sidebar;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.PlayerData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Gestionnaire global des scoreboards et du rafraîchissement périodique de la sidebar. */
public final class SidebarManager {

    public static final int MAX_SIDEBAR_LINES = 15;

    private final BixbitePlugin plugin;
    private final Map<UUID, PlayerSidebar> sidebars = new ConcurrentHashMap<>();
    private BukkitTask updateTask;

    public SidebarManager(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    /** Démarre (ou redémarre au reload) la tâche périodique et reconstruit les sidebars des joueurs en ligne. */
    public void start() {
        stop();
        validateSidebarLines();
        long intervalTicks = Math.max(1L, plugin.getConfig().getLong("sidebar.update-interval-ticks", 20L));
        this.updateTask = Bukkit.getScheduler().runTaskTimer(plugin, this::updateAll, intervalTicks, intervalTicks);
        for (Player player : Bukkit.getOnlinePlayers()) {
            initPlayer(player);
        }
    }

    /** Arrête la tâche périodique. */
    public void stop() {
        if (updateTask != null) {
            updateTask.cancel();
            updateTask = null;
        }
        for (PlayerSidebar sb : sidebars.values()) {
            sb.destroy();
        }
        sidebars.clear();
    }

    /** Initialise la sidebar d'un joueur à la connexion. */
    public void initPlayer(Player player) {
        if (!plugin.getConfig().getBoolean("sidebar.enabled", true)) {
            return;
        }

        PlayerSidebar sb = new PlayerSidebar(player);
        sidebars.put(player.getUniqueId(), sb);

        PlayerData pd = plugin.getFactionManager().getPlayerData(player.getUniqueId());
        boolean visible = pd == null || pd.isSidebarVisible();

        if (visible) {
            player.setScoreboard(sb.scoreboard());
            sb.update();
        } else {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
    }

    /** Nettoie la sidebar d'un joueur à la déconnexion. */
    public void removePlayer(Player player) {
        PlayerSidebar sb = sidebars.remove(player.getUniqueId());
        if (sb != null) {
            sb.destroy();
        }
    }

    /** Met à jour immédiatement la sidebar d'un joueur (ex: changement de faction ou de rôle). */
    public void update(Player player) {
        if (player == null || !player.isOnline()) return;

        PlayerSidebar sb = sidebars.get(player.getUniqueId());
        PlayerData pd = plugin.getFactionManager().getPlayerData(player.getUniqueId());

        boolean visible = pd == null || pd.isSidebarVisible();
        if (sb != null && visible) {
            sb.update();
        }
    }

    /** Met à jour les sidebars de tous les joueurs en ligne. */
    public void updateAll() {
        if (!plugin.getConfig().getBoolean("sidebar.enabled", true)) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            update(player);
        }
    }

    /** Active ou désactive la sidebar pour un joueur (/sidebar). */
    public void toggle(Player player) {
        PlayerData pd = plugin.getFactionManager().getOrCreatePlayerData(player.getUniqueId(), player.getName());
        boolean newHiddenState = !pd.isSidebarHidden(); // inverse l'état
        pd.setSidebarHidden(newHiddenState);

        PlayerSidebar sb = sidebars.computeIfAbsent(player.getUniqueId(), id -> new PlayerSidebar(player));

        if (!newHiddenState) {
            player.setScoreboard(sb.scoreboard());
            sb.update();
            player.sendMessage(Component.text("Sidebar affichée.", NamedTextColor.GREEN));
        } else {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
            player.sendMessage(Component.text("Sidebar masquée.", NamedTextColor.RED));
        }

        plugin.getJsonStorage().saveAsynchronously(plugin.getFactionManager().createSnapshot());
    }

    /** Avertit si sidebar.lines dépasse la limite ; PlayerSidebar ne rend alors que les 15 premières lignes. */
    public void validateSidebarLines() {
        int configured = plugin.getConfig().getStringList("sidebar.lines").size();
        if (configured > MAX_SIDEBAR_LINES) {
            plugin.getLogger().warning("sidebar.lines contient " + configured + " lignes, mais Minecraft en affiche "
                    + MAX_SIDEBAR_LINES + " au maximum (lignes vides comprises). Seules les " + MAX_SIDEBAR_LINES
                    + " premières seront affichées : raccourcissez sidebar.lines dans config.yml.");
        }
    }
}
