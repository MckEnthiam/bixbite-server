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
        NamespacedKey centerKey = new NamespacedKey(plugin, "spawn_center");
        int[] center = world.getPersistentDataContainer().get(centerKey, PersistentDataType.INTEGER_ARRAY);
        if (center == null || center.length != 3) {
            Location spawn = world.getSpawnLocation();
            int g = Math.max(world.getSeaLevel(), world.getHighestBlockYAt(spawn.getBlockX(), spawn.getBlockZ(), HeightMap.MOTION_BLOCKING_NO_LEAVES));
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

    /** Arrivée devant le kiosque, ou null si le spawn n'est pas construit. */
    public Location arrival() {
        return builder != null ? builder.arrival() : null;
    }
}
