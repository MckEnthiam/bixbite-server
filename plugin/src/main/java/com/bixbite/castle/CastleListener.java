package com.bixbite.castle;

import com.bixbite.BixbitePlugin;
import com.bixbite.cosmetic.PackSounds;
import com.bixbite.cosmetic.TitleFont;
import com.bixbite.lobby.SurvivalGate;
import com.bixbite.model.Faction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.Set;

/**
 * Règles du bloc castle : pose uniquement en survie (même en territoire ennemi), clic droit = entrer au château,
 * minage par une autre faction = vol notifié, objet détruit (lave, disparition, vide) = révocable. Insensible aux
 * explosions et aux pistons. Station « Sortie » des châteaux.
 */
final class CastleListener implements Listener {

    private static final Set<EntityRemoveEvent.Cause> DESTROYED = Set.of(EntityRemoveEvent.Cause.DEATH,
            EntityRemoveEvent.Cause.DESPAWN, EntityRemoveEvent.Cause.OUT_OF_WORLD, EntityRemoveEvent.Cause.EXPLODE);

    private final BixbitePlugin plugin;
    private final CastleManager castles;

    CastleListener(BixbitePlugin plugin, CastleManager castles) {
        this.plugin = plugin;
        this.castles = castles;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        CastleItem.Tag tag = castles.items().read(event.getItemInHand());
        if (tag == null) {
            return;
        }
        Player player = event.getPlayer();
        Faction owner = plugin.getFactionManager().getFaction(tag.factionId());
        if (owner == null || owner.castleToken() == null || owner.castleToken() != tag.token()) {
            event.setCancelled(true);
            player.getInventory().setItem(event.getHand(), null);
            player.getWorld().spawnParticle(Particle.LARGE_SMOKE, event.getBlock().getLocation().add(0.5, 0.5, 0.5), 20, 0.3, 0.3, 0.3, 0.02);
            player.sendMessage(Component.text(owner == null ? "Ce château n'existe plus : le bloc tombe en poussière."
                    : "Ce bloc castle a été révoqué : il tombe en poussière.", NamedTextColor.RED));
            PackSounds.DENY.play(player, 0.8f, 1f);
            return;
        }
        if (!event.getBlock().getWorld().equals(SurvivalGate.survivalWorld())) {
            event.setCancelled(true);
            player.sendMessage(Component.text("Le bloc castle se pose uniquement dans le monde survie.", NamedTextColor.RED));
            PackSounds.DENY.play(player, 0.8f, 1f);
            return;
        }
        owner.setCastleBlock(CastleManager.format(event.getBlock()));
        owner.setCastleDestroyed(false);
        plugin.getSaveScheduler().markDirty();
        Location at = event.getBlock().getLocation().add(0.5, 1, 0.5);
        at.getWorld().spawnParticle(Particle.REVERSE_PORTAL, at, 60, 0.4, 0.8, 0.4, 0.05);
        for (Player near : at.getNearbyPlayers(24)) {
            PackSounds.PORTAL.playAt(near, at, 1f, 1f);
        }
        player.sendMessage(Component.text("Bloc castle posé : il mène au château de " + owner.displayName() + ".", NamedTextColor.GREEN));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Faction owner = castles.ownerOfPlaced(event.getBlock());
        if (owner == null) {
            return;
        }
        Player breaker = event.getPlayer();
        event.setDropItems(false);
        owner.setCastleBlock(null);
        plugin.getSaveScheduler().markDirty();
        Location at = event.getBlock().getLocation().add(0.5, 0.5, 0.5);
        if (owner.castleToken() != null) {
            at.getWorld().dropItemNaturally(at, castles.items().create(owner, owner.castleToken()));
        }
        castles.aura().forget(owner.id());
        Faction thief = plugin.getFactionManager().getFactionOf(breaker.getUniqueId());
        if (thief != null && thief.id().equals(owner.id())) {
            return;
        }
        breaker.sendMessage(Component.text("Vous avez volé le bloc castle de " + owner.displayName() + " !", NamedTextColor.GOLD));
        Component who = Component.text(breaker.getName() + (thief != null ? " (" + thief.displayName() + ")" : ""), NamedTextColor.GOLD);
        for (Player member : Bukkit.getOnlinePlayers()) {
            Faction f = plugin.getFactionManager().getFactionOf(member.getUniqueId());
            if (f == null || !f.id().equals(owner.id())) {
                continue;
            }
            PackSounds.ALARM.play(member, 1f, 1f);
            TitleFont.showTitle(member, Title.title(Component.text("BLOC CASTLE VOLÉ", NamedTextColor.DARK_RED),
                    Component.text("par ", NamedTextColor.GRAY).append(who),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(3), Duration.ofMillis(800))));
            member.sendMessage(Component.text("Alerte : ", NamedTextColor.DARK_RED).append(who)
                    .append(Component.text(" a miné votre bloc castle en " + at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ()
                            + ". Impossible de le révoquer tant qu'il est entre ses mains.", NamedTextColor.RED)));
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (com.bixbite.auth.AuthManager.locked(event.getPlayer())) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block == null || event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Faction owner = castles.ownerOfPlaced(block);
        if (owner != null) {
            event.setCancelled(true);
            castles.enter(event.getPlayer(), owner, block);
        } else if (castles.isExit(block)) {
            event.setCancelled(true);
            castles.exit(event.getPlayer());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(block -> castles.ownerOfPlaced(block) != null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(block -> castles.ownerOfPlaced(block) != null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(block -> castles.ownerOfPlaced(block) != null)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(block -> castles.ownerOfPlaced(block) != null)) {
            event.setCancelled(true);
        }
    }

    /** Objet détruit (lave, feu, cactus, disparition, vide, explosion) : la faction pourra révoquer. */
    @EventHandler
    public void onItemRemoved(EntityRemoveEvent event) {
        if (!(event.getEntity() instanceof Item item) || !DESTROYED.contains(event.getCause())) {
            return;
        }
        ItemStack stack = item.getItemStack();
        CastleItem.Tag tag = castles.items().read(stack);
        if (tag == null) {
            return;
        }
        Faction owner = plugin.getFactionManager().getFaction(tag.factionId());
        if (owner == null || owner.castleToken() == null || owner.castleToken() != tag.token()) {
            return;
        }
        owner.setCastleDestroyed(true);
        plugin.getSaveScheduler().markDirty();
        for (Player member : Bukkit.getOnlinePlayers()) {
            Faction f = plugin.getFactionManager().getFactionOf(member.getUniqueId());
            if (f != null && f.id().equals(owner.id())) {
                member.sendMessage(Component.text("Votre bloc castle a été détruit. Le chef peut faire /cblock revoque puis /cblock get.", NamedTextColor.GOLD));
            }
        }
    }

    /** Aucun mob dans le monde castle, sauf ceux qu'un joueur fait apparaître (œuf, commande) ou qui naissent d'un œuf. */
    @EventHandler(ignoreCancelled = true)
    public void onCreatureSpawn(org.bukkit.event.entity.CreatureSpawnEvent event) {
        if (!castles.isCastleWorld(event.getLocation().getWorld())) {
            return;
        }
        switch (event.getSpawnReason()) {
            case SPAWNER_EGG, COMMAND, CUSTOM, EGG, BREEDING, DISPENSE_EGG, BUILD_IRONGOLEM, BUILD_SNOWMAN, BUILD_WITHER ->
                    event.getEntity().addScoreboardTag(ALLOWED);
            default -> event.setCancelled(true);
        }
    }

    private static final String ALLOWED = "bixbite_castle_mob";

    /** Mobs du monde castle qui ne viennent pas d'un joueur (générés avant cette règle) : retirés au chargement. */
    @EventHandler
    public void onEntitiesLoad(org.bukkit.event.world.EntitiesLoadEvent event) {
        if (!castles.isCastleWorld(event.getWorld())) {
            return;
        }
        for (org.bukkit.entity.Entity entity : event.getEntities()) {
            if (entity instanceof org.bukkit.entity.Mob && !entity.getScoreboardTags().contains(ALLOWED) && entity.customName() == null
                    && !(entity instanceof org.bukkit.entity.Tameable t && t.isTamed())) {
                entity.remove();
            }
        }
    }
}
