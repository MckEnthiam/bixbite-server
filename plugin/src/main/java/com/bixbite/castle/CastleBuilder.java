package com.bixbite.castle;

import com.bixbite.cosmetic.border.DyePalette;
import com.bixbite.model.Faction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;

import java.util.Random;

/**
 * Construit (ou efface) le château d'une faction autour de (cx, cz) : esplanade aplanie, enceinte crénelée à
 * quatre tours coniques, porte au sud, donjon de trois étages (tonneaux au rez-de-chaussée), flèche à deux cornes
 * portant l'Œil de Bixbite. Couleur de la faction : bandeaux, vitraux, bannières, pointes des tours.
 */
final class CastleBuilder {

    static final int G = CastleTerrain.BASE + 1;   // niveau du sol de l'esplanade
    static final int FLAT = 34;                     // demi-côté de l'esplanade aplanie
    static final int BLEND = 10;                    // raccord progressif avec le terrain
    static final int WALL = 22;                     // demi-côté de l'enceinte
    static final int KEEP = 8;                      // demi-côté du donjon
    static final int[] EXIT = {-4, 18};             // station « Sortie » (relative au centre)
    static final String TAG = "bixbite_castle";

    private final World world;
    private final int cx;
    private final int cz;
    private final Random random;

    CastleBuilder(World world, int cx, int cz) {
        this.world = world;
        this.cx = cx;
        this.cz = cz;
        this.random = new Random(cx * 31L + cz);
    }

    /** Point d'arrivée : dans la cour, face au donjon. */
    Location spawn() {
        return new Location(world, cx + 0.5, G + 1, cz + 16.5, 180f, 0f);
    }

    Location exitStation() {
        return new Location(world, cx + EXIT[0], G + 1, cz + EXIT[1]);
    }

    void build(Faction faction) {
        loadChunks(FLAT + BLEND);
        removeHolograms();
        Material band = DyePalette.material(color(faction), "_CONCRETE");
        Material glass = DyePalette.material(color(faction), "_STAINED_GLASS");
        esplanade();
        walls(band);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                tower(sx, sz, band);
            }
        }
        keep(band, glass);
        spire();
        courtyard();
        banners(DyePalette.material(color(faction), "_WALL_BANNER"));
        set(EXIT[0], G + 1, EXIT[1], Material.CRYING_OBSIDIAN);
        hologram(EXIT[0] + 0.5, G + 2.35, EXIT[1] + 0.5, Component.text("Sortie", NamedTextColor.RED, TextDecoration.BOLD));
        hologram(EXIT[0] + 0.5, G + 2.05, EXIT[1] + 0.5, Component.text("Clic droit", NamedTextColor.GRAY));
        hologram(0.5, G + 8.4, WALL + 1.5, Component.text("Château de " + faction.displayName(), faction.parseColor(), TextDecoration.BOLD));
    }

    /** Efface le château et rend le terrain naturel. */
    void erase() {
        int r = FLAT + BLEND + 2;
        loadChunks(r);
        removeHolograms();
        int minY = world.getMinHeight();
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                int top = Math.max(Math.abs(x), Math.abs(z)) <= WALL + 6 ? G + 60 : G + 26;
                for (int y = CastleTerrain.BASE - 8; y <= top; y++) {
                    setIfDiffers(x, y, z, CastleTerrain.natural(cx + x, y, cz + z, minY));
                }
            }
        }
    }

    // ------------------------------------------------------------------ parties

    private void esplanade() {
        int r = FLAT + BLEND;
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                int d = Math.max(Math.abs(x), Math.abs(z));
                int natural = CastleTerrain.height(cx + x, cz + z);
                int target = d <= FLAT ? G : (int) Math.round(G + (natural - G) * (d - FLAT) / (double) BLEND);
                for (int y = CastleTerrain.BASE - 6; y <= G + 26; y++) {
                    Material m = y < target - 3 ? Material.STONE : y < target ? Material.DIRT
                            : y == target ? Material.GRASS_BLOCK : Material.AIR;
                    setIfDiffers(x, y, z, m);
                }
            }
        }
    }

    private void walls(Material band) {
        for (int x = -WALL; x <= WALL; x++) {
            for (int z = -WALL; z <= WALL; z++) {
                int d = Math.max(Math.abs(x), Math.abs(z));
                if (d < WALL - 1) {
                    continue;
                }
                for (int y = G; y <= G + 9; y++) {
                    set(x, y, z, y == G + 6 && d == WALL ? band : stone(Material.DEEPSLATE_BRICKS, Material.CRACKED_DEEPSLATE_BRICKS));
                }
                if (d == WALL && (x + z) % 2 == 0) {
                    set(x, G + 10, z, Material.DEEPSLATE_BRICK_WALL);
                }
            }
        }
        // porte sud, en arc
        for (int x = -2; x <= 2; x++) {
            int top = Math.abs(x) == 2 ? G + 4 : G + 5;
            for (int y = G + 1; y <= top; y++) {
                set(x, y, WALL, Material.AIR);
                set(x, y, WALL - 1, Material.AIR);
            }
        }
        // échelles vers le chemin de ronde, de part et d'autre de la porte
        for (int x : new int[]{-5, 5}) {
            for (int y = G + 1; y <= G + 9; y++) {
                ladder(x, y, WALL - 2, BlockFace.NORTH);
            }
        }
    }

    private void tower(int sx, int sz, Material band) {
        int tx = sx * WALL;
        int tz = sz * WALL;
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                double r = Math.hypot(x, z);
                if (r > 4.6) {
                    continue;
                }
                boolean shell = r > 3.4;
                for (int y = G + 1; y <= G + 16; y++) {
                    Material m;
                    if (shell) {
                        m = y == G + 12 ? band : stone(Material.DEEPSLATE_BRICKS, Material.CRACKED_DEEPSLATE_BRICKS);
                    } else {
                        m = y == G + 9 || y == G + 16 ? Material.DARK_OAK_PLANKS : Material.AIR;
                    }
                    set(tx + x, y, tz + z, m);
                }
                // toit conique
                for (int k = 0; k < 9; k++) {
                    if (r <= 4.6 - k * 0.55) {
                        set(tx + x, G + 17 + k, tz + z, k % 3 == 2 ? Material.POLISHED_BLACKSTONE_BRICKS : Material.BLACKSTONE);
                    }
                }
            }
        }
        set(tx, G + 26, tz, band);
        set(tx, G + 27, tz, Material.BLACKSTONE_WALL);
        // porte sur la cour (diagonale) et passages vers le chemin de ronde
        for (int k = 2; k <= 5; k++) {
            for (int y = G + 1; y <= G + 2; y++) {
                set(tx - sx * k, y, tz - sz * k, Material.AIR);
                set(tx - sx * k, y, tz - sz * (k - 1), Material.AIR);
                set(tx - sx * (k - 1), y, tz - sz * k, Material.AIR);
            }
        }
        for (int k = 3; k <= 5; k++) {
            for (int y = G + 10; y <= G + 11; y++) {
                set(tx - sx * k, y, tz, Material.AIR);
                set(tx, y, tz - sz * k, Material.AIR);
            }
        }
        // pilier central et échelle jusqu'à l'étage
        for (int y = G + 1; y <= G + 8; y++) {
            set(tx, y, tz, Material.POLISHED_BLACKSTONE_BRICKS);
            ladder(tx - sx, y, tz, sx > 0 ? BlockFace.WEST : BlockFace.EAST);
        }
        set(tx - sx, G + 9, tz, Material.AIR);
        ladder(tx - sx, G + 9, tz, sx > 0 ? BlockFace.WEST : BlockFace.EAST);
        set(tx, G + 9, tz, Material.POLISHED_BLACKSTONE_BRICKS);
    }

    private void keep(Material band, Material glass) {
        for (int x = -KEEP; x <= KEEP; x++) {
            for (int z = -KEEP; z <= KEEP; z++) {
                boolean shell = Math.abs(x) == KEEP || Math.abs(z) == KEEP;
                for (int y = G; y <= G + 27; y++) {
                    Material m;
                    if (shell) {
                        m = y == G + 8 || y == G + 17 ? band : stone(Material.POLISHED_BLACKSTONE_BRICKS, Material.CRACKED_POLISHED_BLACKSTONE_BRICKS);
                    } else if (y == G) {
                        m = Material.POLISHED_BLACKSTONE;
                    } else if (y == G + 9 || y == G + 18) {
                        m = Material.DARK_OAK_PLANKS;
                    } else if (y == G + 27) {
                        m = Material.POLISHED_BLACKSTONE;
                    } else {
                        m = Material.AIR;
                    }
                    set(x, y, z, m);
                }
                if (shell && (x + z) % 2 == 0) {
                    set(x, G + 28, z, Material.POLISHED_BLACKSTONE_BRICK_WALL);
                }
            }
        }
        // vitraux à la couleur de la faction
        for (int base : new int[]{G + 3, G + 12, G + 21}) {
            for (int k : new int[]{-4, 0, 4}) {
                for (int y = base; y <= base + 2; y++) {
                    if (!(base == G + 3 && k == 0)) {
                        set(k, y, KEEP, glass);
                    }
                    set(k, y, -KEEP, glass);
                    set(KEEP, y, k, glass);
                    set(-KEEP, y, k, glass);
                }
            }
        }
        // porte
        for (int x = -1; x <= 1; x++) {
            for (int y = G + 1; y <= G + 4; y++) {
                set(x, y, KEEP, Material.AIR);
            }
        }
        // échelle contre le mur nord, jusqu'au toit
        for (int y = G + 1; y <= G + 27; y++) {
            set(0, y, -KEEP + 1, Material.AIR);
            ladder(0, y, -KEEP + 1, BlockFace.SOUTH);
        }
        // tonneaux de stockage et lanternes au rez-de-chaussée
        for (int z = -6; z <= 6; z += 2) {
            set(-KEEP + 1, G + 1, z, Material.BARREL);
            set(KEEP - 1, G + 1, z, Material.BARREL);
        }
        for (int[] p : new int[][]{{-5, -5}, {5, -5}, {-5, 5}, {5, 5}}) {
            set(p[0], G + 1, p[1], Material.LANTERN);
            set(p[0], G + 10, p[1], Material.LANTERN);
            set(p[0], G + 19, p[1], Material.LANTERN);
        }
    }

    /** Flèche sur le donjon : deux cornes qui enserrent l'Œil de Bixbite. */
    private void spire() {
        for (int y = G + 28; y <= G + 40; y++) {
            int h = y <= G + 34 ? 3 : 2;
            for (int x = -h; x <= h; x++) {
                for (int z = -h; z <= h; z++) {
                    if (Math.abs(x) + Math.abs(z) <= h + 1) {
                        set(x, y, z, stone(Material.POLISHED_BLACKSTONE_BRICKS, Material.BLACKSTONE));
                    }
                }
            }
        }
        int[][] horn = {{2, 41}, {3, 42}, {3, 43}, {4, 44}, {4, 45}, {4, 46}, {3, 47}, {3, 48}, {2, 49}};
        for (int[] p : horn) {
            for (int s = -1; s <= 1; s += 2) {
                set(s * p[0], G + p[1], 0, Material.BLACKSTONE);
                if (p[1] < 46) {
                    set(s * p[0], G + p[1], 1, Material.BLACKSTONE);
                    set(s * p[0], G + p[1], -1, Material.BLACKSTONE);
                }
            }
        }
        for (int x = -2; x <= 2; x++) {
            for (int y = 43; y <= 47; y++) {
                double e = Math.pow(x / 2.6, 2) + Math.pow((y - 45) / 2.2, 2);
                if (e <= 1) {
                    Material m = x == 0 && Math.abs(y - 45) <= 1 ? Material.BLACK_CONCRETE // la pupille
                            : Math.abs(x) == 1 && y == 45 ? Material.SHROOMLIGHT
                            : e < 0.6 ? Material.MAGMA_BLOCK : Material.RED_STAINED_GLASS;
                    set(x, G + y, 0, m);
                }
            }
        }
    }

    private void courtyard() {
        for (int z = KEEP + 1; z <= WALL; z++) {
            for (int x = -1; x <= 1; x++) {
                set(x, G, z, Material.POLISHED_BLACKSTONE);
            }
        }
        for (int[] p : new int[][]{{-3, 12}, {3, 12}, {-3, 18}, {3, 18}}) {
            set(p[0], G + 1, p[1], Material.BLACKSTONE_WALL);
            set(p[0], G + 2, p[1], Material.BLACKSTONE_WALL);
            set(p[0], G + 3, p[1], Material.LANTERN);
        }
    }

    private void banners(Material banner) {
        for (int x : new int[]{-4, 4}) {
            wallBlock(x, G + 6, WALL + 1, banner, BlockFace.SOUTH);
        }
        for (int x : new int[]{-3, 3}) {
            wallBlock(x, G + 7, KEEP + 1, banner, BlockFace.SOUTH);
        }
    }

    // ------------------------------------------------------------------ outils

    private Color color(Faction faction) {
        return Color.fromRGB(faction.parseColor().value());
    }

    private Material stone(Material main, Material variant) {
        return random.nextDouble() < 0.15 ? variant : main;
    }

    private void ladder(int x, int y, int z, BlockFace facing) {
        wallBlock(x, y, z, Material.LADDER, facing);
    }

    private void wallBlock(int x, int y, int z, Material material, BlockFace facing) {
        BlockData data = material.createBlockData();
        if (data instanceof Directional directional) {
            directional.setFacing(facing);
        }
        world.getBlockAt(cx + x, y, cz + z).setBlockData(data, false);
    }

    private void set(int x, int y, int z, Material material) {
        world.getBlockAt(cx + x, y, cz + z).setType(material, false);
    }

    private void setIfDiffers(int x, int y, int z, Material material) {
        Block block = world.getBlockAt(cx + x, y, cz + z);
        if (block.getType() != material) {
            block.setType(material, false);
        }
    }

    private void loadChunks(int radius) {
        for (int x = (cx - radius) >> 4; x <= (cx + radius) >> 4; x++) {
            for (int z = (cz - radius) >> 4; z <= (cz + radius) >> 4; z++) {
                world.getChunkAt(x, z).load(true);
            }
        }
    }

    private void removeHolograms() {
        for (Entity entity : world.getNearbyEntities(new Location(world, cx, G + 10, cz), 60, 60, 60)) {
            if (entity.getScoreboardTags().contains(TAG)) {
                entity.remove();
            }
        }
    }

    private void hologram(double x, double y, double z, Component text) {
        world.spawn(new Location(world, cx + x, y, cz + z), ArmorStand.class, stand -> {
            stand.setMarker(true);
            stand.setInvisible(true);
            stand.setGravity(false);
            stand.setInvulnerable(true);
            stand.setPersistent(true);
            stand.customName(text);
            stand.setCustomNameVisible(true);
            stand.addScoreboardTag(TAG);
        });
    }
}
