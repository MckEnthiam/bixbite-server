package com.bixbite.teleport;

import com.bixbite.BixbitePlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;

/** /tpa, /tpahere, /tpaccept, /tpdeny, /spawn, /rtp. */
public final class TeleportCommand implements CommandExecutor, TabCompleter {

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Commande réservée aux joueurs.");
            return true;
        }
        TeleportManager tp = BixbitePlugin.getInstance().getTeleportManager();
        switch (command.getName()) {
            case "tpa", "tpahere" -> {
                Player target = args.length >= 1 ? Bukkit.getPlayerExact(args[0]) : null;
                if (target == null) {
                    player.sendMessage(Component.text("Usage : /" + command.getName() + " <joueur en ligne>", NamedTextColor.RED));
                } else {
                    tp.request(player, target, command.getName().equals("tpahere"));
                }
            }
            case "tpaccept" -> tp.accept(player);
            case "tpdeny" -> tp.deny(player);
            case "rtp" -> {
                org.bukkit.World world = com.bixbite.lobby.SurvivalGate.survivalWorld();
                org.bukkit.block.Block spot = com.bixbite.event.SurfaceFinder.randomSurface(BixbitePlugin.getInstance(), world,
                        BixbitePlugin.getInstance().getConfig().getInt("rtp.radius", 1500));
                if (spot == null) {
                    player.sendMessage(Component.text("Aucun lieu libre trouvé, réessayez.", NamedTextColor.RED));
                } else {
                    org.bukkit.Location target = spot.getLocation().add(0.5, 1, 0.5);
                    tp.warmup().start(player, () -> target, "x " + target.getBlockX() + ", z " + target.getBlockZ());
                }
            }
            case "hub" -> {
                com.bixbite.lobby.LobbyWorld lobby = BixbitePlugin.getInstance().getLobbyWorld();
                if (lobby == null || lobby.world() == null) {
                    player.sendMessage(Component.text("Le lobby n'est pas disponible.", NamedTextColor.RED));
                } else if (lobby.isLobby(player.getWorld())) {
                    player.teleport(lobby.spawn());
                } else {
                    tp.warmup().start(player, lobby::spawn, "lobby");
                }
            }
            case "spawn" -> tp.warmup().start(player, () -> {
                com.bixbite.spawn.SpawnPoint spawn = BixbitePlugin.getInstance().getSpawnPoint();
                return spawn != null && spawn.arrival() != null ? spawn.arrival()
                        : com.bixbite.lobby.SurvivalGate.survivalWorld().getSpawnLocation().add(0.5, 0, 0.5);
            }, "spawn");
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 1 && (command.getName().equals("tpa") || command.getName().equals("tpahere"))) {
            String start = args[0].toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(start) && !n.equals(sender.getName())).toList();
        }
        return List.of();
    }
}
