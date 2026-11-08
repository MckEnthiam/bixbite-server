package com.bixbite.menu;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.WeekRecord;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public final class HallOfFameMenu extends Menu {
    private final Player player;
    private int page;

    public HallOfFameMenu(Player player) {
        super(Component.text("Hall of fame", NamedTextColor.DARK_RED), 6);
        this.player = player;
    }

    @Override
    protected void build() {
        for (int slot = 0; slot < size(); slot++) set(slot, Button.decoration(Items.filler()));
        List<WeekRecord> history = new ArrayList<>(BixbitePlugin.getInstance().getFactionManager().history());
        if (history.isEmpty()) {
            set(22, Button.decoration(Items.named(Material.BARRIER, Component.text("Historique vide", NamedTextColor.GRAY), Component.text("Aucune semaine n'a encore été clôturée.", NamedTextColor.GRAY))));
            return;
        }
        int pageSize = Math.max(1, Math.min(45, BixbitePlugin.getInstance().getConfig().getInt("top.entries-per-page", 45)));
        int totalPages = Math.max(1, (history.size() + pageSize - 1) / pageSize);
        page = Math.max(0, Math.min(page, totalPages - 1));
        int start = page * pageSize;
        for (int index = start; index < Math.min(start + pageSize, history.size()); index++) {
            WeekRecord record = history.get(index);
            WeekRecord.FactionPodiumEntry winner = record.topFactions().isEmpty() ? null : record.topFactions().get(0);
            String date = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
                    .format(Instant.ofEpochMilli(record.endedAtMillis()).atZone(ZoneId.systemDefault()));
            set(index - start, new Button(Items.named(Material.BOOK, Component.text("Semaine " + record.weekNumber(), NamedTextColor.GOLD),
                    Component.text("Date : " + date, NamedTextColor.GRAY),
                    Component.text("Gagnante : " + (winner != null ? winner.displayName() : "Aucune"), NamedTextColor.WHITE),
                    Component.text("Points : " + (winner != null ? winner.points() : 0), NamedTextColor.YELLOW),
                    Component.text("Gains : " + (winner != null ? winner.rewardBixbite() : 0) + " ⛃", NamedTextColor.RED)),
                    event -> new HallOfFameDetailMenu(player, record).open(player)));
        }
        if (page > 0) set(45, new Button(Items.named(Material.ARROW, Component.text("Page précédente", NamedTextColor.YELLOW)), event -> { page--; open(player); }));
        if (page < totalPages - 1) set(53, new Button(Items.named(Material.ARROW, Component.text("Page suivante", NamedTextColor.YELLOW)), event -> { page++; open(player); }));
        set(49, new Button(Items.named(Material.BARRIER, Component.text("Retour", NamedTextColor.RED)), event -> new LeaderboardMenu(player, LeaderboardMenu.Type.MAIN, LeaderboardMenu.Mode.WEEKLY).open(player)));
    }
}
