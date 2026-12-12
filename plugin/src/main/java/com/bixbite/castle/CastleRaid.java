package com.bixbite.castle;

import com.bixbite.BixbitePlugin;
import com.bixbite.cosmetic.PackSounds;
import com.bixbite.cosmetic.TitleFont;
import com.bixbite.model.Faction;
import com.bixbite.relation.Relation;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Raids de château : un cœur (cristal de l'End) dans la cour de chaque château, attaquable seulement pendant la
 * fenêtre des points multipliés de fin de semaine. Points de vie visibles (nom et bossbar) ; détruit, il vole une
 * part du trésor et de l'XP de château aux défenseurs et ne revient qu'à la semaine suivante.
 */
final class CastleRaid implements Listener {

    private final BixbitePlugin plugin;
    private final CastleManager castles;
    private final NamespacedKey key;
    private final Map<String, UUID> crystals = new HashMap<>();
    private final Map<String, Double> health = new HashMap<>();
    private final Map<String, BossBar> bars = new HashMap<>();
    private final Map<String, Set<UUID>> viewers = new HashMap<>();
    /** Factions déjà prévenues d'une attaque pendant la fenêtre en cours. */
    private final Set<String> alerted = new HashSet<>();
    private BukkitTask task;

    CastleRaid(BixbitePlugin plugin, CastleManager castles) {
        this.plugin = plugin;
        this.castles = castles;
        this.key = new NamespacedKey(plugin, "castle_heart");
    }

    void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40L, 20L);
    }

    void stop() {
        if (task != null) {
            task.cancel();
        }
        HandlerList.unregisterAll(this);
        for (String id : new HashSet<>(crystals.keySet())) {
            removeCrystal(id);
            hideBar(id);
        }
    }

    // ------------------------------------------------------------------ état

    private boolean open() {
        return plugin.getWeekManager() != null && plugin.getWeekManager().getDoublePoints().isActive();
    }

    private int week() {
        return plugin.getWeekManager().getState().weekNumber();
    }

    private double maxHealth(Faction faction) {
        double base = plugin.getConfig().getDouble("castle.raid.heart-health", 300);
        double perLevel = plugin.getConfig().getDouble("castle.raid.health-per-level", 150);
        return Math.max(1, base + perLevel * faction.castleLevel());
    }

    private void tick() {
        if (plugin.getWeekManager() == null) {
            return;
        }
        boolean open = open();
        int week = week();
        if (!open) {
            health.clear();
            alerted.clear();
        }
        for (Faction faction : castles.factions()) {
            String id = faction.id();
            Location heart = castles.heart(faction);
            if (heart == null || faction.raidedDuring(week)) {
                removeCrystal(id);
                hideBar(id);
                continue;
            }
            if (!heart.isChunkLoaded()) {
                continue;
            }
            EnderCrystal crystal = crystal(id);
            if (crystal == null || crystal.getLocation().distanceSquared(heart) > 1) {
                removeCrystal(id);
                crystal = spawn(faction, heart);
            }
            double max = maxHealth(faction);
            Double hp = health.get(id);
            crystal.customName(name(faction, open, hp, max));
            if (open && hp != null) {
                showBar(faction, hp, max);
            } else {
                hideBar(id);
            }
        }
    }

    private Component name(Faction faction, boolean open, Double hp, double max) {
        Component base = Component.text("Cœur du château de " + faction.displayName(), faction.parseColor());
        if (!open) {
            return base.append(Component.text(" (raids en fin de semaine)", NamedTextColor.GRAY));
        }
        double value = hp != null ? hp : max;
        return base.append(Component.text(" " + (int) Math.ceil(value) + " / " + (int) max, NamedTextColor.YELLOW));
    }

    private EnderCrystal spawn(Faction faction, Location heart) {
        EnderCrystal crystal = (EnderCrystal) heart.getWorld().spawnEntity(heart, EntityType.END_CRYSTAL,
                org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.CUSTOM, entity -> {
                    EnderCrystal c = (EnderCrystal) entity;
                    c.setPersistent(false);
                    c.setShowingBottom(true);
                    c.setCustomNameVisible(true);
                    c.getPersistentDataContainer().set(key, PersistentDataType.STRING, faction.id());
                });
        crystals.put(faction.id(), crystal.getUniqueId());
        return crystal;
    }

    private EnderCrystal crystal(String id) {
        UUID uuid = crystals.get(id);
        Entity entity = uuid != null ? Bukkit.getEntity(uuid) : null;
        return entity instanceof EnderCrystal crystal && crystal.isValid() ? crystal : null;
    }

    private void removeCrystal(String id) {
        EnderCrystal crystal = crystal(id);
        if (crystal != null) {
            crystal.remove();
        }
        crystals.remove(id);
    }

    // ------------------------------------------------------------------ bossbar (attaquants dans le château, défenseurs partout)

    private void showBar(Faction faction, double hp, double max) {
        String id = faction.id();
        BossBar bar = bars.computeIfAbsent(id, k -> BossBar.bossBar(Component.empty(), 1f, BossBar.Color.RED, BossBar.Overlay.NOTCHED_20));
        bar.name(Component.text("Raid : cœur du château de " + faction.displayName(), faction.parseColor()));
        bar.progress((float) Math.max(0, Math.min(1, hp / max)));
        Set<UUID> now = new HashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (faction.members().containsKey(player.getUniqueId()) || castles.inside(faction, player.getLocation())) {
                now.add(player.getUniqueId());
            }
        }
        Set<UUID> before = viewers.computeIfAbsent(id, k -> new HashSet<>());
        for (UUID uuid : before) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && !now.contains(uuid)) {
                player.hideBossBar(bar);
            }
        }
        for (UUID uuid : now) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                player.showBossBar(bar);
            }
        }
        before.clear();
        before.addAll(now);
    }

    private void hideBar(String id) {
        BossBar bar = bars.remove(id);
        Set<UUID> seen = viewers.remove(id);
        if (bar == null || seen == null) {
            return;
        }
        for (UUID uuid : seen) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                player.hideBossBar(bar);
            }
        }
    }

    // ------------------------------------------------------------------ attaque

    private String heartOf(Entity entity) {
        return entity instanceof EnderCrystal ? entity.getPersistentDataContainer().get(key, PersistentDataType.STRING) : null;
    }

    /** Le cœur ne prend jamais de dégâts vanilla (pas d'explosion) : seuls les coups des joueurs comptent. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamage(EntityDamageEvent event) {
        String id = heartOf(event.getEntity());
        if (id == null) {
            return;
        }
        event.setCancelled(true);
        if (!(event instanceof EntityDamageByEntityEvent byEntity)) {
            return;
        }
        Player attacker = null;
        if (byEntity.getDamager() instanceof Player player) {
            attacker = player;
        } else if (byEntity.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            attacker = shooter;
        }
        Faction faction = null;
        for (Faction known : castles.factions()) {
            if (known.id().equals(id)) {
                faction = known;
            }
        }
        if (attacker != null && faction != null) {
            hit(attacker, faction, (EnderCrystal) event.getEntity(), Math.max(1, event.getDamage()));
        }
    }

    private void hit(Player attacker, Faction victim, EnderCrystal crystal, double damage) {
        Faction own = plugin.getFactionManager().getFactionOf(attacker.getUniqueId());
        Relation relation = plugin.getRelationService().between(own, victim);
        if (own == null || relation == Relation.SAME) {
            deny(attacker, "C'est le cœur de votre propre château.");
            return;
        }
        if (relation == Relation.ALLY) {
            deny(attacker, "Vous ne pouvez pas piller un allié.");
            return;
        }
        if (!open()) {
            deny(attacker, "Le cœur ne s'attaque que pendant les dernières minutes de la semaine (points "
                    + plugin.getWeekManager().getDoublePoints().label() + ").");
            return;
        }
        double max = maxHealth(victim);
        double hp = health.getOrDefault(victim.id(), max) - damage;
        health.put(victim.id(), hp);
        Location at = crystal.getLocation().add(0, 1, 0);
        at.getWorld().spawnParticle(Particle.DUST, at, 12, 0.4, 0.5, 0.4, new Particle.DustOptions(org.bukkit.Color.fromRGB(0xC4122D), 1.4f));
        at.getWorld().playSound(at, Sound.BLOCK_AMETHYST_BLOCK_HIT, 1.2f, 0.6f);
        if (alerted.add(victim.id())) {
            alert(victim, own);
        }
        if (hp <= 0) {
            destroy(victim, own, attacker, crystal);
        } else {
            crystal.customName(name(victim, true, hp, max));
            showBar(victim, hp, max);
        }
    }

    private void deny(Player player, String message) {
        player.sendActionBar(Component.text(message, NamedTextColor.GRAY));
        PackSounds.DENY.play(player, 0.6f, 1f);
    }

    private void alert(Faction victim, Faction attackers) {
        Title title = Title.title(Component.text("Château attaqué !", victim.parseColor()),
                Component.text(attackers.displayName() + " frappe votre cœur", NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(3), Duration.ofMillis(600)));
        for (UUID id : victim.members().keySet()) {
            Player member = Bukkit.getPlayer(id);
            if (member != null) {
                TitleFont.showTitle(member, title);
                PackSounds.ALARM.play(member, 1f, 1f);
                member.sendMessage(Component.text("Votre château est attaqué par " + attackers.displayName()
                        + " : défendez le cœur !", NamedTextColor.GOLD));
            }
        }
    }

    private void destroy(Faction victim, Faction attackers, Player breaker, EnderCrystal crystal) {
        victim.setRaidedWeek(week());
        health.remove(victim.id());
        Location at = crystal.getLocation();
        removeCrystal(victim.id());
        hideBar(victim.id());
        at.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, at, 1);
        at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.8f);

        int treasuryPct = Math.max(0, Math.min(100, plugin.getConfig().getInt("castle.raid.treasury-percent", 10)));
        int xpPct = Math.max(0, Math.min(100, plugin.getConfig().getInt("castle.raid.xp-percent", 25)));
        long stolen = Math.max(0, victim.bixbiteBalance()) * treasuryPct / 100;
        victim.addBixbite(-stolen);
        attackers.addBixbite(stolen);
        int xp = victim.castleXp() * xpPct / 100;
        castles.takeXp(victim, xp);
        castles.grantXp(attackers, xp, "Pillage : +" + xp + " XP de château", 60L);
        plugin.getSaveScheduler().markDirty();

        Component loot = Component.text(stolen + " Bixbite et " + xp + " XP de château volés", NamedTextColor.GOLD);
        Bukkit.broadcast(Component.text(attackers.displayName(), attackers.parseColor())
                .append(Component.text(" a pillé le château de ", NamedTextColor.GRAY))
                .append(Component.text(victim.displayName(), victim.parseColor()))
                .append(Component.text(" (coup final : " + breaker.getName() + ") : ", NamedTextColor.GRAY))
                .append(loot));
        Title.Times times = Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofMillis(800));
        for (UUID id : attackers.members().keySet()) {
            Player member = Bukkit.getPlayer(id);
            if (member != null) {
                TitleFont.showTitle(member, Title.title(Component.text("Château pillé !", attackers.parseColor()), loot, times));
                PackSounds.FANFARE.play(member, 1f, 1f);
            }
        }
        for (UUID id : victim.members().keySet()) {
            Player member = Bukkit.getPlayer(id);
            if (member != null) {
                TitleFont.showTitle(member, Title.title(Component.text("Cœur détruit", victim.parseColor()),
                        Component.text(attackers.displayName() + " a pillé votre château", NamedTextColor.GRAY), times));
                PackSounds.DEATH.play(member, 1f, 1f);
            }
        }
    }

    /** Cristaux restés d'un arrêt brutal : retirés au chargement (ils sont recréés par le tick). */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            String id = heartOf(entity);
            if (id != null && !entity.getUniqueId().equals(crystals.get(id))) {
                entity.remove();
            }
        }
    }
}
