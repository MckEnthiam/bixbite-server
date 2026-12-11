package com.bixbite.mission;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Faction;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

/** Fait progresser les missions de minage et de combat (zones et largages appellent MissionManager directement). */
public final class MissionListener implements Listener {

    private final BixbitePlugin plugin;

    public MissionListener(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (com.bixbite.lucky.LuckyWorld.isLucky(event.getBlock().getWorld())) {
            return; // mini-jeu Lucky Island : hors économie et règles de survie
        }
        Material type = event.getBlock().getType();
        if (event.getPlayer().getGameMode() == GameMode.SURVIVAL
                && (type.name().endsWith("_ORE") || type == Material.ANCIENT_DEBRIS)) {
            plugin.getMissionManager().progress(event.getPlayer().getUniqueId(), MissionType.MINE_ORES, 1);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onMobDeath(EntityDeathEvent event) {
        if (com.bixbite.lucky.LuckyWorld.isLucky(event.getEntity().getWorld())) {
            return; // mini-jeu Lucky Island : hors économie et règles de survie
        }
        Player killer = event.getEntity().getKiller();
        if (killer != null && !(event.getEntity() instanceof Player) && event.getEntity() instanceof Enemy) {
            plugin.getMissionManager().progress(killer.getUniqueId(), MissionType.KILL_MOBS, 1);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (com.bixbite.lucky.LuckyWorld.isLucky(event.getEntity().getWorld())) {
            return; // mini-jeu Lucky Island : hors économie et règles de survie
        }
        Player victim = event.getPlayer();
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim)) {
            return;
        }
        Faction killerFaction = plugin.getFactionManager().getFactionOf(killer.getUniqueId());
        Faction victimFaction = plugin.getFactionManager().getFactionOf(victim.getUniqueId());
        if (killerFaction != null && (victimFaction == null || !victimFaction.id().equals(killerFaction.id()))) {
            plugin.getMissionManager().progress(killerFaction, MissionType.KILL_PLAYERS, 1);
        }
    }
}
