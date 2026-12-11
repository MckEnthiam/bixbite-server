package com.bixbite.menu;

import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.function.Consumer;

/** Un bouton de menu : un item + une action au clic. */
public record Button(ItemStack item, Consumer<InventoryClickEvent> onClick) {

    /** Action vide des boutons décoratifs (pas de son au clic). */
    static final Consumer<InventoryClickEvent> NONE = event -> { };

    /** Bouton décoratif, sans action. */
    public static Button decoration(ItemStack item) {
        return new Button(item, NONE);
    }
}
