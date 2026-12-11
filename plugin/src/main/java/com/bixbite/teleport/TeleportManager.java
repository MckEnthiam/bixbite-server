package com.bixbite.teleport;

import com.bixbite.BixbitePlugin;
import com.bixbite.menu.TeleportRequestMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * /tpa et /tpahere : une demande en attente par cible (la plus récente remplace l'ancienne), expirée après
 * tp.request-timeout-seconds. La cible reçoit un menu coffre et des boutons cliquables dans le chat. En mémoire seulement.
 */
public final class TeleportManager {

    private final BixbitePlugin plugin;
    private final TeleportWarmup warmup;
    private final Map<UUID, TeleportRequest> requests = new HashMap<>();

    public TeleportManager(BixbitePlugin plugin) {
        this.plugin = plugin;
        this.warmup = new TeleportWarmup(plugin);
        Bukkit.getPluginManager().registerEvents(warmup, plugin);
    }

    public TeleportWarmup warmup() {
        return warmup;
    }

    public void request(Player requester, Player target, boolean here) {
        if (requester.equals(target)) {
            requester.sendMessage(Component.text("Vous ne pouvez pas vous envoyer une demande.", NamedTextColor.RED));
            return;
        }
        long timeout = Math.max(5, plugin.getConfig().getLong("tp.request-timeout-seconds", 60));
        requests.put(target.getUniqueId(), new TeleportRequest(requester.getUniqueId(), here, System.currentTimeMillis() + timeout * 1000));
        requester.sendMessage(Component.text("Demande envoyée à " + target.getName() + ".", NamedTextColor.GREEN));

        String what = here ? requester.getName() + " vous demande de venir à lui." : requester.getName() + " veut se téléporter à vous.";
        target.sendMessage(Component.text(what + " ", NamedTextColor.GOLD)
                .append(Component.text("[Accepter]", NamedTextColor.GREEN, TextDecoration.BOLD).clickEvent(ClickEvent.runCommand("/tpaccept")))
                .append(Component.space())
                .append(Component.text("[Refuser]", NamedTextColor.RED, TextDecoration.BOLD).clickEvent(ClickEvent.runCommand("/tpdeny"))));
        target.playSound(target.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 1.4f);
        new TeleportRequestMenu(target, requester, here).open(target);
    }

    public void accept(Player target) {
        TeleportRequest request = take(target);
        if (request == null) {
            return;
        }
        Player requester = Bukkit.getPlayer(request.requester());
        if (requester == null) {
            target.sendMessage(Component.text("Le joueur s'est déconnecté.", NamedTextColor.RED));
            return;
        }
        Player traveler = request.here() ? target : requester;
        Player host = request.here() ? requester : target;
        requester.sendMessage(Component.text(target.getName() + " a accepté.", NamedTextColor.GREEN));
        target.sendMessage(Component.text("Demande acceptée.", NamedTextColor.GREEN));
        warmup.start(traveler, () -> host.isOnline() ? host.getLocation() : null, host.getName());
    }

    public void deny(Player target) {
        TeleportRequest request = take(target);
        if (request == null) {
            return;
        }
        target.sendMessage(Component.text("Demande refusée.", NamedTextColor.GRAY));
        Player requester = Bukkit.getPlayer(request.requester());
        if (requester != null) {
            requester.sendMessage(Component.text(target.getName() + " a refusé votre demande.", NamedTextColor.RED));
        }
    }

    private TeleportRequest take(Player target) {
        TeleportRequest request = requests.remove(target.getUniqueId());
        if (request == null || request.expiresAt() < System.currentTimeMillis()) {
            target.sendMessage(Component.text("Aucune demande de téléportation en attente.", NamedTextColor.RED));
            return null;
        }
        return request;
    }
}
