package com.bixbite.teleport;

import com.bixbite.BixbitePlugin;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;

/**
 * Animation de téléportation, visible par tous (particules vanilla, sans pack) :
 * tourbillon qui s'enroule autour du joueur pendant le délai, puis rayon de lumière façon balise
 * à l'endroit quitté, et éclat à l'arrivée.
 */
public final class TeleportEffects {

    private static final Particle.DustTransition SWIRL = new Particle.DustTransition(Color.fromRGB(0xD81E3A), Color.fromRGB(0xFFE0E6), 1.2f);
    private static final Particle.DustOptions CORE = new Particle.DustOptions(Color.fromRGB(0xFF3050), 2.2f);
    private static final int BEAM_TICKS = 30;
    private static final double BEAM_HEIGHT = 40;

    private TeleportEffects() {
    }

    /**
     * Une image du tourbillon. progress : 0 au début du délai, 1 au moment de partir.
     * Trois brins qui tournent de plus en plus vite et se resserrent en montant.
     */
    static void swirl(Player player, int tick, double progress) {
        Location at = player.getLocation();
        World world = at.getWorld();
        double radius = 1.3 - 0.6 * progress;
        double speed = 0.25 + 0.5 * progress;
        for (int strand = 0; strand < 3; strand++) {
            for (int step = 0; step < 6; step++) {
                double height = step * 0.38;
                double angle = tick * speed + strand * (Math.PI * 2 / 3) + height * 1.6;
                double r = radius * (1 - height * 0.12);
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, at.getX() + Math.cos(angle) * r, at.getY() + 0.1 + height,
                        at.getZ() + Math.sin(angle) * r, 1, 0, 0, 0, 0, SWIRL);
            }
        }
        world.spawnParticle(Particle.PORTAL, at.getX(), at.getY() + 1, at.getZ(), (int) (4 + 12 * progress), 0.4, 0.6, 0.4, 0.6);
        if (tick % 4 == 0) {
            world.spawnParticle(Particle.ENCHANT, at.getX(), at.getY() + 2.2, at.getZ(), 6, 0.5, 0.2, 0.5, 1.0);
        }
    }

    /** Rayon de lumière à l'endroit quitté pendant 1,5 s (forcé : visible de loin). */
    public static void beam(Location from) {
        Location base = from.clone();
        World world = base.getWorld();
        world.playSound(base, Sound.BLOCK_BEACON_ACTIVATE, 1.2f, 1.4f);
        world.playSound(base, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1f, 1f);
        for (int i = 0; i < 24; i++) {
            double a = Math.PI * 2 * i / 24;
            world.spawnParticle(Particle.END_ROD, base.getX(), base.getY() + 0.2, base.getZ(), 0,
                    Math.cos(a), 0.05, Math.sin(a), 0.25, null, true);
        }
        int[] age = {0};
        Bukkit.getScheduler().runTaskTimer(BixbitePlugin.getInstance(), task -> {
            double fade = 1 - (double) age[0] / BEAM_TICKS;
            double height = BEAM_HEIGHT * Math.min(1, age[0] / 4.0);
            for (double y = 0; y < height; y += 0.6) {
                if (Math.random() < fade) {
                    world.spawnParticle(Particle.END_ROD, base.getX(), base.getY() + y, base.getZ(), 1, 0.03, 0.1, 0.03, 0, null, true);
                }
                if (y % 1.8 < 0.6) {
                    world.spawnParticle(Particle.DUST, base.getX(), base.getY() + y, base.getZ(), 1, 0.08, 0.2, 0.08, 0, CORE, true);
                }
            }
            if (++age[0] >= BEAM_TICKS) {
                task.cancel();
            }
        }, 0L, 2L);
    }

    /** Éclat à l'arrivée. */
    public static void arrive(Player player) {
        Location at = player.getLocation();
        World world = at.getWorld();
        world.spawnParticle(Particle.REVERSE_PORTAL, at.getX(), at.getY() + 1, at.getZ(), 60, 0.3, 0.8, 0.3, 0.08);
        world.spawnParticle(Particle.END_ROD, at.getX(), at.getY() + 1, at.getZ(), 20, 0.1, 0.4, 0.1, 0.12);
        world.playSound(at, Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1f);
        world.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.8f);
    }
}
