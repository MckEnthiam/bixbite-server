package com.bixbite.castle;

import com.bixbite.castle.CastleCanvas.Palette;
import com.bixbite.castle.CastleCanvas.Stone;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;

/**
 * Niveau 4, légendaire : forteresse de tours carrées adossée à une montagne enneigée. Cour basse fermée par une
 * enceinte à tours carrées et un grand châtelet à porte en arc ; terrasse taillée dans la roche, gravie par un
 * escalier ; grand donjon surmonté d'une haute tour, tour avant, tours arrière dont une à pavillon de bois,
 * passerelles ; épicéas, neige au sommet. Couleurs de la faction : vitraux, pavillons, bandeaux, drapeaux.
 */
final class CastleLegendary extends CastleModel {

    private static final int T = G + 8;          // sol de la terrasse
    private static final int MZ = -48;           // centre de la montagne
    private static final int MR = 52;            // rayon de la montagne
    private static final int PEAK = 86;          // hauteur du sommet au-dessus de G
    private static final int W = 28;             // demi-largeur de l'enceinte basse
    private static final int FRONT = 30;         // façade (z)

    @Override
    int flat() {
        return -MZ + MR + 2;
    }

    @Override
    int top() {
        return PEAK + 6;
    }

    @Override
    int[] spawn() {
        return new int[]{0, 22};
    }

    @Override
    int[] exit() {
        return new int[]{-7, 24};
    }

    @Override
    int[] recovery() {
        return new int[]{5, 20};
    }

    @Override
    int[] heart() {
        return new int[]{0, 18};
    }

    @Override
    void build(CastleCanvas c, Palette p) {
        Stone stone = Stone.GREY;
        mountain(c);
        terrace(c, stone);
        lowerCourt(c, stone, p);
        // terrasse : tours d'angle avant
        c.squareTower(-22, 6, 4, G, T + 22, stone, p, false);
        c.squareTower(22, 6, 4, G, T + 24, stone, p, true);
        // grand donjon et sa haute tour
        building(c, -10, -20, 10, -4, T, 5, 6, stone, p, false, 0);
        crown(c, -10, -20, 10, -4, T + 30, stone);
        c.box(-9, T + 30, -19, 9, T + 30, -5, Material.POLISHED_ANDESITE);
        c.squareTower(0, -12, 5, T + 30, T + 50, stone, p, false);
        c.flag(0, T + 52, -12, p);
        for (int y = T + 31; y <= T + 32; y++) {
            c.set(0, y, -7, Material.AIR);
        }
        // tour avant, devant la porte du donjon
        c.squareTower(0, -1, 3, T, T + 20, stone, p, false);
        for (int y = T + 1; y <= T + 2; y++) {
            c.set(0, y, 2, Material.AIR);
            c.set(0, y, -4, Material.AIR);
        }
        // tours arrière et passerelles vers le donjon
        c.squareTower(-18, -20, 4, T, T + 34, stone, p, false);
        c.squareTower(18, -18, 4, T, T + 30, stone, p, true);
        for (int s = -1; s <= 1; s += 2) {
            int y = T + 18;
            c.bridge(s * 11, -17, s * 13, -17, y);
            for (int k = 1; k <= 2; k++) {
                c.set(s * 10, y + k, -17, Material.AIR);
                c.set(s * 14, y + k, -17, Material.AIR);
            }
        }
        // grand pont de bois au-dessus de la cour basse, d'une tour de terrasse au châtelet
        c.bridge(-22, 11, -22, 26, T + 10);
        for (int k = 1; k <= 2; k++) {
            c.set(-22, T + 10 + k, 10, Material.AIR);
            c.set(-22, T + 10 + k, 26, Material.AIR);
        }
        for (int z = 13; z <= 25; z += 6) {
            for (int y = G + 1; y < T + 10; y++) {
                c.set(-22, y, z, Material.SPRUCE_LOG);
            }
        }
    }

    // ------------------------------------------------------------------ montagne

    private void mountain(CastleCanvas c) {
        for (int x = -MR; x <= MR; x++) {
            for (int z = MZ - MR; z <= MZ + MR; z++) {
                int h = height(x, z);
                if (h <= G) {
                    continue;
                }
                int steep = Math.max(Math.abs(height(x + 1, z) - h), Math.abs(height(x, z + 1) - h));
                for (int y = G; y <= h; y++) {
                    Material m;
                    if (y == h) {
                        if (h > G + PEAK * 0.62) {
                            m = Material.SNOW_BLOCK;
                        } else if (steep >= 3 || h > G + PEAK * 0.5) {
                            m = (x * 3 + z) % 4 == 0 ? Material.ANDESITE : Material.STONE;
                        } else {
                            m = Material.GRASS_BLOCK;
                        }
                    } else if (y >= h - 2 && h <= G + PEAK * 0.5 && steep < 3) {
                        m = Material.DIRT;
                    } else {
                        int band = (y + x / 7) % 9;
                        m = band == 0 ? Material.TUFF : band == 4 ? Material.ANDESITE : band == 6 && y > G + 20 ? Material.CALCITE : Material.STONE;
                    }
                    c.set(x, y, z, m);
                }
                if (h > G + PEAK * 0.55 && h <= G + PEAK * 0.62 && steep < 2) {
                    c.set(x, h + 1, z, Material.SNOW);
                }
                if (h > G + 2 && h < G + PEAK * 0.45 && steep < 2 && c.random.nextDouble() < 0.035 && Math.abs(x) > 26) {
                    c.spruce(x, h, z, 6 + c.random.nextInt(4));
                }
            }
        }
    }

    /** Relief de la montagne : cône arrondi, crêtes, et une épaule de chaque côté. */
    private static int height(int x, int z) {
        double dz = z - MZ;
        double d = Math.hypot(x * 0.95, dz);
        double t = Math.max(0, 1 - d / MR);
        double ridge = Math.sin(Math.atan2(dz, x) * 5 + d * 0.12) * 2.5 + Math.sin(x * 0.23) * Math.cos(z * 0.19) * 2;
        double shoulder = Math.max(0, 1 - Math.hypot(Math.abs(x) - 26, z - (MZ + 14)) / 20) * 22;
        return G + (int) Math.round(PEAK * Math.pow(t, 1.5) + ridge * t + shoulder * Math.min(1, t * 3));
    }

    // ------------------------------------------------------------------ terrasse et cour basse

    /** Terrasse taillée dans la montagne : remblai de roche à T, roche dégagée au-dessus, mur de soutènement. */
    private void terrace(CastleCanvas c, Stone stone) {
        for (int x = -26; x <= 26; x++) {
            for (int z = -26; z <= 7; z++) {
                for (int y = G; y <= T; y++) {
                    c.set(x, y, z, y == T ? (z >= 6 ? stone.main() : Material.STONE_BRICKS) : Material.STONE);
                }
                for (int y = T + 1; y <= G + PEAK + 4; y++) {
                    c.set(x, y, z, Material.AIR);
                }
                if (z >= 6) {
                    for (int y = G; y <= T; y++) {
                        c.set(x, y, z, y < G + 3 ? Material.DEEPSLATE_BRICKS : stone.pick(c.random));
                    }
                    if (z == 7) {
                        c.set(x, T + 1, z, (x % 2 == 0) ? stone.wall() : Material.AIR);
                    }
                }
            }
        }
        // escalier de la cour basse à la terrasse
        for (int k = 0; k <= 7; k++) {
            int z = 15 - k;
            for (int x = -2; x <= 2; x++) {
                c.box(x, G + 1, z, x, G + k, z, Material.STONE_BRICKS);
                if (Math.abs(x) == 2) {
                    c.set(x, G + 1 + k, z, Material.STONE_BRICKS);
                    c.set(x, G + 2 + k, z, stone.wall());
                } else {
                    c.stairs(x, G + 1 + k, z, Material.STONE_BRICK_STAIRS, BlockFace.NORTH, false);
                }
            }
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = 6; z <= 7; z++) {
                for (int y = T + 1; y <= T + 4; y++) {
                    c.set(x, y, z, Material.AIR);
                }
                c.set(x, T, z, Material.STONE_BRICKS);
            }
        }
    }

    private void lowerCourt(CastleCanvas c, Stone stone, Palette p) {
        // enceinte : façade épaisse et murs latéraux
        for (int x = -W; x <= W; x++) {
            for (int z = 8; z <= FRONT; z++) {
                boolean front = z >= FRONT - 2;
                boolean side = Math.abs(x) >= W - 2;
                if (!front && !side) {
                    continue;
                }
                for (int y = G; y <= G + 14; y++) {
                    c.set(x, y, z, y < G + 3 ? Material.DEEPSLATE_BRICKS : y == G + 11 ? p.roofTrim() : stone.pick(c.random));
                }
                boolean outer = z == FRONT || Math.abs(x) == W;
                if (outer) {
                    c.set(x, G + 15, z, (x + z) % 2 == 0 ? stone.wall() : Material.AIR);
                }
            }
        }
        // grand châtelet : tours et porte en arc
        c.squareTower(-9, FRONT, 5, G, G + 28, stone, p, false);
        c.squareTower(9, FRONT, 5, G, G + 28, stone, p, false);
        for (int x = -4; x <= 4; x++) {
            int top = Math.abs(x) == 4 ? G + 6 : Math.abs(x) == 3 ? G + 8 : G + 9;
            for (int z = FRONT - 3; z <= FRONT + 1; z++) {
                for (int y = G + 1; y <= top; y++) {
                    c.set(x, y, z, Material.AIR);
                }
            }
            c.set(x, top + 1, FRONT + 1, Material.CHISELED_STONE_BRICKS);
            c.set(x, top, FRONT - 3, Material.IRON_BARS);
        }
        for (int x = -3; x <= 3; x++) {
            c.set(x, G + 13, FRONT, Material.AIR);
            c.set(x, G + 12, FRONT + 1, p.glass());
        }
        c.bridge(-3, FRONT - 1, 3, FRONT - 1, G + 16);
        c.flag(-9, G + 30, FRONT, p);
        c.flag(9, G + 30, FRONT, p);
        // tours d'angle et tours latérales
        c.squareTower(-W, FRONT, 4, G, G + 22, stone, p, false);
        c.squareTower(W, FRONT, 4, G, G + 22, stone, p, false);
        c.squareTower(-W, 14, 4, G, G + 20, stone, p, false);
        c.squareTower(W, 14, 4, G, G + 20, stone, p, false);
        // passages des tours vers la cour
        for (int[] t : new int[][]{{-9, FRONT - 5}, {9, FRONT - 5}, {-W + 4, 14}, {W - 4, 14}, {-W + 4, FRONT - 4}, {W - 4, FRONT - 4}}) {
            for (int y = G + 1; y <= G + 2; y++) {
                c.set(t[0], y, t[1], Material.AIR);
            }
        }
        // cour : allée, lanternes, épicéas, réserves
        path(c, 16, FRONT + 2, G);
        for (int z = 17; z <= 26; z += 4) {
            lanternPost(c, -3, z, G);
            lanternPost(c, 3, z, G);
        }
        c.spruce(-20, G, 20, 8);
        c.spruce(21, G, 22, 7);
        c.spruce(-14, G, 12, 6);
        for (int x = 14; x <= 18; x++) {
            c.set(x, G + 1, 11, x % 2 == 0 ? Material.BARREL : Material.HAY_BLOCK);
        }
        well(c, 12, 24, G, p);
        bushes(c, new int[][]{{-8, 12}, {8, 12}, {-24, 25}, {24, 18}}, G);
    }

    /** Couronnement en encorbellement d'un bâtiment rectangulaire, à la hauteur y. */
    private static void crown(CastleCanvas c, int x1, int z1, int x2, int z2, int y, Stone stone) {
        for (int x = x1 - 1; x <= x2 + 1; x++) {
            for (int z = z1 - 1; z <= z2 + 1; z++) {
                boolean ring = x == x1 - 1 || x == x2 + 1 || z == z1 - 1 || z == z2 + 1;
                if (!ring) {
                    continue;
                }
                BlockFace out = x == x1 - 1 ? BlockFace.WEST : x == x2 + 1 ? BlockFace.EAST : z == z1 - 1 ? BlockFace.NORTH : BlockFace.SOUTH;
                c.stairs(x, y - 1, z, stone.stairs(), out.getOppositeFace(), true);
                c.set(x, y, z, stone.main());
                c.set(x, y + 1, z, (x + z) % 2 == 0 ? stone.wall() : Material.AIR);
            }
        }
    }
}
