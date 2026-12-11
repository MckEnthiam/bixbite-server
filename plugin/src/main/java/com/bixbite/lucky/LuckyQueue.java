package com.bixbite.lucky;

import com.bixbite.cosmetic.PackSounds;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** File d'attente (les deux premiers s'affrontent) et défis directs (/lucky defi, valables 60 s). */
final class LuckyQueue {

    private static final long CHALLENGE_MS = 60_000;

    private final LuckyMatches matches;
    private final List<UUID> waiting = new ArrayList<>();
    /** défié -> (défieur -> date d'expiration) */
    private final Map<UUID, Map<UUID, Long>> challenges = new HashMap<>();

    LuckyQueue(LuckyMatches matches) {
        this.matches = matches;
    }

    int size() {
        return waiting.size();
    }

    boolean contains(Player player) {
        return waiting.contains(player.getUniqueId());
    }

    void toggle(Player player) {
        if (contains(player)) {
            remove(player);
            player.sendMessage(Component.text("Vous avez quitté la file d'attente.", NamedTextColor.GRAY));
            return;
        }
        if (!LuckyWorld.isLucky(player.getWorld()) || matches.inMatch(player)) {
            return;
        }
        waiting.add(player.getUniqueId());
        PackSounds.PING.play(player, 1f, 1f);
        player.sendMessage(Component.text("En file d'attente (" + waiting.size() + " joueur" + (waiting.size() > 1 ? "s" : "") + ").", NamedTextColor.YELLOW));
        tryStart();
    }

    void remove(Player player) {
        waiting.remove(player.getUniqueId());
    }

    private void tryStart() {
        waiting.removeIf(id -> {
            Player p = Bukkit.getPlayer(id);
            return p == null || !LuckyWorld.isLucky(p.getWorld()) || matches.inMatch(p);
        });
        while (waiting.size() >= 2) {
            Player a = Bukkit.getPlayer(waiting.remove(0));
            Player b = Bukkit.getPlayer(waiting.remove(0));
            if (a != null && b != null) {
                matches.lobby().celebrate();
                matches.start(a, b);
            }
        }
    }

    void challenge(Player from, Player to) {
        if (from.equals(to) || !LuckyWorld.isLucky(to.getWorld()) || matches.inMatch(to)) {
            from.sendMessage(Component.text(to.getName() + " n'est pas disponible au lobby Lucky Island.", NamedTextColor.RED));
            return;
        }
        challenges.computeIfAbsent(to.getUniqueId(), id -> new HashMap<>()).put(from.getUniqueId(), System.currentTimeMillis() + CHALLENGE_MS);
        from.sendMessage(Component.text("Défi envoyé à " + to.getName() + ".", NamedTextColor.YELLOW));
        to.sendMessage(Component.text(from.getName() + " vous défie à Lucky Island ! ", NamedTextColor.GOLD)
                .append(Component.text("[Accepter]", NamedTextColor.GREEN).clickEvent(ClickEvent.runCommand("/lucky accepter " + from.getName()))));
        PackSounds.PING.play(to, 1f, 1.3f);
    }

    void accept(Player player, Player from) {
        Map<UUID, Long> mine = challenges.get(player.getUniqueId());
        Long expires = mine != null ? mine.remove(from.getUniqueId()) : null;
        if (expires == null || expires < System.currentTimeMillis()) {
            player.sendMessage(Component.text("Aucun défi valable de " + from.getName() + ".", NamedTextColor.RED));
            return;
        }
        if (!LuckyWorld.isLucky(from.getWorld()) || matches.inMatch(from) || matches.inMatch(player)) {
            player.sendMessage(Component.text(from.getName() + " n'est plus disponible.", NamedTextColor.RED));
            return;
        }
        remove(player);
        remove(from);
        matches.lobby().celebrate();
        matches.start(from, player);
    }
}
