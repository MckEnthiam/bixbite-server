package com.bixbite.menu;

import com.bixbite.BixbitePlugin;
import com.bixbite.cosmetic.border.BorderRenderer;
import com.bixbite.cosmetic.border.BorderStyle;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/** /contours : chaque joueur choisit comment il voit les bords des territoires et des zones. */
public final class BordersMenu extends Menu {

    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16};

    private final Player player;

    public BordersMenu(Player player) {
        super(Component.text("Contours", NamedTextColor.DARK_RED), 3);
        this.player = player;
    }

    @Override
    protected void build() {
        for (int i = 0; i < size(); i++) {
            set(i, Button.decoration(Items.filler()));
        }
        BorderRenderer borders = BixbitePlugin.getInstance().getBorderRenderer();
        BorderStyle current = borders.styleOf(player);
        BorderStyle[] styles = BorderStyle.values();
        for (int i = 0; i < styles.length; i++) {
            BorderStyle style = styles[i];
            boolean chosen = style == current;
            set(SLOTS[i], new Button(Items.named(style.icon(),
                    Component.text(style.label(), chosen ? NamedTextColor.GREEN : NamedTextColor.GOLD),
                    Component.text(style.description(), NamedTextColor.GRAY),
                    Component.text(chosen ? "Choisi" : "Clic : choisir", chosen ? NamedTextColor.GREEN : NamedTextColor.YELLOW)), event -> {
                borders.setStyle(player, style);
                open(player);
            }));
        }
    }
}
