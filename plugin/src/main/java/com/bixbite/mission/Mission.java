package com.bixbite.mission;

/** Une mission d'une faction pour la semaine en cours (persistée dans missions.json). */
public final class Mission {

    private final String type;
    private final int target;
    private final long reward;
    private int progress;
    private boolean done;

    public Mission(MissionType type, int target, long reward) {
        this.type = type.name();
        this.target = Math.max(1, target);
        this.reward = Math.max(0L, reward);
    }

    /** Type, ou null si l'identifiant persisté n'existe plus. */
    public MissionType type() {
        return MissionType.parse(type);
    }

    public int target() {
        return target;
    }

    public long reward() {
        return reward;
    }

    public int progress() {
        return progress;
    }

    public boolean done() {
        return done;
    }

    /** Ajoute de la progression ; renvoie true si la mission vient d'être terminée. */
    boolean advance(int amount) {
        if (done || amount <= 0) {
            return false;
        }
        progress = Math.min(target, progress + amount);
        if (progress >= target) {
            done = true;
            return true;
        }
        return false;
    }

    Mission copy() {
        return new Mission(this);
    }

    private Mission(Mission other) {
        this.type = other.type;
        this.target = other.target;
        this.reward = other.reward;
        this.progress = other.progress;
        this.done = other.done;
    }
}
