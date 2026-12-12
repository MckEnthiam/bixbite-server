package com.bixbite.castle;

import com.bixbite.castle.CastleCanvas.Palette;
import com.bixbite.castle.CastleCanvas.Stone;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;

/**
 * Modèle d'un niveau de château (0 à 4), du petit fort à la forteresse légendaire adossée à sa montagne. Sud (+z) = façade et
 * porte. Chaque modèle fixe sa taille, son sol, l'arrivée, la station de sortie et l'endroit des coffres de
 * récupération ; il partage ici les ouvrages communs (enceintes, bâtiments, cour).
 */
abstract class CastleModel {

    static final int G = CastleTerrain.BASE + 1;
    static final int MAX_LEVEL = 4;

    /** XP à réunir pour passer du niveau donné au suivant (0 au niveau maximal). */
    static int xpToNext(int level) {
        return level >= MAX_LEVEL ? 0 : level == 3 ? 1000 : 100;
    }

    static CastleModel of(int level) {
        return switch (Math.max(0, Math.min(MAX_LEVEL, level))) {
            case 0 -> new CastleFort();
            case 1 -> new CastleRing();
            case 2 -> new CastleManor();
            case 3 -> new CastleCitadel();
            default -> new CastleLegendary();
        };
    }

    /** Demi-côté de l'esplanade aplanie. */
    abstract int flat();

    /** Hauteur au-dessus de G jusqu'où le terrain est dégagé. */
    abstract int top();

    /** Sol de la cour (y). */
    int ground() {
        return G;
    }

    /** Arrivée (x, z), face au nord. */
    abstract int[] spawn();

    /** Station « Sortie » (x, z), posée sur le sol de la cour. */
    abstract int[] exit();

    /** Premier coffre de récupération (x, z) ; les suivants vers l'est, un sur deux. */
    abstract int[] recovery();

    /** Cœur du château (x, z), posé sur le sol de la cour, attaquable pendant les raids. */
    abstract int[] heart();

    abstract void build(CastleCanvas c, Palette p);

    // ------------------------------------------------------------------ ouvrages communs

    /** Enceinte carrée de demi-côté h, épaisse de 2, chemin de ronde, créneaux, porte au sud (largeur 3). */
    static void squareCurtain(CastleCanvas c, int h, int y0, int height, Stone stone, Material band) {
        for (int x = -h; x <= h; x++) {
            for (int z = -h; z <= h; z++) {
                int d = Math.max(Math.abs(x), Math.abs(z));
                if (d < h - 1) {
                    continue;
                }
                for (int y = y0; y <= y0 + height; y++) {
                    c.set(x, y, z, y == y0 + height - 2 && d == h && band != null ? band : stone.pick(c.random));
                }
                if (d == h) {
                    c.set(x, y0 + height + 1, z, (x + z) % 2 == 0 ? stone.wall() : Material.AIR);
                    BlockFace out = CastleCanvas.outward(x, z);
                    if (Math.abs(x) != Math.abs(z)) {
                        c.stairs(x + out.getModX(), y0 + height, z + out.getModZ(), stone.stairs(), out.getOppositeFace(), true);
                    }
                }
            }
        }
        gate(c, h, y0);
    }

    /** Enceinte ronde de rayon r, épaisse de 2, chemin de ronde, créneaux, porte au sud. */
    static void roundCurtain(CastleCanvas c, int r, int y0, int height, Stone stone, Material band) {
        for (int x = -r - 1; x <= r + 1; x++) {
            for (int z = -r - 1; z <= r + 1; z++) {
                double d = Math.hypot(x, z);
                if (d > r + 0.5 || d < r - 1.6) {
                    continue;
                }
                for (int y = y0; y <= y0 + height; y++) {
                    c.set(x, y, z, y == y0 + height - 2 && d > r - 0.5 && band != null ? band : stone.pick(c.random));
                }
                if (d > r - 0.5) {
                    c.set(x, y0 + height + 1, z, (x + z) % 2 == 0 ? stone.wall() : Material.AIR);
                }
            }
        }
        gate(c, r, y0);
    }

    /** Ouverture de porte en arc au sud, à travers un mur de deux blocs à z = depth et depth - 1. */
    static void gate(CastleCanvas c, int depth, int y0) {
        for (int x = -1; x <= 1; x++) {
            for (int dz = -2; dz <= 1; dz++) {
                for (int y = y0 + 1; y <= y0 + (x == 0 ? 4 : 3); y++) {
                    c.set(x, y, depth + dz, Material.AIR);
                }
            }
        }
        c.stairs(-1, y0 + 4, depth, Material.SPRUCE_STAIRS, BlockFace.EAST, true);
        c.stairs(1, y0 + 4, depth, Material.SPRUCE_STAIRS, BlockFace.WEST, true);
        c.set(0, y0 + 5, depth, Material.CHISELED_STONE_BRICKS);
    }

    /** Lanternes de chaque côté de la porte et bannières de la faction sur la façade. */
    static void gateDecor(CastleCanvas c, int depth, int y0, Palette p) {
        for (int s = -1; s <= 1; s += 2) {
            c.facing(s * 3, y0 + 5, depth + 1, p.banner(), BlockFace.SOUTH);
            c.facing(s * 2, y0 + 3, depth + 1, Material.WALL_TORCH, BlockFace.SOUTH);
        }
    }

    /**
     * Bâtiment rectangulaire : rez-de-chaussée en pierre, étages à colombages (poutres sombres, enduit clair) si
     * timber, planchers, vitraux, porte au sud, échelle dans le coin nord-ouest, tonneaux de stockage au rez.
     */
    static void building(CastleCanvas c, int x1, int z1, int x2, int z2, int y0, int floors, int floorH, Stone stone,
                         Palette p, boolean timber, int doorX) {
        int top = y0 + floors * floorH;
        for (int f = 0; f < floors; f++) {
            int fy = y0 + f * floorH;
            boolean wood = timber && f > 0;
            for (int x = x1; x <= x2; x++) {
                for (int z = z1; z <= z2; z++) {
                    boolean edge = x == x1 || x == x2 || z == z1 || z == z2;
                    boolean corner = (x == x1 || x == x2) && (z == z1 || z == z2);
                    for (int y = fy; y < fy + floorH; y++) {
                        Material m;
                        if (!edge) {
                            m = y == fy ? Material.SPRUCE_PLANKS : Material.AIR;
                        } else if (wood) {
                            m = corner || y == fy || (x - x1) % 4 == 0 && (z == z1 || z == z2) || (z - z1) % 4 == 0 && (x == x1 || x == x2)
                                    ? Material.STRIPPED_DARK_OAK_LOG : Material.SMOOTH_SANDSTONE;
                        } else {
                            m = corner ? stone.main() : stone.pick(c.random);
                        }
                        c.set(x, y, z, m);
                    }
                    if (!edge && f == 0) {
                        c.set(x, fy, z, Material.POLISHED_ANDESITE);
                    }
                }
            }
            // vitraux
            for (int x = x1 + 2; x <= x2 - 2; x += 3) {
                if (f > 0 || Math.abs(x - doorX) > 1) {
                    c.window(x, fy + 2, z2, 2, p, BlockFace.SOUTH, stone);
                }
                c.window(x, fy + 2, z1, 2, p, BlockFace.NORTH, stone);
            }
            for (int z = z1 + 2; z <= z2 - 2; z += 3) {
                c.window(x1, fy + 2, z, 2, p, BlockFace.WEST, stone);
                c.window(x2, fy + 2, z, 2, p, BlockFace.EAST, stone);
            }
            c.hangingLantern((x1 + x2) / 2, fy + floorH - 1, (z1 + z2) / 2);
        }
        // plafond du dernier étage, tapis aux couleurs de la faction
        c.box(x1 + 1, top, z1 + 1, x2 - 1, top, z2 - 1, Material.SPRUCE_PLANKS);
        for (int x = x1 + 2; x <= x2 - 2; x++) {
            c.set(x, y0 + 1, (z1 + z2) / 2, p.carpet());
        }
        c.door(doorX, y0 + 1, z2, Material.SPRUCE_DOOR, BlockFace.SOUTH);
        c.facing(doorX + 1, y0 + 3, z2 + 1, Material.WALL_TORCH, BlockFace.SOUTH);
        c.facing(doorX - 1, y0 + 3, z2 + 1, Material.WALL_TORCH, BlockFace.SOUTH);
        for (int y = y0 + 1; y <= top; y++) {
            c.set(x1 + 1, y, z1 + 1, Material.AIR);
            c.facing(x1 + 1, y, z1 + 1, Material.LADDER, BlockFace.SOUTH);
        }
        for (int x = x1 + 3; x <= x2 - 1; x += 2) {
            c.set(x, y0 + 1, z1 + 1, Material.BARREL);
        }
    }

    /** Allée de la porte vers le logis, en chemin de terre bordé de pierre. */
    static void path(CastleCanvas c, int z1, int z2, int y) {
        for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
            for (int x = -1; x <= 1; x++) {
                c.set(x, y, z, x == 0 || c.random.nextDouble() < 0.7 ? Material.DIRT_PATH : Material.COARSE_DIRT);
            }
        }
    }

    static void lanternPost(CastleCanvas c, int x, int z, int y) {
        c.set(x, y + 1, z, Material.SPRUCE_FENCE);
        c.set(x, y + 2, z, Material.SPRUCE_FENCE);
        c.set(x, y + 3, z, Material.LANTERN);
    }

    /** Puits de pierre avec de l'eau et un petit toit. */
    static void well(CastleCanvas c, int wx, int wz, int y, Palette p) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                c.set(wx + x, y, wz + z, x == 0 && z == 0 ? Material.WATER : Material.COBBLESTONE);
                c.set(wx + x, y + 1, wz + z, x == 0 && z == 0 ? Material.AIR : Material.COBBLESTONE_WALL);
            }
        }
        for (int s : new int[]{-1, 1}) {
            c.set(wx + s, y + 2, wz, Material.SPRUCE_FENCE);
            c.set(wx + s, y + 3, wz, Material.SPRUCE_FENCE);
        }
        for (int x = -1; x <= 1; x++) {
            c.set(wx + x, y + 4, wz, p.roofTrim());
        }
    }

    /** Petits buissons et fleurs au pied des murs. */
    static void bushes(CastleCanvas c, int[][] spots, int y) {
        for (int[] s : spots) {
            c.data(s[0], y + 1, s[1], leaves());
            if (c.random.nextBoolean()) {
                c.set(s[0] + 1, y + 1, s[1], c.random.nextBoolean() ? Material.POPPY : Material.CORNFLOWER);
            }
        }
    }

    private static org.bukkit.block.data.BlockData leaves() {
        org.bukkit.block.data.BlockData data = Material.AZALEA_LEAVES.createBlockData();
        if (data instanceof org.bukkit.block.data.type.Leaves l) {
            l.setPersistent(true);
        }
        return data;
    }
}
