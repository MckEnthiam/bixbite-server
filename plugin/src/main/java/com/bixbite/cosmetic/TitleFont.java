package com.bixbite.cosmetic;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Police « titre » du pack (bixbite:title, website/tools/title_font.py) : tout texte en gras est redessiné
 * dans le style du logo, pour les joueurs dont le pack est chargé. Les caractères absents de la police
 * (espaces, symboles rares) restent dans la police normale, jamais de carré vide.
 */
public final class TitleFont {

    public static final Key FONT = Key.key("bixbite", "title");

    /** Doit rester identique à title_font.SUPPORTED. */
    static final String SUPPORTED = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789!?.,:'-+/#()%»"
            + "abcdefghijklmnopqrstuvwxyzéèêëàâîïôùûüÉÈÊËÀÂÎÏÔÙÛÜÇç";

    private TitleFont() {
    }

    /** Version du composant pour ce destinataire : convertie s'il a le pack, inchangée sinon. */
    public static Component forViewer(Audience viewer, Component component) {
        return Glyphs.enabled(viewer) ? convert(component, false) : component;
    }

    /** Tout le composant dans la police titre (titres de menus, noms d'objets de menu). */
    public static Component whole(Component component) {
        return convert(component, true);
    }

    /** Seules les parties en gras passent dans la police titre. */
    public static Component bold(Component component) {
        return convert(component, false);
    }

    public static void showTitle(Player player, Title title) {
        if (!Glyphs.enabled(player)) {
            player.showTitle(title);
            return;
        }
        player.showTitle(Title.title(whole(title.title()), bold(title.subtitle()), title.times()));
    }

    public static void send(Player player, Component message) {
        player.sendMessage(forViewer(player, message));
    }

    private static Component convert(Component component, boolean inheritedBold) {
        TextDecoration.State state = component.decoration(TextDecoration.BOLD);
        boolean bold = state == TextDecoration.State.NOT_SET ? inheritedBold : state == TextDecoration.State.TRUE;

        List<Component> children = new ArrayList<>();
        Component result = component;
        if (component instanceof TextComponent text) {
            String content = symbols(text.content());
            if (bold && !content.isEmpty()) {
                result = Component.text("").style(text.style());
                children.addAll(runs(content));
            } else {
                result = text.content(content);
            }
        }
        for (Component child : component.children()) {
            children.add(convert(child, bold));
        }
        return result.children(children);
    }

    /** Découpe en suites de caractères pris en charge (police titre, sans gras) ou non (police normale). */
    private static List<Component> runs(String content) {
        List<Component> parts = new ArrayList<>();
        StringBuilder run = new StringBuilder();
        boolean supported = false;
        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            boolean s = SUPPORTED.indexOf(c) >= 0;
            if (run.length() > 0 && s != supported) {
                parts.add(part(run.toString(), supported));
                run.setLength(0);
            }
            supported = s;
            run.append(c);
        }
        if (run.length() > 0) {
            parts.add(part(run.toString(), supported));
        }
        return parts;
    }

    private static Component part(String text, boolean supported) {
        return supported
                ? Component.text(text).font(FONT).decoration(TextDecoration.BOLD, false)
                : Component.text(text);
    }

    /** Symboles Unicode remplacés par les icônes du pack. */
    private static String symbols(String content) {
        if (content.indexOf('⛃') < 0 && content.indexOf('♚') < 0) {
            return content;
        }
        return content.replace('⛃', Glyphs.GEM).replace('♚', Glyphs.LEADER);
    }
}
