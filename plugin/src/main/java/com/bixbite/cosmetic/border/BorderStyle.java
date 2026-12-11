package com.bixbite.cosmetic.border;

import java.util.Locale;

/** Rendu des contours, choisi par borders.style ou /bixbite borders (essai des deux styles). */
public enum BorderStyle {
    SOL, PARTICULES, AUCUN;

    public static BorderStyle parse(String value) {
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException e) {
            return null;
        }
    }
}
