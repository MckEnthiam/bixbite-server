package com.bixbite.menu.creation;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

import java.util.Objects;

/** Données temporaires durant le flux de création d'une faction. */
public final class FactionCreationContext {

    private String name;
    private String color;
    private String icon;

    public FactionCreationContext() {}

    public String name() {
        return name;
    }

    public void setName(String name) {
        this.name = Objects.requireNonNull(name, "name");
    }

    public String color() {
        return color;
    }

    public void setColor(String color) {
        this.color = Objects.requireNonNull(color, "color");
    }

    public String icon() {
        return icon;
    }

    public void setIcon(String icon) {
        this.icon = Objects.requireNonNull(icon, "icon");
    }

    public TextColor parseColor() {
        if (color == null) return NamedTextColor.WHITE;
        NamedTextColor named = NamedTextColor.NAMES.value(color.toLowerCase());
        return named != null ? named : NamedTextColor.WHITE;
    }
}
