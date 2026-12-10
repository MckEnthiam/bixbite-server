package com.bixbite.points;

/** Raison de l'attribution ou du retrait de points. */
public enum PointsReason {
    BLOCK_BREAK("Bloc détruit"),
    PLAYER_KILL("Élimination de joueur"),
    MOB_KILL("Monstre éliminé"),
    DEATH("Mort"),
    COMMAND("Commande administrateur"),
    ZONE_CAPTURE("Capture de zone"),
    ZONE_HOLD("Zone tenue"),
    AIRDROP("Largage trouvé"),
    WORLD_BOSS("Boss mondial");

    private final String description;

    PointsReason(String description) {
        this.description = description;
    }

    public String description() {
        return description;
    }
}
