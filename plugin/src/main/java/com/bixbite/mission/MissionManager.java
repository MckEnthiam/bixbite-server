package com.bixbite.mission;

import com.bixbite.BixbitePlugin;
import com.bixbite.model.Faction;
import com.bixbite.storage.JsonFile;
import com.google.gson.reflect.TypeToken;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Missions hebdomadaires de faction : missions.per-week objectifs tirés au hasard (graine = faction + semaine),
 * remis à zéro à chaque nouvelle semaine de jeu. Une mission terminée verse sa récompense en Bixbite au trésor.
 */
public final class MissionManager {

    /** Contenu de missions.json. */
    private static final class State {
        int weekNumber;
        Map<String, List<Mission>> missions = new HashMap<>();
    }

    private final BixbitePlugin plugin;
    private final JsonFile<State> file;
    private State state = new State();
    private boolean dirty;
    private BukkitTask saveTask;

    public MissionManager(BixbitePlugin plugin) {
        this.plugin = plugin;
        this.file = new JsonFile<>(plugin, "missions.json", new TypeToken<State>() {}.getType());
    }

    public void load() {
        state = file.load(State::new);
        if (state.missions == null) {
            state.missions = new HashMap<>();
        }
        plugin.getFactionManager().addRemovalListener(id -> {
            if (state.missions.remove(id) != null) {
                dirty = true;
            }
        });
    }

    public void start() {
        stop();
        saveTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (dirty) {
                dirty = false;
                file.saveAsync(snapshot());
            }
        }, 20L * 30, 20L * 30);
    }

    public void stop() {
        if (saveTask != null) {
            saveTask.cancel();
            saveTask = null;
        }
    }

    public void saveSync() {
        file.saveSync(snapshot());
    }

    /** Missions de la semaine pour cette faction (tirées à la première demande). */
    public List<Mission> missionsOf(Faction faction) {
        ensureCurrentWeek();
        return Collections.unmodifiableList(state.missions.computeIfAbsent(faction.id(), id -> generate(faction)));
    }

    /** Progression déclenchée par un joueur (compte pour sa faction). */
    public void progress(UUID playerId, MissionType type, int amount) {
        Faction faction = plugin.getFactionManager().getFactionOf(playerId);
        if (faction != null) {
            progress(faction, type, amount);
        }
    }

    public void progress(Faction faction, MissionType type, int amount) {
        for (Mission mission : missionsOf(faction)) {
            if (mission.type() != type) {
                continue;
            }
            int before = mission.progress();
            if (mission.advance(amount)) {
                complete(faction, mission);
            }
            if (mission.progress() != before) {
                dirty = true;
            }
        }
    }

    private void complete(Faction faction, Mission mission) {
        faction.addBixbite(mission.reward());
        plugin.getSaveScheduler().markDirty();
        file.saveAsync(snapshot());
        Component message = Component.text("Mission accomplie : ", NamedTextColor.GOLD)
                .append(Component.text(mission.type().label(), NamedTextColor.YELLOW))
                .append(Component.text(" (+" + mission.reward() + " Bixbite au trésor)", NamedTextColor.RED));
        for (UUID memberId : faction.members().keySet()) {
            Player member = Bukkit.getPlayer(memberId);
            if (member != null) {
                member.sendMessage(message);
                member.playSound(member.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.4f);
                plugin.getSidebarManager().update(member);
            }
        }
    }

    private void ensureCurrentWeek() {
        int week = plugin.getWeekManager() != null ? plugin.getWeekManager().getState().weekNumber() : 1;
        if (state.weekNumber != week) {
            state.weekNumber = week;
            state.missions.clear();
            dirty = true;
        }
    }

    private List<Mission> generate(Faction faction) {
        List<MissionType> pool = new ArrayList<>(List.of(MissionType.values()));
        Collections.shuffle(pool, new Random(31L * faction.id().hashCode() + state.weekNumber));
        int count = Math.max(1, Math.min(pool.size(), plugin.getConfig().getInt("missions.per-week", 3)));
        List<Mission> missions = new ArrayList<>();
        for (MissionType type : pool.subList(0, count)) {
            String path = "missions.types." + type.name() + ".";
            missions.add(new Mission(type,
                    plugin.getConfig().getInt(path + "target", type.defaultTarget()),
                    plugin.getConfig().getLong(path + "reward", type.defaultReward())));
        }
        dirty = true;
        return missions;
    }

    private State snapshot() {
        State copy = new State();
        copy.weekNumber = state.weekNumber;
        state.missions.forEach((id, list) -> {
            List<Mission> missions = new ArrayList<>();
            for (Mission mission : list) {
                missions.add(mission.copy());
            }
            copy.missions.put(id, missions);
        });
        return copy;
    }
}
