package com.bixbite.lucky;

import com.bixbite.menu.Button;
import com.bixbite.menu.Menu;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.List;

/** Joueurs du lobby Lucky Island à défier (45 au plus). */
final class LuckyDuelMenu extends Menu {

    private final Player player;
    private final LuckyLobby lobby;

    LuckyDuelMenu(Player player, LuckyLobby lobby) {
        super(Component.text("Défier un joueur", NamedTextColor.DARK_RED), 5);
        this.player = player;
        this.lobby = lobby;
    }

    @Override
    protected void build() {
        List<Player> targets = lobby.available(player);
        if (targets.isEmpty()) {
            set(22, Button.decoration(Items.named(org.bukkit.Material.BARRIER,
                    Component.text("Personne d'autre au lobby", NamedTextColor.GRAY))));
            return;
        }
        for (int i = 0; i < Math.min(size(), targets.size()); i++) {
            Player target = targets.get(i);
            set(i, new Button(Items.playerHead(target, Component.text(target.getName(), NamedTextColor.GOLD),
                    Component.text("Clic : envoyer un défi", NamedTextColor.YELLOW)), event -> {
                player.closeInventory();
                lobby.queue().challenge(player, target);
            }));
        }
    }
}
