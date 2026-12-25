package dev.restjack.draconicascension.solar;

import dev.restjack.draconicascension.ui.StatusState;

/**
 * Solar Crystal rules (DA 1.5.0), no Minecraft types so the tests can run them. Owner's design 2026-11-29:
 * <ul>
 * <li>Output follows the sun: sin(pi * t / 12000) over the day (t = day time 0..12000), 0 at night. Read from the
 * world clock every second, never "time passed", so a Celestial Manipulator skip or sleeping gives no free energy.</li>
 * <li>Tiers: Drake Overworld only; Wyvern any skylit dimension; Draconic also works in dark dimensions (Nether, End) at a
 * flat rate and keeps a night floor; Chaotic works anywhere, sky or not.</li>
 * <li>Weather is the same for every tier (rain, thunder multiply); the Celestial Manipulator's Weather lock (Clear) is the fix.</li>
 * <li>A dimension with fixed time and skylight counts as noon (same rule as FTB Evolution Companion's solar patch).</li>
 * <li>Buffer = bufferSeconds of peak, times the capacitor in the slot (Wyvern x4, Draconic x16, Chaotic x64).</li>
 * </ul>
 */
public final class SolarLogic {
    private SolarLogic() {}

    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    public static final int DAY = 12000, FULL_DAY = 24000;

    /** Where the crystal is. */
    public static final int DIM_OVERWORLD = 0, DIM_SKYLIT = 1, DIM_FIXED = 2, DIM_DARK = 3;
    public static final int CLEAR = 0, RAIN = 1, THUNDER = 2;
    /** Why it makes what it makes (screen status line, HUD). */
    public static final int RUN = 0, NIGHT = 1, IDLE = 2, NO_SKY = 3, WRONG_DIM = 4, REDSTONE = 5, DARK = 6;
    public static final String[] STATUS_KEYS = {"run", "night", "idle", "no_sky", "wrong_dim", "redstone", "dark"};

    /**
     * The status box state (#101) of a status: making power (day, night floor, dark flat rate) = working, idle with no
     * sun = waiting, no sky / wrong dimension / redstone = stopped.
     */
    public static StatusState statusState(int status) {
        return switch (status) {
            case RUN, NIGHT, DARK -> StatusState.WORKING;
            case IDLE -> StatusState.WAITING;
            default -> StatusState.STOPPED;
        };
    }
    /** Lang key start of the screen's and Jade's state lines. */
    public static final String STATE = "screen.draconicascension.solar_crystal.state.";

    /**
     * #487: the state line's lang key for a status and the saved redstone int: a redstone stop says what the Control
     * panel says ("Off (Always off)", "Waiting for redstone (needs a signal)"), the rest their own words.
     */
    public static String stateKey(int status, int rs) {
        int st = clamp(status, 0, STATUS_KEYS.length - 1);
        return st == REDSTONE ? dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.stopKey(rs) : STATE + STATUS_KEYS[st];
    }

    /** #487: {@link #statusState(int)}, with a redstone stop coloured as the Control panel colours it. */
    public static StatusState statusState(int status, int rs) {
        return status == REDSTONE ? dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.stopState(rs) : statusState(status);
    }

    /** Saved redstone ints (#98: {@code RedstoneControl.STANDARD}; Always off is the new 3). */
    public static final int RS_IGNORE = 0, RS_HIGH = 1, RS_LOW = 2, RS_ALWAYS_OFF = 3;

    public record Tuning(long[] peak, double[] nightFloor, double[] darkFactor, double rain, double thunder, int bufferSeconds, int[] capMult) {
        public static final Tuning DEFAULT = new Tuning(new long[]{64, 512, 4096, 16384}, new double[]{0, 0, 0.25, 0.5},
                new double[]{0, 0, 0.5, 0.5}, 0.5, 0.25, 60, new int[]{1, 4, 16, 64});
    }

    /** Sunlight 0..1 for this world time; 0 all night. */
    public static double sun(long dayTime) {
        long t = Math.floorMod(dayTime, FULL_DAY);
        return t < DAY ? Math.sin(Math.PI * t / DAY) : 0;
    }

    public static boolean isDay(long dayTime) {
        return Math.floorMod(dayTime, FULL_DAY) < DAY;
    }

    /** Ticks until sunset (by day) or sunrise (at night). */
    public static long ticksLeft(long dayTime) {
        long t = Math.floorMod(dayTime, FULL_DAY);
        return t < DAY ? DAY - t : FULL_DAY - t;
    }

    /** 0..1 through the current day or night. */
    public static double phase(long dayTime) {
        long t = Math.floorMod(dayTime, FULL_DAY);
        return (t < DAY ? t : t - DAY) / (double) DAY;
    }

    public record Result(double frac, int status) {}

    /**
     * Share of peak this crystal makes right now.
     *
     * @param sun         {@link #sun} for the world time
     * @param sky         the block above sees the sky
     * @param redstoneOff the redstone mode says stop
     */
    public static Result frac(Tuning u, int tier, double sun, int dim, boolean sky, int weather, boolean redstoneOff) {
        if (redstoneOff) return new Result(0, REDSTONE);
        if (dim == DIM_DARK || (!sky && tier == 3)) {
            double d = u.darkFactor()[tier];
            if (d > 0) return new Result(d, DARK);
            return new Result(0, dim == DIM_DARK ? WRONG_DIM : NO_SKY);
        }
        if (tier == 0 && dim != DIM_OVERWORLD) return new Result(0, WRONG_DIM);
        if (!sky) return new Result(0, NO_SKY);
        double s = dim == DIM_FIXED ? 1 : sun, floor = u.nightFloor()[tier];
        double w = weather == THUNDER ? u.thunder() : weather == RAIN ? u.rain() : 1;
        int status = s > 0 && s >= floor ? RUN : floor > 0 ? NIGHT : IDLE;
        return new Result(Math.max(s, floor) * w, status);
    }

    public static long output(Tuning u, int tier, double frac) {
        return Math.round(u.peak()[tier] * Math.max(0, Math.min(1, frac)));
    }

    /**
     * #462: the output the world view (the crystal's tilt and the HUD) is sent, given the one it has: moves in steps of
     * 1% of the peak (at least 1 OP/t), and straight to 0 or the peak. The screen still gets the exact output.
     */
    public static long shownOutput(long shown, long now, long peak) {
        if (now == shown || now <= 0 || shown <= 0 || now >= peak) return now;
        return Math.abs(now - shown) >= Math.max(1, peak / 100) ? now : shown;
    }

    /** Buffer in OP: bufferSeconds of peak, times the capacitor (0 = none, 1 Wyvern, 2 Draconic, 3 Chaotic). */
    public static long buffer(Tuning u, int tier, int capTier) {
        return Math.max(1, u.peak()[tier] * 20L * u.bufferSeconds() * u.capMult()[Math.max(0, Math.min(3, capTier))]);
    }

    /**
     * #680 (the Fusion Conductor's rule, #647): the storage's capacity for a {@code real} buffer while it holds
     * {@code stored}. OP above a smaller buffer is kept: the capacity stays at the stored amount until it is spent.
     */
    public static long capacity(long real, long stored) {
        return Math.max(real, stored);
    }

    /** #680: the OP a tick adds: what the sun gives, up to the room left in the {@code real} buffer (none while over it). */
    public static long generated(long output, long stored, long real) {
        return output <= 0 || stored >= real ? 0 : Math.min(output, real - stored);
    }

    /** Corner gems = links: Drake 1 up to Chaotic 4. */
    public static int links(int tier) {
        return Math.max(1, Math.min(4, tier + 1));
    }

    /** {@code amount} over {@code n} takers; the remainder goes to the first ones. */
    public static long share(long amount, int n, int index) {
        if (n <= 0) return 0;
        return amount / n + (index < amount % n ? 1 : 0);
    }

    /**
     * Energy still to come before sunset (by day) or sunrise (at night), assuming the conditions now hold. Steps of 20
     * ticks; the screen calls this once a second at most.
     */
    public static long rest(Tuning u, int tier, long dayTime, int dim, boolean sky, int weather) {
        long t = Math.floorMod(dayTime, FULL_DAY), end = t < DAY ? DAY : FULL_DAY, sum = 0;
        for (long x = t; x < end; x += 20) sum += output(u, tier, frac(u, tier, sun(x), dim, sky, weather, false).frac()) * Math.min(20, end - x);
        return sum;
    }

    /**
     * "Lasts N nights" (#112, was "Night reserve"): the full buffer over a night's draw, where the draw is what the
     * crystal sends now, or a quarter of noon output while it sends nothing.
     */
    public static double nightsLasting(long capacity, long output, long peak) {
        long draw = Math.max(1, output > 0 ? output : peak / 4);
        return capacity / ((double) draw * DAY);
    }

    /** {@link #nightsLasting} with at most one decimal: "0.4", "3". */
    public static String nightsText(double nights) {
        return dev.restjack.draconicascension.ui.NumberFormat.decimal(nights);
    }

    public static int comparator(long stored, long max) {
        if (stored <= 0 || max <= 0) return 0;
        return 1 + (int) Math.min(14, stored * 14 / max);
    }

    /** "09:24" for the world time (0 = 06:00). */
    public static String clock(long dayTime) {
        long t = Math.floorMod(dayTime, FULL_DAY);
        long h = (t / 1000 + 6) % 24, m = (t % 1000) * 60 / 1000;
        return String.format("%02d:%02d", h, m);
    }

    public static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
