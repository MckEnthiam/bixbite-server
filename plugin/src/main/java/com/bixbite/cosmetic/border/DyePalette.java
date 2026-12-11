package com.bixbite.cosmetic.border;

import org.bukkit.Color;
import org.bukkit.Material;

/** Teinte de bloc (béton, verre teinté) la plus proche d'une couleur de faction. */
public final class DyePalette {

    private static final String[] NAMES = {"WHITE", "ORANGE", "MAGENTA", "LIGHT_BLUE", "YELLOW", "LIME", "PINK", "GRAY",
            "LIGHT_GRAY", "CYAN", "PURPLE", "BLUE", "BROWN", "GREEN", "RED", "BLACK"};
    private static final int[] RGB = {0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA, 0x474F52,
            0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21};

    private DyePalette() {
    }

    public static Material material(Color color, String suffix) {
        return Material.valueOf(NAMES[index(color)] + suffix);
    }

    /** Indice de la teinte la plus proche (ordre de NAMES, partagé avec le pack). */
    public static int index(Color color) {
        int best = 0;
        long bestDistance = Long.MAX_VALUE;
        for (int i = 0; i < RGB.length; i++) {
            long dr = ((RGB[i] >> 16) & 0xFF) - color.getRed();
            long dg = ((RGB[i] >> 8) & 0xFF) - color.getGreen();
            long db = (RGB[i] & 0xFF) - color.getBlue();
            long distance = dr * dr + dg * dg + db * db;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = i;
            }
        }
        return best;
    }
}
