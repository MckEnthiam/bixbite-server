package com.bixbite.cosmetic.border;

import com.bixbite.BixbitePlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

/**
 * Contours des territoires et des zones, visibles par chaque joueur autour de lui.
 * Style : borders.style (sol, particules, aucun), modifiable en jeu par /bixbite borders pour comparer.
 */
public final class BorderRenderer implements Listener {

    private final BixbitePlugin plugin;
    private final BorderShapes shapes;
    private final CurtainStyle curtain = new CurtainStyle();
    private final GroundStyle ground = new GroundStyle();
    private BorderStyle style;
    private BukkitTask task;
    private long tick;

    public BorderRenderer(BixbitePlugin plugin) {
        this.plugin = plugin;
        this.shapes = new BorderShapes(plugin);
    }

    public void start() {
        stop();
        BorderStyle configured = BorderStyle.parse(plugin.getConfig().getString("borders.style", "particules"));
        style = plugin.getConfig().getBoolean("borders.enabled", true)
                ? (configured != null ? configured : BorderStyle.PARTICULES)
                : BorderStyle.AUCUN;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 5L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        HandlerList.unregisterAll(this);
        ground.clearAll();
    }

    public BorderStyle style() {
        return style;
    }

    /** Changement à chaud (non sauvegardé), pour essayer les styles en jeu. */
    public void setStyle(BorderStyle style) {
        if (this.style == BorderStyle.SOL && style != BorderStyle.SOL) {
            ground.clearAll();
        }
        this.style = style;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        ground.forget(event.getPlayer().getUniqueId());
    }

    private void tick() {
        tick++;
        if (style == BorderStyle.AUCUN) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (style == BorderStyle.SOL) {
                // Ligne au sol : 2 fois par seconde suffit (et ré-affiche un bloc factice effacé par un clic)
                if (tick % 2 == 0) {
                    ground.draw(player, shapes.around(player.getLocation()));
                }
            } else if (tick % 2 == 0) {
                curtain.draw(player, shapes.around(player.getLocation()), tick);
            }
        }
    }
}
