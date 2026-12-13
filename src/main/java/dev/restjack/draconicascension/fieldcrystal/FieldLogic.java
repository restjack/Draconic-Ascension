package dev.restjack.draconicascension.fieldcrystal;

import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatusLine;
import dev.restjack.draconicascension.ui.StatusState;
/**
 * Field Crystal rules with no Minecraft or Draconic types, so the unit test can load them.
 * Tier index 0..3 = Drake, Wyvern, Draconic, Chaotic.
 */
public final class FieldLogic {
    private FieldLogic() {}

    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    /** Default box radius limit per tier; the game reads the config value instead (see {@link #radiusSource}). */
    public static final int[] RADIUS_MAX = {4, 6, 8, 12};
    /** Where the radius limit comes from: the defaults here, or the gadgets config once DA wires it up (Gadgets.register). */
    public static java.util.function.IntUnaryOperator radiusSource = t -> RADIUS_MAX[t];
    private static final int[] OFFSET_MAX = {8, 12, 16, 24};
    private static final int[] LINKS = {1, 2, 2, 3};

    public static final int MODE_ALL = 0, MODE_ALLOW = 1, MODE_DENY = 2;
    /** Saved redstone ints (#98: {@code RedstoneControl.STANDARD}; Always off is the new 3). */
    public static final int RS_IGNORE = 0, RS_NEED_SIGNAL = 1, RS_NEED_NO_SIGNAL = 2, RS_ALWAYS_OFF = 3;

    /** Max OP per tick into one machine: 8k, 32k, 128k, 512k. */
    public static int perMachineMax(int tier) {
        return 8_000 << (2 * tier);
    }

    /** Machines powered at once: 16, 32, 64, 128. */
    public static int machineMax(int tier) {
        return 16 << tier;
    }

    public static int radiusMax(int tier) {
        return Math.max(1, radiusSource.applyAsInt(tier));
    }

    public static int offsetMax(int tier) {
        return OFFSET_MAX[tier];
    }

    public static int links(int tier) {
        return LINKS[tier];
    }

    /** Draconic crystal buffer: 4M, 16M, 64M, 256M (same as DE's getCapacityForTier). */
    public static long capacity(int tier) {
        return 4_000_000L << (2 * tier);
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    /**
     * Box relative to the crystal, inclusive: {minX, minY, minZ, maxX, maxY, maxZ}.
     * Radius r on an axis gives 2r+1 blocks, centred on the offset.
     */
    public static int[] box(int[] radius, int[] offset) {
        return dev.restjack.draconicascension.ui.BoxPicker.box(radius, offset);
    }

    /** The shared box limits for a tier (#109): radius 0 to max and offset -max to max, each on its own. */
    public static dev.restjack.draconicascension.ui.BoxPicker.Limits boxLimits(int tier) {
        return dev.restjack.draconicascension.ui.BoxPicker.Limits.perAxis(radiusMax(tier), offsetMax(tier));
    }

    public static boolean inBox(int[] box, int dx, int dy, int dz) {
        return dx >= box[0] && dx <= box[3] && dy >= box[1] && dy <= box[4] && dz >= box[2] && dz <= box[5];
    }

    /** Does a machine get power under this list mode? */
    public static boolean allowed(int mode, boolean ticked) {
        return switch (mode) {
            case MODE_ALLOW -> ticked;
            case MODE_DENY -> !ticked;
            default -> true;
        };
    }

    /** The cap for one machine: its own override if set (>= 0), else the default; never above the tier max. */
    public static int cap(int override, int defaultMax, int tier) {
        return clamp(override >= 0 ? override : defaultMax, 0, perMachineMax(tier));
    }

    public static boolean redstoneAllows(int rsMode, boolean signal) {
        return dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.runs(rsMode, signal);
    }

    /** Lang key start of the screen's status lines. */
    public static final String SUM = "screen.draconicascension.field_crystal.sum.";

    /**
     * The status line (#101) the screen and Jade show (#138): redstone stop, no power, no machines, or how many it powers.
     * {@code limit} is this tier's machine limit ({@link #machineMax}). #487: a redstone stop reads as the Control
     * panel says it ("Off (Always off)", "Waiting for redstone (needs a signal)").
     */
    public static StatusLine status(int rsMode, boolean signal, long stored, int links, int found, int powered, int limit) {
        if (!redstoneAllows(rsMode, signal)) return dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.stopLine(rsMode);
        if (stored <= 0) return links == 0 ? StatusLine.of(StatusState.STOPPED, SUM + "no_link")
                : StatusLine.of(StatusState.WAITING, SUM + "empty");
        if (found == 0) return StatusLine.of(StatusState.WAITING, SUM + "none");
        if (powered >= limit && found > powered) return StatusLine.of(StatusState.WORKING, SUM + "limit", powered, found, limit);
        return StatusLine.of(StatusState.WORKING, SUM + "powering", powered, found);
    }

    /** How full a machine is, 0..1; one that reports no capacity gives 2 so "emptiest first" puts it last. */
    public static double fill(long stored, long max) {
        return max <= 0 ? 2 : Math.min(1.0, Math.max(0, stored) / (double) max);
    }

    public static boolean full(long stored, long max) {
        return max > 0 && stored >= max;
    }

    /** "12.4M/16.0M", or "-" when the machine reports no capacity. */
    public static String storage(long stored, long max) {
        return max <= 0 ? "-" : NumberFormat.shortNum(Math.max(0, stored)) + "/" + NumberFormat.shortNum(max);
    }
}
