package com.bixbite.menu;

import com.bixbite.BixbitePlugin;
import com.bixbite.manager.FactionManager;
import com.bixbite.model.Faction;
import com.bixbite.model.FactionMember;
import com.bixbite.model.Role;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.Objects;

/** Menu d'actions sur un membre sélectionné (promouvoir, rétrograder, exclure, transférer le lead). */
public final class MemberActionMenu extends Menu {

    private final Player actor;
    private final FactionMember target;
    private final Runnable onBack;

    public MemberActionMenu(Player actor, FactionMember target, Runnable onBack) {
        super(Component.text("Gérer le membre", NamedTextColor.DARK_RED), 3);
        this.actor = Objects.requireNonNull(actor, "actor");
        this.target = Objects.requireNonNull(target, "target");
        this.onBack = Objects.requireNonNull(onBack, "onBack");
    }

    @Override
    protected void build() {
        for (int i = 0; i < size(); i++) {
            set(i, Button.decoration(Items.filler()));
        }

        FactionManager fm = BixbitePlugin.getInstance().getFactionManager();
        Faction faction = fm.getFactionOf(actor.getUniqueId());
        Role actorRole = fm.getRoleOf(actor.getUniqueId());
        OfflinePlayer targetOp = Bukkit.getOfflinePlayer(target.playerId());
        String targetName = targetOp.getName() != null ? targetOp.getName() : target.playerId().toString();

        // Si l'acteur n'est plus dans la même faction
        if (faction == null || actorRole == null || !faction.members().containsKey(target.playerId())) {
            actor.sendMessage(Component.text("Action impossible : le joueur ne fait plus partie de votre faction.", NamedTextColor.RED));
            onBack.run();
            return;
        }

        // Tête centrale du joueur ciblé
        set(4, Button.decoration(
                Items.playerHead(targetOp,
                        Component.text(targetName, NamedTextColor.GOLD),
                        Component.text("Rôle actuel : " + target.role().title(), NamedTextColor.GRAY))
        ));

        // 1. Actions réservées au CHEF
        if (actorRole == Role.LEADER && !actor.getUniqueId().equals(target.playerId())) {
            if (target.role() == Role.MEMBER) {
                // Promouvoir Officier
                set(10, new Button(
                        Items.named(Material.LIME_DYE, Component.text("Promouvoir Officier", NamedTextColor.GREEN)),
                        event -> {
                            fm.setPlayerRole(target.playerId(), Role.OFFICER);
                            actor.sendMessage(Component.text(targetName + " est maintenant Officier.", NamedTextColor.GREEN));
                            saveAndRefresh();
                        }
                ));
            } else if (target.role() == Role.OFFICER) {
                // Rétrograder Membre
                set(10, new Button(
                        Items.named(Material.ORANGE_DYE, Component.text("Rétrograder Membre", NamedTextColor.GOLD)),
                        event -> {
                            fm.setPlayerRole(target.playerId(), Role.MEMBER);
                            actor.sendMessage(Component.text(targetName + " a été rétrogradé Membre.", NamedTextColor.GOLD));
                            saveAndRefresh();
                        }
                ));
            }

            // Transférer le rôle de Chef
            set(12, new Button(
                    Items.named(Material.GOLDEN_HELMET, Component.text("Transférer le rôle de Chef", NamedTextColor.YELLOW),
                            Component.text("Attention : vous deviendrez Officier !", NamedTextColor.RED)),
                    event -> new ConfirmMenu(
                            Component.text("Transférer le rôle de Chef", NamedTextColor.DARK_RED),
                            Component.text("Voulez-vous céder la direction de la faction à " + targetName + " ?"),
                            () -> {
                                fm.setPlayerRole(target.playerId(), Role.LEADER);
                                actor.sendMessage(Component.text(targetName + " est désormais le nouveau Chef !", NamedTextColor.GREEN));
                                saveAndRefresh();
                            },
                            () -> open(actor)
                    ).open(actor)
            ));
        }

        // 2. Exclure de la faction (Chef peut exclure tout le monde sauf lui-même, Officier peut exclure Membre uniquement)
        boolean canKick = false;
        if (!actor.getUniqueId().equals(target.playerId())) {
            if (actorRole == Role.LEADER) {
                canKick = true;
            } else if (actorRole == Role.OFFICER && target.role() == Role.MEMBER) {
                canKick = true;
            }
        }

        if (canKick) {
            set(14, new Button(
                    Items.named(Material.BARRIER, Component.text("Exclure de la faction", NamedTextColor.RED)),
                    event -> new ConfirmMenu(
                            Component.text("Exclure " + targetName, NamedTextColor.DARK_RED),
                            Component.text("Êtes-vous sûr de vouloir exclure ce joueur de la faction ?"),
                            () -> {
                                fm.setPlayerMembership(target.playerId(), null, null);
                                // Réaffectation à une faction de base pour respecter la règle "un joueur a toujours une faction"
                                Faction base = fm.getLeastPopulatedBaseFaction();
                                if (base != null) {
                                    fm.setPlayerMembership(target.playerId(), base.id(), Role.MEMBER);
                                }

                                Player onlineTarget = Bukkit.getPlayer(target.playerId());
                                if (onlineTarget != null && onlineTarget.isOnline()) {
                                    onlineTarget.sendMessage(Component.text("Vous avez été exclu de votre faction.", NamedTextColor.RED));
                                    BixbitePlugin.getInstance().updatePlayerTabList(onlineTarget);
                                }

                                actor.sendMessage(Component.text(targetName + " a été exclu de la faction.", NamedTextColor.GREEN));
                                saveAndRefresh();
                            },
                            () -> open(actor)
                    ).open(actor)
            ));
        }

        // Bouton Retour
        set(22, new Button(
                Items.named(Material.ARROW, Component.text("Retour à la liste des membres", NamedTextColor.GRAY)),
                event -> onBack.run()
        ));
    }

    private void saveAndRefresh() {
        BixbitePlugin.getInstance().onPlayerFactionChanged(actor);
        Player onlineTarget = Bukkit.getPlayer(target.playerId());
        if (onlineTarget != null && onlineTarget.isOnline()) {
            BixbitePlugin.getInstance().onPlayerFactionChanged(onlineTarget);
        }
        BixbitePlugin.getInstance().getJsonStorage().saveAsynchronously(
                BixbitePlugin.getInstance().getFactionManager().createSnapshot()
        );
        onBack.run();
    }
}
