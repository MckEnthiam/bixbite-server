package com.bixbite.lobby;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Axis;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Orientable;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;

import java.util.Random;

/**
 * Construit l'île du lobby : plateau circulaire en deepslate et blackstone avec anneaux rouges, dessous en cône
 * rocheux, muret à lanternes, portail vers la survie au nord, stations au pourtour, hologrammes (armor stands).
 * Incrémenter VERSION reconstruit l'île au prochain démarrage.
 */
final class LobbyBuilder {

    static final int VERSION = 2; // 2 : reconstruction après un bloc cassé en créatif
    static final int FLOOR = 100;
    static final int RADIUS = 16;
    static final int PORTAL_Z = -11;
    static final String TAG = "bixbite_lobby";

    private final World world;
    private final Random random = new Random(42);

    LobbyBuilder(World world) {
        this.world = world;
    }

    void build() {
        for (int cx = -2; cx <= 1; cx++) {
            for (int cz = -2; cz <= 1; cz++) {
                world.getChunkAt(cx, cz).load(true);
            }
        }
        for (Entity entity : world.getEntities()) {
            if (entity.getScoreboardTags().contains(TAG)) {
                entity.remove();
            }
        }
        island();
        floor();
        rim();
        portal();
        for (LobbyStation station : LobbyStation.values()) {
            set(station.x(), FLOOR + 1, station.z(), station.block());
            hologram(station.x() + 0.5, FLOOR + 2.35, station.z() + 0.5, Component.text(station.label(), NamedTextColor.GOLD, TextDecoration.BOLD));
            hologram(station.x() + 0.5, FLOOR + 2.05, station.z() + 0.5, Component.text("Clic droit", NamedTextColor.GRAY));
        }
        hologram(0.5, FLOOR + 10.4, PORTAL_Z + 0.5, Component.text("MONDE SURVIE", NamedTextColor.RED, TextDecoration.BOLD));
        hologram(0.5, FLOOR + 10.1, PORTAL_Z + 0.5, Component.text("Traversez le portail", NamedTextColor.GRAY));
        hologram(0.5, FLOOR + 3.6, 0.5, Component.text("BIXBITE", NamedTextColor.DARK_RED, TextDecoration.BOLD));
    }

    /** Dessous de l'île : cône de roche sombre avec quelques veines de magma. */
    private void island() {
        for (int y = FLOOR - 1; y >= FLOOR - 16; y--) {
            double r = RADIUS + 0.5 - (FLOOR - y) * 1.05 - random.nextDouble() * 0.6;
            for (int x = -RADIUS - 1; x <= RADIUS + 1; x++) {
                for (int z = -RADIUS - 1; z <= RADIUS + 1; z++) {
                    if (Math.hypot(x, z) <= r) {
                        double roll = random.nextDouble();
                        set(x, y, z, roll < 0.04 ? Material.MAGMA_BLOCK : roll < 0.45 ? Material.DEEPSLATE
                                : roll < 0.75 ? Material.BLACKSTONE : Material.COBBLED_DEEPSLATE);
                    }
                }
            }
        }
    }

    private void floor() {
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                double r = Math.hypot(x, z);
                if (r > RADIUS + 0.5) {
                    continue;
                }
                Material m;
                if (x == 0 && z == 0) {
                    m = Material.CRYING_OBSIDIAN;
                } else if (r <= 1.5) {
                    m = Material.RED_NETHER_BRICKS;
                } else if (r <= 2.6) {
                    m = Material.POLISHED_BLACKSTONE;
                } else if (r > 6.5 && r <= 7.6) {
                    m = Material.RED_NETHER_BRICKS;
                } else if (r > 12.5 && r <= 13.5) {
                    m = Material.POLISHED_BLACKSTONE_BRICKS;
                } else if (Math.abs(x) <= 1 && z < -2 && z > PORTAL_Z) {
                    m = Material.POLISHED_BLACKSTONE_BRICKS;
                } else {
                    m = ((x + z) & 1) == 0 ? Material.DEEPSLATE_TILES : Material.POLISHED_DEEPSLATE;
                }
                set(x, FLOOR, z, m);
            }
        }
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 8 + i * Math.PI / 4;
            set((int) Math.round(Math.cos(a) * 10), FLOOR, (int) Math.round(Math.sin(a) * 10), Material.SHROOMLIGHT);
        }
    }

    /** Muret au bord, piliers à lanterne tous les 30 degrés. */
    private void rim() {
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                double r = Math.hypot(x, z);
                if (r > RADIUS - 0.5 && r <= RADIUS + 0.5) {
                    set(x, FLOOR + 1, z, Material.POLISHED_BLACKSTONE_WALL);
                }
            }
        }
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            int x = (int) Math.round(Math.cos(a) * RADIUS);
            int z = (int) Math.round(Math.sin(a) * RADIUS);
            set(x, FLOOR + 1, z, Material.POLISHED_BLACKSTONE_BRICKS);
            set(x, FLOOR + 2, z, Material.POLISHED_BLACKSTONE_BRICKS);
            set(x, FLOOR + 3, z, Material.LANTERN);
        }
    }

    /** Portail : cadre en briques de blackstone, coins en obsidienne pleureuse, intérieur en portail du Nether. */
    private void portal() {
        for (int x = -4; x <= 4; x++) {
            for (int y = FLOOR; y <= FLOOR + 8; y++) {
                boolean edge = Math.abs(x) == 4 || y == FLOOR || y == FLOOR + 8;
                boolean corner = Math.abs(x) == 4 && (y == FLOOR || y == FLOOR + 8);
                if (corner) {
                    set(x, y, PORTAL_Z, Material.CRYING_OBSIDIAN);
                } else if (edge) {
                    set(x, y, PORTAL_Z, y == FLOOR + 8 && x == 0 ? Material.GILDED_BLACKSTONE : Material.POLISHED_BLACKSTONE_BRICKS);
                } else {
                    Block block = world.getBlockAt(x, y, PORTAL_Z);
                    Orientable data = (Orientable) Material.NETHER_PORTAL.createBlockData();
                    data.setAxis(Axis.X);
                    block.setBlockData(data, false);
                }
            }
        }
        for (int side : new int[]{-6, 6}) {
            for (int y = FLOOR + 1; y <= FLOOR + 4; y++) {
                set(side, y, PORTAL_Z, Material.POLISHED_BLACKSTONE_BRICKS);
            }
            set(side, FLOOR + 5, PORTAL_Z, Material.LANTERN);
        }
    }

    private void set(int x, int y, int z, Material material) {
        world.getBlockAt(x, y, z).setType(material, false);
    }

    private void hologram(double x, double y, double z, Component text) {
        world.spawn(new Location(world, x, y, z), ArmorStand.class, stand -> {
            stand.setMarker(true);
            stand.setInvisible(true);
            stand.setGravity(false);
            stand.setInvulnerable(true);
            stand.setPersistent(true);
            stand.customName(text);
            stand.setCustomNameVisible(true);
            stand.addScoreboardTag(TAG);
        });
    }
}
