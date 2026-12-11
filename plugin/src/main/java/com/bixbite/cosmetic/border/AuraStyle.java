package com.bixbite.cosmetic.border;

import org.bukkit.Color;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Aura (pack) : le long du bord, des panneaux lumineux à la couleur de la faction, opaques au sol et qui s'estompent
 * vers le haut, comme un champ de force. Un ItemDisplay par segment, visible par ce seul joueur, objet bixbite:aura_wall
 * (website/tools/identity_visuals.py) teinté par la 1re couleur du custom_model_data. Non persistants, recréés au besoin.
 */
final class AuraStyle {

    private static final NamespacedKey MODEL = NamespacedKey.fromString("bixbite:aura_wall");
    private static final float HEIGHT = 1.125f; // 1 bloc + 2 px

    private final Plugin plugin;
    private final Map<UUID, Map<String, ItemDisplay>> shown = new HashMap<>();

    AuraStyle(Plugin plugin) {
        this.plugin = plugin;
    }

    void show(Player player, List<BorderPoint> points) {
        World world = player.getWorld();
        Map<String, ItemDisplay> current = shown.computeIfAbsent(player.getUniqueId(), id -> new HashMap<>());
        Set<String> wanted = new HashSet<>();
        for (BorderPoint point : points) {
            if (!world.isChunkLoaded(point.bx() >> 4, point.bz() >> 4)) {
                continue;
            }
            double ground = world.getHighestBlockYAt(point.bx(), point.bz(), HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1.0;
            String key = world.getName() + ":" + point.px() + ":" + point.pz() + ":" + (int) ground + ":" + point.color().asRGB();
            wanted.add(key);
            ItemDisplay display = current.get(key);
            if (display == null || !display.isValid()) {
                current.put(key, spawn(player, new Location(world, point.px(), ground + HEIGHT / 2, point.pz()), point));
            }
        }
        current.entrySet().removeIf(entry -> {
            if (wanted.contains(entry.getKey()) && entry.getValue().isValid()) {
                return false;
            }
            entry.getValue().remove();
            return true;
        });
    }

    void clear(Player player) {
        Map<String, ItemDisplay> current = shown.remove(player.getUniqueId());
        if (current != null) {
            current.values().forEach(ItemDisplay::remove);
        }
    }

    void clearAll() {
        shown.values().forEach(map -> map.values().forEach(ItemDisplay::remove));
        shown.clear();
    }

    private ItemDisplay spawn(Player viewer, Location location, BorderPoint point) {
        return location.getWorld().spawn(location, ItemDisplay.class, display -> {
            display.setPersistent(false);
            display.setVisibleByDefault(false);
            display.setItemStack(item(point.color()));
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            display.setBrightness(new Display.Brightness(15, 15));
            display.setViewRange(0.5f);
            display.setTransformation(new Transformation(new Vector3f(),
                    new Quaternionf().rotateY((float) point.angle()),
                    new Vector3f((float) point.width(), HEIGHT, 1f), new Quaternionf()));
            viewer.showEntity(plugin, display);
        });
    }

    private static ItemStack item(Color color) {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(MODEL);
        CustomModelDataComponent data = meta.getCustomModelDataComponent();
        data.setColors(List.of(color));
        meta.setCustomModelDataComponent(data);
        item.setItemMeta(meta);
        return item;
    }
}
