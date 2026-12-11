package com.bixbite.cosmetic.border;

import org.bukkit.Material;

import java.util.Locale;

/** Style des contours, choisi par chaque joueur (/contours) ; défaut : borders.style. */
public enum BorderStyle {
    SOL("Ligne au sol", Material.ORANGE_CONCRETE, "Bande de béton coloré sur le sol"),
    PARTICULES("Particules", Material.BLAZE_POWDER, "Rideau de particules ondulant"),
    VERRE("Verre teinté", Material.ORANGE_STAINED_GLASS, "Mur de verre qui s'ouvre devant vous"),
    RUNES("Dalles runiques", Material.CHISELED_DEEPSLATE, "Runes lumineuses gravées dans le sol (pack)"),
    ESPRITS("Esprits", Material.SOUL_LANTERN, "Runes flottantes qui s'élèvent (pack)"),
    AURA("Aura", Material.LIME_STAINED_GLASS_PANE, "Mur lumineux qui s'estompe vers le haut (pack)"),
    AUCUN("Aucun", Material.BARRIER, "Pas de contours");

    private final String label;
    private final Material icon;
    private final String description;

    BorderStyle(String label, Material icon, String description) {
        this.label = label;
        this.icon = icon;
        this.description = description;
    }

    public String label() {
        return label;
    }

    public Material icon() {
        return icon;
    }

    public String description() {
        return description;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static BorderStyle parse(String value) {
        if (value == null) {
            return null;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
