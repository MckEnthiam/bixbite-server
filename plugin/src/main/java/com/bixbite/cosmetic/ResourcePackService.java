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
 * Resource pack esthétique OPTIONNEL : proposé à la connexion, jamais imposé (le jeu ne dépend d'aucune texture).
 * Le SHA-1 est calculé au démarrage en téléchargeant le pack hors du thread principal (aucun appel Bukkit dans ce thread) :
 * pas de hash à recopier à la main dans la config.
 */
public final class ResourcePackService implements Listener {

    private static final UUID PACK_ID = UUID.nameUUIDFromBytes("bixbite-pack".getBytes());
    private static final long MAX_PACK_BYTES = 100L * 1024 * 1024;

    private final BixbitePlugin plugin;
    private volatile String url = "";
    private volatile byte[] hash;

    public ResourcePackService(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    /** (Re)lit la config et recalcule le hash en tâche asynchrone. */
    public void start() {
        hash = null;
        url = plugin.getConfig().getString("resource-pack.url", "").trim();
        if (url.isEmpty()) {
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

    public boolean isAvailable() {
        return hash != null;
    }

    /** Propose le pack ; le joueur peut refuser sans conséquence. */
    public void offer(Player player) {
        if (hash == null) {
            return;
        }
        Component prompt = Component.text("Pack Bixbite : gemme rouge et menus en parchemin. Facultatif.", NamedTextColor.RED);
        player.setResourcePack(PACK_ID, url, hash, prompt, false);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (plugin.getConfig().getBoolean("resource-pack.offer-on-join", true)) {
            offer(event.getPlayer());
        }
    }

    @EventHandler
    public void onStatus(PlayerResourcePackStatusEvent event) {
        if (event.getStatus() == PlayerResourcePackStatusEvent.Status.DECLINED) {
            event.getPlayer().sendMessage(Component.text("Pack refusé. /pack pour le réactiver.", NamedTextColor.GRAY));
        } else if (event.getStatus() == PlayerResourcePackStatusEvent.Status.FAILED_DOWNLOAD) {
            event.getPlayer().sendMessage(Component.text("Le pack n'a pas pu être téléchargé.", NamedTextColor.GRAY));
        }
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
