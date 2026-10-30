package com.bixbite.menu;

import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;

/** Menu principal /f (version de test : les boutons affichent juste un message). */
public final class MainMenu extends Menu {

    public MainMenu() {
        super(Component.text("Bixbite", NamedTextColor.DARK_RED), 3);
    }

    @Override
    protected void build() {
        for (int slot = 0; slot < size(); slot++) {
            set(slot, Button.decoration(Items.filler()));
        }

        set(11, new Button(
                Items.named(Material.EMERALD,
                        Component.text("Créer une faction", NamedTextColor.RED),
                        Component.text("Bientôt disponible", NamedTextColor.GRAY)),
                event -> event.getWhoClicked().sendMessage(
                        Component.text("Création de faction : bientôt.", NamedTextColor.RED))));

        set(13, new Button(
                Items.named(Material.WHITE_BANNER,
                        Component.text("Rejoindre une faction", NamedTextColor.RED),
                        Component.text("Bientôt disponible", NamedTextColor.GRAY)),
                event -> event.getWhoClicked().sendMessage(
                        Component.text("Rejoindre une faction : bientôt.", NamedTextColor.RED))));

        set(15, new Button(
                Items.named(Material.GOLDEN_HELMET,
                        Component.text("Classement", NamedTextColor.RED),
                        Component.text("Bientôt disponible", NamedTextColor.GRAY)),
                event -> event.getWhoClicked().sendMessage(
                        Component.text("Classement : bientôt.", NamedTextColor.RED))));
    }
}
