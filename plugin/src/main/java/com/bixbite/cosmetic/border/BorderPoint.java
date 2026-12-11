package com.bixbite.cosmetic.border;

import org.bukkit.Color;

/**
 * Un point de contour : colonne de bloc (bx, bz) pour la ligne au sol, position exacte (px, pz) pour les particules,
 * direction du bord (angle en radians autour de l'axe vertical, 0 = le long de X) et largeur du segment pour l'aura.
 */
record BorderPoint(int bx, int bz, double px, double pz, Color color, double angle, double width) {
}
