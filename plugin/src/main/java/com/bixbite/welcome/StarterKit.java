package com.bixbite.welcome;

import com.bixbite.BixbitePlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

/** Kit de départ (kit.enabled) donné à la première connexion : outils en pierre, nourriture, guide. */
public final class StarterKit {

    private StarterKit() {
    }

    public static void giveIfNew(BixbitePlugin plugin, Player player) {
        if (player.hasPlayedBefore() || !plugin.getConfig().getBoolean("kit.enabled", true)) {
            return;
        }
        ItemStack[] items = {
                new ItemStack(Material.STONE_SWORD), new ItemStack(Material.STONE_PICKAXE),
                new ItemStack(Material.STONE_AXE), new ItemStack(Material.STONE_SHOVEL),
                new ItemStack(Material.BREAD, 16), new ItemStack(Material.TORCH, 16), GuideBook.item()};
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(items);
        leftover.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
        player.sendMessage(Component.text("Kit de départ reçu. Lisez le guide (/guide), puis /rtp pour partir à l'aventure.", NamedTextColor.GOLD));
    }
}
