package dev.restjack.draconicascension.bench;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Dev tool (#611): the working-quarry kinds' two checks, kept free of game classes so they are unit tested.
 * <ul>
 *   <li>{@link Start}: the start step. The timed window only begins once every quarry has been seen at work at least
 *       once ({@code BenchQuarries#notAtWork}); one never seen within {@link #START_LIMIT_TICKS} fails the run, by name.</li>
 *   <li>{@link #blocks}: the blocks each quarry did in the timed window (a miner's mined, the restorer's put back). The
 *       run is INVALID when any quarry did none, or a miner did under half the miners' median.</li>
 * </ul>
 */
public final class QuarryCheck {
    private QuarryCheck() {}

    /** Ticks the start step waits for every quarry to be seen at work (as perf_bench_quarries_working, #610). */
    public static final int START_LIMIT_TICKS = 1200;
    /** A miner under this share of the miners' median blocks in the timed window marks the run INVALID. */
    public static final double MINER_SHARE = 0.5;
    /** The rule as the output says it. */
    public static final String RULE = "INVALID when a quarry did 0 blocks in the timed window, or a miner under half the miners' median";

    /** How the output names job {@code i}: "quarry 3 (a miner, controller at 24 13)" (relative to the bench origin). */
    public static String name(int i, PerfPlan.QuarryJob j) {
        return "quarry " + (i + 1) + " (" + (j.restore() ? "the restorer" : "a miner") + ", controller at " + j.x() + " " + j.z() + ")";
    }

    /** The start step's state: the tick (counted from the build) each quarry was first seen at work, -1 while not yet. */
    public static final class Start {
        private final long[] seen;
        private final int limit;
        private long opened = -1;

        public Start(int quarries, int limitTicks) {
            seen = new long[quarries];
            Arrays.fill(seen, -1);
            limit = limitTicks;
        }

        /** Quarry {@code i} is at work on {@code tick}; the first such tick is kept. Opens once every quarry has been seen. */
        public void atWork(int i, long tick) {
            if (seen[i] < 0) seen[i] = tick;
            if (opened < 0 && Arrays.stream(seen).allMatch(s -> s >= 0)) opened = tick;
        }

        /** Whether quarry {@code i} has been seen at work. */
        public boolean seen(int i) {
            return seen[i] >= 0;
        }

        /** True once every quarry has been seen at work: the timed window may begin. */
        public boolean open() {
            return opened >= 0;
        }

        /** The tick the start step opened (the last quarry first seen at work), or -1. */
        public long openedAt() {
            return opened;
        }

        /** True when {@code tick} is past the limit and the step has not opened: the run fails. */
        public boolean timedOut(long tick) {
            return !open() && tick >= limit;
        }

        /** The quarries not yet seen at work, in job order. */
        public List<Integer> never() {
            List<Integer> out = new ArrayList<>();
            for (int i = 0; i < seen.length; i++) if (seen[i] < 0) out.add(i);
            return out;
        }

        /** A copy of the first ticks seen at work (-1: never). */
        public long[] seenTicks() {
            return seen.clone();
        }
    }

    /** The timed window's verdict: valid, or why not (each quarry under the rule named). */
    public record Verdict(boolean valid, double minerMedian, List<String> why) {}

    /**
     * The blocks each quarry did in the timed window ({@code blocks[i]} for job {@code jobs.get(i)}): INVALID when any
     * did 0, or a miner did under {@link #MINER_SHARE} of the miners' median. The restorer puts land back at its own
     * speed, so it is only held to more than 0.
     */
    public static Verdict blocks(long[] blocks, List<PerfPlan.QuarryJob> jobs) {
        long[] miners = new long[jobs.size()];
        int n = 0;
        for (int i = 0; i < jobs.size(); i++) if (!jobs.get(i).restore()) miners[n++] = blocks[i];
        double median = median(Arrays.copyOf(miners, n));
        List<String> why = new ArrayList<>();
        for (int i = 0; i < jobs.size(); i++) {
            PerfPlan.QuarryJob j = jobs.get(i);
            if (blocks[i] <= 0) why.add(name(i, j) + " did 0 blocks");
            else if (!j.restore() && blocks[i] < median * MINER_SHARE) why.add(name(i, j) + " mined " + blocks[i] + ", under half the miners' median " + median);
        }
        return new Verdict(why.isEmpty(), median, List.copyOf(why));
    }

    static double median(long[] v) {
        if (v.length == 0) return 0;
        long[] a = v.clone();
        Arrays.sort(a);
        int m = a.length / 2;
        return a.length % 2 == 1 ? a[m] : (a[m - 1] + a[m]) / 2.0;
    }
}
