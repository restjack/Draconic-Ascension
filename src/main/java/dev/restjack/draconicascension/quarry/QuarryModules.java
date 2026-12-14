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
 * Muffler (#419), Filter (part 4 of #375) and Restore (#437).
 * <ul>
 *   <li>Slots: {@link QuarryMath#MODULE_SLOTS} by tier (2 / 4 / 6 / 8). One of each kind. Creative has none: every kind is
 *       built in, each switched on or off on the Modules tab (all off on a new one), free.</li>
 *   <li>Every fitted module can be switched off and stays in its slot ({@link #active}).</li>
 *   <li>Power: each active module adds a percent of the block's cost ({@link Costs}, server config
 *       {@code [crystalQuarry.moduleCost]}); the Setup page's estimate and the Job page's cost a block include it.</li>
 * </ul>
 * Part 4b adds its kinds here: a new {@link Kind} (its Laser Drill or own module type name, how many may stack, the
 * lowest quarry tier), a cost in {@link Costs} and its effect in {@link QuarryTile}; slots, switches, the tab and the
 * upgrade keep work for it unchanged.
 */
public final class QuarryModules {
    private QuarryModules() {}

    /** A module kind the quarry takes, by the module type name of its item (the Laser Drill's names). */
    public enum Kind {
        FORTUNE("laser_fortune", "fortune"), SILK("laser_silk", "silk"), SHEARS("laser_shears", "shears"),
        LIQUID_VOID("laser_liquid_void", "liquid_void"), MUFFLER("laser_muffler", "muffler"), FILTER("laser_filter", "filter"),
        RESTORE("laser_restore", "restore");

        /** The module type name of its items. */
        public final String type;
        /** The lang and save key. */
        public final String key;

        Kind(String type, String key) {
            this.type = type;
            this.key = key;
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
     * Why a module of {@code kind} can't go in now, or null when it can: {@code built_in} (Creative), {@code slots_full},
     * {@code has} (one of each kind), {@code clash} (Fortune with Silk Touch).
     */
    public static String refusal(List<Fit> fitted, Kind kind, int tier) {
        if (builtIn(tier)) return "built_in";
        for (Fit f : fitted) if (f.kind() == kind) return "has";
        for (Fit f : fitted) if (clash(f.kind(), kind)) return "clash";
        if (fitted.size() >= slots(tier)) return "slots_full";
        return null;
    }

    /** Fortune and Silk Touch never work together. */
    public static boolean clash(Kind a, Kind b) {
        return a == Kind.FORTUNE && b == Kind.SILK || a == Kind.SILK && b == Kind.FORTUNE;
    }

    /** How many fitted modules a tier can't hold (they go to the held items when a controller loads). */
    public static int overflow(int fitted, int tier) {
        return Math.max(0, fitted - slots(tier));
    }

    /** The kinds a quarry has: the fitted ones, or every kind on Creative. */
    public static List<Fit> present(List<Fit> fitted, int tier) {
        if (!builtIn(tier)) return fitted;
        List<Fit> all = new ArrayList<>();
        for (Kind k : Kind.values()) all.add(new Fit(k, k == Kind.FORTUNE ? MAX_FORTUNE : 1));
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

    /** What the quarry really uses: what it has, less what is switched off. */
    public static Active active(List<Fit> fitted, Collection<Kind> off, int tier) {
        int fortune = 0;
        Set<Kind> on = EnumSet.noneOf(Kind.class);
        for (Fit f : present(fitted, tier)) {
            if (off.contains(f.kind())) continue;
            on.add(f.kind());
            if (f.kind() == Kind.FORTUNE) fortune = Math.max(fortune, Math.min(MAX_FORTUNE, f.level()));
        }
        if (on.contains(Kind.SILK) && on.contains(Kind.FORTUNE)) { // only from a hand-made save: Silk Touch gives way
            on.remove(Kind.SILK);
        }
        return new Active(fortune, on);
    }

    /** The active modules: Fortune's level (0 none) and the kinds on. */
    public record Active(int fortune, Set<Kind> on) {
        public static final Active NONE = new Active(0, Set.of());

        public boolean has(Kind k) {
            return on.contains(k);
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
    }

    // ------------------------------------------------------------------ power

    /**
     * Server config {@code [crystalQuarry.moduleCost]}: percent of a block's cost (with the distance fee) each active
     * module adds. Fortune by level (index 1 to 3).
     */
    public record Costs(int[] fortune, int silk, int shears, int liquidVoid, int muffler, int filter, int restore) {
        public static final Costs DEFAULT = new Costs(new int[]{0, 10, 20, 30}, 10, 5, 5, 0, 5, 10);
    }

    /** The percent one module adds. */
    public static int percent(Costs c, Kind k, int level) {
        return switch (k) {
            case FORTUNE -> c.fortune()[Math.max(0, Math.min(c.fortune().length - 1, level))];
            case SILK -> c.silk();
            case SHEARS -> c.shears();
            case LIQUID_VOID -> c.liquidVoid();
            case MUFFLER -> c.muffler();
            case FILTER -> c.filter();
            case RESTORE -> c.restore();
        };
    }

    /** The percent all active modules add. */
    public static int percent(Costs c, Active a) {
        int x = 0;
        for (Kind k : a.on()) x += Math.max(0, percent(c, k, k == Kind.FORTUNE ? a.fortune() : 1));
        return x;
    }

    /** A block's cost with {@code percent} more (rounded; 0 stays 0, so Creative stays free). */
    public static long withPercent(long cost, int percent) {
        if (cost <= 0 || percent <= 0) return Math.max(0, cost);
        return Math.round(cost * (100.0 + percent) / 100.0);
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
