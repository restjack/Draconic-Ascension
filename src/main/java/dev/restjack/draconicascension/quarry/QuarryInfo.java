package dev.restjack.draconicascension.quarry;

import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * #511 part 5: the Crystal Quarry's info features, the plain part (unit tested).
 * <ul>
 *   <li>{@link Readout}: what the Quarry Remote, the overlay and Jade show: the state, job %, time left, power per tick
 *       while it works, and how full the storage touching its casings is. The server works it out
 *       ({@code QuarryTile.readout}) and sends it as a small tag ({@link Readout#save}).</li>
 *   <li>{@link Cause} and {@link Tracker}: the chat alerts to the owner when it stops (no power, storage full, blocked,
 *       waiting for blocks, finished): one alert per cause until the cause changes, a cause must last {@link #HOLD_TICKS}
 *       first (so a quarry that runs and waits by turns on a thin power line does not ring), the same cause at most once
 *       every {@link #REPEAT_TICKS}, nothing on the first check after a load. #535: Alerts is a 3-way choice
 *       ({@link #ALERTS_OFF}, the default, {@link #ALERTS_PROBLEMS}, {@link #ALERTS_ALL}); a find is named in chat only
 *       while Alerts is on, at most one every {@link #FIND_GAP} ticks.</li>
 * </ul>
 * The words for these are in {@link QuarryInfoText} (game classes, so this class stays plain for the unit tests).
 */
public final class QuarryInfo {
    private QuarryInfo() {}

    /** A stop cause must last this long before it alerts (5 s); finds and finish alert at once. */
    public static final int HOLD_TICKS = 100;
    /** The same cause alerts at most once in this many ticks (5 minutes), however often it comes and goes. */
    public static final int REPEAT_TICKS = 6000;
    /** The overlay and the held remote ask the server again after this many ticks. */
    public static final int ASK_TICKS = 20;
    /** The overlay answers only within this distance (blocks) of the controller. */
    public static final double OVERLAY_RANGE = 32;

    /** #535: Alerts: off (the default for a new quarry), problems only, problems and the job done. */
    public static final int ALERTS_OFF = 0, ALERTS_PROBLEMS = 1, ALERTS_ALL = 2;
    /** #535: a find is named in chat at most once in this many ticks (the rest are on the Jobs tab's Finds list). */
    public static final int FIND_GAP = 100;

    /** #535: a saved or sent Alerts choice made safe (anything else is Off). */
    public static int alertMode(int m) {
        return m == ALERTS_PROBLEMS || m == ALERTS_ALL ? m : ALERTS_OFF;
    }

    /** #535: the problem alerts (no power, storage full, blocked, waiting for blocks) are sent. */
    public static boolean problems(int mode) {
        return alertMode(mode) != ALERTS_OFF;
    }

    /** #535: the job-done alerts (and the next job starting) are sent. */
    public static boolean doneAlerts(int mode) {
        return alertMode(mode) == ALERTS_ALL;
    }

    /**
     * #535: the Alerts choice a save holds: its own ({@code alerts}, -1 when the save has none); a save from before
     * #535 ({@code old}: it holds the job data every save writes) kept the alerts it had (muted: Off; else all of them);
     * anything else is a new quarry: Off.
     */
    public static int loadAlertMode(int alerts, boolean old, boolean muted) {
        if (alerts >= 0) return alertMode(alerts);
        if (old) return muted ? ALERTS_OFF : ALERTS_ALL;
        return ALERTS_OFF;
    }

    // ------------------------------------------------------------------ alerts

    /** Why the quarry stopped, for an alert. */
    public enum Cause {
        POWER("no_power", false), FULL("full", false), BLOCKED("blocked", false), FINISHED("finished", true),
        /** #535: out of dirt and stone for Put land back or Restore. */
        BLOCKS("no_blocks", false);

        public final String key;
        /** Alerts at once (no hold) and every time (no repeat gap): an event, not a state that may flicker. */
        public final boolean event;

        Cause(String key, boolean event) {
            this.key = key;
            this.event = event;
        }

        /** The cause a state stands for, or null when it is no stop worth an alert (working, stopped by hand, owner away). */
        public static @Nullable Cause of(QuarryMath.State s) {
            return switch (s) {
                case NO_POWER -> POWER;
                case OUTPUT_FULL -> FULL;
                case PROTECTED, BORDER, FEATURE_OFF -> BLOCKED;
                case NO_BLOCKS -> BLOCKS;
                default -> null;
            };
        }
    }

    /** The alert state of one quarry (not saved: after a load the first check only learns the state). */
    public static final class Tracker {
        private final int hold, repeat;
        private boolean primed;
        private @Nullable Cause now, alerted;
        private long since;
        private final Map<Cause, Long> last = new EnumMap<>(Cause.class);

        public Tracker() {
            this(HOLD_TICKS, REPEAT_TICKS);
        }

        /** Other times (GameTests). */
        public Tracker(int hold, int repeat) {
            this.hold = Math.max(0, hold);
            this.repeat = Math.max(0, repeat);
        }

        /**
         * Feeds the cause at game time {@code tick} (null: working or no stop). Returns the cause to alert now, or null.
         * Muted: the state is kept as if it alerted, so un-muting does not bring old alerts.
         */
        public @Nullable Cause feed(@Nullable Cause cause, long tick, boolean muted) {
            if (!primed) {
                primed = true;
                now = cause;
                alerted = cause;
                since = tick;
                return null;
            }
            if (cause != now) {
                now = cause;
                since = tick;
            }
            if (cause == null) {
                alerted = null;
                return null;
            }
            if (cause == alerted) return null;
            if (!cause.event && tick - since < hold) return null;
            Long l = last.get(cause);
            if (!cause.event && l != null && tick - l < repeat && tick >= l) return null;
            alerted = cause;
            last.put(cause, tick);
            return muted ? null : cause;
        }

        /** An event that is no state (the job finished): alerts unless muted. */
        public boolean event(Cause cause, long tick, boolean muted) {
            primed = true;
            last.put(cause, tick);
            return !muted;
        }
    }

    // ------------------------------------------------------------------ the readout

    /**
     * One look at a quarry. {@code state}: {@link QuarryMath.State} ordinal; {@code percent}: the job, 0 to 100 (-1: no
     * job); {@code secondsLeft} (-1: not known); {@code opPerTick}: what it draws while it works (0 when free);
     * {@code fill}: percent of the storage slots in use (-1: no storage); {@code held}: items waiting for room;
     * {@code cx, cz}: the chunk being mined (with a job); {@code full}: the reader may see the details (owner, team,
     * op); {@code age}: seconds since it was read (a remote's
     * look at a quarry whose chunk is not loaded uses the last one seen; 0: live); {@code power} (#520 option 4): the
     * store now ({@link QuarryPower.Status#NONE} for Creative and a stranger).
     */
    public record Readout(int state, int percent, long secondsLeft, long opPerTick, int fill, int held, int cx, int cz, boolean full,
                          long age, QuarryPower.Status power) {
        public static final Readout NONE = new Readout(QuarryMath.State.IDLE.ordinal(), -1, -1, 0, -1, 0, 0, 0, false, 0);

        public Readout {
            if (power == null) power = QuarryPower.Status.NONE;
        }

        /** Without the power status (as before #520 option 4). */
        public Readout(int state, int percent, long secondsLeft, long opPerTick, int fill, int held, int cx, int cz, boolean full, long age) {
            this(state, percent, secondsLeft, opPerTick, fill, held, cx, cz, full, age, QuarryPower.Status.NONE);
        }

        /** #520 option 4: OK, Low or None. */
        public QuarryPower.Level powerLevel() {
            return QuarryPower.level(stateEnum(), power);
        }

        public Readout withPower(QuarryPower.Status p) {
            return new Readout(state, percent, secondsLeft, opPerTick, fill, held, cx, cz, full, age, p);
        }

        public QuarryMath.State stateEnum() {
            return QuarryMath.State.of(state);
        }

        public boolean job() {
            return percent >= 0;
        }

        /** Only the state (for a player who may not see the rest). */
        public Readout limited() {
            return new Readout(state, -1, -1, 0, -1, 0, 0, 0, false, age);
        }

        public Readout withState(int s) {
            return new Readout(s, percent, secondsLeft, opPerTick, fill, held, cx, cz, full, age, power);
        }

        public Readout aged(long seconds) {
            return new Readout(state, percent, secondsLeft, opPerTick, fill, held, cx, cz, full, Math.max(0, seconds), power);
        }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("st", state);
            t.putInt("pct", percent);
            t.putLong("left", secondsLeft);
            t.putLong("opt", opPerTick);
            t.putInt("fill", fill);
            t.putInt("held", held);
            t.putInt("cx", cx);
            t.putInt("cz", cz);
            t.putBoolean("full", full);
            if (age > 0) t.putLong("age", age);
            if (power.known()) { // #520 option 4: the store, only when known; zeros left out
                t.putLong("pcap", power.cap());
                if (power.use() > 0) t.putLong("puse", power.use());
                if (power.in() > 0) t.putLong("pin", power.in());
                if (power.stored() > 0) t.putLong("psto", power.stored());
                if (power.low()) t.putBoolean("plow", true);
                if (power.speed() < 100) t.putByte("pspd", (byte) power.speed()); // #520 options 5 and 6: slowed or capped
                if (power.capOpt() > 0) t.putLong("pcapo", power.capOpt());
                if (power.byCap()) t.putBoolean("pbycap", true);
            }
            return t;
        }

        public static Readout load(CompoundTag t) {
            return new Readout(t.getIntOr("st", 0), Math.max(-1, Math.min(100, t.getIntOr("pct", -1))), t.getLongOr("left", -1L),
                    Math.max(0, t.getLongOr("opt", 0L)), Math.max(-1, Math.min(100, t.getIntOr("fill", -1))), Math.max(0, t.getIntOr("held", 0)),
                    t.getIntOr("cx", 0), t.getIntOr("cz", 0), t.getBooleanOr("full", false),
                    Math.max(0, t.getLongOr("age", 0L)), new QuarryPower.Status(t.getLongOr("puse", 0L),
                    t.getLongOr("pin", 0L), t.getLongOr("psto", 0L), t.getLongOr("pcap", 0L), t.getBooleanOr("plow", false),
                    t.getByteOr("pspd", (byte) 100), t.getLongOr("pcapo", 0L), t.getBooleanOr("pbycap", false)));
        }
    }

    /** Job percent: pieces done plus the share of the pieces being mined, of {@code total}; 99 at most until it is done. */
    public static int percent(int done, double partial, int total) {
        if (total <= 0) return 0;
        double p = (done + Math.max(0, partial)) / total * 100;
        return Math.max(0, Math.min(99, (int) Math.floor(p)));
    }

    /** Seconds for {@code blocks} at {@code blocksPerSecond}; -1 when it has no speed. */
    public static long secondsLeft(long blocks, double blocksPerSecond) {
        if (blocks <= 0) return 0;
        if (blocksPerSecond <= 0) return -1;
        return (long) Math.ceil(blocks / blocksPerSecond);
    }

    /** OP a tick while it works: {@code cost} a block at {@code blocksPerSecond}, for {@code heads} heads. */
    public static long opPerTick(long cost, double blocksPerSecond, int heads) {
        if (cost <= 0 || blocksPerSecond <= 0) return 0;
        return Math.round(cost * blocksPerSecond * Math.max(1, heads) / 20.0);
    }

    /** Percent of {@code slots} in use ({@code used}); -1 with no storage. */
    public static int fill(long used, long slots) {
        if (slots <= 0) return -1;
        return (int) Math.max(0, Math.min(100, Math.round(used * 100.0 / slots)));
    }
}
