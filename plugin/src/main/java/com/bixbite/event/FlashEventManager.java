package com.bixbite.event;

import com.bixbite.BixbitePlugin;
import com.bixbite.points.PointsReason;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Événements éclair : toutes les flash-events.interval-minutes, une source de points (blocs, monstres ou joueurs)
 * rapporte xmultiplier pendant duration-minutes. Pas pendant la fenêtre x2 de fin de semaine. Non persisté.
 * Le bonus est appliqué dans PointsManager.award() (seule porte d'entrée), via multiplierFor().
 */
public final class FlashEventManager {

    /** Les trois événements possibles et la raison de points qu'ils boostent. */
    public enum Kind {
        GOLD_RUSH("Ruée vers la mine", PointsReason.BLOCK_BREAK),
        HUNT("Grande chasse", PointsReason.MOB_KILL),
        BLOODLUST("Soif de sang", PointsReason.PLAYER_KILL);

        private final String label;
        private final PointsReason reason;

        Kind(String label, PointsReason reason) {
            this.label = label;
            this.reason = reason;
        }

        public String label() {
            return label;
        }
    }

    private final BixbitePlugin plugin;
    private BukkitTask task;
    private Kind active;
    private long endsAt;
    private long nextAt;

    public FlashEventManager(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        nextAt = System.currentTimeMillis() + intervalMillis();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        active = null;
    }

    public Kind active() {
        return active;
    }

    public double multiplier() {
        return Math.max(1.0, plugin.getConfig().getDouble("flash-events.multiplier", 2.0));
    }

    public long remainingMillis() {
        return Math.max(0L, endsAt - System.currentTimeMillis());
    }

    /** Multiplicateur à appliquer à un gain de cette raison (1.0 hors événement). */
    public double multiplierFor(PointsReason reason) {
        return active != null && active.reason == reason ? multiplier() : 1.0;
    }

    /** Lance un événement immédiatement (commande admin) ; kind null = au hasard. */
    public Kind startEvent(Kind kind) {
        Kind chosen = kind != null ? kind : Kind.values()[ThreadLocalRandom.current().nextInt(Kind.values().length)];
        active = chosen;
        endsAt = System.currentTimeMillis() + Math.max(1L, plugin.getConfig().getLong("flash-events.duration-minutes", 3L)) * 60_000L;
        Component title = Component.text(chosen.label(), NamedTextColor.GOLD, TextDecoration.BOLD);
        Component subtitle = Component.text(description(chosen) + " x" + (long) multiplier() + " pendant "
                + plugin.getConfig().getLong("flash-events.duration-minutes", 3L) + " min", NamedTextColor.YELLOW);
        for (Player player : Bukkit.getOnlinePlayers()) {
            com.bixbite.cosmetic.TitleFont.showTitle(player, Title.title(title, subtitle, Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofMillis(700))));
            com.bixbite.cosmetic.TitleFont.send(player, Component.text("Événement : ", NamedTextColor.GOLD).append(title).append(Component.text(" » ", NamedTextColor.DARK_GRAY)).append(subtitle));
            com.bixbite.cosmetic.PackSounds.FANFARE.play(player, 0.7f, 1f);
        }
        return chosen;
    }

    private void tick() {
        long now = System.currentTimeMillis();
        if (active != null) {
            if (now >= endsAt) {
                Component end = Component.text("Fin de l'événement " + active.label() + ".", NamedTextColor.GRAY);
                Bukkit.getOnlinePlayers().forEach(p -> p.sendMessage(end));
                active = null;
                nextAt = now + intervalMillis();
            }
            return;
        }
        if (!plugin.getConfig().getBoolean("flash-events.enabled", true) || now < nextAt) {
            return;
        }
        boolean doubleWindow = plugin.getWeekManager() != null && plugin.getWeekManager().getDoublePoints().isActive();
        if (doubleWindow || Bukkit.getOnlinePlayers().isEmpty()) {
            nextAt = now + 60_000L;
            return;
        }
        startEvent(null);
    }

    private long intervalMillis() {
        return Math.max(1L, plugin.getConfig().getLong("flash-events.interval-minutes", 8L)) * 60_000L;
    }

    private static String description(Kind kind) {
        return switch (kind) {
            case GOLD_RUSH -> "Blocs minés";
            case HUNT -> "Monstres tués";
            case BLOODLUST -> "Joueurs éliminés";
        };
    }

    /** Noms acceptés par la commande admin. */
    public static List<String> kindNames() {
        return List.of("mine", "chasse", "sang");
    }

    public static Kind parse(String name) {
        return switch (name.toLowerCase(java.util.Locale.ROOT)) {
            case "mine" -> Kind.GOLD_RUSH;
            case "chasse" -> Kind.HUNT;
            case "sang" -> Kind.BLOODLUST;
            default -> null;
        };
    }
}
