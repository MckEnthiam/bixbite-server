package com.bixbite.lucky;

import org.bukkit.Material;
import org.bukkit.World;

import java.util.Random;

/**
 * Lobby du mini-jeu : plateau rond aux rayons arc-en-ciel autour d'un anneau d'or (sous le lucky block géant),
 * dessous en cône de béton coloré, lanternes, et six îlots de démonstration flottants (un par thème d'île).
 */
final class LuckyLobbyBuilder {

    static final int VERSION = 1;
    private static final int RADIUS = 14;
    private static final Material[] RAINBOW = {Material.RED_CONCRETE, Material.ORANGE_CONCRETE, Material.YELLOW_CONCRETE,
            Material.LIME_CONCRETE, Material.LIGHT_BLUE_CONCRETE, Material.PURPLE_CONCRETE};

    private final World world;
    private final Random random = new Random(7);

    LuckyLobbyBuilder(World world) {
        this.world = world;
    }

    void build() {
        int y = LuckyWorld.LOBBY_Y;
        for (int cx = -3; cx <= 2; cx++) {
            for (int cz = -3; cz <= 2; cz++) {
                world.getChunkAt(cx, cz).load(true);
            }
        }
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                double d = Math.hypot(x, z);
                if (d > RADIUS + 0.4) {
                    continue;
                }
                Material top;
                if (d < 2.5) {
                    top = Material.GOLD_BLOCK;
                } else if (d < 3.5) {
                    top = Material.GLOWSTONE;
                } else if (d > RADIUS - 0.8) {
                    top = Material.SMOOTH_QUARTZ;
                } else {
                    double angle = Math.atan2(z, x) + Math.PI;
                    top = RAINBOW[(int) (angle / (2 * Math.PI) * 12) % RAINBOW.length];
                }
                world.getBlockAt(x, y, z).setType(top, false);
                int depth = (int) ((RADIUS - d) * 0.9) + 1;
                for (int k = 1; k <= depth; k++) {
                    world.getBlockAt(x, y - k, z).setType(RAINBOW[(k / 2) % RAINBOW.length], false);
                }
            }
        }
        for (int i = 0; i < 12; i++) {
            double angle = 2 * Math.PI * i / 12;
            int x = (int) Math.round(Math.cos(angle) * (RADIUS - 1));
            int z = (int) Math.round(Math.sin(angle) * (RADIUS - 1));
            world.getBlockAt(x, y + 1, z).setType(Material.QUARTZ_PILLAR, false);
            world.getBlockAt(x, y + 2, z).setType(Material.SEA_LANTERN, false);
        }
        IslandTheme[] demo = {IslandTheme.PLAINES, IslandTheme.DESERT, IslandTheme.NEIGE, IslandTheme.NETHER,
                IslandTheme.END, IslandTheme.CERISIER};
        for (int i = 0; i < demo.length; i++) {
            double angle = 2 * Math.PI * i / demo.length + 0.4;
            int x = (int) Math.round(Math.cos(angle) * 26);
            int z = (int) Math.round(Math.sin(angle) * 26);
            int iy = y - 3 + random.nextInt(7);
            demo[i].island(world, x, iy, z, 4, random);
            demo[i].decorate(world, x, iy, z, random);
            world.getBlockAt(x + 2, iy + 1, z).setType(Material.SPONGE, false);
        }
    }
}
