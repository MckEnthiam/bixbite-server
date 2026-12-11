package com.bixbite.teleport;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Faction;
import com.bixbite.model.Role;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.Locale;

/** /f sethome (chef et officiers, dans le territoire de la faction) et /f home (tous les membres). */
public final class FactionHome {

    private FactionHome() {
    }

    public static void set(Player player) {
        BixbitePlugin plugin = BixbitePlugin.getInstance();
        Faction faction = plugin.getFactionManager().getFactionOf(player.getUniqueId());
        if (faction == null || faction.isBaseFaction()) {
            player.sendMessage(Component.text("Les factions de base n'ont pas de home : créez votre faction.", NamedTextColor.RED));
            return;
        }
        Role role = plugin.getFactionManager().getRoleOf(player.getUniqueId());
        if (role == null || !role.isAtLeast(Role.OFFICER)) {
            player.sendMessage(Component.text("Seuls le Chef et les Officiers placent le home.", NamedTextColor.RED));
            return;
        }
        Faction owner = plugin.getClaimManager().ownerAt(player.getLocation());
        if (owner == null || !owner.id().equals(faction.id())) {
            player.sendMessage(Component.text("Le home doit être dans le territoire de votre faction (/f claim).", NamedTextColor.RED));
            return;
        }
        Location l = player.getLocation();
        faction.setHome(String.format(Locale.ROOT, "%s;%.2f;%.2f;%.2f;%.1f;%.1f",
                l.getWorld().getName(), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch()));
        plugin.getSaveScheduler().markDirty();
        player.sendMessage(Component.text("Home de faction placé ici.", NamedTextColor.GREEN));
    }

    public static void go(Player player) {
        BixbitePlugin plugin = BixbitePlugin.getInstance();
        Faction faction = plugin.getFactionManager().getFactionOf(player.getUniqueId());
        if (faction == null || parse(faction.home()) == null) {
            player.sendMessage(Component.text("Votre faction n'a pas de home (/f sethome).", NamedTextColor.RED));
            return;
        }
        String factionId = faction.id();
        plugin.getTeleportManager().warmup().start(player, () -> {
            Faction current = plugin.getFactionManager().getFaction(factionId);
            return current != null ? parse(current.home()) : null;
        }, "home de " + faction.displayName());
    }

    private static Location parse(String home) {
        if (home == null) {
            return null;
        }
        String[] p = home.split(";");
        World world = p.length == 6 ? Bukkit.getWorld(p[0]) : null;
        if (world == null) {
            return null;
        }
        try {
            return new Location(world, Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]),
                    Float.parseFloat(p[4]), Float.parseFloat(p[5]));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
