package com.bixbite.storage;

import com.bixbite.model.Faction;
import com.bixbite.model.PlayerData;
import com.bixbite.model.WeekRecord;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Snapshot immuable en mémoire prêt pour une sérialisation hors du thread principal. */
public final class StorageSnapshot {

    private final Map<String, Faction> factions;
    private final Map<UUID, PlayerData> players;
    private final List<WeekRecord> history;
    private final com.bixbite.model.WeekState weekState;

    public StorageSnapshot(Map<String, Faction> factions, Map<UUID, PlayerData> players, List<WeekRecord> history) {
        this(factions, players, history, new com.bixbite.model.WeekState());
    }

    public StorageSnapshot(Map<String, Faction> factions, Map<UUID, PlayerData> players, List<WeekRecord> history, com.bixbite.model.WeekState weekState) {
        this.factions = new HashMap<>();
        for (Map.Entry<String, Faction> entry : factions.entrySet()) {
            this.factions.put(entry.getKey(), entry.getValue().copy());
        }

        this.players = new HashMap<>();
        for (Map.Entry<UUID, PlayerData> entry : players.entrySet()) {
            this.players.put(entry.getKey(), entry.getValue().copy());
        }

        this.history = history != null ? new ArrayList<>(history) : new ArrayList<>();
        this.weekState = weekState != null ? weekState.copy() : new com.bixbite.model.WeekState();
    }

    public Map<String, Faction> factions() {
        return factions;
    }

    public Map<UUID, PlayerData> players() {
        return players;
    }

    public List<WeekRecord> history() {
        return history;
    }

    public com.bixbite.model.WeekState weekState() {
        return weekState;
    }
}
