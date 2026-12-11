package com.bixbite.lucky;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Bee;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/** Tirages des lucky blocks, pondérés : bonus (vert), malus (rouge), chaos (violet). */
enum LuckyOutcome {
    // ------------------------------------------------------------------ bonus
    BLOCS(14, Kind.GOOD, "Matériaux de pont", c -> give(c, new ItemStack(c.match().theme().bridge, 24))),
    EPEE_FER(6, Kind.GOOD, "Épée en fer", c -> give(c, enchanted(Material.IRON_SWORD, Enchantment.SHARPNESS, 1))),
    EPEE_DIAMANT(3, Kind.GOOD, "Épée en diamant", c -> give(c, enchanted(Material.DIAMOND_SWORD, Enchantment.SHARPNESS, 2))),
    ARMURE_FER(6, Kind.GOOD, "Armure en fer", c -> {
        Material[] set = {Material.IRON_HELMET, Material.IRON_CHESTPLATE, Material.IRON_LEGGINGS, Material.IRON_BOOTS};
        ThreadLocalRandom r = ThreadLocalRandom.current();
        give(c, new ItemStack(set[r.nextInt(4)]), new ItemStack(set[r.nextInt(4)]));
    }),
    ARMURE_DIAMANT(2, Kind.GOOD, "Armure en diamant", c -> give(c, new ItemStack(Material.DIAMOND_CHESTPLATE), new ItemStack(Material.DIAMOND_HELMET))),
    ARC(5, Kind.GOOD, "Arc de précision", c -> give(c, enchanted(Material.BOW, Enchantment.POWER, 2), new ItemStack(Material.ARROW, 16))),
    POMMES(6, Kind.GOOD, "Pommes dorées", c -> give(c, new ItemStack(Material.GOLDEN_APPLE, 3))),
    POMME_DIVINE(1, Kind.GOOD, "Pomme divine !", c -> give(c, new ItemStack(Material.ENCHANTED_GOLDEN_APPLE))),
    PERLES(4, Kind.GOOD, "Perles de l'Ender", c -> give(c, new ItemStack(Material.ENDER_PEARL, 3))),
    BATON(4, Kind.GOOD, "Bâton de l'exil", c -> {
        ItemStack stick = enchanted(Material.STICK, Enchantment.KNOCKBACK, 3);
        stick.editMeta(m -> m.displayName(Component.text("Bâton de l'exil", NamedTextColor.GOLD)));
        give(c, stick);
    }),
    BOULES_NEIGE(4, Kind.GOOD, "Boules de neige", c -> give(c, new ItemStack(Material.SNOWBALL, 16))),
    CHARGES_VENT(3, Kind.GOOD, "Charges de vent", c -> give(c, new ItemStack(Material.WIND_CHARGE, 8))),
    TOTEM(1, Kind.GOOD, "Totem d'immortalité !", c -> give(c, new ItemStack(Material.TOTEM_OF_UNDYING))),
    SEAU(3, Kind.GOOD, "Seau d'eau", c -> give(c, new ItemStack(Material.WATER_BUCKET))),
    TNT(3, Kind.GOOD, "Kit de démolition", c -> give(c, new ItemStack(Material.TNT, 4), new ItemStack(Material.FLINT_AND_STEEL))),
    BOOST(4, Kind.GOOD, "Boost de vitesse", c -> {
        c.player().addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 30 * 20, 1));
        c.player().addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 30 * 20, 1));
    }),
    PIOCHE(3, Kind.GOOD, "Pioche du saboteur", c -> give(c, enchanted(Material.DIAMOND_PICKAXE, Enchantment.EFFICIENCY, 3))),
    TRIDENT(1, Kind.GOOD, "Trident !", c -> give(c, enchanted(Material.TRIDENT, Enchantment.LOYALTY, 3))),
    CANNE(2, Kind.GOOD, "Canne à pêche", c -> give(c, new ItemStack(Material.FISHING_ROD))),
    BOUCLIER(3, Kind.GOOD, "Bouclier", c -> give(c, new ItemStack(Material.SHIELD))),

    // ------------------------------------------------------------------ malus
    ZOMBIES(4, Kind.BAD, "Invasion de zombies", c -> spawnAround(c, EntityType.ZOMBIE, 3)),
    SQUELETTES(3, Kind.BAD, "Squelettes archers", c -> spawnAround(c, EntityType.SKELETON, 2)),
    TOILE(3, Kind.BAD, "Pris dans la toile", c -> {
        Block feet = c.player().getLocation().getBlock();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = 0; dy <= 1; dy++) {
                    Block b = feet.getRelative(dx, dy, dz);
                    if (b.getType().isAir()) {
                        b.setType(Material.COBWEB);
                    }
                }
            }
        }
    }),
    TNT_PIEGE(3, Kind.BAD, "TNT piégée !", c -> c.at().getWorld().spawn(c.at(), TNTPrimed.class, t -> t.setFuseTicks(40))),
    FOUDRE(2, Kind.BAD, "Frappé par la foudre", c -> c.player().getWorld().strikeLightning(c.player().getLocation())),
    ENCLUME(2, Kind.BAD, "Attention à la tête !", c -> {
        Location above = c.player().getLocation().add(0, 8, 0);
        FallingBlock anvil = above.getWorld().spawnFallingBlock(above, Material.ANVIL.createBlockData());
        anvil.setHurtEntities(true);
        anvil.setDropItem(false);
    }),
    LEVITATION(2, Kind.BAD, "Lévitation", c -> c.player().addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 50, 1))),
    AVEUGLE(2, Kind.BAD, "Les yeux bandés", c -> {
        c.player().addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 6 * 20, 0));
        c.player().addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 6 * 20, 1));
    }),
    ABEILLES(2, Kind.BAD, "Essaim en colère", c -> {
        for (int i = 0; i < 4; i++) {
            Bee bee = c.at().getWorld().spawn(c.at().clone().add(0, 1, 0), Bee.class);
            bee.setAnger(400);
            bee.setTarget(c.player());
        }
    }),
    POISSONS(2, Kind.BAD, "Poissons d'argent", c -> spawnAround(c, EntityType.SILVERFISH, 5)),

    // ------------------------------------------------------------------ chaos
    ECHANGE(2, Kind.CHAOS, "Échange de places !", c -> {
        if (c.opponent() == null) {
            return;
        }
        Location a = c.player().getLocation();
        Location b = c.opponent().getLocation();
        c.player().teleport(b);
        c.opponent().teleport(a);
        c.opponent().sendActionBar(Component.text("Votre adversaire a échangé sa place avec vous !", NamedTextColor.LIGHT_PURPLE));
    }),
    PONT(4, Kind.CHAOS, "Pont instantané", LuckyOutcome::bridge),
    TOUR(2, Kind.CHAOS, "Tour express", c -> {
        Location base = c.player().getLocation().getBlock().getLocation();
        for (int k = 0; k < 6; k++) {
            int step = k;
            Bukkit.getScheduler().runTaskLater(c.plugin(), () -> {
                if (!c.player().isOnline()) {
                    return;
                }
                base.clone().add(0, step, 0).getBlock().setType(c.match().theme().bridge);
                c.player().teleport(base.clone().add(0.5, step + 1, 0.5).setDirection(c.player().getLocation().getDirection()));
                c.player().playSound(c.player().getLocation(), Sound.BLOCK_STONE_PLACE, 1f, 0.8f + step * 0.1f);
            }, step * 3L);
        }
    }),
    DE_DU_DESTIN(5, Kind.CHAOS, "Le dé du destin", c -> FateDice.roll(c)),
    PLUIE_FLECHES(2, Kind.CHAOS, "Pluie de flèches", c -> {
        Player target = c.opponent() != null ? c.opponent() : c.player();
        for (int i = 0; i < 12; i++) {
            Bukkit.getScheduler().runTaskLater(c.plugin(), () -> {
                if (!target.isOnline()) {
                    return;
                }
                ThreadLocalRandom r = ThreadLocalRandom.current();
                Location sky = target.getLocation().add(r.nextDouble(-3, 3), 14, r.nextDouble(-3, 3));
                Arrow arrow = sky.getWorld().spawnArrow(sky, new Vector(0, -1, 0), 1.2f, 4f);
                arrow.setPickupStatus(Arrow.PickupStatus.DISALLOWED);
                arrow.setShooter(c.player());
            }, i * 3L);
        }
    }),
    COOKIES(2, Kind.CHAOS, "Pluie de cookies", c -> {
        for (int i = 0; i < 24; i++) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            c.at().getWorld().dropItem(c.at().clone().add(r.nextDouble(-2, 2), 4, r.nextDouble(-2, 2)), new ItemStack(Material.COOKIE));
        }
    }),
    METEORE(2, Kind.CHAOS, "Météore", c -> {
        Player target = c.opponent() != null ? c.opponent() : c.player();
        Location sky = target.getLocation().add(0, 25, 0);
        sky.getWorld().spawn(sky, Fireball.class, f -> {
            f.setDirection(new Vector(0, -1, 0));
            f.setYield(2.5f);
            f.setShooter(c.player());
        });
        target.sendActionBar(Component.text("Un météore fonce sur vous !", NamedTextColor.RED));
    }),
    ELYTRES(1, Kind.CHAOS, "Ailes de liberté", c -> give(c, new ItemStack(Material.ELYTRA), new ItemStack(Material.FIREWORK_ROCKET, 3))),
    ENCORE(2, Kind.CHAOS, "Encore deux !", c -> {
        Block at = c.at().getBlock();
        for (Block b : new Block[]{at, at.getRelative(1, 0, 0), at.getRelative(-1, 0, 0), at.getRelative(0, 0, 1)}) {
            if (b.getType().isAir() && !b.getRelative(0, -1, 0).getType().isAir()) {
                b.setType(Material.SPONGE);
            }
        }
        at.setType(Material.SPONGE);
    }),
    MOUTON(1, Kind.CHAOS, "Mouton arc-en-ciel", c -> c.at().getWorld().spawn(c.at(), Sheep.class,
            s -> s.customName(Component.text("jeb_"))));

    enum Kind {
        GOOD(NamedTextColor.GREEN), BAD(NamedTextColor.RED), CHAOS(NamedTextColor.LIGHT_PURPLE);

        final NamedTextColor color;

        Kind(NamedTextColor color) {
            this.color = color;
        }
    }

    final int weight;
    final Kind kind;
    final String label;
    private final Consumer<LuckyContext> effect;

    LuckyOutcome(int weight, Kind kind, String label, Consumer<LuckyContext> effect) {
        this.weight = weight;
        this.kind = kind;
        this.label = label;
        this.effect = effect;
    }

    static LuckyOutcome random() {
        int total = 0;
        for (LuckyOutcome o : values()) {
            total += o.weight;
        }
        int roll = ThreadLocalRandom.current().nextInt(total);
        for (LuckyOutcome o : values()) {
            roll -= o.weight;
            if (roll < 0) {
                return o;
            }
        }
        return BLOCS;
    }

    void apply(LuckyContext context) {
        effect.accept(context);
    }

    // ------------------------------------------------------------------ outils

    static void give(LuckyContext c, ItemStack... items) {
        Map<Integer, ItemStack> left = c.player().getInventory().addItem(items);
        left.values().forEach(item -> c.player().getWorld().dropItem(c.player().getLocation(), item));
    }

    static ItemStack enchanted(Material material, Enchantment enchantment, int level) {
        ItemStack item = new ItemStack(material);
        item.addUnsafeEnchantment(enchantment, level);
        return item;
    }

    private static void spawnAround(LuckyContext c, EntityType type, int count) {
        World world = c.at().getWorld();
        for (int i = 0; i < count; i++) {
            double angle = 2 * Math.PI * i / count;
            Location at = c.at().clone().add(Math.cos(angle) * 1.5, 0.5, Math.sin(angle) * 1.5);
            world.spawnEntity(at, type);
            world.spawnParticle(Particle.LARGE_SMOKE, at, 8, 0.2, 0.4, 0.2, 0.02);
        }
    }

    /** Pont qui se pose bloc par bloc depuis le joueur vers le centre de l'arène (thème de l'île). */
    private static void bridge(LuckyContext c) {
        Location start = c.player().getLocation().getBlock().getLocation().add(0, -1, 0);
        Location target = c.match().arena().center().add(0, -1, 0);
        Vector step = target.toVector().subtract(start.toVector()).setY(0);
        double length = Math.min(30, step.length());
        if (length < 1) {
            return;
        }
        step.normalize();
        Material material = c.match().theme().bridge;
        for (int i = 1; i <= (int) length; i++) {
            int index = i;
            Bukkit.getScheduler().runTaskLater(c.plugin(), () -> {
                Location at = start.clone().add(step.clone().multiply(index));
                Block block = at.getBlock();
                if (block.getType().isAir()) {
                    block.setType(material);
                    block.getWorld().spawnParticle(Particle.WAX_OFF, at.clone().add(0.5, 1, 0.5), 3, 0.2, 0.1, 0.2, 0);
                    block.getWorld().playSound(at, Sound.BLOCK_WOOD_PLACE, 0.6f, 1.2f);
                }
            }, i);
        }
    }
}
