package com.bixbite.spawn;

import com.bixbite.BixbitePlugin;
import com.bixbite.cosmetic.PackSounds;
import com.bixbite.event.SurfaceFinder;
import com.bixbite.lobby.SurvivalGate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Dé géant du spawn : objet affiché (bloc de quartz, redessiné en dé par le pack, custom_model_data 1) posé sur une
 * pointe et qui tourne lentement ; clic droit (zone d'interaction, ou le socle pour les anciens clients) : le dé
 * roule une seconde, puis le joueur part au hasard dans le monde survie (rtp.radius). Entités non persistantes,
 * recréées quand le chunk est chargé.
 */
final class SpawnDice implements Listener {

    static final int MODEL_DATA = 1;
    private static final float SCALE = 2.2f;
    /** Dé posé sur une pointe : la diagonale (1, 1, 1) du cube devient verticale. */
    private static final Quaternionf TILT = new Quaternionf().rotateZ((float) Math.toRadians(35.26)).rotateX((float) Math.toRadians(-45));

    private final BixbitePlugin plugin;
    private final SpawnBuilder builder;
    private final Set<UUID> rolling = new HashSet<>();
    private ItemDisplay display;
    private Interaction hitbox;
    private BukkitTask task;
    private float angle;
    private int rollTicks;

    SpawnDice(BixbitePlugin plugin, SpawnBuilder builder) {
        this.plugin = plugin;
        this.builder = builder;
    }

    void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 4L);
    }

    void stop() {
        if (task != null) {
            task.cancel();
        }
        HandlerList.unregisterAll(this);
        remove();
    }

    private void remove() {
        if (display != null) {
            display.remove();
        }
        if (hitbox != null) {
            hitbox.remove();
        }
        display = null;
        hitbox = null;
    }

    private void tick() {
        Location center = builder.diceCenter();
        World world = center.getWorld();
        if (!world.isChunkLoaded(center.getBlockX() >> 4, center.getBlockZ() >> 4)) {
            remove();
            return;
        }
        if (display == null || !display.isValid() || hitbox == null || !hitbox.isValid()) {
            remove();
            spawn(center);
        }
        int step = rollTicks > 0 ? 4 : 20;
        if (rollTicks > 0) {
            rollTicks -= 4;
            angle += (float) Math.toRadians(70 + ThreadLocalRandom.current().nextInt(60));
            world.spawnParticle(Particle.CRIT, center, 6, 0.8, 0.8, 0.8, 0.2);
        } else {
            angle += (float) Math.toRadians(4);
        }
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(step);
        display.setTransformation(transformation(rollTicks > 0
                ? new Quaternionf().rotateY(angle).rotateX(angle * 0.7f) : new Quaternionf().rotateY(angle)));
    }

    private static Transformation transformation(Quaternionf spin) {
        return new Transformation(new Vector3f(), spin, new Vector3f(SCALE, SCALE, SCALE), new Quaternionf(TILT));
    }

    private void spawn(Location center) {
        ItemStack item = new ItemStack(Material.QUARTZ_BLOCK);
        item.editMeta(meta -> meta.setCustomModelData(MODEL_DATA));
        display = center.getWorld().spawn(center, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setItemStack(item);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setTransformation(transformation(new Quaternionf().rotateY(angle)));
        });
        hitbox = center.getWorld().spawn(center.clone().subtract(0, 1.6, 0), Interaction.class, i -> {
            i.setPersistent(false);
            i.setInteractionWidth(2.8f);
            i.setInteractionHeight(3.2f);
            i.setResponsive(true);
        });
    }

    @EventHandler
    public void onEntityClick(PlayerInteractEntityEvent event) {
        if (com.bixbite.auth.AuthManager.locked(event.getPlayer())) {
            return;
        }
        if (hitbox != null && event.getRightClicked().equals(hitbox)) {
            event.setCancelled(true);
            roll(event.getPlayer());
        }
    }

    @EventHandler
    public void onPedestalClick(PlayerInteractEvent event) {
        if (com.bixbite.auth.AuthManager.locked(event.getPlayer())) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block != null && event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getHand() == EquipmentSlot.HAND
                && block.equals(builder.pedestal())) {
            event.setCancelled(true);
            roll(event.getPlayer());
        }
    }

    /** Lance le dé pour ce joueur : roulement, puis téléportation aléatoire. */
    private void roll(Player player) {
        if (!rolling.add(player.getUniqueId())) {
            return; // déjà en train de rouler pour lui
        }
        rollTicks = 24;
        Location center = builder.diceCenter();
        for (Player near : center.getNearbyPlayers(24)) {
            PackSounds.DICE.playAt(near, center, 1f, 1f);
        }
        player.sendActionBar(Component.text("Le dé roule...", NamedTextColor.GOLD));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            rolling.remove(player.getUniqueId());
            if (!player.isOnline()) {
                return;
            }
            World world = SurvivalGate.survivalWorld();
            Block spot = SurfaceFinder.randomSurface(plugin, world, plugin.getConfig().getInt("rtp.radius", 1500));
            if (spot == null) {
                player.sendMessage(Component.text("Le dé n'a trouvé aucun lieu libre, relancez-le.", NamedTextColor.RED));
                return;
            }
            Location target = spot.getLocation().add(0.5, 1, 0.5);
            plugin.getTeleportManager().warmup().now(player, target, "x " + target.getBlockX() + ", z " + target.getBlockZ());
        }, 28L);
    }
}
