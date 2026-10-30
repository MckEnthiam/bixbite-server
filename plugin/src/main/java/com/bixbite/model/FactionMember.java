package com.bixbite.model;

import java.util.Objects;
import java.util.UUID;

/** Membre appartenant à une faction. */
public final class FactionMember {

    private final UUID playerId;
    private Role role;
    private final long joinedAtMillis;

    public FactionMember(UUID playerId, Role role, long joinedAtMillis) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.role = Objects.requireNonNull(role, "role");
        this.joinedAtMillis = joinedAtMillis;
    }

    public UUID playerId() {
        return playerId;
    }

    public Role role() {
        return role;
    }

    public void setRole(Role role) {
        this.role = Objects.requireNonNull(role, "role");
    }

    public long joinedAtMillis() {
        return joinedAtMillis;
    }

    public FactionMember copy() {
        return new FactionMember(playerId, role, joinedAtMillis);
    }
}
