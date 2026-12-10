package com.bixbite.progression;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Faction;
import com.bixbite.model.Role;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Niveaux de faction : la faction dépense du Bixbite de son trésor pour monter de niveau.
 * Chaque niveau donne des chunks de territoire en plus et agrandit le coffre de faction.
 * Toutes les valeurs viennent de levels.* dans config.yml.
 */
public final class FactionLevels {

    /** Issue d'une tentative d'amélioration, avec le message pour le joueur. */
    public enum UpgradeResult {
        UPGRADED(true, "Votre faction monte de niveau !"),
        NO_FACTION(false, "Vous n'avez pas de faction."),
        NO_PERMISSION(false, "Seuls le Chef et les Officiers peuvent améliorer la faction."),
        MAX_LEVEL(false, "Votre faction a atteint le niveau maximal."),
        NOT_ENOUGH_BIXBITE(false, "Le trésor ne contient pas assez de Bixbite.");

        private final boolean success;
        private final String message;

        UpgradeResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }

        public boolean success() {
            return success;
        }

        public String message() {
            return message;
        }
    }

    private final BixbitePlugin plugin;

    public FactionLevels(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    /** levels.upgrade-costs[i] = coût pour passer du niveau i+1 au niveau i+2. */
    private List<Long> costs() {
        return plugin.getConfig().getLongList("levels.upgrade-costs");
    }

    public int maxLevel() {
        return costs().size() + 1;
    }

    /** Coût du prochain niveau, ou -1 si la faction est au niveau maximal. */
    public long nextCost(Faction faction) {
        List<Long> costs = costs();
        int index = faction.level() - 1;
        return index < costs.size() ? Math.max(0L, costs.get(index)) : -1L;
    }

    /** Chunks supplémentaires dus au niveau. */
    public int claimBonus(Faction faction) {
        return claimBonusAt(faction.level());
    }

    public int claimBonusAt(int level) {
        return Math.max(0, level - 1) * Math.max(0, plugin.getConfig().getInt("levels.claims-per-level", 3));
    }

    /** Rangées du coffre de faction (0 : pas de coffre). */
    public int chestRows(Faction faction) {
        return chestRowsAt(faction.level());
    }

    public int chestRowsAt(int level) {
        List<Integer> rows = plugin.getConfig().getIntegerList("levels.chest-rows");
        if (rows.isEmpty()) {
            return 0;
        }
        int value = rows.get(Math.min(level, rows.size()) - 1);
        return Math.max(0, Math.min(6, value));
    }

    public UpgradeResult upgrade(Player player) {
        Faction faction = plugin.getFactionManager().getFactionOf(player.getUniqueId());
        if (faction == null) {
            return UpgradeResult.NO_FACTION;
        }
        Role role = plugin.getFactionManager().getRoleOf(player.getUniqueId());
        if (role == null || !role.isAtLeast(Role.OFFICER)) {
            return UpgradeResult.NO_PERMISSION;
        }
        long cost = nextCost(faction);
        if (cost < 0) {
            return UpgradeResult.MAX_LEVEL;
        }
        if (faction.bixbiteBalance() < cost) {
            return UpgradeResult.NOT_ENOUGH_BIXBITE;
        }
        faction.addBixbite(-cost);
        faction.setLevel(faction.level() + 1);
        plugin.getSaveScheduler().markDirty();
        announce(faction, player);
        return UpgradeResult.UPGRADED;
    }

    private void announce(Faction faction, Player buyer) {
        Component message = Component.text(faction.displayName(), faction.parseColor())
                .append(Component.text(" passe au niveau " + faction.level() + " (amélioration par " + buyer.getName() + ").", NamedTextColor.GOLD));
        for (Player online : Bukkit.getOnlinePlayers()) {
            Faction other = plugin.getFactionManager().getFactionOf(online.getUniqueId());
            if (other != null && other.id().equals(faction.id())) {
                online.sendMessage(message);
                online.playSound(online.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.2f);
                plugin.getSidebarManager().update(online);
            }
        }
    }
}
