package com.bixbite.menu;

import com.bixbite.BixbitePlugin;
import com.bixbite.manager.FactionManager;
import com.bixbite.manager.InvitationManager;
import com.bixbite.model.Faction;
import com.bixbite.model.Invitation;
import com.bixbite.model.Role;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.List;

/** Menu listant les invitations reçues par le joueur. */
public final class InvitationsMenu extends PaginatedMenu<Invitation> {

    public InvitationsMenu(Player player, Runnable onBack) {
        super(
                Component.text("Invitations reçues", NamedTextColor.DARK_RED),
                player,
                BixbitePlugin.getInstance().getInvitationManager().getValidInvitationsFor(player.getUniqueId()),
                invitation -> createInvitationButton(player, invitation, onBack),
                p -> onBack.run()
        );
    }

    private static Button createInvitationButton(Player player, Invitation invitation, Runnable onBack) {
        FactionManager fm = BixbitePlugin.getInstance().getFactionManager();
        Faction targetFaction = fm.getFaction(invitation.factionId());
        String facName = targetFaction != null ? targetFaction.displayName() : invitation.factionId();
        Material icon = targetFaction != null ? targetFaction.parseIcon() : Material.PAPER;

        OfflinePlayer inviterOp = Bukkit.getOfflinePlayer(invitation.inviterId());
        String inviterName = inviterOp.getName() != null ? inviterOp.getName() : "Inconnu";

        long remainingSec = Math.max(0, (invitation.expiresAtMillis() - System.currentTimeMillis()) / 1000L);

        return new Button(
                Items.named(icon,
                        Component.text(facName, targetFaction != null ? targetFaction.parseColor() : NamedTextColor.WHITE),
                        Component.text("Envoyée par : " + inviterName, NamedTextColor.GRAY),
                        Component.text("Expire dans : " + remainingSec + "s", NamedTextColor.DARK_GRAY),
                        Component.empty(),
                        Component.text("▶ Cliquez pour accepter ou refuser", NamedTextColor.YELLOW)),
                event -> new ConfirmMenu(
                        Component.text("Rejoindre " + facName, NamedTextColor.DARK_RED),
                        Component.text("Attention : accepter vous fera quitter votre faction actuelle."),
                        () -> {
                            // Accepter
                            InvitationManager im = BixbitePlugin.getInstance().getInvitationManager();
                            im.removeInvitation(player.getUniqueId(), invitation.factionId());

                            boolean joined = fm.setPlayerMembership(player.getUniqueId(), invitation.factionId(), Role.MEMBER);
                            if (joined) {
                                player.sendMessage(Component.text("Vous avez rejoint la faction ", NamedTextColor.GREEN)
                                        .append(Component.text(facName, targetFaction != null ? targetFaction.parseColor() : NamedTextColor.GREEN))
                                        .append(Component.text(" !", NamedTextColor.GREEN)));
                                BixbitePlugin.getInstance().onPlayerFactionChanged(player);
                                BixbitePlugin.getInstance().getJsonStorage().saveAsynchronously(fm.createSnapshot());
                            } else {
                                player.sendMessage(Component.text("Erreur : la faction n'existe plus.", NamedTextColor.RED));
                            }
                            new FactionMenu(player).open(player);
                        },
                        () -> {
                            // Refuser
                            BixbitePlugin.getInstance().getInvitationManager().removeInvitation(player.getUniqueId(), invitation.factionId());
                            player.sendMessage(Component.text("Invitation de " + facName + " refusée.", NamedTextColor.GRAY));
                            new InvitationsMenu(player, onBack).open(player);
                        }
                ).open(player)
        );
    }
}
