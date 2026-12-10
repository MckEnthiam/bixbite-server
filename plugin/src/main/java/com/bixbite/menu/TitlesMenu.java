package com.bixbite.menu;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.PlayerData;
import com.bixbite.title.PlayerTitle;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** /titres : choisir le titre affiché dans le chat parmi ceux débloqués. */
public final class TitlesMenu extends Menu {

    private final Player player;

    public TitlesMenu(Player player) {
        super(Component.text("Titres", NamedTextColor.DARK_RED), 3);
        this.player = player;
    }

    @Override
    protected void build() {
        for (int i = 0; i < size(); i++) {
            set(i, Button.decoration(Items.filler()));
        }
        BixbitePlugin plugin = BixbitePlugin.getInstance();
        PlayerData data = plugin.getFactionManager().getOrCreatePlayerData(player.getUniqueId(), player.getName());
        PlayerTitle active = plugin.getTitleManager().activeTitle(player.getUniqueId());

        PlayerTitle[] titles = PlayerTitle.values();
        int start = 13 - titles.length / 2;
        for (int i = 0; i < titles.length; i++) {
            PlayerTitle title = titles[i];
            boolean unlocked = data.hasTitle(title.name());
            boolean worn = title == active;
            Component name = Component.text(title.displayName(), unlocked ? NamedTextColor.GOLD : NamedTextColor.DARK_GRAY);
            Component state = Component.text(worn ? "Affiché" : unlocked ? "Clic : afficher" : "Verrouillé",
                    worn ? NamedTextColor.GREEN : unlocked ? NamedTextColor.YELLOW : NamedTextColor.RED);
            set(start + i, new Button(Items.named(unlocked ? Material.NAME_TAG : Material.GRAY_DYE, name,
                    Component.text(title.condition(), NamedTextColor.GRAY), state), event -> {
                if (unlocked) {
                    data.setActiveTitle(title.name());
                    plugin.getSaveScheduler().markDirty();
                    player.sendMessage(Component.text("Titre affiché : " + title.displayName(), NamedTextColor.GREEN));
                    open(player);
                }
            }));
        }
        set(22, new Button(Items.named(Material.BARRIER, Component.text("Ne plus afficher de titre", NamedTextColor.RED)), event -> {
            data.setActiveTitle(null);
            plugin.getSaveScheduler().markDirty();
            open(player);
        }));
    }
}
