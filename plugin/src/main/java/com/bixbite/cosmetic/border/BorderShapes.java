package com.bixbite.cosmetic.border;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Faction;
import com.bixbite.territory.ChunkPos;
import com.bixbite.territory.ClaimManager;
import com.bixbite.zone.CaptureZone;
import org.bukkit.Color;
import org.bukkit.Location;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Calcule les points de contour proches d'un joueur : bords de territoire et cercles des zones. */
final class BorderShapes {

    static final double VIEW = 20.0;
    private static final Color NEUTRAL = Color.fromRGB(0xEEEEEE);
    private static final Color CAPTURING = Color.fromRGB(0xFFAA00);

    private final BixbitePlugin plugin;

    BorderShapes(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    List<BorderPoint> around(Location loc) {
        List<BorderPoint> points = new ArrayList<>();
        claims(loc, points);
        zones(loc, points);
        return points;
    }

    /** Bords des chunks revendiqués (rayon d'un chunk), là où le propriétaire change. */
    private void claims(Location loc, List<BorderPoint> out) {
        ClaimManager claims = plugin.getClaimManager();
        ChunkPos here = ChunkPos.of(loc);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                ChunkPos pos = here.offset(dx, dz);
                Faction owner = claims.ownerAt(pos);
                if (owner == null) {
                    continue;
                }
                Color color = Color.fromRGB(owner.parseColor().value());
                int x0 = pos.x() << 4;
                int z0 = pos.z() << 4;
                for (int i = 0; i < 16; i++) {
                    if (!same(owner, claims.ownerAt(pos.offset(0, -1)))) {
                        add(out, loc, x0 + i, z0, x0 + i + 0.5, z0, color, 0, 1);
                    }
                    if (!same(owner, claims.ownerAt(pos.offset(0, 1)))) {
                        add(out, loc, x0 + i, z0 + 15, x0 + i + 0.5, z0 + 16, color, 0, 1);
                    }
                    if (!same(owner, claims.ownerAt(pos.offset(-1, 0)))) {
                        add(out, loc, x0, z0 + i, x0, z0 + i + 0.5, color, Math.PI / 2, 1);
                    }
                    if (!same(owner, claims.ownerAt(pos.offset(1, 0)))) {
                        add(out, loc, x0 + 15, z0 + i, x0 + 16, z0 + i + 0.5, color, Math.PI / 2, 1);
                    }
                }
            }
        }
    }

    /** Cercle des zones à capturer : couleur du propriétaire, or pendant une capture, blanc si neutre. */
    private void zones(Location loc, List<BorderPoint> out) {
        for (CaptureZone zone : plugin.getZoneManager().all()) {
            if (!zone.world().equals(loc.getWorld().getName())) {
                continue;
            }
            double distance = Math.hypot(loc.getX() - zone.centerX() - 0.5, loc.getZ() - zone.centerZ() - 0.5);
            if (Math.abs(distance - zone.radius()) > VIEW) {
                continue;
            }
            Color color = zoneColor(zone);
            int count = Math.max(24, (int) Math.ceil(2 * Math.PI * zone.radius() * 1.5));
            for (int i = 0; i < count; i++) {
                double angle = 2 * Math.PI * i / count;
                double px = zone.centerX() + 0.5 + Math.cos(angle) * zone.radius();
                double pz = zone.centerZ() + 0.5 + Math.sin(angle) * zone.radius();
                add(out, loc, (int) Math.floor(px), (int) Math.floor(pz), px, pz, color,
                        -(angle + Math.PI / 2), 2 * Math.PI * zone.radius() / count + 0.05);
            }
        }
    }

    private static void add(List<BorderPoint> out, Location loc, int bx, int bz, double px, double pz, Color color,
                            double angle, double width) {
        double dx = px - loc.getX();
        double dz = pz - loc.getZ();
        if (dx * dx + dz * dz <= VIEW * VIEW) {
            out.add(new BorderPoint(bx, bz, px, pz, color, angle, width));
        }
    }

    private static boolean same(Faction a, Faction b) {
        return b != null && Objects.equals(a.id(), b.id());
    }

    private Color zoneColor(CaptureZone zone) {
        if (zone.capturingFactionId() != null) {
            return CAPTURING;
        }
        if (zone.ownerFactionId() == null) {
            return NEUTRAL;
        }
        Faction owner = plugin.getFactionManager().getFaction(zone.ownerFactionId());
        return owner != null ? Color.fromRGB(owner.parseColor().value()) : NEUTRAL;
    }
}
