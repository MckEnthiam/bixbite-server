package com.bixbite.relation;

import net.kyori.adventure.text.format.NamedTextColor;

/** Relation vue depuis une faction vers une autre. */
public enum Relation {
    SAME("Votre faction", NamedTextColor.GREEN),
    ALLY("Allié", NamedTextColor.GREEN),
    ENEMY("Ennemi", NamedTextColor.RED),
    NEUTRAL("Neutre", NamedTextColor.WHITE);

    private final String label;
    private final NamedTextColor color;

    Relation(String label, NamedTextColor color) {
        this.label = label;
        this.color = color;
    }

    public String label() {
        return label;
    }

    /** Couleur du nom des joueurs selon la relation (nom au-dessus de la tête, Tab). */
    public NamedTextColor color() {
        return color;
    }
}
