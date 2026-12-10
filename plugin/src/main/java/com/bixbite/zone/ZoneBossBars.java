package com.bixbite.zone;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Une barre de boss par zone, visible uniquement des joueurs présents dans la zone. */
final class ZoneBossBars {

    private final Map<String, BossBar> bars = new HashMap<>();
    private final Map<String, Set<Player>> viewers = new HashMap<>();

    void show(CaptureZone zone, List<Player> inside, Component title, float progress) {
        BossBar bar = bars.computeIfAbsent(zone.name(),
                name -> BossBar.bossBar(title, progress, BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS));
        bar.name(title);
        bar.progress(Math.max(0f, Math.min(1f, progress)));

        Set<Player> current = viewers.computeIfAbsent(zone.name(), name -> new HashSet<>());
        Set<Player> next = new HashSet<>(inside);
        for (Player gone : current) {
            if (!next.contains(gone)) {
                bar.removeViewer(gone);
            }
        }
        for (Player arrived : next) {
            if (!current.contains(arrived)) {
                bar.addViewer(arrived);
            }
        }
        viewers.put(zone.name(), next);
    }

    void remove(String zoneName) {
        BossBar bar = bars.remove(zoneName);
        Set<Player> shown = viewers.remove(zoneName);
        if (bar != null && shown != null) {
            shown.forEach(bar::removeViewer);
        }
    }

    void clear() {
        for (String name : List.copyOf(bars.keySet())) {
            remove(name);
        }
    }
}
