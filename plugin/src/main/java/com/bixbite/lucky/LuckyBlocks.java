package com.bixbite.lucky;

import com.bixbite.cosmetic.PackSounds;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Lucky blocks (éponges redessinées par le pack) d'une arène en cours : à la casse, un mini lucky block jaillit en
 * tournoyant, éclate en étincelles, puis un tirage de LuckyOutcome s'applique au joueur.
 */
final class LuckyBlocks implements Listener {

    private final Plugin plugin;
    private final LuckyMatches matches;

    LuckyBlocks(Plugin plugin, LuckyMatches matches) {
        this.plugin = plugin;
        this.matches = matches;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (event.getBlock().getType() != Material.SPONGE || !LuckyWorld.isLucky(event.getBlock().getWorld())) {
            return;
        }
        Player player = event.getPlayer();
        LuckyMatch match = matches.of(player);
        if (match == null || !match.running()) {
            return;
        }
        event.setDropItems(false);
        open(player, match, event.getBlock().getLocation().add(0.5, 0.5, 0.5));
    }

    private void open(Player player, LuckyMatch match, Location at) {
        ItemDisplay cube = at.getWorld().spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setItemStack(new ItemStack(Material.SPONGE));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.9f, 0.9f, 0.9f), new Quaternionf()));
        });
        for (Player near : at.getNearbyPlayers(24)) {
            PackSounds.LUCKY.playAt(near, at, 1f, 1f);
        }
        new BukkitRunnable() {
            int step;

            @Override
            public void run() {
                step++;
                if (!cube.isValid()) {
                    cancel();
                    return;
                }
                if (step <= 7) {
                    float lift = step * 0.16f;
                    float scale = 0.9f - step * 0.04f;
                    cube.setInterpolationDelay(0);
                    cube.setInterpolationDuration(2);
                    cube.setTransformation(new Transformation(new Vector3f(0, lift, 0),
                            new Quaternionf().rotateY(step * 1.4f).rotateX(step * 0.6f), new Vector3f(scale, scale, scale), new Quaternionf()));
                    at.getWorld().spawnParticle(Particle.WAX_OFF, at.clone().add(0, lift, 0), 3, 0.3, 0.3, 0.3, 0.5);
                    return;
                }
                Location burst = at.clone().add(0, 1.2, 0);
                cube.remove();
                cancel();
                LuckyOutcome outcome = LuckyOutcome.random();
                Color color = Color.fromRGB(outcome.kind.color.value());
                at.getWorld().spawnParticle(Particle.DUST, burst, 40, 0.5, 0.5, 0.5, 0, new Particle.DustOptions(color, 1.4f));
                at.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, burst, 25, 0.3, 0.3, 0.3, 0.4);
                if (!player.isOnline() || !match.running()) {
                    return;
                }
                player.sendActionBar(Component.text("Lucky : " + outcome.label, outcome.kind.color));
                Player opponent = match.opponent(player);
                if (opponent != null) {
                    opponent.sendMessage(Component.text(player.getName() + " a obtenu : ", NamedTextColor.GRAY)
                            .append(Component.text(outcome.label, outcome.kind.color)));
                }
                outcome.apply(new LuckyContext(plugin, player, opponent, burst, match));
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }
}
