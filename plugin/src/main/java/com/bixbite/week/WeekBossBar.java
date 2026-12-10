package com.bixbite.week;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.PlayerData;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Objects;

/**
 * Gère la BossBar Adventure partagée affichant le temps restant de la semaine.
 */
public final class WeekBossBar {

    private final BixbitePlugin plugin;
    private final BossBar bossBar;
    private String lastTitleText = "";

    public WeekBossBar(BixbitePlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.bossBar = BossBar.bossBar(
                Component.text("Semaine » Initialisation...", NamedTextColor.RED),
                1.0f,
                BossBar.Color.RED,
                BossBar.Overlay.PROGRESS
        );
    }

    /** Met à jour la barre de boss (titre, progression, couleur). */
    public void update(int weekNumber, long remainingMillis, long durationMillis, boolean isWarning, boolean doublePoints) {
        float progress = 0.0f;
        if (durationMillis > 0) {
            progress = (float) Math.max(0.0, Math.min(1.0, (double) remainingMillis / (double) durationMillis));
        }
        bossBar.progress(progress);

        // Couleur : Jaune si en phase d'alerte, sinon Rouge (ou configurée)
        // Violet pendant la fenêtre de points multipliés
        bossBar.color(doublePoints ? BossBar.Color.PURPLE : isWarning ? BossBar.Color.YELLOW : BossBar.Color.RED);

        // Titre : "Semaine N » 1h42"
        String formattedTime = formatRemainingTime(remainingMillis);
        String bonus = doublePoints ? plugin.getWeekManager().getDoublePoints().label() : "";
        String titleKey = "Semaine " + weekNumber + " » " + formattedTime + bonus;

        if (!titleKey.equals(lastTitleText)) {
            this.lastTitleText = titleKey;
            Component title = Component.text("Semaine " + weekNumber, NamedTextColor.GOLD)
                    .append(Component.text(" » ", NamedTextColor.GRAY))
                    .append(Component.text(formattedTime, isWarning ? NamedTextColor.YELLOW : NamedTextColor.WHITE));
            if (doublePoints) {
                title = title.append(Component.text(" » Points " + bonus, NamedTextColor.LIGHT_PURPLE));
            }
            bossBar.name(title);
        }
    }

    /**
     * Formate le temps restant selon la spécification :
     * - Heures et minutes au-dessus d'une heure ("1h42")
     * - Minutes et secondes entre 1 et 60 minutes ("9min 30s")
     * - Secondes seules sous une minute ("45s")
     */
    public static String formatRemainingTime(long millis) {
        long totalSeconds = Math.max(0L, millis / 1000L);
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;

        if (hours > 0) {
            return hours + "h" + (minutes < 10 ? "0" + minutes : minutes);
        } else if (minutes > 0) {
            return minutes + "min " + (seconds < 10 ? "0" + seconds : seconds) + "s";
        } else {
            return seconds + "s";
        }
    }

    /** Ajoute un joueur à la bossbar s'il ne l'a pas masquée. */
    public void addPlayer(Player player) {
        if (player == null || !player.isOnline()) return;
        PlayerData pd = plugin.getFactionManager().getPlayerData(player.getUniqueId());
        if (pd == null || pd.isBossbarVisible()) {
            bossBar.addViewer(player);
        }
    }

    /** Retire un joueur de la bossbar. */
    public void removePlayer(Player player) {
        if (player != null) {
            bossBar.removeViewer(player);
        }
    }

    /** Bascule ou actualise l'affichage pour un joueur après /bossbar. */
    public void updatePlayerVisibility(Player player) {
        if (player == null || !player.isOnline()) return;
        PlayerData pd = plugin.getFactionManager().getPlayerData(player.getUniqueId());
        if (pd != null && pd.isBossbarVisible()) {
            bossBar.addViewer(player);
        } else {
            bossBar.removeViewer(player);
        }
    }

    /** Nettoie et détache tous les spectateurs lors du onDisable. */
    public void cleanup() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            bossBar.removeViewer(p);
        }
    }

    public BossBar getBossBar() {
        return bossBar;
    }
}
