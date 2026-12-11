package com.bixbite.manager;

import com.bixbite.model.Invitation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Gère les invitations en mémoire avec expiration automatique (5 minutes). */
public final class InvitationManager {

    public static final long EXPIRATION_MILLIS = 5 * 60 * 1000L; // 5 minutes

    // UUID cible -> Liste des invitations reçues
    private final Map<UUID, List<Invitation>> invitations = new ConcurrentHashMap<>();

    /** Envoie ou renouvelle une invitation. */
    public void sendInvitation(String factionId, UUID targetPlayerId, UUID inviterId) {
        cleanExpired(targetPlayerId);
        List<Invitation> list = invitations.computeIfAbsent(targetPlayerId, id -> Collections.synchronizedList(new ArrayList<>()));

        String lowerId = factionId.toLowerCase(Locale.ROOT);
        synchronized (list) {
            list.removeIf(inv -> inv.factionId().equalsIgnoreCase(lowerId));
            list.add(new Invitation(lowerId, targetPlayerId, inviterId, System.currentTimeMillis() + EXPIRATION_MILLIS));
        }
        org.bukkit.entity.Player target = org.bukkit.Bukkit.getPlayer(targetPlayerId);
        if (target != null) {
            com.bixbite.cosmetic.PackSounds.PING.play(target, 1f, 1f);
        }
    }

    /** Récupère toutes les invitations valides pour un joueur. */
    public List<Invitation> getValidInvitationsFor(UUID targetPlayerId) {
        cleanExpired(targetPlayerId);
        List<Invitation> list = invitations.get(targetPlayerId);
        if (list == null) {
            return Collections.emptyList();
        }
        synchronized (list) {
            return List.copyOf(list);
        }
    }

    /** Récupère une invitation spécifique. */
    public Invitation getInvitation(UUID targetPlayerId, String factionId) {
        cleanExpired(targetPlayerId);
        List<Invitation> list = invitations.get(targetPlayerId);
        if (list == null) return null;

        String lowerId = factionId.toLowerCase(Locale.ROOT);
        synchronized (list) {
            for (Invitation inv : list) {
                if (inv.factionId().equalsIgnoreCase(lowerId)) {
                    return inv;
                }
            }
        }
        return null;
    }

    /** Retire une invitation acceptée ou refusée. */
    public boolean removeInvitation(UUID targetPlayerId, String factionId) {
        List<Invitation> list = invitations.get(targetPlayerId);
        if (list == null) return false;

        String lowerId = factionId.toLowerCase(Locale.ROOT);
        synchronized (list) {
            return list.removeIf(inv -> inv.factionId().equalsIgnoreCase(lowerId));
        }
    }

    /** Nettoie les invitations expirées pour un joueur. */
    public void cleanExpired(UUID targetPlayerId) {
        List<Invitation> list = invitations.get(targetPlayerId);
        if (list == null) return;

        synchronized (list) {
            Iterator<Invitation> it = list.iterator();
            while (it.hasNext()) {
                if (it.next().isExpired()) {
                    it.remove();
                }
            }
        }
    }
}
