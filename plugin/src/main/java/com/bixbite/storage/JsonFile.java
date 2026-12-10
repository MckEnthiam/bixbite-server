package com.bixbite.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.function.Supplier;
import java.util.logging.Level;

/**
 * Un fichier JSON du dossier du plugin : lecture tolérante et écriture atomique (tmp puis renommage).
 * Utilisé par les stockages ajoutés après la phase 5 (territoire, zones, coffres, primes).
 * L'écriture est synchronisée : deux sauvegardes ne peuvent pas écrire le même .tmp en même temps.
 */
public final class JsonFile<T> {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final JavaPlugin plugin;
    private final Path file;
    private final Type type;

    public JsonFile(JavaPlugin plugin, String fileName, Type type) {
        this.plugin = plugin;
        this.file = plugin.getDataFolder().toPath().resolve(fileName);
        this.type = type;
    }

    /** Lit le fichier ; renvoie la valeur par défaut s'il est absent, vide ou illisible. */
    public T load(Supplier<T> fallback) {
        if (!Files.exists(file)) {
            return fallback.get();
        }
        try {
            T value = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), type);
            return value != null ? value : fallback.get();
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Lecture impossible de " + file.getFileName() + ", valeurs par défaut utilisées", e);
            return fallback.get();
        }
    }

    /** Écriture bloquante. Le paramètre doit être une copie que plus personne ne modifie. */
    public synchronized void saveSync(T snapshot) {
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, GSON.toJson(snapshot, type), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
            try {
                Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Erreur lors de l'écriture de " + file.getFileName(), e);
        }
    }

    /** Écriture hors du thread principal, à partir d'une copie prise sur le thread principal. */
    public void saveAsync(T snapshot) {
        if (!plugin.isEnabled()) {
            saveSync(snapshot);
            return;
        }
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> saveSync(snapshot));
    }
}
