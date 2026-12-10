package com.bixbite.territory;

/** Résultat d'une tentative de revendication ou d'abandon de chunk, avec le message affiché au joueur. */
public enum ClaimResult {
    CLAIMED(true, "Chunk revendiqué pour votre faction."),
    UNCLAIMED(true, "Chunk abandonné."),
    NO_FACTION(false, "Vous n'avez pas de faction."),
    BASE_FACTION(false, "Les factions de base ne possèdent pas de territoire : créez votre faction pour revendiquer des terres."),
    NO_PERMISSION(false, "Seuls le Chef et les Officiers gèrent le territoire."),
    WORLD_DISABLED(false, "Les revendications sont désactivées dans ce monde."),
    RESERVED(false, "Ce chunk fait partie d'une zone à capturer : impossible de le revendiquer."),
    ALREADY_OWN(false, "Ce chunk appartient déjà à votre faction."),
    OWNED_BY_OTHER(false, "Ce chunk appartient à une autre faction."),
    NOT_OWNED(false, "Ce chunk n'appartient pas à votre faction."),
    LIMIT_REACHED(false, "Limite de chunks atteinte : recrutez des membres ou montez de niveau."),
    NOT_ADJACENT(false, "Le chunk doit toucher (nord, sud, est ou ouest) un chunk déjà revendiqué."),
    NOT_ENOUGH_BIXBITE(false, "Le trésor de la faction ne contient pas assez de Bixbite.");

    private final boolean success;
    private final String message;

    ClaimResult(boolean success, String message) {
        this.success = success;
        this.message = message;
    }

    public boolean success() {
        return success;
    }

    public String message() {
        return message;
    }
}
