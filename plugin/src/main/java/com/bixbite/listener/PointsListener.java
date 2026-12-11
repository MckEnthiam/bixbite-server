package com.bixbite.listener;

import com.bixbite.BixbitePlugin;
import com.bixbite.manager.FactionManager;
import com.bixbite.model.Faction;
import com.bixbite.points.PointsManager;
import com.bixbite.points.PointsReason;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Écoute les actions des joueurs pour l'attribution des points (minage, kills, morts). */
public final class PointsListener implements Listener {

    private final BixbitePlugin plugin;

    public PointsListener(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        if (plugin.getPointsManager() != null && plugin.getPointsManager().getBlockPointsConfig() != null) {
            plugin.getPointsManager().getBlockPointsConfig().reload();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (com.bixbite.lucky.LuckyWorld.isLucky(event.getBlock().getWorld())) {
            return; // mini-jeu Lucky Island : hors économie et règles de survie
        }
        Player player = event.getPlayer();
        if (player.getGameMode() != GameMode.SURVIVAL) {
            return;
        }

        Material mat = event.getBlock().getType();
        com.bixbite.points.BlockPointsConfig.BlockValueInfo info = plugin.getPointsManager().getBlockPointsConfig().evaluate(mat);
        if (info.points() > 0) {
            plugin.getPointsManager().award(player, info.points(), PointsReason.BLOCK_BREAK);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntityDeath(EntityDeathEvent event) {
        if (com.bixbite.lucky.LuckyWorld.isLucky(event.getEntity().getWorld())) {
            return; // mini-jeu Lucky Island : hors économie et règles de survie
        }
        LivingEntity entity = event.getEntity();
        if (entity instanceof Player) {
            return; // Traité dans onPlayerDeath
        }

        Player killer = entity.getKiller();
        if (killer == null || killer.getGameMode() != GameMode.SURVIVAL) {
            return;
        }

        // Vérification créature hostile
        if (entity instanceof Enemy || entity instanceof Monster) {
            int pts = plugin.getConfig().getInt("points.hostile-mob-kill", 1);
            if (pts > 0) {
                plugin.getPointsManager().award(killer, pts, PointsReason.MOB_KILL);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (com.bixbite.lucky.LuckyWorld.isLucky(event.getEntity().getWorld())) {
            return; // mini-jeu Lucky Island : hors économie et règles de survie
        }
        Player victim = event.getPlayer();
        PointsManager pm = plugin.getPointsManager();
        FactionManager fm = plugin.getFactionManager();

        // 1. Perte de points pour la victime (si en survie)
        if (victim.getGameMode() == GameMode.SURVIVAL) {
            int deathPenalty = plugin.getConfig().getInt("points.death", -5);
            if (deathPenalty > 0) {
                deathPenalty = -deathPenalty; // Assurer un montant négatif
            }
            if (deathPenalty < 0) {
                pm.award(victim, deathPenalty, PointsReason.DEATH);
            }
        }

        // 2. Gain pour le tueur (s'il y en a un, en survie, et pas un teamkill)
        Player killer = victim.getKiller();
        if (killer != null && !killer.getUniqueId().equals(victim.getUniqueId()) && killer.getGameMode() == GameMode.SURVIVAL) {
            Faction fKiller = fm.getFactionOf(killer.getUniqueId());
            Faction fVictim = fm.getFactionOf(victim.getUniqueId());

            boolean sameFaction = fKiller != null && fVictim != null && fKiller.id().equalsIgnoreCase(fVictim.id());
            if (!sameFaction) {
                int killReward = plugin.getConfig().getInt("points.player-kill", 10);
                if (killReward > 0) {
                    pm.award(killer, killReward, PointsReason.PLAYER_KILL);
                }
            }
        }
    }

}
