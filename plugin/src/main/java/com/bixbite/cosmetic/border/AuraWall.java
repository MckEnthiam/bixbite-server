package com.bixbite.cosmetic.border;

import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;

import java.util.List;

/** Objet du pack bixbite:aura_wall (panneau lumineux en dégradé), teinté : contours Aura et aura du bloc castle. */
public final class AuraWall {

    public static final float HEIGHT = 1.125f; // 1 bloc + 2 px
    private static final NamespacedKey MODEL = NamespacedKey.fromString("bixbite:aura_wall");

    private AuraWall() {
    }

    public static ItemStack item(Color color) {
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
