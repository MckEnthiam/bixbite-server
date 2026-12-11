package com.bixbite.cosmetic;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Faction;
import org.bukkit.Material;

import java.util.Locale;

/**
 * Emblèmes de faction dessinés dans le pack (website/tools/identity_visuals.py, dict EMBLEMS, même ordre,
 * U+E010 et suivants). Choisi par le chef (/f embleme), sinon base-factions.<id>.emblem, sinon tiré de l'id.
 */
public enum Emblem {
    SOLEIL("Soleil", Material.SUNFLOWER), LUNE("Lune", Material.CLOCK), CRANE("Crâne", Material.SKELETON_SKULL),
    ARBRE("Arbre", Material.OAK_SAPLING), FLAMME("Flamme", Material.BLAZE_POWDER), VAGUE("Vague", Material.WATER_BUCKET),
    ETOILE("Étoile", Material.NETHER_STAR), ANCRE("Ancre", Material.ANVIL), ECLAIR("Éclair", Material.GLOWSTONE_DUST),
    BOUCLIER("Bouclier", Material.SHIELD), OEIL("Œil", Material.ENDER_EYE), TOUR("Tour", Material.STONE_BRICKS);

    private final String label;
    private final Material icon;

    Emblem(String label, Material icon) {
        this.label = label;
        this.icon = icon;
    }

    public String label() {
        return label;
    }

    public Material icon() {
        return icon;
    }

    public char glyph() {
        return (char) (0xE010 + ordinal());
    }

    public static Emblem parse(String value) {
        if (value == null) {
            return null;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static Emblem of(Faction faction) {
        Emblem chosen = parse(faction.emblem());
        if (chosen != null) {
            return chosen;
        }
        Emblem configured = parse(BixbitePlugin.getInstance().getConfig().getString("base-factions." + faction.id() + ".emblem"));
        if (configured != null) {
            return configured;
        }
        return values()[Math.floorMod(faction.id().hashCode(), values().length)];
    }
}
