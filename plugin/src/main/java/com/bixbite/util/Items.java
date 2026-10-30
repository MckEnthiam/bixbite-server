package com.bixbite.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Arrays;

public final class Items {

    private Items() { }

    /** Item avec un nom et un lore, sans l'italique par défaut. */
    public static ItemStack named(Material material, Component name, Component... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(name.decoration(TextDecoration.ITALIC, false));
        if (lore.length > 0) {
            meta.lore(Arrays.stream(lore)
                    .map(line -> line.decoration(TextDecoration.ITALIC, false))
                    .toList());
        }
        item.setItemMeta(meta);
        return item;
    }

    /** Item avec un nom et une liste de lore. */
    public static ItemStack named(Material material, Component name, java.util.List<Component> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(name.decoration(TextDecoration.ITALIC, false));
        if (lore != null && !lore.isEmpty()) {
            meta.lore(lore.stream()
                    .map(line -> line.decoration(TextDecoration.ITALIC, false))
                    .toList());
        }
        item.setItemMeta(meta);
        return item;
    }

    /** Tête d'un joueur avec nom et lore. */
    public static ItemStack playerHead(org.bukkit.OfflinePlayer player, Component name, Component... lore) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        if (item.getItemMeta() instanceof org.bukkit.inventory.meta.SkullMeta skullMeta) {
            skullMeta.setOwningPlayer(player);
            skullMeta.displayName(name.decoration(TextDecoration.ITALIC, false));
            if (lore.length > 0) {
                skullMeta.lore(Arrays.stream(lore)
                        .map(line -> line.decoration(TextDecoration.ITALIC, false))
                        .toList());
            }
            item.setItemMeta(skullMeta);
        }
        return item;
    }

    /** Item de remplissage sans nom (vitre grise). */
    public static ItemStack filler() {
        ItemStack item = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.empty());
        item.setItemMeta(meta);
        return item;
    }
}
