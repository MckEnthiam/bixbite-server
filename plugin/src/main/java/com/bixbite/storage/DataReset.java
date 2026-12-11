package com.bixbite.storage;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Remise à zéro des données de jeu : /bixbite reset confirm pose un marqueur ; au démarrage suivant, avant tout
 * chargement, les fichiers de données sont déplacés (jamais effacés) dans plugins/Bixbite/backup-<date>/.
 * Conservés : config.yml et auth.json (comptes de connexion).
 */
public final class DataReset {

    private static final String MARKER = "reset-pending";
    private static final List<String> FILES = List.of("factions.json", "players.json", "history.json", "week.json",
            "claims.json", "chests.json", "zones.json", "bounties.json", "missions.json");

    private DataReset() {
    }

    public static void schedule(JavaPlugin plugin) throws IOException {
        Files.createDirectories(plugin.getDataFolder().toPath());
        Files.writeString(plugin.getDataFolder().toPath().resolve(MARKER), "reset demandé le " + LocalDateTime.now());
    }

    /** Applique une remise à zéro en attente ; à appeler au tout début de onEnable. */
    public static void applyIfPending(JavaPlugin plugin) {
        Path folder = plugin.getDataFolder().toPath();
        Path marker = folder.resolve(MARKER);
        if (!Files.exists(marker)) {
            return;
        }
        Path backup = folder.resolve("backup-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")));
        try {
            Files.createDirectories(backup);
            for (String name : FILES) {
                Path file = folder.resolve(name);
                if (Files.exists(file)) {
                    Files.move(file, backup.resolve(name));
                }
            }
            Files.delete(marker);
            plugin.getLogger().warning("Données Bixbite remises à zéro. Anciennes données : " + backup);
        } catch (IOException e) {
            plugin.getLogger().severe("Remise à zéro impossible (" + e + ") : données inchangées.");
        }
    }
}
