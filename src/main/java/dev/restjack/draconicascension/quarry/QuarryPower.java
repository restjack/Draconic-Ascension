package dev.restjack.draconicascension.quarry;

import org.jetbrains.annotations.Nullable;

/**
 * #520 option 4 and 7: the Crystal Quarry's power status and the job estimate against its power, the plain part (unit
 * tested; the words are in {@link QuarryInfoText} and the screen).
 * <ul>
 *   <li>{@link Status}: what its store does now: the draw ({@code use}, OP a tick over the last second), the power coming
 *       in ({@code in}, averaged the same way), what is stored and the store's size, and the low-power flag the Swarm
 *       shows (under {@value QuarryFrame#LOW_SECONDS} s of mining in store). The Job page, Jade and the Quarry Remote show
 *       it.</li>
 *   <li>{@link Level}: one level for all three: None (waiting for power, or nothing stored and nothing coming in), Low
 *       (the low-power flag, or the store draining: less coming in than it uses) or OK.</li>
 *   <li>{@link #versus}: a job's OP and time against the store and the input now.</li>
 * </ul>
 */
public final class QuarryPower {
    private QuarryPower() {}

    /**
     * The input must be this many percent under the draw before the store counts as draining: both are one-second
     * averages, and a store that the input keeps topped up reads a little under the draw now and then.
     */
    public static final int DRAIN_MARGIN = 2;

    /** The power level, with its lang key and colour (0 green, 1 amber, 2 red, as {@link QuarryMath#colour}). */
    public enum Level {
        OK("ok", 0), LOW("low", 1), NONE("none", 2);

        public final String key;
        public final int colour;

        Level(String key, int colour) {
            this.key = key;
            this.colour = colour;
        }
    }

    /**
     * The store now: {@code use} and {@code in} in OP a tick, {@code stored} and {@code cap} in OP ({@code cap} 0: not
     * known, as for Creative, a stranger's look or an old reading), {@code low}: the low-power flag. #520 options 5 and 6:
     * {@code speed} the speed in percent (100: full; less while Auto-throttle or the Power cap slows it),
     * {@code capOpt} the Power cap in OP a tick (0: none) and {@code byCap}: the cap is what slows it.
     */
    public record Status(long use, long in, long stored, long cap, boolean low, int speed, long capOpt, boolean byCap) {
        public static final Status NONE = new Status(0, 0, 0, 0, false);

        public Status {
            use = Math.max(0, use);
            in = Math.max(0, in);
            cap = Math.max(0, cap);
            stored = Math.max(0, Math.min(stored, cap));
            speed = Math.max(0, Math.min(100, speed));
            capOpt = Math.max(0, capOpt);
            byCap = byCap && speed < 100;
        }

        /** At full speed, no cap (as before #520 options 5 and 6). */
        public Status(long use, long in, long stored, long cap, boolean low) {
            this(use, in, stored, cap, low, 100, 0, false);
        }

        /** #520 option 5: Auto-throttle slows it to the power coming in. */
        public boolean slowed() {
            return speed < 100 && !byCap;
        }

        /** #520 option 6: the Power cap slows it. */
        public boolean capped() {
            return speed < 100 && byCap;
        }

        /** It has a store to tell about (not Creative, not a stranger's look). */
        public boolean known() {
            return cap > 0;
        }

        public boolean draining() {
            return QuarryPower.draining(stored, cap, in, use);
        }

        /** Seconds the store lasts at the net drain now; -1: steady (it does not drain). */
        public long lasts() {
            return lastsSeconds(stored, cap, in, use);
        }
    }

    /**
     * The level: None when it waits for power ({@link QuarryMath.State#NO_POWER}) or has nothing stored and nothing
     * coming in; Low with the low-power flag, a draining store or slowed by Auto-throttle (#520 option 5); else OK (the
     * Power cap is the owner's choice, not a want of power).
     */
    public static Level level(QuarryMath.State state, Status s) {
        if (state == QuarryMath.State.NO_POWER) return Level.NONE;
        if (s.stored() <= 0 && s.in() <= 0) return Level.NONE;
        if (s.low() || s.draining() || s.slowed()) return Level.LOW; // #520 option 5: slowed to the power coming in
        return Level.OK;
    }

    /**
     * The store drains: it uses power, the store is not full, and less comes in than it uses (by more than
     * {@link #DRAIN_MARGIN} percent).
     */
    public static boolean draining(long stored, long cap, long in, long use) {
        if (use <= 0 || stored >= cap) return false;
        return Math.max(0, in) * 100.0 < use * (100.0 - DRAIN_MARGIN);
    }

    /** Seconds {@code stored} lasts at {@code use - in} OP a tick (rounded down, 0 when empty); -1 when it does not drain. */
    public static long lastsSeconds(long stored, long cap, long in, long use) {
        if (!draining(stored, cap, in, use)) return -1;
        long net = use - Math.max(0, in);
        return (long) Math.floor(Math.max(0, stored) / (net * 20.0));
    }

    // ------------------------------------------------------------------ option 7: a job against the power

    /** How a job's power compares (the line the estimate's tooltip shows). */
    public enum Fit {
        /** What is stored pays for the whole job. */
        STORE_COVERS,
        /** The input now (with what is stored) keeps it at full speed. */
        KEEPS_UP,
        /** The input is under the job's draw: it takes longer ({@link Versus#seconds}). */
        LIMITED,
        /** Nothing comes in and the store is short: {@link Versus#covered} percent of the job. */
        SHORT,
        /** Nothing comes in and the store is full: a full store takes nothing, so the input is not known. */
        UNKNOWN
    }

    /**
     * {@code op} the job's energy, {@code times}: that many of the full store ({@code op / cap}), {@code fit}, the time
     * ({@code seconds}: the estimate's at full speed, or longer when the input holds it back) and {@code covered}: the
     * percent of the job what is stored pays for (100 at most).
     */
    public record Versus(long op, double times, Fit fit, long seconds, int covered) {}

    /**
     * A job of {@code op} OP that takes {@code seconds} at full speed, against {@code stored} of {@code cap} OP and
     * {@code in} OP a tick coming in now. While what is stored lasts it runs at full speed, then at the input's pace:
     * the time is the longer of the estimate's and {@code (op - stored) / in}. Null when the job is free.
     */
    public static @Nullable Versus versus(long op, long seconds, long stored, long cap, long in) {
        if (op <= 0) return null;
        stored = Math.max(0, Math.min(stored, Math.max(0, cap)));
        double times = cap > 0 ? (double) op / cap : 0;
        int covered = (int) Math.min(100, Math.floor(stored * 100.0 / op));
        long secs = Math.max(0, seconds);
        if (stored >= op) return new Versus(op, times, Fit.STORE_COVERS, secs, 100);
        if (in <= 0) return new Versus(op, times, cap > 0 && stored >= cap ? Fit.UNKNOWN : Fit.SHORT, -1, covered);
        long limited = (long) Math.ceil((op - stored) / (in * 20.0));
        return limited <= secs ? new Versus(op, times, Fit.KEEPS_UP, secs, covered) : new Versus(op, times, Fit.LIMITED, limited, covered);
    }
}
