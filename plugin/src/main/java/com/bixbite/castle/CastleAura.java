package com.bixbite.castle;

import com.bixbite.cosmetic.Glyphs;
import com.bixbite.cosmetic.border.AuraWall;
import com.bixbite.model.Faction;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Aura du bloc castle posé : anneau de murs lumineux (objet du pack, à la couleur de la faction) visible des seuls
 * joueurs qui ont le pack, braises rouges pour tous. Entités non persistantes, créées quand un joueur est proche.
 */
final class CastleAura {

    private static final int SEGMENTS = 12;
    private static final double RADIUS = 1.2;
    private static final double RANGE = 48;

    private final Plugin plugin;
    private final CastleManager castles;
    private final Map<String, List<ItemDisplay>> rings = new HashMap<>();
    private BukkitTask task;
    private long tick;

    CastleAura(Plugin plugin, CastleManager castles) {
        this.plugin = plugin;
        this.castles = castles;
    }

    void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40L, 10L);
    }

    void stop() {
        if (task != null) {
            task.cancel();
        }
        rings.values().forEach(list -> list.forEach(ItemDisplay::remove));
        rings.clear();
    }

    void forget(String factionId) {
        List<ItemDisplay> ring = rings.remove(factionId);
        if (ring != null) {
            ring.forEach(ItemDisplay::remove);
        }
    }

    private void tick() {
        tick++;
        for (Faction faction : castles.factions()) {
            Block block = CastleManager.parse(faction.castleBlock());
            if (block == null || !block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
                forget(faction.id());
                continue;
            }
            Location center = block.getLocation().add(0.5, 0, 0.5);
            List<Player> near = new ArrayList<>(center.getNearbyPlayers(RANGE));
            List<Player> withPack = near.stream().filter(Glyphs::enabled).toList();
            if (withPack.isEmpty()) {
                forget(faction.id());
            } else {
                List<ItemDisplay> ring = rings.get(faction.id());
                if (ring == null || ring.stream().anyMatch(d -> !d.isValid())) {
                    forget(faction.id());
                    ring = spawn(center, Color.fromRGB(faction.parseColor().value()));
                    rings.put(faction.id(), ring);
                }
                for (Player player : center.getWorld().getPlayers()) {
                    boolean show = withPack.contains(player);
                    for (ItemDisplay display : ring) {
                        if (show) {
                            player.showEntity(plugin, display);
                        } else {
                            player.hideEntity(plugin, display);
                        }
                    }
                }
            }
            if (!near.isEmpty()) {
                Location eye = center.clone().add(0, 1.7, 0);
                center.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, eye, 3, 0.15, 0.15, 0.15, 0,
                        new Particle.DustTransition(Color.fromRGB(0xFF3010), Color.fromRGB(0xFFB020), 0.8f));
                if (tick % 2 == 0) {
                    center.getWorld().spawnParticle(Particle.FLAME, center.clone().add(0, 0.2, 0), 2, 0.6, 0.05, 0.6, 0.01);
                }
            }
        }
    }

    private List<ItemDisplay> spawn(Location center, Color color) {
        List<ItemDisplay> ring = new ArrayList<>();
        double width = 2 * Math.PI * RADIUS / SEGMENTS + 0.06;
        for (int i = 0; i < SEGMENTS; i++) {
            double angle = 2 * Math.PI * i / SEGMENTS;
            Location at = center.clone().add(Math.cos(angle) * RADIUS, AuraWall.HEIGHT / 2, Math.sin(angle) * RADIUS);
            float rotation = (float) -(angle + Math.PI / 2);
            ring.add(center.getWorld().spawn(at, ItemDisplay.class, display -> {
                display.setPersistent(false);
                display.setVisibleByDefault(false);
                display.setItemStack(AuraWall.item(color));
                display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                display.setBrightness(new Display.Brightness(15, 15));
                display.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateY(rotation),
                        new Vector3f((float) width, AuraWall.HEIGHT, 1f), new Quaternionf()));
            }));
        }
        return ring;
    }
}
