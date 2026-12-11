package com.bixbite.welcome;

import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;

import java.util.List;

/** Livre de bienvenue : donné dans le kit de départ et ouvert par /guide. */
public final class GuideBook {

    private GuideBook() {
    }

    private static Component page(String title, String body) {
        return Component.text(title + "\n\n", NamedTextColor.DARK_RED, TextDecoration.BOLD)
                .append(Component.text(body, NamedTextColor.BLACK).decoration(TextDecoration.BOLD, false));
    }

    private static List<Component> pages() {
        return List.of(
                page("BIXBITE", "Survie faction.\n\nUne semaine de jeu dure 30 minutes. Miner, couper du bois, chasser et combattre rapportent des points à vous et à votre faction."),
                page("Fin de semaine", "Les points de la semaine de chaque faction deviennent des Bixbite, multipliés par son rang : x10 pour la 1re, x5 pour la 2e, x2 pour la 3e.\n\nLes Bixbite vont au trésor de la faction."),
                page("Factions", "Vous commencez dans Aurore ou Noone, et passez librement de l'une à l'autre.\n\n/f : créer votre faction, inviter, gérer les rôles, le trésor, le coffre et les missions."),
                page("Territoire", "/f claim : revendiquer le chunk où vous êtes (payé par le trésor).\n/f carte : carte du territoire.\n/f sethome puis /f home : point de retour.\n/contours : style des bordures."),
                page("Relations", "/f allie <faction> : proposer ou accepter une alliance.\n/f ennemi <faction> : déclarer la guerre.\n/f neutre <faction>\n/f relations\n\nPas de dégâts entre membres ni entre alliés."),
                page("Combat", "Un coup entre joueurs vous met en combat pendant 15 secondes : se déconnecter vous tue et vous perdez votre stuff. Pas de téléportation en combat.\n\n/prime : mettre une prime sur une tête."),
                page("Commandes", "/rtp : lieu au hasard\n/spawn\n/tpa, /tpahere\n/msg, /r\n/top : classements\n/marche\n/titres\n/zones\n/guide : ce livre"));
    }

    public static Book book() {
        return Book.book(Component.text("Guide Bixbite"), Component.text("Bixbite"), pages());
    }

    public static ItemStack item() {
        ItemStack item = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) item.getItemMeta();
        meta.title(Component.text("Guide Bixbite"));
        meta.author(Component.text("Bixbite"));
        meta.pages(pages());
        item.setItemMeta(meta);
        return item;
    }
}
