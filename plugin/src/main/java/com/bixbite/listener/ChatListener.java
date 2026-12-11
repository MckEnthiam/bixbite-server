package com.bixbite.listener;

import com.bixbite.BixbitePlugin;
import com.bixbite.manager.FactionManager;
import com.bixbite.model.Faction;
import com.bixbite.util.ChatPrompt;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/** Gère le formatage du chat avec tag de faction et l'interception pour ChatPrompt. */
public final class ChatListener implements Listener {

    private final BixbitePlugin plugin;

    public ChatListener(BixbitePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChatPrompt(AsyncChatEvent event) {
        Player player = event.getPlayer();
        if (ChatPrompt.hasActivePrompt(player.getUniqueId())) {
            event.setCancelled(true);
            String rawText = PlainTextComponentSerializer.plainText().serialize(event.message());
            Bukkit.getScheduler().runTask(plugin, () -> ChatPrompt.handleChat(player, rawText));
            return;
        }

        // Formatage du chat avec le tag coloré de faction : [Faction] Pseudo : message
        event.renderer((source, sourceDisplayName, message, viewer) -> {
            FactionManager fm = plugin.getFactionManager();
            Faction faction = fm.getFactionOf(source.getUniqueId());

            Component tag = faction != null
                    ? Component.text("[" + faction.displayName() + "] ", faction.parseColor())
                    : Component.empty();
            com.bixbite.title.PlayerTitle title = plugin.getTitleManager().activeTitle(source.getUniqueId());
            Component titleTag = title != null
                    ? (com.bixbite.cosmetic.Glyphs.enabled(viewer)
                        ? com.bixbite.cosmetic.TitleFont.whole(Component.text(title.displayName(), NamedTextColor.GOLD)).append(Component.space())
                        : Component.text("[" + title.displayName() + "] ", NamedTextColor.GOLD))
                    : Component.empty();

            if (faction != null && com.bixbite.cosmetic.Glyphs.enabled(viewer)) {
                return Component.empty()
                        .append(com.bixbite.cosmetic.Glyphs.emblem(faction)).append(Component.space())
                        .append(com.bixbite.cosmetic.Glyphs.role(fm.getRoleOf(source.getUniqueId()))).append(Component.space())
                        .append(titleTag)
                        .append(sourceDisplayName.color(faction.parseColor()))
                        .append(Component.text(" : ", NamedTextColor.DARK_GRAY))
                        .append(message.color(NamedTextColor.WHITE));
            }

            return Component.empty()
                    .append(tag)
                    .append(titleTag)
                    .append(sourceDisplayName.color(NamedTextColor.WHITE))
                    .append(Component.text(" : ", NamedTextColor.DARK_GRAY))
                    .append(message.color(NamedTextColor.WHITE));
        });
    }
}
