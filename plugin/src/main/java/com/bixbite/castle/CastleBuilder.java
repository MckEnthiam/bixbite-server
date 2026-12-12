package com.bixbite.castle;

import com.bixbite.model.Faction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.Container;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Construit, efface ou vide le château d'une faction autour de (cx, cz) selon son niveau (CastleModel) : esplanade
 * aplanie raccordée au terrain, modèle aux couleurs de la faction, station « Sortie », hologrammes (nom, niveau,
 * XP), coffres de récupération quand le château change de modèle.
 */
final class CastleBuilder {

    /** Version des modèles : un château construit avec une version plus ancienne est reconstruit au démarrage. */
    static final int VERSION = 2;
    static final int G = CastleModel.G;
    static final int BLEND = 10;
    static final String TAG = "bixbite_castle";
    private static final Set<Material> CONTAINERS = Set.of(Material.CHEST, Material.TRAPPED_CHEST, Material.BARREL,
            Material.FURNACE, Material.BLAST_FURNACE, Material.SMOKER, Material.HOPPER, Material.DROPPER,
            Material.DISPENSER, Material.BREWING_STAND);

    private final World world;
    private final int cx;
    private final int cz;
    final int level;
    final CastleModel model;

    CastleBuilder(World world, int cx, int cz, int level) {
        this.world = world;
        this.cx = cx;
        this.cz = cz;
        this.level = Math.max(0, Math.min(CastleModel.MAX_LEVEL, level));
        this.model = CastleModel.of(this.level);
    }

    /** Point d'arrivée : dans la cour, face au château. */
    Location spawn() {
        int[] s = model.spawn();
        return new Location(world, cx + s[0] + 0.5, model.ground() + 1, cz + s[1] + 0.5, 180f, 0f);
    }

    /** Emplacement du cœur (cristal posé au centre du bloc, sur le sol de la cour). */
    Location heart() {
        int[] h = model.heart();
        return new Location(world, cx + h[0] + 0.5, model.ground() + 1, cz + h[1] + 0.5);
    }

    Location exitStation() {
        int[] e = model.exit();
        return new Location(world, cx + e[0], model.ground() + 1, cz + e[1]);
    }

    /** Vrai si ce lieu est dans l'emprise du château (esplanade comprise). */
    boolean contains(Location location) {
        int r = model.flat() + BLEND;
        return location.getWorld() != null && location.getWorld().equals(world)
                && Math.abs(location.getBlockX() - cx) <= r && Math.abs(location.getBlockZ() - cz) <= r;
    }

    void build(Faction faction, List<ItemStack> recovered) {
        int r = model.flat() + BLEND;
        loadChunks(r);
        removeHolograms();
        esplanade();
        CastleCanvas canvas = new CastleCanvas(world, cx, cz);
        model.build(canvas, CastleCanvas.Palette.of(Color.fromRGB(faction.parseColor().value())));
        int[] e = model.exit();
        canvas.set(e[0], model.ground() + 1, e[1], Material.CRYING_OBSIDIAN);
        hologram(e[0] + 0.5, model.ground() + 4.85, e[1] + 0.5, Component.text("Sortie", NamedTextColor.RED, TextDecoration.BOLD));
        hologram(e[0] + 0.5, model.ground() + 4.55, e[1] + 0.5, Component.text("Clic droit", NamedTextColor.GRAY));
        holograms(faction);
        if (recovered != null && !recovered.isEmpty()) {
            recover(canvas, recovered);
        }
    }

    /** Nom, niveau et XP du château, au-dessus de l'arrivée. */
    void holograms(Faction faction) {
        for (Entity entity : world.getNearbyEntities(spawn(), 4, 6, 4)) {
            if (entity.getScoreboardTags().contains(TAG + "_info")) {
                entity.remove();
            }
        }
        int[] s = model.spawn();
        double y = model.ground() + 3.6;
        Component progress = level >= CastleModel.MAX_LEVEL
                ? Component.text("Niveau " + level + " - Légendaire", NamedTextColor.GOLD)
                : Component.text("Niveau " + level + "  -  " + faction.castleXp() + " / " + CastleModel.xpToNext(level) + " XP", NamedTextColor.GOLD);
        hologram(s[0] + 0.5, y + 0.3, s[1] - 2.5, Component.text("Château de " + faction.displayName(), faction.parseColor(), TextDecoration.BOLD), "_info");
        hologram(s[0] + 0.5, y, s[1] - 2.5, progress, "_info");
    }

    /** Vide tous les contenants de l'emprise (coffres, tonneaux, fours, boîtes de Shulker...) et rend leur contenu. */
    List<ItemStack> collect() {
        int r = model.flat() + BLEND;
        loadChunks(r);
        List<ItemStack> items = new ArrayList<>();
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                for (int y = G - 8; y <= G + model.top(); y++) {
                    Block block = world.getBlockAt(cx + x, y, cz + z);
                    Material type = block.getType();
                    if (Tag.SHULKER_BOXES.isTagged(type)) {
                        BlockState state = block.getState();
                        ItemStack box = new ItemStack(type);
                        if (state instanceof ShulkerBox && box.getItemMeta() instanceof BlockStateMeta meta) {
                            meta.setBlockState(state);
                            box.setItemMeta(meta);
                        }
                        items.add(box);
                        block.setType(Material.AIR, false);
                    } else if (CONTAINERS.contains(type) && block.getState(false) instanceof Container container) {
                        Inventory inventory = container instanceof Chest chest ? chest.getBlockInventory() : container.getInventory();
                        for (ItemStack item : inventory.getContents()) {
                            if (item != null && !item.getType().isAir()) {
                                items.add(item.clone());
                            }
                        }
                        inventory.clear();
                    }
                }
            }
        }
        return items;
    }

    /** Efface le château et rend le terrain naturel. */
    void erase() {
        int r = model.flat() + BLEND + 2;
        loadChunks(r);
        removeHolograms();
        int minY = world.getMinHeight();
        CastleCanvas canvas = new CastleCanvas(world, cx, cz);
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                for (int y = CastleTerrain.BASE - 8; y <= G + model.top(); y++) {
                    canvas.set(x, y, z, CastleTerrain.natural(cx + x, y, cz + z, minY));
                }
            }
        }
    }

    // ------------------------------------------------------------------ parties

    private void esplanade() {
        int flat = model.flat();
        int r = flat + BLEND;
        CastleCanvas canvas = new CastleCanvas(world, cx, cz);
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                int d = Math.max(Math.abs(x), Math.abs(z));
                int natural = CastleTerrain.height(cx + x, cz + z);
                int target = d <= flat ? G : (int) Math.round(G + (natural - G) * (d - flat) / (double) BLEND);
                int top = G + model.top();
                for (int y = CastleTerrain.BASE - 6; y <= top; y++) {
                    Material m = y < target - 3 ? Material.STONE : y < target ? Material.DIRT
                            : y == target ? Material.GRASS_BLOCK : Material.AIR;
                    canvas.set(x, y, z, m);
                }
            }
        }
    }

    /** Coffres de récupération dans la cour : quatre par rangée, un bloc d'écart, rangées vers le nord. */
    private void recover(CastleCanvas canvas, List<ItemStack> items) {
        int[] start = model.recovery();
        int y = model.ground() + 1;
        int index = 0;
        int chest = 0;
        while (index < items.size()) {
            int x = start[0] + (chest % 4) * 2;
            int z = start[1] - (chest / 4) * 2;
            canvas.facing(x, y, z, Material.CHEST, org.bukkit.block.BlockFace.SOUTH);
            if (canvas.block(x, y, z).getState(false) instanceof Container container) {
                Inventory inventory = container.getInventory();
                while (index < items.size() && inventory.firstEmpty() >= 0) {
                    inventory.addItem(items.get(index++));
                }
            }
            chest++;
        }
        hologram(start[0] + 0.5, y + 1.3, start[1] + 0.5, Component.text("Coffres récupérés (" + chest + ")", NamedTextColor.YELLOW));
    }

    // ------------------------------------------------------------------ outils

    private void loadChunks(int radius) {
        for (int x = (cx - radius) >> 4; x <= (cx + radius) >> 4; x++) {
            for (int z = (cz - radius) >> 4; z <= (cz + radius) >> 4; z++) {
                world.getChunkAt(x, z).load(true);
            }
        }
    }

    private void removeHolograms() {
        int r = model.flat() + BLEND;
        for (Entity entity : world.getNearbyEntities(new Location(world, cx, G + 40, cz), r + 20, 80, r + 20)) {
            if (entity.getScoreboardTags().contains(TAG) || entity.getScoreboardTags().contains(TAG + "_info")) {
                entity.remove();
            }
        }
    }

    private void hologram(double x, double y, double z, Component text) {
        hologram(x, y, z, text, "");
    }

    private void hologram(double x, double y, double z, Component text, String suffix) {
        world.spawn(new Location(world, cx + x, y, cz + z), ArmorStand.class, stand -> {
            stand.setMarker(true);
            stand.setInvisible(true);
            stand.setGravity(false);
            stand.setInvulnerable(true);
            stand.setPersistent(true);
            stand.customName(text);
            stand.setCustomNameVisible(true);
            stand.addScoreboardTag(TAG + suffix);
        });
    }
}
