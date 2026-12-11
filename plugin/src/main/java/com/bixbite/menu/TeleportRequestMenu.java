package com.bixbite.menu;

import com.bixbite.BixbitePlugin;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Ouvert chez la cible d'un /tpa ou /tpahere : accepter ou refuser (fermer le menu laisse la demande en attente). */
public final class TeleportRequestMenu extends Menu {

    private final Player target;
    private final Player requester;
    private final boolean here;

    public TeleportRequestMenu(Player target, Player requester, boolean here) {
        super(Component.text("Demande de téléportation", NamedTextColor.DARK_RED), 3);
        this.target = target;
        this.requester = requester;
        this.here = here;
    }

    @Override
    protected void build() {
        for (int i = 0; i < size(); i++) {
            set(i, Button.decoration(Items.filler()));
        }
        set(13, Button.decoration(Items.playerHead(requester, Component.text(requester.getName(), NamedTextColor.GOLD),
                Component.text(here ? "Vous demande de venir à lui" : "Veut se téléporter à vous", NamedTextColor.GRAY))));
        set(11, new Button(Items.named(Material.LIME_WOOL, Component.text("Accepter", NamedTextColor.GREEN),
                Component.text("/tpaccept", NamedTextColor.DARK_GRAY)), event -> {
            target.closeInventory();
            BixbitePlugin.getInstance().getTeleportManager().accept(target);
        }));
        set(15, new Button(Items.named(Material.RED_WOOL, Component.text("Refuser", NamedTextColor.RED),
                Component.text("/tpdeny", NamedTextColor.DARK_GRAY)), event -> {
            target.closeInventory();
            BixbitePlugin.getInstance().getTeleportManager().deny(target);
        }));
    }
}
