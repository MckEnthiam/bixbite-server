package com.bixbite.cosmetic;

import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

/** Sons du pack (synthétisés par website/tools/pack_visuals.py), avec un son vanilla pour les joueurs sans pack. */
public enum PackSounds {
    COIN("bixbite:coin", Sound.ENTITY_EXPERIENCE_ORB_PICKUP),
    FANFARE("bixbite:fanfare", Sound.EVENT_RAID_HORN);

    private final String key;
    private final Sound fallback;

    PackSounds(String key, Sound fallback) {
        this.key = key;
        this.fallback = fallback;
    }

    public void play(Player player, float volume, float pitch) {
        if (Glyphs.enabled(player)) {
            player.playSound(player.getLocation(), key, SoundCategory.MASTER, volume, pitch);
        } else {
            player.playSound(player.getLocation(), fallback, volume, pitch);
        }
    }
}
