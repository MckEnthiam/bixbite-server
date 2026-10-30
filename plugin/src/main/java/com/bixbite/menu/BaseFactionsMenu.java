package com.bixbite.menu;

import com.bixbite.BixbitePlugin;
import com.bixbite.manager.FactionManager;
import com.bixbite.model.Faction;
import com.bixbite.model.Role;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** Menu permettant de basculer librement vers l'une des factions de base (Aurore / Noone). */
public final class BaseFactionsMenu extends Menu {

    private final Player player;
    private final Runnable onBack;

    public BaseFactionsMenu(Player player, Runnable onBack) {
        super(Component.text("Factions de base", NamedTextColor.DARK_RED), 3);
        this.player = player;
        this.onBack = onBack;
    }

    @Override
    protected void build() {
        for (int i = 0; i < size(); i++) {
            set(i, Button.decoration(Items.filler()));
        }

        FactionManager fm = BixbitePlugin.getInstance().getFactionManager();
        Faction current = fm.getFactionOf(player.getUniqueId());

        List<Faction> baseFactions = new ArrayList<>();
        for (Faction f : fm.allFactions().values()) {
            if (f.isBaseFaction()) {
                baseFactions.add(f);
            }
        }

        int[] slots = {11, 15};
        for (int i = 0; i < Math.min(baseFactions.size(), slots.length); i++) {
            Faction bf = baseFactions.get(i);
            int slot = slots[i];
            boolean isCurrent = current != null && current.id().equalsIgnoreCase(bf.id());

            List<Component> lore = new ArrayList<>();
            lore.add(Component.text("Membres : " + bf.memberCount(), NamedTextColor.GRAY));
            lore.add(Component.text("Points hebdo : " + bf.weeklyPoints(), NamedTextColor.GRAY));
            lore.add(Component.empty());

            if (isCurrent) {
                lore.add(Component.text("✔ Votre faction actuelle", NamedTextColor.GREEN));
                set(slot, Button.decoration(
                        Items.named(bf.parseIcon(), Component.text(bf.displayName(), bf.parseColor()), lore)
                ));
            } else {
                lore.add(Component.text("▶ Cliquez pour rejoindre cette faction", NamedTextColor.YELLOW));
                lore.add(Component.text("(libre et sans invitation)", NamedTextColor.DARK_GRAY));

                set(slot, new Button(
                        Items.named(bf.parseIcon(), Component.text(bf.displayName(), bf.parseColor()), lore),
                        event -> new ConfirmMenu(
                                Component.text("Rejoindre " + bf.displayName(), NamedTextColor.DARK_RED),
                                Component.text("Voulez-vous rejoindre la faction de base " + bf.displayName() + " ?"),
                                () -> {
                                    fm.setPlayerMembership(player.getUniqueId(), bf.id(), Role.MEMBER);
                                    player.sendMessage(Component.text("Vous avez rejoint ", NamedTextColor.GREEN)
                                            .append(Component.text(bf.displayName(), bf.parseColor()))
                                            .append(Component.text(" !", NamedTextColor.GREEN)));
                                    BixbitePlugin.getInstance().onPlayerFactionChanged(player);
                                    BixbitePlugin.getInstance().getJsonStorage().saveAsynchronously(fm.createSnapshot());
                                    new FactionMenu(player).open(player);
                                },
                                () -> open(player)
                        ).open(player)
                ));
            }
        }

        // Bouton Retour
        set(22, new Button(
                Items.named(Material.ARROW, Component.text("Retour au menu principal", NamedTextColor.RED)),
                event -> onBack.run()
        ));
    }
}
