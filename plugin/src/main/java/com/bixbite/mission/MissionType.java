package com.bixbite.mission;

/** Types de missions hebdomadaires ; objectif et récompense par défaut, surchargés par missions.types.<TYPE>. */
public enum MissionType {
    MINE_ORES("Miner des minerais", 200, 60),
    KILL_MOBS("Éliminer des monstres", 150, 50),
    KILL_PLAYERS("Éliminer des joueurs ennemis", 10, 80),
    HOLD_ZONE("Tenir une zone (secondes)", 600, 80),
    OPEN_AIRDROP("Ouvrir des largages", 2, 60);

    private final String label;
    private final int defaultTarget;
    private final int defaultReward;

    MissionType(String label, int defaultTarget, int defaultReward) {
        this.label = label;
        this.defaultTarget = defaultTarget;
        this.defaultReward = defaultReward;
    }

    public String label() {
        return label;
    }

    public int defaultTarget() {
        return defaultTarget;
    }

    public int defaultReward() {
        return defaultReward;
    }

    public static MissionType parse(String id) {
        try {
            return id == null ? null : valueOf(id);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
