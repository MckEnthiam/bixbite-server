package com.bixbite.menu.creation;

import com.bixbite.BixbitePlugin;
import com.bixbite.menu.Button;
import com.bixbite.menu.Menu;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** Étape 3 de création : choix de l'icône parmi une liste de matériaux basiques. */
public final class IconPickerMenu extends Menu {

    private final Player player;
    private final FactionCreationContext context;
    private final Runnable onBack;

    public IconPickerMenu(Player player, FactionCreationContext context, Runnable onBack) {
        super(Component.text("Création : Choisir une icône", NamedTextColor.DARK_RED), 4);
        this.player = player;
        this.context = context;
        this.onBack = onBack;
    }

    @Override
    protected void build() {
        for (int i = 0; i < size(); i++) {
            set(i, Button.decoration(Items.filler()));
        }

        List<String> configured = BixbitePlugin.getInstance().getConfig().getStringList("creation-icons");
        List<Material> materials = new ArrayList<>();
        for (String name : configured) {
            Material mat = Material.matchMaterial(name);
            if (mat != null) {
                materials.add(mat);
            }
        }

        if (materials.isEmpty()) {
            materials.add(Material.IRON_SWORD);
            materials.add(Material.SHIELD);
            materials.add(Material.BOW);
        }

        int[] usableSlots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25
        };

        for (int i = 0; i < Math.min(materials.size(), usableSlots.length); i++) {
            Material mat = materials.get(i);
            int slot = usableSlots[i];
            set(slot, new Button(
                    Items.named(mat,
                            Component.text("Icône : " + mat.name(), NamedTextColor.YELLOW),
                            Component.text("Cliquez pour choisir cette icône", NamedTextColor.GRAY)),
                    event -> {
                        context.setIcon(mat.name());
                        new CreationConfirmMenu(player, context, () -> open(player)).open(player);
                    }
            ));
        }

        // Bouton Retour
        set(31, new Button(
                Items.named(Material.BARRIER, Component.text("Retour au choix de la couleur", NamedTextColor.RED)),
                event -> onBack.run()
        ));
    }
}
