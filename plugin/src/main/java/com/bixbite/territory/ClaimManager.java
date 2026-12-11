package com.bixbite.territory;

import com.bixbite.BixbitePlugin;
import com.bixbite.manager.FactionManager;
import com.bixbite.model.Faction;
import com.bixbite.model.Role;
import com.bixbite.storage.JsonFile;
import com.google.gson.reflect.TypeToken;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Source unique de vérité du territoire : quel chunk appartient à quelle faction (claims.json).
 * Règles : factions personnalisées uniquement, Chef/Officiers, coût en Bixbite prélevé sur le trésor,
 * limite par faction, chunks adjacents, pas de vol de chunk d'une autre faction.
 * Accès uniquement depuis le thread principal.
 */
public final class ClaimManager {

    public static final String BYPASS_PERMISSION = "bixbite.territory.bypass";

    private final BixbitePlugin plugin;
    private final JsonFile<Map<String, String>> file;
    private final Map<String, String> claims = new HashMap<>(); // clé de chunk -> id de faction
    private Predicate<ChunkPos> reservedChunks = pos -> false;  // zones à capturer, branché par ZoneManager

    public ClaimManager(BixbitePlugin plugin) {
        this.plugin = plugin;
        this.file = new JsonFile<>(plugin, "claims.json", new TypeToken<Map<String, String>>() {}.getType());
    }

    /** Charge claims.json et écarte les chunks de factions qui n'existent plus. */
    public void load() {
        claims.clear();
        FactionManager fm = plugin.getFactionManager();
        int dropped = 0;
        for (Map.Entry<String, String> entry : file.load(HashMap::new).entrySet()) {
            if (ChunkPos.parse(entry.getKey()) != null && fm.getFaction(entry.getValue()) != null) {
                claims.put(entry.getKey(), entry.getValue());
            } else {
                dropped++;
            }
        }
        plugin.getLogger().info("Territoire chargé : " + claims.size() + " chunk(s) revendiqué(s)"
                + (dropped > 0 ? ", " + dropped + " entrée(s) orpheline(s) ignorée(s)." : "."));
        fm.addRemovalListener(this::unclaimAll);
    }

    public void saveAsync() {
        file.saveAsync(new HashMap<>(claims));
    }

    public void saveSync() {
        file.saveSync(new HashMap<>(claims));
    }

    public void setReservedChunks(Predicate<ChunkPos> reservedChunks) {
        this.reservedChunks = reservedChunks != null ? reservedChunks : pos -> false;
    }

    // ------------------------------------------------------------------ lecture

    /** Faction propriétaire du chunk, ou null si le chunk est libre. */
    public Faction ownerAt(ChunkPos pos) {
        String factionId = claims.get(pos.key());
        if (factionId == null) {
            return null;
        }
        Faction faction = plugin.getFactionManager().getFaction(factionId);
        if (faction == null) {
            claims.remove(pos.key()); // faction disparue entre-temps
        }
        return faction;
    }

    public Faction ownerAt(Location location) {
        return ownerAt(ChunkPos.of(location));
    }

    public Faction ownerAt(Block block) {
        return ownerAt(ChunkPos.of(block));
    }

    public boolean isReserved(ChunkPos pos) {
        com.bixbite.spawn.SpawnPoint spawn = plugin.getSpawnPoint();
        return reservedChunks.test(pos) || (spawn != null && spawn.touchesChunk(pos.world(), pos.x(), pos.z()));
    }

    public int countFor(String factionId) {
        int count = 0;
        for (String owner : claims.values()) {
            if (owner.equals(factionId)) {
                count++;
            }
        }
        return count;
    }

    /** Limite : territory.claims-base + territory.claims-per-member x membres + bonus de niveau. */
    public int maxClaimsFor(Faction faction) {
        int base = plugin.getConfig().getInt("territory.claims-base", 4);
        int perMember = plugin.getConfig().getInt("territory.claims-per-member", 2);
        int levelBonus = plugin.getFactionLevels() != null ? plugin.getFactionLevels().claimBonus(faction) : 0;
        return Math.max(0, base + perMember * faction.memberCount() + levelBonus);
    }

    public long claimCost() {
        return Math.max(0L, plugin.getConfig().getLong("territory.claim-cost", 5L));
    }

    /** Le joueur peut-il casser, poser ou utiliser des blocs à cet endroit ? */
    public boolean canBuild(Player player, Location location) {
        if (hasBypass(player)) {
            return true;
        }
        Faction owner = ownerAt(location);
        if (owner == null) {
            return true;
        }
        Faction playerFaction = plugin.getFactionManager().getFactionOf(player.getUniqueId());
        return playerFaction != null && playerFaction.id().equals(owner.id());
    }

    /** Contournement réservé aux administrateurs en mode créatif (un op en survie reste soumis aux règles). */
    public boolean hasBypass(Player player) {
        return player.getGameMode() == GameMode.CREATIVE && player.hasPermission(BYPASS_PERMISSION);
    }

    // ------------------------------------------------------------------ écriture

    public ClaimResult claim(Player player, ChunkPos pos) {
        FactionManager fm = plugin.getFactionManager();
        Faction faction = fm.getFactionOf(player.getUniqueId());
        ClaimResult common = checkManager(player, faction);
        if (common != null) {
            return common;
        }
        if (isWorldDisabled(pos.world())) {
            return ClaimResult.WORLD_DISABLED;
        }
        if (isReserved(pos)) {
            return ClaimResult.RESERVED;
        }
        Faction owner = ownerAt(pos);
        if (owner != null) {
            return owner.id().equals(faction.id()) ? ClaimResult.ALREADY_OWN : ClaimResult.OWNED_BY_OTHER;
        }
        int owned = countFor(faction.id());
        if (owned >= maxClaimsFor(faction)) {
            return ClaimResult.LIMIT_REACHED;
        }
        if (owned > 0 && requireAdjacent() && !touchesOwnTerritory(pos, faction.id())) {
            return ClaimResult.NOT_ADJACENT;
        }
        long cost = claimCost();
        if (faction.bixbiteBalance() < cost) {
            return ClaimResult.NOT_ENOUGH_BIXBITE;
        }

        faction.addBixbite(-cost);
        claims.put(pos.key(), faction.id());
        saveAsync();
        plugin.getSaveScheduler().markDirty(); // trésor modifié
        return ClaimResult.CLAIMED;
    }

    public ClaimResult unclaim(Player player, ChunkPos pos) {
        Faction faction = plugin.getFactionManager().getFactionOf(player.getUniqueId());
        ClaimResult common = checkManager(player, faction);
        if (common != null) {
            return common;
        }
        Faction owner = ownerAt(pos);
        if (owner == null || !owner.id().equals(faction.id())) {
            return ClaimResult.NOT_OWNED;
        }
        claims.remove(pos.key());
        saveAsync();
        return ClaimResult.UNCLAIMED;
    }

    /** Abandon forcé par un administrateur ; renvoie l'ancienne faction propriétaire ou null. */
    /** Commande admin : donne le chunk à la faction, sans coût ni limite ni règle (outil de test). */
    public void forceClaim(ChunkPos pos, Faction faction) {
        claims.put(pos.key(), faction.id());
        saveAsync();
    }

    public Faction forceUnclaim(ChunkPos pos) {
        Faction owner = ownerAt(pos);
        if (owner != null) {
            claims.remove(pos.key());
            saveAsync();
        }
        return owner;
    }

    /** Retire tout le territoire d'une faction (dissolution ou commande admin) ; renvoie le nombre de chunks. */
    public int unclaimAll(String factionId) {
        int before = claims.size();
        claims.values().removeIf(owner -> owner.equals(factionId));
        int removed = before - claims.size();
        if (removed > 0) {
            saveAsync();
        }
        return removed;
    }

    // ------------------------------------------------------------------ règles internes

    private ClaimResult checkManager(Player player, Faction faction) {
        if (faction == null) {
            return ClaimResult.NO_FACTION;
        }
        if (faction.isBaseFaction()) {
            return ClaimResult.BASE_FACTION;
        }
        Role role = plugin.getFactionManager().getRoleOf(player.getUniqueId());
        if (role == null || !role.isAtLeast(Role.OFFICER)) {
            return ClaimResult.NO_PERMISSION;
        }
        return null;
    }

    private boolean touchesOwnTerritory(ChunkPos pos, String factionId) {
        for (ChunkPos neighbour : pos.neighbours()) {
            if (factionId.equals(claims.get(neighbour.key()))) {
                return true;
            }
        }
        return false;
    }

    private boolean requireAdjacent() {
        return plugin.getConfig().getBoolean("territory.require-adjacent", true);
    }

    private boolean isWorldDisabled(String world) {
        if (plugin.getLobbyWorld() != null && plugin.getLobbyWorld().world() != null
                && plugin.getLobbyWorld().world().getName().equalsIgnoreCase(world)) {
            return true; // le lobby n'a jamais de territoire
        }
        if (com.bixbite.lucky.LuckyWorld.isLucky(org.bukkit.Bukkit.getWorld(world))) {
            return true; // mini-jeu Lucky Island
        }
        org.bukkit.World w = org.bukkit.Bukkit.getWorld(world);
        if (w != null && plugin.getCastleManager() != null && plugin.getCastleManager().isCastleWorld(w)) {
            return true; // monde castle : châteaux ouverts aux raids, pas de territoire
        }
        List<String> disabled = plugin.getConfig().getStringList("territory.disabled-worlds");
        return disabled.stream().anyMatch(name -> name.equalsIgnoreCase(world));
    }
}
