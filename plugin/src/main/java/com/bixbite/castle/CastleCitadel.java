package com.bixbite.castle;

import com.bixbite.castle.CastleCanvas.Palette;
import com.bixbite.castle.CastleCanvas.Stone;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;

/**
 * Niveau 3 : la citadelle sur sa colline. Butte de terre et de roche gravie par un grand escalier, enceinte ronde à
 * six tours coniques, châtelet, puis le grand donjon de pierre claire à vitraux hauts, quatre tours d'angle élancées
 * et une flèche centrale ; toits et drapeaux aux couleurs de la faction.
 */
final class CastleCitadel extends CastleModel {

    private static final int LIFT = 10;
    private static final int TOP = G + LIFT;   // sol de la cour, sur la colline
    private static final int R = 28;
    private static final int HILL = 32;        // rayon du plateau
    private static final int SLOPE = 16;       // largeur des pentes

    @Override
    int flat() {
        return HILL + SLOPE + 4;
    }

    @Override
    int top() {
        return 95;
    }

    @Override
    int ground() {
        return TOP;
    }

    @Override
    int[] spawn() {
        return new int[]{0, 22};
    }

    @Override
    int[] exit() {
        return new int[]{-6, 24};
    }

    @Override
    int[] recovery() {
        return new int[]{6, 18};
    }

    @Override
    int[] heart() {
        return new int[]{0, 13};
    }

    @Override
    void build(CastleCanvas c, Palette p) {
        hill(c);
        Stone stone = Stone.BRICKS;
        Stone light = Stone.LIGHT;
        roundCurtain(c, R, TOP, 9, stone, p.roofTrim());
        for (int i = 0; i < 6; i++) {
            double a = Math.PI / 2 + Math.PI / 6 + i * Math.PI / 3;
            int tx = (int) Math.round(Math.cos(a) * R);
            int tz = (int) Math.round(Math.sin(a) * R);
            c.roundTower(tx, tz, 4, TOP, TOP + 16, stone, p.roofTrim(), 5);
            c.cone(tx, tz, 4, TOP + 17, p, true);
            int ix = tx - (int) Math.round(Math.cos(a) * 3);
            int iz = tz - (int) Math.round(Math.sin(a) * 3);
            for (int y = TOP + 1; y <= TOP + 2; y++) {
                c.set(ix, y, iz, Material.AIR);
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            c.roundTower(s * 5, R, 3.5, TOP, TOP + 18, stone, p.roofTrim(), 5);
            c.cone(s * 5, R, 3.5, TOP + 19, p, true);
        }
        c.box(-2, TOP + 10, R - 2, 2, TOP + 10, R + 1, stone.main());
        c.crenels(-2, R + 1, 2, R + 1, TOP + 11, stone);
        gate(c, R, TOP);
        // grand donjon
        building(c, -12, -14, 12, 6, TOP, 4, 6, light, p, false, 0);
        for (int x = -12; x <= 12; x++) {
            for (int z = -14; z <= 6; z++) {
                if (x == -12 || x == 12 || z == -14 || z == 6) {
                    c.set(x, TOP + 24, z, light.main());
                    c.set(x, TOP + 25, z, (x + z) % 2 == 0 ? light.wall() : Material.AIR);
                    BlockFace out = CastleCanvas.outward(x, z + 4);
                    c.stairs(x + out.getModX(), TOP + 23, z + out.getModZ(), light.stairs(), out.getOppositeFace(), true);
                }
            }
        }
        // hauts vitraux sur la façade
        for (int x : new int[]{-8, -4, 4, 8}) {
            for (int y = TOP + 8; y <= TOP + 20; y++) {
                c.set(x, y, 6, (y - TOP) % 6 == 0 ? light.main() : p.glass());
            }
        }
        for (int y = TOP + 8; y <= TOP + 14; y++) {
            for (int x = -1; x <= 1; x++) {
                c.set(x, y, 6, p.glass());
            }
        }
        // tours d'angle du donjon et flèche centrale
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int tx = sx * 12;
                int tz = sz < 0 ? -14 : 6;
                c.roundTower(tx, tz, 4, TOP, TOP + 36, light, p.roofTrim(), 6);
                c.cone(tx, tz, 4, TOP + 37, p, true);
            }
        }
        c.roundTower(0, -4, 5.5, TOP + 24, TOP + 44, light, p.roofTrim(), 5);
        c.cone(0, -4, 5.5, TOP + 45, p, true);
        for (int y = TOP + 25; y <= TOP + 26; y++) {
            c.set(0, y, 1, Material.AIR);
        }
        // échelle du donjon jusqu'au toit, contre le mur nord (les tours d'angle coupent celle du coin)
        for (int y = TOP + 1; y <= TOP + 24; y++) {
            c.set(0, y, -13, Material.AIR);
            c.facing(0, y, -13, Material.LADDER, BlockFace.SOUTH);
        }
        // cour : allées, lanternes, jardins
        path(c, 7, R, TOP);
        for (int s = -1; s <= 1; s += 2) {
            for (int z = 10; z <= 24; z += 7) {
                lanternPost(c, s * 4, z, TOP);
            }
            for (int x = 14; x <= 21; x++) {
                for (int z = 8; z <= 14; z++) {
                    c.set(s * x, TOP + 1, z, c.random.nextDouble() < 0.35 ? Material.PINK_TULIP : c.random.nextDouble() < 0.5 ? Material.SHORT_GRASS : Material.AIR);
                }
            }
        }
        well(c, -9, 16, TOP, p);
        bushes(c, new int[][]{{-18, -6}, {18, -4}, {-20, 18}, {20, 16}, {-6, 12}, {10, 14}}, TOP);
    }

    /** Butte : plateau de rayon HILL au niveau TOP, pentes irrégulières, grand escalier au sud. */
    private void hill(CastleCanvas c) {
        int r = HILL + SLOPE;
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                double d = Math.hypot(x, z) + Math.sin(Math.atan2(z, x) * 5) * 1.5;
                if (d > r) {
                    continue;
                }
                double t = d <= HILL ? 1 : 1 - (d - HILL) / SLOPE;
                int h = G + (int) Math.round(LIFT * Math.pow(Math.max(0, t), 0.7));
                for (int y = G; y <= h; y++) {
                    Material m;
                    if (y == h) {
                        double n = Math.sin(x * 0.35) * Math.cos(z * 0.3) + Math.sin((x + z) * 0.17);
                        m = d > HILL && n > 1.1 ? Material.STONE : d > HILL && n > 0.85 ? Material.ANDESITE
                                : d > HILL && n < -1.3 ? Material.COARSE_DIRT : Material.GRASS_BLOCK;
                    } else if (y >= h - 2) {
                        m = Material.DIRT;
                    } else {
                        m = c.random.nextDouble() < 0.2 ? Material.ANDESITE : Material.STONE;
                    }
                    c.set(x, y, z, m);
                }
            }
        }
        // grand escalier taillé dans la colline, de la porte jusqu'au pied (une marche par bloc)
        for (int k = 0; k <= LIFT; k++) {
            int z = R + 2 + k;
            int h = TOP - k;
            for (int x = -2; x <= 2; x++) {
                if (Math.abs(x) == 2) {
                    c.set(x, h, z, Material.STONE_BRICKS);
                } else {
                    c.stairs(x, h, z, Material.STONE_BRICK_STAIRS, BlockFace.NORTH, false);
                }
                c.box(x, G, z, x, h - 1, z, Material.STONE_BRICKS);
                c.box(x, h + 1, z, x, h + 4, z, Material.AIR);
            }
            if (k % 3 == 0) {
                for (int s = -3; s <= 3; s += 6) {
                    c.set(s, h + 1, z, Material.STONE_BRICK_WALL);
                    c.set(s, h + 2, z, Material.LANTERN);
                }
            }
        }
    }
}
