package com.bixbite.bounty;

import com.bixbite.BixbitePlugin;
import com.bixbite.storage.JsonFile;
import com.google.gson.reflect.TypeToken;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Primes : un joueur paie des Bixbite physiques pour mettre une prime sur la tête d'un autre.
 * Celui qui tue la cible empoche la prime en Bixbite physiques (au sol si l'inventaire est plein).
 * Les primes se cumulent et sont persistées dans bounties.json.
 */
public final class BountyManager implements Listener {

    private final BixbitePlugin plugin;
    private final JsonFile<Map<String, Long>> file;
    private final Map<UUID, Long> bounties = new HashMap<>();

    public BountyManager(BixbitePlugin plugin) {
        this.plugin = plugin;
        this.file = new JsonFile<>(plugin, "bounties.json", new TypeToken<Map<String, Long>>() {}.getType());
    }

    public void load() {
        bounties.clear();
        for (Map.Entry<String, Long> entry : file.load(HashMap::new).entrySet()) {
            try {
                if (entry.getValue() != null && entry.getValue() > 0) {
                    bounties.put(UUID.fromString(entry.getKey()), entry.getValue());
                }
            } catch (IllegalArgumentException ignored) {
                // clé illisible : ignorée
            }
        }
    }

    public void saveAsync() {
        file.saveAsync(snapshot());
    }

    public void saveSync() {
        file.saveSync(snapshot());
    }

    public long bountyOn(UUID playerId) {
        return bounties.getOrDefault(playerId, 0L);
    }

    /** Primes triées de la plus forte à la plus faible. */
    public List<Map.Entry<UUID, Long>> ranking() {
        return bounties.entrySet().stream()
                .sorted(Map.Entry.<UUID, Long>comparingByValue().reversed())
                .toList();
    }

    /** Ajoute une prime payée par le joueur (Bixbite physiques retirés de son inventaire). */
    public boolean place(Player payer, UUID target, String targetName, int amount) {
        if (amount <= 0 || !plugin.getCurrency().take(payer, amount)) {
            return false;
        }
        long total = bounties.merge(target, (long) amount, Long::sum);
        saveAsync();
        Component message = Component.text(payer.getName(), NamedTextColor.WHITE)
                .append(Component.text(" met " + amount + " Bixbite sur la tête de ", NamedTextColor.GOLD))
                .append(Component.text(targetName, NamedTextColor.RED))
                .append(Component.text(" (prime totale : " + total + ").", NamedTextColor.GOLD));
        Bukkit.getOnlinePlayers().forEach(p -> p.sendMessage(message));
        return true;
    }

    /** Retire une prime sans la payer (commande admin) ; renvoie le montant retiré. */
    public long clear(UUID target) {
        Long removed = bounties.remove(target);
        if (removed != null) {
            saveAsync();
        }
        return removed != null ? removed : 0L;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        if (com.bixbite.lucky.LuckyWorld.isLucky(event.getEntity().getWorld())) {
            return; // mini-jeu Lucky Island : hors économie et règles de survie
        }
        Player victim = event.getPlayer();
        Player killer = victim.getKiller();
        if (killer == null || killer.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }
        Long amount = bounties.remove(victim.getUniqueId());
        if (amount == null || amount <= 0) {
            return;
        }
        saveAsync();
        plugin.getCurrency().giveOrDrop(killer, amount);
        plugin.getTitleManager().unlock(killer.getUniqueId(), com.bixbite.title.PlayerTitle.BOUNTY_HUNTER);
        Component message = Component.text(killer.getName(), NamedTextColor.WHITE)
                .append(Component.text(" empoche la prime de " + amount + " Bixbite sur ", NamedTextColor.GOLD))
                .append(Component.text(victim.getName(), NamedTextColor.RED))
                .append(Component.text(" !", NamedTextColor.GOLD));
        Bukkit.getOnlinePlayers().forEach(p -> p.sendMessage(message));
    }

    private Map<String, Long> snapshot() {
        Map<String, Long> copy = new HashMap<>();
        bounties.forEach((id, value) -> copy.put(id.toString(), value));
        return copy;
    }
}
