package com.bixbite.lobby;

import org.bukkit.Material;

/** Stations du lobby : un bloc décoratif, un clic droit lance la commande correspondante. */
enum LobbyStation {
    FACTIONS(-9, -3, Material.ENDER_CHEST, "Factions", "f"),
    GUIDE(-9, 3, Material.LECTERN, "Guide", "guide"),
    CLASSEMENTS(0, 10, Material.CARTOGRAPHY_TABLE, "Classements", "top"),
    TITRES(9, 3, Material.ENCHANTING_TABLE, "Titres", "titres"),
    CONTOURS(9, -3, Material.LOOM, "Contours", "contours"),
    LUCKY(-6, 9, Material.SPONGE, "Lucky Island", "lucky");

    private final int x;
    private final int z;
    private final Material block;
    private final String label;
    private final String command;

    LobbyStation(int x, int z, Material block, String label, String command) {
        this.x = x;
        this.z = z;
        this.block = block;
        this.label = label;
        this.command = command;
    }

    int x() {
        return x;
    }

    int z() {
        return z;
    }

    Material block() {
        return block;
    }

    String label() {
        return label;
    }

    String command() {
        return command;
    }

    static LobbyStation at(int x, int y, int z) {
        if (y != LobbyBuilder.FLOOR + 1) {
            return null;
        }
        for (LobbyStation station : values()) {
            if (station.x == x && station.z == z) {
                return station;
            }
        }
        return null;
    }
}
