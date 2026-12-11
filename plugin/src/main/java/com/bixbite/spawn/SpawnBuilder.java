package com.bixbite.spawn;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Hangable;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;

/**
 * Kiosque du spawn survie (inspiré de la référence fournie) : esplanade d'herbe, socle en quartz à quatre escaliers,
 * piliers d'angle en briques de quartz, colonnes d'andésite à lanternes, ceinture d'arches, dôme en gradins de
 * quartz couronné d'azalées fleuries, plancher en bois et socle du dé géant au centre. Centre (cx, g, cz), g = sol.
 */
final class SpawnBuilder {

    static final int VERSION = 1;
    static final String TAG = "bixbite_spawn";
    private static final int CLEAR = 18;

    private final World world;
    private final int cx;
    private final int g;
    private final int cz;

    SpawnBuilder(World world, int cx, int g, int cz) {
        this.world = world;
        this.cx = cx;
        this.g = g;
        this.cz = cz;
    }

    World world() {
        return world;
    }

    int centerX() {
        return cx;
    }

    int centerZ() {
        return cz;
    }

    /** Point d'arrivée : devant le kiosque, face à lui (le kiosque est au nord). */
    Location arrival() {
        return new Location(world, cx + 0.5, g + 1, cz + 11.5, 180f, 0f);
    }

    /** Centre du dé géant. */
    Location diceCenter() {
        return new Location(world, cx + 0.5, g + 5.0, cz + 0.5);
    }

    Block pedestal() {
        return world.getBlockAt(cx, g + 2, cz);
    }

    void build() {
        for (int x = (cx - CLEAR) >> 4; x <= (cx + CLEAR) >> 4; x++) {
            for (int z = (cz - CLEAR) >> 4; z <= (cz + CLEAR) >> 4; z++) {
                world.getChunkAt(x, z).load(true);
            }
        }
        for (Entity entity : world.getNearbyEntities(new Location(world, cx, g + 8, cz), 30, 30, 30)) {
            if (entity.getScoreboardTags().contains(TAG)) {
                entity.remove();
            }
        }
        ground();
        base();
        pillars();
        arches();
        dome();
        hologram(0.5, g + 8.2, 0.5, Component.text("Lancez le dé", NamedTextColor.RED, TextDecoration.BOLD));
        hologram(0.5, g + 7.9, 0.5, Component.text("Clic droit : téléportation aléatoire", NamedTextColor.GRAY));
        hologram(0.5, g + 3.4, 10.5, Component.text("BIXBITE", NamedTextColor.DARK_RED, TextDecoration.BOLD));
        hologram(0.5, g + 3.1, 10.5, Component.text("Spawn du monde survie", NamedTextColor.GRAY));
    }

    /** Esplanade d'herbe aplanie au niveau g, dégagée au-dessus. */
    private void ground() {
        for (int x = -CLEAR; x <= CLEAR; x++) {
            for (int z = -CLEAR; z <= CLEAR; z++) {
                for (int y = g - 4; y <= g + 30; y++) {
                    Material m = y < g - 1 ? Material.DIRT : y < g ? Material.DIRT : y == g ? Material.GRASS_BLOCK : Material.AIR;
                    if (y < g - 1 && !world.getBlockAt(cx + x, y, cz + z).getType().isAir()
                            && !world.getBlockAt(cx + x, y, cz + z).isLiquid()) {
                        continue; // garde le sous-sol naturel
                    }
                    set(x, y, z, m);
                }
            }
        }
        // allée vers le kiosque
        for (int z = 8; z <= 14; z++) {
            for (int x = -1; x <= 1; x++) {
                set(x, g, z, Material.SMOOTH_QUARTZ);
            }
        }
    }

    private void base() {
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                set(x, g + 1, z, Material.SMOOTH_QUARTZ);
            }
        }
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                set(x, g + 1, z, Material.STRIPPED_BIRCH_WOOD);
            }
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                set(x, g + 1, z, Material.MOSS_BLOCK);
            }
        }
        set(0, g + 2, 0, Material.CHISELED_QUARTZ_BLOCK); // socle du dé
        // escaliers sur les quatre côtés
        for (int k = -1; k <= 1; k++) {
            stairs(k, g + 1, 8, BlockFace.NORTH, false);
            stairs(k, g + 1, -8, BlockFace.SOUTH, false);
            stairs(8, g + 1, k, BlockFace.WEST, false);
            stairs(-8, g + 1, k, BlockFace.EAST, false);
        }
        // haie d'azalées fleuries autour du socle, sauf devant les escaliers
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 8; z++) {
                boolean edge = Math.max(Math.abs(x), Math.abs(z)) == 8;
                boolean stairs = Math.min(Math.abs(x), Math.abs(z)) <= 1;
                if (edge && !stairs) {
                    leaves(x, g + 1, z);
                }
            }
        }
    }

    private void pillars() {
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                for (int dx = 0; dx <= 1; dx++) {
                    for (int dz = 0; dz <= 1; dz++) {
                        int x = sx * (5 + dx);
                        int z = sz * (5 + dz);
                        for (int y = g + 2; y <= g + 8; y++) {
                            set(x, y, z, y == g + 2 || y == g + 8 ? Material.CHISELED_QUARTZ_BLOCK : Material.QUARTZ_BRICKS);
                        }
                    }
                }
                // colonnes d'andésite de part et d'autre
                column(sx * 6, sz * 3);
                column(sx * 3, sz * 6);
            }
        }
    }

    private void column(int x, int z) {
        for (int y = g + 2; y <= g + 8; y++) {
            set(x, y, z, y == g + 2 ? Material.QUARTZ_BRICKS : Material.POLISHED_ANDESITE);
        }
        BlockData lantern = Material.LANTERN.createBlockData();
        if (lantern instanceof Hangable hangable) {
            hangable.setHanging(true);
        }
        int ix = x - Integer.signum(x) * (Math.abs(x) == 6 ? 1 : 0);
        int iz = z - Integer.signum(z) * (Math.abs(z) == 6 ? 1 : 0);
        world.getBlockAt(cx + ix, g + 8, cz + iz).setBlockData(lantern, false);
    }

    /** Plafond (ceinture en briques au bord) au-dessus des colonnes, arches suggérées par des marches renversées. */
    private void arches() {
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                set(x, g + 9, z, Math.max(Math.abs(x), Math.abs(z)) == 6 ? Material.QUARTZ_BRICKS : Material.SMOOTH_QUARTZ);
            }
        }
        for (int k : new int[]{-2, 2, -4, 4}) {
            // marche renversée, partie haute tournée vers la colonne voisine
            BlockFace inward = k > 0 ? BlockFace.EAST : BlockFace.WEST;
            BlockFace inwardZ = k > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
            stairs(k, g + 8, 6, inward, true);
            stairs(k, g + 8, -6, inward, true);
            stairs(6, g + 8, k, inwardZ, true);
            stairs(-6, g + 8, k, inwardZ, true);
        }
    }

    /** Dôme en gradins : chaque étage rentre d'un bloc, bord en marches, sommet d'azalées. */
    private void dome() {
        for (int level = 0; level <= 5; level++) {
            int h = 7 - level;
            int y = g + 10 + level;
            for (int x = -h; x <= h; x++) {
                for (int z = -h; z <= h; z++) {
                    int ax = Math.abs(x);
                    int az = Math.abs(z);
                    if (ax == h && az == h) {
                        set(x, y, z, Material.SMOOTH_QUARTZ);
                    } else if (ax == h) {
                        stairs(x, y, z, x > 0 ? BlockFace.WEST : BlockFace.EAST, false);
                    } else if (az == h) {
                        stairs(x, y, z, z > 0 ? BlockFace.NORTH : BlockFace.SOUTH, false);
                    } else {
                        set(x, y, z, Material.SMOOTH_QUARTZ);
                    }
                }
            }
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                leaves(x, g + 16, z);
            }
        }
        leaves(0, g + 17, 0);
        // traîne d'azalées qui descend sur la façade, comme sur la référence
        for (int level = 0; level <= 5; level++) {
            leaves(0, g + 11 + level, 7 - level);
        }
    }

    // ------------------------------------------------------------------ outils

    private void stairs(int x, int y, int z, BlockFace facing, boolean upsideDown) {
        Stairs data = (Stairs) Material.SMOOTH_QUARTZ_STAIRS.createBlockData();
        data.setFacing(facing);
        if (upsideDown) {
            data.setHalf(org.bukkit.block.data.Bisected.Half.TOP);
        }
        world.getBlockAt(cx + x, y, cz + z).setBlockData(data, false);
    }

    private void leaves(int x, int y, int z) {
        BlockData data = Material.FLOWERING_AZALEA_LEAVES.createBlockData();
        if (data instanceof Leaves leaves) {
            leaves.setPersistent(true);
        }
        world.getBlockAt(cx + x, y, cz + z).setBlockData(data, false);
    }

    private void set(int x, int y, int z, Material material) {
        Block block = world.getBlockAt(cx + x, y, cz + z);
        if (block.getType() != material) {
            block.setType(material, false);
        }
    }

    private void hologram(double x, double y, double z, Component text) {
        world.spawn(new Location(world, cx + x, y, cz + z), ArmorStand.class, stand -> {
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
