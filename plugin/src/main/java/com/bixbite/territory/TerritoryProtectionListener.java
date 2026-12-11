package com.bixbite.territory;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Faction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Protection des chunks revendiqués : seuls les membres de la faction propriétaire y construisent,
 * cassent, ouvrent des conteneurs ou utilisent des mécanismes. Les zones à capturer sont protégées pour tous.
 * Priorité LOW : les annulations ont lieu avant PointsListener (MONITOR, ignoreCancelled), donc aucun point
 * n'est accordé pour un bloc protégé.
 */
public final class TerritoryProtectionListener implements Listener {

    private static final long DENY_MESSAGE_INTERVAL_MS = 2000L; // anti-spam du message uniquement

    private final BixbitePlugin plugin;
    private final Map<UUID, Long> lastDenyMessage = new HashMap<>();

    public TerritoryProtectionListener(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------------ blocs

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (plugin.getCastleManager() != null && plugin.getCastleManager().ownerOfPlaced(event.getBlock()) != null) {
            return; // le bloc castle se mine partout (raids)
        }
        if (!allowed(event.getPlayer(), event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (plugin.getCastleManager() != null && plugin.getCastleManager().isCastleItem(event.getItemInHand())) {
            return; // le bloc castle se pose partout en survie, territoire ennemi compris
        }
        if (!allowed(event.getPlayer(), event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (block == null) {
            return;
        }
        if (plugin.getCastleManager() != null && plugin.getCastleManager().ownerOfPlaced(block) != null) {
            return; // entrée au château par le bloc castle
        }
        if (event.getAction() == Action.PHYSICAL) {
            // plaques de pression, piétinement des cultures : refus silencieux
            if (!silentAllowed(event.getPlayer(), block.getLocation())) {
                event.setCancelled(true);
            }
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || allowed(event.getPlayer(), block.getLocation())) {
            return;
        }
        // Conteneurs, portes, leviers... refusés. Manger reste possible même en visant un bloc.
        event.setUseInteractedBlock(Event.Result.DENY);
        ItemStack hand = event.getItem();
        if (hand == null || !hand.getType().isEdible()) {
            event.setUseItemInHand(Event.Result.DENY);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        if (!allowed(event.getPlayer(), event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        if (!allowed(event.getPlayer(), event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent event) {
        Player player = event.getPlayer();
        if (player != null && !allowed(player, event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------ entités décoratives

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHangingPlace(HangingPlaceEvent event) {
        Player player = event.getPlayer();
        if (player != null && !allowed(player, event.getEntity().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakByEntityEvent event) {
        Player player = asPlayer(event.getRemover());
        if (player != null && !allowed(player, event.getEntity().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        Entity target = event.getRightClicked();
        if ((target instanceof Hanging || target instanceof ArmorStand)
                && !allowed(event.getPlayer(), target.getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onArmorStand(PlayerArmorStandManipulateEvent event) {
        if (!allowed(event.getPlayer(), event.getRightClicked().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDecorationDamage(EntityDamageByEntityEvent event) {
        Entity victim = event.getEntity();
        if (!(victim instanceof Hanging || victim instanceof ArmorStand)) {
            return;
        }
        Player player = asPlayer(event.getDamager());
        if (player != null && !allowed(player, victim.getLocation())) {
            event.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------ environnement

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        filterExplosion(event.blockList());
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        filterExplosion(event.blockList());
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        String pistonOwner = ownerId(event.getBlock());
        for (Block moved : event.getBlocks()) {
            if (crossesBorder(pistonOwner, moved.getRelative(event.getDirection()))) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        String pistonOwner = ownerId(event.getBlock());
        for (Block moved : event.getBlocks()) {
            if (crossesBorder(pistonOwner, moved)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    /** L'eau et la lave d'un chunk ne coulent pas dans le territoire d'une autre faction. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onLiquidFlow(BlockFromToEvent event) {
        Block from = event.getBlock();
        Block to = event.getToBlock();
        if ((from.getX() >> 4) == (to.getX() >> 4) && (from.getZ() >> 4) == (to.getZ() >> 4)) {
            return; // même chunk : cas de loin le plus fréquent, aucune recherche
        }
        if (crossesBorder(ownerId(from), to)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastDenyMessage.remove(event.getPlayer().getUniqueId());
    }

    // ------------------------------------------------------------------ outils

    /** Vérifie l'accès et prévient le joueur en cas de refus. */
    private boolean allowed(Player player, Location location) {
        if (silentAllowed(player, location)) {
            return true;
        }
        long now = System.currentTimeMillis();
        Long last = lastDenyMessage.get(player.getUniqueId());
        if (last == null || now - last >= DENY_MESSAGE_INTERVAL_MS) {
            lastDenyMessage.put(player.getUniqueId(), now);
            player.sendActionBar(denyMessage(location));
            com.bixbite.cosmetic.PackSounds.DENY.play(player, 0.6f, 1f);
        }
        return false;
    }

    private boolean silentAllowed(Player player, Location location) {
        ClaimManager claims = plugin.getClaimManager();
        if (claims.hasBypass(player)) {
            return true;
        }
        if (plugin.getZoneManager() != null && plugin.getZoneManager().isProtected(location)) {
            return false;
        }
        return claims.canBuild(player, location);
    }

    private Component denyMessage(Location location) {
        if (plugin.getZoneManager() != null && plugin.getZoneManager().isProtected(location)) {
            return Component.text("Zone à capturer : construction interdite.", NamedTextColor.RED);
        }
        Faction owner = plugin.getClaimManager().ownerAt(location);
        String name = owner != null ? owner.displayName() : "une autre faction";
        return Component.text("Territoire de ", NamedTextColor.RED)
                .append(Component.text(name, owner != null ? owner.parseColor() : NamedTextColor.RED))
                .append(Component.text(" : action impossible.", NamedTextColor.RED));
    }

    private void filterExplosion(List<Block> blocks) {
        if (!plugin.getConfig().getBoolean("territory.explosion-protection", true)) {
            return;
        }
        blocks.removeIf(block -> plugin.getClaimManager().ownerAt(block) != null
                || (plugin.getZoneManager() != null && plugin.getZoneManager().isProtected(block.getLocation())));
    }

    private String ownerId(Block block) {
        Faction owner = plugin.getClaimManager().ownerAt(block);
        return owner != null ? owner.id() : null;
    }

    /** Un bloc qui arrive dans (ou quitte) le territoire d'une autre faction que celle de la source. */
    private boolean crossesBorder(String sourceOwner, Block target) {
        String targetOwner = ownerId(target);
        return targetOwner != null && !Objects.equals(sourceOwner, targetOwner);
    }

    private static Player asPlayer(Entity entity) {
        if (entity instanceof Player player) {
            return player;
        }
        if (entity instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }
}
