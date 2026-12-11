package com.bixbite.lucky;

import com.bixbite.BixbitePlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Duels en cours et règles du monde Lucky Island : une arène par duel (emplacement libre), une vie, rien ne se
 * casse ni ne se pose hors de son arène en cours, pas de dégâts ni de faim hors combat, pas d'entrée dans le
 * monde sans passer par le mini-jeu, aucune téléportation dans l'arène d'un autre duel.
 */
final class LuckyMatches implements Listener {

    private final BixbitePlugin plugin;
    private final LuckyWorld world;
    private LuckyLobby lobby;
    private final List<LuckyMatch> matches = new ArrayList<>();
    private final Map<UUID, LuckyMatch> byPlayer = new HashMap<>();
    private final BitSet slots = new BitSet();
    private final Set<UUID> teleporting = new HashSet<>();

    LuckyMatches(BixbitePlugin plugin, LuckyWorld world) {
        this.plugin = plugin;
        this.world = world;
    }

    void setLobby(LuckyLobby lobby) {
        this.lobby = lobby;
    }

    LuckyLobby lobby() {
        return lobby;
    }

    LuckyMatch of(Player player) {
        return byPlayer.get(player.getUniqueId());
    }

    boolean inMatch(Player player) {
        return byPlayer.containsKey(player.getUniqueId());
    }

    void start(Player a, Player b) {
        int slot = slots.nextClearBit(0);
        slots.set(slot);
        ArenaBuilder arena = new ArenaBuilder(world.world(), 1000 * (slot + 1), 0, System.nanoTime());
        LuckyMatch match = new LuckyMatch(plugin, this, slot, arena, a, b);
        matches.add(match);
        byPlayer.put(a.getUniqueId(), match);
        byPlayer.put(b.getUniqueId(), match);
        match.start();
    }

    /** Les joueurs ne sont plus liés au duel (retour au lobby). */
    void forget(LuckyMatch match) {
        match.players().forEach(id -> byPlayer.remove(id, match));
    }

    /** L'arène est vidée : l'emplacement est libre. */
    void release(LuckyMatch match) {
        forget(match);
        matches.remove(match);
        slots.clear(match.slot);
    }

    void stopAll() {
        for (LuckyMatch match : new ArrayList<>(matches)) {
            match.abort();
        }
        matches.clear();
        byPlayer.clear();
        slots.clear();
    }

    /** Téléportation voulue par le mini-jeu (passe le contrôle d'entrée). */
    void teleport(Player player, Location to) {
        teleporting.add(player.getUniqueId());
        try {
            player.teleport(to);
        } finally {
            teleporting.remove(player.getUniqueId());
        }
    }

    private boolean canEdit(Player player, Location at) {
        if (player.isOp() && player.getGameMode() == GameMode.CREATIVE) {
            return true;
        }
        LuckyMatch match = of(player);
        return match != null && match.running() && match.arena().contains(at);
    }

    // ------------------------------------------------------------------ combat et fin

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        if (!LuckyWorld.isLucky(victim.getWorld())) {
            return;
        }
        event.getDrops().clear();
        event.setDroppedExp(0);
        event.deathMessage(null);
        LuckyMatch match = of(victim);
        if (match != null && !match.ended()) {
            Player killer = victim.getKiller();
            Component message = Component.text(victim.getName(), NamedTextColor.RED)
                    .append(Component.text(killer != null ? " a été éliminé par " + killer.getName() : " est éliminé", NamedTextColor.GRAY));
            for (UUID id : match.players()) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) {
                    p.sendMessage(message);
                }
            }
            match.eliminate(victim);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        if (LuckyWorld.isLucky(event.getPlayer().getWorld())) {
            event.setRespawnLocation(world.lobbySpawn());
            Bukkit.getScheduler().runTask(plugin, () -> lobby.prepare(event.getPlayer()));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lobby.queue().remove(event.getPlayer());
        LuckyMatch match = of(event.getPlayer());
        if (match != null && !match.ended()) {
            match.eliminate(event.getPlayer());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (LuckyWorld.isLucky(event.getPlayer().getWorld())) {
            Bukkit.getScheduler().runTask(plugin, () -> lobby.enter(event.getPlayer()));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!LuckyWorld.isLucky(player.getWorld()) || !event.hasChangedBlock()) {
            return;
        }
        LuckyMatch match = of(player);
        if (match != null) {
            if (match.running() && event.getTo().getY() < ArenaBuilder.Y - 35 && !player.isDead()) {
                player.setHealth(0); // le vide
            }
        } else if (event.getTo().getY() < LuckyWorld.LOBBY_Y - 30) {
            teleport(player, world.lobbySpawn());
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && LuckyWorld.isLucky(player.getWorld())) {
            LuckyMatch match = of(player);
            if (match == null || !match.running()) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player && LuckyWorld.isLucky(player.getWorld())) {
            LuckyMatch match = of(player);
            if (match == null || !match.running()) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (LuckyWorld.isLucky(event.getBlock().getWorld()) && !canEdit(event.getPlayer(), event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (LuckyWorld.isLucky(event.getBlock().getWorld()) && !canEdit(event.getPlayer(), event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        if (LuckyWorld.isLucky(event.getLocation().getWorld())) {
            event.blockList().removeIf(block -> matches.stream().noneMatch(m -> m.running() && m.arena().contains(block.getLocation())));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (LuckyWorld.isLucky(event.getPlayer().getWorld()) && !inMatch(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        Location to = event.getTo();
        if (!LuckyWorld.isLucky(to.getWorld()) || teleporting.contains(player.getUniqueId())
                || (player.isOp() && player.getGameMode() == GameMode.CREATIVE)) {
            return;
        }
        // depuis l'extérieur, on n'entre que par le lobby du mini-jeu ; jamais dans l'arène d'un autre duel
        boolean entering = !LuckyWorld.isLucky(event.getFrom().getWorld()) && !world.inLobbyArea(to);
        LuckyMatch own = of(player);
        boolean intoOtherArena = matches.stream().anyMatch(m -> m != own && m.arena().contains(to));
        if (entering || intoOtherArena) {
            event.setCancelled(true);
            player.sendMessage(Component.text("Pour jouer à Lucky Island : /lucky", NamedTextColor.RED));
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        if (LuckyWorld.isLucky(player.getWorld()) && !LuckyWorld.isLucky(event.getFrom())) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline() && LuckyWorld.isLucky(player.getWorld()) && !inMatch(player)) {
                    lobby.prepare(player);
                }
            });
        }
        if (LuckyWorld.isLucky(event.getFrom()) && !LuckyWorld.isLucky(player.getWorld())) {
            lobby.queue().remove(player);
            LuckyMatch match = of(player);
            if (match != null && !match.ended()) {
                match.eliminate(player); // fuite du duel (/spawn, /hub...) = défaite
            }
            if (player.getGameMode() == GameMode.ADVENTURE) {
                player.setGameMode(GameMode.SURVIVAL);
            }
            player.getActivePotionEffects().forEach(e -> player.removePotionEffect(e.getType()));
        }
    }

    List<LuckyMatch> all() {
        return new ArrayList<>(matches);
    }
}
