package com.bixbite.teleport;

import com.bixbite.BixbitePlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Délai avant téléportation (tp.warmup-seconds, 0 = immédiat) : annulé si le joueur bouge d'un bloc ou prend
 * des dégâts, pour qu'on ne puisse pas fuir un combat. Ce n'est pas un temps de recharge : on peut relancer aussitôt.
 */
public final class TeleportWarmup implements Listener {

    private record Pending(BukkitTask task, Location start) {
    }

    private final BixbitePlugin plugin;
    private final Map<UUID, Pending> pending = new HashMap<>();

    public TeleportWarmup(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    /** Destination calculée à la fin du délai (le joueur visité a pu bouger) ; null = annulé. */
    public void start(Player player, Supplier<Location> destination, String label) {
        cancel(player, null);
        com.bixbite.pvp.CombatTagManager combat = plugin.getCombatTagManager();
        if (combat != null && combat.isTagged(player)) {
            player.sendMessage(Component.text("Pas de téléportation en combat (encore " + combat.secondsLeft(player) + " s).", NamedTextColor.RED));
            return;
        }
        int seconds = Math.max(0, plugin.getConfig().getInt("tp.warmup-seconds", 3));
        if (seconds == 0) {
            teleport(player, destination, label);
            return;
        }
        int total = seconds * 20;
        int[] elapsed = {0};
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (elapsed[0] >= total) {
                pending.remove(player.getUniqueId()).task().cancel();
                teleport(player, destination, label);
                return;
            }
            TeleportEffects.swirl(player, elapsed[0], (double) elapsed[0] / total);
            if (elapsed[0] % 20 == 0) {
                int left = (total - elapsed[0]) / 20;
                player.sendActionBar(Component.text("Téléportation dans " + left + " s, ne bougez pas", NamedTextColor.GOLD));
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.6f, 1.2f + 0.2f * (seconds - left));
            }
            elapsed[0] += 2;
        }, 0L, 2L);
        pending.put(player.getUniqueId(), new Pending(task, player.getLocation()));
    }

    /** Téléportation immédiate avec l'animation de départ et d'arrivée (portail du lobby). */
    public void now(Player player, Location destination, String label) {
        cancel(player, null);
        teleport(player, () -> destination, label);
    }

    private void teleport(Player player, Supplier<Location> destination, String label) {
        Location target = destination.get();
        if (target == null || !player.isOnline()) {
            player.sendMessage(Component.text("Téléportation annulée : destination introuvable.", NamedTextColor.RED));
            return;
        }
        TeleportEffects.beam(player.getLocation());
        player.teleport(target);
        TeleportEffects.arrive(player);
        player.sendActionBar(Component.text("Téléporté : " + label, NamedTextColor.GREEN));
    }

    private void cancel(Player player, String reason) {
        Pending p = pending.remove(player.getUniqueId());
        if (p != null) {
            p.task().cancel();
            if (reason != null) {
                player.sendActionBar(Component.text("Téléportation annulée : " + reason, NamedTextColor.RED));
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Pending p = pending.get(event.getPlayer().getUniqueId());
        if (p != null && event.getTo().getBlock() != null && !sameBlock(p.start(), event.getTo())) {
            cancel(event.getPlayer(), "vous avez bougé");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && pending.containsKey(player.getUniqueId())) {
            cancel(player, "vous avez pris des dégâts");
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        cancel(event.getPlayer(), null);
    }

    private static boolean sameBlock(Location a, Location b) {
        return a.getWorld().equals(b.getWorld()) && a.getBlockX() == b.getBlockX()
                && a.getBlockY() == b.getBlockY() && a.getBlockZ() == b.getBlockZ();
    }
}
