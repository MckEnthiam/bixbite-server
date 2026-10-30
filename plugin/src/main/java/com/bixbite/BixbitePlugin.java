package com.bixbite;

import com.bixbite.menu.MenuListener;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class BixbitePlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(new MenuListener(), this);

        PluginCommand f = getCommand("f");
        if (f != null) {
            f.setExecutor(new FactionCommand());
        }

        getLogger().info("Bixbite est actif.");
    }

    @Override
    public void onDisable() {
        // Plus tard : sauvegarde des données (factions, points, timer de semaine)
        getLogger().info("Bixbite est arrêté.");
    }
}
