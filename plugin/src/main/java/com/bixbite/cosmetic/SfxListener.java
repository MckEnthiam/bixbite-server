package com.bixbite.cosmetic;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

/** Effets sonores de combat : coup de grâce pour le tueur, glas pour la victime. */
public final class SfxListener implements Listener {

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        PackSounds.DEATH.play(victim, 0.7f, 1f);
        Player killer = victim.getKiller();
        if (killer != null && !killer.equals(victim)) {
            PackSounds.KILL.play(killer, 1f, 1f);
        }
    }
}
