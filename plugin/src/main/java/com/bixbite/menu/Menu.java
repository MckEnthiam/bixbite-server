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

    private final Inventory inventory;
    private final Map<Integer, Button> buttons = new HashMap<>();

    protected Menu(Component title, int rows) {
        this.inventory = Bukkit.createInventory(this, rows * 9, title);
    }

    /** Remplit le menu avec set(...). Appelé à chaque ouverture. */
    protected abstract void build();

    protected final void set(int slot, Button button) {
        buttons.put(slot, button);
        inventory.setItem(slot, button.item());
    }

    protected final int size() {
        return inventory.getSize();
    }

    public final void open(Player player) {
        buttons.clear();
        inventory.clear();
        build();
        player.openInventory(inventory);
    }

    final void handleClick(InventoryClickEvent event) {
        Button button = buttons.get(event.getRawSlot());
        if (button != null) {
            button.onClick().accept(event);
        }
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
