package com.bixbite.cosmetic;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Role;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import org.bukkit.entity.Player;

/**
 * Icônes du resource pack (caractères privés, voir website/tools/pack_visuals.py, dict GLYPHS).
 * Elles ne sont envoyées qu'aux joueurs dont le pack est chargé : les autres reçoivent du texte normal,
 * jamais de carrés vides.
 */
public final class Glyphs {

    public static final char LOGO = '';
    public static final char LOGO_SMALL = '';
    public static final char GEM = '';
    public static final char LEADER = '';
    public static final char OFFICER = '';
    public static final char MEMBER = '';
    public static final char MEDAL_1 = '';

    private Glyphs() {
    }

    /** Vrai si ce destinataire a le pack Bixbite chargé. */
    public static boolean enabled(Audience audience) {
        ResourcePackService packs = BixbitePlugin.getInstance().getResourcePackService();
        return audience instanceof Player player && packs != null && packs.hasPack(player.getUniqueId());
    }

    /** Une icône : blanche (la couleur du texte teinte l'image) et sans ombre portée. */
    public static Component icon(char glyph) {
        return Component.text(String.valueOf(glyph), NamedTextColor.WHITE).shadowColor(ShadowColor.none());
    }

    public static Component role(Role role) {
        if (role == null) {
            return Component.empty();
        }
        return icon(switch (role) {
            case LEADER -> LEADER;
            case OFFICER -> OFFICER;
            case MEMBER -> MEMBER;
        });
    }

    /** Emblème de la faction, teinté de sa couleur, avec son nom au survol. */
    public static Component emblem(com.bixbite.model.Faction faction) {
        return Component.text(String.valueOf(Emblem.of(faction).glyph()), faction.parseColor())
                .shadowColor(ShadowColor.none())
                .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(Component.text(faction.displayName(), faction.parseColor())));
    }

    /** Médaille pour les rangs 1 à 3, sinon rien. */
    public static Component medal(int rank) {
        return rank >= 1 && rank <= 3 ? icon((char) (MEDAL_1 + rank - 1)) : Component.empty();
    }
}
