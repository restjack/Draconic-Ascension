package dev.restjack.draconicascension.quarry;

/**
 * #534: the numbers on the Crystal Quarry's Jobs tab card, in plain Java so unit tests can check them: which card shows
 * (running, done or idle), how far the job is and the time left. No Minecraft classes (the unit tests load it).
 */
public final class QuarryJobCard {
    private QuarryJobCard() {}

    /** The map's piece states ({@code QuarryTile.MAP_WAITING} and the rest are these). */
    public static final byte MAP_WAITING = 0, MAP_WORKING = 1, MAP_DONE = 2, MAP_SKIPPED = 3;

    /** The card's state: a job is set (running or stopped), the last job finished, or nothing. */
    public enum Kind { RUNNING, DONE, IDLE }

    /** The card for {@code jobOn} (a job set), {@code finished} and a summary kept ({@code hasDone}). */
    public static Kind kind(boolean jobOn, boolean finished, boolean hasDone) {
        if (jobOn) return Kind.RUNNING;
        return finished && hasDone ? Kind.DONE : Kind.IDLE;
    }

    /**
     * How far the job is, 0 to 1: a fill by blocks put down against the blocks it said ({@code fillTotal} &gt; 0); a
     * dig by the map's pieces (done or skipped count whole, the piece the frame shows counts by its {@code step} of
     * {@code steps}). {@code map}: {@link QuarryTile#mapOf} rows; {@code total}: the job's pieces when there is no map.
     */
    public static double progress(int[][] map, int total, int step, int steps, boolean fill, long filled, long fillTotal) {
        if (fill && fillTotal > 0) return clamp(filled / (double) fillTotal);
        int n = map.length > 0 ? map.length : total;
        if (n <= 0) return 0;
        double done = 0;
        boolean working = false;
        for (int[] p : map) {
            if (p[2] == MAP_DONE || p[2] == MAP_SKIPPED) done++;
            else if (p[2] == MAP_WORKING) working = true;
        }
        if (working && steps > 0) done += Math.max(0, Math.min(steps, step)) / (double) steps;
        return clamp(done / n);
    }

    /** The whole percent shown for {@code p} (0 to 100; 100 only when it is all done). */
    public static int percent(double p) {
        int pct = (int) Math.floor(clamp(p) * 100);
        return p >= 1 ? 100 : Math.min(99, pct);
    }

    /**
     * Seconds left at the pace so far: {@code ticks} worked for {@code progress}; -1 while too little is done to tell
     * (under 1%).
     */
    public static long secondsLeft(long ticks, double progress) {
        if (progress < 0.01 || ticks <= 0) return -1;
        if (progress >= 1) return 0;
        return (long) Math.ceil(ticks / 20.0 * (1 - progress) / progress);
    }

    /**
     * #573: a running job that waits now (no power, storage full, out of dirt and stone, blocked, a redstone pause...):
     * the card says "waiting" instead of a time left.
     */
    public static boolean waiting(QuarryMath.State s) {
        return s != QuarryMath.State.RUNNING && s != QuarryMath.State.RESTORING && s != QuarryMath.State.LOADING
                && s != QuarryMath.State.FINISHED && s != QuarryMath.State.IDLE;
    }

    /** #573: the job puts land back now (or waits for dirt and stone to do so): the status line says Restoring. */
    public static boolean restoring(QuarryMath.State s) {
        return s == QuarryMath.State.RESTORING || s == QuarryMath.State.NO_BLOCKS;
    }

    private static double clamp(double d) {
        return Double.isNaN(d) ? 0 : Math.max(0, Math.min(1, d));
    }
}
