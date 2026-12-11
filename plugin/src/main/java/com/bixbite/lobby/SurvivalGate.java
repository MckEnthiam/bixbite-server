package com.bixbite.lobby;

import com.bixbite.BixbitePlugin;
import com.bixbite.event.SurfaceFinder;
import com.bixbite.model.PlayerData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.Locale;

/**
 * Passage lobby -> survie par le portail : dernière position dans le monde survie (jamais Lucky Island ni castle), sinon un endroit libre au
 * hasard (rayon rtp.radius autour du spawn du monde survie). La position est mémorisée quand on quitte la survie
 * pour le lobby (PlayerData.survivalLocation).
 */
public final class SurvivalGate {

    private SurvivalGate() {
    }

    public static void send(Player player) {
        BixbitePlugin plugin = BixbitePlugin.getInstance();
        PlayerData data = plugin.getFactionManager().getOrCreatePlayerData(player.getUniqueId(), player.getName());
        Location target = safe(parse(data.survivalLocation()));
        if (target == null && plugin.getSpawnPoint() != null && plugin.getSpawnPoint().arrival() != null) {
            // première entrée en survie : le kiosque du spawn, où le dé géant envoie au hasard
            target = plugin.getSpawnPoint().arrival();
            player.sendMessage(Component.text("Bienvenue dans le monde survie ! Lancez le dé géant du kiosque pour partir à l'aventure.", NamedTextColor.GOLD));
        }
        if (target == null) {
            World survival = survivalWorld();
            Block spot = SurfaceFinder.randomSurface(plugin, survival, plugin.getConfig().getInt("rtp.radius", 1500));
            target = spot != null ? spot.getLocation().add(0.5, 1, 0.5) : survival.getSpawnLocation();
            player.sendMessage(Component.text("Bienvenue dans le monde survie. Trouvez un coin et fondez votre base !", NamedTextColor.GOLD));
        }
        plugin.getTeleportManager().warmup().now(player, target, "monde survie");
    }

    public static World survivalWorld() {
        BixbitePlugin plugin = BixbitePlugin.getInstance();
        World world = Bukkit.getWorld(plugin.getConfig().getString("worlds.survival", "world"));
        return world != null ? world : Bukkit.getWorlds().getFirst();
    }

    static String format(Location l) {
        return String.format(Locale.ROOT, "%s;%.2f;%.2f;%.2f;%.1f;%.1f",
                l.getWorld().getName(), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch());
    }

    /**
     * Position sûre près de la position mémorisée : si elle est prise dans un bloc ou au-dessus du vide (monde
     * régénéré depuis), le joueur arrive sur le plus haut bloc de la même colonne.
     */
    private static Location safe(Location target) {
        if (target == null) {
            return null;
        }
        Block feet = target.getBlock();
        boolean stuck = feet.getType().isSolid() || feet.getRelative(0, 1, 0).getType().isSolid();
        boolean ground = false;
        for (int k = 1; k <= 6 && !ground; k++) {
            Block below = feet.getRelative(0, -k, 0);
            ground = below.getType().isSolid() || below.isLiquid();
        }
        if (!stuck && ground) {
            return target;
        }
        Block top = target.getWorld().getHighestBlockAt(target.getBlockX(), target.getBlockZ());
        return new Location(target.getWorld(), top.getX() + 0.5, top.getY() + 1, top.getZ() + 0.5, target.getYaw(), target.getPitch());
    }

    static Location parse(String value) {
        if (value == null) {
            return null;
        }
        String[] p = value.split(";");
        World world = p.length == 6 ? Bukkit.getWorld(p[0]) : null;
        if (world == null || !world.equals(survivalWorld())) {
            return null;
        }
        try {
            return new Location(world, Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]),
                    Float.parseFloat(p[4]), Float.parseFloat(p[5]));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
