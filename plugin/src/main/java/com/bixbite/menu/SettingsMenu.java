package com.bixbite.menu;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.PlayerData;
import com.bixbite.util.ChatPrompt;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Réglages du joueur (objet « Réglages » du lobby, /reglages) : contours, titre, skin, montures, sidebar, barre de semaine, pack. */
public final class SettingsMenu extends Menu {

    private final Player player;

    public SettingsMenu(Player player) {
        super(Component.text("Réglages", NamedTextColor.DARK_RED), 3);
        this.player = player;
    }

    @Override
    protected void build() {
        for (int i = 0; i < size(); i++) {
            set(i, Button.decoration(Items.filler()));
        }
        BixbitePlugin plugin = BixbitePlugin.getInstance();
        PlayerData data = plugin.getFactionManager().getOrCreatePlayerData(player.getUniqueId(), player.getName());

        set(10, new Button(Items.named(Material.LOOM, Component.text("Contours de territoire", NamedTextColor.GOLD),
                Component.text("Actuel : " + plugin.getBorderRenderer().styleOf(player).label(), NamedTextColor.GRAY)),
                event -> new BordersMenu(player).open(player)));
        set(11, new Button(Items.named(Material.NAME_TAG, Component.text("Titre", NamedTextColor.GOLD),
                Component.text("Titre affiché dans le chat", NamedTextColor.GRAY)),
                event -> new TitlesMenu(player).open(player)));
        set(12, new Button(Items.named(Material.ARMOR_STAND, Component.text("Skin", NamedTextColor.GOLD),
                Component.text("Actuel : " + (data.skinName() != null ? data.skinName() : "par défaut"), NamedTextColor.GRAY),
                Component.text("Clic gauche : copier le skin d'un joueur", NamedTextColor.YELLOW),
                Component.text("Clic droit : skin par défaut", NamedTextColor.YELLOW)), event -> {
            if (event.isRightClick()) {
                player.closeInventory();
                plugin.getSkinService().reset(player);
                return;
            }
            ChatPrompt.start(plugin, player, Component.text("Pseudo du compte Minecraft dont vous voulez le skin :", NamedTextColor.GOLD),
                    name -> plugin.getSkinService().change(player, name.trim()), () -> open(player));
        }));
        set(13, new Button(Items.named(Material.SADDLE, Component.text("Montures", NamedTextColor.GOLD),
                Component.text("Écurie : débloquées par votre niveau", NamedTextColor.GRAY)), event -> player.performCommand("monture")));
        set(14, new Button(Items.named(Material.OAK_SIGN, Component.text("Sidebar", NamedTextColor.GOLD),
                Component.text(data.isSidebarHidden() ? "Masquée" : "Affichée", NamedTextColor.GRAY),
                Component.text("Clic : basculer", NamedTextColor.YELLOW)), event -> {
            player.performCommand("sidebar");
            open(player);
        }));
        set(15, new Button(Items.named(Material.CLOCK, Component.text("Barre de la semaine", NamedTextColor.GOLD),
                Component.text(data.isBossbarHidden() ? "Masquée" : "Affichée", NamedTextColor.GRAY),
                Component.text("Clic : basculer", NamedTextColor.YELLOW)), event -> {
            player.performCommand("bossbar");
            open(player);
        }));
        set(16, new Button(Items.named(Material.PAINTING, Component.text("Pack de ressources", NamedTextColor.GOLD),
                Component.text("Le recharger", NamedTextColor.GRAY)), event -> {
            player.closeInventory();
            player.performCommand("pack");
        }));
    }
}
