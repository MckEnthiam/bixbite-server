package com.bixbite.castle;

import com.bixbite.BixbitePlugin;
import com.bixbite.cosmetic.PackSounds;
import com.bixbite.model.Faction;
import com.bixbite.model.Role;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * /cblock : état du bloc castle ; /cblock get : obtenir le bloc (s'il n'y en a aucun en circulation) ;
 * /cblock revoque : l'annuler, seulement s'il est posé, dans l'inventaire d'un membre en ligne, ou détruit.
 * Réservé au chef ; pour Aurore et Noone, aux administrateurs. Un admin peut viser une faction : /cblock get <id>.
 */
public final class CastleCommand implements TabExecutor {

    private final BixbitePlugin plugin;
    private final CastleManager castles;

    public CastleCommand(BixbitePlugin plugin, CastleManager castles) {
        this.plugin = plugin;
        this.castles = castles;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Commande réservée aux joueurs.");
            return true;
        }
        Faction faction = args.length >= 2 && player.isOp()
                ? plugin.getFactionManager().getFaction(args[1])
                : plugin.getFactionManager().getFactionOf(player.getUniqueId());
        if (faction == null) {
            deny(player, "Faction introuvable.");
            return true;
        }
        String sub = args.length == 0 ? "" : args[0].toLowerCase();
        if (sub.isEmpty()) {
            status(player, faction);
            return true;
        }
        if (!sub.equals("get") && !sub.equals("revoque") && !sub.equals("revoke")) {
            deny(player, "Usage : /cblock [get | revoque]");
            return true;
        }
        if (!player.isOp()) {
            if (faction.isBaseFaction()) {
                deny(player, "Le bloc castle d'" + faction.displayName() + " est géré par les administrateurs.");
                return true;
            }
            if (plugin.getFactionManager().getRoleOf(player.getUniqueId()) != Role.LEADER) {
                deny(player, "Seul le chef de la faction gère le bloc castle.");
                return true;
            }
        }
        if (sub.equals("get")) {
            get(player, faction);
        } else {
            revoke(player, faction);
        }
        return true;
    }

    private void status(Player player, Faction faction) {
        String state;
        if (faction.castleToken() == null) {
            state = "aucun bloc. Le chef peut faire /cblock get.";
        } else if (faction.castleBlock() != null) {
            Block b = CastleManager.parse(faction.castleBlock());
            state = b != null ? "posé en " + b.getX() + " " + b.getY() + " " + b.getZ() + "." : "posé.";
        } else if (faction.isCastleDestroyed()) {
            state = "détruit. Le chef peut le révoquer.";
        } else {
            state = "en circulation (dans un inventaire ou un coffre).";
        }
        player.sendMessage(Component.text("Bloc castle de " + faction.displayName() + " : ", NamedTextColor.GOLD)
                .append(Component.text(state, NamedTextColor.GRAY)));
    }

    private void get(Player player, Faction faction) {
        if (faction.castleToken() != null) {
            deny(player, "Votre faction a déjà un bloc castle. Perdu ? /cblock revoque d'abord.");
            return;
        }
        if (faction.castleSlot() == null) {
            castles.build(faction);
        }
        long token = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
        faction.setCastleToken(token);
        faction.setCastleBlock(null);
        faction.setCastleDestroyed(false);
        plugin.getSaveScheduler().markDirty();
        ItemStack item = castles.items().create(faction, token);
        Map<Integer, ItemStack> left = player.getInventory().addItem(item);
        left.values().forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
        player.sendMessage(Component.text("Bloc castle obtenu. Posez-le dans le monde survie : il mène au château de "
                + faction.displayName() + ".", NamedTextColor.GREEN));
        PackSounds.PORTAL.play(player, 1f, 1.3f);
    }

    private void revoke(Player player, Faction faction) {
        if (faction.castleToken() == null) {
            deny(player, "Aucun bloc castle à révoquer. /cblock get pour en obtenir un.");
            return;
        }
        long token = faction.castleToken();
        boolean allowed = faction.isCastleDestroyed();
        Block placed = CastleManager.parse(faction.castleBlock());
        if (faction.castleBlock() != null) {
            allowed = true;
            if (placed != null && placed.getType() == Material.LODESTONE) {
                placed.setType(Material.AIR);
            }
        }
        if (!allowed) {
            allowed = removeFromMembers(faction, token);
        }
        if (!allowed) {
            deny(player, "Impossible : le bloc castle n'est ni posé, ni chez un membre en ligne. Il est aux mains d'une autre faction ou dans un coffre.");
            return;
        }
        castles.aura().forget(faction.id());
        faction.setCastleToken(null);
        faction.setCastleBlock(null);
        faction.setCastleDestroyed(false);
        plugin.getSaveScheduler().markDirty();
        player.sendMessage(Component.text("Bloc castle révoqué. /cblock get pour en obtenir un nouveau.", NamedTextColor.GREEN));
        PackSounds.CLICK.play(player, 1f, 0.8f);
    }

    /** Retire le bloc castle de l'inventaire d'un membre en ligne ; vrai si trouvé. */
    private boolean removeFromMembers(Faction faction, long token) {
        boolean found = false;
        for (Player member : Bukkit.getOnlinePlayers()) {
            Faction f = plugin.getFactionManager().getFactionOf(member.getUniqueId());
            if (f == null || !f.id().equals(faction.id())) {
                continue;
            }
            ItemStack[] contents = member.getInventory().getContents();
            for (int i = 0; i < contents.length; i++) {
                CastleItem.Tag tag = castles.items().read(contents[i]);
                if (tag != null && tag.factionId().equals(faction.id()) && tag.token() == token) {
                    member.getInventory().setItem(i, null);
                    found = true;
                }
            }
            CastleItem.Tag cursor = castles.items().read(member.getItemOnCursor());
            if (cursor != null && cursor.factionId().equals(faction.id()) && cursor.token() == token) {
                member.setItemOnCursor(null);
                found = true;
            }
        }
        return found;
    }

    private void deny(Player player, String message) {
        player.sendMessage(Component.text(message, NamedTextColor.RED));
        PackSounds.DENY.play(player, 0.8f, 1f);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("get", "revoque").stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }
        if (args.length == 2 && sender.isOp()) {
            return plugin.getFactionManager().allFactions().keySet().stream().filter(s -> s.startsWith(args[1].toLowerCase())).toList();
        }
        return List.of();
    }
}
