package com.bixbite.pvp;

import com.bixbite.BixbitePlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Combat log : un coup entre deux joueurs les marque « en combat » pendant combat.tag-seconds (15).
 * Se déconnecter en combat tue le joueur (il lâche son stuff). En combat : pas de téléportation.
 * En mémoire seulement.
 */
public final class CombatTagManager implements Listener {

    private final BixbitePlugin plugin;
    private final Map<UUID, Long> taggedUntil = new HashMap<>();
    private BukkitTask task;

    public CombatTagManager(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        taggedUntil.clear();
    }

    public boolean isTagged(Player player) {
        Long until = taggedUntil.get(player.getUniqueId());
        return until != null && until > System.currentTimeMillis();
    }

    public long secondsLeft(Player player) {
        Long until = taggedUntil.get(player.getUniqueId());
        return until == null ? 0 : Math.max(0, (until - System.currentTimeMillis() + 999) / 1000);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (com.bixbite.lucky.LuckyWorld.isLucky(event.getEntity().getWorld())) {
            return; // mini-jeu Lucky Island : hors économie et règles de survie
        }
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = PvpDamage.attacker(event.getDamager());
        if (attacker == null || attacker.equals(victim)) {
            return;
        }
        long until = System.currentTimeMillis() + Math.max(1, plugin.getConfig().getInt("combat.tag-seconds", 15)) * 1000L;
        for (Player player : new Player[]{attacker, victim}) {
            if (!isTagged(player)) {
                player.sendMessage(Component.text("Vous êtes en combat : ne vous déconnectez pas.", NamedTextColor.RED));
            }
            taggedUntil.put(player.getUniqueId(), until);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        if (isTagged(player) && !player.isDead()) {
            taggedUntil.remove(player.getUniqueId());
            player.setHealth(0.0);
            Component message = Component.text(player.getName() + " s'est déconnecté en plein combat et y a laissé la vie.", NamedTextColor.GRAY);
            Bukkit.getOnlinePlayers().forEach(p -> p.sendMessage(message));
        }
        taggedUntil.remove(player.getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        taggedUntil.remove(event.getPlayer().getUniqueId());
    }

    private void tick() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, Long>> it = taggedUntil.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> entry = it.next();
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null) {
                it.remove();
            } else if (entry.getValue() <= now) {
                it.remove();
                player.sendActionBar(Component.text("Vous n'êtes plus en combat.", NamedTextColor.GREEN));
            } else {
                player.sendActionBar(Component.text("En combat : " + secondsLeft(player) + " s", NamedTextColor.RED));
            }
        }
    }
}
