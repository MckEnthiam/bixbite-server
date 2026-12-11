package com.bixbite.lucky;

import com.bixbite.BixbitePlugin;
import com.bixbite.cosmetic.PackSounds;
import com.bixbite.cosmetic.TitleFont;
import com.bixbite.teleport.TeleportEffects;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Un duel Lucky Island : arène construite, joueurs en cage, compte à rebours de 5 s, combat ; mort subite à
 * lucky.sudden-death-seconds (lueur et foudre régulière), égalité à lucky.max-seconds. Une seule vie : mort, chute
 * dans le vide ou déconnexion = défaite.
 */
final class LuckyMatch {

    enum State { COUNTDOWN, RUNNING, ENDED }

    private static final int COUNTDOWN = 5;

    private final BixbitePlugin plugin;
    private final LuckyMatches matches;
    final int slot;
    private final ArenaBuilder arena;
    private final List<UUID> players;
    private State state = State.COUNTDOWN;
    private BukkitTask task;
    private int seconds;

    LuckyMatch(BixbitePlugin plugin, LuckyMatches matches, int slot, ArenaBuilder arena, Player a, Player b) {
        this.plugin = plugin;
        this.matches = matches;
        this.slot = slot;
        this.arena = arena;
        this.players = List.of(a.getUniqueId(), b.getUniqueId());
    }

    ArenaBuilder arena() {
        return arena;
    }

    IslandTheme theme() {
        return arena.theme;
    }

    boolean running() {
        return state == State.RUNNING;
    }

    boolean ended() {
        return state == State.ENDED;
    }

    List<UUID> players() {
        return players;
    }

    Player opponent(Player player) {
        for (UUID id : players) {
            if (!id.equals(player.getUniqueId())) {
                return Bukkit.getPlayer(id);
            }
        }
        return null;
    }

    void start() {
        arena.build();
        for (int side = 0; side < 2; side++) {
            Player player = Bukkit.getPlayer(players.get(side));
            if (player == null) {
                continue;
            }
            TeleportEffects.beam(player.getLocation());
            matches.teleport(player, arena.spawn(side));
            TeleportEffects.arrive(player);
            prepare(player);
            Player other = opponent(player);
            TitleFont.showTitle(player, Title.title(Component.text("Lucky Island", NamedTextColor.GOLD),
                    Component.text("Îles : " + arena.theme.label + "  -  contre " + (other != null ? other.getName() : "?"), NamedTextColor.GRAY),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1800), Duration.ofMillis(300))));
        }
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    private void prepare(Player player) {
        if (player.getGameMode() != GameMode.CREATIVE) {
            player.setGameMode(GameMode.SURVIVAL);
        }
        player.getInventory().clear();
        player.getActivePotionEffects().forEach(e -> player.removePotionEffect(e.getType()));
        player.setHealth(Objects.requireNonNull(player.getAttribute(Attribute.MAX_HEALTH)).getValue());
        player.setFoodLevel(20);
        player.setSaturation(10);
        player.setFireTicks(0);
        player.setFallDistance(0);
        player.getInventory().addItem(new ItemStack(Material.WOODEN_SWORD), new ItemStack(arena.theme.bridge, 16),
                new ItemStack(Material.BREAD, 4));
    }

    private void tick() {
        seconds++;
        if (state == State.COUNTDOWN) {
            int left = COUNTDOWN - seconds + 1;
            if (left > 0) {
                forEach(p -> {
                    TitleFont.showTitle(p, Title.title(Component.text(String.valueOf(left), left <= 2 ? NamedTextColor.RED : NamedTextColor.GOLD),
                            Component.text("Cassez les lucky blocks !", NamedTextColor.GRAY),
                            Title.Times.times(Duration.ZERO, Duration.ofMillis(900), Duration.ofMillis(100))));
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 0.8f + (COUNTDOWN - left) * 0.15f);
                });
                return;
            }
            state = State.RUNNING;
            arena.openCages();
            forEach(p -> {
                TitleFont.showTitle(p, Title.title(Component.text("GO !", NamedTextColor.GREEN), Component.empty(),
                        Title.Times.times(Duration.ZERO, Duration.ofMillis(800), Duration.ofMillis(300))));
                PackSounds.PORTAL.play(p, 1f, 1.4f);
            });
            seconds = 0;
            return;
        }
        if (state != State.RUNNING) {
            return;
        }
        int sudden = plugin.getConfig().getInt("lucky.sudden-death-seconds", 300);
        int max = Math.max(sudden + 30, plugin.getConfig().getInt("lucky.max-seconds", 480));
        int left = max - seconds;
        forEach(p -> p.sendActionBar(Component.text((seconds >= sudden ? "Mort subite  " : "") + left / 60 + ":" + String.format("%02d", left % 60),
                seconds >= sudden ? NamedTextColor.RED : NamedTextColor.YELLOW)));
        if (seconds == sudden) {
            forEach(p -> {
                p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, PotionEffect.INFINITE_DURATION, 0, false, false));
                TitleFont.showTitle(p, Title.title(Component.text("MORT SUBITE", NamedTextColor.DARK_RED),
                        Component.text("La foudre s'abat sur les îles", NamedTextColor.GRAY),
                        Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(500))));
                PackSounds.ALARM.play(p, 1f, 1.2f);
            });
        }
        if (seconds > sudden && (seconds - sudden) % 12 == 0) {
            forEach(p -> {
                ThreadLocalRandom r = ThreadLocalRandom.current();
                p.getWorld().strikeLightning(p.getLocation().add(r.nextDouble(-1.5, 1.5), 0, r.nextDouble(-1.5, 1.5)));
            });
        }
        if (left <= 0) {
            end(null);
        }
    }

    /** Ce joueur est éliminé (mort, vide, déconnexion) : l'autre gagne. */
    void eliminate(Player loser) {
        if (state == State.ENDED) {
            return;
        }
        Player winner = opponent(loser);
        end(winner != null ? winner.getUniqueId() : otherThan(loser.getUniqueId()));
    }

    private UUID otherThan(UUID id) {
        return players.get(0).equals(id) ? players.get(1) : players.get(0);
    }

    void end(UUID winnerId) {
        if (state == State.ENDED) {
            return;
        }
        state = State.ENDED;
        if (task != null) {
            task.cancel();
        }
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            boolean won = id.equals(winnerId);
            if (winnerId != null) {
                plugin.getFactionManager().getOrCreatePlayerData(id, p != null ? p.getName() : "?").addLuckyResult(won);
            }
            if (p == null) {
                continue;
            }
            p.removePotionEffect(PotionEffectType.GLOWING);
            Component title = winnerId == null ? Component.text("ÉGALITÉ", NamedTextColor.YELLOW)
                    : won ? Component.text("VICTOIRE", NamedTextColor.GOLD) : Component.text("DÉFAITE", NamedTextColor.RED);
            TitleFont.showTitle(p, Title.title(title, Component.text("Retour au lobby dans 5 s", NamedTextColor.GRAY),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(3), Duration.ofMillis(800))));
            if (won) {
                PackSounds.FANFARE.play(p, 1f, 1f);
                fireworks(p);
            }
        }
        plugin.getSaveScheduler().markDirty();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (UUID id : players) {
                Player p = Bukkit.getPlayer(id);
                if (p != null && !p.isDead() && arena.contains(p.getLocation())) {
                    matches.lobby().enter(p);
                }
            }
            matches.forget(this);
        }, 100L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            arena.clear();
            matches.release(this);
        }, 140L);
    }

    /** Fin immédiate (arrêt du serveur) : retour au lobby et arène vidée tout de suite. */
    void abort() {
        state = State.ENDED;
        if (task != null) {
            task.cancel();
        }
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && arena.contains(p.getLocation())) {
                matches.lobby().enter(p);
            }
        }
        arena.clear();
    }

    private void fireworks(Player player) {
        for (int i = 0; i < 3; i++) {
            int delay = i * 8;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                player.getWorld().spawn(player.getLocation().add(0, 1, 0), Firework.class, f -> {
                    var meta = f.getFireworkMeta();
                    meta.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE)
                            .withColor(Color.YELLOW, Color.ORANGE, Color.RED).withFade(Color.WHITE).withFlicker().build());
                    meta.setPower(1);
                    f.setFireworkMeta(meta);
                });
            }, delay);
        }
    }

    private void forEach(java.util.function.Consumer<Player> action) {
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline()) {
                action.accept(p);
            }
        }
    }
}
