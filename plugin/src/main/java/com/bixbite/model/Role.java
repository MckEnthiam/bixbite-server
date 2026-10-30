package com.bixbite.model;

/** Rôle hiérarchique au sein d'une faction. */
public enum Role {
    LEADER("Chef", 3),
    OFFICER("Officier", 2),
    MEMBER("Membre", 1);

    private final String title;
    private final int priority;

    Role(String title, int priority) {
        this.title = title;
        this.priority = priority;
    }

    public String title() {
        return title;
    }

    public int priority() {
        return priority;
    }

    public boolean isAtLeast(Role required) {
        return this.priority >= required.priority;
    }
}
