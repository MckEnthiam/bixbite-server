package com.bixbite.menu;

import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.Objects;

/** Menu générique de confirmation (3 rangées). */
public final class ConfirmMenu extends Menu {

    private final Component infoMessage;
    private final Runnable onConfirm;
    private final Runnable onCancel;

    public ConfirmMenu(Component title, Component infoMessage, Runnable onConfirm, Runnable onCancel) {
        super(title, 3);
        this.infoMessage = Objects.requireNonNull(infoMessage, "infoMessage");
        this.onConfirm = Objects.requireNonNull(onConfirm, "onConfirm");
        this.onCancel = Objects.requireNonNull(onCancel, "onCancel");
    }

    @Override
    protected void build() {
        for (int i = 0; i < size(); i++) {
            set(i, Button.decoration(Items.filler()));
        }

        // Info centrale
        set(13, Button.decoration(
                Items.named(Material.PAPER, Component.text("Information", NamedTextColor.GOLD), infoMessage)
        ));

        // Confirmer (Laine verte)
        set(11, new Button(
                Items.named(Material.LIME_WOOL, Component.text("Confirmer", NamedTextColor.GREEN)),
                event -> onConfirm.run()
        ));

        // Annuler (Laine rouge)
        set(15, new Button(
                Items.named(Material.RED_WOOL, Component.text("Annuler", NamedTextColor.RED)),
                event -> onCancel.run()
        ));
    }
}
