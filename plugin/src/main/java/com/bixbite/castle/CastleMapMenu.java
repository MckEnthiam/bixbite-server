package com.bixbite.castle;

import com.bixbite.menu.Button;
import com.bixbite.menu.Menu;
import com.bixbite.model.Faction;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Liste des châteaux (54 au plus) : coordonnées et distance ; clic = la carte pointe dessus. */
final class CastleMapMenu extends Menu {

    private final Player player;
    private final CastleManager castles;
    private final CastleMap map;

    CastleMapMenu(Player player, CastleManager castles, CastleMap map) {
        super(Component.text("Carte des châteaux", NamedTextColor.DARK_RED), 6);
        this.player = player;
        this.castles = castles;
        this.map = map;
    }

    @Override
    protected void build() {
        List<Faction> factions = new ArrayList<>();
        castles.factions().forEach(f -> {
            if (f.castleSlot() != null) {
                factions.add(f);
            }
        });
        factions.sort(Comparator.comparing(Faction::displayName, String.CASE_INSENSITIVE_ORDER));
        boolean inCastleWorld = castles.isCastleWorld(player.getWorld());
        for (int i = 0; i < Math.min(size(), factions.size()); i++) {
            Faction faction = factions.get(i);
            Location center = castles.center(faction);
            Component where = Component.text("Monde castle : " + center.getBlockX() + " " + center.getBlockZ(), NamedTextColor.GRAY);
            Component distance = inCastleWorld
                    ? Component.text("À " + Math.round(Math.hypot(center.getX() - player.getX(), center.getZ() - player.getZ())) + " blocs", NamedTextColor.GRAY)
                    : Component.text("Distance visible dans le monde castle", NamedTextColor.DARK_GRAY);
            set(i, new Button(Items.named(faction.parseIcon(), Component.text("Château de " + faction.displayName(), faction.parseColor()),
                    where, distance, Component.text("Clic : pointer la carte dessus", NamedTextColor.YELLOW)),
                    event -> map.target(player, faction)));
        }
    }
}
