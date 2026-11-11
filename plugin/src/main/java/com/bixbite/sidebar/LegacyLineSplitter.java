package com.bixbite.sidebar;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/**
 * Découpe une ligne de sidebar en prefix et suffix de team compatibles avec les clients anciens.
 * Les clients antérieurs à 1.13 limitent prefix et suffix à 16 caractères chacun, codes couleur compris.
 * Les codes legacy ne servent qu'au calcul interne de la découpe : le résultat reste en Component.
 */
public final class LegacyLineSplitter {

    public static final int MAX_PART_LENGTH = 16;

    private static final char SECTION = '§';
    private static final LegacyComponentSerializer SERIALIZER = LegacyComponentSerializer.legacySection();

    /** Prefix et suffix d'une ligne, prêts à être appliqués sur une team. */
    public record Parts(Component prefix, Component suffix) {
    }

    private LegacyLineSplitter() {
    }

    public static Parts split(Component line) {
        String legacy = SERIALIZER.serialize(line);
        if (legacy.length() <= MAX_PART_LENGTH) {
            return new Parts(SERIALIZER.deserialize(legacy), Component.empty());
        }

        int cut = MAX_PART_LENGTH;
        if (legacy.charAt(cut - 1) == SECTION) {
            cut--; // ne jamais séparer un code couleur de son caractère
        }
        String prefix = legacy.substring(0, cut);
        String rest = legacy.substring(cut);

        // L'entrée invisible se termine par un reset : le suffix doit reprendre la couleur du prefix.
        String suffix = startsWithColorCode(rest) ? rest : lastFormatCodes(prefix) + rest;
        if (suffix.length() > MAX_PART_LENGTH) {
            suffix = stripDanglingSection(suffix.substring(0, MAX_PART_LENGTH - 1)) + "…";
        }
        return new Parts(SERIALIZER.deserialize(prefix), SERIALIZER.deserialize(suffix));
    }

    private static boolean startsWithColorCode(String text) {
        return text.length() >= 2 && text.charAt(0) == SECTION && isColor(text.charAt(1));
    }

    /** Équivalent de ChatColor.getLastColors : dernière couleur suivie des formats actifs. */
    private static String lastFormatCodes(String text) {
        StringBuilder codes = new StringBuilder();
        for (int i = 0; i < text.length() - 1; i++) {
            if (text.charAt(i) != SECTION) {
                continue;
            }
            char code = Character.toLowerCase(text.charAt(i + 1));
            if (isColor(code)) {
                codes.setLength(0);
                if (code != 'r') {
                    codes.append(SECTION).append(code);
                }
            } else if (code >= 'k' && code <= 'o') {
                codes.append(SECTION).append(code);
            }
            i++;
        }
        return codes.toString();
    }

    private static boolean isColor(char code) {
        char c = Character.toLowerCase(code);
        return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || c == 'r';
    }

    private static String stripDanglingSection(String text) {
        return text.endsWith(String.valueOf(SECTION)) ? text.substring(0, text.length() - 1) : text;
    }
}
