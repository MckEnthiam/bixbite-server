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
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Menu listant les membres d'une faction avec pagination. */
public final class MembersMenu extends PaginatedMenu<FactionMember> {

    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRENCH);

    public MembersMenu(Player player, Faction faction, Runnable onBack) {
        super(
                Component.text("Membres : " + faction.displayName(), faction.parseColor()),
                player,
                new ArrayList<>(faction.members().values()),
                member -> createMemberButton(player, faction, member, () -> new MembersMenu(player, faction, onBack).open(player)),
                p -> onBack.run()
        );
    }

    private static Button createMemberButton(Player viewer, Faction faction, FactionMember member, Runnable refresh) {
        OfflinePlayer op = Bukkit.getOfflinePlayer(member.playerId());
        String name = op.getName() != null ? op.getName() : member.playerId().toString();
        String joined = DATE_FORMAT.format(new Date(member.joinedAtMillis()));

        NamedTextColor roleColor = switch (member.role()) {
            case LEADER -> NamedTextColor.GOLD;
            case OFFICER -> NamedTextColor.AQUA;
            case MEMBER -> NamedTextColor.GRAY;
        };

        FactionManager fm = BixbitePlugin.getInstance().getFactionManager();
        Role viewerRole = fm.getRoleOf(viewer.getUniqueId());

        boolean canInteract = (viewerRole == Role.LEADER || viewerRole == Role.OFFICER)
                && !viewer.getUniqueId().equals(member.playerId());

        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("Rôle : " + member.role().title(), roleColor));
        lore.add(Component.text("Rejoint le : " + joined, NamedTextColor.DARK_GRAY));
        if (canInteract) {
            lore.add(Component.empty());
            lore.add(Component.text("▶ Cliquez pour gérer ce membre", NamedTextColor.YELLOW));
        }

        return new Button(
                Items.playerHead(op, Component.text(name, NamedTextColor.WHITE), lore.toArray(new Component[0])),
                event -> {
                    if (canInteract) {
                        new MemberActionMenu(viewer, member, refresh).open(viewer);
                    }
                }
        );
    }
}
