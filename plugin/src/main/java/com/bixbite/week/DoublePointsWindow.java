package com.bixbite.week;

import com.bixbite.BixbitePlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/**
 * Fenêtre de fin de semaine à points multipliés (events.double-points-minutes, events.double-points-multiplier).
 * Agit uniquement via PointsManager.setGlobalMultiplier : award() reste la seule porte d'entrée des points.
 */
public final class DoublePointsWindow {

    private final BixbitePlugin plugin;
    private boolean active;

    public DoublePointsWindow(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    /** Appelé chaque seconde par le WeekManager avec le temps restant. */
    public void update(long remainingMillis, long windowMinutes) {
        boolean shouldBeActive = windowMinutes > 0 && remainingMillis > 0 && remainingMillis <= windowMinutes * 60_000L;
        if (shouldBeActive == active) {
            return;
        }
        if (shouldBeActive) {
            activate(windowMinutes);
        } else {
            reset();
        }
    }

    /** Coupe la fenêtre (fin de semaine, reload, arrêt) et remet le multiplicateur à 1. */
    public void reset() {
        active = false;
        if (plugin.getPointsManager() != null) {
            plugin.getPointsManager().setGlobalMultiplier(1.0);
        }
    }

    public boolean isActive() {
        return active;
    }

    /** Multiplicateur configuré, borné entre 1 et 10. */
    public double multiplier() {
        double configured = plugin.getConfig().getDouble("events.double-points-multiplier", 2.0);
        return Math.max(1.0, Math.min(10.0, configured));
    }

    /** Libellé court du multiplicateur : "x2" ou "x1.5". */
    public String label() {
        double m = multiplier();
        return m == Math.rint(m) ? "x" + (long) m : "x" + m;
    }

    private void activate(long windowMinutes) {
        active = true;
        if (plugin.getPointsManager() != null) {
            plugin.getPointsManager().setGlobalMultiplier(multiplier());
        }
        String minutes = windowMinutes == 1 ? "la dernière minute" : "les " + windowMinutes + " dernières minutes";
        Component message = Component.text("Points " + label() + " pendant " + minutes + " de la semaine !",
                NamedTextColor.LIGHT_PURPLE, TextDecoration.BOLD);
        for (Player player : Bukkit.getOnlinePlayers()) {
            com.bixbite.cosmetic.TitleFont.send(player, message);
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
        }
    }
}
