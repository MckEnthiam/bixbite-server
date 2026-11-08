package com.bixbite.menu;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Faction;
import com.bixbite.model.FactionMember;
import com.bixbite.model.PlayerData;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public final class MyFactionMenu extends Menu {
    private final Player player;
    private final Faction faction;

    public MyFactionMenu(Player player, Faction faction) {
        super(Component.text("Ma faction", NamedTextColor.DARK_RED), 6);
        this.player = player;
        this.faction = faction;
    }

    @Override
    protected void build() {
        for (int slot = 0; slot < size(); slot++) set(slot, Button.decoration(Items.filler()));
        List<FactionMember> members = new ArrayList<>(faction.members().values());
        members.sort(Comparator.comparingLong(FactionMember::weeklyContribution).reversed().thenComparing(FactionMember::joinedAtMillis));
        long activeMinimum = BixbitePlugin.getInstance().getWeekManager().getActiveMinPoints();
        int pageSize = Math.max(1, Math.min(45, BixbitePlugin.getInstance().getConfig().getInt("top.entries-per-page", 45)));
        for (int i = 0; i < Math.min(pageSize, members.size()); i++) {
            FactionMember member = members.get(i);
            PlayerData data = BixbitePlugin.getInstance().getFactionManager().getPlayerData(member.playerId());
            String name = data != null ? data.lastKnownName() : member.playerId().toString().substring(0, 8);
            boolean active = member.weeklyContribution() >= activeMinimum;
            set(i, new Button(Items.playerHead(Bukkit.getOfflinePlayer(member.playerId()), Component.text(name, NamedTextColor.WHITE),
                    Component.text("Rôle : " + member.role().title(), NamedTextColor.GOLD),
                    Component.text("Contribution : " + member.weeklyContribution(), NamedTextColor.YELLOW),
                    Component.text(active ? "Actif" : "Inactif", active ? NamedTextColor.GREEN : NamedTextColor.GRAY)), event -> {}));
        }
        set(49, new Button(Items.named(Material.BARRIER, Component.text("Retour", NamedTextColor.RED)), event -> new LeaderboardMenu(player, LeaderboardMenu.Type.MAIN, LeaderboardMenu.Mode.WEEKLY).open(player)));
        set(48, new Button(Items.named(Material.EMERALD, Component.text("Actualiser", NamedTextColor.GREEN)), event -> open(player)));
    }
}
