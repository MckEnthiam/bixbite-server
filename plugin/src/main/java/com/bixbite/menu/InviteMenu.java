package com.bixbite.menu;

import com.bixbite.BixbitePlugin;
import com.bixbite.manager.FactionManager;
import com.bixbite.manager.InvitationManager;
import com.bixbite.model.Faction;
import com.bixbite.model.Role;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** Menu listant les joueurs connectés pouvant être invités dans la faction. */
public final class InviteMenu extends PaginatedMenu<Player> {

    public InviteMenu(Player inviter, Faction faction, Runnable onBack) {
        super(
                Component.text("Inviter un joueur", NamedTextColor.DARK_RED),
                inviter,
                getInvitablePlayers(faction),
                target -> createInviteButton(inviter, faction, target, onBack),
                p -> onBack.run()
        );
    }

    private static List<Player> getInvitablePlayers(Faction faction) {
        List<Player> list = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!faction.members().containsKey(p.getUniqueId())) {
                list.add(p);
            }
        }
        return list;
    }

    private static Button createInviteButton(Player inviter, Faction faction, Player target, Runnable onBack) {
        return new Button(
                Items.playerHead(target,
                        Component.text(target.getName(), NamedTextColor.WHITE),
                        Component.empty(),
                        Component.text("▶ Cliquez pour envoyer une invitation", NamedTextColor.YELLOW)),
                event -> {
                    FactionManager fm = BixbitePlugin.getInstance().getFactionManager();
                    Role role = fm.getRoleOf(inviter.getUniqueId());
                    if (role == null || !role.isAtLeast(Role.OFFICER)) {
                        inviter.sendMessage(Component.text("Action interdite : vous devez être Officier ou Chef pour inviter.", NamedTextColor.RED));
                        inviter.closeInventory();
                        return;
                    }

                    InvitationManager im = BixbitePlugin.getInstance().getInvitationManager();
                    im.sendInvitation(faction.id(), target.getUniqueId(), inviter.getUniqueId());

                    inviter.sendMessage(Component.text("Invitation envoyée à ", NamedTextColor.GREEN)
                            .append(Component.text(target.getName(), NamedTextColor.WHITE))
                            .append(Component.text(" pour rejoindre ", NamedTextColor.GREEN))
                            .append(Component.text(faction.displayName(), faction.parseColor()))
                            .append(Component.text(" (valable 5 minutes).", NamedTextColor.GRAY)));

                    // Notification chat cliquable pour la cible
                    Component inviteMsg = Component.empty()
                            .append(Component.text("--- Invitation de Faction ---", NamedTextColor.DARK_RED))
                            .append(Component.newline())
                            .append(Component.text(inviter.getName(), NamedTextColor.WHITE))
                            .append(Component.text(" vous invite à rejoindre ", NamedTextColor.GRAY))
                            .append(Component.text(faction.displayName(), faction.parseColor()))
                            .append(Component.text(" !", NamedTextColor.GRAY))
                            .append(Component.newline())
                            .append(Component.text("[CLIQUEZ ICI POUR VOIR DANS /f]", NamedTextColor.GOLD)
                                    .clickEvent(ClickEvent.runCommand("/f"))
                                    .hoverEvent(HoverEvent.showText(Component.text("Ouvrir le menu des factions", NamedTextColor.YELLOW))))
                            .append(Component.newline())
                            .append(Component.text("(Valable 5 minutes)", NamedTextColor.DARK_GRAY));
                    target.sendMessage(inviteMsg);

                    inviter.closeInventory();
                }
        );
    }
}
