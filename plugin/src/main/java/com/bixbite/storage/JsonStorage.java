package com.bixbite.storage;

import com.bixbite.model.Faction;
import com.bixbite.model.PlayerData;
import com.bixbite.model.WeekRecord;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/** Gère la persistance JSON avec écriture atomique sur disque. */
public final class JsonStorage {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final Type FACTIONS_TYPE = new TypeToken<Map<String, Faction>>() {}.getType();
    private static final Type PLAYERS_TYPE = new TypeToken<Map<String, PlayerData>>() {}.getType();
    private static final Type HISTORY_TYPE = new TypeToken<List<WeekRecord>>() {}.getType();

    private final JavaPlugin plugin;
    private final Path factionsFile;
    private final Path playersFile;
    private final Path historyFile;
    private final Path weekFile;

    public JsonStorage(JavaPlugin plugin) {
        this.plugin = plugin;
        Path dataFolder = plugin.getDataFolder().toPath();
        this.factionsFile = dataFolder.resolve("factions.json");
        this.playersFile = dataFolder.resolve("players.json");
        this.historyFile = dataFolder.resolve("history.json");
        this.weekFile = dataFolder.resolve("week.json");
    }

    /** Charge toutes les données depuis le disque. */
    public StorageSnapshot load() {
        Map<String, Faction> factions = loadFactions();
        Map<UUID, PlayerData> players = loadPlayers();
        List<WeekRecord> history = loadHistory();
        com.bixbite.model.WeekState weekState = loadWeekState();
        return new StorageSnapshot(factions, players, history, weekState);
    }

    /**
     * Sauvegarde synchrone (bloquante), utilisée notamment lors du onDisable().
     * Synchronisée : deux tâches asynchrones n'écrivent jamais le même fichier .tmp en même temps.
     */
    public synchronized void saveSynchronously(StorageSnapshot snapshot) {
        try {
            writeAtomic(factionsFile, GSON.toJson(snapshot.factions(), FACTIONS_TYPE));

            Map<String, PlayerData> stringKeyPlayers = new HashMap<>();
            for (Map.Entry<UUID, PlayerData> entry : snapshot.players().entrySet()) {
                stringKeyPlayers.put(entry.getKey().toString(), entry.getValue());
            }
            writeAtomic(playersFile, GSON.toJson(stringKeyPlayers, PLAYERS_TYPE));

            writeAtomic(historyFile, GSON.toJson(snapshot.history(), HISTORY_TYPE));
            writeAtomic(weekFile, GSON.toJson(snapshot.weekState()));
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Erreur lors de la sauvegarde synchrone des données Bixbite", e);
        }
    }

    /** Sauvegarde asynchrone pour ne pas bloquer la boucle de jeu principale. */
    public void saveAsynchronously(StorageSnapshot snapshot) {
        if (!plugin.isEnabled()) {
            saveSynchronously(snapshot); // impossible de planifier une tâche pendant l'arrêt
            return;
        }
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> saveSynchronously(snapshot));
    }

    private Map<String, Faction> loadFactions() {
        if (!Files.exists(factionsFile)) {
            return new HashMap<>();
        }
        try {
            String content = Files.readString(factionsFile, StandardCharsets.UTF_8);
            Map<String, Faction> map = GSON.fromJson(content, FACTIONS_TYPE);
            return map != null ? map : new HashMap<>();
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Erreur lors de la lecture de factions.json", e);
            return new HashMap<>();
        }
    }

    private Map<UUID, PlayerData> loadPlayers() {
        if (!Files.exists(playersFile)) {
            return new HashMap<>();
        }
        try {
            String content = Files.readString(playersFile, StandardCharsets.UTF_8);
            Map<String, PlayerData> map = GSON.fromJson(content, PLAYERS_TYPE);
            Map<UUID, PlayerData> result = new HashMap<>();
            if (map != null) {
                for (Map.Entry<String, PlayerData> entry : map.entrySet()) {
                    try {
                        PlayerData data = entry.getValue();
                        if (data != null) {
                            data.migrateLegacyFields();
                            result.put(UUID.fromString(entry.getKey()), data);
                        }
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
            return result;
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Erreur lors de la lecture de players.json", e);
            return new HashMap<>();
        }
    }

    private List<WeekRecord> loadHistory() {
        if (!Files.exists(historyFile)) {
            return new ArrayList<>();
        }
        try {
            String content = Files.readString(historyFile, StandardCharsets.UTF_8);
            List<WeekRecord> list = GSON.fromJson(content, HISTORY_TYPE);
            return list != null ? list : new ArrayList<>();
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Erreur lors de la lecture de history.json", e);
            return new ArrayList<>();
        }
    }

    private com.bixbite.model.WeekState loadWeekState() {
        if (!Files.exists(weekFile)) {
            return new com.bixbite.model.WeekState();
        }
        try {
            String content = Files.readString(weekFile, StandardCharsets.UTF_8);
            com.bixbite.model.WeekState state = GSON.fromJson(content, com.bixbite.model.WeekState.class);
            return state != null ? state : new com.bixbite.model.WeekState();
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Erreur lors de la lecture de week.json", e);
            return new com.bixbite.model.WeekState();
        }
    }

    /** Écrit un fichier de manière atomique (fichier temporaire puis renommage). */
    private void writeAtomic(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp = file.resolveSibling(file.getFileName().toString() + ".tmp");
        Files.writeString(tmp, content, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        try {
            Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
