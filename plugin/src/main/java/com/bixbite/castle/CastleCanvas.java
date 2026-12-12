package com.bixbite.castle;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.type.Lantern;
import org.bukkit.block.data.type.Slab;
import org.bukkit.block.data.type.Stairs;

import java.util.Random;

/**
 * Outils de construction d'un château, en coordonnées relatives au centre (x, z) et en hauteur absolue (y) :
 * blocs, pavés, escaliers, dalles, tours rondes, toits coniques et à deux pans, créneaux, mâchicoulis, drapeaux.
 * Pas de mise à jour physique (pas d'effondrement ni d'eau qui coule pendant la construction).
 */
final class CastleCanvas {

    final World world;
    final int cx;
    final int cz;
    final Random random;

    CastleCanvas(World world, int cx, int cz) {
        this.world = world;
        this.cx = cx;
        this.cz = cz;
        this.random = new Random(cx * 31L + cz);
    }

    Block block(int x, int y, int z) {
        return world.getBlockAt(cx + x, y, cz + z);
    }

    void set(int x, int y, int z, Material material) {
        Block block = block(x, y, z);
        if (block.getType() != material) {
            block.setType(material, false);
        }
    }

    void data(int x, int y, int z, BlockData data) {
        block(x, y, z).setBlockData(data, false);
    }

    void box(int x1, int y1, int z1, int x2, int y2, int z2, Material material) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                    set(x, y, z, material);
                }
            }
        }
    }

    /** Murs d'un pavé (sans dessus ni dessous), en pierre variée. */
    void walls(int x1, int y1, int z1, int x2, int y2, int z2, Stone stone) {
        for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) {
                    if (x == x1 || x == x2 || z == z1 || z == z2) {
                        set(x, y, z, stone.pick(random));
                    }
                }
            }
        }
    }

    void stairs(int x, int y, int z, Material material, BlockFace facing, boolean top) {
        BlockData data = material.createBlockData();
        if (data instanceof Stairs stairs) {
            stairs.setFacing(facing);
            stairs.setHalf(top ? Bisected.Half.TOP : Bisected.Half.BOTTOM);
        }
        data(x, y, z, data);
    }

    void slab(int x, int y, int z, Material material, boolean top) {
        BlockData data = material.createBlockData();
        if (data instanceof Slab slab) {
            slab.setType(top ? Slab.Type.TOP : Slab.Type.BOTTOM);
        }
        data(x, y, z, data);
    }

    void facing(int x, int y, int z, Material material, BlockFace facing) {
        BlockData data = material.createBlockData();
        if (data instanceof Directional directional) {
            directional.setFacing(facing);
        }
        data(x, y, z, data);
    }

    void hangingLantern(int x, int y, int z) {
        BlockData data = Material.LANTERN.createBlockData();
        if (data instanceof Lantern lantern) {
            lantern.setHanging(true);
        }
        data(x, y, z, data);
    }

    /** Porte de bois à deux blocs, tournée vers facing. */
    void door(int x, int y, int z, Material door, BlockFace facing) {
        for (int k = 0; k < 2; k++) {
            BlockData data = door.createBlockData();
            if (data instanceof org.bukkit.block.data.type.Door d) {
                d.setFacing(facing);
                d.setHalf(k == 0 ? Bisected.Half.BOTTOM : Bisected.Half.TOP);
            }
            data(x, y + k, z, data);
        }
    }

    /**
     * Tour ronde de rayon r (coquille d'épaisseur 1,2), de y0 à y1, planchers tous les `floor` blocs, échelle au
     * centre-nord, couronnée de créneaux et d'un rang de mâchicoulis.
     */
    void roundTower(int tx, int tz, double r, int y0, int y1, Stone stone, Material band, int floor) {
        int ri = (int) Math.ceil(r) + 2;
        for (int x = -ri; x <= ri; x++) {
            for (int z = -ri; z <= ri; z++) {
                double d = Math.hypot(x, z);
                if (d > r + 0.5) {
                    continue;
                }
                boolean shell = d > r - 0.7;
                for (int y = y0; y <= y1; y++) {
                    if (shell) {
                        set(tx + x, y, tz + z, band != null && (y - y0) % 9 == 6 ? band : stone.pick(random));
                    } else {
                        set(tx + x, y, tz + z, y == y0 || (y - y0) % floor == 0 ? Material.SPRUCE_PLANKS : Material.AIR);
                    }
                }
                if (shell) {
                    // mâchicoulis (escaliers renversés) et créneaux qui débordent d'un cran
                    int ox = (int) Math.round(x * (r + 1) / Math.max(0.01, d));
                    int oz = (int) Math.round(z * (r + 1) / Math.max(0.01, d));
                    if (Math.hypot(ox, oz) > r + 0.5) {
                        BlockFace out = outward(ox, oz);
                        stairs(tx + ox, y1, tz + oz, stone.stairs, out.getOppositeFace(), true);
                        set(tx + ox, y1 + 1, tz + oz, stone.main);
                        if ((ox + oz) % 2 == 0) {
                            set(tx + ox, y1 + 2, tz + oz, stone.wall);
                        }
                    }
                    set(tx + x, y1 + 1, tz + z, stone.main);
                }
            }
        }
        for (int y = y0 + 1; y <= y1; y++) {
            set(tx, y, tz - (int) r + 1, Material.AIR);
            facing(tx, y, tz - (int) r + 1, Material.LADDER, BlockFace.SOUTH);
        }
        // meurtrières
        for (int y = y0 + 3; y < y1 - 1; y += floor) {
            for (BlockFace f : new BlockFace[]{BlockFace.EAST, BlockFace.WEST, BlockFace.SOUTH}) {
                int rr = (int) Math.round(r);
                set(tx + f.getModX() * rr, y, tz + f.getModZ() * rr, Material.AIR);
                set(tx + f.getModX() * rr, y + 1, tz + f.getModZ() * rr, Material.AIR);
            }
        }
    }

    /** Toit conique en gradins aux couleurs de la faction, bord de bois, pointe et drapeau. */
    void cone(int tx, int tz, double r, int y, Palette palette, boolean flag) {
        int height = (int) Math.round(r * 1.9) + 2;
        for (int k = 0; k <= height; k++) {
            double rk = (r + 1.2) * (1 - k / (double) (height + 1));
            int ri = (int) Math.ceil(rk) + 1;
            for (int x = -ri; x <= ri; x++) {
                for (int z = -ri; z <= ri; z++) {
                    double d = Math.hypot(x, z);
                    if (d <= rk) {
                        Material m = k == 0 && d > rk - 1 ? Material.DARK_OAK_PLANKS : k % 4 == 3 ? palette.roofTrim : palette.roof;
                        set(tx + x, y + k, tz + z, d > rk - 1.3 || k == height ? m : Material.AIR);
                    }
                }
            }
        }
        set(tx, y + height + 1, tz, Material.LIGHTNING_ROD);
        if (flag) {
            flag(tx, y + height + 1, tz, palette);
        }
    }

    /** Mât et drapeau de laine aux couleurs de la faction, flottant vers l'est. */
    void flag(int x, int y, int z, Palette palette) {
        for (int k = 0; k < 4; k++) {
            set(x, y + k, z, Material.SPRUCE_FENCE);
        }
        int[][] cloth = {{1, 3}, {2, 3}, {3, 3}, {1, 2}, {2, 2}, {3, 2}, {4, 2}, {4, 3}};
        for (int[] c : cloth) {
            set(x + c[0], y + c[1], z, palette.wool);
        }
    }

    /**
     * Toit à deux pans en gradins le long de l'axe x (ou z) : pignons en pierre, pans aux couleurs de la faction,
     * faîtage et rives en bois sombre.
     */
    void gable(int x1, int z1, int x2, int z2, int y, boolean alongX, Palette palette, Stone stone) {
        int span = alongX ? (z2 - z1) : (x2 - x1);
        int half = span / 2 + 1;
        for (int k = 0; k <= half; k++) {
            int a = (alongX ? z1 : x1) - 1 + k;
            int b = (alongX ? z2 : x2) + 1 - k;
            int from = (alongX ? x1 : z1) - 1;
            int to = (alongX ? x2 : z2) + 1;
            for (int t = from; t <= to; t++) {
                boolean gableEnd = t == from + 1 || t == to - 1;
                for (int side = 0; side < 2; side++) {
                    int c = side == 0 ? a : b;
                    if (a > b) {
                        continue;
                    }
                    Material roof = (t == from || t == to) ? Material.DARK_OAK_PLANKS : (k == half || a == b) ? palette.roofTrim : palette.roof;
                    if (alongX) {
                        set(t, y + k, c, roof);
                    } else {
                        set(c, y + k, t, roof);
                    }
                }
                // pignons : remplit entre les pans sur les deux extrémités
                if (gableEnd && a < b) {
                    for (int c = a + 1; c < b; c++) {
                        if (alongX) {
                            set(t, y + k, c, stone.main);
                        } else {
                            set(c, y + k, t, stone.main);
                        }
                    }
                }
            }
        }
    }

    /** Créneaux sur la crête d'un mur rectiligne, un sur deux. */
    void crenels(int x1, int z1, int x2, int z2, int y, Stone stone) {
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                set(x, y, z, (x + z) % 2 == 0 ? stone.wall : Material.AIR);
            }
        }
    }

    /** Fenêtre de vitrail (largeur 1, hauteur h) à la couleur de la faction, avec rebord. */
    void window(int x, int y, int z, int h, Palette palette, BlockFace out, Stone stone) {
        for (int k = 0; k < h; k++) {
            set(x, y + k, z, palette.glass);
        }
        stairs(x + out.getModX(), y - 1, z + out.getModZ(), stone.stairs, out.getOppositeFace(), true);
    }

    /**
     * Tour carrée de demi-côté h : soubassement sombre, planchers tous les 6 blocs, échelle, fenêtres en vitraux sur
     * chaque face, couronnement en encorbellement (mâchicoulis, parapet, créneaux) ; pavillon de bois coiffé d'un
     * toit aux couleurs de la faction si pavilion.
     */
    void squareTower(int tx, int tz, int h, int y0, int y1, Stone stone, Palette p, boolean pavilion) {
        for (int x = -h; x <= h; x++) {
            for (int z = -h; z <= h; z++) {
                boolean shell = Math.abs(x) == h || Math.abs(z) == h;
                for (int y = y0; y <= y1; y++) {
                    if (shell) {
                        boolean corner = Math.abs(x) == h && Math.abs(z) == h;
                        set(tx + x, y, tz + z, y < y0 + 4 ? Material.DEEPSLATE_BRICKS : corner ? stone.main : stone.pick(random));
                    } else {
                        set(tx + x, y, tz + z, y == y1 ? Material.POLISHED_ANDESITE : (y - y0) % 6 == 0 ? Material.SPRUCE_PLANKS : Material.AIR);
                    }
                }
            }
        }
        for (int y = y0 + 1; y <= y1; y++) {
            facing(tx - h + 1, y, tz - h + 1, Material.LADDER, BlockFace.SOUTH);
        }
        for (int y = y0 + 8; y < y1 - 3; y += 6) {
            for (BlockFace f : new BlockFace[]{BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
                int wx = tx + f.getModX() * h;
                int wz = tz + f.getModZ() * h;
                for (int k = 0; k < 2; k++) {
                    set(wx, y + k, wz, p.glass);
                }
                stairs(wx + f.getModX(), y - 1, wz + f.getModZ(), stone.stairs, f.getOppositeFace(), true);
            }
        }
        int r = h + 1;
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if (Math.abs(x) != r && Math.abs(z) != r) {
                    continue;
                }
                BlockFace out = outward(x, z);
                if (Math.abs(x) != Math.abs(z)) {
                    stairs(tx + x, y1 - 1, tz + z, stone.stairs, out.getOppositeFace(), true);
                } else {
                    set(tx + x, y1 - 1, tz + z, stone.main);
                }
                set(tx + x, y1, tz + z, stone.main);
                set(tx + x, y1 + 1, tz + z, (x + z) % 2 == 0 ? stone.wall : Material.AIR);
            }
        }
        if (pavilion) {
            for (int[] c : new int[][]{{-h, -h}, {h, -h}, {-h, h}, {h, h}}) {
                for (int k = 1; k <= 3; k++) {
                    set(tx + c[0], y1 + k, tz + c[1], Material.SPRUCE_FENCE);
                }
            }
            for (int k = 0; k <= h + 1; k++) {
                int rr = h + 1 - k;
                for (int x = -rr; x <= rr; x++) {
                    for (int z = -rr; z <= rr; z++) {
                        if (Math.abs(x) == rr || Math.abs(z) == rr) {
                            set(tx + x, y1 + 4 + k, tz + z, k == 0 ? Material.DARK_OAK_PLANKS : k % 3 == 2 ? p.roofTrim : p.roof);
                        }
                    }
                }
            }
            flag(tx, y1 + 6 + h, tz, p);
        }
    }

    /** Passerelle de bois en ligne droite (axe x ou z), garde-corps de clôture, à la hauteur y. */
    void bridge(int x1, int z1, int x2, int z2, int y) {
        boolean alongX = z1 == z2;
        int from = alongX ? Math.min(x1, x2) : Math.min(z1, z2);
        int to = alongX ? Math.max(x1, x2) : Math.max(z1, z2);
        for (int t = from; t <= to; t++) {
            for (int w = -1; w <= 1; w++) {
                int x = alongX ? t : x1 + w;
                int z = alongX ? z1 + w : t;
                set(x, y, z, Math.abs(w) == 1 ? Material.SPRUCE_SLAB : Material.SPRUCE_PLANKS);
                if (Math.abs(w) == 1) {
                    set(x, y + 1, z, Material.SPRUCE_FENCE);
                }
                set(x, y + 2, z, Material.AIR);
                set(x, y + 3, z, Material.AIR);
            }
            if ((t - from) % 6 == 3) {
                int x = alongX ? t : x1;
                int z = alongX ? z1 : t;
                stairs(x, y - 1, z, Material.SPRUCE_STAIRS, alongX ? BlockFace.NORTH : BlockFace.EAST, true);
            }
        }
    }

    /** Épicéa conique (tronc et étages de feuilles persistantes). */
    void spruce(int x, int y, int z, int height) {
        for (int k = 1; k <= height; k++) {
            set(x, y + k, z, Material.SPRUCE_LOG);
        }
        org.bukkit.block.data.BlockData leaves = Material.SPRUCE_LEAVES.createBlockData();
        if (leaves instanceof org.bukkit.block.data.type.Leaves l) {
            l.setPersistent(true);
        }
        for (int k = 2; k <= height + 1; k++) {
            int r = k > height ? 0 : Math.max(1, (height - k) / 2 + ((k % 2 == 0) ? 1 : 0));
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if ((dx != 0 || dz != 0 || k > height) && Math.abs(dx) + Math.abs(dz) <= r + 1) {
                        data(x + dx, y + k, z + dz, leaves);
                    }
                }
            }
        }
    }

    static BlockFace outward(int x, int z) {
        if (Math.abs(x) >= Math.abs(z)) {
            return x >= 0 ? BlockFace.EAST : BlockFace.WEST;
        }
        return z >= 0 ? BlockFace.SOUTH : BlockFace.NORTH;
    }

    /** Pierre d'un ouvrage : bloc principal, variantes aléatoires, escalier, muret. */
    record Stone(Material main, Material[] variants, Material stairs, Material wall) {

        static final Stone BRICKS = new Stone(Material.STONE_BRICKS,
                new Material[]{Material.CRACKED_STONE_BRICKS, Material.MOSSY_STONE_BRICKS, Material.ANDESITE},
                Material.STONE_BRICK_STAIRS, Material.STONE_BRICK_WALL);
        static final Stone LIGHT = new Stone(Material.POLISHED_DIORITE,
                new Material[]{Material.CALCITE, Material.SMOOTH_QUARTZ},
                Material.POLISHED_DIORITE_STAIRS, Material.DIORITE_WALL);
        static final Stone GREY = new Stone(Material.STONE_BRICKS,
                new Material[]{Material.TUFF_BRICKS, Material.CRACKED_STONE_BRICKS, Material.ANDESITE, Material.POLISHED_TUFF},
                Material.STONE_BRICK_STAIRS, Material.STONE_BRICK_WALL);
        static final Stone DARK = new Stone(Material.DEEPSLATE_BRICKS,
                new Material[]{Material.CRACKED_DEEPSLATE_BRICKS, Material.DEEPSLATE_TILES, Material.POLISHED_DEEPSLATE},
                Material.DEEPSLATE_BRICK_STAIRS, Material.DEEPSLATE_BRICK_WALL);

        Material pick(Random random) {
            return random.nextDouble() < 0.18 ? variants[random.nextInt(variants.length)] : main;
        }
    }

    /** Couleurs de la faction : pans de toit, faîtages, vitraux, laine des drapeaux, bannières, tapis. */
    record Palette(Material roof, Material roofTrim, Material glass, Material wool, Material banner, Material carpet) {

        static Palette of(org.bukkit.Color color) {
            return new Palette(
                    com.bixbite.cosmetic.border.DyePalette.material(color, "_TERRACOTTA"),
                    com.bixbite.cosmetic.border.DyePalette.material(color, "_CONCRETE"),
                    com.bixbite.cosmetic.border.DyePalette.material(color, "_STAINED_GLASS"),
                    com.bixbite.cosmetic.border.DyePalette.material(color, "_WOOL"),
                    com.bixbite.cosmetic.border.DyePalette.material(color, "_WALL_BANNER"),
                    com.bixbite.cosmetic.border.DyePalette.material(color, "_CARPET"));
        }
    }
}
