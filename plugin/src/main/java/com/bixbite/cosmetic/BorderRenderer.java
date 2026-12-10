package com.bixbite.cosmetic;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Faction;
import com.bixbite.territory.ChunkPos;
import com.bixbite.territory.ClaimManager;
import com.bixbite.zone.CaptureZone;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.Objects;

/**
 * Contours lumineux, visibles par chaque joueur autour de lui : bords des territoires (couleur de la faction)
 * et cercles des zones à capturer (couleur du propriétaire, or pendant une capture, blanc si neutre).
 * Particules DUST envoyées au seul joueur concerné : aucune dépendance au pack.
 */
public final class BorderRenderer {

    private static final int CHUNK_RADIUS = 1;
    private static final double ZONE_VIEW = 32.0;
    private static final Color NEUTRAL = Color.fromRGB(0xEEEEEE);
    private static final Color CAPTURING = Color.fromRGB(0xFFAA00);

    private final BixbitePlugin plugin;
    private BukkitTask task;

    public BorderRenderer(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        if (!plugin.getConfig().getBoolean("borders.enabled", true)) {
            return;
        }
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 10L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            claims(player);
            zones(player);
        }
    }

    /** Bords des chunks revendiqués autour du joueur, là où le propriétaire change. */
    private void claims(Player player) {
        ClaimManager claims = plugin.getClaimManager();
        Location loc = player.getLocation();
        ChunkPos here = ChunkPos.of(loc);
        double y = loc.getY() + 1.2;
        for (int dx = -CHUNK_RADIUS; dx <= CHUNK_RADIUS; dx++) {
            for (int dz = -CHUNK_RADIUS; dz <= CHUNK_RADIUS; dz++) {
                ChunkPos pos = here.offset(dx, dz);
                Faction owner = claims.ownerAt(pos);
                if (owner == null) {
                    continue;
                }
                Particle.DustOptions dust = new Particle.DustOptions(color(owner.parseColor()), 1.3f);
                int x0 = pos.x() << 4;
                int z0 = pos.z() << 4;
                if (!same(owner, claims.ownerAt(pos.offset(0, -1)))) {
                    line(player, x0, z0, 1, 0, y, dust);
                }
                if (!same(owner, claims.ownerAt(pos.offset(0, 1)))) {
                    line(player, x0, z0 + 16, 1, 0, y, dust);
                }
                if (!same(owner, claims.ownerAt(pos.offset(-1, 0)))) {
                    line(player, x0, z0, 0, 1, y, dust);
                }
                if (!same(owner, claims.ownerAt(pos.offset(1, 0)))) {
                    line(player, x0 + 16, z0, 0, 1, y, dust);
                }
            }
        }
    }

    private static boolean same(Faction a, Faction b) {
        return b != null && Objects.equals(a.id(), b.id());
    }

    /** Un bord de chunk (16 blocs), un point tous les blocs, seulement près du joueur. */
    private static void line(Player player, int x, int z, int stepX, int stepZ, double y, Particle.DustOptions dust) {
        Location eye = player.getLocation();
        for (int i = 0; i <= 16; i++) {
            double px = x + stepX * i;
            double pz = z + stepZ * i;
            double ddx = px - eye.getX();
            double ddz = pz - eye.getZ();
            if (ddx * ddx + ddz * ddz > 20 * 20) {
                continue;
            }
            player.spawnParticle(Particle.DUST, px, y, pz, 1, 0, 0, 0, 0, dust);
        }
    }

    /** Cercle de chaque zone proche, tracé à hauteur du joueur. */
    private void zones(Player player) {
        Location loc = player.getLocation();
        for (CaptureZone zone : plugin.getZoneManager().all()) {
            if (!zone.world().equals(loc.getWorld().getName())) {
                continue;
            }
            double distance = Math.hypot(loc.getX() - zone.centerX(), loc.getZ() - zone.centerZ());
            if (Math.abs(distance - zone.radius()) > ZONE_VIEW) {
                continue;
            }
            Particle.DustOptions dust = new Particle.DustOptions(zoneColor(zone), 1.6f);
            int points = Math.max(24, (int) (2 * Math.PI * zone.radius()));
            for (int i = 0; i < points; i++) {
                double angle = 2 * Math.PI * i / points;
                double px = zone.centerX() + 0.5 + Math.cos(angle) * zone.radius();
                double pz = zone.centerZ() + 0.5 + Math.sin(angle) * zone.radius();
                if (Math.hypot(px - loc.getX(), pz - loc.getZ()) > ZONE_VIEW) {
                    continue;
                }
                player.spawnParticle(Particle.DUST, px, loc.getY() + 0.3, pz, 1, 0, 0, 0, 0, dust);
                player.spawnParticle(Particle.DUST, px, loc.getY() + 1.6, pz, 1, 0, 0, 0, 0, dust);
            }
        }
    }

    private Color zoneColor(CaptureZone zone) {
        if (zone.capturingFactionId() != null) {
            return CAPTURING;
        }
        if (zone.ownerFactionId() == null) {
            return NEUTRAL;
        }
        Faction owner = plugin.getFactionManager().getFaction(zone.ownerFactionId());
        return owner != null ? color(owner.parseColor()) : NEUTRAL;
    }

    private static Color color(TextColor textColor) {
        return Color.fromRGB(textColor.value());
    }
}
