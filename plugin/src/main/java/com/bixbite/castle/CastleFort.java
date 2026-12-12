package com.bixbite.castle;

import com.bixbite.castle.CastleCanvas.Palette;
import com.bixbite.castle.CastleCanvas.Stone;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;

/**
 * Niveau 0 : petit fort de pierre. Cour carrée fermée par une enceinte crénelée, trois tours rondes à créneaux
 * aux angles, une quatrième plus haute coiffée d'un toit conique aux couleurs de la faction, donjon carré contre le
 * mur nord avec son drapeau.
 */
final class CastleFort extends CastleModel {

    private static final int H = 9;

    @Override
    int flat() {
        return 18;
    }

    @Override
    int top() {
        return 40;
    }

    @Override
    int[] spawn() {
        return new int[]{0, 5};
    }

    @Override
    int[] exit() {
        return new int[]{-5, 6};
    }

    @Override
    int[] recovery() {
        return new int[]{3, 2};
    }

    @Override
    int[] heart() {
        return new int[]{0, 1};
    }

    @Override
    void build(CastleCanvas c, Palette p) {
        Stone stone = Stone.BRICKS;
        squareCurtain(c, H, G, 8, stone, null);
        gateDecor(c, H, G, p);
        // donjon carré contre le mur nord
        building(c, -4, -H + 1, 4, -1, G, 3, 5, stone, p, false, 0);
        for (int x = -4; x <= 4; x++) {
            for (int z = -H + 1; z <= -1; z++) {
                boolean edge = x == -4 || x == 4 || z == -H + 1 || z == -1;
                if (edge) {
                    c.set(x, G + 16, z, (x + z) % 2 == 0 ? stone.wall() : Material.AIR);
                    BlockFace out = CastleCanvas.outward(x, z + 4);
                    if (x == -4 || x == 4 || z == -1) {
                        c.stairs(x + out.getModX(), G + 14, z + out.getModZ(), stone.stairs(), out.getOppositeFace(), true);
                        c.set(x + out.getModX(), G + 15, z + out.getModZ(), stone.main());
                    }
                }
            }
        }
        c.flag(0, G + 16, -4, p);
        // tours d'angle
        c.roundTower(-H, H, 3, G, G + 12, stone, null, 4);
        c.roundTower(H, H, 3, G, G + 12, stone, null, 4);
        c.roundTower(-H, -H, 3, G, G + 12, stone, null, 4);
        c.roundTower(H, -H, 3, G, G + 18, stone, p.roofTrim(), 4);
        c.cone(H, -H, 3, G + 19, p, false);
        for (int[] t : new int[][]{{-H, H}, {H, H}, {-H, -H}, {H, -H}}) {
            int sx = Integer.signum(t[0]);
            int sz = Integer.signum(t[1]);
            for (int y = G + 1; y <= G + 2; y++) {
                c.set(t[0] - sx * 2, y, t[1] - sz * 2, Material.AIR);
            }
            for (int y = G + 9; y <= G + 10; y++) {
                c.set(t[0] - sx * 3, y, t[1], Material.AIR);
                c.set(t[0], y, t[1] - sz * 3, Material.AIR);
            }
        }
        // cour
        path(c, 0, H, G);
        lanternPost(c, -3, 4, G);
        lanternPost(c, 3, 4, G);
        bushes(c, new int[][]{{-7, 2}, {6, -1}, {-6, -2}}, G);
        for (int x = 5; x <= 7; x++) {
            c.set(x, G + 1, 6, Material.HAY_BLOCK);
        }
        // feuillage au pied de la façade
        bushes(c, new int[][]{{-4, H + 2}, {4, H + 2}, {-7, H + 2}, {7, H + 2}}, G);
    }
}
