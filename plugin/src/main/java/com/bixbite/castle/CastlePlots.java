package com.bixbite.castle;

/**
 * Emplacements des châteaux dans le monde castle : grille de pas `castle.spacing` (4000 blocs), parcourue en anneaux
 * autour de l'origine (1er anneau de 8 emplacements, puis le 2e de 16...). On peut aller d'un
 * château à l'autre à pied, en voyageant longtemps.
 */
final class CastlePlots {

    private CastlePlots() {
    }

    /** Coordonnées de grille (gx, gz) de l'emplacement n°slot. */
    static int[] grid(int slot) {
        int index = slot;
        for (int ring = 1; ; ring++) {
            int count = 8 * ring;
            if (index < count) {
                int side = index / (2 * ring);
                int step = index % (2 * ring);
                return switch (side) {
                    case 0 -> new int[]{ring, -ring + step};
                    case 1 -> new int[]{ring - step, ring};
                    case 2 -> new int[]{-ring, ring - step};
                    default -> new int[]{-ring + step, -ring};
                };
            }
            index -= count;
        }
    }

    static int centerX(int slot, int spacing) {
        return grid(slot)[0] * spacing;
    }

    static int centerZ(int slot, int spacing) {
        return grid(slot)[1] * spacing;
    }
}
