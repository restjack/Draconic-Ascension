package dev.restjack.draconicascension.quarry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Crystal Quarry modules (#511 part 4a), the plain rules (no game needed). The quarry takes the Laser Drill's own module
 * items (#375), so one item works in both: Fortune (I to III) or Silk Touch (never both), Shears (#416), Liquid Void (#417),
 * Muffler (#419), Filter (part 4 of #375) and Restore (#437; since the #511 follow-up the restore pass after the job,
 * {@link QuarryRestore}, paid per block put back, not per block mined).
 * <ul>
 *   <li>Slots: {@link QuarryMath#MODULE_SLOTS} by tier (2 / 4 / 6 / 8). One of each kind. Creative has none: every kind is
 *       built in, each switched on or off on the Modules tab (all off on a new one), free.</li>
 *   <li>Every fitted module can be switched off and stays in its slot ({@link #active}).</li>
 *   <li>Power: each active module adds a percent of the block's cost ({@link Costs}, server config
 *       {@code [crystalQuarry.moduleCost]}); the Setup page's estimate and the Job page's cost a block include it.</li>
 * </ul>
 * Part 4b: the quarry's own module items ({@link QuarryModuleItem}), each with a lowest tier and, for Speed, Efficiency
 * and Extra Head, a stack limit that grows with the tier ({@link Kind#stackLimit}):
 * <ul>
 *   <li>Speed (all, 1 / 2 / 3 / 4): +{@code speedPercent} blocks a second each, +50% power a block each (the owner's rule, as Overclock).</li>
 *   <li>Efficiency (all, 1 / 2 / 3 / 4): -20% power a block each, {@code efficiencySlowPercent} slower each.</li>
 *   <li>Ore Scanner (Wyvern+): looks through a piece before mining it, skips a piece with no ores, and counts its ores
 *       for the Job page's map.</li>
 *   <li>Extra Head (Draconic+, 1 / 2): one more head each, mining its own piece in its own loaded chunk, with its own
 *       distance fee; Draconic up to 2 heads, Chaotic 3.</li>
 *   <li>Auto-Smelt (Wyvern+): an ore's drops come out smelted (the furnace recipes).</li>
 *   <li>Safe Edges (all): blocks on the area's edge that hold back water, lava, sand or gravel stay as a wall.</li>
 *   <li>Clean Cut (all): stone (cobblestone or stone from what it mined or the storage) goes back under sand or gravel.</li>
 *   <li>Mob Guard (all): torches on a finished piece's floor, unless a friendly Ward Crystal over it keeps mobs away.</li>
 *   <li>Lava to Power (Draconic+): lava sources are pumped for {@code lavaOP} OP each.</li>
 *   <li>Rift Output (Draconic+): drops go to the Rift Vault channel the module was linked to.</li>
 *   <li>Overclock (Chaotic only): 2x speed for 3x power a tick (+50% a block), only with the server's {@code allowOverclock} (off).</li>
 * </ul>
 */
public final class QuarryModules {
    private QuarryModules() {}

    /**
     * A module kind the quarry takes, by the module type name of its item: the Laser Drill's names for the reused ones
     * (part 4a), {@code quarry_<key>} for the quarry's own items ({@link QuarryModuleItem}, part 4b).
     */
    public enum Kind {
        FORTUNE("laser_fortune", "fortune"), SILK("laser_silk", "silk"), SHEARS("laser_shears", "shears"),
        LIQUID_VOID("laser_liquid_void", "liquid_void"), MUFFLER("laser_muffler", "muffler"), FILTER("laser_filter", "filter"),
        RESTORE("laser_restore", "restore"),
        // part 4b: the quarry's own modules
        SPEED("speed", QuarryMath.DRAKE, new int[]{1, 2, 3, 4, 4}), EFFICIENCY("efficiency", QuarryMath.DRAKE, new int[]{1, 2, 3, 4, 4}),
        ORE_SCANNER("ore_scanner", QuarryMath.WYVERN, null), EXTRA_HEAD("extra_head", QuarryMath.DRACONIC, new int[]{0, 0, 1, 2, 2}),
        AUTO_SMELT("auto_smelt", QuarryMath.WYVERN, null), SAFE_EDGES("safe_edges", QuarryMath.DRAKE, null),
        CLEAN_CUT("clean_cut", QuarryMath.DRAKE, null), MOB_GUARD("mob_guard", QuarryMath.DRAKE, null),
        LAVA_POWER("lava_power", QuarryMath.DRACONIC, null), RIFT_OUTPUT("rift_output", QuarryMath.DRACONIC, null),
        OVERCLOCK("overclock", QuarryMath.CHAOTIC, null);

        /** The module type name of its items. */
        public final String type;
        /** The lang and save key. */
        public final String key;
        /** The lowest quarry tier it fits (Creative has every kind built in). */
        public final int minTier;
        /**
         * How many may go in, by tier (Drake to Creative; Creative's is its built-in count); null: one. Speed and
         * Efficiency 1 / 2 / 3 / 4; Extra Head 0 / 0 / 1 / 2: every quarry has one built-in head, so Draconic reaches 2
         * heads and Chaotic 3 ({@link QuarryMath#HEADS}).
         */
        private final int @org.jetbrains.annotations.Nullable [] stacks;

        Kind(String type, String key) {
            this.type = type;
            this.key = key;
            this.minTier = QuarryMath.DRAKE;
            this.stacks = null;
        }

        /** A quarry-only kind (part 4b): its item is {@code quarry_module_<key>}. */
        Kind(String key, int minTier, int @org.jetbrains.annotations.Nullable [] stacks) {
            this.type = "quarry_" + key;
            this.key = key;
            this.minTier = minTier;
            this.stacks = stacks;
        }

        /** A quarry-only kind (its own item), not one of the Laser Drill's. */
        public boolean own() {
            return type.startsWith("quarry_");
        }

        /** How many of it a tier takes (0: none, below its tier). */
        public int stackLimit(int tier) {
            int t = QuarryMath.t(tier);
            if (t < minTier) return 0;
            return stacks == null ? 1 : stacks[t];
        }

        public boolean stacks() {
            return stacks != null;
        }

        /** The kind of a module type name, or null when the quarry doesn't take it. */
        public static Kind ofType(String type) {
            for (Kind k : values()) if (k.type.equals(type)) return k;
            return null;
        }

        public static Kind ofKey(String key) {
            for (Kind k : values()) if (k.key.equals(key)) return k;
            return null;
        }
    }

    /** The highest Fortune level (the Chaotic module; the Creative quarry's built-in one). */
    public static final int MAX_FORTUNE = 3;

    /** One fitted module: its kind and level (Fortune's level; 1 for the rest). */
    public record Fit(Kind kind, int level) {}

    /** Slots of a tier (Creative 0: built in). */
    public static int slots(int tier) {
        return QuarryMath.MODULE_SLOTS[Math.max(0, Math.min(QuarryMath.TIERS - 1, tier))];
    }

    public static boolean builtIn(int tier) {
        return QuarryMath.creative(tier);
    }

    /** What a new Creative quarry has switched off: everything. */
    public static Set<Kind> creativeDefaultOff() {
        return EnumSet.allOf(Kind.class);
    }

    /**
     * Why a module of {@code kind} can't go in now, or null when it can: {@code built_in} (Creative), {@code tier} (below
     * the kind's lowest tier), {@code overclock_off} (Overclock while the server doesn't allow it), {@code has} (one of
     * each kind), {@code stack_full} (Speed, Efficiency, Extra Head: the tier's stack limit), {@code clash} (Fortune with
     * Silk Touch), {@code slots_full}.
     */
    public static String refusal(List<Fit> fitted, Kind kind, int tier, boolean overclockAllowed) {
        if (builtIn(tier)) return "built_in";
        if (kind.stackLimit(tier) <= 0) return "tier";
        if (kind == Kind.OVERCLOCK && !overclockAllowed) return "overclock_off";
        int n = count(fitted, kind);
        if (n > 0 && !kind.stacks()) return "has";
        if (n >= kind.stackLimit(tier)) return "stack_full";
        for (Fit f : fitted) if (clash(f.kind(), kind)) return "clash";
        if (fitted.size() >= slots(tier)) return "slots_full";
        return null;
    }

    /** {@link #refusal(List, Kind, int, boolean)} with Overclock allowed (the plain rules). */
    public static String refusal(List<Fit> fitted, Kind kind, int tier) {
        return refusal(fitted, kind, tier, true);
    }

    /** How many of {@code kind} are fitted. */
    public static int count(List<Fit> fitted, Kind kind) {
        int n = 0;
        for (Fit f : fitted) if (f.kind() == kind) n++;
        return n;
    }

    /**
     * Part 4b: which of a loaded controller's modules it keeps (true) in slot order: those its tier takes (slots, the
     * kind's lowest tier, stack limits); the rest go to the held items, never lost. Overclock is kept while the server
     * doesn't allow it (it only does nothing then).
     */
    public static boolean[] keep(List<Fit> fits, int tier) {
        boolean[] keep = new boolean[fits.size()];
        List<Fit> kept = new ArrayList<>();
        for (int i = 0; i < fits.size(); i++) {
            keep[i] = refusal(kept, fits.get(i).kind(), tier, true) == null;
            if (keep[i]) kept.add(fits.get(i));
        }
        return keep;
    }

    /** Fortune and Silk Touch never work together. */
    public static boolean clash(Kind a, Kind b) {
        return a == Kind.FORTUNE && b == Kind.SILK || a == Kind.SILK && b == Kind.FORTUNE;
    }

    /** How many fitted modules a tier can't hold (they go to the held items when a controller loads). */
    public static int overflow(int fitted, int tier) {
        return Math.max(0, fitted - slots(tier));
    }

    /**
     * The kinds a quarry has: the fitted ones, or every kind on Creative (Fortune III; Speed, Efficiency and Extra Head
     * as a full stack, its count in the level).
     */
    public static List<Fit> present(List<Fit> fitted, int tier) {
        if (!builtIn(tier)) return fitted;
        List<Fit> all = new ArrayList<>();
        for (Kind k : Kind.values()) all.add(new Fit(k, k == Kind.FORTUNE ? MAX_FORTUNE : k.stacks() ? k.stackLimit(tier) : 1));
        return all;
    }

    /**
     * The switched-off set after switching {@code kind}. On Creative (both Fortune and Silk Touch present) switching one
     * on switches the other off.
     */
    public static Set<Kind> switched(Collection<Kind> off, Kind kind, boolean on, boolean bothPresent) {
        Set<Kind> next = off.isEmpty() ? EnumSet.noneOf(Kind.class) : EnumSet.copyOf(off);
        if (on) {
            next.remove(kind);
            if (bothPresent && kind == Kind.FORTUNE) next.add(Kind.SILK);
            if (bothPresent && kind == Kind.SILK) next.add(Kind.FORTUNE);
        } else next.add(kind);
        return next;
    }

    /**
     * What the quarry really uses: what it has, less what is switched off. Overclock only while the server allows it.
     * Stacking kinds count each fitted item (Creative: the level of its built-in one).
     */
    public static Active active(List<Fit> fitted, Collection<Kind> off, int tier, boolean overclockAllowed) {
        int fortune = 0;
        Set<Kind> on = EnumSet.noneOf(Kind.class);
        int[] count = new int[Kind.values().length];
        boolean creative = builtIn(tier);
        for (Fit f : present(fitted, tier)) {
            if (off.contains(f.kind())) continue;
            if (f.kind() == Kind.OVERCLOCK && !overclockAllowed) continue;
            on.add(f.kind());
            count[f.kind().ordinal()] += f.kind().stacks() && creative ? f.level() : 1;
            if (f.kind() == Kind.FORTUNE) fortune = Math.max(fortune, Math.min(MAX_FORTUNE, f.level()));
        }
        if (on.contains(Kind.SILK) && on.contains(Kind.FORTUNE)) { // only from a hand-made save: Silk Touch gives way
            on.remove(Kind.SILK);
            count[Kind.SILK.ordinal()] = 0;
        }
        for (Kind k : Kind.values()) count[k.ordinal()] = Math.min(count[k.ordinal()], Math.max(1, k.stackLimit(QuarryMath.CREATIVE)));
        return new Active(fortune, on, count);
    }

    /** {@link #active(List, Collection, int, boolean)} with Overclock allowed. */
    public static Active active(List<Fit> fitted, Collection<Kind> off, int tier) {
        return active(fitted, off, tier, true);
    }

    /** The active modules: Fortune's level (0 none), the kinds on and how many of each (by kind ordinal). */
    public record Active(int fortune, Set<Kind> on, int[] counts) {
        public static final Active NONE = new Active(0, Set.of(), new int[Kind.values().length]);

        public Active(int fortune, Set<Kind> on) {
            this(fortune, on, countsOf(on));
        }

        private static int[] countsOf(Set<Kind> on) {
            int[] c = new int[Kind.values().length];
            for (Kind k : on) c[k.ordinal()] = 1;
            return c;
        }

        public boolean has(Kind k) {
            return on.contains(k);
        }

        /** How many of a kind are on (0 to its stack limit). */
        public int count(Kind k) {
            return on.contains(k) ? counts[k.ordinal()] : 0;
        }

        public boolean silk() {
            return has(Kind.SILK);
        }

        public boolean shears() {
            return has(Kind.SHEARS);
        }

        public boolean liquidVoid() {
            return has(Kind.LIQUID_VOID);
        }

        public boolean muffler() {
            return has(Kind.MUFFLER);
        }

        public boolean filter() {
            return has(Kind.FILTER);
        }

        public boolean restore() {
            return has(Kind.RESTORE);
        }

        /** Mining heads at work: the built-in one and each Extra Head. */
        public int heads() {
            return 1 + count(Kind.EXTRA_HEAD);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Active a && a.fortune == fortune && a.on.equals(on) && java.util.Arrays.equals(a.counts, counts);
        }

        @Override
        public int hashCode() {
            return 31 * (31 * fortune + on.hashCode()) + java.util.Arrays.hashCode(counts);
        }
    }

    // ------------------------------------------------------------------ power

    /**
     * Server config {@code [crystalQuarry.moduleCost]}: percent of a block's cost (with the distance fee) each active
     * module adds. Fortune by level (index 1 to 3). Part 4b: each Speed and each Efficiency counts (Efficiency takes off,
     * so it is below 0), each Extra Head's own blocks pay their own distance fee besides; Overclock 50 is
     * 1.5x a block, so its 2x speed costs 3x the power a tick (the owner's rule: each 2x speed costs 3x the power), and
     * Speed 50 follows the same rule (+50% a block each, #511 follow-up).
     */
    public record Costs(int[] fortune, int silk, int shears, int liquidVoid, int muffler, int filter, int restore, int speed, int efficiency,
                        int oreScanner, int extraHead, int autoSmelt, int safeEdges, int cleanCut, int mobGuard, int lavaPower, int riftOutput,
                        int overclock, int restoreOriginal) {
        public static final Costs DEFAULT = new Costs(new int[]{0, 10, 20, 30}, 10, 5, 5, 0, 5, 10,
                50, -20, 5, 10, 15, 5, 5, 5, 0, 10, 50, dev.restjack.draconicascension.laserdrill.LaserRestore.ORIGINAL_PERCENT);

        /** Part 4b's numbers; #517's Original restore at its default. */
        public Costs(int[] fortune, int silk, int shears, int liquidVoid, int muffler, int filter, int restore, int speed, int efficiency,
                     int oreScanner, int extraHead, int autoSmelt, int safeEdges, int cleanCut, int mobGuard, int lavaPower, int riftOutput,
                     int overclock) {
            this(fortune, silk, shears, liquidVoid, muffler, filter, restore, speed, efficiency, oreScanner, extraHead, autoSmelt, safeEdges, cleanCut,
                    mobGuard, lavaPower, riftOutput, overclock, dev.restjack.draconicascension.laserdrill.LaserRestore.ORIGINAL_PERCENT);
        }

        /** #517: these numbers with the Original restore's percent (GameTests). */
        public Costs withRestoreOriginal(int pct) {
            return new Costs(fortune, silk, shears, liquidVoid, muffler, filter, restore, speed, efficiency, oreScanner, extraHead, autoSmelt, safeEdges,
                    cleanCut, mobGuard, lavaPower, riftOutput, overclock, pct);
        }

        /** Part 4a's numbers, the new kinds at their defaults. */
        public Costs(int[] fortune, int silk, int shears, int liquidVoid, int muffler, int filter, int restore) {
            this(fortune, silk, shears, liquidVoid, muffler, filter, restore, DEFAULT.speed, DEFAULT.efficiency, DEFAULT.oreScanner, DEFAULT.extraHead,
                    DEFAULT.autoSmelt, DEFAULT.safeEdges, DEFAULT.cleanCut, DEFAULT.mobGuard, DEFAULT.lavaPower, DEFAULT.riftOutput, DEFAULT.overclock);
        }
    }

    /** The lowest a block's cost goes with Efficiency: 10% of it. */
    public static final int MIN_PERCENT = -90;

    /** The percent one module adds (for a stacking kind: one of them). */
    public static int percent(Costs c, Kind k, int level) {
        return switch (k) {
            case FORTUNE -> c.fortune()[Math.max(0, Math.min(c.fortune().length - 1, level))];
            case SILK -> c.silk();
            case SHEARS -> c.shears();
            case LIQUID_VOID -> c.liquidVoid();
            case MUFFLER -> c.muffler();
            case FILTER -> c.filter();
            case RESTORE -> c.restore();
            case SPEED -> c.speed();
            case EFFICIENCY -> c.efficiency();
            case ORE_SCANNER -> c.oreScanner();
            case EXTRA_HEAD -> c.extraHead();
            case AUTO_SMELT -> c.autoSmelt();
            case SAFE_EDGES -> c.safeEdges();
            case CLEAN_CUT -> c.cleanCut();
            case MOB_GUARD -> c.mobGuard();
            case LAVA_POWER -> c.lavaPower();
            case RIFT_OUTPUT -> c.riftOutput();
            case OVERCLOCK -> c.overclock();
        };
    }

    /**
     * The percent all active modules add to a mined block (each of a stack counts), never below {@link #MIN_PERCENT}.
     * Restore is left out: it is paid for each block it puts back ({@link QuarryRestore#blockCost}).
     */
    public static int percent(Costs c, Active a) {
        int x = 0;
        for (Kind k : a.on()) {
            if (k == Kind.RESTORE) continue;
            int one = percent(c, k, k == Kind.FORTUNE ? a.fortune() : 1);
            if (k != Kind.EFFICIENCY) one = Math.max(0, one);
            else one = Math.min(0, one);
            x += one * Math.max(1, a.count(k));
        }
        return Math.max(MIN_PERCENT, x);
    }

    /** A block's cost with {@code percent} more (rounded; below 0 is less; 0 stays 0, so Creative stays free). */
    public static long withPercent(long cost, int percent) {
        if (cost <= 0 || percent == 0) return Math.max(0, cost);
        return Math.max(0, Math.round(cost * (100.0 + Math.max(MIN_PERCENT, percent)) / 100.0));
    }

    // ------------------------------------------------------------------ part 4b: effects

    /**
     * Server config {@code [crystalQuarry.moduleEffect]}: each Speed adds {@code speedPercent} of the tier's speed; each
     * Efficiency takes {@code efficiencySlowPercent} off it (one after another); Overclock (only with
     * {@code allowOverclock}) doubles it; Lava to Power gives {@code lavaOP} OP for each lava source it pumps. #516 (no
     * module, {@code [crystalQuarry] liquidSolidifyPercent}): each liquid block made solid before mining costs
     * {@code solidifyPercent} of a block.
     */
    public record Effects(int speedPercent, int efficiencySlowPercent, boolean allowOverclock, long lavaOP, int solidifyPercent) {
        public static final Effects DEFAULT = new Effects(50, 25, false, 20_000L, QuarryMath.SOLIDIFY_PERCENT);

        /** Part 4b's numbers, the #516 cost at its default. */
        public Effects(int speedPercent, int efficiencySlowPercent, boolean allowOverclock, long lavaOP) {
            this(speedPercent, efficiencySlowPercent, allowOverclock, lavaOP, QuarryMath.SOLIDIFY_PERCENT);
        }

        public Effects withOverclock(boolean on) {
            return new Effects(speedPercent, efficiencySlowPercent, on, lavaOP, solidifyPercent);
        }

        /** #516: the same numbers with another cost for making a liquid solid (GameTests). */
        public Effects withSolidify(int percent) {
            return new Effects(speedPercent, efficiencySlowPercent, allowOverclock, lavaOP, percent);
        }
    }

    /** Overclock: this many times the speed. */
    public static final double OVERCLOCK_SPEED = 2.0;

    /** How many times the tier's speed the active modules give a head (1 with none). */
    public static double speedFactor(Effects e, Active a) {
        double f = 1 + Math.max(0, e.speedPercent()) / 100.0 * a.count(Kind.SPEED);
        f *= Math.pow(1 - Math.max(0, Math.min(90, e.efficiencySlowPercent())) / 100.0, a.count(Kind.EFFICIENCY));
        if (a.has(Kind.OVERCLOCK)) f *= OVERCLOCK_SPEED;
        return f;
    }

    // ------------------------------------------------------------------ saving

    /** Off kinds to their keys, in kind order. */
    public static List<String> keys(Collection<Kind> kinds) {
        Set<String> out = new LinkedHashSet<>();
        for (Kind k : Kind.values()) if (kinds.contains(k)) out.add(k.key);
        return List.copyOf(out);
    }

    /** Keys back to kinds (unknown keys are left out). */
    public static Set<Kind> kinds(Collection<String> keys) {
        Set<Kind> out = EnumSet.noneOf(Kind.class);
        for (String s : keys) {
            Kind k = Kind.ofKey(s);
            if (k != null) out.add(k);
        }
        return out;
    }
}
