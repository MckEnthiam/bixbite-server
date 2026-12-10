package com.bixbite.zone;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Faction;
import com.bixbite.points.PointsReason;
import com.bixbite.storage.JsonFile;
import com.bixbite.territory.ChunkPos;
import com.google.gson.reflect.TypeToken;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Zones à capturer (roi de la colline). Chaque seconde : si une seule faction est présente dans une zone,
 * elle la capture en zones.capture-seconds secondes ; une fois tenue, ses membres présents gagnent des points
 * à intervalle régulier (via PointsManager.award). Plusieurs factions présentes : zone contestée, rien ne bouge.
 */
public final class ZoneManager {

    private final BixbitePlugin plugin;
    private final JsonFile<List<CaptureZone>> file;
    private final Map<String, CaptureZone> zones = new LinkedHashMap<>(); // nom en minuscules -> zone
    private final ZoneBossBars bossBars = new ZoneBossBars();
    private BukkitTask task;

    public ZoneManager(BixbitePlugin plugin) {
        this.plugin = plugin;
        this.file = new JsonFile<>(plugin, "zones.json", new TypeToken<List<CaptureZone>>() {}.getType());
    }

    public void load() {
        zones.clear();
        for (CaptureZone zone : file.load(ArrayList::new)) {
            if (zone != null && zone.name() != null && zone.world() != null && zone.radius() > 0) {
                if (zone.ownerFactionId() != null && plugin.getFactionManager().getFaction(zone.ownerFactionId()) == null) {
                    zone.setOwnerFactionId(null);
                }
                zones.put(zone.name().toLowerCase(Locale.ROOT), zone);
            }
        }
        plugin.getClaimManager().setReservedChunks(this::intersects);
        plugin.getFactionManager().addRemovalListener(this::onFactionRemoved);
        plugin.getLogger().info("Zones à capturer chargées : " + zones.size() + ".");
    }

    public void start() {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        bossBars.clear();
    }

    public void saveAsync() {
        file.saveAsync(persistentCopies());
    }

    public void saveSync() {
        file.saveSync(persistentCopies());
    }

    // ------------------------------------------------------------------ lecture

    public Collection<CaptureZone> all() {
        return zones.values();
    }

    public CaptureZone get(String name) {
        return name == null ? null : zones.get(name.toLowerCase(Locale.ROOT));
    }

    /** Bloc situé dans une zone protégée (construction interdite à tous, sauf contournement admin). */
    public boolean isProtected(Location location) {
        if (!plugin.getConfig().getBoolean("zones.protect-build", true)) {
            return false;
        }
        for (CaptureZone zone : zones.values()) {
            if (zone.contains(location)) {
                return true;
            }
        }
        return false;
    }

    public boolean intersects(ChunkPos chunk) {
        for (CaptureZone zone : zones.values()) {
            if (zone.intersects(chunk)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ administration

    /** Crée une zone centrée sur la position donnée ; renvoie null si le nom existe déjà. */
    public CaptureZone create(String name, Location center, int radius) {
        String key = name.toLowerCase(Locale.ROOT);
        if (zones.containsKey(key)) {
            return null;
        }
        int maxRadius = Math.max(1, plugin.getConfig().getInt("zones.max-radius", 64));
        CaptureZone zone = new CaptureZone(name, center.getWorld().getName(), center.getBlockX(), center.getBlockZ(),
                Math.max(1, Math.min(radius, maxRadius)));
        zones.put(key, zone);
        saveAsync();
        return zone;
    }

    public boolean delete(String name) {
        CaptureZone removed = zones.remove(name.toLowerCase(Locale.ROOT));
        if (removed == null) {
            return false;
        }
        bossBars.remove(removed.name());
        saveAsync();
        return true;
    }

    /** Remet une zone à l'état neutre. */
    public boolean reset(String name) {
        CaptureZone zone = get(name);
        if (zone == null) {
            return false;
        }
        zone.setOwnerFactionId(null);
        zone.setCapturingFactionId(null);
        zone.setCaptureProgress(0);
        zone.setHoldSeconds(0);
        saveAsync();
        return true;
    }

    // ------------------------------------------------------------------ boucle de jeu

    private void tick() {
        for (CaptureZone zone : zones.values()) {
            World world = Bukkit.getWorld(zone.world());
            if (world == null) {
                continue;
            }
            Map<String, List<Player>> present = playersByFaction(zone, world);
            List<Player> everyone = new ArrayList<>();
            present.values().forEach(everyone::addAll);

            if (present.size() == 1) {
                Map.Entry<String, List<Player>> only = present.entrySet().iterator().next();
                if (only.getKey().equals(zone.ownerFactionId())) {
                    hold(zone, only.getValue());
                } else {
                    capture(zone, only.getKey(), only.getValue());
                }
            } else if (present.isEmpty()) {
                // personne : la capture entamée retombe doucement
                zone.setCaptureProgress(zone.captureProgress() - 1);
                if (zone.captureProgress() == 0) {
                    zone.setCapturingFactionId(null);
                }
            }
            bossBars.show(zone, everyone, statusTitle(zone, present.size() > 1), progress(zone));
        }
    }

    private void capture(CaptureZone zone, String factionId, List<Player> players) {
        if (!factionId.equals(zone.capturingFactionId())) {
            zone.setCapturingFactionId(factionId);
            zone.setCaptureProgress(0);
        }
        zone.setCaptureProgress(zone.captureProgress() + 1);
        if (zone.captureProgress() < captureSeconds()) {
            return;
        }
        zone.setOwnerFactionId(factionId);
        zone.setCapturingFactionId(null);
        zone.setCaptureProgress(0);
        zone.setHoldSeconds(0);
        saveAsync();

        int bonus = plugin.getConfig().getInt("zones.capture-bonus-points", 50);
        for (Player player : players) {
            plugin.getPointsManager().award(player, bonus, PointsReason.ZONE_CAPTURE);
            plugin.getTitleManager().unlock(player.getUniqueId(), com.bixbite.title.PlayerTitle.CONQUEROR);
        }
        Faction faction = plugin.getFactionManager().getFaction(factionId);
        Component message = Component.text(faction != null ? faction.displayName() : factionId,
                        faction != null ? faction.parseColor() : NamedTextColor.WHITE, TextDecoration.BOLD)
                .append(Component.text(" a capturé la zone " + zone.name() + " !", NamedTextColor.LIGHT_PURPLE));
        for (Player online : Bukkit.getOnlinePlayers()) {
            com.bixbite.cosmetic.TitleFont.send(online, message);
            online.playSound(online.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.4f, 1.4f);
        }
    }

    private void hold(CaptureZone zone, List<Player> members) {
        zone.setCapturingFactionId(null);
        zone.setCaptureProgress(0);
        zone.setHoldSeconds(zone.holdSeconds() + 1);
        Faction holder = plugin.getFactionManager().getFaction(zone.ownerFactionId());
        if (holder != null) {
            plugin.getMissionManager().progress(holder, com.bixbite.mission.MissionType.HOLD_ZONE, 1);
        }
        int interval = Math.max(1, plugin.getConfig().getInt("zones.reward-interval-seconds", 60));
        if (zone.holdSeconds() % interval != 0) {
            return;
        }
        int points = plugin.getConfig().getInt("zones.points-per-interval", 20);
        for (Player member : members) {
            plugin.getPointsManager().award(member, points, PointsReason.ZONE_HOLD);
        }
    }

    // ------------------------------------------------------------------ outils

    private Map<String, List<Player>> playersByFaction(CaptureZone zone, World world) {
        Map<String, List<Player>> result = new HashMap<>();
        for (Player player : world.getPlayers()) {
            if (player.isDead() || (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE)
                    || !zone.contains(player.getLocation())) {
                continue;
            }
            Faction faction = plugin.getFactionManager().getFactionOf(player.getUniqueId());
            if (faction != null) {
                result.computeIfAbsent(faction.id(), id -> new ArrayList<>()).add(player);
            }
        }
        return result;
    }

    private int captureSeconds() {
        return Math.max(1, plugin.getConfig().getInt("zones.capture-seconds", 60));
    }

    private float progress(CaptureZone zone) {
        if (zone.capturingFactionId() != null) {
            return Math.min(1f, zone.captureProgress() / (float) captureSeconds());
        }
        return zone.ownerFactionId() != null ? 1f : 0f;
    }

    private Component statusTitle(CaptureZone zone, boolean contested) {
        Component title = Component.text("Zone " + zone.name(), NamedTextColor.LIGHT_PURPLE).append(Component.text(" » ", NamedTextColor.GRAY));
        if (contested) {
            return title.append(Component.text("contestée", NamedTextColor.RED));
        }
        if (zone.capturingFactionId() != null) {
            int percent = Math.min(100, zone.captureProgress() * 100 / captureSeconds());
            return title.append(Component.text("capture par ", NamedTextColor.GRAY))
                    .append(factionName(zone.capturingFactionId()))
                    .append(Component.text(" " + percent + " %", NamedTextColor.WHITE));
        }
        if (zone.ownerFactionId() != null) {
            return title.append(Component.text("tenue par ", NamedTextColor.GRAY)).append(factionName(zone.ownerFactionId()));
        }
        return title.append(Component.text("neutre", NamedTextColor.WHITE));
    }

    public Component factionName(String factionId) {
        Faction faction = factionId != null ? plugin.getFactionManager().getFaction(factionId) : null;
        return faction != null
                ? Component.text(faction.displayName(), faction.parseColor())
                : Component.text("personne", NamedTextColor.GRAY);
    }

    private void onFactionRemoved(String factionId) {
        boolean changed = false;
        for (CaptureZone zone : zones.values()) {
            if (factionId.equals(zone.ownerFactionId())) {
                zone.setOwnerFactionId(null);
                changed = true;
            }
            if (factionId.equals(zone.capturingFactionId())) {
                zone.setCapturingFactionId(null);
                zone.setCaptureProgress(0);
            }
        }
        if (changed) {
            saveAsync();
        }
    }

    private List<CaptureZone> persistentCopies() {
        List<CaptureZone> copies = new ArrayList<>();
        for (CaptureZone zone : zones.values()) {
            copies.add(zone.persistentCopy());
        }
        return copies;
    }
}
