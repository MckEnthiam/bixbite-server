package com.bixbite.lobby;

import com.bixbite.BixbitePlugin;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitTask;

/** Vie du lobby : braises rouges qui montent du portail et étincelles autour du cadre. */
public final class LobbyAmbience {

    private static final Particle.DustOptions EMBER = new Particle.DustOptions(Color.fromRGB(0xE0203A), 1.1f);

    private final BixbitePlugin plugin;
    private final LobbyWorld lobby;
    private BukkitTask task;
    private long tick;

    public LobbyAmbience(BixbitePlugin plugin, LobbyWorld lobby) {
        this.plugin = plugin;
        this.lobby = lobby;
    }

    public void start() {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 4L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void tick() {
        World world = lobby.world();
        if (world == null || world.getPlayers().isEmpty()) {
            return;
        }
        tick++;
        double z = LobbyBuilder.PORTAL_Z + 0.5;
        world.spawnParticle(Particle.DUST, 0.5, LobbyBuilder.FLOOR + 1, z, 6, 2.6, 0.1, 0.3, 0, EMBER);
        world.spawnParticle(Particle.REVERSE_PORTAL, 0.5, LobbyBuilder.FLOOR + 4.5, z, 8, 2.2, 2.8, 0.2, 0.02);
        double a = tick * 0.15;
        for (int side = -1; side <= 1; side += 2) {
            world.spawnParticle(Particle.END_ROD, 0.5 + side * 4.6, LobbyBuilder.FLOOR + 1 + (tick % 40) * 0.2, z,
                    1, 0, 0, 0, 0);
        }
        world.spawnParticle(Particle.ENCHANT, 0.5 + Math.cos(a) * 3, LobbyBuilder.FLOOR + 1.5, 0.5 + Math.sin(a) * 3, 3, 0.1, 0.1, 0.1, 0.5);
    }
}
