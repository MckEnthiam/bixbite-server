package com.bixbite.menu;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import net.kyori.adventure.text.Component;

import java.util.HashMap;
import java.util.Map;

/** Base de tous les menus coffre. Chaque écran n'a qu'à implémenter build(). */
public abstract class Menu implements InventoryHolder {

    private final Component title;
    private Inventory inventory;
    private boolean styled;
    private final Map<Integer, Button> buttons = new HashMap<>();

    protected Menu(Component title, int rows) {
        this.title = title;
        this.inventory = Bukkit.createInventory(this, rows * 9, title);
    }

    /** Remplit le menu avec set(...). Appelé à chaque ouverture. */
    protected abstract void build();

    protected final void set(int slot, Button button) {
        buttons.put(slot, button);
        inventory.setItem(slot, styled ? styledItem(button.item()) : button.item());
    }

    /** Copie de l'objet affiché avec son nom dans la police titre du pack. */
    private static org.bukkit.inventory.ItemStack styledItem(org.bukkit.inventory.ItemStack item) {
        if (item == null || !item.hasItemMeta() || !item.getItemMeta().hasDisplayName()) {
            return item;
        }
        org.bukkit.inventory.ItemStack copy = item.clone();
        org.bukkit.inventory.meta.ItemMeta meta = copy.getItemMeta();
        meta.displayName(com.bixbite.cosmetic.TitleFont.whole(meta.displayName()));
        java.util.List<Component> lore = meta.lore();
        if (lore != null) {
            meta.lore(lore.stream().map(com.bixbite.cosmetic.TitleFont::bold).toList());
        }
        copy.setItemMeta(meta);
        return copy;
    }

    protected final int size() {
        return inventory.getSize();
    }

    public final void open(Player player) {
        boolean pack = com.bixbite.cosmetic.Glyphs.enabled(player);
        if (pack != styled) {
            styled = pack;
            inventory = Bukkit.createInventory(this, inventory.getSize(), pack ? com.bixbite.cosmetic.TitleFont.whole(title) : title);
        }
        boolean fromMenu = player.getOpenInventory().getTopInventory().getHolder() instanceof Menu;
        buttons.clear();
        inventory.clear();
        build();
        player.openInventory(inventory);
        if (!fromMenu) {
            com.bixbite.cosmetic.PackSounds.OPEN.play(player, 0.5f, 1f);
        }
    }

    final void handleClick(InventoryClickEvent event) {
        Button button = buttons.get(event.getRawSlot());
        if (button != null) {
            if (button.onClick() != Button.NONE && event.getWhoClicked() instanceof Player player) {
                com.bixbite.cosmetic.PackSounds.CLICK.play(player, 0.5f, 1f);
            }
            button.onClick().accept(event);
        }
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
