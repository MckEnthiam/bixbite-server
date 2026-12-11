package com.bixbite.cosmetic;

import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

/** Sons du pack (synthétisés par website/tools/pack_visuals.py), avec un son vanilla pour les joueurs sans pack. */
public enum PackSounds {
    COIN("bixbite:coin", Sound.ENTITY_EXPERIENCE_ORB_PICKUP),
    FANFARE("bixbite:fanfare", Sound.EVENT_RAID_HORN),
    BOSS_ROAR("bixbite:boss_roar", Sound.ENTITY_WITHER_SPAWN);

    private final String key;
    private final Sound fallback;

    PackSounds(String key, Sound fallback) {
        this.key = key;
        this.fallback = fallback;
    }

    /** Son placé à un endroit précis (ex. le boss), entendu par ce joueur. */
    public void playAt(Player player, org.bukkit.Location location, float volume, float pitch) {
        if (Glyphs.enabled(player)) {
            player.playSound(location, key, SoundCategory.HOSTILE, volume, pitch);
        } else {
            player.playSound(location, fallback, SoundCategory.HOSTILE, volume, pitch);
        }
    }

    public void play(Player player, float volume, float pitch) {
        if (Glyphs.enabled(player)) {
            player.playSound(player.getLocation(), key, SoundCategory.MASTER, volume, pitch);
        } else {
            player.playSound(player.getLocation(), fallback, volume, pitch);
        }
    }
}
