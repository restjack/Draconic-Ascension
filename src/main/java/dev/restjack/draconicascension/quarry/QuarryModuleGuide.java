package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.laserdrill.LaserModuleFit;
import dev.restjack.draconicascension.quarry.QuarryModules.Fit;
import dev.restjack.draconicascension.quarry.QuarryModules.Kind;

import java.util.Collection;
import java.util.List;

/**
 * #530: what the Crystal Quarry's "All modules" guide (a side button on the quarry screen, the Laser Drill module guide
 * of #405 for the quarry) says about each module kind it takes, and the Modules page's live power in OP/t (#520 option 3).
 * Plain Java (no game classes), so the tests read it directly; the window is {@code client.QuarryModuleGuideWindow}.
 * <p>
 * One row per kind in use ({@link Kind#used}): icon, name, lowest tier, what it does in a quarry (the same lines as the
 * items' tooltips: a Laser Drill module's #529 quarry line where it differs, else the Modules page's line; a quarry
 * module's own tooltip), its power, how many fit at this tier, and its state here.
 */
public final class QuarryModuleGuide {
    private QuarryModuleGuide() {}

    public static final String KEY = "screen.draconicascension.quarry.guide.";

    /** The kinds the guide lists, in kind order. */
    public static List<Kind> kinds() {
        return Kind.used();
    }

    /** A lang key and its arguments. */
    public record Line(String key, List<Object> args) {
        public Line(String key, Object... args) {
            this(key, List.of(args));
        }
    }

    /**
     * What a kind does in a quarry: a Laser Drill kind's #529 quarry line ({@link LaserModuleFit#quarryKey}) where it
     * works differently, else the Modules page's line; a quarry module's item tooltip (with the server's numbers).
     */
    public static Line what(Kind k, QuarryModules.Effects e) {
        if (!k.own()) {
            String q = LaserModuleFit.quarryKey(k.type);
            return new Line(q != null ? q : "screen.draconicascension.quarry.module." + k.key + ".info");
        }
        return new Line("tooltip.draconicascension.quarry_module." + k.key, tooltipArgs(k, e));
    }

    /** The arguments of a quarry module's tooltip line (Speed, Efficiency, Lava to Power), shared with the item's tooltip. */
    public static Object[] tooltipArgs(Kind k, QuarryModules.Effects e) {
        return switch (k) {
            case SPEED -> new Object[]{e.speedPercent()};
            case EFFICIENCY -> new Object[]{e.efficiencySlowPercent()};
            case LAVA_POWER -> new Object[]{QuarryOp.op(e.lavaOP())};
            default -> new Object[0];
        };
    }

    /**
     * Its power, from the live numbers: Fortune by level ("10 / 20 / 30% a block"), Restore a block put back, Efficiency
     * less, none at 0; free on Creative.
     */
    public static Line cost(Kind k, QuarryModules.Costs c, int tier) {
        if (QuarryModules.builtIn(tier)) return new Line(KEY + "cost.free");
        if (k == Kind.FORTUNE) {
            int[] f = c.fortune();
            return new Line(KEY + "cost.fortune", f[1], f[2], f[3]);
        }
        int pct = QuarryModules.percent(c, k, 1);
        if (pct == 0) return new Line(KEY + "cost.none");
        if (k == Kind.RESTORE) return new Line(KEY + "cost.restore", pct);
        if (pct < 0) return new Line(KEY + "cost.less", -pct);
        return new Line(KEY + (k.stacks() ? "cost.each" : "cost.block"), pct);
    }

    /** How many fit at this tier: "Fits 1 here", "Up to 3 here", Creative's "Built in", or "Needs Draconic or higher". */
    public static Line fits(Kind k, int tier) {
        if (QuarryModules.builtIn(tier)) return new Line(KEY + "fits.built_in");
        int n = k.stackLimit(tier);
        if (n <= 0) return new Line(KEY + "fits.tier", QuarryMath.TIER_NAMES[k.minTier]);
        return k.stacks() ? new Line(KEY + "fits.stack", n, k.stackLimit(QuarryMath.CHAOTIC)) : new Line(KEY + "fits.one");
    }

    /** A row's state here. */
    public enum State {
        /** Fitted (or built in on Creative) and switched on. */
        ON,
        /** Fitted (or built in) and switched off. */
        OFF,
        /** Fits this tier but none is in. */
        FITS,
        /** Below the kind's lowest tier: greyed, "needs Draconic or higher". */
        NEEDS_TIER;

        public String key() {
            return KEY + "state." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** The state of {@code k} on a quarry of {@code tier} with these modules and switches. */
    public static State state(Kind k, int tier, List<Fit> fitted, Collection<Kind> off) {
        if (k.stackLimit(tier) <= 0) return State.NEEDS_TIER;
        boolean in = QuarryModules.present(fitted, tier).stream().anyMatch(f -> f.kind() == k);
        if (!in) return State.FITS;
        return off.contains(k) ? State.OFF : State.ON;
    }

    // ------------------------------------------------------------------ #520 option 3: OP/t on the Modules page

    /**
     * What one module row adds to the draw in OP a tick at the speed it mines now: {@code pct} percent of a block's
     * {@code blockCost}, times {@code count} (a stack), at {@code blocksPerSecond} for each of {@code heads}. Below 0 for
     * Efficiency.
     */
    public static long rowOpt(long blockCost, int pct, int count, double blocksPerSecond, int heads) {
        long per = Math.round(blockCost * (double) pct * Math.max(1, count) / 100.0);
        long abs = QuarryInfo.opPerTick(Math.abs(per), blocksPerSecond, heads);
        return per < 0 ? -abs : abs;
    }

    /** The base draw without modules and the total with them (never below {@link QuarryModules#MIN_PERCENT}), in OP a tick. */
    public static long[] baseAndTotal(long blockCost, int modulePercent, double blocksPerSecond, int heads) {
        return new long[]{QuarryInfo.opPerTick(blockCost, blocksPerSecond, heads),
                QuarryInfo.opPerTick(QuarryModules.withPercent(blockCost, modulePercent), blocksPerSecond, heads)};
    }

    /**
     * #520 option 3: blocks a second each of {@code heads} heads mines, as the quarry works it out (the tier's speed, the
     * Speed and Efficiency modules, the heads sharing it, #572), times a Chrono Crystal's {@code chrono} (1: none).
     */
    public static double headSpeed(QuarryMath.Tuning u, int tier, QuarryModules.Effects e, QuarryModules.Active a, int heads, int extraHeadPercent,
                                   int chrono) {
        return QuarryMath.perHead(QuarryMath.speed(u, tier) * QuarryModules.speedFactor(e, a), heads, extraHeadPercent) * Math.max(1, chrono);
    }

    /** A signed OP/t number for a row: "+1,280", "-640", "0". */
    public static String signed(long v, java.util.function.LongFunction<String> number) {
        return v > 0 ? "+" + number.apply(v) : v < 0 ? "-" + number.apply(-v) : number.apply(0);
    }
}
