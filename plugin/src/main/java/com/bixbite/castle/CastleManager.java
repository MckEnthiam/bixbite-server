package com.bixbite.castle;

import com.bixbite.BixbitePlugin;
import com.bixbite.cosmetic.PackSounds;
import com.bixbite.cosmetic.TitleFont;
import com.bixbite.lobby.SurvivalGate;
import com.bixbite.model.Faction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Monde castle (worlds.castle, « bixbite_castle ») et châteaux des factions : un château par faction (Aurore et Noone
 * comprises), construit à la création de la faction (ou au démarrage s'il manque), effacé à sa dissolution.
 * Entrée par le bloc castle posé en survie, sortie par la station « Sortie » de la cour.
 */
public final class CastleManager {

    private final BixbitePlugin plugin;
    private final CastleItem items;
    private final CastleAura aura;
    private final CastleMap map;
    private final CastleExitPortal portal;
    private final CastleRaid raid;
    /** Références aux factions connues : leur château et leur bloc restent lisibles après leur suppression. */
    private final Map<String, Faction> known = new HashMap<>();
    /** D'où vient chaque joueur entré au château (retour par la sortie). */
    private final Map<UUID, Location> entries = new HashMap<>();
    private World world;

    public CastleManager(BixbitePlugin plugin) {
        this.plugin = plugin;
        this.items = new CastleItem(plugin);
        this.aura = new CastleAura(plugin, this);
        this.map = new CastleMap(plugin, this);
        this.portal = new CastleExitPortal(plugin, this);
        this.raid = new CastleRaid(plugin, this);
    }

    public void load() {
        String name = plugin.getConfig().getString("worlds.castle", "bixbite_castle");
        world = Bukkit.getWorld(name);
        if (world == null) {
            world = new WorldCreator(name).generator(new CastleTerrain()).createWorld();
        }
        if (world == null) {
            plugin.getLogger().severe("Impossible de créer le monde castle " + name + ".");
            return;
        }
        World survival = SurvivalGate.survivalWorld();
        world.setDifficulty(survival != null ? survival.getDifficulty() : Difficulty.NORMAL);
        world.setPVP(true);
        // aucun mob dans le monde castle : ni apparition naturelle, ni génération avec les chunks
        world.setGameRule(org.bukkit.GameRules.SPAWN_MOBS, false);
        world.setGameRule(org.bukkit.GameRules.SPAWN_MONSTERS, false);
        world.setGameRule(org.bukkit.GameRules.SPAWN_PATROLS, false);
        world.setGameRule(org.bukkit.GameRules.SPAWN_PHANTOMS, false);
        world.setGameRule(org.bukkit.GameRules.SPAWN_WANDERING_TRADERS, false);
        for (Faction faction : plugin.getFactionManager().allFactions().values()) {
            known.put(faction.id(), faction);
        }
        for (Faction faction : known.values()) {
            String built = faction.castleSlot() != null ? marker(faction.castleSlot()) : null;
            if (faction.castleSlot() == null || built == null) {
                build(faction); // nouvelle faction ou monde castle régénéré
            } else if (!built.equals(expected(faction))) {
                rebuild(faction, builtLevel(built)); // nouveau niveau ou nouvelle version des modèles
            }
        }
        plugin.getFactionManager().addCreationListener(faction -> {
            known.put(faction.id(), faction);
            build(faction);
        });
        plugin.getFactionManager().addRemovalListener(this::onRemoved);
        Bukkit.getPluginManager().registerEvents(new CastleListener(plugin, this), plugin);
        aura.start();
        map.start();
        portal.start();
        raid.start();
    }

    public void stop() {
        aura.stop();
        map.stop();
        portal.stop();
        raid.stop();
    }

    public CastleMap map() {
        return map;
    }

    /** Centre du château de la faction (au sol de la cour), ou null s'il n'est pas construit. */
    public Location center(Faction faction) {
        return world != null && faction.castleSlot() != null ? builder(faction).spawn() : null;
    }

    // ------------------------------------------------------------------ châteaux

    /** Construit (ou reconstruit) le château de la faction, en lui attribuant un emplacement si besoin. */
    public void build(Faction faction) {
        if (world == null) {
            return;
        }
        if (faction.castleSlot() == null) {
            faction.setCastleSlot(freeSlot());
            plugin.getSaveScheduler().markDirty();
        }
        long start = System.currentTimeMillis();
        builder(faction).build(faction, null);
        setMarker(faction);
        plugin.getLogger().info("Château de " + faction.displayName() + " construit (niveau " + faction.castleLevel()
                + ", emplacement " + faction.castleSlot() + ", " + (System.currentTimeMillis() - start) + " ms).");
    }

    /**
     * Remplace le château construit au niveau fromLevel par le modèle du niveau actuel : contenu des contenants
     * remis dans des coffres de récupération, joueurs présents ramenés à l'arrivée.
     */
    public void rebuild(Faction faction, int fromLevel) {
        if (world == null || faction.castleSlot() == null) {
            build(faction);
            return;
        }
        long start = System.currentTimeMillis();
        CastleBuilder old = builder(faction, fromLevel);
        java.util.List<org.bukkit.inventory.ItemStack> items = old.collect();
        CastleBuilder next = builder(faction);
        if (old.model.flat() > next.model.flat() || old.model.ground() != next.model.ground()) {
            old.erase();
        }
        next.build(faction, items);
        setMarker(faction);
        for (Player player : world.getPlayers()) {
            if (old.contains(player.getLocation()) || next.contains(player.getLocation())) {
                player.teleport(next.spawn());
            }
        }
        plugin.getLogger().info("Château de " + faction.displayName() + " passé du niveau " + fromLevel + " au niveau "
                + faction.castleLevel() + " (" + items.size() + " piles récupérées, " + (System.currentTimeMillis() - start) + " ms).");
    }

    /** Change le niveau du château (fin de semaine, commande admin) et le reconstruit. */
    public void setLevel(Faction faction, int level) {
        int target = Math.max(0, Math.min(CastleModel.MAX_LEVEL, level));
        int from = faction.castleLevel();
        faction.setCastleLevel(target);
        plugin.getSaveScheduler().markDirty();
        if (target != from) {
            rebuild(faction, from);
            announceLevel(faction);
        }
    }

    public static int maxLevel() {
        return CastleModel.MAX_LEVEL;
    }

    /**
     * XP de château de fin de semaine, proportionnelle aux points de la semaine (castle.points-per-xp points = 1 XP).
     * 100 XP par niveau, 1000 du niveau 3 au niveau 4 (légendaire) ; les reconstructions sont étalées pour ne pas tout faire dans le même tick.
     */
    public int awardWeeklyXp(Faction faction, long points, int order) {
        int perXp = Math.max(1, plugin.getConfig().getInt("castle.points-per-xp", 20));
        int gain = (int) Math.min(Integer.MAX_VALUE, Math.max(0, points) / perXp);
        if (gain <= 0 || faction.castleLevel() >= CastleModel.MAX_LEVEL) {
            return 0;
        }
        grantXp(faction, gain, "Château : +" + gain + " XP", 40L + order * 40L);
        return gain;
    }

    /**
     * Ajoute de l'XP de château (fin de semaine, pillage) : montées de niveau en boucle, message aux membres,
     * reconstruction après delay ticks si le niveau change.
     */
    void grantXp(Faction faction, int gain, String label, long delay) {
        if (gain <= 0 || faction.castleLevel() >= CastleModel.MAX_LEVEL) {
            return;
        }
        int xp = faction.castleXp() + gain;
        int level = faction.castleLevel();
        while (level < CastleModel.MAX_LEVEL && xp >= CastleModel.xpToNext(level)) {
            xp -= CastleModel.xpToNext(level);
            level++;
        }
        faction.setCastleXp(level >= CastleModel.MAX_LEVEL ? 0 : xp);
        plugin.getSaveScheduler().markDirty();
        Component line = Component.text(label, NamedTextColor.GOLD)
                .append(Component.text(level >= CastleModel.MAX_LEVEL ? " (niveau maximum)" : " (" + faction.castleXp() + " / " + CastleModel.xpToNext(level) + ")", NamedTextColor.GRAY));
        for (java.util.UUID id : faction.members().keySet()) {
            Player member = Bukkit.getPlayer(id);
            if (member != null) {
                member.sendMessage(line);
            }
        }
        int target = level;
        if (target != faction.castleLevel()) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> setLevel(faction, target), delay);
        } else {
            refreshHolograms(faction);
        }
    }

    /** Retire de l'XP de château (pillage) sans jamais faire perdre de niveau. */
    void takeXp(Faction faction, int amount) {
        faction.setCastleXp(Math.max(0, faction.castleXp() - amount));
        plugin.getSaveScheduler().markDirty();
        refreshHolograms(faction);
    }

    private void refreshHolograms(Faction faction) {
        if (world != null && faction.castleSlot() != null) {
            builder(faction).holograms(faction);
        }
    }

    /** Emplacement du cœur du château, ou null s'il n'est pas construit. */
    Location heart(Faction faction) {
        return world != null && faction.castleSlot() != null ? builder(faction).heart() : null;
    }

    /** Vrai si ce lieu est dans l'emprise du château de la faction. */
    boolean inside(Faction faction, Location location) {
        return world != null && faction.castleSlot() != null && location.getWorld() != null
                && location.getWorld().equals(world) && builder(faction).contains(location);
    }

    World world() {
        return world;
    }

    private void announceLevel(Faction faction) {
        Component title = Component.text("Château niveau " + faction.castleLevel(), faction.parseColor());
        for (java.util.UUID id : faction.members().keySet()) {
            Player member = Bukkit.getPlayer(id);
            if (member != null) {
                TitleFont.showTitle(member, Title.title(title, Component.text("Votre château s'agrandit", NamedTextColor.GRAY),
                        Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofMillis(700))));
                PackSounds.FANFARE.play(member, 1f, 1f);
            }
        }
    }

    // ------------------------------------------------------------------ marqueur « château construit » (PDC du monde)

    private org.bukkit.NamespacedKey markerKey(int slot) {
        return new org.bukkit.NamespacedKey(plugin, "castle_slot_" + slot);
    }

    private String marker(int slot) {
        return world.getPersistentDataContainer().get(markerKey(slot), org.bukkit.persistence.PersistentDataType.STRING);
    }

    private String expected(Faction faction) {
        return faction.id() + ":" + faction.castleLevel() + ":" + CastleBuilder.VERSION;
    }

    private static int builtLevel(String marker) {
        String[] p = marker.split(":");
        try {
            return p.length == 3 ? Integer.parseInt(p[1]) : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void setMarker(Faction faction) {
        world.getPersistentDataContainer().set(markerKey(faction.castleSlot()), org.bukkit.persistence.PersistentDataType.STRING, expected(faction));
    }

    private int freeSlot() {
        Set<Integer> used = new HashSet<>();
        for (Faction faction : known.values()) {
            if (faction.castleSlot() != null) {
                used.add(faction.castleSlot());
            }
        }
        int slot = 0;
        while (used.contains(slot)) {
            slot++;
        }
        return slot;
    }

    private CastleBuilder builder(Faction faction) {
        return builder(faction, faction.castleLevel());
    }

    private CastleBuilder builder(Faction faction, int level) {
        int spacing = Math.max(500, plugin.getConfig().getInt("castle.spacing", 4000));
        int slot = faction.castleSlot();
        return new CastleBuilder(world, CastlePlots.centerX(slot, spacing), CastlePlots.centerZ(slot, spacing), level);
    }

    private void onRemoved(String factionId) {
        Faction faction = known.remove(factionId);
        if (faction == null) {
            return;
        }
        Block placed = parse(faction.castleBlock());
        if (placed != null && placed.getType() == Material.LODESTONE) {
            placed.setType(Material.AIR);
        }
        aura.forget(factionId);
        if (faction.castleSlot() != null && world != null) {
            builder(faction).erase();
            world.getPersistentDataContainer().remove(markerKey(faction.castleSlot()));
            plugin.getLogger().info("Château de " + faction.displayName() + " effacé, emplacement " + faction.castleSlot() + " libéré.");
        }
    }

    // ------------------------------------------------------------------ entrée et sortie

    void enter(Player player, Faction owner, Block from) {
        if (world == null) {
            return;
        }
        if (owner.castleSlot() == null) {
            build(owner);
        }
        com.bixbite.pvp.CombatTagManager combat = plugin.getCombatTagManager();
        if (combat != null && combat.isTagged(player)) {
            player.sendMessage(Component.text("Impossible d'entrer au château en combat (encore " + combat.secondsLeft(player) + " s).", NamedTextColor.RED));
            PackSounds.DENY.play(player, 0.8f, 1f);
            return;
        }
        entries.put(player.getUniqueId(), from.getLocation().add(0.5, 1, 0.5).setDirection(player.getLocation().getDirection()));
        plugin.getTeleportManager().warmup().now(player, builder(owner).spawn(), "château de " + owner.displayName());
        PackSounds.GONG.play(player, 1f, 1f);
        TitleFont.showTitle(player, Title.title(Component.text("Château de " + owner.displayName(), owner.parseColor()),
                Component.text(isMember(player, owner) ? "Bienvenue chez vous" : "Vous êtes en territoire ennemi", NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(2), Duration.ofMillis(700))));
    }

    void exit(Player player) {
        Location back = entries.remove(player.getUniqueId());
        if (back == null || back.getWorld() == null) {
            World survival = SurvivalGate.survivalWorld();
            back = survival != null ? survival.getSpawnLocation() : null;
        }
        if (back != null) {
            plugin.getTeleportManager().warmup().now(player, back, "monde survie");
            PackSounds.PORTAL.play(player, 0.8f, 1.2f);
        }
    }

    /** Vrai si ce bloc est la station « Sortie » d'un château. */
    boolean isExit(Block block) {
        if (block.getType() != Material.CRYING_OBSIDIAN || !block.getWorld().equals(world)) {
            return false;
        }
        for (Faction faction : known.values()) {
            if (faction.castleSlot() != null && builder(faction).exitStation().getBlock().equals(block)) {
                return true;
            }
        }
        return false;
    }

    /** Stations « Sortie » de tous les châteaux construits. */
    java.util.List<Location> exitStations() {
        java.util.List<Location> out = new java.util.ArrayList<>();
        if (world != null) {
            for (Faction faction : known.values()) {
                if (faction.castleSlot() != null) {
                    out.add(builder(faction).exitStation());
                }
            }
        }
        return out;
    }

    private boolean isMember(Player player, Faction faction) {
        Faction own = plugin.getFactionManager().getFactionOf(player.getUniqueId());
        return own != null && own.id().equals(faction.id());
    }

    // ------------------------------------------------------------------ bloc castle

    CastleItem items() {
        return items;
    }

    CastleAura aura() {
        return aura;
    }

    Iterable<Faction> factions() {
        return known.values();
    }

    /** Faction dont le bloc castle posé est ce bloc, ou null. */
    public Faction ownerOfPlaced(Block block) {
        if (block.getType() != Material.LODESTONE) {
            return null;
        }
        String key = format(block);
        for (Faction faction : known.values()) {
            if (key.equals(faction.castleBlock())) {
                return faction;
            }
        }
        return null;
    }

    /** Vrai si l'objet est un bloc castle (valide ou non) : la protection des territoires le laisse passer. */
    public boolean isCastleItem(org.bukkit.inventory.ItemStack item) {
        return items.read(item) != null;
    }

    public boolean isCastleWorld(World other) {
        return world != null && world.equals(other);
    }

    static String format(Block block) {
        return block.getWorld().getName() + ";" + block.getX() + ";" + block.getY() + ";" + block.getZ();
    }

    static Block parse(String value) {
        if (value == null) {
            return null;
        }
        String[] p = value.split(";");
        World w = p.length == 4 ? Bukkit.getWorld(p[0]) : null;
        if (w == null) {
            return null;
        }
        try {
            return w.getBlockAt(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
