package com.bixbite.market;

import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

/** Une offre du marché de faction : un lot d'objets contre des Bixbite du trésor (lue dans market.offers). */
public record MarketOffer(Material material, int amount, long price) {

    /** Lit les offres valides de la config ; les lignes invalides sont ignorées avec un avertissement. */
    public static List<MarketOffer> load(FileConfiguration config, Logger logger) {
        List<MarketOffer> offers = new ArrayList<>();
        for (Map<?, ?> raw : config.getMapList("market.offers")) {
            Material material = Material.matchMaterial(String.valueOf(raw.get("material")).toUpperCase(Locale.ROOT));
            int amount = raw.get("amount") instanceof Number n ? n.intValue() : 1;
            long price = raw.get("price") instanceof Number n ? n.longValue() : -1;
            if (material == null || !material.isItem() || amount < 1 || amount > material.getMaxStackSize() || price < 0) {
                logger.warning("market.offers : offre ignorée " + raw);
                continue;
            }
            offers.add(new MarketOffer(material, amount, price));
        }
        return offers;
    }
}
