package com.bixbite.cosmetic.border;

import org.bukkit.Color;

/** Un point de contour : colonne de bloc (bx, bz) pour la ligne au sol, position exacte (px, pz) pour les particules. */
record BorderPoint(int bx, int bz, double px, double pz, Color color) {
}
