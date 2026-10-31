package com.bixbite.model;

/**
 * État persisté du cycle hebdomadaire (stocké dans week.json).
 * La durée totale de la semaine provient exclusivement de config.yml.
 */
public final class WeekState {

    private int weekNumber;
    private long elapsedMillis;

    public WeekState() {
        this(1, 0L);
    }

    public WeekState(int weekNumber, long elapsedMillis) {
        this.weekNumber = Math.max(1, weekNumber);
        this.elapsedMillis = Math.max(0L, elapsedMillis);
    }

    public int weekNumber() {
        return weekNumber;
    }

    public void setWeekNumber(int weekNumber) {
        this.weekNumber = Math.max(1, weekNumber);
    }

    public long elapsedMillis() {
        return elapsedMillis;
    }

    public void setElapsedMillis(long elapsedMillis) {
        this.elapsedMillis = Math.max(0L, elapsedMillis);
    }

    public void addElapsedMillis(long delta) {
        if (delta > 0) {
            this.elapsedMillis += delta;
        }
    }

    public WeekState copy() {
        return new WeekState(weekNumber, elapsedMillis);
    }
}
