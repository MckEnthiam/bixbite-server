package com.bixbite.sidebar;

import com.bixbite.BixbitePlugin;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Gère le scoreboard et l'affichage individuel de la sidebar d'un joueur. */
public final class PlayerSidebar {

    public static final int MAX_LINE_LENGTH = 28;
    private static final String TEAM_PREFIX = "bb_line_";

    private final Player player;
    private final Scoreboard scoreboard;
    private final Objective objective;
    private final SidebarPlaceholderContext placeholderContext;

    private String lastTitle = "";
    private final Map<Integer, String> lastRenderedLines = new HashMap<>();
    private final Map<Integer, Team> lineTeams = new HashMap<>();

    public PlayerSidebar(Player player) {
        this.player = Objects.requireNonNull(player, "player");
        this.scoreboard = Bukkit.getScoreboardManager().getNewScoreboard();
        this.placeholderContext = new SidebarPlaceholderContext(player);

        Objective existing = scoreboard.getObjective("bixbite_sb");
        if (existing != null) {
            existing.unregister();
        }

        this.objective = scoreboard.registerNewObjective("bixbite_sb", Criteria.DUMMY, Component.empty());
        this.objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        this.objective.numberFormat(NumberFormat.blank());
    }

    public Player player() {
        return player;
    }

    public Scoreboard scoreboard() {
        return scoreboard;
    }

    /** Met à jour la sidebar uniquement si des lignes ou le titre ont changé. */
    public void update() {
        if (!player.isOnline()) {
            return;
        }

        var config = BixbitePlugin.getInstance().getConfig();
        String titleTemplate = config.getString("sidebar.title", "<bold><dark_red>BIXBITE</dark_red></bold>");
        List<String> lineTemplates = config.getStringList("sidebar.lines");

        Map<String, String> placeholders = placeholderContext.resolvePlaceholders();

        // 1. Mise à jour du titre si changé
        boolean pack = com.bixbite.cosmetic.Glyphs.enabled(player);
        String renderedTitle = (pack ? "pack:" : "") + placeholderContext.apply(titleTemplate, placeholders);
        if (!renderedTitle.equals(lastTitle)) {
            objective.displayName(pack
                    ? com.bixbite.cosmetic.Glyphs.icon(com.bixbite.cosmetic.Glyphs.LOGO_SMALL)
                    : MiniMessage.miniMessage().deserialize(renderedTitle));
            lastTitle = renderedTitle;
        }

        // 2. Mise à jour des lignes
        int totalLines = Math.min(lineTemplates.size(), SidebarManager.MAX_SIDEBAR_LINES);
        for (int i = 0; i < totalLines; i++) {
            String template = lineTemplates.get(i);
            String renderedLine = (pack ? "pack:" : "") + placeholderContext.apply(template, placeholders);

            int scoreValue = totalLines - i;
            String entryKey = getEntryKey(i);

            // Vérification anti-scintillement : ne toucher que si le contenu a changé
            String previous = lastRenderedLines.get(i);
            if (!renderedLine.equals(previous)) {
                Score score = objective.getScore(entryKey);
                score.setScore(scoreValue);

                // Texte porté uniquement par la team privée (prefix + suffix), lu par toutes les versions.
                // Le customName est vide : un client 1.20.3+ affiche prefix + customName + suffix,
                // y remettre le texte le doublerait.
                Team team = lineTeams.computeIfAbsent(i, index -> registerLineTeam(index, entryKey));

                Component lineComponent = parseAndTruncate(pack ? renderedLine.substring(5) : renderedLine);
                score.customName(Component.empty());
                score.numberFormat(NumberFormat.blank());
                if (pack) {
                    // Joueur avec pack (client 1.13+) : pas de limite de 16 caractères, la ligne entière
                    // va dans le prefix et le gras passe dans la police titre (un découpage legacy la perdrait).
                    team.prefix(com.bixbite.cosmetic.TitleFont.bold(lineComponent));
                    team.suffix(Component.empty());
                } else {
                    LegacyLineSplitter.Parts parts = LegacyLineSplitter.split(lineComponent);
                    team.prefix(parts.prefix());
                    team.suffix(parts.suffix());
                }

                lastRenderedLines.put(i, renderedLine);
            }
        }

        // 3. Nettoyer les anciennes lignes excédentaires si la configuration a raccourci la liste
        List<Integer> toRemove = new ArrayList<>();
        for (Integer oldIndex : lastRenderedLines.keySet()) {
            if (oldIndex >= totalLines) {
                scoreboard.resetScores(getEntryKey(oldIndex));
                Team team = lineTeams.remove(oldIndex);
                if (team != null) {
                    team.unregister();
                }
                toRemove.add(oldIndex);
            }
        }
        toRemove.forEach(lastRenderedLines::remove);
    }

    /** Génère un identifiant d'entrée invisible unique et stable pour chaque slot de ligne. */
    private String getEntryKey(int lineIndex) {
        return "§" + Integer.toHexString(lineIndex % 16) + "§r";
    }

    /** Parse en MiniMessage et tronque proprement à ~28 caractères si le texte brut dépasse. */
    private Component parseAndTruncate(String miniMessageText) {
        if (miniMessageText.isEmpty()) {
            return Component.empty();
        }

        Component comp = MiniMessage.miniMessage().deserialize(miniMessageText);
        String plain = PlainTextComponentSerializer.plainText().serialize(comp);

        if (plain.length() > MAX_LINE_LENGTH) {
            String truncatedPlain = plain.substring(0, MAX_LINE_LENGTH - 1) + "…";
            return Component.text(truncatedPlain);
        }
        return comp;
    }

    /** Crée la team privée d'une ligne ; l'entrée n'y est ajoutée qu'une fois (évite des paquets inutiles). */
    private Team registerLineTeam(int index, String entryKey) {
        String name = TEAM_PREFIX + index;
        Team existing = scoreboard.getTeam(name);
        if (existing != null) {
            existing.unregister();
        }
        Team team = scoreboard.registerNewTeam(name);
        team.addEntry(entryKey);
        return team;
    }

    /** Supprime teams, scores et objectif, puis rend au joueur le scoreboard principal s'il affiche celui-ci. */
    public void destroy() {
        for (Team team : lineTeams.values()) {
            try {
                team.unregister();
            } catch (IllegalStateException ignored) {
                // déjà supprimée
            }
        }
        lineTeams.clear();
        for (Integer index : lastRenderedLines.keySet()) {
            scoreboard.resetScores(getEntryKey(index));
        }
        lastRenderedLines.clear();
        try {
            objective.unregister();
        } catch (IllegalStateException ignored) {
            // déjà supprimé
        }
        if (player.isOnline() && player.getScoreboard() == scoreboard) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
    }
}
