package com.bixbite.lucky;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Ce que voit un tirage : le joueur, son adversaire (peut être absent), le lieu du bloc ouvert, le duel. */
record LuckyContext(Plugin plugin, Player player, Player opponent, Location at, LuckyMatch match) {
}
