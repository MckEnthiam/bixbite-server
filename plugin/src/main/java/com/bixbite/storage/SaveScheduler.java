package com.bixbite.storage;

import com.bixbite.BixbitePlugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Regroupe les sauvegardes fréquentes (points gagnés à chaque bloc miné) :
 * markDirty() ne fait que lever un drapeau, et une tâche écrit au plus une fois toutes les N secondes.
 * Évite de copier toutes les données et d'écrire sur disque des dizaines de fois par seconde pendant le farm.
 */
public final class SaveScheduler {

    private final BixbitePlugin plugin;
    private volatile boolean dirty;
    private BukkitTask task;

    public SaveScheduler(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        long seconds = Math.max(1L, plugin.getConfig().getLong("storage.flush-seconds", 10L));
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::flush, seconds * 20L, seconds * 20L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    /** Signale que les données de base ont changé ; la prochaine passe les écrira. */
    public void markDirty() {
        dirty = true;
    }

    private void flush() {
        if (!dirty) {
            return;
        }
        dirty = false;
        plugin.getJsonStorage().saveAsynchronously(plugin.getFactionManager().createSnapshot());
    }
}
