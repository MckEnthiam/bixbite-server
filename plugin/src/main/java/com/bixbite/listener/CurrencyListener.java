package com.bixbite.listener;

import com.bixbite.BixbitePlugin;
import com.bixbite.economy.Currency;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantInventory;

/**
 * Empêche tout détournement de la monnaie Bixbite comme émeraude standard (crafts et villageois).
 */
public final class CurrencyListener implements Listener {

    private final BixbitePlugin plugin;

    public CurrencyListener(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    /** Empêche l'utilisation de Bixbite dans l'artisanat (ex: bloc d'émeraude). */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        Currency currency = plugin.getCurrency();
        if (currency == null) return;

        for (ItemStack item : event.getInventory().getMatrix()) {
            if (currency.isBixbite(item)) {
                // Annule le craft (résultat vide)
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    /** Empêche l'utilisation de Bixbite dans les échanges avec les villageois. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClick(InventoryClickEvent event) {
        Currency currency = plugin.getCurrency();
        if (currency == null) return;

        if (event.getInventory().getType() == InventoryType.MERCHANT) {
            ItemStack current = event.getCurrentItem();
            ItemStack cursor = event.getCursor();

            // Si clic avec ou sur un Bixbite
            if (currency.isBixbite(current) || currency.isBixbite(cursor)) {
                event.setCancelled(true);
                return;
            }

            // Si clic sur le slot de résultat (slot 2) alors que du Bixbite se trouve dans l'un des ingrédients
            if (event.getRawSlot() == 2) {
                if (event.getInventory() instanceof MerchantInventory merchantInv) {
                    for (ItemStack item : merchantInv.getContents()) {
                        if (currency.isBixbite(item)) {
                            event.setCancelled(true);
                            return;
                        }
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryDrag(InventoryDragEvent event) {
        Currency currency = plugin.getCurrency();
        if (currency == null) return;

        if (event.getInventory().getType() == InventoryType.MERCHANT) {
            if (currency.isBixbite(event.getOldCursor())) {
                event.setCancelled(true);
            }
        }
    }
}
