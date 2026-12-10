package com.bixbite.economy;

import com.bixbite.BixbitePlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;

/**
 * Gère la monnaie physique Bixbite (émeraude avec éclat et tag PDC).
 * Tous les items Bixbite sont strictement identiques pour s'empiler parfaitement.
 */
public final class Currency {

    public static final String CURRENCY_TAG_VALUE = "bixbite";
    private final BixbitePlugin plugin;
    private final NamespacedKey currencyKey;

    public Currency(BixbitePlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.currencyKey = new NamespacedKey(plugin, "currency");
    }

    /**
     * Crée un stack de monnaie Bixbite.
     */
    public ItemStack create(int amount) {
        if (amount <= 0) {
            return new ItemStack(Material.AIR);
        }

        ItemStack item = new ItemStack(Material.EMERALD, Math.min(amount, 64));
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("Bixbite", NamedTextColor.RED).decoration(TextDecoration.ITALIC, false));
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);

            // Tag PDC persistant
            meta.getPersistentDataContainer().set(currencyKey, PersistentDataType.STRING, CURRENCY_TAG_VALUE);
            // Modèle « gemme rouge » du resource pack ; sans pack, l'objet reste une émeraude normale
            meta.setCustomModelData(MODEL_DATA);

            // Modèle optionnel pour pack de ressources futur
            String itemModel = plugin.getConfig().getString("currency.item-model", "");
            if (itemModel != null && !itemModel.isBlank()) {
                try {
                    meta.setItemModel(NamespacedKey.fromString(itemModel));
                } catch (Throwable ignored) {
                }
            }

            item.setItemMeta(meta);
        }
        return item;
    }

    /**
     * Vérifie si un item est de la monnaie Bixbite.
     */
    /** Valeur de custom_model_data de la monnaie (pack : website/tools/pack_visuals.py, CURRENCY_MODEL_DATA). */
    public static final int MODEL_DATA = 1;

    /** Ajoute le modèle aux Bixbite créés avant son introduction, pour qu'ils s'empilent avec les nouveaux. */
    public void refreshModels(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (isBixbite(item)) {
                ItemMeta meta = item.getItemMeta();
                if (!meta.hasCustomModelData() || meta.getCustomModelData() != MODEL_DATA) {
                    meta.setCustomModelData(MODEL_DATA);
                    item.setItemMeta(meta);
                }
            }
        }
    }

    public boolean isBixbite(ItemStack item) {
        if (item == null || item.getType() != Material.EMERALD || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }
        String tag = meta.getPersistentDataContainer().get(currencyKey, PersistentDataType.STRING);
        return CURRENCY_TAG_VALUE.equals(tag);
    }

    /**
     * Compte le nombre total de Bixbites dans l'inventaire d'un joueur.
     */
    public int count(Player player) {
        if (player == null) return 0;
        int count = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (isBixbite(item)) {
                count += item.getAmount();
            }
        }
        return count;
    }

    /**
     * Vérifie si l'inventaire du joueur a la place d'accueillir `amount` items Bixbite sans drop au sol.
     */
    public boolean canFit(Player player, int amount) {
        if (player == null || amount <= 0) return true;
        int remainingToFit = amount;

        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item == null || item.getType() == Material.AIR) {
                remainingToFit -= 64;
            } else if (isBixbite(item)) {
                remainingToFit -= (64 - item.getAmount());
            }
            if (remainingToFit <= 0) {
                return true;
            }
        }
        return remainingToFit <= 0;
    }

    /**
     * Donne `amount` Bixbites au joueur si et seulement si l'inventaire peut tout contenir.
     * Renvoie true en cas de succès, false si l'inventaire est trop plein (aucun item donné).
     */
    public boolean give(Player player, int amount) {
        if (player == null || amount <= 0) return false;
        if (!canFit(player, amount)) {
            return false;
        }

        int remaining = amount;
        while (remaining > 0) {
            int toGive = Math.min(remaining, 64);
            player.getInventory().addItem(create(toGive));
            remaining -= toGive;
        }
        player.updateInventory();
        return true;
    }

    /**
     * Donne `amount` Bixbites au joueur ; ce qui ne rentre pas dans l'inventaire tombe à ses pieds.
     * Utilisé quand le gain ne peut pas être refusé (prime récupérée en combat).
     */
    public void giveOrDrop(Player player, long amount) {
        long remaining = amount;
        while (remaining > 0) {
            int stack = (int) Math.min(remaining, 64L);
            for (ItemStack leftover : player.getInventory().addItem(create(stack)).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            }
            remaining -= stack;
        }
        player.updateInventory();
    }

    /**
     * Retire `amount` Bixbites de l'inventaire du joueur.
     * Renvoie true si le montant a été entièrement retiré, false sinon (aucun retrait).
     */
    public boolean take(Player player, int amount) {
        if (player == null || amount <= 0) return false;
        if (count(player) < amount) {
            return false;
        }

        int toRemove = amount;
        ItemStack[] contents = player.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack item = contents[i];
            if (isBixbite(item)) {
                if (item.getAmount() <= toRemove) {
                    toRemove -= item.getAmount();
                    contents[i] = null;
                } else {
                    item.setAmount(item.getAmount() - toRemove);
                    toRemove = 0;
                }
                if (toRemove <= 0) {
                    break;
                }
            }
        }
        player.getInventory().setContents(contents);
        player.updateInventory();
        return true;
    }

    public NamespacedKey getCurrencyKey() {
        return currencyKey;
    }
}
