package com.bixbite.points;

import com.bixbite.BixbitePlugin;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.configuration.ConfigurationSection;

import java.util.*;

/**
 * Gère la configuration et l'évaluation de la valeur en points des blocs minés.
 */
public final class BlockPointsConfig {

    public record BlockValueInfo(int points, String origin) {}

    private final BixbitePlugin plugin;
    private int defaultValue = 0;
    private final Set<Material> ignoredBlocks = new HashSet<>();
    private final Map<Material, Integer> overrides = new EnumMap<>(Material.class);
    private final Map<String, Integer> tagOverrides = new LinkedHashMap<>();

    public BlockPointsConfig(BixbitePlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    /** Recharge la configuration des points de blocs à chaud. */
    public void reload() {
        ignoredBlocks.clear();
        overrides.clear();
        tagOverrides.clear();

        ConfigurationSection section = plugin.getConfig().getConfigurationSection("points.block-break");
        if (section == null) {
            defaultValue = 0;
            return;
        }

        defaultValue = section.getInt("default-value", 0);

        List<String> ignoredList = section.getStringList("ignored-blocks");
        for (String name : ignoredList) {
            Material mat = Material.matchMaterial(name);
            if (mat != null) {
                ignoredBlocks.add(mat);
            }
        }

        ConfigurationSection overridesSec = section.getConfigurationSection("overrides");
        if (overridesSec != null) {
            for (String key : overridesSec.getKeys(false)) {
                Material mat = Material.matchMaterial(key);
                if (mat != null) {
                    overrides.put(mat, overridesSec.getInt(key));
                }
            }
        }

        ConfigurationSection tagSec = section.getConfigurationSection("tag-overrides");
        if (tagSec != null) {
            for (String key : tagSec.getKeys(false)) {
                tagOverrides.put(key.toUpperCase(Locale.ROOT), tagSec.getInt(key));
            }
        }
    }

    /**
     * Évalue les points et l'origine pour un matériau donné.
     */
    public BlockValueInfo evaluate(Material material) {
        if (material == null) {
            return new BlockValueInfo(0, "inconnu (null)");
        }
        if (!material.isBlock()) {
            return new BlockValueInfo(0, "non-bloc");
        }

        // 1. Liste des blocs explicitement ignorés
        if (ignoredBlocks.contains(material)) {
            return new BlockValueInfo(0, "ignoré (ignored-blocks)");
        }

        // 2. Surcharge directe par Material
        Integer direct = overrides.get(material);
        if (direct != null) {
            return new BlockValueInfo(direct, "surcharge (" + material.name() + ")");
        }

        // 3. Surcharges par Tags Bukkit
        for (Map.Entry<String, Integer> entry : tagOverrides.entrySet()) {
            String tagName = entry.getKey();
            Tag<Material> tag = resolveTag(tagName);
            if (tag != null && tag.isTagged(material)) {
                return new BlockValueInfo(entry.getValue(), "tag (#" + tagName + ")");
            }
        }

        // 4. Valeur par défaut
        return new BlockValueInfo(defaultValue, "défaut (" + defaultValue + ")");
    }

    @SuppressWarnings("unchecked")
    private Tag<Material> resolveTag(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        // Correspondances usuelles avec les constantes Bukkit Tag
        switch (lower) {
            case "logs": return Tag.LOGS;
            case "leaves": return Tag.LEAVES;
            case "flowers": return Tag.FLOWERS;
            case "crops": return Tag.CROPS;
            case "sand": return Tag.SAND;
            case "ice": return Tag.ICE;
            default:
                try {
                    return Bukkit.getTag(Tag.REGISTRY_BLOCKS, NamespacedKey.minecraft(lower), Material.class);
                } catch (Exception e) {
                    return null;
                }
        }
    }

    public int getDefaultValue() {
        return defaultValue;
    }

    public Set<Material> getIgnoredBlocks() {
        return Collections.unmodifiableSet(ignoredBlocks);
    }

    public Map<Material, Integer> getOverrides() {
        return Collections.unmodifiableMap(overrides);
    }
}
