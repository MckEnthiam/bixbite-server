package com.bixbite.cosmetic;

import com.bixbite.BixbitePlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.UUID;

/**
 * Resource pack esthétique envoyé à la connexion. Le gameplay n'en dépend pas : il ne change que des textures.
 * - resource-pack.url vide : le pack embarqué dans le jar est servi par le plugin (PackHttpServer, port resource-pack.port).
 * - resource-pack.url renseignée : pack externe, SHA-1 calculé en le téléchargeant hors du thread principal.
 * - resource-pack.required : le client affiche Accepter / Se déconnecter, un refus déconnecte.
 */
public final class ResourcePackService implements Listener {

    private static final UUID PACK_ID = UUID.nameUUIDFromBytes("bixbite-pack".getBytes());
    private static final long MAX_PACK_BYTES = 100L * 1024 * 1024;

    private final BixbitePlugin plugin;
    private volatile String url = "";
    private volatile byte[] hash;
    private PackHttpServer httpServer;
    /** Joueurs dont le client a confirmé le chargement du pack (icônes et sons autorisés pour eux). */
    private final java.util.Set<UUID> loaded = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private int embeddedPort = -1;

    public ResourcePackService(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    /** (Re)lit la config et recalcule le hash en tâche asynchrone. */
    public void start() {
        stop();
        hash = null;
        if (!plugin.getConfig().getBoolean("resource-pack.enabled", true)) {
            url = "";
            return;
        }
        url = plugin.getConfig().getString("resource-pack.url", "").trim();
        if (url.isEmpty()) {
            startEmbedded();
            return;
        }
        String target = url;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            byte[] computed = download(target);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!target.equals(url)) {
                    return; // config rechargée entre-temps
                }
                hash = computed;
                if (computed == null) {
                    plugin.getLogger().warning("Resource pack injoignable (" + target + ") : il ne sera pas proposé.");
                    return;
                }
                plugin.getLogger().info("Resource pack prêt : " + target);
                Bukkit.getOnlinePlayers().forEach(this::offer);
            });
        });
    }

    /** Sert le pack embarqué ; l'adresse annoncée aux clients vient de resource-pack.host. */
    private void startEmbedded() {
        byte[] zip;
        try (InputStream in = plugin.getResource("pack/bixbite-pack.zip")) {
            if (in == null) {
                plugin.getLogger().warning("Aucun pack embarqué dans le jar : resource pack désactivé.");
                return;
            }
            zip = in.readAllBytes();
            hash = MessageDigest.getInstance("SHA-1").digest(zip);
        } catch (Exception e) {
            plugin.getLogger().warning("Lecture du pack embarqué impossible : " + e.getMessage());
            return;
        }
        int port = plugin.getConfig().getInt("resource-pack.port", 8124);
        try {
            httpServer = new PackHttpServer(port, zip);
        } catch (Exception e) {
            hash = null;
            plugin.getLogger().warning("Port " + port + " indisponible pour le pack (resource-pack.port) : " + e.getMessage());
            return;
        }
        embeddedPort = port;
        url = "";
        plugin.getLogger().info("Resource pack servi sur le port " + port + " (lien : adresse utilisée par chaque joueur)");
    }

    /** Lien du pack pour ce joueur : pack externe, ou pack embarqué sur l'adresse qu'il a utilisée pour se connecter. */
    private String urlFor(Player player) {
        if (embeddedPort < 0) {
            return url;
        }
        String host = plugin.getConfig().getString("resource-pack.host", "").trim();
        if (host.isEmpty()) {
            host = connectHost(player);
        }
        if (host.contains(":") && !host.startsWith("[")) {
            host = "[" + host + "]"; // IPv6
        }
        return "http://" + host + ":" + embeddedPort + PackHttpServer.PATH;
    }

    /** Adresse que le joueur a tapée pour se connecter (localhost, IP locale, domaine public...). */
    private static String connectHost(Player player) {
        java.net.InetSocketAddress virtualHost = player.getConnection().getVirtualHost();
        String host = virtualHost != null ? virtualHost.getHostString() : null;
        if (host == null || host.isBlank()) {
            return "localhost";
        }
        int zero = host.indexOf('\0'); // suffixe ajouté par certains clients moddés
        if (zero >= 0) {
            host = host.substring(0, zero);
        }
        return host.endsWith(".") ? host.substring(0, host.length() - 1) : host;
    }

    /** Arrête le serveur HTTP du pack (désactivation, rechargement). */
    public void stop() {
        if (httpServer != null) {
            httpServer.stop();
            httpServer = null;
        }
        embeddedPort = -1;
    }

    private boolean required() {
        return plugin.getConfig().getBoolean("resource-pack.required", true);
    }

    public boolean hasPack(UUID playerId) {
        return loaded.contains(playerId);
    }

    public boolean isAvailable() {
        return hash != null;
    }

    /** Propose le pack ; le joueur peut refuser sans conséquence. */
    public void offer(Player player) {
        if (hash == null) {
            return;
        }
        Component prompt = Component.text("Pack Bixbite : gemme rouge et menus en parchemin.", NamedTextColor.RED);
        player.setResourcePack(PACK_ID, urlFor(player), hash, prompt, required());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        offer(event.getPlayer());
    }

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        loaded.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onStatus(PlayerResourcePackStatusEvent event) {
        Player player = event.getPlayer();
        switch (event.getStatus()) {
            case SUCCESSFULLY_LOADED -> {
                loaded.add(player.getUniqueId());
                welcome(player);
                return;
            }
            case DECLINED, FAILED_DOWNLOAD, FAILED_RELOAD, INVALID_URL, DISCARDED -> loaded.remove(player.getUniqueId());
            default -> {
                return;
            }
        }
        if (event.getStatus() == PlayerResourcePackStatusEvent.Status.DECLINED) {
            if (required()) {
                // Les clients 1.17+ se déconnectent d'eux-mêmes ; les plus anciens n'ont pas cette option.
                // Un refus est mémorisé par le client (« Désactivé ») : il refusera ensuite tout seul, d'où la marche à suivre.
                event.getPlayer().kick(Component.text("Le pack de ressources Bixbite est requis.", NamedTextColor.RED)
                        .append(Component.newline()).append(Component.newline())
                        .append(Component.text("Liste des serveurs > sélectionne Bixbite > Modifier", NamedTextColor.WHITE))
                        .append(Component.newline())
                        .append(Component.text("Packs de ressources du serveur : Activé", NamedTextColor.GOLD)));
                return;
            }
            event.getPlayer().sendMessage(Component.text("Pack refusé. /pack pour le réactiver.", NamedTextColor.GRAY));
        } else if (event.getStatus() == PlayerResourcePackStatusEvent.Status.FAILED_DOWNLOAD) {
            event.getPlayer().sendMessage(Component.text("Le pack n'a pas pu être téléchargé.", NamedTextColor.GRAY));
        }
    }

    /** Écran d'accueil avec le logo du pack, une fois celui-ci chargé. */
    private void welcome(Player player) {
        player.showTitle(net.kyori.adventure.title.Title.title(
                Glyphs.icon(Glyphs.LOGO),
                Component.text("Bienvenue, " + player.getName(), NamedTextColor.GOLD),
                net.kyori.adventure.title.Title.Times.times(java.time.Duration.ofMillis(400), java.time.Duration.ofMillis(2500), java.time.Duration.ofMillis(800))));
        PackSounds.FANFARE.play(player, 0.6f, 1.0f);
    }

    /** Thread asynchrone : télécharge et renvoie le SHA-1, ou null. */
    private byte[] download(String target) {
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                    .followRedirects(HttpClient.Redirect.NORMAL).build();
            HttpRequest request = HttpRequest.newBuilder(URI.create(target)).timeout(Duration.ofSeconds(30)).GET().build();
            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() != 200) {
                return null;
            }
            MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
            long total = 0;
            try (InputStream in = response.body()) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    total += read;
                    if (total > MAX_PACK_BYTES) {
                        return null;
                    }
                    sha1.update(buffer, 0, read);
                }
            }
            return sha1.digest();
        } catch (Exception e) {
            return null;
        }
    }
}
