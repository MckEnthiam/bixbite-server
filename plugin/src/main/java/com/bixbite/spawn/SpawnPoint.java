package com.bixbite.spawn;

import com.bixbite.BixbitePlugin;
import com.bixbite.lobby.SurvivalGate;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.persistence.PersistentDataType;

/**
 * Spawn du monde survie : kiosque construit par le plugin au point d'apparition du monde (une fois, puis à chaque
 * nouvelle SpawnBuilder.VERSION, au même endroit), avec le dé géant de téléportation aléatoire. Le point
 * d'apparition du monde devient l'arrivée devant le kiosque (/spawn, première entrée en survie, mort sans lit).
 */
public final class SpawnPoint {

    private final BixbitePlugin plugin;
    private SpawnBuilder builder;
    private SpawnDice dice;

    public SpawnPoint(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        World world = SurvivalGate.survivalWorld();
        if (world == null) {
            return;
        }
        NamespacedKey versionKey = new NamespacedKey(plugin, "spawn_version");
        NamespacedKey centerKey = new NamespacedKey(plugin, "spawn_island"); // centre de l'île flottante (version 2)
        int[] center = world.getPersistentDataContainer().get(centerKey, PersistentDataType.INTEGER_ARRAY);
        if (center == null || center.length != 3) {
            Location spawn = world.getSpawnLocation();
            int ground = Math.max(world.getSeaLevel(), world.getHighestBlockYAt(spawn.getBlockX(), spawn.getBlockZ(), HeightMap.MOTION_BLOCKING_NO_LEAVES));
            int height = plugin.getConfig().getInt("spawn.island-height", 70);
            int g = Math.min(world.getMaxHeight() - 40, Math.max(ground + height, world.getSeaLevel() + height));
            center = new int[]{spawn.getBlockX(), g, spawn.getBlockZ() - 11};
            world.getPersistentDataContainer().set(centerKey, PersistentDataType.INTEGER_ARRAY, center);
        }
        builder = new SpawnBuilder(world, center[0], center[1], center[2]);
        Integer built = world.getPersistentDataContainer().get(versionKey, PersistentDataType.INTEGER);
        if (built == null || built < SpawnBuilder.VERSION) {
            rebuild();
            world.getPersistentDataContainer().set(versionKey, PersistentDataType.INTEGER, SpawnBuilder.VERSION);
            plugin.getLogger().info("Spawn survie construit (version " + SpawnBuilder.VERSION + ") en "
                    + center[0] + " " + center[1] + " " + center[2] + ".");
        }
        dice = new SpawnDice(plugin, builder);
        dice.start();
        org.bukkit.Bukkit.getPluginManager().registerEvents(new SpawnProtection(plugin, this), plugin);
        org.bukkit.Bukkit.getPluginManager().registerEvents(new SpawnFall(this), plugin);
    }

    public void rebuild() {
        if (builder == null) {
            return;
        }
        builder.build();
        Location arrival = builder.arrival();
        arrival.getWorld().setSpawnLocation(arrival);
    }

    public void stop() {
        if (dice != null) {
            dice.stop();
        }
    }

    /** Vrai si ce lieu est dans la zone protégée du spawn (carré de spawn.protection-radius autour du kiosque). */
    public boolean isProtected(org.bukkit.Location location) {
        if (builder == null || location.getWorld() == null || !location.getWorld().equals(builder.world())) {
            return false;
        }
        int r = radius();
        return Math.abs(location.getBlockX() - builder.centerX()) <= r && Math.abs(location.getBlockZ() - builder.centerZ()) <= r;
    }

    /** Vrai si ce chunk touche la zone protégée (revendication interdite). */
    public boolean touchesChunk(String world, int chunkX, int chunkZ) {
        if (builder == null || !builder.world().getName().equals(world)) {
            return false;
        }
        int r = radius();
        int minX = chunkX << 4;
        int minZ = chunkZ << 4;
        return minX <= builder.centerX() + r && minX + 15 >= builder.centerX() - r
                && minZ <= builder.centerZ() + r && minZ + 15 >= builder.centerZ() - r;
    }

    private int radius() {
        return Math.max(8, plugin.getConfig().getInt("spawn.protection-radius", 24));
    }

    /** Vrai si ce lieu est sous l'île ou autour (colonne de 40 blocs), plus bas que son dessus. */
    boolean belowIsland(Location location) {
        return builder != null && location.getWorld() != null && location.getWorld().equals(builder.world())
                && Math.abs(location.getBlockX() - builder.centerX()) <= 40 && Math.abs(location.getBlockZ() - builder.centerZ()) <= 40
                && location.getY() < builder.arrival().getY() - 3;
    }

    /** Arrivée devant le kiosque, ou null si le spawn n'est pas construit. */
    public Location arrival() {
        return builder != null ? builder.arrival() : null;
    }
}
