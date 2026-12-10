package com.bixbite.command;

import com.bixbite.BixbitePlugin;
import com.bixbite.zone.CaptureZone;
import com.bixbite.zone.ZoneManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

/** /zones : liste des zones à capturer, avec position et faction qui les tient. */
public final class ZonesCommand implements CommandExecutor {

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        ZoneManager zones = BixbitePlugin.getInstance().getZoneManager();
        if (zones.all().isEmpty()) {
            sender.sendMessage(Component.text("Aucune zone à capturer pour le moment.", NamedTextColor.GRAY));
            return true;
        }
        sender.sendMessage(Component.text("Zones à capturer", NamedTextColor.DARK_RED));
        for (CaptureZone zone : zones.all()) {
            sender.sendMessage(Component.text("- " + zone.name(), NamedTextColor.LIGHT_PURPLE)
                    .append(Component.text(" (" + zone.world() + " x " + zone.centerX() + ", z " + zone.centerZ()
                            + ", rayon " + zone.radius() + ") : ", NamedTextColor.GRAY))
                    .append(zones.factionName(zone.ownerFactionId())));
        }
        sender.sendMessage(Component.text("Restez seuls dans une zone pour la capturer, puis tenez-la pour gagner des points.", NamedTextColor.GRAY));
        return true;
    }
}
