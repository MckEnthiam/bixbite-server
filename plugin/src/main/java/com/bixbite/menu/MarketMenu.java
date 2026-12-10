package com.bixbite.menu;

import com.bixbite.BixbitePlugin;
import com.bixbite.market.MarketOffer;
import com.bixbite.model.Faction;
import com.bixbite.model.Role;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * /marche : le trésor de faction achète des lots d'objets. Tout membre consulte, chef et officiers achètent
 * (même règle que le retrait du trésor). Les objets vont dans l'inventaire de l'acheteur, le surplus tombe au sol.
 */
public final class MarketMenu extends Menu {

    private static final int MAX_OFFERS = 27;

    private final Player player;
    private final Faction faction;
    private final Runnable backAction;

    public MarketMenu(Player player, Faction faction, Runnable backAction) {
        super(Component.text("Marché - " + faction.displayName(), NamedTextColor.DARK_RED), 5);
        this.player = player;
        this.faction = faction;
        this.backAction = backAction;
    }

    @Override
    protected void build() {
        for (int i = 0; i < size(); i++) {
            set(i, Button.decoration(Items.filler()));
        }
        BixbitePlugin plugin = BixbitePlugin.getInstance();
        Role role = plugin.getFactionManager().getRoleOf(player.getUniqueId());
        boolean canBuy = role != null && role.isAtLeast(Role.OFFICER);
        List<MarketOffer> offers = MarketOffer.load(plugin.getConfig(), plugin.getLogger());

        set(4, Button.decoration(Items.named(Material.EMERALD,
                Component.text("Trésor : " + faction.bixbiteBalance() + " Bixbite", NamedTextColor.RED),
                Component.text(canBuy ? "Clic sur un lot : achat" : "Achat réservé au chef et aux officiers", NamedTextColor.GRAY))));

        for (int i = 0; i < Math.min(MAX_OFFERS, offers.size()); i++) {
            MarketOffer offer = offers.get(i);
            boolean affordable = faction.bixbiteBalance() >= offer.price();
            ItemStack icon = Items.named(offer.material(),
                    Component.text(offer.amount() + " x ", NamedTextColor.GOLD).append(name(offer.material())),
                    Component.text(offer.price() + " Bixbite", affordable ? NamedTextColor.RED : NamedTextColor.DARK_GRAY));
            icon.setAmount(offer.amount());
            set(9 + i, new Button(icon, event -> buy(offer, canBuy)));
        }
        set(40, new Button(Items.named(Material.ARROW, Component.text("Retour", NamedTextColor.GRAY)), event -> {
            if (backAction != null) {
                backAction.run();
            } else {
                player.closeInventory();
            }
        }));
    }

    private void buy(MarketOffer offer, boolean canBuy) {
        BixbitePlugin plugin = BixbitePlugin.getInstance();
        Faction current = plugin.getFactionManager().getFactionOf(player.getUniqueId());
        if (!canBuy || current == null || !current.id().equals(faction.id())) {
            player.sendMessage(Component.text("Achat réservé au chef et aux officiers.", NamedTextColor.RED));
            return;
        }
        if (faction.bixbiteBalance() < offer.price()) {
            player.sendMessage(Component.text("Trésor insuffisant.", NamedTextColor.RED));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1f);
            return;
        }
        faction.addBixbite(-offer.price());
        plugin.getSaveScheduler().markDirty();
        player.getInventory().addItem(new ItemStack(offer.material(), offer.amount()))
                .values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        player.sendMessage(Component.text("Acheté : " + offer.amount() + " x ", NamedTextColor.GREEN)
                .append(name(offer.material()))
                .append(Component.text(" (-" + offer.price() + " Bixbite)", NamedTextColor.GREEN)));
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_YES, 0.7f, 1f);
        plugin.getSidebarManager().update(player);
        open(player);
    }

    /** Nom traduit par le client (français pour un client en français). */
    private static Component name(Material material) {
        return Component.translatable(material.translationKey(), NamedTextColor.GOLD);
    }
}
