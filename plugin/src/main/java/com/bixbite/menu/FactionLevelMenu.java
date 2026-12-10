package com.bixbite.menu;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Faction;
import com.bixbite.progression.FactionLevels;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** Niveau de la faction : avantages de chaque niveau et achat du suivant avec le trésor. */
public final class FactionLevelMenu extends Menu {

    private final Player player;
    private final Faction faction;
    private final Runnable backAction;

    public FactionLevelMenu(Player player, Faction faction, Runnable backAction) {
        super(Component.text("Niveau - " + faction.displayName(), NamedTextColor.DARK_RED), 4);
        this.player = player;
        this.faction = faction;
        this.backAction = backAction;
    }

    @Override
    protected void build() {
        for (int i = 0; i < size(); i++) {
            set(i, Button.decoration(Items.filler()));
        }
        FactionLevels levels = BixbitePlugin.getInstance().getFactionLevels();
        int max = levels.maxLevel();

        // Rangée 2 : un bloc par niveau (jusqu'à 9), atteint ou non
        for (int level = 1; level <= Math.min(max, 9); level++) {
            boolean reached = faction.level() >= level;
            List<Component> lore = new ArrayList<>();
            lore.add(Component.text("Chunks bonus : +" + levels.claimBonusAt(level), NamedTextColor.GREEN));
            int rows = levels.chestRowsAt(level);
            lore.add(Component.text(rows > 0 ? "Coffre de faction : " + rows * 9 + " places" : "Pas de coffre de faction", NamedTextColor.AQUA));
            lore.add(Component.text(reached ? "Atteint" : "Non atteint", reached ? NamedTextColor.GREEN : NamedTextColor.GRAY));
            set(9 + level - 1 + (9 - Math.min(max, 9)) / 2, Button.decoration(Items.named(
                    reached ? Material.EMERALD_BLOCK : Material.COAL_BLOCK,
                    Component.text("Niveau " + level, reached ? NamedTextColor.GOLD : NamedTextColor.DARK_GRAY), lore)));
        }

        long cost = levels.nextCost(faction);
        if (cost < 0) {
            set(22, Button.decoration(Items.named(Material.NETHER_STAR, Component.text("Niveau maximal atteint", NamedTextColor.GOLD))));
        } else {
            set(22, new Button(Items.named(Material.EXPERIENCE_BOTTLE,
                    Component.text("Passer au niveau " + (faction.level() + 1), NamedTextColor.GREEN),
                    Component.text("Coût : " + cost + " Bixbite (trésor : " + faction.bixbiteBalance() + ")", NamedTextColor.RED),
                    Component.text("Chef et Officiers uniquement", NamedTextColor.GRAY),
                    Component.empty(),
                    Component.text("▶ Cliquez pour améliorer", NamedTextColor.YELLOW)),
                    event -> new ConfirmMenu(
                            Component.text("Améliorer la faction ?", NamedTextColor.DARK_RED),
                            Component.text(cost + " Bixbite seront retirés du trésor.", NamedTextColor.GRAY),
                            () -> {
                                FactionLevels.UpgradeResult result = levels.upgrade(player);
                                player.sendMessage(Component.text(result.message(), result.success() ? NamedTextColor.GREEN : NamedTextColor.RED));
                                open(player);
                            },
                            () -> open(player)).open(player)));
        }

        set(31, new Button(Items.named(Material.ARROW, Component.text("Retour", NamedTextColor.GRAY)), event -> {
            if (backAction != null) {
                backAction.run();
            } else {
                player.closeInventory();
            }
        }));
    }
}
