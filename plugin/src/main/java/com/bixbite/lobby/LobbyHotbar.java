package com.bixbite.lobby;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.PlayerData;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Arrays;
import java.util.Base64;

/**
 * Barre d'objets du lobby (comme sur les serveurs à lobby) : chaque objet ouvre une fonction au clic droit.
 * L'inventaire de survie est mis de côté à l'entrée du lobby (PlayerData.lobbyStash, sauvegardé tout de suite)
 * et rendu à la sortie. Objets marqués par un tag PDC, jamais déplaçables ni jetables.
 */
public final class LobbyHotbar {

    enum Entry {
        SURVIVAL(0, Material.COMPASS, "Monde survie", NamedTextColor.RED),
        FACTIONS(2, Material.RED_BANNER, "Ma faction", NamedTextColor.GOLD),
        SETTINGS(4, Material.COMPARATOR, "Réglages", NamedTextColor.GOLD),
        RANKINGS(6, Material.GOLD_INGOT, "Classements", NamedTextColor.GOLD),
        GUIDE(8, Material.BOOK, "Guide", NamedTextColor.GOLD),
        LUCKY(1, Material.SPONGE, "Lucky Island 1v1", NamedTextColor.YELLOW);

        final int slot;
        final Material material;
        final String label;
        final NamedTextColor color;

        Entry(int slot, Material material, String label, NamedTextColor color) {
            this.slot = slot;
            this.material = material;
            this.label = label;
            this.color = color;
        }
    }

    private final BixbitePlugin plugin;
    private final NamespacedKey key;

    public LobbyHotbar(BixbitePlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "lobby_item");
    }

    /** Entrée au lobby : met l'inventaire de survie de côté, puis donne la barre. */
    void enter(Player player) {
        PlayerData data = data(player);
        if (data.lobbyStash() == null) {
            ItemStack[] contents = Arrays.stream(player.getInventory().getContents())
                    .map(item -> item == null || isLobbyItem(item) ? ItemStack.empty() : item).toArray(ItemStack[]::new);
            data.setLobbyStash(Base64.getEncoder().encodeToString(ItemStack.serializeItemsAsBytes(contents)));
            saveNow();
        }
        // déjà mis de côté (reconnexion, retour du mini-jeu) : ce qu'il porte n'est pas de la survie
        player.getInventory().clear();
        give(player);
    }

    /** Entrée dans un mini-jeu (Lucky Island) : met la survie de côté si besoin, puis vide l'inventaire. */
    void stashForMinigame(Player player) {
        PlayerData data = data(player);
        if (data.lobbyStash() == null) {
            ItemStack[] contents = Arrays.stream(player.getInventory().getContents())
                    .map(item -> item == null || isLobbyItem(item) ? ItemStack.empty() : item).toArray(ItemStack[]::new);
            data.setLobbyStash(Base64.getEncoder().encodeToString(ItemStack.serializeItemsAsBytes(contents)));
            saveNow();
        }
        player.getInventory().clear();
    }

    /** Sortie du lobby : retire la barre et rend l'inventaire de survie. */
    void leave(Player player) {
        removeLobbyItems(player);
        PlayerData data = data(player);
        if (data.lobbyStash() == null) {
            return;
        }
        try {
            ItemStack[] contents = ItemStack.deserializeItemsFromBytes(Base64.getDecoder().decode(data.lobbyStash()));
            player.getInventory().clear();
            player.getInventory().setContents(Arrays.copyOf(contents, player.getInventory().getSize()));
            data.setLobbyStash(null);
            saveNow();
        } catch (Exception e) {
            plugin.getLogger().severe("Inventaire de survie illisible pour " + player.getName() + ", conservé dans le fichier : " + e.getMessage());
        }
    }

    /** Pose les objets de la barre (sans toucher aux autres cases). */
    void give(Player player) {
        for (Entry entry : Entry.values()) {
            ItemStack item = Items.named(entry.material, Component.text(entry.label, entry.color),
                    Component.text("Clic droit", NamedTextColor.GRAY));
            ItemMeta meta = item.getItemMeta();
            meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, entry.name());
            item.setItemMeta(meta);
            player.getInventory().setItem(entry.slot, item);
        }
        player.getInventory().setHeldItemSlot(0);
    }

    Entry entryOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        String id = item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        try {
            return id != null ? Entry.valueOf(id) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    boolean isLobbyItem(ItemStack item) {
        return entryOf(item) != null;
    }

    private void removeLobbyItems(Player player) {
        ItemStack[] contents = player.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            if (isLobbyItem(contents[i])) {
                player.getInventory().setItem(i, null);
            }
        }
    }

    void use(Player player, Entry entry) {
        switch (entry) {
            case SURVIVAL -> SurvivalGate.send(player);
            case FACTIONS -> player.performCommand("f");
            case SETTINGS -> new com.bixbite.menu.SettingsMenu(player).open(player);
            case RANKINGS -> player.performCommand("top");
            case GUIDE -> player.performCommand("guide");
            case LUCKY -> player.performCommand("lucky");
        }
    }

    private PlayerData data(Player player) {
        return plugin.getFactionManager().getOrCreatePlayerData(player.getUniqueId(), player.getName());
    }

    private void saveNow() {
        plugin.getJsonStorage().saveAsynchronously(plugin.getFactionManager().createSnapshot(plugin.getWeekManager().getState()));
    }
}
