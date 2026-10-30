package com.bixbite.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** Gère les invites de saisie dans le chat avec timeout et annulation. */
public final class ChatPrompt {

    public record PromptSession(
            Consumer<String> onInput,
            Runnable onCancel,
            BukkitTask timeoutTask
    ) {}

    private static final Map<UUID, PromptSession> ACTIVE_PROMPTS = new ConcurrentHashMap<>();

    private ChatPrompt() {}

    /** Démarre une session d'écoute dans le chat pour un joueur. */
    public static void start(Plugin plugin, Player player, Component promptMessage,
                             Consumer<String> onInput, Runnable onCancel) {
        cancel(player.getUniqueId(), false);

        player.closeInventory();
        player.sendMessage(Component.empty());
        player.sendMessage(Component.text("--- Saisie Bixbite ---", NamedTextColor.DARK_RED));
        player.sendMessage(promptMessage);
        player.sendMessage(Component.text("Tapez votre texte dans le chat, ou ", NamedTextColor.GRAY)
                .append(Component.text("annuler", NamedTextColor.RED))
                .append(Component.text(" pour abandonner (délai : 60s).", NamedTextColor.GRAY)));
        player.sendMessage(Component.empty());

        BukkitTask timeoutTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            PromptSession session = ACTIVE_PROMPTS.remove(player.getUniqueId());
            if (session != null) {
                player.sendMessage(Component.text("Délai de saisie dépassé (60s). Opération annulée.", NamedTextColor.RED));
                if (session.onCancel() != null) {
                    session.onCancel().run();
                }
            }
        }, 60L * 20L); // 60 secondes

        ACTIVE_PROMPTS.put(player.getUniqueId(), new PromptSession(onInput, onCancel, timeoutTask));
    }

    /** Vérifie si un joueur a une saisie en cours. */
    public static boolean hasActivePrompt(UUID playerId) {
        return ACTIVE_PROMPTS.containsKey(playerId);
    }

    /** Traite le message chat reçu pour le joueur. */
    public static boolean handleChat(Player player, String message) {
        PromptSession session = ACTIVE_PROMPTS.remove(player.getUniqueId());
        if (session == null) {
            return false;
        }

        if (session.timeoutTask() != null) {
            session.timeoutTask().cancel();
        }

        String trimmed = message.trim();
        if (trimmed.equalsIgnoreCase("annuler")) {
            player.sendMessage(Component.text("Opération annulée.", NamedTextColor.GRAY));
            if (session.onCancel() != null) {
                session.onCancel().run();
            }
            return true;
        }

        if (session.onInput() != null) {
            session.onInput().accept(trimmed);
        }
        return true;
    }

    /** Annule la session active d'un joueur (ex: déconnexion). */
    public static void cancel(UUID playerId, boolean notify) {
        PromptSession session = ACTIVE_PROMPTS.remove(playerId);
        if (session != null) {
            if (session.timeoutTask() != null) {
                session.timeoutTask().cancel();
            }
            if (notify) {
                Player player = Bukkit.getPlayer(playerId);
                if (player != null && player.isOnline()) {
                    player.sendMessage(Component.text("Saisie annulée.", NamedTextColor.GRAY));
                }
            }
            if (session.onCancel() != null) {
                session.onCancel().run();
            }
        }
    }
}
