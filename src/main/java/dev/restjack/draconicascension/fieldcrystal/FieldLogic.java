package dev.restjack.draconicascension.fieldcrystal;

import dev.restjack.draconicascension.ui.NumberFormat;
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

    // ------------------------------------------------------------------ Oxygen and Food toggles (DA 1.4.0, design #64)

    /** Food points a crystal can store: the per-tier config value times the tier (Drake 1 .. Chaotic 4). */
    public static int foodCapacity(int tier, int perTier) {
        return perTier * (tier + 1);
    }

    /** How many of {@code count} food items with {@code nutrition} each fit into the buffer (at least one if any room is left). */
    public static int foodItemsThatFit(int stored, int capacity, int nutrition, int count) {
        if (nutrition <= 0 || count <= 0 || stored >= capacity) return 0;
        return Math.min(count, Math.max(1, (capacity - stored) / nutrition));
    }

    /** Points to give a player at {@code foodLevel} (0..20): what is missing, limited by the buffer and by the OP to pay for it. */
    public static int feed(int foodLevel, int stored, long energy, long opPerPoint) {
        int want = Math.min(Math.max(0, 20 - foodLevel), stored);
        if (opPerPoint > 0) want = (int) Math.min(want, energy / opPerPoint);
        return Math.max(0, want);
    }

    /** Saturation that goes with {@code points} taken out of a buffer holding {@code stored} points and {@code saturation}. */
    public static float saturationShare(float saturation, int stored, int points) {
        return stored <= 0 ? 0 : saturation * points / stored;
    }

    /** Oxygen: refill a player whose air is below max, if the crystal can pay this tick. */
    public static boolean refillAir(int air, int maxAir, long energy, long opPerTick) {
        return air < maxAir && energy >= opPerTick;
    }
}
