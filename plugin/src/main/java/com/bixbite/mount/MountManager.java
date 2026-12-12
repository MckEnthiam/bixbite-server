package com.bixbite.mount;

import com.bixbite.BixbitePlugin;
import com.bixbite.cosmetic.PackSounds;
import com.bixbite.model.Faction;
import com.bixbite.model.PlayerData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Horse;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Montures : une à la fois par joueur, invoquée sous lui (monde survie et monde castle, hors combat), invulnérable,
 * réservée à son maître (personne d'autre ne monte, n'ouvre son inventaire, ne la nourrit ni ne l'attache). Elle
 * disparaît dans un nuage quand il en descend, meurt, change de monde ou se déconnecte. Entité non persistante.
 */
public final class MountManager implements Listener {

    private final BixbitePlugin plugin;
    private final NamespacedKey ownerKey;
    private final Map<UUID, Entity> active = new HashMap<>();
    private BukkitTask task;

    public MountManager(BixbitePlugin plugin) {
        this.plugin = plugin;
        this.ownerKey = new NamespacedKey(plugin, "mount_owner");
    }

    public void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        plugin.getPlayerLevels().setUnlocks(this::unlocksAt);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::trails, 20L, 3L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
        }
        active.values().forEach(Entity::remove);
        active.clear();
    }

    // ------------------------------------------------------------------ choix et invocation

    boolean unlocked(Player player, MountType type) {
        return plugin.getPlayerLevels().level(player) >= type.level;
    }

    MountType favorite(Player player) {
        return MountType.byName(data(player).mount());
    }

    void setFavorite(Player player, MountType type) {
        data(player).setMount(type.name());
        plugin.getSaveScheduler().markDirty();
    }

    boolean hasActive(Player player) {
        Entity mount = active.get(player.getUniqueId());
        return mount != null && mount.isValid();
    }

    /** Invoque la monture (et la retient comme favorite). Renvoie un message d'erreur, ou null si c'est fait. */
    String summon(Player player, MountType type) {
        if (!unlocked(player, type)) {
            return "Monture débloquée au niveau " + type.level + ".";
        }
        if (!allowedWorld(player.getWorld())) {
            return "Les montures s'appellent dans le monde survie et le monde castle.";
        }
        com.bixbite.pvp.CombatTagManager combat = plugin.getCombatTagManager();
        if (combat != null && combat.isTagged(player)) {
            return "Pas de monture en combat (encore " + combat.secondsLeft(player) + " s).";
        }
        if (type.waterOnly() && !player.isInWater()) {
            return "Le nautile s'appelle dans l'eau.";
        }
        if (player.isInsideVehicle()) {
            player.leaveVehicle();
        }
        dismiss(player);
        setFavorite(player, type);
        Location at = player.getLocation();
        Entity mount = at.getWorld().spawnEntity(at, type.entity, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.CUSTOM,
                entity -> prepare(entity, player, type));
        active.put(player.getUniqueId(), mount);
        mount.addPassenger(player);
        at.getWorld().spawnParticle(Particle.CLOUD, at.clone().add(0, 1, 0), 25, 0.6, 0.6, 0.6, 0.05);
        at.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, at.clone().add(0, 1.2, 0), 15, 0.4, 0.5, 0.4, 0.2);
        at.getWorld().playSound(at, Sound.ENTITY_HORSE_SADDLE, 1f, 1f);
        PackSounds.PORTAL.play(player, 0.5f, 1.6f);
        player.sendActionBar(Component.text(type.label + " - descendez pour la renvoyer", NamedTextColor.GOLD));
        return null;
    }

    private void prepare(Entity entity, Player owner, MountType type) {
        entity.setPersistent(false);
        entity.setInvulnerable(true);
        entity.setSilent(false);
        entity.getPersistentDataContainer().set(ownerKey, PersistentDataType.STRING, owner.getUniqueId().toString());
        entity.customName(Component.text(owner.getName() + " - " + type.label, NamedTextColor.GOLD));
        entity.setCustomNameVisible(false);
        if (entity instanceof org.bukkit.entity.Ageable ageable) {
            ageable.setAdult();
        }
        if (entity instanceof Tameable tameable) {
            tameable.setOwner(owner);
            tameable.setTamed(true);
        }
        if (entity instanceof Horse horse && type.color != null) {
            horse.setColor(type.color);
            horse.setStyle(type == MountType.BIXBITE ? Horse.Style.NONE : Horse.Style.WHITE_DOTS);
        }
        if (entity instanceof LivingEntity living) {
            living.setRemoveWhenFarAway(false);
            if (living.getEquipment() != null) {
                if (!(entity instanceof org.bukkit.entity.HappyGhast)) {
                    living.getEquipment().setItem(EquipmentSlot.SADDLE, new ItemStack(Material.SADDLE));
                }
                if (type.armor != null) {
                    living.getEquipment().setItem(EquipmentSlot.BODY, armor(owner, type));
                } else if (entity instanceof org.bukkit.entity.HappyGhast) {
                    living.getEquipment().setItem(EquipmentSlot.BODY, new ItemStack(harness(owner)));
                }
            }
            set(living, Attribute.MOVEMENT_SPEED, type.speed);
            set(living, Attribute.JUMP_STRENGTH, type.jump);
            set(living, Attribute.STEP_HEIGHT, 1.1);
        }
        if (entity instanceof AbstractHorse horse) {
            horse.setDomestication(horse.getMaxDomestication());
        }
    }

    private ItemStack armor(Player owner, MountType type) {
        ItemStack item = new ItemStack(type.armor);
        if (item.getItemMeta() instanceof LeatherArmorMeta meta) {
            meta.setColor(type == MountType.BIXBITE ? Color.fromRGB(0xAA0000) : factionColor(owner));
            item.setItemMeta(meta);
        }
        return item;
    }

    private Material harness(Player owner) {
        Material harness = com.bixbite.cosmetic.border.DyePalette.material(factionColor(owner), "_HARNESS");
        return harness != null ? harness : Material.WHITE_HARNESS;
    }

    private Color factionColor(Player owner) {
        Faction faction = plugin.getFactionManager().getFactionOf(owner.getUniqueId());
        return faction != null ? Color.fromRGB(faction.parseColor().value()) : Color.WHITE;
    }

    private static void set(LivingEntity entity, Attribute attribute, double value) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null && value > 0) {
            instance.setBaseValue(value);
        }
    }

    /** Renvoie la monture active du joueur, dans un nuage. */
    void dismiss(Player player) {
        Entity mount = active.remove(player.getUniqueId());
        if (mount != null && mount.isValid()) {
            Location at = mount.getLocation();
            mount.eject();
            mount.remove();
            at.getWorld().spawnParticle(Particle.CLOUD, at.clone().add(0, 1, 0), 20, 0.5, 0.5, 0.5, 0.04);
            at.getWorld().playSound(at, Sound.ENTITY_ITEM_PICKUP, 0.7f, 0.6f);
        }
    }

    private boolean allowedWorld(World world) {
        if (world.equals(com.bixbite.lobby.SurvivalGate.survivalWorld())) {
            return true;
        }
        com.bixbite.castle.CastleManager castles = plugin.getCastleManager();
        return castles != null && castles.isCastleWorld(world);
    }

    private UUID ownerOf(Entity entity) {
        String value = entity.getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
        try {
            return value != null ? UUID.fromString(value) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private PlayerData data(Player player) {
        return plugin.getFactionManager().getOrCreatePlayerData(player.getUniqueId(), player.getName());
    }

    /** Message de déblocage pour un niveau, ou null. */
    private Component unlocksAt(int level) {
        for (MountType type : MountType.values()) {
            if (type.level == level) {
                return Component.text("Nouvelle monture débloquée : ", NamedTextColor.GOLD)
                        .append(Component.text(type.label, NamedTextColor.YELLOW))
                        .append(Component.text(" (/monture)", NamedTextColor.GRAY));
            }
        }
        return null;
    }

    /** Traînées : braises pour la netherite, poussière rouge pour le coursier de Bixbite. */
    private void trails() {
        for (Map.Entry<UUID, Entity> entry : active.entrySet()) {
            Entity mount = entry.getValue();
            if (!mount.isValid() || mount.getPassengers().isEmpty() || mount.getVelocity().lengthSquared() < 0.002) {
                continue;
            }
            Location at = mount.getLocation().add(0, 0.4, 0);
            String name = mount.getPersistentDataContainer().has(ownerKey) ? typeOf(mount) : null;
            if ("NETHERITE".equals(name)) {
                at.getWorld().spawnParticle(Particle.FLAME, at, 3, 0.3, 0.1, 0.3, 0.01);
            } else if ("BIXBITE".equals(name)) {
                at.getWorld().spawnParticle(Particle.DUST, at, 6, 0.35, 0.2, 0.35, 0, new Particle.DustOptions(Color.fromRGB(0xCC1010), 1.3f));
            }
        }
    }

    private String typeOf(Entity mount) {
        UUID owner = ownerOf(mount);
        Player player = owner != null ? Bukkit.getPlayer(owner) : null;
        MountType type = player != null ? favorite(player) : null;
        return type != null ? type.name() : null;
    }

    // ------------------------------------------------------------------ règles

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDismount(EntityDismountEvent event) {
        if (event.getEntity() instanceof Player player && ownerOf(event.getDismounted()) != null) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                Entity mount = active.get(player.getUniqueId());
                if (mount != null && mount.equals(event.getDismounted()) && !mount.getPassengers().contains(player)) {
                    dismiss(player);
                }
            });
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMount(EntityMountEvent event) {
        UUID owner = ownerOf(event.getMount());
        if (owner != null && !owner.equals(event.getEntity().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEntityEvent event) {
        UUID owner = ownerOf(event.getRightClicked());
        if (owner == null) {
            return;
        }
        event.setCancelled(true); // ni nourriture, ni reproduction, ni inventaire
        if (owner.equals(event.getPlayer().getUniqueId()) && !event.getRightClicked().getPassengers().contains(event.getPlayer())) {
            event.getRightClicked().addPassenger(event.getPlayer());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventory(InventoryOpenEvent event) {
        if (event.getInventory().getHolder() instanceof Entity entity && ownerOf(entity) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onLeash(PlayerLeashEntityEvent event) {
        if (ownerOf(event.getEntity()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (ownerOf(event.getEntity()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onMountDeath(EntityDeathEvent event) {
        if (ownerOf(event.getEntity()) != null) {
            event.getDrops().clear();
            event.setDroppedExp(0);
        }
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        dismiss(event.getEntity());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        dismiss(event.getPlayer());
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        dismiss(event.getPlayer());
    }

    /** Montures restées dans un chunk (arrêt brutal) : retirées au chargement. */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (ownerOf(entity) != null && !active.containsValue(entity)) {
                entity.remove();
            }
        }
    }
}
