package com.bixbite.cosmetic.border;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;

/**
 * Contours des territoires et des zones, visibles par chaque joueur autour de lui, dans le style qu'il a
 * choisi (/contours, sauvegardé dans PlayerData) ou à défaut borders.style.
 */
public final class BorderRenderer implements Listener {

    private final BixbitePlugin plugin;
    private final BorderShapes shapes;
    private final CurtainStyle curtain = new CurtainStyle();
    private final GroundStyle ground = new GroundStyle();
    private final GlassStyle glass = new GlassStyle();
    private final RuneStyle runes = new RuneStyle();
    private final SpiritStyle spirits = new SpiritStyle();
    private AuraStyle aura;
    private final FakeBlocks fakeBlocks = new FakeBlocks();
    private BukkitTask task;
    private long tick;
    /** Joueurs dont les contours sont suspendus (animation de revendication) : fin, en ticks de ce rendu. */
    private final java.util.Map<java.util.UUID, Long> pausedUntil = new java.util.HashMap<>();

    public BorderRenderer(BixbitePlugin plugin) {
        this.plugin = plugin;
        this.shapes = new BorderShapes(plugin);
    }

    public void start() {
        stop();
        if (!plugin.getConfig().getBoolean("borders.enabled", true)) {
            return;
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 5L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        HandlerList.unregisterAll(this);
        fakeBlocks.clearAll();
        if (aura != null) {
            aura.clearAll();
        }
    }

    public boolean isEnabled() {
        return task != null;
    }

    public BorderStyle defaultStyle() {
        BorderStyle configured = BorderStyle.parse(plugin.getConfig().getString("borders.style", "particules"));
        return configured != null ? configured : BorderStyle.PARTICULES;
    }

    public BorderStyle styleOf(Player player) {
        PlayerData data = plugin.getFactionManager().getPlayerData(player.getUniqueId());
        BorderStyle chosen = data != null ? BorderStyle.parse(data.borderStyle()) : null;
        return chosen != null ? chosen : defaultStyle();
    }

    public void setStyle(Player player, BorderStyle style) {
        PlayerData data = plugin.getFactionManager().getOrCreatePlayerData(player.getUniqueId(), player.getName());
        data.setBorderStyle(style.id());
        plugin.getSaveScheduler().markDirty();
        draw(player, style);
    }

    /** Suspend les contours de ce joueur pendant ticks (le rendu tourne toutes les 5 ticks). */
    public void pause(java.util.UUID playerId, long ticks) {
        pausedUntil.put(playerId, tick + ticks / 5 + 1);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pausedUntil.remove(event.getPlayer().getUniqueId());
        fakeBlocks.forget(event.getPlayer().getUniqueId());
        aura().clear(event.getPlayer());
    }

    private void tick() {
        tick++;
        if (tick % 2 != 0) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            Long until = pausedUntil.get(player.getUniqueId());
            if (until != null) {
                if (until > tick) {
                    continue;
                }
                pausedUntil.remove(player.getUniqueId());
            }
            draw(player, styleOf(player));
        }
    }

    private AuraStyle aura() {
        if (aura == null) {
            aura = new AuraStyle(plugin);
        }
        return aura;
    }

    private void draw(Player player, BorderStyle style) {
        if (!com.bixbite.cosmetic.Glyphs.enabled(player)) {
            // styles du pack : repli sur leur équivalent sans pack
            style = switch (style) {
                case RUNES -> BorderStyle.SOL;
                case ESPRITS, AURA -> BorderStyle.PARTICULES;
                default -> style;
            };
        }
        if (style != BorderStyle.AURA) {
            aura().clear(player);
        }
        if (style == BorderStyle.AUCUN) {
            fakeBlocks.clear(player);
            return;
        }
        List<BorderPoint> points = shapes.around(player.getLocation());
        switch (style) {
            case AURA -> {
                fakeBlocks.clear(player);
                aura().show(player, points);
            }
            case RUNES -> fakeBlocks.show(player, runes.blocks(player, points));
            case ESPRITS -> {
                fakeBlocks.clear(player);
                spirits.draw(player, points, tick);
            }
            case SOL -> fakeBlocks.show(player, ground.blocks(player, points));
            case VERRE -> fakeBlocks.show(player, glass.blocks(player, points));
            default -> {
                fakeBlocks.clear(player);
                curtain.draw(player, points, tick);
            }
        }
    }
}
