package com.bixbite.castle;

import com.bixbite.castle.CastleCanvas.Palette;
import com.bixbite.castle.CastleCanvas.Stone;
import org.bukkit.Material;

/**
 * Niveau 1 : enceinte ronde crénelée, châtelet d'entrée, logis à colombages de trois niveaux sous un toit à deux
 * pans aux couleurs de la faction, grande tour ronde à toit conique et drapeau, cour avec puits et jardin.
 */
final class CastleRing extends CastleModel {

    private static final int R = 20;

    @Override
    int flat() {
        return 27;
    }

    @Override
    int top() {
        return 50;
    }

    @Override
    int[] spawn() {
        return new int[]{0, 13};
    }

    @Override
    int[] exit() {
        return new int[]{-5, 15};
    }

    @Override
    int[] recovery() {
        return new int[]{4, 9};
    }

    @Override
    int[] heart() {
        return new int[]{0, 5};
    }

    @Override
    void build(CastleCanvas c, Palette p) {
        Stone stone = Stone.BRICKS;
        roundCurtain(c, R, G, 7, stone, p.roofTrim());
        // châtelet : deux tourelles carrées de part et d'autre de la porte
        for (int s = -1; s <= 1; s += 2) {
            c.walls(s * 2 + (s > 0 ? 0 : -3), G, R - 3, s * 2 + (s > 0 ? 3 : 0), G + 11, R + 1, stone);
            c.crenels(s * 2 + (s > 0 ? 0 : -3), R - 3, s * 2 + (s > 0 ? 3 : 0), R + 1, G + 12, stone);
            c.flag(s * 4, G + 12, R - 1, p);
        }
        c.box(-1, G + 8, R - 3, 1, G + 8, R + 1, stone.main());
        gate(c, R, G);
        gateDecor(c, R + 1, G, p);
        // logis
        building(c, -10, -13, 5, -4, G, 3, 5, stone, p, true, -3);
        c.gable(-10, -13, 5, -4, G + 15, true, p, stone);
        // grande tour
        c.roundTower(9, -10, 4.5, G, G + 24, stone, p.roofTrim(), 6);
        c.cone(9, -10, 4.5, G + 25, p, true);
        for (int y = G + 1; y <= G + 2; y++) {
            c.set(9, y, -6, Material.AIR);
            c.set(9, y, -5, Material.AIR);
        }
        // cour
        path(c, -3, R, G);
        well(c, 9, 4, G, p);
        for (int x = -12; x <= -7; x++) {
            for (int z = 2; z <= 6; z++) {
                c.set(x, G, z, (x + z) % 3 == 0 ? Material.ROOTED_DIRT : Material.GRASS_BLOCK);
                c.set(x, G + 1, z, (x + z) % 2 == 0 ? Material.ROSE_BUSH : Material.SHORT_GRASS);
            }
        }
        lanternPost(c, -3, 8, G);
        lanternPost(c, 3, 8, G);
        lanternPost(c, -3, 0, G);
        lanternPost(c, 3, 0, G);
        // escaliers de pierre vers le chemin de ronde, à l'est et à l'ouest
        for (int s = -1; s <= 1; s += 2) {
            for (int k = 0; k < 7; k++) {
                c.stairs(s * (R - 2), G + 1 + k, -3 + k, stone.stairs(), org.bukkit.block.BlockFace.SOUTH, false);
                c.box(s * (R - 2), G + 1, -3 + k, s * (R - 2), G + k, -3 + k, stone.main());
            }
        }
        bushes(c, new int[][]{{-15, -2}, {14, 8}, {-8, 13}, {12, -2}}, G);
    }
}
