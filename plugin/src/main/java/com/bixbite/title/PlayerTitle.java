package com.bixbite.title;

/** Titres de chat débloqués par des exploits. L'identifiant persisté est le nom de la constante. */
public enum PlayerTitle {
    FOUNDER("Fondateur", "Fonder une faction"),
    CHAMPION("Champion", "Finir une semaine dans la faction classée 1re"),
    CONQUEROR("Conquérant", "Être dans une zone au moment de sa capture"),
    BOUNTY_HUNTER("Chasseur de primes", "Empocher une prime"),
    BOSS_SLAYER("Tueur de boss", "Porter le coup final au boss mondial"),
    LEGEND("Légende", "Atteindre le seuil de points cumulés (titles.legend-points)");

    private final String displayName;
    private final String condition;

    PlayerTitle(String displayName, String condition) {
        this.displayName = displayName;
        this.condition = condition;
    }

    public String displayName() {
        return displayName;
    }

    public String condition() {
        return condition;
    }

    /** Relit un identifiant persisté ; null s'il est inconnu (titre retiré d'une version future). */
    public static PlayerTitle parse(String id) {
        if (id == null) {
            return null;
        }
        try {
            return valueOf(id);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
