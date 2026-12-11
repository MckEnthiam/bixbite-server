package com.bixbite.event;

import com.bixbite.BixbitePlugin;
import com.bixbite.points.PointsReason;
import com.bixbite.title.PlayerTitle;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Boss mondial : une fois par semaine de jeu, quand il reste boss.spawn-at-remaining-minutes, un monstre renforcé
 * apparaît en surface autour du spawn. Les points boss.points-pool sont partagés au prorata des dégâts,
 * le coup final rapporte des Bixbite physiques. Il disparaît après boss.lifetime-minutes s'il n'est pas tué.
 * Non persisté : un boss vivant à l'arrêt du serveur est retiré.
 */
public final class WorldBossManager implements Listener {

    private final BixbitePlugin plugin;
    private final Map<UUID, Double> damage = new HashMap<>();
    private final BossBar bar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.RED, BossBar.Overlay.NOTCHED_10);
    private BukkitTask task;
    private LivingEntity boss;
    private long despawnAt;
    private int lastSpawnWeek = -1;

    public WorldBossManager(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stopTask();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    /** Arrêt du plugin : le boss vivant est retiré, la barre masquée. */
    public void stop() {
        stopTask();
        removeBoss();
    }

    private void stopTask() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    public boolean isAlive() {
        return boss != null && boss.isValid() && !boss.isDead();
    }

    private void tick() {
        if (isAlive()) {
            updateBar();
            BossLook.aura(boss);
            if (System.currentTimeMillis() >= despawnAt) {
                broadcast(Component.text("Le boss mondial s'est retiré, personne ne l'a vaincu.", NamedTextColor.GRAY));
                removeBoss();
            }
            return;
        }
        if (boss != null) {
            removeBoss(); // entité disparue sans mort (chunk déchargé, commande vanilla...)
        }
        if (!plugin.getConfig().getBoolean("boss.enabled", true) || plugin.getWeekManager() == null) {
            return;
        }
        int week = plugin.getWeekManager().getState().weekNumber();
        long remainingMinutes = plugin.getWeekManager().getRemainingMillis() / 60_000L;
        long spawnAt = plugin.getConfig().getLong("boss.spawn-at-remaining-minutes", 15L);
        if (week != lastSpawnWeek && remainingMinutes < spawnAt
                && Bukkit.getOnlinePlayers().size() >= plugin.getConfig().getInt("boss.min-players", 2)) {
            lastSpawnWeek = week;
            spawn();
        }
    }

    /** Fait apparaître le boss maintenant ; renvoie sa position ou null. */
    public Location spawn() {
        if (isAlive()) {
            return boss.getLocation();
        }
        World world = SurfaceFinder.world(plugin, "boss.world");
        if (world == null) {
            return null;
        }
        Block spot = SurfaceFinder.randomSurface(plugin, world, plugin.getConfig().getInt("boss.radius", 300));
        if (spot == null) {
            plugin.getLogger().warning("Boss mondial annulé : aucun emplacement libre trouvé.");
            return null;
        }
        EntityType type = entityType();
        Location location = spot.getLocation().add(0.5, 0, 0.5);
        Entity entity = world.spawnEntity(location, type);
        if (!(entity instanceof LivingEntity living)) {
            entity.remove();
            return null;
        }
        configure(living);
        boss = living;
        damage.clear();
        despawnAt = System.currentTimeMillis() + Math.max(1L, plugin.getConfig().getLong("boss.lifetime-minutes", 10L)) * 60_000L;
        for (Player player : Bukkit.getOnlinePlayers()) {
            bar.addViewer(player);
        }
        updateBar();
        broadcast(Component.text("Boss mondial ! ", NamedTextColor.DARK_RED, TextDecoration.BOLD)
                .append(Component.text(bossName() + " est apparu en x " + location.getBlockX() + ", z " + location.getBlockZ()
                        + " (" + world.getName() + ").", NamedTextColor.RED).decoration(TextDecoration.BOLD, false)));
        Bukkit.getOnlinePlayers().forEach(p -> com.bixbite.cosmetic.PackSounds.BOSS_ROAR.play(p, 0.8f, 1.0f));
        return location;
    }

    /** Retire le boss sans récompense (commande admin, fin de vie, arrêt). */
    public void removeBoss() {
        if (boss != null && boss.isValid()) {
            boss.remove();
        }
        boss = null;
        damage.clear();
        for (Player player : Bukkit.getOnlinePlayers()) {
            bar.removeViewer(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (boss == null || !event.getEntity().getUniqueId().equals(boss.getUniqueId())) {
            return;
        }
        Player player = asPlayer(event.getDamager());
        if (player != null) {
            damage.merge(player.getUniqueId(), event.getFinalDamage(), Double::sum);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(EntityDeathEvent event) {
        if (boss == null || !event.getEntity().getUniqueId().equals(boss.getUniqueId())) {
            return;
        }
        event.getDrops().clear();
        event.setDroppedExp(plugin.getConfig().getInt("boss.experience", 500));
        Player killer = event.getEntity().getKiller();
        reward(killer);
        boss = null;
        damage.clear();
        for (Player player : Bukkit.getOnlinePlayers()) {
            bar.removeViewer(player);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (isAlive()) {
            bar.addViewer(event.getPlayer());
        }
    }

    private void reward(Player killer) {
        double total = damage.values().stream().mapToDouble(Double::doubleValue).sum();
        int pool = plugin.getConfig().getInt("boss.points-pool", 300);
        List<Map.Entry<UUID, Double>> ranking = damage.entrySet().stream()
                .sorted(Map.Entry.<UUID, Double>comparingByValue().reversed()).toList();
        if (total > 0) {
            for (Map.Entry<UUID, Double> entry : ranking) {
                int share = (int) Math.round(pool * entry.getValue() / total);
                if (share > 0 && plugin.getFactionManager().getPlayerData(entry.getKey()) != null) {
                    plugin.getPointsManager().award(entry.getKey(), share, PointsReason.WORLD_BOSS);
                }
            }
        }
        if (killer != null) {
            plugin.getCurrency().giveOrDrop(killer, Math.max(0, plugin.getConfig().getInt("boss.kill-bixbite", 30)));
            plugin.getTitleManager().unlock(killer.getUniqueId(), PlayerTitle.BOSS_SLAYER);
        }
        broadcast(Component.text(bossName() + " est vaincu" + (killer != null ? " par " + killer.getName() : "") + " !",
                NamedTextColor.GOLD, TextDecoration.BOLD));
        for (int i = 0; i < Math.min(3, ranking.size()); i++) {
            var data = plugin.getFactionManager().getPlayerData(ranking.get(i).getKey());
            String name = data != null ? data.lastKnownName() : "?";
            broadcast(Component.text((i + 1) + ". " + name + " : " + Math.round(ranking.get(i).getValue()) + " dégâts", NamedTextColor.YELLOW));
        }
    }

    private void configure(LivingEntity living) {
        double health = Math.max(20.0, plugin.getConfig().getDouble("boss.health", 300.0));
        AttributeInstance maxHealth = living.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(health);
            living.setHealth(health);
        }
        AttributeInstance attack = living.getAttribute(Attribute.ATTACK_DAMAGE);
        if (attack != null) {
            attack.setBaseValue(attack.getBaseValue() * Math.max(1.0, plugin.getConfig().getDouble("boss.damage-multiplier", 2.0)));
        }
        AttributeInstance knockback = living.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
        if (knockback != null) {
            knockback.setBaseValue(0.8);
        }
        living.customName(Component.text(bossName(), NamedTextColor.DARK_RED, TextDecoration.BOLD));
        living.setCustomNameVisible(true);
        living.setRemoveWhenFarAway(false);
        living.setPersistent(false);
        BossLook.scale(living, plugin.getConfig().getDouble("boss.scale", 1.5));
        EntityEquipment equipment = living.getEquipment();
        if (equipment != null) {
            equipment.setHelmet(BossLook.mask());
            equipment.setChestplate(new ItemStack(Material.NETHERITE_CHESTPLATE));
            equipment.setItemInMainHand(BossLook.blade());
            equipment.setHelmetDropChance(0f);
            equipment.setChestplateDropChance(0f);
            equipment.setItemInMainHandDropChance(0f);
        }
    }

    private void updateBar() {
        AttributeInstance maxHealth = boss.getAttribute(Attribute.MAX_HEALTH);
        double max = maxHealth != null ? maxHealth.getValue() : boss.getHealth();
        bar.progress((float) Math.max(0, Math.min(1, boss.getHealth() / max)));
        bar.name(Component.text(bossName(), NamedTextColor.DARK_RED)
                .append(Component.text(" » " + (int) Math.ceil(boss.getHealth()) + " / " + (int) max, NamedTextColor.GRAY)));
    }

    private EntityType entityType() {
        try {
            EntityType type = EntityType.valueOf(plugin.getConfig().getString("boss.entity", "WITHER_SKELETON").toUpperCase(Locale.ROOT));
            if (type.isAlive() && type.isSpawnable()) {
                return type;
            }
        } catch (IllegalArgumentException ignored) {
            // valeur invalide : type par défaut
        }
        plugin.getLogger().warning("boss.entity invalide, WITHER_SKELETON utilisé.");
        return EntityType.WITHER_SKELETON;
    }

    private String bossName() {
        return plugin.getConfig().getString("boss.name", "Le Gardien Rouge");
    }

    private static void broadcast(Component message) {
        Bukkit.getOnlinePlayers().forEach(p -> com.bixbite.cosmetic.TitleFont.send(p, message));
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
