package com.bixbite.lucky;

import com.bixbite.cosmetic.PackSounds;
import com.bixbite.cosmetic.TitleFont;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Le dé du destin : le dé géant du spawn (même modèle du pack) apparaît au-dessus du joueur, tourne follement,
 * ralentit et se pose sur une face ; la face tirée décide du sort (1 = malheur ... 6 = jackpot).
 * Faces du modèle : nord 1, est 2, haut 3, bas 4, ouest 5, sud 6.
 */
final class FateDice {

    private static final float SCALE = 1.6f;

    private FateDice() {
    }

    static void roll(LuckyContext c) {
        Player player = c.player();
        int face = 1 + ThreadLocalRandom.current().nextInt(6);
        Location at = player.getLocation().add(0, 3.2, 0);
        ItemStack item = new ItemStack(Material.QUARTZ_BLOCK);
        item.editMeta(meta -> meta.setCustomModelData(1));
        ItemDisplay dice = at.getWorld().spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setItemStack(item);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setTransformation(transform(new Quaternionf(), 0.1f));
        });
        new BukkitRunnable() {
            int tick;
            float angle;

            @Override
            public void run() {
                if (!dice.isValid()) {
                    cancel();
                    return;
                }
                if (player.isOnline()) {
                    dice.teleport(player.getLocation().add(0, 3.2, 0));
                }
                tick += 2;
                if (tick <= 30) {
                    // roulement : de plus en plus lent
                    float speed = 1.4f * (1 - tick / 34f) + 0.15f;
                    angle += speed;
                    dice.setInterpolationDelay(0);
                    dice.setInterpolationDuration(2);
                    dice.setTransformation(transform(new Quaternionf().rotateY(angle).rotateX(angle * 0.8f).rotateZ(angle * 0.5f),
                            tick < 6 ? SCALE * tick / 6f : SCALE));
                    if (tick % 4 == 0) {
                        at.getWorld().playSound(dice.getLocation(), Sound.BLOCK_WOODEN_BUTTON_CLICK_ON, 0.8f, 0.7f + tick / 30f);
                    }
                } else if (tick == 32) {
                    // atterrissage sur la face tirée, avec un petit quart de tour
                    dice.setInterpolationDuration(6);
                    dice.setTransformation(transform(new Quaternionf().rotateY((float) Math.toRadians(45)).mul(faceUp(face)), SCALE));
                    at.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, dice.getLocation(), 30, 0.6, 0.6, 0.6, 0.3);
                    for (Player near : dice.getLocation().getNearbyPlayers(30)) {
                        PackSounds.DICE.playAt(near, dice.getLocation(), 1f, 1.2f);
                    }
                } else if (tick == 44) {
                    apply(c, face);
                } else if (tick >= 60) {
                    at.getWorld().spawnParticle(Particle.CLOUD, dice.getLocation(), 15, 0.4, 0.4, 0.4, 0.05);
                    dice.remove();
                    cancel();
                }
            }
        }.runTaskTimer(c.plugin(), 0L, 2L);
    }

    /** Rotation qui amène la face n vers le haut. */
    private static Quaternionf faceUp(int face) {
        float q = (float) Math.toRadians(90);
        return switch (face) {
            case 1 -> new Quaternionf().rotateX(q);       // nord -> haut
            case 2 -> new Quaternionf().rotateZ(q);       // est -> haut
            case 4 -> new Quaternionf().rotateX(2 * q);   // bas -> haut
            case 5 -> new Quaternionf().rotateZ(-q);      // ouest -> haut
            case 6 -> new Quaternionf().rotateX(-q);      // sud -> haut
            default -> new Quaternionf();                 // 3 : déjà en haut
        };
    }

    private static Transformation transform(Quaternionf rotation, float scale) {
        return new Transformation(new Vector3f(), rotation, new Vector3f(scale, scale, scale), new Quaternionf());
    }

    private static void apply(LuckyContext c, int face) {
        Player p = c.player();
        if (!p.isOnline()) {
            return;
        }
        String label = switch (face) {
            case 1 -> "Malheur : la foudre vous punit";
            case 2 -> "Lenteur et faiblesse";
            case 3 -> "Une pile de blocs";
            case 4 -> "Armure de fer complète";
            case 5 -> "Épée en diamant tranchante";
            default -> "JACKPOT !";
        };
        NamedTextColor color = face <= 2 ? NamedTextColor.RED : face == 6 ? NamedTextColor.GOLD : NamedTextColor.GREEN;
        TitleFont.showTitle(p, Title.title(Component.text("Dé : " + face, color), Component.text(label, NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(100), Duration.ofMillis(1500), Duration.ofMillis(400))));
        switch (face) {
            case 1 -> {
                p.getWorld().strikeLightningEffect(p.getLocation());
                p.damage(6);
            }
            case 2 -> {
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 10 * 20, 1));
                p.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 10 * 20, 0));
            }
            case 3 -> LuckyOutcome.give(c, new ItemStack(c.match().theme().bridge, 48));
            case 4 -> LuckyOutcome.give(c, new ItemStack(Material.IRON_HELMET), new ItemStack(Material.IRON_CHESTPLATE),
                    new ItemStack(Material.IRON_LEGGINGS), new ItemStack(Material.IRON_BOOTS));
            case 5 -> LuckyOutcome.give(c, LuckyOutcome.enchanted(Material.DIAMOND_SWORD, org.bukkit.enchantments.Enchantment.SHARPNESS, 3));
            default -> {
                LuckyOutcome.give(c, new ItemStack(Material.ENCHANTED_GOLDEN_APPLE), new ItemStack(Material.DIAMOND_CHESTPLATE),
                        new ItemStack(Material.ENDER_PEARL, 4));
                p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 80, 0.5, 1, 0.5, 0.5);
                PackSounds.FANFARE.play(p, 1f, 1.2f);
            }
        }
        if (c.opponent() != null) {
            c.opponent().sendActionBar(Component.text(p.getName() + " a fait " + face + " au dé du destin : " + label, color));
        }
    }
}
