package com.bixbite.model;

import java.util.Objects;
import java.util.UUID;

/** Membre appartenant à une faction. */
public final class FactionMember {

    private final UUID playerId;
    private Role role;
    private final long joinedAtMillis;
    private long weeklyContribution = 0L;

    public FactionMember(UUID playerId, Role role, long joinedAtMillis) {
        this(playerId, role, joinedAtMillis, 0L);
    }

    public FactionMember(UUID playerId, Role role, long joinedAtMillis, long weeklyContribution) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.role = Objects.requireNonNull(role, "role");
        this.joinedAtMillis = joinedAtMillis;
        this.weeklyContribution = Math.max(0L, weeklyContribution);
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

    public long weeklyContribution() {
        return weeklyContribution;
    }

    public void addWeeklyContribution(long delta) {
        if (delta > 0) {
            this.weeklyContribution += delta;
        }
    }

    public void setWeeklyContribution(long contribution) {
        this.weeklyContribution = Math.max(0L, contribution);
    }

    public void resetWeeklyContribution() {
        this.weeklyContribution = 0L;
    }

    public FactionMember copy() {
        return new FactionMember(playerId, role, joinedAtMillis, weeklyContribution);
    }
}
