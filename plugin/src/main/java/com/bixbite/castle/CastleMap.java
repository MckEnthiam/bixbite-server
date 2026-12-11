package com.bixbite.castle;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Faction;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CompassMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

/**
 * Carte des châteaux (castlemap) : boussole marquée, achetée au marché. Clic droit : liste des châteaux (coordonnées,
 * distance) ; choisir un château fait pointer la boussole dessus dans le monde castle, avec la distance dans la
 * barre d'action tant qu'on la tient. Réutilisable.
 */
public final class CastleMap implements Listener {

    private final BixbitePlugin plugin;
    private final CastleManager castles;
    private final NamespacedKey mapKey;
    private final NamespacedKey targetKey;
    private BukkitTask task;

    CastleMap(BixbitePlugin plugin, CastleManager castles) {
        this.plugin = plugin;
        this.castles = castles;
        this.mapKey = new NamespacedKey(plugin, "castle_map");
        this.targetKey = new NamespacedKey(plugin, "castle_map_target");
    }

    void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::showDistances, 20L, 10L);
    }

    void stop() {
        if (task != null) {
            task.cancel();
        }
    }

    public ItemStack create() {
        ItemStack item = Items.named(Material.COMPASS, Component.text("Carte des châteaux", NamedTextColor.RED, TextDecoration.BOLD),
                Component.text("Clic droit : choisir un château", NamedTextColor.GRAY),
                Component.text("La boussole le pointe dans le monde castle.", NamedTextColor.GRAY));
        item.editMeta(meta -> {
            meta.getPersistentDataContainer().set(mapKey, PersistentDataType.BYTE, (byte) 1);
            meta.setEnchantmentGlintOverride(true);
        });
        return item;
    }

    public boolean isMap(ItemStack item) {
        return item != null && item.getType() == Material.COMPASS && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(mapKey);
    }

    @EventHandler
    public void onUse(PlayerInteractEvent event) {
        if (com.bixbite.auth.AuthManager.locked(event.getPlayer())) {
            return;
        }
        if (event.getHand() != EquipmentSlot.HAND || !isMap(event.getItem())
                || (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK)) {
            return;
        }
        event.setCancelled(true);
        new CastleMapMenu(event.getPlayer(), castles, this).open(event.getPlayer());
    }

    /** Fait pointer la carte tenue en main sur le château de cette faction. */
    void target(Player player, Faction faction) {
        ItemStack item = player.getInventory().getItemInMainHand();
        if (!isMap(item)) {
            return;
        }
        Location center = castles.center(faction);
        if (center == null) {
            return;
        }
        item.editMeta(meta -> {
            if (meta instanceof CompassMeta compass) {
                compass.setLodestone(center);
                compass.setLodestoneTracked(false);
            }
            meta.getPersistentDataContainer().set(targetKey, PersistentDataType.STRING, faction.id());
            meta.lore(java.util.List.of(
                    Component.text("Cible : château de ", NamedTextColor.GRAY).append(Component.text(faction.displayName(), faction.parseColor())),
                    Component.text(center.getBlockX() + " " + center.getBlockZ() + " (monde castle)", NamedTextColor.GRAY),
                    Component.text("Clic droit : changer de château", NamedTextColor.DARK_GRAY)));
        });
        player.closeInventory();
        player.sendMessage(Component.text("La carte pointe vers le château de ", NamedTextColor.GREEN)
                .append(Component.text(faction.displayName(), faction.parseColor()))
                .append(Component.text(" : " + center.getBlockX() + " " + center.getBlockZ() + " dans le monde castle.", NamedTextColor.GREEN)));
    }

    /** Distance au château ciblé, pour les joueurs qui tiennent la carte dans le monde castle. */
    private void showDistances() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            ItemStack item = player.getInventory().getItemInMainHand();
            if (!isMap(item) || !castles.isCastleWorld(player.getWorld())) {
                continue;
            }
            String id = item.getItemMeta().getPersistentDataContainer().get(targetKey, PersistentDataType.STRING);
            Faction faction = id != null ? plugin.getFactionManager().getFaction(id) : null;
            Location center = faction != null ? castles.center(faction) : null;
            if (center == null) {
                player.sendActionBar(Component.text("Clic droit pour choisir un château", NamedTextColor.GRAY));
                continue;
            }
            long distance = Math.round(Math.hypot(center.getX() - player.getX(), center.getZ() - player.getZ()));
            player.sendActionBar(Component.text("Château de " + faction.displayName(), faction.parseColor())
                    .append(Component.text(" : " + distance + " blocs", NamedTextColor.GRAY)));
        }
    }
}
