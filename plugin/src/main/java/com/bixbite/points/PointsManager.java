package com.bixbite.points;

import com.bixbite.BixbitePlugin;
import com.bixbite.manager.FactionManager;
import com.bixbite.model.Faction;
import com.bixbite.model.FactionMember;
import com.bixbite.model.PlayerData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Porte d'entrée unique pour l'attribution et le retrait des points. */
public final class PointsManager {

    private final BixbitePlugin plugin;
    private final BlockPointsConfig blockPointsConfig;
    private final Map<UUID, Integer> actionbarBuffer = new ConcurrentHashMap<>();
    private BukkitTask actionbarTask;
    private double globalMultiplier = 1.0; // Point d'extension pour la Phase 7

    public PointsManager(BixbitePlugin plugin) {
        this.plugin = plugin;
        this.blockPointsConfig = new BlockPointsConfig(plugin);
    }

    public BlockPointsConfig getBlockPointsConfig() {
        return blockPointsConfig;
    }

    /** Démarre la tâche de regroupement de l'actionbar (environ 1 seconde). */
    public void start() {
        stop();
        this.actionbarTask = Bukkit.getScheduler().runTaskTimer(plugin, this::flushActionbar, 20L, 20L);
    }

    /** Arrête la tâche. */
    public void stop() {
        if (actionbarTask != null) {
            actionbarTask.cancel();
            actionbarTask = null;
        }
        actionbarBuffer.clear();
    }

    public double getGlobalMultiplier() {
        return globalMultiplier;
    }

    public void setGlobalMultiplier(double globalMultiplier) {
        this.globalMultiplier = Math.max(0.0, globalMultiplier);
    }

    /** Porte d'entrée unique avec joueur connecté. */
    public void award(Player player, int baseAmount, PointsReason reason) {
        Objects.requireNonNull(player, "player");
        award(player.getUniqueId(), baseAmount, reason);
    }

    /** Porte d'entrée unique avec UUID. */
    public synchronized void award(UUID playerId, int baseAmount, PointsReason reason) {
        if (baseAmount == 0) {
            return;
        }

        FactionManager fm = plugin.getFactionManager();
        PlayerData player = fm.getPlayerData(playerId);
        if (player == null) {
            Player online = Bukkit.getPlayer(playerId);
            if (online != null) {
                player = fm.getOrCreatePlayerData(playerId, online.getName());
            } else {
                return;
            }
        }

        Faction faction = fm.getFactionOf(playerId);

        if (baseAmount > 0) {
            double flash = plugin.getFlashEventManager() != null ? plugin.getFlashEventManager().multiplierFor(reason) : 1.0;
            int actualGain = (int) Math.round(baseAmount * globalMultiplier * flash);
            player.addWeeklyPoints(actualGain);
            player.addTotalPoints(actualGain);

            if (faction != null) {
                faction.addWeeklyPoints(actualGain);
                faction.addTotalPoints(actualGain);
                FactionMember member = faction.getMember(playerId);
                if (member != null) {
                    member.addWeeklyContribution(actualGain);
                }
            }

            bufferActionbar(playerId, actualGain);
            if (plugin.getTitleManager() != null) {
                plugin.getTitleManager().checkLegend(player);
            }
        } else {
            // Perte de points (mort, pénalité)
            long newPlayerWeekly = Math.max(0L, player.weeklyPoints() + baseAmount);
            player.setWeeklyPoints(newPlayerWeekly);
            // Les points cumulés ne baissent JAMAIS

            if (faction != null) {
                long newFactionWeekly = Math.max(0L, faction.weeklyPoints() + baseAmount);
                faction.setWeeklyPoints(newFactionWeekly);
            }

            bufferActionbar(playerId, baseAmount);
        }

        // Rafraîchissement de la sidebar
        Player online = Bukkit.getPlayer(playerId);
        if (online != null && online.isOnline()) {
            plugin.getSidebarManager().update(online);
        }

        // Sauvegarde regroupée (au plus une écriture toutes les storage.flush-seconds)
        plugin.getSaveScheduler().markDirty();
        plugin.getRankingService().invalidate();
    }

    /** Définit directement les points de la semaine d'un joueur (ex: commande admin). */
    public synchronized void setWeeklyPoints(UUID playerId, long amount) {
        FactionManager fm = plugin.getFactionManager();
        PlayerData player = fm.getPlayerData(playerId);
        if (player == null) return;

        long cleanAmount = Math.max(0L, amount);
        long diff = cleanAmount - player.weeklyPoints();
        player.setWeeklyPoints(cleanAmount);
        if (diff > 0) {
            player.addTotalPoints(diff);
        }

        Faction faction = fm.getFactionOf(playerId);
        if (faction != null) {
            faction.setWeeklyPoints(Math.max(0L, faction.weeklyPoints() + diff));
            if (diff > 0) {
                faction.addTotalPoints(diff);
                FactionMember member = faction.getMember(playerId);
                if (member != null) {
                    member.setWeeklyContribution(member.weeklyContribution() + diff);
                }
            }
        }

        Player online = Bukkit.getPlayer(playerId);
        if (online != null && online.isOnline()) {
            plugin.getSidebarManager().update(online);
        }
        plugin.getSaveScheduler().markDirty();
        plugin.getRankingService().invalidate();
    }

    private void bufferActionbar(UUID playerId, int delta) {
        actionbarBuffer.merge(playerId, delta, Integer::sum);
    }

    /** Envoie le gain groupé de la seconde écoulée dans l'Actionbar. */
    private void flushActionbar() {
        if (actionbarBuffer.isEmpty()) {
            return;
        }

        for (Map.Entry<UUID, Integer> entry : actionbarBuffer.entrySet()) {
            UUID id = entry.getKey();
            int totalDelta = entry.getValue();

            if (totalDelta == 0) continue;

            Player player = Bukkit.getPlayer(id);
            if (player != null && player.isOnline()) {
                Component message;
                if (totalDelta > 0) {
                    message = Component.text("+" + totalDelta + " points", NamedTextColor.GREEN);
                } else {
                    message = Component.text(totalDelta + " points", NamedTextColor.RED);
                }
                player.sendActionBar(message);
            }
        }

        actionbarBuffer.clear();
    }
}
