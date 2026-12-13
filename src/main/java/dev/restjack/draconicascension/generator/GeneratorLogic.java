package dev.restjack.draconicascension.generator;


/**
 * Compact Generator maths, with no Minecraft classes so the unit tests can run it.
 * <p>
 * Fuel is counted in burn ticks, the furnace unit: coal is 1,600, a lava bucket 20,000 (20 per mB). A tier turns each
 * burn tick into {@code opPerBurnTick} OP (Normal mode), and the mode scales both the output and that fuel value.
 */
public final class GeneratorLogic {
    private GeneratorLogic() {}

    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3;
    /** Draconic and Chaotic also burn fluids (a tank); every tier burns items (#117: a tier keeps what the lower ones do). */
    public static final int FIRST_FLUID_TIER = DRACONIC;

    public static final String[] MODE_KEYS = {"eco_plus", "eco", "normal", "performance", "performance_plus"};
    public static final int ECO_PLUS = 0, ECO = 1, NORMAL = 2, PERFORMANCE = 3, PERFORMANCE_PLUS = 4;

    /** Item fuel slots, on every tier (#117). On the fluid tiers a fuel bucket in one is poured into the tank. */
    public static final int FUEL_SLOTS = 4;

    /** Output faces (#117): one bit per side ({@code Direction} index, 0 down ... 5 east); all on by default. */
    public static final int ALL_FACES = 0x3F;

    /** Every number the config sets. Arrays: per tier (4) or per mode (5). */
    public record Tuning(long[] output, int[] opPerBurnTick, long[] buffer, int[] tankMb, double[] modeOutput, double[] modeFuel) {
        public static final Tuning DEFAULT = new Tuning(
                new long[]{512, 2_048, 8_192, 32_768},
                new int[]{50, 60, 70, 80},
                new long[]{512_000, 2_048_000, 8_192_000, 32_768_000},
                new int[]{0, 0, 16_000, 32_000},
                new double[]{0.25, 0.5, 1.0, 1.5, 2.0},
                new double[]{2.0, 1.5, 1.0, 0.75, 0.5});
    }

    /** Is the side {@code face} (0-5) an Out side in this face mask? */
    public static boolean faceOn(int faces, int face) {
        return face >= 0 && face < 6 && (faces & (1 << face)) != 0;
    }

    /** The mask with one side switched (Out / Off); a bad side index changes nothing. */
    public static int toggleFace(int faces, int face) {
        return face >= 0 && face < 6 ? (faces ^ (1 << face)) & ALL_FACES : faces & ALL_FACES;
    }

    /** A saved face mask read back: only the six side bits count. */
    public static int loadFaces(int saved) {
        return saved & ALL_FACES;
    }

    /** The tier has a tank (and also burns fluids). */
    public static boolean burnsFluid(int tier) {
        return tier >= FIRST_FLUID_TIER;
    }

    public static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /** Full output, OP per tick, of a tier in a mode. */
    public static long modeOutput(Tuning t, int tier, int mode) {
        return Math.round(t.output()[tier] * t.modeOutput()[clamp(mode, 0, 4)]);
    }

    /** OP made from one burn tick of fuel, for a tier in a mode. */
    public static double opPerBurnTick(Tuning t, int tier, int mode) {
        return t.opPerBurnTick()[tier] * t.modeFuel()[clamp(mode, 0, 4)];
    }

    /** OP one item (or one bucket's worth) of fuel with this burn time gives. */
    public static long opPerFuel(Tuning t, int tier, int mode, long burnTicks) {
        return Math.round(burnTicks * opPerBurnTick(t, tier, mode));
    }

    /** The most a tier can push out per tick: its Performance Plus output (so a mode change never bottlenecks it). */
    public static long maxExtract(Tuning t, int tier) {
        long best = 0;
        for (int m = 0; m < 5; m++) best = Math.max(best, modeOutput(t, tier, m));
        return best;
    }

    /**
     * Draconic Evolution's throttle: full rate until the buffer is 75% full, then down to nothing as it fills.
     * 1.0 = full rate.
     */
    public static double throttle(long stored, long capacity) {
        if (capacity <= 0) return 0;
        double fill = Math.min(1, Math.max(0, stored / (double) capacity));
        return Math.min(1, (1 - fill) * 4);
    }

    /**
     * OP to make this tick: the mode's output times the throttle, at least 1 while there is room (DE does the same so a
     * nearly full buffer still tops up).
     */
    public static double production(Tuning t, int tier, int mode, long stored, long capacity) {
        if (stored >= capacity) return 0;
        return Math.max(1, throttle(stored, capacity) * modeOutput(t, tier, mode));
    }

    /**
     * Burn ticks per mB of a fluid: the data map value when there is one, else the fluid's bucket burn time / 1000
     * (lava: 20,000 / 1000 = 20). 0 = not a fuel.
     */
    public static int fluidBurnPerMb(Integer dataMapValue, int bucketBurnTime) {
        if (dataMapValue != null) return Math.max(0, dataMapValue);
        return Math.max(0, bucketBurnTime / 1000);
    }

    /** OP per mB of a fluid in this tier and mode. */
    public static double opPerMb(Tuning t, int tier, int mode, int burnPerMb) {
        return burnPerMb * opPerBurnTick(t, tier, mode);
    }

    /** mB needed to cover {@code burnTicks} of fuel (rounded up). */
    public static int mbFor(double burnTicks, int burnPerMb) {
        if (burnPerMb <= 0 || burnTicks <= 0) return 0;
        return (int) Math.ceil(burnTicks / burnPerMb);
    }

    /** Seconds the fuel on hand lasts at full output in this mode. */
    public static long secondsLeft(Tuning t, int tier, int mode, double burnTicks) {
        long out = modeOutput(t, tier, mode);
        if (out <= 0) return 0;
        double perTick = out / opPerBurnTick(t, tier, mode);
        return (long) (burnTicks / perTick / 20);
    }

    /**
     * #212: the state line's lang key ending for the screen: "running" while it makes OP, "off" when redstone stops it,
     * else why it is idle: "idle.full" (buffer full), "idle.fuel" (nothing to burn; never on the Creative generator)
     * or plain "idle". #488: {@code enabled} is what the redstone control says (the same mode and signal as the Control
     * tab and panel), and it comes first: a synced rate from a tick ago never shows Running while the tab is red.
     */
    public static String stateKey(boolean enabled, long made, long stored, long capacity, double fuelOnHand, boolean creative) {
        if (!enabled) return "off";
        if (made > 0) return "running";
        if (capacity > 0 && stored >= capacity) return "idle.full";
        if (!creative && fuelOnHand <= 0) return "idle.fuel";
        return "idle";
    }

    public static int comparator(long stored, long capacity) {
        if (stored <= 0 || capacity <= 0) return 0;
        return (int) Math.max(1, Math.min(15, Math.round(15.0 * stored / capacity)));
    }
}
