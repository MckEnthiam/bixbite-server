package com.bixbite.menu;

import com.bixbite.model.WeekRecord;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public final class HallOfFameDetailMenu extends Menu {
    private final Player player;
    private final WeekRecord record;

    public HallOfFameDetailMenu(Player player, WeekRecord record) {
        super(Component.text("Semaine " + record.weekNumber(), NamedTextColor.DARK_RED), 6);
        this.player = player;
        this.record = record;
    }

    @Override
    protected void build() {
        for (int slot = 0; slot < size(); slot++) set(slot, Button.decoration(Items.filler()));
        int factionCount = 0;
        for (WeekRecord.FactionPodiumEntry entry : record.topFactions()) {
            if (factionCount >= 45) break;
            set(factionCount++, new Button(Items.named(Material.WHITE_BANNER, Component.text(entry.rank() + " - " + entry.displayName(), NamedTextColor.WHITE),
                    Component.text("Points : " + entry.points(), NamedTextColor.YELLOW),
                    Component.text("Gain : " + entry.rewardBixbite() + " ⛃", NamedTextColor.RED)), event -> {}));
        }
        set(49, new Button(Items.named(Material.BARRIER, Component.text("Retour", NamedTextColor.RED)), event -> new HallOfFameMenu(player).open(player)));
        java.util.List<Component> playerLore = new java.util.ArrayList<>();
        for (WeekRecord.PlayerPodiumEntry entry : record.topPlayers()) {
            playerLore.add(Component.text(entry.playerName() + " - " + entry.points(), NamedTextColor.YELLOW));
        }
        set(51, Button.decoration(Items.named(Material.PLAYER_HEAD, Component.text("Top 10 joueurs", NamedTextColor.GOLD), playerLore)));
    }
}
