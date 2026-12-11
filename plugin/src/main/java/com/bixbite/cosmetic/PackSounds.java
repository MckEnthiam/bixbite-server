package com.bixbite.cosmetic;

import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

/** Sons du pack (synthétisés par website/tools/pack_visuals.py), avec un son vanilla pour les joueurs sans pack. */
public enum PackSounds {
    COIN("bixbite:coin", Sound.ENTITY_EXPERIENCE_ORB_PICKUP),
    FANFARE("bixbite:fanfare", Sound.EVENT_RAID_HORN),
    BOSS_ROAR("bixbite:boss_roar", Sound.ENTITY_WITHER_SPAWN),
    CLICK("bixbite:click", Sound.UI_BUTTON_CLICK),
    OPEN("bixbite:open", Sound.ITEM_BOOK_PAGE_TURN),
    DENY("bixbite:deny", Sound.BLOCK_NOTE_BLOCK_BASS),
    PING("bixbite:ping", Sound.BLOCK_NOTE_BLOCK_PLING),
    KILL("bixbite:kill", Sound.ENTITY_ARROW_HIT_PLAYER),
    DEATH("bixbite:death", Sound.ENTITY_ELDER_GUARDIAN_CURSE),
    GONG("bixbite:gong", Sound.BLOCK_BELL_USE),
    ALARM("bixbite:alarm", Sound.EVENT_RAID_HORN),
    PORTAL("bixbite:portal", Sound.BLOCK_END_PORTAL_FRAME_FILL),
    DICE("bixbite:dice", Sound.BLOCK_STONE_HIT),
    LUCKY("bixbite:lucky", Sound.ENTITY_PLAYER_LEVELUP);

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
