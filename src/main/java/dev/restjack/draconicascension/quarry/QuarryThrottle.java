package dev.restjack.draconicascension.quarry;

/**
 * #520 options 5 and 6: Auto-throttle and the Power cap, the plain part (unit tested). Both slow the heads down by one
 * factor, 0 to 1, that the quarry multiplies its speed by; it never goes above 1 (normal speed).
 * <ul>
 *   <li>Auto-throttle (a per-quarry setting, off by default): with power coming in, the quarry draws what comes in, plus
 *       what its store holds above a small reserve ({@link #reserve}: {@value #RESERVE_BLOCKS} blocks for each head),
 *       spread over {@value #CATCH_TICKS} ticks (less while the store is under it, so it fills back). So it mines slower
 *       instead of stopping and starting. With nothing coming in it spends the store as before, then waits for power.</li>
 *   <li>Power cap (a per-quarry setting, 0: no cap): the most OP a tick it may draw. The factor keeps the draw at full
 *       speed under the cap. It does not change how fast the store fills.</li>
 * </ul>
 * Power is in OP a game tick, as the store's tracker measures it: the draw at full speed counts a Chrono speed-up.
 * {@link #step} lowers the factor at once and raises it by at most {@link #RISE} a tick, so it does not flicker.
 */
public final class QuarryThrottle {
    private QuarryThrottle() {}

    /** The reserve Auto-throttle keeps in the store: this many blocks for each head. */
    public static final int RESERVE_BLOCKS = 4;
    /** What the store holds over the reserve (or lacks under it) is spent (or filled back) over this many ticks. */
    public static final int CATCH_TICKS = 40;
    /** The factor rises by at most this much a tick (from nothing to full speed in a second); it drops at once. */
    public static final double RISE = 0.05;

    /** What holds the speed back: nothing, the power coming in (Auto-throttle), or the Power cap. */
    public enum Limit { NONE, POWER, CAP }

    /** The factor this tick and what limits it. */
    public record Step(double factor, Limit limit) {
        public static final Step FULL = new Step(1, Limit.NONE);

        /** The speed in percent, as shown ({@link QuarryThrottle#percent}). */
        public int percent() {
            return QuarryThrottle.percent(factor);
        }
    }

    /** OP a game tick at full speed: {@code cost} a block, {@code headSpeed} blocks a second a head, {@code heads}, {@code chrono} times. */
    public static double fullDraw(long cost, double headSpeed, int heads, int chrono) {
        if (cost <= 0 || headSpeed <= 0) return 0;
        return cost * headSpeed * Math.max(1, heads) * Math.max(1, chrono) / 20.0;
    }

    /** The store Auto-throttle keeps: {@value #RESERVE_BLOCKS} blocks for each head, half the store at most. */
    public static long reserve(long cost, int heads, long storeCap) {
        long r = Math.max(0, cost) * Math.max(1, heads) * RESERVE_BLOCKS;
        return Math.max(0, Math.min(r, Math.max(0, storeCap) / 2));
    }

    /**
     * Auto-throttle's factor: the input plus the store over the reserve (spread over {@value #CATCH_TICKS} ticks), of the
     * draw at full speed; 1 with nothing coming in (it spends the store, then waits) or no draw to slow.
     */
    public static double powerTarget(double full, long in, long stored, long reserve) {
        if (full <= 0 || in <= 0) return 1;
        double want = in + (double) (stored - reserve) / CATCH_TICKS;
        return clamp(want / full);
    }

    /** The Power cap's factor: the cap of the draw at full speed; 1 without a cap or under it. */
    public static double capTarget(double full, long capOpt) {
        if (capOpt <= 0 || full <= 0) return 1;
        return clamp(capOpt / full);
    }

    /**
     * The factor this tick from the last one ({@code prev}): the lower of Auto-throttle's (when {@code auto}) and the
     * cap's, reached at once going down and by {@link #RISE} a tick going up.
     */
    public static Step step(double prev, boolean auto, long capOpt, double full, long in, long stored, long reserve) {
        double p = auto ? powerTarget(full, in, stored, reserve) : 1, c = capTarget(full, capOpt);
        double target = Math.min(p, c);
        double f = target <= prev ? target : Math.min(target, clamp(prev) + RISE);
        if (f >= 1) return Step.FULL;
        return new Step(f, c < 1 && c <= p ? Limit.CAP : Limit.POWER);
    }

    /** The factor as a speed in percent: 100 at full speed, 0 stopped, else 1 to 99 (a little is never shown as 0). */
    public static int percent(double f) {
        if (f >= 1) return 100;
        if (f <= 0) return 0;
        return (int) Math.max(1, Math.min(99, Math.round(f * 100)));
    }

    /**
     * #520 option 7 with the cap: the seconds a job of {@code op} OP takes when its draw may not pass {@code capOpt} OP a
     * tick: at least {@code seconds} (its time at full speed); unchanged without a cap.
     */
    public static long cappedSeconds(long op, long seconds, long capOpt) {
        if (capOpt <= 0 || op <= 0) return seconds;
        long atCap = (long) Math.ceil(op / (capOpt * 20.0));
        return Math.max(seconds, atCap);
    }

    private static double clamp(double f) {
        return Double.isNaN(f) ? 1 : Math.max(0, Math.min(1, f));
    }
}
