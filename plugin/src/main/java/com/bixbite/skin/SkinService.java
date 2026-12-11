package com.bixbite.skin;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.PlayerData;
import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.Optional;

/**
 * Skins en mode hors ligne, sans plugin externe : /skin <pseudo> copie le skin d'un compte officiel (Mojang),
 * mémorisé dans PlayerData et réappliqué à chaque connexion. Sans choix, skins.own-name-default applique le skin
 * du compte officiel portant le même pseudo, s'il existe. Réseau hors thread principal, application sur le thread principal.
 */
public final class SkinService implements Listener {

    private final BixbitePlugin plugin;

    public SkinService(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    public void change(Player player, String name) {
        player.sendMessage(Component.text("Recherche du skin de " + name + "...", NamedTextColor.GRAY));
        fetchThen(player, name, true);
    }

    public void reset(Player player) {
        PlayerData data = data(player);
        data.setSkin(null, null, null);
        plugin.getSaveScheduler().markDirty();
        PlayerProfile profile = player.getPlayerProfile();
        profile.removeProperty("textures");
        player.setPlayerProfile(profile);
        player.sendMessage(Component.text("Skin retiré.", NamedTextColor.GREEN));
        if (plugin.getConfig().getBoolean("skins.own-name-default", true)) {
            fetchThen(player, player.getName(), false);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        PlayerData data = data(player);
        if (data.skinValue() != null) {
            apply(player, data.skinValue(), data.skinSignature());
        } else if (plugin.getConfig().getBoolean("skins.own-name-default", true)) {
            fetchThen(player, player.getName(), false);
        }
    }

    /** remember : mémoriser le choix (commande) ou simple skin par défaut (pseudo du joueur). */
    private void fetchThen(Player player, String name, boolean remember) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            Optional<MojangSkins.Skin> skin;
            try {
                skin = MojangSkins.fetch(name);
            } catch (Exception e) {
                skin = null;
            }
            Optional<MojangSkins.Skin> result = skin;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                if (result == null) {
                    if (remember) {
                        player.sendMessage(Component.text("Serveurs de Mojang injoignables, réessayez plus tard.", NamedTextColor.RED));
                    }
                } else if (result.isEmpty()) {
                    if (remember) {
                        player.sendMessage(Component.text("Aucun compte Minecraft officiel ne s'appelle " + name + ".", NamedTextColor.RED));
                    }
                } else {
                    MojangSkins.Skin s = result.get();
                    if (remember) {
                        data(player).setSkin(s.name(), s.value(), s.signature());
                        plugin.getSaveScheduler().markDirty();
                        player.sendMessage(Component.text("Skin de " + s.name() + " appliqué.", NamedTextColor.GREEN));
                    }
                    apply(player, s.value(), s.signature());
                }
            });
        });
    }

    private static void apply(Player player, String value, String signature) {
        PlayerProfile profile = player.getPlayerProfile();
        profile.removeProperty("textures");
        profile.setProperty(new ProfileProperty("textures", value, signature));
        player.setPlayerProfile(profile);
    }

    private PlayerData data(Player player) {
        return plugin.getFactionManager().getOrCreatePlayerData(player.getUniqueId(), player.getName());
    }
}
