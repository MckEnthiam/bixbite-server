package com.bixbite.spawn;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Saut depuis l'île du spawn : Chute lente dès qu'on tombe sous le dessus de l'île, retirée en touchant le sol
 * (ou l'eau), à la téléportation et à la déconnexion. L'effet est renouvelé tant que la chute dure.
 */
final class SpawnFall implements Listener {

    private static final int DURATION = 20 * 20;

    private final SpawnPoint spawn;
    private final Set<UUID> falling = new HashSet<>();

    SpawnFall(SpawnPoint spawn) {
        this.spawn = spawn;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!event.hasChangedPosition()) {
            return;
        }
        boolean flagged = falling.contains(player.getUniqueId());
        if (flagged) {
            if (landed(event.getTo().getBlock())) {
                stop(player);
            } else {
                PotionEffect current = player.getPotionEffect(PotionEffectType.SLOW_FALLING);
                if (current == null || current.getDuration() < DURATION / 2) {
                    give(player);
                }
            }
            return;
        }
        if (event.getTo().getY() < event.getFrom().getY() && !player.isGliding() && !player.isFlying()
                && spawn.belowIsland(event.getTo()) && freeFall(event.getTo().getBlock())) {
            falling.add(player.getUniqueId());
            give(player);
        }
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent event) {
        if (falling.contains(event.getPlayer().getUniqueId())) {
            stop(event.getPlayer());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (falling.contains(event.getPlayer().getUniqueId())) {
            stop(event.getPlayer());
        }
    }

    /** Rien de solide ni de liquide sur trois blocs sous les pieds : une vraie chute, pas une marche. */
    private static boolean freeFall(Block feet) {
        for (int k = 0; k <= 3; k++) {
            Block b = feet.getRelative(0, -k, 0);
            if (b.getType().isSolid() || b.isLiquid()) {
                return false;
            }
        }
        return true;
    }

    private static boolean landed(Block feet) {
        Block below = feet.getRelative(0, -1, 0);
        return feet.isLiquid() || below.isLiquid() || below.getType().isSolid() || feet.getType() == Material.COBWEB;
    }

    private void give(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, DURATION, 0, false, false, true));
    }

    private void stop(Player player) {
        falling.remove(player.getUniqueId());
        player.removePotionEffect(PotionEffectType.SLOW_FALLING);
    }
}
