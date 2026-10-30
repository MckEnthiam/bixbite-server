package com.bixbite;

import com.bixbite.command.BixbiteCommand;
import com.bixbite.manager.FactionManager;
import com.bixbite.menu.MenuListener;
import com.bixbite.storage.JsonStorage;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class BixbitePlugin extends JavaPlugin {

    private static BixbitePlugin instance;

    private JsonStorage jsonStorage;
    private FactionManager factionManager;
    private BukkitTask autosaveTask;

    public static BixbitePlugin getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;

        // 1. Configuration
        saveDefaultConfig();

        // 2. Initialisation du stockage et du gestionnaire de factions
        this.jsonStorage = new JsonStorage(this);
        this.factionManager = new FactionManager(getLogger());

        // 3. Chargement des données existantes
        factionManager.loadFromSnapshot(jsonStorage.load());

        // 4. Initialisation des factions de base (Aurore, Noone) si absentes
        factionManager.initBaseFactions(getConfig().getConfigurationSection("base-factions"));

        // Sauvegarde initiale synchrone pour garantir la création des fichiers JSON dès le premier run
        jsonStorage.saveSynchronously(factionManager.createSnapshot());

        // 5. Tâche périodique de sauvegarde automatique
        long intervalMinutes = Math.max(1, getConfig().getLong("autosave-interval-minutes", 5));
        long intervalTicks = intervalMinutes * 60L * 20L;
        this.autosaveTask = getServer().getScheduler().runTaskTimer(this, () -> {
            getLogger().info("Sauvegarde automatique périodique des données Bixbite...");
            jsonStorage.saveAsynchronously(factionManager.createSnapshot());
        }, intervalTicks, intervalTicks);

        // 6. Événements et menus
        getServer().getPluginManager().registerEvents(new MenuListener(), this);

        // 7. Commandes
        PluginCommand fCmd = getCommand("f");
        if (fCmd != null) {
            fCmd.setExecutor(new FactionCommand());
        }

        PluginCommand bixbiteCmd = getCommand("bixbite");
        if (bixbiteCmd != null) {
            BixbiteCommand executor = new BixbiteCommand(factionManager, jsonStorage);
            bixbiteCmd.setExecutor(executor);
            bixbiteCmd.setTabCompleter(executor);
        }

        getLogger().info("Bixbite est actif.");
    }

    @Override
    public void onDisable() {
        if (autosaveTask != null) {
            autosaveTask.cancel();
            autosaveTask = null;
        }

        // Sauvegarde finale synchrone obligatoire
        if (jsonStorage != null && factionManager != null) {
            getLogger().info("Sauvegarde finale des données Bixbite...");
            jsonStorage.saveSynchronously(factionManager.createSnapshot());
        }

        getLogger().info("Bixbite est arrêté.");
    }

    public JsonStorage getJsonStorage() {
        return jsonStorage;
    }

    public FactionManager getFactionManager() {
        return factionManager;
    }
}
