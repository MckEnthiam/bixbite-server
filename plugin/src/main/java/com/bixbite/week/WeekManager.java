package com.bixbite.week;

import com.bixbite.BixbitePlugin;
import com.bixbite.manager.FactionManager;
import com.bixbite.model.Faction;
import com.bixbite.model.FactionMember;
import com.bixbite.model.PlayerData;
import com.bixbite.model.WeekRecord;
import com.bixbite.model.WeekState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Gère le cycle de la semaine, le décompte du temps monotone, les annonces,
 * la barre de boss et la séquence unique de fin de semaine.
 */
public final class WeekManager {

    private final BixbitePlugin plugin;
    private final WeekBossBar bossBar;
    private WeekState state;

    private BukkitTask tickerTask;
    private long lastNanoTime = 0L;
    private final AtomicBoolean isEnding = new AtomicBoolean(false);

    // Suivi des seuils d'annonce déjà franchis pour éviter tout spam
    private final Set<Integer> announcedThresholds = new HashSet<>();
    private int lastCountdownSecond = -1;

    public WeekManager(BixbitePlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.bossBar = new WeekBossBar(plugin);
        this.state = new WeekState();
    }

    public void loadState(WeekState loadedState) {
        if (loadedState != null) {
            this.state = loadedState;
        } else {
            this.state = new WeekState();
        }
        initThresholds();
    }

    /** Démarre la tâche de décompte du temps (toutes les secondes / 20 ticks). */
    public void start() {
        stop();
        this.lastNanoTime = System.nanoTime();
        initThresholds();
        this.tickerTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    /** Arrête la tâche et nettoie les viewers de la barre. */
    public void stop() {
        if (tickerTask != null) {
            tickerTask.cancel();
            tickerTask = null;
        }
        if (bossBar != null) {
            bossBar.cleanup();
        }
    }

    /** Initialise les seuils d'annonce pour ne pas ré-annoncer un seuil déjà passé. */
    private void initThresholds() {
        announcedThresholds.clear();
        lastCountdownSecond = -1;
        validateConfiguration();
        long remainingMinutes = getRemainingMillis() / 60_000L;
        List<Integer> configuredThresholds = getAnnounceMinutes();
        for (int t : configuredThresholds) {
            if (t > remainingMinutes) {
                // Déjà franchi
                announcedThresholds.add(t);
            }
        }
    }

    private void validateConfiguration() {
        long duration = getDurationMinutes();
        long warning = plugin.getConfig().getLong("week.warning-minutes", 5L);
        if (warning >= duration) {
            plugin.getLogger().warning("[Bixbite] week.warning-minutes=" + warning
                    + " est ignoré : il doit être strictement inférieur à week.duration-minutes=" + duration + ".");
        }

        for (int threshold : plugin.getConfig().getIntegerList("week.announce-minutes")) {
            if (threshold >= duration) {
                plugin.getLogger().warning("[Bixbite] week.announce-minutes=" + threshold
                        + " est ignoré : il doit être strictement inférieur à week.duration-minutes=" + duration + ".");
            }
        }

        long configuredDoublePoints = plugin.getConfig().getLong("events.double-points-minutes", 5L);
        long maximumDoublePoints = duration / 2L;
        if (configuredDoublePoints > maximumDoublePoints) {
            plugin.getLogger().info("[Bixbite] events.double-points-minutes=" + configuredDoublePoints
                    + " sera limité à " + maximumDoublePoints + " (moitié de la durée de semaine).");
        }
    }

    /** Exécuté chaque seconde (20 ticks). */
    private void tick() {
        long nowNanos = System.nanoTime();
        if (lastNanoTime > 0) {
            long deltaNanos = nowNanos - lastNanoTime;
            if (deltaNanos > 0) {
                long deltaMillis = deltaNanos / 1_000_000L;
                state.addElapsedMillis(deltaMillis);
            }
        }
        lastNanoTime = nowNanos;

        long durationMillis = getDurationMillis();
        long remainingMillis = Math.max(0L, durationMillis - state.elapsedMillis());
        long warningMillis = getWarningMinutes() * 60_000L;
        boolean isWarning = remainingMillis <= warningMillis;

        // Mise à jour de la BossBar
        bossBar.update(state.weekNumber(), remainingMillis, durationMillis, isWarning);

        // Vérification des annonces dans le chat
        checkAnnouncements(remainingMillis);

        // Décompte final des 5 dernières secondes
        checkFinalCountdown(remainingMillis);

        // Fin de semaine si temps écoulé
        if (remainingMillis <= 0) {
            triggerWeekEnd();
        }
    }

    /** Vérifie les annonces dans le chat aux seuils configurés. */
    private void checkAnnouncements(long remainingMillis) {
        long remainingMinutes = remainingMillis / 60_000L;
        List<Integer> thresholds = getAnnounceMinutes();

        for (int threshold : thresholds) {
            if (remainingMinutes <= threshold && !announcedThresholds.contains(threshold)) {
                announcedThresholds.add(threshold);
                // Annonce sobre dans le chat
                String timeLabel = threshold == 1 ? "1 minute" : threshold + " minutes";
                Component msg = Component.text("Fin de la semaine " + state.weekNumber() + " dans " + timeLabel + ".", NamedTextColor.GOLD);
                for (Player player : Bukkit.getOnlinePlayers()) {
                    player.sendMessage(msg);
                }
            }
        }
    }

    /** Décompte des 5 dernières secondes en actionbar avec son. */
    private void checkFinalCountdown(long remainingMillis) {
        long totalSeconds = remainingMillis / 1000L;
        if (totalSeconds > 0 && totalSeconds <= 5) {
            int sec = (int) totalSeconds;
            if (sec != lastCountdownSecond) {
                lastCountdownSecond = sec;
                Component countdownMsg = Component.text("Fin de la semaine dans " + sec + "...", NamedTextColor.RED, TextDecoration.BOLD);
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.sendActionBar(countdownMsg);
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.0f + (5 - sec) * 0.2f);
                }
            }
        }
    }

    /**
     * Séquence complète de fin de semaine, protégée contre tout double déclenchement.
     */
    public synchronized void triggerWeekEnd() {
        if (!isEnding.compareAndSet(false, true)) {
            return; // Déjà en cours d'exécution
        }

        FactionManager fm = plugin.getFactionManager();
        int currentWeek = state.weekNumber();
        long now = System.currentTimeMillis();

        // 1. Classement des factions :
        // - Points semaine décroissants
        // - Membres actifs décroissants
        // - Date de création croissante
        long minPoints = getActiveMinPoints();
        List<Faction> sortedFactions = new ArrayList<>(fm.allFactions().values());
        sortedFactions.sort((f1, f2) -> {
            int cmpPoints = Long.compare(f2.weeklyPoints(), f1.weeklyPoints());
            if (cmpPoints != 0) return cmpPoints;
            int cmpActive = Integer.compare(f2.activeMemberCount(minPoints), f1.activeMemberCount(minPoints));
            if (cmpActive != 0) return cmpActive;
            return Long.compare(f1.createdAtMillis(), f2.createdAtMillis());
        });

        // 2. Calcul et versement des gains
        double coeff = plugin.getConfig().getDouble("economy.gain-coefficient", 0.1);
        double exponent = plugin.getConfig().getDouble("economy.size-exponent", 0.5);

        List<WeekRecord.FactionPodiumEntry> factionPodium = new ArrayList<>();
        int rank = 1;
        for (Faction faction : sortedFactions) {
            int activeCount = faction.activeMemberCount(minPoints);
            long points = faction.weeklyPoints();
            long gain = 0L;

            if (points > 0 && activeCount > 0) {
                double rawGain = points * coeff * Math.pow(activeCount, exponent);
                gain = Math.max(0L, Math.round(rawGain));
                faction.addBixbite(gain);
            }

            plugin.getLogger().info("[Bixbite] Fin de semaine " + currentWeek + " - faction=" + faction.displayName()
                    + " points=" + points + " membresActifs=" + activeCount + " gain=" + gain);

            factionPodium.add(new WeekRecord.FactionPodiumEntry(
                    rank, faction.id(), faction.displayName(), faction.color(), points, activeCount, gain
            ));
            rank++;
        }

        // Top 10 des joueurs de la semaine
        List<PlayerData> sortedPlayers = new ArrayList<>(fm.allPlayers().values());
        sortedPlayers.sort(Comparator.comparingLong(PlayerData::weeklyPoints).reversed());
        List<WeekRecord.PlayerPodiumEntry> topPlayers = new ArrayList<>();
        for (int i = 0; i < Math.min(10, sortedPlayers.size()); i++) {
            PlayerData pd = sortedPlayers.get(i);
            if (pd.weeklyPoints() > 0) {
                topPlayers.add(new WeekRecord.PlayerPodiumEntry(pd.uuid(), pd.lastKnownName(), pd.weeklyPoints()));
            }
        }

        // 3. Archivage dans l'historique
        WeekRecord record = new WeekRecord(currentWeek, now, factionPodium, topPlayers);
        fm.history().add(record);

        // 4. Annonces publiques
        broadcastEndAnnouncement(currentWeek, sortedFactions, factionPodium);

        // 5. Remise à zéro des compteurs de semaine
        for (PlayerData p : fm.allPlayers().values()) {
            p.setWeeklyPoints(0L);
        }
        for (Faction f : fm.allFactions().values()) {
            f.setWeeklyPoints(0L);
            for (FactionMember m : f.members().values()) {
                m.resetWeeklyContribution();
            }
        }

        // Incrémentation de la semaine et réinitialisation du chrono
        state.setWeekNumber(currentWeek + 1);
        state.setElapsedMillis(0L);
        this.lastNanoTime = System.nanoTime();
        initThresholds();

        // 6. Sauvegarde synchrone immédiate
        plugin.getJsonStorage().saveSynchronously(fm.createSnapshot());

        // 7. Rafraîchissement des affichages
        plugin.getSidebarManager().updateAll();
        bossBar.update(state.weekNumber(), getDurationMillis(), getDurationMillis(), false);

        isEnding.set(false);
    }

    private void broadcastEndAnnouncement(int weekNumber, List<Faction> factions, List<WeekRecord.FactionPodiumEntry> podium) {
        Component separator = Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.DARK_RED);
        Component header = Component.text("★ FIN DE LA SEMAINE " + weekNumber + " ★", NamedTextColor.GOLD, TextDecoration.BOLD);

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendMessage(separator);
            p.sendMessage(header);

            if (podium.isEmpty()) {
                p.sendMessage(Component.text("Aucune faction en compétition cette semaine.", NamedTextColor.GRAY));
            } else {
                int displayLimit = Math.min(3, podium.size());
                for (int i = 0; i < displayLimit; i++) {
                    WeekRecord.FactionPodiumEntry entry = podium.get(i);
                    Faction f = plugin.getFactionManager().getFaction(entry.factionId());
                    String medal = switch (entry.rank()) {
                        case 1 -> "🥇 1er";
                        case 2 -> "🥈 2e";
                        case 3 -> "🥉 3e";
                        default -> entry.rank() + "e";
                    };
                    NamedTextColor medalColor = switch (entry.rank()) {
                        case 1 -> NamedTextColor.GOLD;
                        case 2 -> NamedTextColor.GRAY;
                        case 3 -> NamedTextColor.YELLOW;
                        default -> NamedTextColor.WHITE;
                    };

                    Component fComp = Component.text(medal + " : ", medalColor)
                            .append(Component.text(entry.displayName(), f != null ? f.parseColor() : NamedTextColor.WHITE))
                            .append(Component.text(" - " + entry.points() + " pts", NamedTextColor.YELLOW))
                            .append(Component.text(" (+ " + entry.rewardBixbite() + " ⛃)", NamedTextColor.RED));
                    p.sendMessage(fComp);
                }
            }
            p.sendMessage(separator);

            // Title à l'écran
            String winnerTitle = "Fin de la semaine " + weekNumber;
            Component winnerSubtitle;
            if (!podium.isEmpty()) {
                WeekRecord.FactionPodiumEntry winner = podium.get(0);
                Faction fWinner = plugin.getFactionManager().getFaction(winner.factionId());
                winnerSubtitle = Component.text("Victoire de ", NamedTextColor.GRAY)
                        .append(Component.text(winner.displayName(), fWinner != null ? fWinner.parseColor() : NamedTextColor.GOLD));
            } else {
                winnerSubtitle = Component.text("Aucune faction gagnante", NamedTextColor.GRAY);
            }

            Title title = Title.title(
                    Component.text(winnerTitle, NamedTextColor.GOLD, TextDecoration.BOLD),
                    winnerSubtitle,
                    Title.Times.times(Duration.ofMillis(500), Duration.ofMillis(3500), Duration.ofMillis(1000))
            );
            p.showTitle(title);
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
        }
    }

    /** Modifie le temps restant (ex: commande admin). */
    public synchronized void setRemainingSeconds(long seconds) {
        long durationMillis = getDurationMillis();
        long targetRemainingMillis = Math.max(0L, seconds * 1000L);
        long newElapsed = Math.max(0L, durationMillis - targetRemainingMillis);
        state.setElapsedMillis(newElapsed);
        this.lastNanoTime = System.nanoTime();
        initThresholds();
        bossBar.update(state.weekNumber(), targetRemainingMillis, durationMillis, targetRemainingMillis <= getWarningMinutes() * 60_000L);
        plugin.getJsonStorage().saveAsynchronously(plugin.getFactionManager().createSnapshot());
    }

    public long getDurationMinutes() {
        return Math.max(1L, plugin.getConfig().getLong("week.duration-minutes", 30L));
    }

    public long getDurationMillis() {
        return getDurationMinutes() * 60_000L;
    }

    public long getWarningMinutes() {
        long duration = getDurationMinutes();
        long configured = plugin.getConfig().getLong("week.warning-minutes", 5L);
        return Math.max(0L, Math.min(configured, duration - 1L));
    }

    public long getActiveMinPoints() {
        return Math.max(1L, plugin.getConfig().getLong("week.active-min-points", 1L));
    }

    public List<Integer> getAnnounceMinutes() {
        List<Integer> configured = plugin.getConfig().getIntegerList("week.announce-minutes");
        List<Integer> list = configured == null || configured.isEmpty()
                ? List.of(10, 5, 1)
                : configured;
        long duration = getDurationMinutes();
        List<Integer> valid = new ArrayList<>();
        for (Integer threshold : list) {
            if (threshold != null && threshold > 0 && threshold < duration && !valid.contains(threshold)) {
                valid.add(threshold);
            }
        }
        return valid;
    }

    public long getDoublePointsMinutes() {
        long duration = getDurationMinutes();
        long configured = plugin.getConfig().getLong("events.double-points-minutes", 5L);
        return Math.max(0L, Math.min(configured, duration / 2L));
    }

    public long getRemainingMillis() {
        return Math.max(0L, getDurationMillis() - state.elapsedMillis());
    }

    public WeekState getState() {
        return state;
    }

    public WeekBossBar getBossBar() {
        return bossBar;
    }
}
