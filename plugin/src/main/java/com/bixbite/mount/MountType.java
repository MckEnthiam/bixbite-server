package com.bixbite.mount;

import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Horse;

/**
 * Montures, débloquées par le niveau individuel. Vitesse = attribut de déplacement (cheval vanilla : 0,11 à 0,34),
 * saut = force de saut (0,4 à 1,0). Armure : celle du cheval (le cuir est teint à la couleur de la faction).
 */
enum MountType {
    ANE(1, "Âne de bât", EntityType.DONKEY, Material.DONKEY_SPAWN_EGG, 0.17, 0.5, null, null, "Lent mais fidèle."),
    MULE(3, "Mule robuste", EntityType.MULE, Material.MULE_SPAWN_EGG, 0.20, 0.55, null, null, "Un peu plus vive que l'âne."),
    CHEVAL(5, "Cheval de ferme", EntityType.HORSE, Material.HORSE_SPAWN_EGG, 0.23, 0.65, Horse.Color.BROWN, null, "Le compagnon de toujours."),
    BANNIERE(8, "Cheval de bannière", EntityType.HORSE, Material.LEATHER_HORSE_ARMOR, 0.25, 0.7, Horse.Color.WHITE, Material.LEATHER_HORSE_ARMOR,
            "Caparaçon aux couleurs de votre faction."),
    CHAMEAU(12, "Chameau du désert", EntityType.CAMEL, Material.CAMEL_SPAWN_EGG, 0.14, 0.5, null, null, "Haut perché, avec sa ruée (saut)."),
    CUIVRE(16, "Destrier de cuivre", EntityType.HORSE, Material.COPPER_HORSE_ARMOR, 0.27, 0.78, Horse.Color.CHESTNUT, Material.COPPER_HORSE_ARMOR,
            "Premier destrier cuirassé."),
    FER(20, "Destrier de fer", EntityType.HORSE, Material.IRON_HORSE_ARMOR, 0.29, 0.82, Horse.Color.GRAY, Material.IRON_HORSE_ARMOR,
            "Solide et rapide."),
    SQUELETTE(24, "Cheval squelette", EntityType.SKELETON_HORSE, Material.SKELETON_HORSE_SPAWN_EGG, 0.30, 0.88, null, null,
            "Nage sous l'eau sans se noyer."),
    NAUTILE(28, "Nautile", EntityType.NAUTILUS, Material.NAUTILUS_SHELL, 0.0, 0.0, null, null, "Monture marine : à appeler dans l'eau."),
    ZOMBIE(30, "Cheval zombie", EntityType.ZOMBIE_HORSE, Material.ZOMBIE_HORSE_SPAWN_EGG, 0.31, 0.9, null, null, "Il ne craint rien."),
    OR(34, "Destrier doré", EntityType.HORSE, Material.GOLDEN_HORSE_ARMOR, 0.32, 0.94, Horse.Color.CREAMY, Material.GOLDEN_HORSE_ARMOR,
            "L'éclat de la richesse."),
    MOMIE(38, "Chameau momifié", EntityType.CAMEL_HUSK, Material.CAMEL_HUSK_SPAWN_EGG, 0.17, 0.55, null, null, "Venu des sables oubliés."),
    DIAMANT(42, "Destrier de diamant", EntityType.HORSE, Material.DIAMOND_HORSE_ARMOR, 0.33, 0.98, Horse.Color.WHITE, Material.DIAMOND_HORSE_ARMOR,
            "Le rêve de tout chevalier."),
    NETHERITE(45, "Destrier de netherite", EntityType.HORSE, Material.NETHERITE_HORSE_ARMOR, 0.34, 1.02, Horse.Color.BLACK, Material.NETHERITE_HORSE_ARMOR,
            "Forgé dans les flammes, laisse des braises."),
    BIXBITE(48, "Coursier de Bixbite", EntityType.HORSE, Material.EMERALD, 0.355, 1.06, Horse.Color.BLACK, Material.LEATHER_HORSE_ARMOR,
            "La monture des légendes du serveur, traînée rouge."),
    GHAST(50, "Ghast joyeux", EntityType.HAPPY_GHAST, Material.GHAST_TEAR, 0.0, 0.0, null, null, "Il vole. Clients récents uniquement.");

    final int level;
    final String label;
    final EntityType entity;
    final Material icon;
    final double speed;
    final double jump;
    final Horse.Color color;
    final Material armor;
    final String description;

    MountType(int level, String label, EntityType entity, Material icon, double speed, double jump, Horse.Color color, Material armor,
              String description) {
        this.level = level;
        this.label = label;
        this.entity = entity;
        this.icon = icon;
        this.speed = speed;
        this.jump = jump;
        this.color = color;
        this.armor = armor;
        this.description = description;
    }

    boolean waterOnly() {
        return this == NAUTILE;
    }

    static MountType byName(String name) {
        if (name == null) {
            return null;
        }
        try {
            return valueOf(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
