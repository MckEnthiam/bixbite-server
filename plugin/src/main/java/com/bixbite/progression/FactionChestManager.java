package com.bixbite.progression;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Faction;
import com.bixbite.storage.JsonFile;
import com.google.gson.reflect.TypeToken;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Coffre de faction : un inventaire partagé par faction, débloqué par le niveau (levels.chest-rows).
 * Une seule instance d'Inventory par faction en mémoire, donc deux membres qui l'ouvrent voient le même contenu.
 * Persistance (chests.json) : faction -> (case -> objet sérialisé en base64 via ItemStack.serializeAsBytes),
 * écrite à chaque fermeture et à l'arrêt.
 */
public final class FactionChestManager implements Listener {

    private final BixbitePlugin plugin;
    private final JsonFile<Map<String, Map<Integer, String>>> file;
    private final Map<String, Map<Integer, String>> stored = new HashMap<>();
    private final Map<String, Inventory> open = new HashMap<>();

    public FactionChestManager(BixbitePlugin plugin) {
        this.plugin = plugin;
        this.file = new JsonFile<>(plugin, "chests.json", new TypeToken<Map<String, Map<Integer, String>>>() {}.getType());
    }

    public void load() {
        stored.clear();
        open.clear();
        Map<String, Map<Integer, String>> loaded = file.load(HashMap::new);
        for (Map.Entry<String, Map<Integer, String>> entry : loaded.entrySet()) {
            if (entry.getValue() != null && plugin.getFactionManager().getFaction(entry.getKey()) != null) {
                stored.put(entry.getKey(), new HashMap<>(entry.getValue()));
            }
        }
        plugin.getFactionManager().addRemovalListener(this::onFactionRemoved);
    }

    /** Ouvre le coffre de la faction du joueur, si le niveau le permet. */
    public void openFor(Player player) {
        Faction faction = plugin.getFactionManager().getFactionOf(player.getUniqueId());
        if (faction == null) {
            player.sendMessage(Component.text("Vous n'avez pas de faction.", NamedTextColor.RED));
            return;
        }
        int rows = plugin.getFactionLevels().chestRows(faction);
        if (rows <= 0) {
            player.sendMessage(Component.text("Le coffre de faction se débloque en montant de niveau (/f, bouton Niveau).", NamedTextColor.RED));
            return;
        }
        player.openInventory(inventoryOf(faction, rows));
    }

    /** Inventaire en mémoire ; recréé plus grand si le niveau a augmenté (jamais plus petit : rien n'est perdu). */
    private Inventory inventoryOf(Faction faction, int rows) {
        Inventory current = open.get(faction.id());
        int size = Math.max(rows * 9, current != null ? current.getSize() : 0);
        size = Math.max(size, requiredSize(stored.get(faction.id())));
        if (current != null && current.getSize() == size) {
            return current;
        }
        FactionChestHolder holder = new FactionChestHolder(faction.id());
        Inventory inventory = Bukkit.createInventory(holder, Math.min(54, size),
                Component.text("Coffre - " + faction.displayName(), NamedTextColor.DARK_RED));
        holder.attach(inventory);
        if (current != null) {
            for (HumanEntity viewer : List.copyOf(current.getViewers())) {
                viewer.closeInventory(); // la fermeture enregistre le contenu dans stored
            }
        }
        fill(inventory, stored.get(faction.id()));
        open.put(faction.id(), inventory);
        return inventory;
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof FactionChestHolder holder) {
            stored.put(holder.factionId(), serialize(event.getInventory()));
            saveAsync();
        }
    }

    /** Ferme les coffres ouverts (leur contenu est alors enregistré). Appelé à l'arrêt. */
    public void closeAll() {
        for (Inventory inventory : open.values()) {
            for (HumanEntity viewer : List.copyOf(inventory.getViewers())) {
                viewer.closeInventory();
            }
            if (inventory.getHolder() instanceof FactionChestHolder holder) {
                stored.put(holder.factionId(), serialize(inventory));
            }
        }
    }

    public void saveAsync() {
        file.saveAsync(copy());
    }

    public void saveSync() {
        file.saveSync(copy());
    }

    private void onFactionRemoved(String factionId) {
        Inventory inventory = open.remove(factionId);
        if (inventory != null) {
            for (HumanEntity viewer : List.copyOf(inventory.getViewers())) {
                viewer.closeInventory();
            }
        }
        if (stored.remove(factionId) != null) {
            saveAsync();
        }
    }

    private Map<String, Map<Integer, String>> copy() {
        Map<String, Map<Integer, String>> copy = new HashMap<>();
        stored.forEach((id, slots) -> copy.put(id, new HashMap<>(slots)));
        return copy;
    }

    private static Map<Integer, String> serialize(Inventory inventory) {
        Map<Integer, String> slots = new HashMap<>();
        ItemStack[] contents = inventory.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (item != null && !item.getType().isAir() && item.getAmount() > 0) {
                slots.put(slot, Base64.getEncoder().encodeToString(item.serializeAsBytes()));
            }
        }
        return slots;
    }

    private void fill(Inventory inventory, Map<Integer, String> slots) {
        if (slots == null) {
            return;
        }
        for (Map.Entry<Integer, String> entry : slots.entrySet()) {
            int slot = entry.getKey();
            if (slot < 0 || slot >= inventory.getSize()) {
                continue;
            }
            try {
                inventory.setItem(slot, ItemStack.deserializeBytes(Base64.getDecoder().decode(entry.getValue())));
            } catch (RuntimeException e) {
                plugin.getLogger().warning("Objet illisible ignoré dans le coffre de faction (case " + slot + ") : " + e.getMessage());
            }
        }
    }

    private static int requiredSize(Map<Integer, String> slots) {
        if (slots == null || slots.isEmpty()) {
            return 0;
        }
        int highest = slots.keySet().stream().mapToInt(Integer::intValue).max().orElse(0);
        return ((highest / 9) + 1) * 9;
    }
}
