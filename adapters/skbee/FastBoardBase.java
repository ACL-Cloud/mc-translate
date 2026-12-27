package com.shanebeestudios.skbee.api.fastboard.base;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import nativehost.Packets;
import net.kyori.adventure.text.Component;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;

/** The board of one player's side bar: its lines are the shown names of scores called after colours, sent to nobody else. */
public abstract class FastBoardBase<T> {
    private static final int SIDEBAR = 1;
    private final Player player;
    private final String id = "fb-" + Integer.toHexString(ThreadLocalRandom.current().nextInt());
    private final List<T> lines = new ArrayList<>(), scores = new ArrayList<>();
    private T title = emptyLine();
    private boolean deleted;

    protected FastBoardBase(Player player) {
        this.player = Objects.requireNonNull(player, "player");
        objective(0);
        Packets.send(player, Packets.display(SIDEBAR, id));
    }
    protected abstract Component text(T value);
    protected abstract T emptyLine();

    private void objective(int mode) { Packets.send(player, Packets.objective(id, mode, text(title), 0, NumberFormat.blank())); }
    private static String owner(int score) { return ChatColor.values()[score].toString(); }
    private static <T> T at(List<T> list, int score) { return score < list.size() ? list.get(list.size() - score - 1) : null; }
    private void score(int score) {
        T shown = at(scores, score); // no number without one
        Packets.send(player, Packets.score(owner(score), id, score, text(at(lines, score)), shown == null ? NumberFormat.blank() : NumberFormat.fixed(text(shown))));
    }

    public synchronized T getTitle() { return title; }
    public synchronized void updateTitle(T title) {
        if (this.title.equals(Objects.requireNonNull(title, "title"))) return;
        this.title = title;
        objective(2);
    }
    public synchronized List<T> getLines() { return new ArrayList<>(lines); }
    public synchronized T getLine(int line) { return lines.get(line); }
    public synchronized Optional<T> getScore(int line) { return Optional.ofNullable(scores.get(line)); }
    public synchronized void updateLine(int line, T value) { updateLine(line, value, null); }
    public synchronized void updateLine(int line, T value, T score) {
        List<T> l = getLines(), s = new ArrayList<>(scores);
        while (l.size() <= line) { l.add(emptyLine()); s.add(null); }
        l.set(line, value); s.set(line, score);
        updateLines(l, s);
    }
    public synchronized void removeLine(int line) {
        if (line >= size()) return;
        List<T> l = getLines(), s = new ArrayList<>(scores);
        l.remove(line); s.remove(line);
        updateLines(l, s);
    }
    @SafeVarargs public final void updateLines(T... lines) { updateLines(Arrays.asList(lines)); }
    public void updateLines(Collection<T> lines) { updateLines(lines, null); }
    public synchronized void updateLines(Collection<T> lines, Collection<T> scores) {
        if (scores != null && scores.size() != lines.size()) throw new IllegalArgumentException("The size of the scores must match the size of the board");
        if (lines.size() >= ChatColor.values().length) throw new IllegalArgumentException("Line number is too high: " + lines.size());
        List<T> oldLines = getLines(), oldScores = new ArrayList<>(this.scores);
        this.lines.clear(); this.lines.addAll(lines);
        this.scores.clear(); this.scores.addAll(scores != null ? scores : Collections.nCopies(lines.size(), null));
        for (int i = oldLines.size(); i-- > size(); ) Packets.send(player, Packets.resetScore(owner(i), id));
        // The lines that go are the last ones by score, the first ones on the screen.
        while (oldLines.size() > size()) { oldLines.remove(0); oldScores.remove(0); }
        for (int i = 0; i < size(); i++)
            if (!Objects.equals(at(oldLines, i), at(this.lines, i)) || !Objects.equals(at(oldScores, i), at(this.scores, i))) score(i);
    }
    public synchronized void updateScore(int line, T score) { scores.set(line, score); score(size() - line - 1); }
    public void removeScore(int line) { updateScore(line, null); }
    @SafeVarargs public final void updateScores(T... scores) { updateScores(Arrays.asList(scores)); }
    public synchronized void updateScores(Collection<T> scores) { updateLines(getLines(), scores); }
    public Player getPlayer() { return player; }
    public String getId() { return id; }
    public synchronized boolean isDeleted() { return deleted; }
    public synchronized int size() { return lines.size(); }
    public synchronized void delete() {
        if (deleted) return;
        for (int i = 0; i < size(); i++) Packets.send(player, Packets.resetScore(owner(i), id));
        objective(1);
        deleted = true;
    }
}
