package com.bixbite.model;

import java.util.UUID;

/** Invitation envoyée à un joueur pour rejoindre une faction. */
public record Invitation(String factionId, UUID targetPlayerId, UUID inviterId, long expiresAtMillis) {

    public boolean isExpired() {
        return System.currentTimeMillis() >= expiresAtMillis;
    }
}
