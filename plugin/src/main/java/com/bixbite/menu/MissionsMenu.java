package com.bixbite.menu;

import com.bixbite.BixbitePlugin;
import com.bixbite.mission.Mission;
import com.bixbite.model.Faction;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** Missions de la semaine de la faction, avec leur progression. */
public final class MissionsMenu extends Menu {

    private static final int BAR_LENGTH = 20;

    private final Player player;
    private final Faction faction;
    private final Runnable backAction;

    public MissionsMenu(Player player, Faction faction, Runnable backAction) {
        super(Component.text("Missions - " + faction.displayName(), NamedTextColor.DARK_RED), 3);
        this.player = player;
        this.faction = faction;
        this.backAction = backAction;
    }

    @Override
    protected void build() {
        for (int i = 0; i < size(); i++) {
            set(i, Button.decoration(Items.filler()));
        }
        List<Mission> missions = BixbitePlugin.getInstance().getMissionManager().missionsOf(faction);
        int start = 13 - missions.size() + 1;
        for (int i = 0; i < missions.size(); i++) {
            Mission mission = missions.get(i);
            if (mission.type() == null) {
                continue;
            }
            int filled = mission.progress() * BAR_LENGTH / mission.target();
            Component bar = Component.text("|".repeat(filled), NamedTextColor.GREEN)
                    .append(Component.text("|".repeat(BAR_LENGTH - filled), NamedTextColor.DARK_GRAY));
            set(start + i * 2, Button.decoration(Items.named(
                    mission.done() ? Material.LIME_DYE : Material.PAPER,
                    Component.text(mission.type().label(), mission.done() ? NamedTextColor.GREEN : NamedTextColor.GOLD),
                    bar,
                    Component.text(mission.progress() + " / " + mission.target(), NamedTextColor.WHITE),
                    Component.text("Récompense : " + mission.reward() + " Bixbite au trésor", NamedTextColor.RED),
                    Component.text(mission.done() ? "Accomplie" : "En cours", mission.done() ? NamedTextColor.GREEN : NamedTextColor.GRAY))));
        }
        set(22, new Button(Items.named(Material.ARROW, Component.text("Retour", NamedTextColor.GRAY)), event -> {
            if (backAction != null) {
                backAction.run();
            } else {
                player.closeInventory();
            }
        }));
    }
}
