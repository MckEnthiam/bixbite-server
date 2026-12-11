package com.bixbite.menu;

import com.bixbite.BixbitePlugin;
import com.bixbite.cosmetic.Emblem;
import com.bixbite.model.Faction;
import com.bixbite.model.Role;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** /f embleme : le chef choisit l'emblème affiché devant le nom des membres (tête, chat). */
public final class EmblemMenu extends Menu {

    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 19, 20, 21, 22, 23, 24};

    private final Player player;
    private final Faction faction;
    private final Runnable back;

    public EmblemMenu(Player player, Faction faction, Runnable back) {
        super(Component.text("Emblème de faction", NamedTextColor.DARK_RED), 4);
        this.player = player;
        this.faction = faction;
        this.back = back;
    }

    @Override
    protected void build() {
        for (int i = 0; i < size(); i++) {
            set(i, Button.decoration(Items.filler()));
        }
        BixbitePlugin plugin = BixbitePlugin.getInstance();
        Role role = plugin.getFactionManager().getRoleOf(player.getUniqueId());
        boolean canEdit = role == Role.LEADER && !faction.isBaseFaction();
        Emblem current = Emblem.of(faction);
        Emblem[] emblems = Emblem.values();
        for (int i = 0; i < emblems.length && i < SLOTS.length; i++) {
            Emblem emblem = emblems[i];
            boolean chosen = emblem == current;
            set(SLOTS[i], new Button(Items.named(emblem.icon(),
                    Component.text(emblem.label(), chosen ? NamedTextColor.GREEN : faction.parseColor()),
                    Component.text(chosen ? "Emblème actuel" : canEdit ? "Clic : choisir" : "Seul le chef choisit l'emblème",
                            chosen ? NamedTextColor.GREEN : canEdit ? NamedTextColor.YELLOW : NamedTextColor.GRAY)), event -> {
                if (canEdit && !chosen) {
                    faction.setEmblem(emblem.name());
                    plugin.getSaveScheduler().markDirty();
                    open(player);
                }
            }));
        }
        set(31, new Button(Items.named(Material.ARROW, Component.text("Retour", NamedTextColor.GRAY)), event -> back.run()));
    }
}
