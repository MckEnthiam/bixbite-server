package com.bixbite.lobby;

import com.bixbite.BixbitePlugin;
import com.bixbite.territory.ClaimManager;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;

/**
 * Règles du lobby : rien ne se casse ni ne se pose (sauf bypass en créatif), aucun dégât, pas de faim,
 * chute dans le vide = retour au point d'arrivée, portail = passage vers la survie, stations cliquables.
 * Hors du lobby : mémorise la dernière position dans le monde survie ; à chaque connexion, le joueur arrive au hub.
 */
public final class LobbyListener implements Listener {

    private final BixbitePlugin plugin;
    private final LobbyWorld lobby;
    private final LobbyHotbar hotbar;

    public LobbyListener(BixbitePlugin plugin, LobbyWorld lobby) {
        this.plugin = plugin;
        this.lobby = lobby;
        this.hotbar = new LobbyHotbar(plugin);
    }

    @EventHandler
    public void onWorldChange(org.bukkit.event.player.PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        if (inLobby(player)) {
            hotbar.enter(player);
        } else if (com.bixbite.lucky.LuckyWorld.isLucky(player.getWorld())) {
            hotbar.stashForMinigame(player); // Lucky Island : inventaire de jeu, la survie reste de côté
        } else if (lobby.isLobby(event.getFrom()) || com.bixbite.lucky.LuckyWorld.isLucky(event.getFrom())) {
            hotbar.leave(player);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(org.bukkit.event.inventory.InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player && inLobby(player) && !canBuild(player)
                && event.getClickedInventory() == player.getInventory()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwapHands(org.bukkit.event.player.PlayerSwapHandItemsEvent event) {
        if (inLobby(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    private boolean inLobby(Player player) {
        return lobby.isLobby(player.getWorld());
    }

    private boolean canBuild(Player player) {
        return player.hasPermission(ClaimManager.BYPASS_PERMISSION) && player.getGameMode() == org.bukkit.GameMode.CREATIVE;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (lobby.world() != null && !inLobby(player)) {
            // à chaque connexion : le hub ; la position en survie est mémorisée par onTeleport
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline() && !inLobby(player)) {
                    player.teleport(lobby.spawn());
                }
            });
        } else if (inLobby(player)) {
            hotbar.enter(player); // met de côté ce qu'il porte s'il n'y a rien de côté, puis pose la barre
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        // seule une position du monde survie est mémorisée (pas Lucky Island, ni le monde castle)
        if (event.getTo() != null && lobby.isLobby(event.getTo().getWorld())
                && event.getFrom().getWorld() != null && event.getFrom().getWorld().equals(SurvivalGate.survivalWorld())) {
            plugin.getFactionManager().getOrCreatePlayerData(event.getPlayer().getUniqueId(), event.getPlayer().getName())
                    .setSurvivalLocation(SurvivalGate.format(event.getFrom()));
            plugin.getSaveScheduler().markDirty();
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!inLobby(player) || !event.hasChangedBlock()) {
            return;
        }
        if (event.getTo().getY() < LobbyBuilder.FLOOR - 30) {
            player.teleport(lobby.spawn());
            return;
        }
        Block block = event.getTo().getBlock();
        if (block.getType() == Material.NETHER_PORTAL || block.getRelative(0, 1, 0).getType() == Material.NETHER_PORTAL) {
            SurvivalGate.send(player);
        }
    }

    @EventHandler
    public void onPortal(PlayerPortalEvent event) {
        if (inLobby(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityPortal(EntityPortalEvent event) {
        if (lobby.isLobby(event.getEntity().getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent event) {
        if (com.bixbite.auth.AuthManager.locked(event.getPlayer())) {
            return;
        }
        if (!inLobby(event.getPlayer())) {
            return;
        }
        LobbyHotbar.Entry entry = hotbar.entryOf(event.getItem());
        if (entry != null && event.getHand() == EquipmentSlot.HAND
                && (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK)) {
            event.setCancelled(true);
            hotbar.use(event.getPlayer(), entry);
            return;
        }
        if (canBuild(event.getPlayer())) {
            return;
        }
        Block block = event.getClickedBlock();
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && block != null && event.getHand() == EquipmentSlot.HAND) {
            LobbyStation station = LobbyStation.at(block.getX(), block.getY(), block.getZ());
            if (station != null) {
                event.setCancelled(true);
                event.getPlayer().performCommand(station.command());
                return;
            }
        }
        if (event.getAction() != Action.LEFT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_AIR) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (inLobby(event.getPlayer()) && !canBuild(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (inLobby(event.getPlayer()) && !canBuild(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (inLobby(event.getPlayer()) && !canBuild(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (lobby.isLobby(event.getEntity().getWorld()) && event.getEntity() instanceof Player) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent event) {
        if (lobby.isLobby(event.getEntity().getWorld())) {
            event.setCancelled(true);
        }
    }
}
