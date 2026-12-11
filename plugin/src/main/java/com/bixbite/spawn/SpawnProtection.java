package com.bixbite.spawn;

import com.bixbite.BixbitePlugin;
import com.bixbite.cosmetic.PackSounds;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;

/**
 * Protection du spawn survie (carré de spawn.protection-radius autour du kiosque, toute la hauteur) : ni pose ni
 * casse, ni seaux, ni usage des blocs (le socle du dé reste cliquable), ni explosion, feu, coulée, piston ou mob qui
 * modifie un bloc, pas de PvP, pas de monstres qui y apparaissent. Les OP en créatif peuvent construire.
 */
final class SpawnProtection implements Listener {

    private final BixbitePlugin plugin;
    private final SpawnPoint spawn;

    SpawnProtection(BixbitePlugin plugin, SpawnPoint spawn) {
        this.plugin = plugin;
        this.spawn = spawn;
    }

    private boolean denied(Player player, Location location) {
        if (!spawn.isProtected(location) || (player.isOp() && player.getGameMode() == GameMode.CREATIVE)) {
            return false;
        }
        player.sendActionBar(Component.text("Le spawn est protégé.", NamedTextColor.RED));
        PackSounds.DENY.play(player, 0.5f, 1f);
        return true;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (denied(event.getPlayer(), event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (denied(event.getPlayer(), event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        if (denied(event.getPlayer(), event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        if (denied(event.getPlayer(), event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (block == null || !spawn.isProtected(block.getLocation())) {
            return;
        }
        Player player = event.getPlayer();
        if (player.isOp() && player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        if (event.getAction() == Action.PHYSICAL) {
            event.setCancelled(true); // piétinement, plaques
        } else if (event.getAction() == Action.RIGHT_CLICK_BLOCK && block.getType().isInteractable()
                && !block.getType().name().endsWith("_STAIRS")) {
            event.setUseInteractedBlock(Event.Result.DENY);
        } else if (event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getItem() != null
                && !event.getItem().getType().isEdible()) {
            event.setUseItemInHand(Event.Result.DENY); // briquet, seau, graines, os...
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPvp(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player && spawn.isProtected(event.getEntity().getLocation())
                && com.bixbite.pvp.PvpDamage.attacker(event.getDamager()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHanging(HangingBreakByEntityEvent event) {
        if (spawn.isProtected(event.getEntity().getLocation())
                && !(event.getRemover() instanceof Player p && p.isOp() && p.getGameMode() == GameMode.CREATIVE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(block -> spawn.isProtected(block.getLocation()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(block -> spawn.isProtected(block.getLocation()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        if (spawn.isProtected(event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent event) {
        if (spawn.isProtected(event.getBlock().getLocation())
                && !(event.getPlayer() != null && event.getPlayer().isOp() && event.getPlayer().getGameMode() == GameMode.CREATIVE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent event) {
        if (spawn.isProtected(event.getBlock().getLocation()) && event.getNewState().getType().name().contains("FIRE")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFlow(BlockFromToEvent event) {
        if (spawn.isProtected(event.getToBlock().getLocation()) && !spawn.isProtected(event.getBlock().getLocation())) {
            event.setCancelled(true); // rien ne coule dans le spawn depuis l'extérieur
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(b -> spawn.isProtected(b.getLocation()))
                || spawn.isProtected(event.getBlock().getRelative(event.getDirection()).getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(b -> spawn.isProtected(b.getLocation()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        if (!(event.getEntity() instanceof Player) && spawn.isProtected(event.getBlock().getLocation())) {
            event.setCancelled(true); // endermen, ravageurs, wither...
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMonsterSpawn(CreatureSpawnEvent event) {
        if (event.getEntity() instanceof Monster && event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.CUSTOM
                && event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.SPAWNER_EGG
                && event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.COMMAND
                && spawn.isProtected(event.getLocation())) {
            event.setCancelled(true);
        }
    }
}
