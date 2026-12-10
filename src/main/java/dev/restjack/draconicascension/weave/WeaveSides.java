package dev.restjack.draconicascension.weave;

/**
 * #187: the Weave I/O's side model, plain Java so it can be unit-tested. Each side has, for each type (redstone, items,
 * fluids), a mode (Off, In, Out or Both), an In colour, an Out colour and a face; each direction (In, Out) has its own
 * filter, speed, priority and order (redstone: Invert, and the Out power level). What moves: for each type and colour,
 * the In ends feed the Out ends, each end with its own direction's speed and filter.
 * <p>
 * Old saves (#185 and before) had one colour and one setting per side and type; {@link #oldDirection} says which
 * direction they go to, so nothing in them is lost.
 */
public final class WeaveSides {
    private WeaveSides() {}

    /** Types, in the save's order ("r", "i", "f", "e"): redstone, items, fluids, and (#81) energy, added last. */
    public static final int REDSTONE = 0, ITEMS = 1, FLUIDS = 2, ENERGY = 3, TYPES = 4;
    /** Save keys of the types. A save from before #81 has no "e": energy loads as Off. */
    public static final String[] TYPE_KEYS = {"r", "i", "f", "e"};
    /** A bit for every type. */
    public static final int ALL_TYPES = (1 << TYPES) - 1;
    /** Directions: In (takes from the block into the network), Out (gives to the block). */
    public static final int IN = 0, OUT = 1;
    /** Modes (saved ints; never change their meaning). */
    public static final int OFF = 0, MODE_IN = 1, MODE_OUT = 2, BOTH = 3, MODES = 4;
    /** Speeds (saved ints): Max (the tier's), Half, Quarter, Slow (a sixteenth). */
    public static final int MAX = 0, HALF = 1, QUARTER = 2, SLOW = 3, SPEEDS = 4;
    /** What each speed divides the tier's amount by. */
    public static final int[] SPEED_DIV = {1, 2, 4, 16};
    /** Speed names for lang keys. */
    public static final String[] SPEED_KEYS = {"max", "half", "quarter", "slow"};
    /** Moves per second: one every {@link WeaveLogic#MOVE_TICKS} ticks. */
    public static final int MOVES_PER_SECOND = 20 / WeaveLogic.MOVE_TICKS;
    /** Redstone Out power levels: 0 passes the colour's strength (as before #187), 1..15 gives that level while on. */
    public static final int POWER_SAME = 0, POWER_MAX = 15;

    public static boolean hasIn(int mode) {
        return mode == MODE_IN || mode == BOTH;
    }

    public static boolean hasOut(int mode) {
        return mode == MODE_OUT || mode == BOTH;
    }

    /** Has the mode this direction ({@link #IN} / {@link #OUT})? */
    public static boolean has(int mode, int dir) {
        return dir == IN ? hasIn(mode) : hasOut(mode);
    }

    /** The mode from which directions are on. */
    public static int mode(boolean in, boolean out) {
        return in ? (out ? BOTH : MODE_IN) : out ? MODE_OUT : OFF;
    }

    /** A saved mode read back safely (a broken value is Off). */
    public static int mode(int saved) {
        return saved >= OFF && saved < MODES ? saved : OFF;
    }

    /** The mode after a step in the order Off, In, Out, Both ({@code d} = 1 next, -1 back). */
    public static int step(int mode, int d) {
        return Math.floorMod(mode(mode) + d, MODES);
    }

    /** A saved speed read back safely. */
    public static int speed(int saved) {
        return Math.clamp(saved, MAX, SLOW);
    }

    /** #190: the least a fluid end moves per move: one bucket, so blocks that take or give only whole buckets (a cauldron) work. */
    public static final int FLUID_FLOOR = 1000;

    /**
     * Items (or mB) one end moves per move at this speed: the tier's amount divided, at least 1. Never above the tier.
     * #190: a fluid end (thread or side) moves at least {@link #FLUID_FLOOR} at every speed.
     */
    public static int perMove(boolean fluid, int tier, int speed) {
        int base = WeaveLogic.perMove(fluid, tier);
        int n = Math.max(1, Math.round(base / (float) SPEED_DIV[speed(speed)]));
        return fluid ? Math.min(base, Math.max(FLUID_FLOOR, n)) : n;
    }

    /** #81: energy (OP, or FE) one end moves per move at this speed: the crystal's amount ({@code base}) divided, at least 1. */
    public static int perMoveEnergy(int base, int speed) {
        return Math.max(1, Math.round(base / (float) SPEED_DIV[speed(speed)]));
    }

    /** The same per second (a move every {@link WeaveLogic#MOVE_TICKS} ticks). */
    public static int perSecond(boolean fluid, int tier, int speed) {
        return perMove(fluid, tier, speed) * MOVES_PER_SECOND;
    }

    /** A fluid amount shown in B when it is a whole number of buckets (1000 mB), else in mB. */
    public static boolean buckets(int mb) {
        return mb >= 1000 && mb % 1000 == 0;
    }

    /** A saved power level read back safely. */
    public static int power(int saved) {
        return Math.clamp(saved, POWER_SAME, POWER_MAX);
    }

    /** The power-level button's steps: Same, 15, 8, 1, back to Same ({@code d} = 1), or the other way. */
    public static int nextPower(int level, int d) {
        int[] steps = {POWER_SAME, 15, 8, 1};
        int at = 0;
        for (int i = 0; i < steps.length; i++) if (steps[i] == power(level)) at = i;
        boolean listed = steps[at] == power(level);
        if (!listed) return d > 0 ? 15 : POWER_SAME; // a level set another way starts the steps again
        return steps[Math.floorMod(at + d, steps.length)];
    }

    // ------------------------------------------------------------------ old saves (#185 and before)

    /**
     * The direction an old single setting goes to: a redstone side by its Out flag, an item or fluid part by its card
     * mode (In stays In; Out and Stock are Out, Stock keeps its amount on the Out direction).
     */
    public static int oldDirection(boolean redstone, boolean out, int flowMode) {
        if (redstone) return out ? OUT : IN;
        return flowMode == WeaveLogic.IN ? IN : OUT;
    }

    /** The mode an old setting loads as: its direction when it was on, else Off. */
    public static int oldMode(boolean on, int dir) {
        return on ? (dir == IN ? MODE_IN : MODE_OUT) : OFF;
    }
}
