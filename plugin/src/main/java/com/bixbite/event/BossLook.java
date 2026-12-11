package com.bixbite.event;

import com.bixbite.cosmetic.PackSounds;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Apparence du boss mondial. Avec le pack : masque de crâne cornu (os, custom_model_data 1) et grande lame
 * dentelée (épée en netherite, custom_model_data 1), rugissement bixbite:boss_roar. Sans pack : un os sur la tête
 * et une épée en netherite. Pour tous : taille agrandie (clients 1.20.5+) et aura de particules.
 * Modèles : website/tools/identity_visuals.py (BOSS_MODEL_DATA).
 */
final class BossLook {

    private static final int MODEL_DATA = 1;
    private static final Particle.DustOptions BLOOD = new Particle.DustOptions(Color.fromRGB(0x8A0F1C), 2.0f);

    private BossLook() {
    }

    static ItemStack mask() {
        return withModel(new ItemStack(Material.BONE));
    }

    static ItemStack blade() {
        return withModel(new ItemStack(Material.NETHERITE_SWORD));
    }

    private static ItemStack withModel(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        meta.setCustomModelData(MODEL_DATA);
        item.setItemMeta(meta);
        return item;
    }

    static void scale(LivingEntity boss, double scale) {
        AttributeInstance attribute = boss.getAttribute(Attribute.SCALE);
        if (attribute != null && scale > 0) {
            attribute.setBaseValue(scale);
        }
    }

    /** Appelée chaque seconde : flammes d'âme au sol, brume rouge, fumée ; rugissement de temps en temps. */
    static void aura(LivingEntity boss) {
        Location at = boss.getLocation();
        double height = boss.getHeight();
        for (int i = 0; i < 16; i++) {
            double angle = Math.PI * 2 * i / 16;
            boss.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, at.getX() + Math.cos(angle) * 1.6, at.getY() + 0.1,
                    at.getZ() + Math.sin(angle) * 1.6, 1, 0, 0.02, 0, 0.01);
        }
        boss.getWorld().spawnParticle(Particle.DUST, at.getX(), at.getY() + height * 0.6, at.getZ(), 30,
                0.6, height * 0.35, 0.6, 0, BLOOD);
        boss.getWorld().spawnParticle(Particle.LARGE_SMOKE, at.getX(), at.getY() + height, at.getZ(), 6, 0.3, 0.2, 0.3, 0.01);
        if (ThreadLocalRandom.current().nextInt(12) == 0) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.getWorld().equals(at.getWorld()) && player.getLocation().distanceSquared(at) < 48 * 48) {
                    PackSounds.BOSS_ROAR.playAt(player, at, 1.6f, 0.9f + ThreadLocalRandom.current().nextFloat() * 0.2f);
                }
            }
        }
    }
}
