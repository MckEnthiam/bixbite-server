package com.bixbite.pvp;

import com.bixbite.BixbitePlugin;
import com.bixbite.relation.Relation;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** Pas de dégâts entre membres d'une même faction (pvp.friendly-fire) ni entre alliés (pvp.ally-damage). */
public final class FriendlyFireListener implements Listener {

    private final BixbitePlugin plugin;

    public FriendlyFireListener(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (com.bixbite.lucky.LuckyWorld.isLucky(event.getEntity().getWorld())) {
            return; // mini-jeu Lucky Island : hors économie et règles de survie
        }
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = PvpDamage.attacker(event.getDamager());
        if (attacker == null || attacker.equals(victim)) {
            return;
        }
        Relation relation = plugin.getRelationService().between(attacker.getUniqueId(), victim.getUniqueId());
        boolean blocked = (relation == Relation.SAME && !plugin.getConfig().getBoolean("pvp.friendly-fire", false))
                || (relation == Relation.ALLY && !plugin.getConfig().getBoolean("pvp.ally-damage", false));
        if (blocked) {
            event.setCancelled(true);
            attacker.sendActionBar(Component.text(relation == Relation.SAME ? "Membre de votre faction" : "Faction alliée",
                    NamedTextColor.GREEN));
        }
    }
}
