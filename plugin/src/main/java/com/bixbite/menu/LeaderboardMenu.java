package com.bixbite.menu;

import com.bixbite.BixbitePlugin;
import com.bixbite.economy.RewardCalculator;
import com.bixbite.model.Faction;
import com.bixbite.model.PlayerData;
import com.bixbite.ranking.RankingService;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

public final class LeaderboardMenu extends Menu {
    public enum Type { MAIN, FACTIONS, PLAYERS }
    public enum Mode { WEEKLY, TOTAL }

    private final Player player;
    private final Type type;
    private Mode mode;
    private int page;

    public LeaderboardMenu(Player player, Type type, Mode mode) {
        super(Component.text(type == Type.MAIN ? "Classements Bixbite" : (type == Type.FACTIONS ? "Classement des factions" : "Classement des joueurs"), NamedTextColor.DARK_RED), 6);
        this.player = player;
        this.type = type;
        this.mode = mode;
    }

    @Override
    protected void build() {
        for (int slot = 0; slot < size(); slot++) set(slot, Button.decoration(Items.filler()));
        if (type == Type.MAIN) { buildMain(); return; }
        if (type == Type.FACTIONS) buildFactionRanking(); else buildPlayerRanking();
    }

    private void buildMain() {
        set(20, new Button(Items.named(Material.WHITE_BANNER, Component.text("Classement des factions", NamedTextColor.GOLD)), event -> new LeaderboardMenu(player, Type.FACTIONS, Mode.WEEKLY).open(player)));
        set(22, new Button(Items.named(Material.PLAYER_HEAD, Component.text("Classement des joueurs", NamedTextColor.GOLD)), event -> new LeaderboardMenu(player, Type.PLAYERS, Mode.WEEKLY).open(player)));
        set(24, new Button(Items.named(Material.IRON_SWORD, Component.text("Ma faction", NamedTextColor.GOLD)), event -> myFaction()));
        set(31, new Button(Items.named(Material.BOOK, Component.text("Hall of fame", NamedTextColor.RED)), event -> new HallOfFameMenu(player).open(player)));
    }

    private void myFaction() {
        Faction faction = BixbitePlugin.getInstance().getFactionManager().getFactionOf(player.getUniqueId());
        if (faction != null) new MyFactionMenu(player, faction).open(player);
    }

    private void buildFactionRanking() {
        List<Faction> factions = BixbitePlugin.getInstance().getRankingService().factionRanking(mode == Mode.WEEKLY ? RankingService.Mode.WEEKLY : RankingService.Mode.TOTAL);
        int pageSize = Math.max(1, Math.min(45, BixbitePlugin.getInstance().getConfig().getInt("top.entries-per-page", 45)));
        renderPages(factions.size(), pageSize);
        int start = page * pageSize;
        Faction myFaction = BixbitePlugin.getInstance().getFactionManager().getFactionOf(player.getUniqueId());
        for (int index = start; index < Math.min(start + pageSize, factions.size()); index++) {
            Faction faction = factions.get(index);
            int rank = index + 1;
            List<Component> lore = List.of(
                    Component.text("Rang : " + rankLabel(rank), rankColor(rank)),
                    Component.text("Points : " + (mode == Mode.WEEKLY ? faction.weeklyPoints() : faction.totalPoints()), NamedTextColor.YELLOW),
                    Component.text("Membres : " + faction.memberCount(), NamedTextColor.GRAY),
                    Component.text("Gain estimé : " + RewardCalculator.reward(BixbitePlugin.getInstance(), rank, faction.weeklyPoints()) + " ⛃", NamedTextColor.RED),
                    Component.text("Trésor : " + faction.bixbiteBalance() + " ⛃", NamedTextColor.RED));
            ItemStack item = Items.named(faction.parseIcon(), Component.text(faction.displayName(), faction.parseColor()), lore);
            if (myFaction != null && myFaction.id().equals(faction.id())) glint(item);
            set(index - start, new Button(item, event -> {}));
        }
        setCommonNavigation(Type.FACTIONS);
    }

    private void buildPlayerRanking() {
        List<PlayerData> players = BixbitePlugin.getInstance().getRankingService().playerRanking(mode == Mode.WEEKLY ? RankingService.Mode.WEEKLY : RankingService.Mode.TOTAL);
        int limit = Math.max(0, BixbitePlugin.getInstance().getConfig().getInt("top.players-limit", 100));
        int size = Math.min(limit, players.size());
        int pageSize = Math.max(1, Math.min(45, BixbitePlugin.getInstance().getConfig().getInt("top.entries-per-page", 45)));
        renderPages(size, pageSize);
        int start = page * pageSize;
        for (int index = start; index < Math.min(start + pageSize, size); index++) {
            PlayerData data = players.get(index);
            OfflinePlayer offline = Bukkit.getOfflinePlayer(data.uuid());
            set(index - start, new Button(Items.playerHead(offline, Component.text((index + 1) + " - " + data.lastKnownName(), rankColor(index + 1)),
                    Component.text("Points semaine : " + data.weeklyPoints(), NamedTextColor.YELLOW),
                    Component.text("Points cumulés : " + data.totalPoints(), NamedTextColor.GOLD)), event -> {}));
        }
        int myRank = BixbitePlugin.getInstance().getRankingService().playerRank(player.getUniqueId(), mode == Mode.WEEKLY ? RankingService.Mode.WEEKLY : RankingService.Mode.TOTAL);
        PlayerData mine = BixbitePlugin.getInstance().getFactionManager().getPlayerData(player.getUniqueId());
        if (mine != null && (myRank == 0 || myRank > limit)) set(44, new Button(Items.named(Material.COMPASS, Component.text("Mon rang » #" + myRank, NamedTextColor.RED),
                Component.text("Points semaine : " + mine.weeklyPoints(), NamedTextColor.YELLOW)), event -> {}));
        setCommonNavigation(Type.PLAYERS);
    }

    private void renderPages(int size, int pageSize) {
        int pages = Math.max(1, (size + pageSize - 1) / pageSize);
        page = Math.max(0, Math.min(page, pages - 1));
        if (page > 0) set(45, navigation("Page précédente", -1));
        if (page < pages - 1) set(53, navigation("Page suivante", 1));
    }

    private Button navigation(String label, int delta) {
        return new Button(Items.named(Material.ARROW, Component.text(label, NamedTextColor.YELLOW)), event -> { page += delta; open(player); });
    }

    private void setCommonNavigation(Type navType) {
        set(46, new Button(Items.named(Material.CLOCK, Component.text(mode == Mode.WEEKLY ? "Passer en Cumulé" : "Passer en Semaine", NamedTextColor.AQUA)), event -> {
            mode = mode == Mode.WEEKLY ? Mode.TOTAL : Mode.WEEKLY; page = 0; open(player);
        }));
        set(48, new Button(Items.named(Material.EMERALD, Component.text("Actualiser", NamedTextColor.GREEN)), event -> {
            BixbitePlugin.getInstance().getRankingService().invalidate(); open(player);
        }));
        set(49, new Button(Items.named(Material.BARRIER, Component.text("Retour", NamedTextColor.RED)), event -> new LeaderboardMenu(player, Type.MAIN, Mode.WEEKLY).open(player)));
    }

    private void glint(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.addEnchant(org.bukkit.enchantments.Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            item.setItemMeta(meta);
        }
    }

    private static String rankLabel(int rank) { return rank == 1 ? "1er" : rank == 2 ? "2e" : rank == 3 ? "3e" : rank + "e"; }
    private static NamedTextColor rankColor(int rank) { return rank == 1 ? NamedTextColor.GOLD : rank == 2 ? NamedTextColor.GRAY : rank == 3 ? NamedTextColor.YELLOW : NamedTextColor.WHITE; }
}
