package dev.restjack.draconicascension.compactcore;

/** Compact Energy Core rules with no Minecraft types, so the unit test can load them. */
public final class CompactCoreLogic {
    private CompactCoreLogic() {}

    /**
     * Tiers on the DA scale (#116), the same numbers as the Rift tiers. Never saved: a core's tier is its block id
     * ({@code <tier>_compact_energy_core}), so Drake came in below Wyvern without moving saved data (MIGRATIONS.md,
     * "New lower tier", way 2). Before #116 the code counted 0 Wyvern, 1 Draconic, 2 Chaotic.
     */
    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3;
    /** Tier names as they start the block ids, by tier. */
    public static final java.util.List<String> TIER_NAMES = java.util.List.of("drake", "wyvern", "draconic", "chaotic");

    /** The tier of a core block id path ({@code wyvern_compact_energy_core}), or -1 when it is not a core id. */
    public static int tierOfId(String path) {
        for (int t = 0; t < TIER_NAMES.size(); t++) if (path.equals(TIER_NAMES.get(t) + "_compact_energy_core")) return t;
        return -1;
    }

    /** A core below Chaotic can be fusion-upgraded to the next tier. */
    public static boolean canUpgrade(int tier) {
        return tier < CHAOTIC;
    }

    /** Rings around the orb: none for Drake, one more per tier up to three for Chaotic. */
    public static int rings(int tier) {
        return clamp(tier, DRAKE, CHAOTIC);
    }

    /**
     * #425: an empty or full core. Its orb size (from the fill) stays put, so the renderer keeps its rings on the
     * graphics card; a filling or draining core builds them each frame, so no new mesh is made every tick.
     */
    public static boolean steadyLook(float fill) {
        return fill == 0F || fill == 1F;
    }

    /**
     * #441 (owner picked mockup E): the inner sphere's turn in degrees at {@code time} ticks, a quarter of a degree a
     * tick (half the old speed, so the nebula texture reads as a slow swirl). The swirl shell turns at half this, the
     * other way.
     */
    public static float innerSpin(float time) {
        return time / 4F;
    }

    /** #425: the key of a kept ring: ring {@code k} (0-2) of look {@code look} (0-3) at radius {@code radius}. */
    public static long ringKey(int look, int k, float radius) {
        return (long) Float.floatToIntBits(radius) << 8 | (long) (look & 0xF) << 4 | k & 0xF;
    }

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
}
