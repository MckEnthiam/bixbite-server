package com.bixbite.progression;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

/** Marque l'inventaire partagé d'une faction (ce n'est pas un Menu : les objets y sont déplaçables). */
public final class FactionChestHolder implements InventoryHolder {

    private final String factionId;
    private Inventory inventory;

    FactionChestHolder(String factionId) {
        this.factionId = factionId;
    }

    void attach(Inventory inventory) {
        this.inventory = inventory;
    }

    public String factionId() {
        return factionId;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
