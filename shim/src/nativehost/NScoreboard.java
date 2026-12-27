package nativehost;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import java.util.*;
import net.kyori.adventure.text.Component;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Team;
import org.mockbukkit.mockbukkit.boss.BossBarImplementationMock;
import org.mockbukkit.mockbukkit.scoreboard.ObjectiveMock;
import org.mockbukkit.mockbukkit.scoreboard.ScoreMock;
import org.mockbukkit.mockbukkit.scoreboard.ScoreboardMock;

/** Scoreboards and boss bars, as told to each player: a player sees one board, changes are sent once per answer to the server. */
final class NScoreboard {
    private NScoreboard() {}

    private record Score(int value, Component name, NumberFormat format) {}
    private record Shown(Component title, int render, NumberFormat format, Map<String, Score> scores) {}
    private record Crew(Packets.Team look, Set<String> members) {}
    /** Slot to objective: only objectives in a slot are known to clients. */
    private record State(Map<Integer, String> slots, Map<String, Shown> objectives, Map<String, Crew> teams) {}
    private static final State EMPTY = new State(Map.of(), Map.of(), Map.of());

    private static final Map<ScoreboardMock, State> SENT = new WeakHashMap<>();
    private static final Map<UUID, ScoreboardMock> SEES = new HashMap<>();
    private static int polled;

    static void start() { BossBarImplementationMock.sender = (to, id, action, bar) -> Packets.send(to, Packets.bar(id, action, bar)); }

    static void flush() {
        Collection<? extends Player> online = Host.server.getOnlinePlayers();
        if (online.isEmpty()) { SEES.clear(); return; }
        Map<ScoreboardMock, List<Player>> viewers = new IdentityHashMap<>();
        for (Player p : online) if (p.getScoreboard() instanceof ScoreboardMock b) viewers.computeIfAbsent(b, x -> new ArrayList<>()).add(p);
        for (Player p : online) ((NView) p).border();
        SEES.keySet().removeIf(id -> Host.server.getPlayer(id) == null);
        boolean poll = Main.ticks - polled >= 10;
        if (poll) polled = Main.ticks;
        viewers.forEach((board, players) -> {
            if (poll) poll(board, online);
            State old = SENT.getOrDefault(board, EMPTY), now = old;
            if (board.changed) {
                board.changed = false;
                try { now = state(board); }
                catch (ConcurrentModificationException | NullPointerException e) { board.changed = true; return; }
                SENT.put(board, now);
            }
            List<byte[]> change = now == old ? List.of() : change(old, now);
            for (Player p : players) {
                ScoreboardMock before = SEES.put(p.getUniqueId(), board);
                if (before == board) { for (byte[] x : change) Packets.send(p, x); continue; }
                if (before != null) for (byte[] x : change(SENT.getOrDefault(before, EMPTY), EMPTY)) Packets.send(p, x);
                for (byte[] x : change(EMPTY, now)) Packets.send(p, x);
            }
        });
    }

    /** Scores the game keeps by itself. */
    private static void poll(ScoreboardMock board, Collection<? extends Player> online) {
        for (Objective o : board.getObjectives()) {
            String kind = o.getTrackedCriteria().getName();
            if (o.getDisplaySlot() == null || !o.getTrackedCriteria().isReadOnly()) continue;
            for (Player p : online) {
                int v = switch (kind) {
                    case "health" -> (int) Math.ceil(p.getHealth() + p.getAbsorptionAmount());
                    case "food" -> p.getFoodLevel();
                    case "level" -> p.getLevel();
                    case "xp" -> p.getTotalExperience();
                    case "air" -> p.getRemainingAir();
                    case "armor" -> { var a = p.getAttribute(org.bukkit.attribute.Attribute.ARMOR); yield a == null ? 0 : (int) a.getValue(); }
                    default -> 0;
                };
                var s = o.getScore(p.getName());
                if (!s.isScoreSet() || s.getScore() != v) s.setScore(v);
            }
        }
    }

    private static int slot(DisplaySlot s) {
        return switch (s) {
            case PLAYER_LIST -> 0;
            case SIDEBAR -> 1;
            case BELOW_NAME -> 2;
            default -> 3 + ChatColor.valueOf(s.name().substring("SIDEBAR_TEAM_".length())).ordinal();
        };
    }

    private static State state(ScoreboardMock board) {
        Map<Integer, String> slots = new HashMap<>();
        Map<String, Shown> objectives = new HashMap<>();
        for (DisplaySlot s : DisplaySlot.values()) {
            ObjectiveMock o = board.getObjective(s);
            if (o == null) continue;
            slots.put(slot(s), o.getName());
            Map<String, Score> scores = new HashMap<>();
            for (ScoreMock x : o.getScores()) if (x.isScoreSet()) scores.put(x.getEntry(), new Score(x.getScore(), x.customName(), x.numberFormat()));
            objectives.put(o.getName(), new Shown(o.displayName(), o.getRenderType().ordinal(), o.numberFormat(), scores));
        }
        Map<String, Crew> teams = new HashMap<>();
        for (Team t : board.getTeams()) {
            var look = new Packets.Team(t.displayName(), t.prefix(), t.suffix(), t.getOption(Team.Option.NAME_TAG_VISIBILITY).ordinal(), t.getOption(Team.Option.COLLISION_RULE).ordinal(),
                t.getColor().ordinal(), (t.allowFriendlyFire() ? 1 : 0) | (t.canSeeFriendlyInvisibles() ? 2 : 0));
            teams.put(t.getName(), new Crew(look, t.getEntries()));
        }
        return new State(slots, objectives, teams);
    }

    /** From one state to another. An empty new state means the client forgets the board. */
    private static List<byte[]> change(State old, State now) {
        List<byte[]> out = new ArrayList<>();
        old.teams.forEach((name, t) -> { if (!now.teams.containsKey(name)) out.add(Packets.team(name, 1, null, null)); });
        now.teams.forEach((name, t) -> {
            Crew was = old.teams.get(name);
            if (was == null) { out.add(Packets.team(name, 0, t.look, t.members)); return; }
            if (!was.look.equals(t.look)) out.add(Packets.team(name, 2, t.look, null));
            // Leaving comes first: a name in two teams at once throws a client out.
            Set<String> gone = new HashSet<>(was.members), came = new HashSet<>(t.members);
            gone.removeAll(t.members);
            came.removeAll(was.members);
            gone.removeIf(m -> now.teams.entrySet().stream().anyMatch(e -> !e.getKey().equals(name) && e.getValue().members.contains(m)));
            if (!gone.isEmpty()) out.add(Packets.team(name, 4, null, gone));
            if (!came.isEmpty()) out.add(Packets.team(name, 3, null, came));
        });
        old.objectives.forEach((name, o) -> { if (!now.objectives.containsKey(name)) out.add(Packets.objective(name, 1, null, 0)); });
        now.objectives.forEach((name, o) -> {
            Shown was = old.objectives.get(name);
            if (was == null) out.add(Packets.objective(name, 0, o.title, o.render, o.format));
            else if (!was.title.equals(o.title) || was.render != o.render || !Objects.equals(was.format, o.format)) out.add(Packets.objective(name, 2, o.title, o.render, o.format));
            if (was != null) for (String entry : was.scores.keySet()) if (!o.scores.containsKey(entry)) out.add(Packets.resetScore(entry, name));
            o.scores.forEach((entry, s) -> { if (was == null || !s.equals(was.scores.get(entry))) out.add(Packets.score(entry, name, s.value, s.name, s.format)); });
        });
        now.slots.forEach((slot, name) -> { if (!name.equals(old.slots.get(slot)) || !old.objectives.containsKey(name)) out.add(Packets.display(slot, name)); });
        // An objective that is gone left its slot with it.
        old.slots.forEach((slot, name) -> { if (!now.slots.containsKey(slot) && now.objectives.containsKey(name)) out.add(Packets.display(slot, "")); });
        return out;
    }
}
