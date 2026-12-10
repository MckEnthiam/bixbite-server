package com.bixbite.zone;

import com.bixbite.territory.ChunkPos;
import org.bukkit.Location;

/**
 * Zone circulaire à capturer, créée par un administrateur. Seuls le nom, la position, le rayon et la faction
 * qui la tient sont persistés (zones.json) ; la progression de capture est transitoire (champs transient,
 * ignorés par Gson) et repart de zéro au redémarrage.
 */
public final class CaptureZone {

    private final String name;
    private final String world;
    private final int centerX;
    private final int centerZ;
    private final int radius;
    private String ownerFactionId; // null : zone neutre (aussi la valeur Gson si le champ est absent)

    private transient String capturingFactionId;
    private transient int captureProgress;
    private transient int holdSeconds;

    public CaptureZone(String name, String world, int centerX, int centerZ, int radius) {
        this.name = name;
        this.world = world;
        this.centerX = centerX;
        this.centerZ = centerZ;
        this.radius = radius;
    }

    public String name() {
        return name;
    }

    public String world() {
        return world;
    }

    public int centerX() {
        return centerX;
    }

    public int centerZ() {
        return centerZ;
    }

    public int radius() {
        return radius;
    }

    public String ownerFactionId() {
        return ownerFactionId;
    }

    public void setOwnerFactionId(String ownerFactionId) {
        this.ownerFactionId = ownerFactionId;
    }

    public String capturingFactionId() {
        return capturingFactionId;
    }

    public void setCapturingFactionId(String capturingFactionId) {
        this.capturingFactionId = capturingFactionId;
    }

    public int captureProgress() {
        return captureProgress;
    }

    public void setCaptureProgress(int captureProgress) {
        this.captureProgress = Math.max(0, captureProgress);
    }

    public int holdSeconds() {
        return holdSeconds;
    }

    public void setHoldSeconds(int holdSeconds) {
        this.holdSeconds = Math.max(0, holdSeconds);
    }

    /** Distance horizontale au centre inférieure ou égale au rayon (toute la hauteur compte). */
    public boolean contains(Location location) {
        if (location.getWorld() == null || !location.getWorld().getName().equals(world)) {
            return false;
        }
        long dx = location.getBlockX() - centerX;
        long dz = location.getBlockZ() - centerZ;
        return dx * dx + dz * dz <= (long) radius * radius;
    }

    /** Le cercle de la zone touche-t-il ce chunk ? (point du chunk le plus proche du centre) */
    public boolean intersects(ChunkPos chunk) {
        if (!chunk.world().equals(world)) {
            return false;
        }
        int minX = chunk.x() << 4;
        int minZ = chunk.z() << 4;
        long nearestX = Math.max(minX, Math.min(centerX, minX + 15));
        long nearestZ = Math.max(minZ, Math.min(centerZ, minZ + 15));
        long dx = nearestX - centerX;
        long dz = nearestZ - centerZ;
        return dx * dx + dz * dz <= (long) radius * radius;
    }

    /** Copie des seules données persistées, pour une écriture asynchrone. */
    public CaptureZone persistentCopy() {
        CaptureZone copy = new CaptureZone(name, world, centerX, centerZ, radius);
        copy.ownerFactionId = ownerFactionId;
        return copy;
    }
}
