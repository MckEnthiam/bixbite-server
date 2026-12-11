package com.bixbite.lobby;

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
 * Monde du lobby (worlds.lobby, « bixbite_lobby » par défaut) : monde vide créé et chargé par le plugin à chaque
 * démarrage, île construite par LobbyBuilder (reconstruite quand LobbyBuilder.VERSION change). Pas de PvP,
 * pas de mobs, nuit tombante fixe. Le monde survie reste le monde principal du serveur.
 */
public final class LobbyWorld {

    /** Générateur vide : aucune couche, aucune structure (ChunkGenerator ne génère rien par défaut). */
    private static final class VoidGenerator extends ChunkGenerator {
    }

    private final BixbitePlugin plugin;
    private World world;

    public LobbyWorld(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        String name = plugin.getConfig().getString("worlds.lobby", "bixbite_lobby");
        world = Bukkit.getWorld(name);
        if (world == null) {
            world = new WorldCreator(name).generator(new VoidGenerator()).createWorld();
        }
        if (world == null) {
            plugin.getLogger().severe("Impossible de créer le monde du lobby " + name + ".");
            return;
        }
        world.setPVP(false);
        world.setDifficulty(Difficulty.PEACEFUL);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
        world.setStorm(false);
        world.setTime(13500L);
        world.setSpawnLocation(spawn());

        NamespacedKey key = new NamespacedKey(plugin, "lobby_version");
        Integer built = world.getPersistentDataContainer().get(key, PersistentDataType.INTEGER);
        if (built == null || built < LobbyBuilder.VERSION) {
            new LobbyBuilder(world).build();
            world.getPersistentDataContainer().set(key, PersistentDataType.INTEGER, LobbyBuilder.VERSION);
            plugin.getLogger().info("Lobby construit (version " + LobbyBuilder.VERSION + ").");
        }
    }

    /** Reconstruit l'île maintenant (commande admin). */
    public void rebuild() {
        if (world != null) {
            new LobbyBuilder(world).build();
        }
    }

    public World world() {
        return world;
    }

    public boolean isLobby(World other) {
        return world != null && world.equals(other);
    }

    /** Point d'arrivée : face au portail. */
    public Location spawn() {
        return new Location(world, 0.5, LobbyBuilder.FLOOR + 1, 5.5, 180f, 0f);
    }
}
