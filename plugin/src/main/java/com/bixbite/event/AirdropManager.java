package com.bixbite.event;

import com.bixbite.BixbitePlugin;
import com.bixbite.points.PointsReason;
import com.bixbite.territory.ChunkPos;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Largages : à intervalle régulier, un coffre de butin apparaît à un endroit aléatoire autour du spawn
 * (hors territoires et zones), avec annonce des coordonnées. Le premier joueur qui l'ouvre gagne des points.
 * Le coffre disparaît après airdrops.despawn-minutes. Les largages actifs ne sont pas persistés :
 * un coffre encore présent à l'arrêt reste un coffre normal.
 */
public final class AirdropManager implements Listener {

    private static final int PLACEMENT_ATTEMPTS = 20;

    private final BixbitePlugin plugin;
    private final Map<Location, Long> active = new HashMap<>(); // emplacement du coffre -> fin de vie (ms)
    private final List<Location> opened = new ArrayList<>();
    private BukkitTask spawnTask;
    private BukkitTask cleanupTask;

    public AirdropManager(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        if (!plugin.getConfig().getBoolean("airdrops.enabled", true)) {
            return;
        }
        long intervalTicks = Math.max(1L, plugin.getConfig().getLong("airdrops.interval-minutes", 10L)) * 60L * 20L;
        spawnTask = Bukkit.getScheduler().runTaskTimer(plugin, this::scheduledDrop, intervalTicks, intervalTicks);
        cleanupTask = Bukkit.getScheduler().runTaskTimer(plugin, this::despawnExpired, 20L * 30, 20L * 30);
    }

    public void stop() {
        if (spawnTask != null) {
            spawnTask.cancel();
            spawnTask = null;
        }
        if (cleanupTask != null) {
            cleanupTask.cancel();
            cleanupTask = null;
        }
    }

    private void scheduledDrop() {
        int minPlayers = plugin.getConfig().getInt("airdrops.min-players", 2);
        if (Bukkit.getOnlinePlayers().size() >= minPlayers) {
            spawnDrop();
        }
    }

    /** Fait apparaître un largage maintenant ; renvoie sa position ou null si aucun emplacement valide. */
    public Location spawnDrop() {
        World world = Bukkit.getWorld(plugin.getConfig().getString("airdrops.world", "world"));
        if (world == null && !Bukkit.getWorlds().isEmpty()) {
            world = Bukkit.getWorlds().get(0);
        }
        if (world == null) {
            return null;
        }
        Block target = findSpot(world);
        if (target == null) {
            plugin.getLogger().warning("Largage annulé : aucun emplacement libre trouvé.");
            return null;
        }
        target.setType(Material.CHEST);
        if (target.getState() instanceof Chest chest) {
            fill(chest.getBlockInventory());
        }
        Location location = target.getLocation();
        long despawnMillis = Math.max(1L, plugin.getConfig().getLong("airdrops.despawn-minutes", 5L)) * 60_000L;
        active.put(location, System.currentTimeMillis() + despawnMillis);

        Component message = Component.text("Largage ! ", NamedTextColor.GOLD, TextDecoration.BOLD)
                .append(Component.text("Un coffre de butin est tombé en x " + location.getBlockX() + ", y " + location.getBlockY()
                        + ", z " + location.getBlockZ() + " (" + world.getName() + "). Le premier à l'ouvrir gagne des points.",
                        NamedTextColor.YELLOW).decoration(TextDecoration.BOLD, false));
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendMessage(message);
            player.playSound(player.getLocation(), Sound.BLOCK_BELL_USE, 1.0f, 0.8f);
        }
        return location;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onOpen(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }
        Location location = event.getClickedBlock().getLocation();
        if (!active.containsKey(location) || opened.contains(location)) {
            return;
        }
        opened.add(location);
        Player player = event.getPlayer();
        int points = plugin.getConfig().getInt("airdrops.open-points", 25);
        if (points > 0) {
            plugin.getPointsManager().award(player, points, PointsReason.AIRDROP);
        }
        Component message = Component.text(player.getName(), NamedTextColor.WHITE)
                .append(Component.text(" a trouvé le largage !", NamedTextColor.GOLD));
        Bukkit.getOnlinePlayers().forEach(p -> p.sendMessage(message));
    }

    /** Un coffre de largage cassé n'est plus suivi (son contenu tombe au sol normalement). */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Location location = event.getBlock().getLocation();
        if (active.remove(location) != null) {
            opened.remove(location);
        }
    }

    private void despawnExpired() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<Location, Long>> it = active.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Location, Long> entry = it.next();
            if (entry.getValue() > now) {
                continue;
            }
            Block block = entry.getKey().getBlock();
            if (block.getType() == Material.CHEST && block.getState() instanceof Chest chest) {
                chest.getBlockInventory().clear();
                block.setType(Material.AIR);
            }
            opened.remove(entry.getKey());
            it.remove();
        }
    }

    /** Surface aléatoire autour du spawn, dans la bordure, hors territoire, zone et liquide. */
    private Block findSpot(World world) {
        int radius = Math.max(16, plugin.getConfig().getInt("airdrops.radius", 500));
        Location spawn = world.getSpawnLocation();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < PLACEMENT_ATTEMPTS; attempt++) {
            int x = spawn.getBlockX() + random.nextInt(-radius, radius + 1);
            int z = spawn.getBlockZ() + random.nextInt(-radius, radius + 1);
            Block ground = world.getHighestBlockAt(x, z);
            Block above = ground.getRelative(0, 1, 0);
            if (ground.isLiquid() || !ground.getType().isSolid() || !above.getType().isAir()
                    || !world.getWorldBorder().isInside(above.getLocation())) {
                continue;
            }
            if (plugin.getClaimManager().ownerAt(above) != null || plugin.getClaimManager().isReserved(ChunkPos.of(above))) {
                continue;
            }
            return above;
        }
        return null;
    }

    /** Remplit le coffre selon airdrops.loot (matériau, quantité min/max, chance) et airdrops.bixbite-min/max. */
    private void fill(Inventory inventory) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<ItemStack> items = new ArrayList<>();
        for (Map<?, ?> entry : plugin.getConfig().getMapList("airdrops.loot")) {
            Material material = Material.matchMaterial(String.valueOf(entry.get("material")));
            if (material == null || !material.isItem() || random.nextDouble() > number(entry.get("chance"), 1.0)) {
                continue;
            }
            int min = (int) Math.max(1, number(entry.get("min"), 1));
            int max = (int) Math.max(min, number(entry.get("max"), min));
            items.add(new ItemStack(material, Math.min(material.getMaxStackSize(), random.nextInt(min, max + 1))));
        }
        int bixMin = Math.max(0, plugin.getConfig().getInt("airdrops.bixbite-min", 5));
        int bixMax = Math.max(bixMin, plugin.getConfig().getInt("airdrops.bixbite-max", 20));
        int bixbite = random.nextInt(bixMin, bixMax + 1);
        if (bixbite > 0) {
            items.add(plugin.getCurrency().create(Math.min(64, bixbite)));
        }
        for (ItemStack item : items) {
            int slot = random.nextInt(inventory.getSize());
            if (inventory.getItem(slot) == null) {
                inventory.setItem(slot, item);
            } else {
                inventory.addItem(item);
            }
        }
    }

    private static double number(Object value, double fallback) {
        return value instanceof Number n ? n.doubleValue() : fallback;
    }
}
