package com.bixbite.menu.creation;

import com.bixbite.menu.Button;
import com.bixbite.menu.Menu;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Étape 2 de création : choix de la couleur via une grille de laines. */
public final class ColorPickerMenu extends Menu {

    public record ColorOption(Material material, String colorName, NamedTextColor textColor, String frenchLabel) {}

    private static final List<ColorOption> AVAILABLE_COLORS = List.of(
            new ColorOption(Material.WHITE_WOOL, "WHITE", NamedTextColor.WHITE, "Blanc"),
            new ColorOption(Material.ORANGE_WOOL, "GOLD", NamedTextColor.GOLD, "Orange"),
            new ColorOption(Material.MAGENTA_WOOL, "LIGHT_PURPLE", NamedTextColor.LIGHT_PURPLE, "Magenta"),
            new ColorOption(Material.LIGHT_BLUE_WOOL, "AQUA", NamedTextColor.AQUA, "Bleu ciel"),
            new ColorOption(Material.YELLOW_WOOL, "YELLOW", NamedTextColor.YELLOW, "Jaune"),
            new ColorOption(Material.LIME_WOOL, "GREEN", NamedTextColor.GREEN, "Vert clair"),
            new ColorOption(Material.PINK_WOOL, "LIGHT_PURPLE", NamedTextColor.LIGHT_PURPLE, "Rose"),
            new ColorOption(Material.GRAY_WOOL, "GRAY", NamedTextColor.GRAY, "Gris"),
            new ColorOption(Material.LIGHT_GRAY_WOOL, "GRAY", NamedTextColor.GRAY, "Gris clair"),
            new ColorOption(Material.CYAN_WOOL, "DARK_AQUA", NamedTextColor.DARK_AQUA, "Cyan"),
            new ColorOption(Material.PURPLE_WOOL, "DARK_PURPLE", NamedTextColor.DARK_PURPLE, "Violet"),
            new ColorOption(Material.BLUE_WOOL, "BLUE", NamedTextColor.BLUE, "Bleu"),
            new ColorOption(Material.BROWN_WOOL, "DARK_GRAY", NamedTextColor.DARK_GRAY, "Brun"),
            new ColorOption(Material.GREEN_WOOL, "DARK_GREEN", NamedTextColor.DARK_GREEN, "Vert foncé"),
            new ColorOption(Material.BLACK_WOOL, "BLACK", NamedTextColor.BLACK, "Noir")
    );

    // Couleurs interdites (réservées à Bixbite et aux factions de base)
    private static final Set<String> FORBIDDEN_COLORS = Set.of(
            "RED", "DARK_RED", "GOLD", "DARK_GRAY"
    );

    private final Player player;
    private final FactionCreationContext context;
    private final Runnable onBack;

    public ColorPickerMenu(Player player, FactionCreationContext context, Runnable onBack) {
        super(Component.text("Création : Choisir une couleur", NamedTextColor.DARK_RED), 4);
        this.player = player;
        this.context = context;
        this.onBack = onBack;
    }

    @Override
    protected void build() {
        for (int i = 0; i < size(); i++) {
            set(i, Button.decoration(Items.filler()));
        }

        List<ColorOption> filtered = new ArrayList<>();
        for (ColorOption option : AVAILABLE_COLORS) {
            if (!FORBIDDEN_COLORS.contains(option.colorName())) {
                filtered.add(option);
            }
        }

        // Centrage des laines sur les rangées 1 et 2 (slots 10 à 16 et 19 à 25)
        int[] usableSlots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25
        };

        for (int i = 0; i < Math.min(filtered.size(), usableSlots.length); i++) {
            ColorOption opt = filtered.get(i);
            int slot = usableSlots[i];
            set(slot, new Button(
                    Items.named(opt.material(),
                            Component.text(opt.frenchLabel(), opt.textColor()),
                            Component.text("Cliquez pour choisir cette couleur", NamedTextColor.GRAY)),
                    event -> {
                        context.setColor(opt.colorName());
                        new IconPickerMenu(player, context, () -> open(player)).open(player);
                    }
            ));
        }

        // Bouton Retour
        set(31, new Button(
                Items.named(Material.BARRIER, Component.text("Annuler", NamedTextColor.RED)),
                event -> onBack.run()
        ));
    }
}
