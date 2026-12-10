package com.bixbite.territory;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Faction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;

import java.util.Objects;

/** Prévient le joueur (actionbar) quand il change de territoire. Ne travaille qu'au passage d'un chunk à l'autre. */
public final class TerritoryMoveListener implements Listener {

    private final BixbitePlugin plugin;

    public TerritoryMoveListener(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if ((from.getBlockX() >> 4) == (to.getBlockX() >> 4)
                && (from.getBlockZ() >> 4) == (to.getBlockZ() >> 4)
                && from.getWorld() == to.getWorld()) {
            return;
        }
        if (!plugin.getConfig().getBoolean("territory.notify-on-enter", true)) {
            return;
        }
        ClaimManager claims = plugin.getClaimManager();
        Faction before = claims.ownerAt(from);
        Faction after = claims.ownerAt(to);
        String beforeId = before != null ? before.id() : null;
        String afterId = after != null ? after.id() : null;
        if (Objects.equals(beforeId, afterId)) {
            return;
        }

        Player player = event.getPlayer();
        if (after == null) {
            player.sendActionBar(Component.text("Zone libre", NamedTextColor.GRAY));
        } else {
            player.sendActionBar(Component.text("Territoire de ", NamedTextColor.GRAY)
                    .append(Component.text(after.displayName(), after.parseColor())));
        }
        plugin.getSidebarManager().update(player);
    }
}
