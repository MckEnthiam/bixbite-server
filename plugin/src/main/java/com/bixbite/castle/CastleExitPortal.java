package com.bixbite.castle;

import com.bixbite.BixbitePlugin;
import com.bixbite.cosmetic.Glyphs;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Sortie stylisée des châteaux : arche de portail du pack (obsidienne pleureuse, custom_model_data 1) posée sur la
 * station, visible seulement des joueurs qui ont le pack ; les autres voient le bloc d'obsidienne seul. Clic sur
 * l'arche (entité Interaction) ou sur le bloc : sortie. Entités non persistantes, recréées quand le chunk est chargé.
 */
final class CastleExitPortal implements Listener {

    private static final float SCALE = 2f;

    private record Pair(ItemDisplay display, Interaction hitbox) {
        boolean valid() {
            return display.isValid() && hitbox.isValid();
        }

        void remove() {
            display.remove();
            hitbox.remove();
        }
    }

    private final BixbitePlugin plugin;
    private final CastleManager castles;
    private final Map<Location, Pair> portals = new HashMap<>();
    private BukkitTask task;

    CastleExitPortal(BixbitePlugin plugin, CastleManager castles) {
        this.plugin = plugin;
        this.castles = castles;
    }

    void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40L, 20L);
    }

    void stop() {
        if (task != null) {
            task.cancel();
        }
        portals.values().forEach(Pair::remove);
        portals.clear();
    }

    private void tick() {
        Map<Location, Boolean> wanted = new HashMap<>();
        for (Location station : castles.exitStations()) {
            wanted.put(station, station.getWorld().isChunkLoaded(station.getBlockX() >> 4, station.getBlockZ() >> 4));
        }
        for (Iterator<Map.Entry<Location, Pair>> it = portals.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Location, Pair> entry = it.next();
            if (!Boolean.TRUE.equals(wanted.get(entry.getKey())) || !entry.getValue().valid()
                    || entry.getKey().getBlock().getType() != Material.CRYING_OBSIDIAN) {
                entry.getValue().remove();
                it.remove();
            }
        }
        for (Map.Entry<Location, Boolean> entry : wanted.entrySet()) {
            Location station = entry.getKey();
            if (entry.getValue() && !portals.containsKey(station) && station.getBlock().getType() == Material.CRYING_OBSIDIAN) {
                portals.put(station, spawn(station));
            }
        }
        for (Map.Entry<Location, Pair> entry : portals.entrySet()) {
            Location center = entry.getKey().clone().add(0.5, 2.5, 0.5);
            for (Player player : center.getNearbyPlayers(48)) {
                if (Glyphs.enabled(player)) {
                    player.showEntity(plugin, entry.getValue().display());
                } else {
                    player.hideEntity(plugin, entry.getValue().display());
                }
            }
            center.getWorld().spawnParticle(Particle.REVERSE_PORTAL, center, 6, 0.5, 0.8, 0.1, 0.02);
        }
    }

    private Pair spawn(Location station) {
        ItemStack item = new ItemStack(Material.CRYING_OBSIDIAN);
        item.editMeta(meta -> meta.setCustomModelData(1));
        Location at = station.clone().add(0.5, 2.0, 0.5);
        ItemDisplay display = station.getWorld().spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setVisibleByDefault(false);
            d.setItemStack(item);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(SCALE, SCALE, SCALE), new Quaternionf()));
        });
        Interaction hitbox = station.getWorld().spawn(station.clone().add(0.5, 1, 0.5), Interaction.class, i -> {
            i.setPersistent(false);
            i.setInteractionWidth(3f);
            i.setInteractionHeight(3.2f);
            i.setResponsive(true);
        });
        return new Pair(display, hitbox);
    }

    @EventHandler
    public void onClick(PlayerInteractEntityEvent event) {
        for (Pair pair : portals.values()) {
            if (pair.hitbox().equals(event.getRightClicked())) {
                event.setCancelled(true);
                if (!com.bixbite.auth.AuthManager.locked(event.getPlayer())) {
                    castles.exit(event.getPlayer());
                }
                return;
            }
        }
    }
}
