package com.bixbite.castle;

import com.bixbite.castle.CastleCanvas.Palette;
import com.bixbite.castle.CastleCanvas.Stone;
import org.bukkit.Material;

/**
 * Niveau 2 : manoir fortifié. Enceinte carrée à quatre tours d'angle coiffées de cônes, châtelet à deux tours et
 * drapeaux, grand logis à colombages flanqué de deux ailes, deux tours de façade et un haut beffroi à l'arrière ;
 * cour pavée avec puits, jardins et lanternes.
 */
final class CastleManor extends CastleModel {

    private static final int H = 27;

    @Override
    int flat() {
        return 36;
    }

    @Override
    int top() {
        return 62;
    }

    @Override
    int[] spawn() {
        return new int[]{0, 17};
    }

    @Override
    int[] exit() {
        return new int[]{-6, 20};
    }

    @Override
    int[] recovery() {
        return new int[]{6, 12};
    }

    @Override
    int[] heart() {
        return new int[]{0, 8};
    }

    @Override
    void build(CastleCanvas c, Palette p) {
        Stone stone = Stone.BRICKS;
        squareCurtain(c, H, G, 9, stone, p.roofTrim());
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                c.roundTower(sx * H, sz * H, 4.5, G, G + 15, stone, p.roofTrim(), 5);
                c.cone(sx * H, sz * H, 4.5, G + 16, p, sz < 0);
                for (int y = G + 1; y <= G + 2; y++) {
                    c.set(sx * (H - 3), y, sz * (H - 3), Material.AIR);
                }
                for (int y = G + 10; y <= G + 11; y++) {
                    c.set(sx * (H - 4), y, sz * H, Material.AIR);
                    c.set(sx * H, y, sz * (H - 4), Material.AIR);
                }
            }
        }
        // châtelet
        for (int s = -1; s <= 1; s += 2) {
            c.roundTower(s * 5, H, 3.5, G, G + 16, stone, p.roofTrim(), 5);
            c.cone(s * 5, H, 3.5, G + 17, p, true);
        }
        c.box(-2, G + 9, H - 1, 2, G + 9, H + 1, stone.main());
        c.crenels(-2, H + 1, 2, H + 1, G + 10, stone);
        gate(c, H, G);
        // logis central et ailes
        building(c, -10, -20, 10, -6, G, 3, 5, stone, p, true, 0);
        c.gable(-10, -20, 10, -6, G + 15, true, p, stone);
        for (int s = -1; s <= 1; s += 2) {
            int x1 = s < 0 ? -19 : 11;
            int x2 = s < 0 ? -11 : 19;
            building(c, x1, -20, x2, -2, G, 3, 5, stone, p, true, (x1 + x2) / 2);
            c.gable(x1, -20, x2, -2, G + 15, false, p, stone);
            // tours de façade
            c.roundTower(s * 10, -5, 3.5, G, G + 22, stone, p.roofTrim(), 5);
            c.cone(s * 10, -5, 3.5, G + 23, p, true);
        }
        // passages entre logis et ailes
        for (int s = -1; s <= 1; s += 2) {
            for (int y = G + 1; y <= G + 2; y++) {
                c.set(s * 10, y, -12, Material.AIR);
                c.set(s * 11, y, -12, Material.AIR);
            }
        }
        // beffroi
        c.roundTower(0, -22, 5, G, G + 30, stone, p.roofTrim(), 6);
        c.cone(0, -22, 5, G + 31, p, true);
        for (int y = G + 1; y <= G + 2; y++) {
            c.set(0, y, -20, Material.AIR);
            c.set(0, y, -21, Material.AIR);
        }
        // cour
        for (int x = -8; x <= 8; x++) {
            for (int z = -4; z <= H - 3; z++) {
                c.set(x, G, z, (x * 7 + z * 3) % 5 == 0 ? Material.MOSSY_COBBLESTONE : Material.STONE_BRICKS);
            }
        }
        path(c, -5, H, G);
        well(c, 5, 4, G, p);
        for (int s = -1; s <= 1; s += 2) {
            for (int x = 12; x <= 20; x++) {
                for (int z = 4; z <= 10; z++) {
                    c.set(s * x, G, z, Material.GRASS_BLOCK);
                    double r = c.random.nextDouble();
                    c.set(s * x, G + 1, z, r < 0.3 ? Material.PEONY : r < 0.6 ? Material.SHORT_GRASS : r < 0.7 ? Material.LILAC : Material.AIR);
                }
            }
            for (int z = 0; z <= 20; z += 5) {
                lanternPost(c, s * 9, z, G);
            }
            c.set(s * 16, G + 1, 15, Material.HAY_BLOCK);
            c.set(s * 16, G + 2, 15, Material.HAY_BLOCK);
            c.set(s * 17, G + 1, 15, Material.HAY_BLOCK);
        }
        bushes(c, new int[][]{{-22, -2}, {22, 0}, {-24, 18}, {23, 20}, {-12, 24}, {12, 24}}, G);
    }
}
