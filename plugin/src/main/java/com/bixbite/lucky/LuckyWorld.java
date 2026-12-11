package com.bixbite.lucky;

import com.bixbite.BixbitePlugin;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.persistence.PersistentDataType;

/**
 * Monde du mini-jeu Lucky Island (worlds.lucky, « bixbite_lucky ») : vide, plein jour figé, pas de mobs naturels.
 * Lobby du mini-jeu autour de (0, LOBBY_Y, 0), arènes à x = 1000 x (emplacement + 1). Hors économie de la survie :
 * les listeners de survie l'ignorent via isLucky.
 */
public final class LuckyWorld {

    static final int LOBBY_Y = 120;
    private static volatile String name = "bixbite_lucky";

    private static final class VoidGenerator extends ChunkGenerator {
    }

    private final BixbitePlugin plugin;
    private World world;

    LuckyWorld(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    public static boolean isLucky(World other) {
        return other != null && other.getName().equals(name);
    }

    void load() {
        name = plugin.getConfig().getString("worlds.lucky", "bixbite_lucky");
        world = Bukkit.getWorld(name);
        if (world == null) {
            world = new WorldCreator(name).generator(new VoidGenerator()).createWorld();
        }
        if (world == null) {
            plugin.getLogger().severe("Impossible de créer le monde Lucky Island " + name + ".");
            return;
        }
        world.setDifficulty(Difficulty.NORMAL);
        world.setPVP(true);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.SPAWN_MONSTERS, false);
        world.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
        world.setGameRule(GameRules.SHOW_DEATH_MESSAGES, false);
        world.setGameRule(GameRules.IMMEDIATE_RESPAWN, true);
        world.setStorm(false);
        world.setTime(6000L);
        world.setSpawnLocation(lobbySpawn());
        NamespacedKey key = new NamespacedKey(plugin, "lucky_lobby_version");
        Integer built = world.getPersistentDataContainer().get(key, PersistentDataType.INTEGER);
        if (built == null || built < LuckyLobbyBuilder.VERSION) {
            new LuckyLobbyBuilder(world).build();
            world.getPersistentDataContainer().set(key, PersistentDataType.INTEGER, LuckyLobbyBuilder.VERSION);
            plugin.getLogger().info("Lobby Lucky Island construit (version " + LuckyLobbyBuilder.VERSION + ").");
        }
    }

    World world() {
        return world;
    }

    /** Arrivée au lobby du mini-jeu, face au lucky block géant. */
    Location lobbySpawn() {
        return new Location(world, 0.5, LOBBY_Y + 1, 9.5, 180f, 0f);
    }

    Location giantBlock() {
        return new Location(world, 0.5, LOBBY_Y + 5.5, 0.5);
    }

    boolean inLobbyArea(Location location) {
        return isLucky(location.getWorld()) && Math.abs(location.getX()) < 60 && Math.abs(location.getZ()) < 60;
    }
}
