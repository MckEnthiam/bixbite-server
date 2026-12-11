package com.bixbite.lucky;

import com.bixbite.BixbitePlugin;
import org.bukkit.Bukkit;

/** Point d'entrée du mini-jeu Lucky Island 1v1 : monde, lobby, duels, lucky blocks, commande /lucky. */
public final class LuckyMode {

    private final BixbitePlugin plugin;
    private final LuckyWorld world;
    private final LuckyMatches matches;
    private final LuckyLobby lobby;

    public LuckyMode(BixbitePlugin plugin) {
        this.plugin = plugin;
        this.world = new LuckyWorld(plugin);
        this.matches = new LuckyMatches(plugin, world);
        this.lobby = new LuckyLobby(plugin, world, matches);
        matches.setLobby(lobby);
    }

    public void load() {
        world.load();
        if (world.world() == null) {
            return;
        }
        Bukkit.getPluginManager().registerEvents(matches, plugin);
        Bukkit.getPluginManager().registerEvents(lobby, plugin);
        Bukkit.getPluginManager().registerEvents(new LuckyBlocks(plugin, matches), plugin);
        LuckyCommand command = new LuckyCommand(plugin, world, matches, lobby);
        org.bukkit.command.PluginCommand cmd = plugin.getCommand("lucky");
        if (cmd != null) {
            cmd.setExecutor(command);
            cmd.setTabCompleter(command);
        }
        lobby.start();
    }

    public void stop() {
        matches.stopAll();
        lobby.stop();
    }
}
