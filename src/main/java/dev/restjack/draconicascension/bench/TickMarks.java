package dev.restjack.draconicascension.bench;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Dev tool (#592): the server bench's tick times set against what the working quarries did in each tick, so a slow
 * tick can be named. Per recorded tick the bench notes how many quarries began a new piece ({@code pieces}) and how many
 * end-of-piece sweeps ran ({@code sweeps}); this sums it up: the slowest ticks with their marks, and the slowest tick
 * with a mark against the slowest without one. Plain Java, unit tested.
 */
public final class TickMarks {
    private TickMarks() {}

    /** The slowest ticks listed. */
    public static final int SLOWEST = 5;

    /** One tick: its number in the recording, its time in ms, the pieces begun and the sweeps run in it. */
    public record Tick(int tick, double ms, int pieces, int sweeps) {
        public boolean marked() {
            return pieces > 0 || sweeps > 0;
        }
    }

    /**
     * The summary: ticks with a mark, the slowest of those and of the rest (ms, 0 when none), and the {@code top}
     * slowest ticks, slowest first.
     */
    public record Summary(int markedTicks, double markedMaxMs, double otherMaxMs, List<Tick> slowest) {}

    /** Sums up {@code ns} (each tick's time in ns) with each tick's {@code pieces} and {@code sweeps} (same length or shorter: 0). */
    public static Summary summarize(long[] ns, int[] pieces, int[] sweeps, int top) {
        List<Tick> all = new ArrayList<>(ns.length);
        int marked = 0;
        double markedMax = 0, otherMax = 0;
        for (int i = 0; i < ns.length; i++) {
            Tick t = new Tick(i, ns[i] / 1e6, i < pieces.length ? pieces[i] : 0, i < sweeps.length ? sweeps[i] : 0);
            all.add(t);
            if (t.marked()) {
                marked++;
                markedMax = Math.max(markedMax, t.ms());
            } else otherMax = Math.max(otherMax, t.ms());
        }
        all.sort(Comparator.comparingDouble(Tick::ms).reversed().thenComparingInt(Tick::tick));
        return new Summary(marked, markedMax, otherMax, List.copyOf(all.subList(0, Math.min(Math.max(0, top), all.size()))));
    }

    /** How many entries of {@code now} differ from {@code before} (same length), then {@code before} takes {@code now}'s values. */
    public static int changed(int[] before, int[] now) {
        int n = 0;
        for (int i = 0; i < now.length && i < before.length; i++) if (before[i] != now[i]) n++;
        System.arraycopy(now, 0, before, 0, Math.min(now.length, before.length));
        return n;
    }

    /** The sum of {@code now}'s entries less {@code before}'s (counters that only grow), then {@code before} takes {@code now}'s values. */
    public static int grown(int[] before, int[] now) {
        int n = 0;
        for (int i = 0; i < now.length && i < before.length; i++) n += Math.max(0, now[i] - before[i]);
        System.arraycopy(now, 0, before, 0, Math.min(now.length, before.length));
        return n;
    }

    /** Debug text of a summary (the log line). */
    static String text(Summary s) {
        return s.markedTicks() + " ticks with a piece change or sweep (max " + round(s.markedMaxMs()) + " ms), others max " + round(s.otherMaxMs())
                + " ms; slowest " + Arrays.toString(s.slowest().stream().map(t -> "#" + t.tick() + " " + round(t.ms()) + " ms" + (t.marked() ? " (piece "
                + t.pieces() + ", sweep " + t.sweeps() + ")" : "")).toArray());
    }

    private static double round(double v) {
        return Math.round(v * 1000) / 1000.0;
    }
}
