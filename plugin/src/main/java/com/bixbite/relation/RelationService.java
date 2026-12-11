package com.bixbite.relation;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Faction;
import com.bixbite.model.Role;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Alliances et ennemis entre factions personnalisées. Chaque faction enregistre un souhait (Faction.relations) :
 * une alliance n'existe que si les deux le veulent ; un ennemi déclaré l'est pour les deux. L'hostilité l'emporte.
 * Les factions de base (Aurore, Noone) n'ont pas de relations. Gestion : chef et officiers.
 */
public final class RelationService {

    public static final String ALLY = "ALLY";
    public static final String ENEMY = "ENEMY";

    private final BixbitePlugin plugin;

    public RelationService(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    public Relation between(Faction a, Faction b) {
        if (a == null || b == null) {
            return Relation.NEUTRAL;
        }
        if (a.id().equals(b.id())) {
            return Relation.SAME;
        }
        String ab = a.relationWish(b.id());
        String ba = b.relationWish(a.id());
        if (ENEMY.equals(ab) || ENEMY.equals(ba)) {
            return Relation.ENEMY;
        }
        if (ALLY.equals(ab) && ALLY.equals(ba)) {
            return Relation.ALLY;
        }
        return Relation.NEUTRAL;
    }

    public Relation between(UUID playerA, UUID playerB) {
        return between(plugin.getFactionManager().getFactionOf(playerA), plugin.getFactionManager().getFactionOf(playerB));
    }

    /** /f allie, /f ennemi, /f neutre. wish : ALLY, ENEMY ou null. */
    public void declare(Player player, String targetName, String wish) {
        Faction own = plugin.getFactionManager().getFactionOf(player.getUniqueId());
        Faction target = targetName == null ? null : plugin.getFactionManager().getFaction(targetName);
        if (target == null && targetName != null) {
            target = plugin.getFactionManager().getFactionByName(targetName).orElse(null);
        }
        Role role = plugin.getFactionManager().getRoleOf(player.getUniqueId());
        if (own == null || own.isBaseFaction()) {
            error(player, "Les factions de base n'ont pas de relations : créez votre faction.");
        } else if (role == null || !role.isAtLeast(Role.OFFICER)) {
            error(player, "Seuls le Chef et les Officiers gèrent les relations.");
        } else if (target == null) {
            error(player, "Faction introuvable. Usage : /f allie|ennemi|neutre <faction>");
        } else if (target.isBaseFaction() || target.id().equals(own.id())) {
            error(player, "Impossible avec cette faction.");
        } else {
            Relation before = between(own, target);
            own.setRelationWish(target.id(), wish);
            plugin.getSaveScheduler().markDirty();
            announce(own, target, before, between(own, target), wish);
        }
    }

    private void announce(Faction own, Faction target, Relation before, Relation after, String wish) {
        if (after == Relation.ALLY && before != Relation.ALLY) {
            tell(own, Component.text("Alliance conclue avec " + target.displayName() + ".", NamedTextColor.GREEN));
            tell(target, Component.text("Alliance conclue avec " + own.displayName() + ".", NamedTextColor.GREEN));
        } else if (ALLY.equals(wish) && after == Relation.NEUTRAL) {
            tell(own, Component.text("Proposition d'alliance envoyée à " + target.displayName() + ".", NamedTextColor.YELLOW));
            tell(target, Component.text(own.displayName() + " propose une alliance. Acceptez avec /f allie " + own.id(), NamedTextColor.YELLOW));
        } else if (after == Relation.ENEMY && before != Relation.ENEMY) {
            Component msg = Component.text(own.displayName() + " déclare la guerre à " + target.displayName() + " !", NamedTextColor.GOLD);
            Bukkit.getOnlinePlayers().forEach(p -> p.sendMessage(msg));
        } else if (after != before) {
            tell(own, Component.text("Relation avec " + target.displayName() + " : " + after.label() + ".", NamedTextColor.GRAY));
            tell(target, Component.text("Relation avec " + own.displayName() + " : " + after.label() + ".", NamedTextColor.GRAY));
        } else {
            tell(own, Component.text("Votre souhait est enregistré (relation actuelle : " + after.label() + ").", NamedTextColor.GRAY));
        }
    }

    /** /f relations : liste dans le chat. */
    public void list(Player player) {
        Faction own = plugin.getFactionManager().getFactionOf(player.getUniqueId());
        if (own == null) {
            return;
        }
        player.sendMessage(Component.text("Relations de " + own.displayName() + " :", NamedTextColor.GOLD));
        boolean any = false;
        for (Faction other : plugin.getFactionManager().allFactions().values()) {
            if (other.isBaseFaction() || other.id().equals(own.id())) {
                continue;
            }
            Relation relation = between(own, other);
            boolean pendingIn = ALLY.equals(other.relationWish(own.id())) && relation == Relation.NEUTRAL;
            boolean pendingOut = ALLY.equals(own.relationWish(other.id())) && relation == Relation.NEUTRAL;
            if (relation == Relation.NEUTRAL && !pendingIn && !pendingOut) {
                continue;
            }
            any = true;
            String suffix = pendingIn ? " (vous propose une alliance)" : pendingOut ? " (alliance proposée)" : "";
            player.sendMessage(Component.text("  " + other.displayName(), other.parseColor())
                    .append(Component.text(" : " + relation.label() + suffix, relation.color())));
        }
        if (!any) {
            player.sendMessage(Component.text("  Aucune relation.", NamedTextColor.GRAY));
        }
    }

    private static void tell(Faction faction, Component message) {
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (faction.getMember(online.getUniqueId()) != null) {
                online.sendMessage(message);
            }
        }
    }

    private static void error(Player player, String message) {
        player.sendMessage(Component.text(message, NamedTextColor.RED));
    }
}
