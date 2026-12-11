package com.bixbite.lucky;

import com.bixbite.BixbitePlugin;
import com.bixbite.cosmetic.PackSounds;
import com.bixbite.model.PlayerData;
import com.bixbite.teleport.TeleportEffects;
import com.bixbite.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Display;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Lobby Lucky Island : le lucky block géant tourne et flotte au centre (clic = file d'attente), hologrammes (file,
 * meilleurs joueurs), barre d'objets (jouer, défier, statistiques, retour au hub). Mode aventure, aucun dégât.
 */
final class LuckyLobby implements Listener {

    private enum Entry {
        PLAY(0, Material.SPONGE, "Jouer (file d'attente)", NamedTextColor.YELLOW),
        DUEL(2, Material.IRON_SWORD, "Défier un joueur", NamedTextColor.GOLD),
        STATS(4, Material.BOOK, "Mes statistiques", NamedTextColor.GOLD),
        HUB(8, Material.DARK_OAK_DOOR, "Retour au hub", NamedTextColor.RED);

        final int slot;
        final Material material;
        final String label;
        final NamedTextColor color;

        Entry(int slot, Material material, String label, NamedTextColor color) {
            this.slot = slot;
            this.material = material;
            this.label = label;
            this.color = color;
        }
    }

    private static final float GIANT_SCALE = 4.2f;

    private final BixbitePlugin plugin;
    private final LuckyWorld world;
    private final LuckyMatches matches;
    private final LuckyQueue queue;
    private final NamespacedKey key;
    private ItemDisplay giant;
    private Interaction hitbox;
    private final List<ArmorStand> lines = new ArrayList<>();
    private BukkitTask task;
    private long tick;
    private int burst;

    LuckyLobby(BixbitePlugin plugin, LuckyWorld world, LuckyMatches matches) {
        this.plugin = plugin;
        this.world = world;
        this.matches = matches;
        this.queue = new LuckyQueue(matches);
        this.key = new NamespacedKey(plugin, "lucky_item");
    }

    LuckyQueue queue() {
        return queue;
    }

    void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 4L);
    }

    void stop() {
        if (task != null) {
            task.cancel();
        }
        removeEntities();
    }

    // ------------------------------------------------------------------ joueurs

    /** Envoie le joueur au lobby du mini-jeu (depuis n'importe où) et le prépare. */
    void enter(Player player) {
        if (!player.getWorld().equals(world.world())) {
            TeleportEffects.beam(player.getLocation());
        }
        matches.teleport(player, world.lobbySpawn());
        TeleportEffects.arrive(player);
        prepare(player);
    }

    void prepare(Player player) {
        if (player.getGameMode() == GameMode.SURVIVAL) {
            player.setGameMode(GameMode.ADVENTURE);
        }
        player.getActivePotionEffects().forEach(e -> player.removePotionEffect(e.getType()));
        player.setHealth(Objects.requireNonNull(player.getAttribute(Attribute.MAX_HEALTH)).getValue());
        player.setFoodLevel(20);
        player.setFireTicks(0);
        player.getInventory().clear();
        for (Entry entry : Entry.values()) {
            ItemStack item = Items.named(entry.material, Component.text(entry.label, entry.color), Component.text("Clic droit", NamedTextColor.GRAY));
            item.editMeta(meta -> meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, entry.name()));
            player.getInventory().setItem(entry.slot, item);
        }
        player.getInventory().setHeldItemSlot(0);
    }

    void leaveToHub(Player player) {
        queue.remove(player);
        com.bixbite.lobby.LobbyWorld hub = plugin.getLobbyWorld();
        if (hub == null || hub.world() == null) {
            return;
        }
        player.getInventory().clear();
        TeleportEffects.beam(player.getLocation());
        player.teleport(hub.spawn());
        TeleportEffects.arrive(player);
    }

    private void stats(Player player) {
        PlayerData data = plugin.getFactionManager().getOrCreatePlayerData(player.getUniqueId(), player.getName());
        int games = data.luckyWins() + data.luckyLosses();
        player.sendMessage(Component.text("Lucky Island : ", NamedTextColor.GOLD)
                .append(Component.text(data.luckyWins() + " victoire(s), " + data.luckyLosses() + " défaite(s)"
                        + (games > 0 ? ", " + Math.round(100.0 * data.luckyWins() / games) + " % de victoires" : ""), NamedTextColor.GRAY)));
    }

    /** Le lucky block géant s'emballe quand un duel commence. */
    void celebrate() {
        burst = 10;
        if (giant != null && giant.isValid()) {
            for (Player near : giant.getLocation().getNearbyPlayers(40)) {
                PackSounds.LUCKY.playAt(near, giant.getLocation(), 1f, 0.8f);
            }
        }
    }

    // ------------------------------------------------------------------ décor vivant

    private void tick() {
        tick++;
        World w = world.world();
        Location center = world.giantBlock();
        if (w == null || !w.isChunkLoaded(0, 0)) {
            removeEntities();
            return;
        }
        if (giant == null || !giant.isValid() || hitbox == null || !hitbox.isValid() || lines.stream().anyMatch(l -> !l.isValid())) {
            removeEntities();
            spawnEntities(center);
        }
        float angle = (float) (tick * (burst > 0 ? 0.9 : 0.12));
        float bob = (float) Math.sin(tick * 0.15) * 0.35f;
        if (burst > 0) {
            burst--;
            w.spawnParticle(Particle.TOTEM_OF_UNDYING, center, 20, 1.5, 1.5, 1.5, 0.4);
        }
        giant.setInterpolationDelay(0);
        giant.setInterpolationDuration(4);
        giant.setTransformation(new Transformation(new Vector3f(0, bob, 0), new Quaternionf().rotateY(angle).rotateX(burst > 0 ? angle * 0.5f : 0.18f),
                new Vector3f(GIANT_SCALE, GIANT_SCALE, GIANT_SCALE), new Quaternionf()));
        if (tick % 2 == 0) {
            w.spawnParticle(Particle.WAX_OFF, center, 4, 2.2, 2.2, 2.2, 0.6);
        }
        if (tick % 10 == 0) {
            updateLines();
        }
    }

    private void spawnEntities(Location center) {
        World w = center.getWorld();
        ItemStack block = new ItemStack(Material.SPONGE);
        giant = w.spawn(center, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setItemStack(block);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setBrightness(new Display.Brightness(15, 15));
        });
        hitbox = w.spawn(center.clone().subtract(0, 2.6, 0), Interaction.class, i -> {
            i.setPersistent(false);
            i.setInteractionWidth(4.6f);
            i.setInteractionHeight(5.2f);
            i.setResponsive(true);
        });
        double[] heights = {9.2, 8.85, 8.5};
        for (double h : heights) {
            lines.add(stand(new Location(w, 0.5, LuckyWorld.LOBBY_Y + h, 0.5)));
        }
        for (int i = 0; i < 6; i++) {
            lines.add(stand(new Location(w, -9.5, LuckyWorld.LOBBY_Y + 4.2 - i * 0.3, 0.5)));
        }
        updateLines();
    }

    private ArmorStand stand(Location at) {
        return at.getWorld().spawn(at, ArmorStand.class, s -> {
            s.setPersistent(false);
            s.setMarker(true);
            s.setInvisible(true);
            s.setGravity(false);
            s.setInvulnerable(true);
            s.setCustomNameVisible(true);
            s.customName(Component.empty());
        });
    }

    private void updateLines() {
        if (lines.size() < 9) {
            return;
        }
        lines.get(0).customName(Component.text("LUCKY ISLAND", NamedTextColor.GOLD, TextDecoration.BOLD));
        lines.get(1).customName(Component.text("Duel 1 contre 1 - cliquez sur le lucky block", NamedTextColor.YELLOW));
        int waiting = queue.size();
        lines.get(2).customName(Component.text(waiting == 0 ? "Personne en file" : waiting + " en file d'attente", NamedTextColor.GRAY));
        lines.get(3).customName(Component.text("Meilleurs joueurs", NamedTextColor.GOLD, TextDecoration.BOLD));
        List<PlayerData> top = plugin.getFactionManager().allPlayers().values().stream()
                .filter(d -> d.luckyWins() > 0)
                .sorted(Comparator.comparingInt(PlayerData::luckyWins).reversed()).limit(5).toList();
        for (int i = 0; i < 5; i++) {
            Component text = i < top.size()
                    ? Component.text((i + 1) + ". ", NamedTextColor.YELLOW).append(Component.text(top.get(i).lastKnownName() + " - " + top.get(i).luckyWins() + " victoire(s)", NamedTextColor.WHITE))
                    : Component.text((i + 1) + ". -", NamedTextColor.DARK_GRAY);
            lines.get(4 + i).customName(text);
        }
    }

    private void removeEntities() {
        if (giant != null) {
            giant.remove();
        }
        if (hitbox != null) {
            hitbox.remove();
        }
        lines.forEach(ArmorStand::remove);
        lines.clear();
        giant = null;
        hitbox = null;
    }

    // ------------------------------------------------------------------ interactions

    @EventHandler
    public void onGiantClick(PlayerInteractEntityEvent event) {
        if (hitbox != null && event.getRightClicked().equals(hitbox)) {
            event.setCancelled(true);
            if (!com.bixbite.auth.AuthManager.locked(event.getPlayer())) {
                queue.toggle(event.getPlayer());
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onItemUse(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND || !LuckyWorld.isLucky(player.getWorld()) || com.bixbite.auth.AuthManager.locked(player)
                || (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK)) {
            return;
        }
        ItemStack item = event.getItem();
        String id = item != null && item.hasItemMeta() ? item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING) : null;
        if (id == null) {
            return;
        }
        event.setCancelled(true);
        switch (Entry.valueOf(id)) {
            case PLAY -> queue.toggle(player);
            case DUEL -> new LuckyDuelMenu(player, this).open(player);
            case STATS -> stats(player);
            case HUB -> leaveToHub(player);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player && LuckyWorld.isLucky(player.getWorld()) && !matches.inMatch(player)
                && player.getGameMode() != GameMode.CREATIVE && event.getClickedInventory() == player.getInventory()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        if (LuckyWorld.isLucky(event.getPlayer().getWorld()) && !matches.inMatch(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    /** Joueurs disponibles au lobby (pour le menu de défi). */
    List<Player> available(Player except) {
        List<Player> out = new ArrayList<>();
        for (Player p : world.world().getPlayers()) {
            if (!p.equals(except) && !matches.inMatch(p)) {
                out.add(p);
            }
        }
        return out;
    }
}
