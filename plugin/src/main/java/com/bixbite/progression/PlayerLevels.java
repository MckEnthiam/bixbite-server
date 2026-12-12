package com.bixbite.progression;

import com.bixbite.BixbitePlugin;
import com.bixbite.cosmetic.PackSounds;
import com.bixbite.cosmetic.TitleFont;
import com.bixbite.model.PlayerData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntFunction;

/**
 * Niveau individuel : tiré des points cumulés du joueur (gains positifs seulement, ceux de /top), rien de plus à
 * stocker. Niveau L atteint à player-level.points-factor x (L - 1)^2 points (20 par défaut : niveau 10 à 1620,
 * niveau 50 à 48 020). Affiché au-dessus de la tête et dans le Tab (NameTagManager), dans la sidebar
 * (<player_level>) et dans le menu des montures. Montée de niveau fêtée (titre, son, déblocages).
 */
public final class PlayerLevels {

    public static final int MAX = 100;

    private final BixbitePlugin plugin;
    private final Map<UUID, Integer> seen = new HashMap<>();
    private IntFunction<Component> unlocks = level -> null;
    private BukkitTask task;

    public PlayerLevels(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    /** Message des déblocages d'un niveau (fourni par les montures). */
    public void setUnlocks(IntFunction<Component> unlocks) {
        this.unlocks = unlocks;
    }

    public void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40L, 20L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
        }
    }

    public int level(Player player) {
        return level(plugin.getFactionManager().getOrCreatePlayerData(player.getUniqueId(), player.getName()));
    }

    public int level(PlayerData data) {
        return data == null ? 1 : levelFor(data.totalPoints());
    }

    public int levelFor(long totalPoints) {
        long k = factor();
        int level = 1 + (int) Math.floor(Math.sqrt(Math.max(0, totalPoints) / (double) k));
        return Math.min(MAX, level);
    }

    /** Points cumulés nécessaires pour atteindre ce niveau. */
    public long pointsFor(int level) {
        long n = Math.max(0, level - 1);
        return factor() * n * n;
    }

    private long factor() {
        return Math.max(1, plugin.getConfig().getLong("player-level.points-factor", 20));
    }

    private void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            int level = level(player);
            Integer before = seen.put(player.getUniqueId(), level);
            if (before != null && level > before) {
                celebrate(player, before, level);
            }
        }
        seen.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
    }

    private void celebrate(Player player, int from, int to) {
        TitleFont.showTitle(player, Title.title(Component.text("Niveau " + to, NamedTextColor.GOLD),
                Component.text("Votre niveau augmente", NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1800), Duration.ofMillis(500))));
        PackSounds.FANFARE.play(player, 0.8f, 1.3f);
        for (int level = from + 1; level <= to; level++) {
            Component unlocked = unlocks.apply(level);
            if (unlocked != null) {
                player.sendMessage(unlocked);
            }
        }
    }
}
