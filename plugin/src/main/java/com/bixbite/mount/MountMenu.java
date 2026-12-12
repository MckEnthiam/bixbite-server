package com.bixbite.mount;

import com.bixbite.BixbitePlugin;
import com.bixbite.cosmetic.PackSounds;
import com.bixbite.menu.Button;
import com.bixbite.menu.Menu;
import com.bixbite.progression.PlayerLevels;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Écurie (/monture) : en-tête avec le niveau et la progression, une case par monture (débloquée : clic gauche =
 * l'appeler, clic droit = la choisir comme favorite ; verrouillée : niveau requis), renvoyer la monture.
 */
final class MountMenu extends Menu {

    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

    private final Player player;
    private final MountManager mounts;

    MountMenu(Player player, MountManager mounts) {
        super(Component.text("Écurie", NamedTextColor.DARK_RED), 5);
        this.player = player;
        this.mounts = mounts;
    }

    @Override
    protected void build() {
        for (int i = 0; i < size(); i++) {
            set(i, Button.decoration(Items.filler()));
        }
        PlayerLevels levels = BixbitePlugin.getInstance().getPlayerLevels();
        int level = levels.level(player);
        long total = BixbitePlugin.getInstance().getFactionManager()
                .getOrCreatePlayerData(player.getUniqueId(), player.getName()).totalPoints();
        List<Component> lore = new ArrayList<>();
        if (level < PlayerLevels.MAX) {
            long from = levels.pointsFor(level);
            long to = levels.pointsFor(level + 1);
            lore.add(Component.text(bar((double) (total - from) / Math.max(1, to - from)), NamedTextColor.GOLD));
            lore.add(Component.text((total - from) + " / " + (to - from) + " points vers le niveau " + (level + 1), NamedTextColor.GRAY));
        }
        lore.add(Component.text("Gagnez des points (minage, bûcheronnage, combats)", NamedTextColor.DARK_GRAY));
        lore.add(Component.text("pour monter de niveau et débloquer des montures.", NamedTextColor.DARK_GRAY));
        set(4, Button.decoration(Items.playerHead(player, Component.text("Niveau " + level, NamedTextColor.GOLD, TextDecoration.BOLD),
                lore.toArray(new Component[0]))));
        MountType favorite = mounts.favorite(player);
        MountType[] types = MountType.values();
        for (int i = 0; i < types.length && i < SLOTS.length; i++) {
            MountType type = types[i];
            set(SLOTS[i], button(type, level >= type.level, type == favorite));
        }
        set(40, new Button(Items.named(Material.LEAD, Component.text("Renvoyer ma monture", NamedTextColor.YELLOW)), event -> {
            mounts.dismiss(player);
            player.closeInventory();
        }));
    }

    private Button button(MountType type, boolean unlocked, boolean favorite) {
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text(type.description, NamedTextColor.GRAY));
        if (type.speed > 0) {
            lore.add(Component.text("Vitesse " + stars(type.speed, 0.14, 0.36) + "  Saut " + stars(type.jump, 0.5, 1.06), NamedTextColor.YELLOW));
        }
        lore.add(Component.empty());
        if (unlocked) {
            lore.add(Component.text("Clic gauche : l'appeler", NamedTextColor.GREEN));
            lore.add(Component.text("Clic droit : favorite (/monture appeler)", NamedTextColor.GREEN));
            if (favorite) {
                lore.add(Component.text("Monture favorite", NamedTextColor.GOLD));
            }
        } else {
            lore.add(Component.text("Débloquée au niveau " + type.level, NamedTextColor.DARK_GRAY));
        }
        Material icon = unlocked ? type.icon : Material.GRAY_DYE;
        ItemStack item = Items.named(icon, Component.text(type.label + (unlocked ? "" : " (niv. " + type.level + ")"),
                unlocked ? NamedTextColor.GOLD : NamedTextColor.GRAY), lore);
        item.editMeta(meta -> {
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
            if (favorite) {
                meta.setEnchantmentGlintOverride(true);
            }
        });
        return new Button(item, event -> {
            if (!unlocked) {
                PackSounds.DENY.play(player, 0.8f, 1f);
                return;
            }
            if (event.isRightClick()) {
                mounts.setFavorite(player, type);
                new MountMenu(player, mounts).open(player);
                return;
            }
            String error = mounts.summon(player, type);
            if (error != null) {
                player.sendMessage(Component.text(error, NamedTextColor.RED));
                PackSounds.DENY.play(player, 0.8f, 1f);
            } else {
                player.closeInventory();
            }
        });
    }

    private static String bar(double ratio) {
        int filled = (int) Math.round(Math.max(0, Math.min(1, ratio)) * 20);
        return "|".repeat(filled) + ".".repeat(20 - filled);
    }

    private static String stars(double value, double min, double max) {
        int n = 1 + (int) Math.round(Math.max(0, Math.min(1, (value - min) / (max - min))) * 4);
        return "*".repeat(n) + "-".repeat(5 - n);
    }
}
