package dev.restjack.draconicascension.compactcore;

/** Compact Energy Core rules with no Minecraft types, so the unit test can load them. Tier 0 Wyvern, 1 Draconic, 2 Chaotic. */
public final class CompactCoreLogic {
    private CompactCoreLogic() {}

    /** Per side: takes power in (default), pushes power out, or does nothing. */
    public static final int SIDE_IN = 0, SIDE_OUT = 1, SIDE_OFF = 2;
    /** Saved redstone ints (#98: {@code RedstoneControl.STANDARD}; Always off is the new 3). */
    public static final int RS_IGNORE = 0, RS_HIGH = 1, RS_LOW = 2, RS_ALWAYS_OFF = 3;

    public static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    public static int nextSide(int mode, int steps) {
        return Math.floorMod(mode + steps, 3);
    }

    /** Output sides only push while redstone allows it; input always works. */
    public static boolean outputAllowed(int rsMode, boolean signal) {
        return dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.runs(rsMode, signal);
    }

    /** What may still go out this tick: the rate cap minus what already left, never more than is stored. */
    public static long outBudget(long rate, long sentThisTick, long stored) {
        return Math.max(0, Math.min(rate - sentThisTick, stored));
    }

    /** What one push to an output side may offer: an even share of the budget over the sides still to go, at least 1. */
    public static long share(long budget, int sidesLeft) {
        if (budget <= 0 || sidesLeft <= 0) return 0;
        return Math.max(1, budget / sidesLeft);
    }

    /** Energy kept when the core moves to another capacity (fusion upgrade or a config change): never above the new cap. */
    public static long carry(long stored, long capacity) {
        return Math.max(0, Math.min(stored, capacity));
    }

    /** Comparator 0..15: 0 only when empty, 15 only when full (like a vanilla container). */
    public static int comparator(long stored, long capacity) {
        if (stored <= 0 || capacity <= 0) return 0;
        if (stored >= capacity) return 15;
        return 1 + (int) Math.min(13, (long) ((double) stored / capacity * 14));
    }

    /** Ticks until full (charging) or empty (draining) at a net flow per tick; -1 when it is not changing. */
    public static long ticksTo(long stored, long capacity, long netPerTick) {
        if (netPerTick > 0) return (capacity - stored + netPerTick - 1) / netPerTick;
        if (netPerTick < 0) return (stored + (-netPerTick) - 1) / -netPerTick;
        return -1;
    }

    /** "1h 04m", "3m 20s", "12s" for a tick count; "-" for -1. */
    public static String duration(long ticks) {
        if (ticks < 0) return "-";
        long s = ticks / 20, h = s / 3600, m = (s % 3600) / 60;
        if (h > 99) return ">99h";
        if (h > 0) return h + "h " + String.format(java.util.Locale.ROOT, "%02dm", m);
        if (m > 0) return m + "m " + String.format(java.util.Locale.ROOT, "%02ds", s % 60);
        return s + "s";
    }
}
