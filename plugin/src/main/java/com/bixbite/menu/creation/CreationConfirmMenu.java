package com.bixbite.menu.creation;

import com.bixbite.BixbitePlugin;
import com.bixbite.manager.FactionManager;
import com.bixbite.menu.Button;
import com.bixbite.menu.FactionMenu;
import com.bixbite.menu.Menu;
import com.bixbite.model.Faction;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.Locale;

/** Étape 4 de création : récapitulatif et confirmation finale. */
public final class CreationConfirmMenu extends Menu {

    private final Player player;
    private final FactionCreationContext context;
    private final Runnable onBack;

    public CreationConfirmMenu(Player player, FactionCreationContext context, Runnable onBack) {
        super(Component.text("Création : Confirmation", NamedTextColor.DARK_RED), 3);
        this.player = player;
        this.context = context;
        this.onBack = onBack;
    }

    @Override
    protected void build() {
        for (int i = 0; i < size(); i++) {
            set(i, Button.decoration(Items.filler()));
        }

        Material iconMat = Material.matchMaterial(context.icon());
        if (iconMat == null) iconMat = Material.WHITE_BANNER;

        // Récapitulatif central
        set(13, Button.decoration(
                Items.named(iconMat,
                        Component.text(context.name(), context.parseColor()),
                        Component.empty(),
                        Component.text("Couleur : " + context.color(), NamedTextColor.GRAY),
                        Component.text("Icône : " + iconMat.name(), NamedTextColor.GRAY),
                        Component.empty(),
                        Component.text("Attention : vous quitterez votre faction", NamedTextColor.RED),
                        Component.text("actuelle pour devenir le Chef de celle-ci.", NamedTextColor.RED))
        ));

        // Bouton Confirmer (Laine verte)
        set(11, new Button(
                Items.named(Material.LIME_WOOL, Component.text("Créer la faction", NamedTextColor.GREEN)),
                event -> {
                    FactionManager fm = BixbitePlugin.getInstance().getFactionManager();
                    String id = context.name().toLowerCase(Locale.ROOT).replace(' ', '_').replaceAll("[^a-z0-9_-]", "");
                    if (id.isBlank()) {
                        id = "fac_" + System.currentTimeMillis();
                    }

                    Faction created = fm.createFaction(id, context.name(), context.color(), context.icon(), player.getUniqueId());
                    if (created != null) {
                        player.sendMessage(Component.text("Votre faction ", NamedTextColor.GREEN)
                                .append(Component.text(created.displayName(), created.parseColor()))
                                .append(Component.text(" a été créée avec succès !", NamedTextColor.GREEN)));

                        // Mise à jour de la tablist et de la sidebar
                        BixbitePlugin.getInstance().onPlayerFactionChanged(player);
                        BixbitePlugin.getInstance().getTitleManager().unlock(player.getUniqueId(), com.bixbite.title.PlayerTitle.FOUNDER);

                        // Sauvegarde
                        BixbitePlugin.getInstance().getJsonStorage().saveAsynchronously(fm.createSnapshot());

                        new FactionMenu(player).open(player);
                    } else {
                        player.sendMessage(Component.text("Erreur : une faction avec cet identifiant existe déjà.", NamedTextColor.RED));
                        player.closeInventory();
                    }
                }
        ));

        // Bouton Annuler
        set(15, new Button(
                Items.named(Material.RED_WOOL, Component.text("Annuler", NamedTextColor.RED)),
                event -> onBack.run()
        ));
    }
}
