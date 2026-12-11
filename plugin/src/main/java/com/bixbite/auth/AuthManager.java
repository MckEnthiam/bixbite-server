package com.bixbite.auth;

import com.bixbite.BixbitePlugin;
import com.bixbite.cosmetic.PackSounds;
import com.bixbite.cosmetic.TitleFont;
import com.bixbite.storage.JsonFile;
import com.google.gson.reflect.TypeToken;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Connexion par mot de passe (serveur en mode hors ligne) : /register à la première venue, /login ensuite.
 * Tant qu'il n'est pas connecté, le joueur ne bouge pas, ne parle pas, ne tape que /login ou /register, n'interagit
 * avec rien et ne prend aucun dégât ; il est expulsé après auth.timeout-seconds ou auth.max-attempts erreurs.
 * Session : reconnexion automatique depuis la même IP pendant auth.session-minutes. Pseudo déjà en ligne : la
 * nouvelle connexion est refusée (personne ne peut expulser un joueur en prenant son pseudo). Pseudo enregistré
 * avec une autre casse : refusé (les UUID hors ligne dépendent de la casse).
 */
public final class AuthManager implements Listener {

    private static final Set<UUID> AUTHENTICATED = ConcurrentHashMap.newKeySet();

    private final BixbitePlugin plugin;
    private final JsonFile<Map<String, AuthAccount>> file;
    private final Map<String, AuthAccount> accounts = new ConcurrentHashMap<>();
    private final Set<String> onlineNames = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Integer> failures = new HashMap<>();
    private final Map<UUID, BukkitTask> reminders = new HashMap<>();
    private final Set<UUID> pending = ConcurrentHashMap.newKeySet();

    public AuthManager(BixbitePlugin plugin) {
        this.plugin = plugin;
        this.file = new JsonFile<>(plugin, "auth.json", new TypeToken<Map<String, AuthAccount>>() {}.getType());
    }

    /** Vrai si le joueur n'est pas encore connecté (à vérifier par les actions qui ignorent l'annulation). */
    public static boolean locked(Player player) {
        return !AUTHENTICATED.contains(player.getUniqueId());
    }

    public void load() {
        accounts.putAll(file.load(HashMap::new));
        CommandLogFilter.install(plugin.getLogger());
        for (Player player : Bukkit.getOnlinePlayers()) {
            onlineNames.add(key(player.getName()));
            AUTHENTICATED.add(player.getUniqueId()); // rechargement à chaud : déjà en jeu
        }
        plugin.getLogger().info(accounts.size() + " compte(s) de connexion chargé(s).");
    }

    public void saveSync() {
        file.saveSync(new HashMap<>(accounts));
    }

    private void save() {
        file.saveAsync(new HashMap<>(accounts));
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    // ------------------------------------------------------------------ arrivée

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        String name = event.getName();
        if (onlineNames.contains(key(name))) {
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER,
                    Component.text("Ce pseudo est déjà connecté sur le serveur.", NamedTextColor.RED));
            return;
        }
        AuthAccount account = accounts.get(key(name));
        if (account != null && !account.name.equals(name)) {
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER,
                    Component.text("Ce compte s'écrit « " + account.name + " » : reconnectez-vous avec ce pseudo exact.", NamedTextColor.RED));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        onlineNames.add(key(player.getName()));
        AUTHENTICATED.remove(player.getUniqueId());
        AuthAccount account = accounts.get(key(player.getName()));
        long sessionMs = plugin.getConfig().getLong("auth.session-minutes", 15) * 60_000L;
        if (account != null && sessionMs > 0 && ip(player).equals(account.lastIp)
                && System.currentTimeMillis() - account.lastLogin < sessionMs) {
            authenticate(player, account, "Session reprise, bon retour !");
            return;
        }
        player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, PotionEffect.INFINITE_DURATION, 0, false, false, false));
        prompt(player, account != null);
        int timeout = Math.max(15, plugin.getConfig().getInt("auth.timeout-seconds", 90));
        long[] elapsed = {0};
        reminders.put(player.getUniqueId(), Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            elapsed[0] += 10;
            if (!player.isOnline() || !locked(player)) {
                cancelReminder(player.getUniqueId());
            } else if (elapsed[0] >= timeout) {
                player.kick(Component.text("Temps de connexion écoulé.", NamedTextColor.RED));
            } else {
                prompt(player, accounts.containsKey(key(player.getName())));
            }
        }, 200L, 200L));
    }

    private void prompt(Player player, boolean registered) {
        Component command = Component.text(registered ? "/login <mot de passe>" : "/register <mot de passe> <mot de passe>", NamedTextColor.GOLD);
        player.sendMessage(Component.text(registered ? "Connectez-vous : " : "Bienvenue ! Créez votre mot de passe : ", NamedTextColor.GRAY).append(command));
        TitleFont.showTitle(player, Title.title(Component.text(registered ? "Connexion" : "Inscription", NamedTextColor.RED),
                command, Title.Times.times(Duration.ZERO, Duration.ofSeconds(11), Duration.ZERO)));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        onlineNames.remove(key(event.getPlayer().getName()));
        AUTHENTICATED.remove(id);
        failures.remove(id);
        pending.remove(id);
        cancelReminder(id);
    }

    private void cancelReminder(UUID id) {
        BukkitTask task = reminders.remove(id);
        if (task != null) {
            task.cancel();
        }
    }

    // ------------------------------------------------------------------ commandes

    void register(Player player, String password, String confirm) {
        if (!locked(player)) {
            player.sendMessage(Component.text("Vous êtes déjà connecté.", NamedTextColor.GRAY));
            return;
        }
        if (accounts.containsKey(key(player.getName()))) {
            deny(player, "Ce pseudo a déjà un mot de passe : /login <mot de passe>");
            return;
        }
        String problem = checkPassword(player, password, confirm);
        if (problem != null) {
            deny(player, problem);
            return;
        }
        hashThen(player, () -> new AuthAccount(player.getName(), PasswordHasher.hash(password)), account -> {
            accounts.put(key(player.getName()), account);
            authenticate(player, account, "Compte créé. Retenez bien votre mot de passe !");
        });
    }

    void login(Player player, String password) {
        if (!locked(player)) {
            player.sendMessage(Component.text("Vous êtes déjà connecté.", NamedTextColor.GRAY));
            return;
        }
        AuthAccount account = accounts.get(key(player.getName()));
        if (account == null) {
            deny(player, "Pas encore de compte : /register <mot de passe> <mot de passe>");
            return;
        }
        hashThen(player, () -> PasswordHasher.verify(password, account), ok -> {
            if (ok) {
                authenticate(player, account, "Connecté. Bon jeu !");
                return;
            }
            int count = failures.merge(player.getUniqueId(), 1, Integer::sum);
            int max = Math.max(1, plugin.getConfig().getInt("auth.max-attempts", 5));
            if (count >= max) {
                player.kick(Component.text("Trop de mots de passe incorrects.", NamedTextColor.RED));
            } else {
                deny(player, "Mot de passe incorrect (" + count + "/" + max + ").");
            }
        });
    }

    void changePassword(Player player, String oldPassword, String newPassword) {
        AuthAccount account = accounts.get(key(player.getName()));
        if (locked(player) || account == null) {
            deny(player, "Connectez-vous d'abord.");
            return;
        }
        String problem = checkPassword(player, newPassword, newPassword);
        if (problem != null) {
            deny(player, problem);
            return;
        }
        hashThen(player, () -> PasswordHasher.verify(oldPassword, account) ? PasswordHasher.hash(newPassword) : null, hashed -> {
            if (hashed == null) {
                deny(player, "Ancien mot de passe incorrect.");
                return;
            }
            account.salt = hashed.salt();
            account.hash = hashed.hash();
            account.iterations = hashed.iterations();
            save();
            player.sendMessage(Component.text("Mot de passe changé.", NamedTextColor.GREEN));
        });
    }

    /** Supprime le compte d'un pseudo (admin) : il devra refaire /register. */
    public boolean unregister(String name) {
        boolean removed = accounts.remove(key(name)) != null;
        if (removed) {
            save();
        }
        return removed;
    }

    private String checkPassword(Player player, String password, String confirm) {
        if (!password.equals(confirm)) {
            return "Les deux mots de passe ne sont pas identiques.";
        }
        if (password.length() < 4 || password.length() > 64) {
            return "Le mot de passe doit faire entre 4 et 64 caractères.";
        }
        if (password.equalsIgnoreCase(player.getName())) {
            return "Le mot de passe ne peut pas être votre pseudo.";
        }
        return null;
    }

    /** Calcul lent (hachage) hors thread principal, suite sur le thread principal ; une seule demande à la fois. */
    private <T> void hashThen(Player player, java.util.function.Supplier<T> work, java.util.function.Consumer<T> then) {
        if (!pending.add(player.getUniqueId())) {
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            T result = work.get();
            Bukkit.getScheduler().runTask(plugin, () -> {
                pending.remove(player.getUniqueId());
                if (player.isOnline()) {
                    then.accept(result);
                }
            });
        });
    }

    private void authenticate(Player player, AuthAccount account, String message) {
        AUTHENTICATED.add(player.getUniqueId());
        failures.remove(player.getUniqueId());
        cancelReminder(player.getUniqueId());
        account.lastIp = ip(player);
        account.lastLogin = System.currentTimeMillis();
        save();
        player.removePotionEffect(PotionEffectType.BLINDNESS);
        player.clearTitle();
        player.sendMessage(Component.text(message, NamedTextColor.GREEN));
        PackSounds.PING.play(player, 1f, 1.2f);
    }

    private void deny(Player player, String message) {
        player.sendMessage(Component.text(message, NamedTextColor.RED));
        PackSounds.DENY.play(player, 0.8f, 1f);
    }

    private static String ip(Player player) {
        return player.getAddress() != null ? player.getAddress().getAddress().getHostAddress() : "";
    }

    // ------------------------------------------------------------------ restrictions avant connexion

    @EventHandler(priority = EventPriority.LOWEST)
    public void onMove(PlayerMoveEvent event) {
        if (locked(event.getPlayer()) && event.hasChangedPosition()) {
            org.bukkit.Location back = event.getFrom().clone();
            back.setYaw(event.getTo().getYaw());
            back.setPitch(event.getTo().getPitch());
            event.setTo(back);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        if (locked(event.getPlayer())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(Component.text("Connectez-vous d'abord : /login ou /register.", NamedTextColor.RED));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (!locked(event.getPlayer())) {
            return;
        }
        String label = event.getMessage().split(" ")[0].toLowerCase(Locale.ROOT);
        if (!Set.of("/login", "/l", "/log", "/register", "/reg").contains(label)) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(Component.text("Connectez-vous d'abord : /login ou /register.", NamedTextColor.RED));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        if (locked(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (locked(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBreak(BlockBreakEvent event) {
        if (locked(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlace(BlockPlaceEvent event) {
        if (locked(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrop(PlayerDropItemEvent event) {
        if (locked(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player && locked(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInventory(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player && locked(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        if (locked(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && locked(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player && locked(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onHunger(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player && locked(player)) {
            event.setCancelled(true);
        }
    }
}
