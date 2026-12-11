package com.bixbite.menu;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Faction;
import com.bixbite.model.Role;
import com.bixbite.territory.ChunkPos;
import com.bixbite.territory.ClaimManager;
import com.bixbite.territory.ClaimResult;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Carte du territoire en menu coffre : 9 x 5 chunks centrés sur le joueur, nord en haut.
 * Clic sur un chunk libre : revendiquer. Clic sur un chunk de la faction : abandonner (avec confirmation).
 * Vitres colorées uniquement, lisibles sur tous les clients.
 */
public final class TerritoryMenu extends Menu {

    private static final int MAP_COLUMNS = 9;
    private static final int MAP_ROWS = 5;

    private final Player player;
    private final Runnable backAction;

    public TerritoryMenu(Player player, Runnable backAction) {
        super(Component.text("Territoire - carte", NamedTextColor.DARK_RED), 6);
        this.player = player;
        this.backAction = backAction;
    }

    @Override
    protected void build() {
        BixbitePlugin plugin = BixbitePlugin.getInstance();
        ClaimManager claims = plugin.getClaimManager();
        Faction faction = plugin.getFactionManager().getFactionOf(player.getUniqueId());
        Role role = plugin.getFactionManager().getRoleOf(player.getUniqueId());
        boolean canManage = faction != null && !faction.isBaseFaction() && role != null && role.isAtLeast(Role.OFFICER);
        ChunkPos center = ChunkPos.of(player.getLocation());

        for (int row = 0; row < MAP_ROWS; row++) {
            for (int col = 0; col < MAP_COLUMNS; col++) {
                ChunkPos pos = center.offset(col - MAP_COLUMNS / 2, row - MAP_ROWS / 2);
                set(row * 9 + col, chunkButton(pos, pos.equals(center), faction, canManage));
            }
        }

        for (int slot = 45; slot < 54; slot++) {
            set(slot, Button.decoration(Items.filler()));
        }
        set(45, Button.decoration(summaryItem(faction, claims)));
        set(46, Button.decoration(Items.named(Material.COMPASS, Component.text("Légende", NamedTextColor.GOLD),
                Component.text("Nord en haut, vous êtes au centre (vitre pleine)", NamedTextColor.GRAY),
                Component.text("Vert : votre territoire", NamedTextColor.GREEN),
                Component.text("Rouge : autre faction", NamedTextColor.RED),
                Component.text("Violet : zone à capturer", NamedTextColor.LIGHT_PURPLE),
                Component.text("Blanc : libre", NamedTextColor.WHITE))));
        set(49, new Button(Items.named(Material.ARROW, Component.text("Retour", NamedTextColor.GRAY)), event -> {
            if (backAction != null) {
                backAction.run();
            } else {
                player.closeInventory();
            }
        }));
        set(53, new Button(Items.named(Material.EMERALD, Component.text("Actualiser", NamedTextColor.GREEN),
                Component.text("Recentre la carte sur votre position", NamedTextColor.GRAY)), event -> open(player)));
    }

    private Button chunkButton(ChunkPos pos, boolean here, Faction faction, boolean canManage) {
        ClaimManager claims = BixbitePlugin.getInstance().getClaimManager();
        Faction owner = claims.ownerAt(pos);
        boolean own = owner != null && faction != null && owner.id().equals(faction.id());
        boolean reserved = owner == null && claims.isReserved(pos);

        Material material;
        Component name;
        if (own) {
            material = here ? Material.LIME_STAINED_GLASS : Material.LIME_STAINED_GLASS_PANE;
            name = Component.text("Votre territoire", NamedTextColor.GREEN);
        } else if (owner != null) {
            material = here ? Material.RED_STAINED_GLASS : Material.RED_STAINED_GLASS_PANE;
            name = Component.text("Territoire de ", NamedTextColor.RED).append(Component.text(owner.displayName(), owner.parseColor()));
        } else if (reserved) {
            material = here ? Material.PURPLE_STAINED_GLASS : Material.PURPLE_STAINED_GLASS_PANE;
            name = Component.text("Zone à capturer", NamedTextColor.LIGHT_PURPLE);
        } else {
            material = here ? Material.WHITE_STAINED_GLASS : Material.WHITE_STAINED_GLASS_PANE;
            name = Component.text("Chunk libre", NamedTextColor.WHITE);
        }

        List<Component> lore = new ArrayList<>();
        if (here) {
            lore.add(Component.text("Vous êtes ici", NamedTextColor.YELLOW));
        }
        lore.add(Component.text("Chunk " + pos.x() + ", " + pos.z(), NamedTextColor.GRAY));
        lore.add(Component.text(pos.blockRange(), NamedTextColor.DARK_GRAY));
        if (canManage && owner == null && !reserved) {
            lore.add(Component.empty());
            lore.add(Component.text("Clic : revendiquer (" + claims.claimCost() + " Bixbite)", NamedTextColor.YELLOW));
        } else if (canManage && own) {
            lore.add(Component.empty());
            lore.add(Component.text("Clic : abandonner", NamedTextColor.YELLOW));
        }

        return new Button(Items.named(material, name, lore), event -> {
            if (!canManage) {
                return;
            }
            if (own) {
                confirmUnclaim(pos);
            } else if (owner == null && !reserved) {
                com.bixbite.territory.ClaimResult result = claims.claim(player, pos);
                report(result);
                if (result == com.bixbite.territory.ClaimResult.CLAIMED) {
                    com.bixbite.territory.ClaimAnimation.play(player, pos, claims.ownerAt(pos));
                }
                open(player);
            }
        });
    }

    private void confirmUnclaim(ChunkPos pos) {
        new ConfirmMenu(
                Component.text("Abandonner ce chunk ?", NamedTextColor.DARK_RED),
                Component.text("Le chunk " + pos.x() + ", " + pos.z() + " redeviendra libre (aucun remboursement).", NamedTextColor.GRAY),
                () -> {
                    report(BixbitePlugin.getInstance().getClaimManager().unclaim(player, pos));
                    open(player);
                },
                () -> open(player)
        ).open(player);
    }

    private void report(ClaimResult result) {
        player.sendMessage(Component.text(result.message(), result.success() ? NamedTextColor.GREEN : NamedTextColor.RED));
        BixbitePlugin.getInstance().getSidebarManager().update(player);
    }

    private static org.bukkit.inventory.ItemStack summaryItem(Faction faction, ClaimManager claims) {
        if (faction == null) {
            return Items.named(Material.MAP, Component.text("Territoire", NamedTextColor.GOLD),
                    Component.text("Vous n'avez pas de faction.", NamedTextColor.GRAY));
        }
        if (faction.isBaseFaction()) {
            return Items.named(Material.MAP, Component.text("Territoire", NamedTextColor.GOLD),
                    Component.text("Les factions de base n'ont pas de territoire.", NamedTextColor.GRAY),
                    Component.text("Créez votre faction pour revendiquer des chunks.", NamedTextColor.GRAY));
        }
        return Items.named(Material.FILLED_MAP, Component.text("Territoire de " + faction.displayName(), NamedTextColor.GOLD),
                Component.text("Chunks : " + claims.countFor(faction.id()) + " / " + claims.maxClaimsFor(faction), NamedTextColor.WHITE),
                Component.text("Coût d'un chunk : " + claims.claimCost() + " Bixbite (trésor)", NamedTextColor.RED),
                Component.text("Trésor : " + faction.bixbiteBalance() + " Bixbite", NamedTextColor.RED),
                Component.empty(),
                Component.text("Chef et Officiers uniquement", NamedTextColor.GRAY));
    }
}
