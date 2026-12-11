package com.bixbite.castle;

import com.bixbite.model.Faction;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Objet « bloc castle » : une lodestone marquée (PDC) de l'id de sa faction et d'un jeton. Seul le jeton égal à
 * Faction.castleToken est valide ; un objet révoqué est inerte. custom_model_data 1 : tour à l'œil du pack.
 */
public final class CastleItem {

    public static final int MODEL_DATA = 1;

    public record Tag(String factionId, long token) {
    }

    private final NamespacedKey factionKey;
    private final NamespacedKey tokenKey;

    CastleItem(Plugin plugin) {
        this.factionKey = new NamespacedKey(plugin, "castle_faction");
        this.tokenKey = new NamespacedKey(plugin, "castle_token");
    }

    ItemStack create(Faction faction, long token) {
        ItemStack item = Items.named(Material.LODESTONE,
                Component.text("Bloc castle", NamedTextColor.RED, TextDecoration.BOLD),
                Component.text("Château de ", NamedTextColor.GRAY).append(Component.text(faction.displayName(), faction.parseColor())),
                Component.text("Posez-le dans le monde survie :", NamedTextColor.GRAY),
                Component.text("clic droit dessus pour entrer au château.", NamedTextColor.GRAY),
                Component.text("Volé, il mène toujours à ce château.", NamedTextColor.DARK_RED));
        ItemMeta meta = item.getItemMeta();
        meta.setCustomModelData(MODEL_DATA);
        meta.setMaxStackSize(1);
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(factionKey, PersistentDataType.STRING, faction.id());
        pdc.set(tokenKey, PersistentDataType.LONG, token);
        item.setItemMeta(meta);
        return item;
    }

    /** Marque du bloc castle, ou null si ce n'en est pas un. */
    Tag read(ItemStack item) {
        if (item == null || item.getType() != Material.LODESTONE || !item.hasItemMeta()) {
            return null;
        }
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        String faction = pdc.get(factionKey, PersistentDataType.STRING);
        Long token = pdc.get(tokenKey, PersistentDataType.LONG);
        return faction != null && token != null ? new Tag(faction, token) : null;
    }
}
