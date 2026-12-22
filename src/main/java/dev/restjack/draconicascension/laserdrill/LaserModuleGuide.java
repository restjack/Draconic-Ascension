package dev.restjack.draconicascension.laserdrill;

import java.util.ArrayList;
import java.util.List;

/**
 * #405: what the Laser Drill's module guide (the side panel on Draconic's Shift + C module screen) says about each module
 * kind: its group (the 7 groups of #399), its place in the group, the lang key of its one-line "what it does", and its
 * power cost worked out from the live [laserDrill.moduleCost] numbers (#400). Plain Java (no game classes), so the
 * tests read it directly; the panel itself is {@code client.DrillModuleGuide}.
 * <p>
 * Kinds are Draconic module type names ({@code aoe}, {@code laser_range}, ...). A kind not listed here (another mod's
 * module the drill happens to take) goes in Extras, last, with no line of its own and "Power: none".
 */
public final class LaserModuleGuide {
    private LaserModuleGuide() {}

    public static final String KEY = "screen.draconicascension.module_guide.";

    /** One of #399's groups: its id (lang {@code group.<id>}) and its kinds in the order they show. */
    public record Group(String id, List<String> kinds) {
        public String key() {
            return KEY + "group." + id;
        }
    }

    /** Draconic's energy storage module's type name. */
    public static final String ENERGY = "energy_storage";

    /** #399's 7 groups, in order. Extras is last and takes any kind not named here. */
    public static final List<Group> GROUPS = List.of(
            new Group("size", List.of(LaserModules.AOE)),
            new Group("speed", List.of(LaserModules.SPEED)),
            new Group("energy", List.of(ENERGY, LaserModules.EFFICIENCY, LaserModules.ENERGY_LINK)),
            new Group("range", List.of(LaserModules.RANGE)),
            new Group("fortune", List.of(LaserModules.FORTUNE, LaserModules.SILK, LaserModules.SHEARS)),
            new Group("drops", List.of(LaserModules.MAGNET, LaserModules.RIFT_LINK, LaserModules.ENDER_COLLECTION, LaserModules.TANK_LINK, LaserModules.XP)),
            new Group("extras", List.of(LaserModules.SMELT, LaserModules.FILTER, LaserModules.JUNK_FILTER, LaserModules.LIGHT, LaserModules.FREEZE,
                    LaserModules.FILL, LaserModules.PING, LaserModules.MUFFLER, LaserModules.LIQUID_VOID, LaserModules.RESTORE,
                    LaserModules.SOULBOUND)));

    /** Every kind the guide knows, in guide order. */
    public static List<String> known() {
        List<String> out = new ArrayList<>();
        for (Group g : GROUPS) out.addAll(g.kinds());
        return out;
    }

    /** The group index (0 Size to 6 Extras) of a kind; an unknown kind is in Extras. */
    public static int group(String kind) {
        for (int i = 0; i < GROUPS.size(); i++) if (GROUPS.get(i).kinds().contains(kind)) return i;
        return GROUPS.size() - 1;
    }

    /** Sort key: group, then place in the group; unknown kinds after the known ones of Extras. */
    public static int order(String kind) {
        int g = group(kind), at = GROUPS.get(g).kinds().indexOf(kind);
        return g * 100 + (at < 0 ? 99 : at);
    }

    /** The lang key of a kind's one line on what it does, or null for a kind the guide doesn't know. */
    public static String whatKey(String kind) {
        return known().contains(kind) ? KEY + "what." + kind : null;
    }

    /**
     * The item tooltip line of a DA kind (a Laser module's {@code tooltip.draconicascension.<kind>}, Soulbound's), which
     * a row's tooltip shows in full; null for Draconic's kinds.
     */
    public static String tooltipKey(String kind) {
        if (LaserModules.SOULBOUND.equals(kind)) return "tooltip.draconicascension.soulbound";
        return kind.startsWith("laser_") && LaserDrillMath.switchable(kind) ? "tooltip.draconicascension." + kind : null;
    }

    /** The lang key of a module tier's word (0 Drake to 3 Chaotic). */
    public static String tierKey(int tier) {
        return KEY + "tier." + new String[]{"drake", "wyvern", "draconic", "chaotic"}[Math.max(0, Math.min(3, tier))];
    }

    /**
     * A tier list in few words: one tier ("Draconic"), two ("Wyvern, Draconic") or a run ("Drake to Chaotic"); a gap
     * lists them all. {@code tiers} sorted, 0 Drake to 3 Chaotic.
     *
     * @return lang key and the tier indexes it takes
     */
    public static Line tiers(List<Integer> tiers) {
        if (tiers.isEmpty()) return new Line(KEY + "tiers.none", List.of());
        if (tiers.size() == 1) return new Line(KEY + "tiers.one", List.of(tiers.getFirst()));
        if (tiers.size() == 2) return new Line(KEY + "tiers.two", List.of(tiers.get(0), tiers.get(1)));
        boolean run = tiers.getLast() - tiers.getFirst() == tiers.size() - 1;
        if (run || tiers.size() != 3) return new Line(KEY + "tiers.run", List.of(tiers.getFirst(), tiers.getLast()));
        return new Line(KEY + "tiers.all", List.of(tiers.get(0), tiers.get(1), tiers.get(2)));
    }

    /**
     * #412: the AOE row's limit line, "This drill: up to 9x9": the widest area of the drill whose grid is open (its
     * tier's {@code maxSize}, or the Creative drill's own cap). Null for any other kind.
     */
    public static Line limit(String kind, LaserDrillMath.Tuning u, int tier, boolean creative) {
        if (!LaserModules.AOE.equals(kind)) return null;
        int w = LaserDrillMath.maxWidth(u, tier, creative);
        return new Line(KEY + "limit.aoe", List.of(w, w));
    }

    /** A lang key and its arguments (numbers as text, or tier indexes for {@link #tiers}). */
    public record Line(String key, List<Object> args) {}

    /**
     * The power line for a kind, from the live numbers. {@code tiers}: the kind's module tiers (0 Drake to 3 Chaotic)
     * for the ones priced by tier (Range, Fortune, Efficiency); {@code soulboundOp}: what Soulbound takes each time.
     */
    public static Line cost(String kind, LaserDrillMath.ModuleCosts c, LaserDrillMath.Extras x, long soulboundOp, List<Integer> tiers) {
        return switch (kind) {
            case LaserModules.RANGE -> new Line(KEY + "cost.range", List.of(byTier(c.range(), tiers)));
            case LaserModules.FORTUNE -> new Line(KEY + "cost.fortune", List.of(byTier(c.fortune(), tiers)));
            case LaserModules.EFFICIENCY -> new Line(KEY + "cost.efficiency", List.of(byTier(LaserDrillMath.EFFICIENCY_PERCENTS, tiers)));
            case LaserModules.SPEED -> new Line(KEY + "cost.each", List.of(c.speed()));
            case LaserModules.SILK -> new Line(KEY + "cost.block", List.of(c.silk()));
            case LaserModules.SMELT -> new Line(KEY + "cost.block", List.of(c.smelt()));
            case LaserModules.MAGNET -> new Line(KEY + "cost.block", List.of(c.magnet()));
            case LaserModules.XP -> new Line(KEY + "cost.block", List.of(c.xp()));
            case LaserModules.FILTER -> new Line(KEY + "cost.block", List.of(c.filter()));
            case LaserModules.SHEARS -> new Line(KEY + "cost.block", List.of(c.shears()));
            case LaserModules.RIFT_LINK -> new Line(KEY + "cost.rift_link", List.of(byDrill(c.riftLink()))); // #608 round 2
            case LaserModules.TANK_LINK -> new Line(KEY + "cost.tank_link", List.of(c.tankLink()));
            case LaserModules.FREEZE -> new Line(KEY + "cost.freeze", List.of(c.freeze()));
            case LaserModules.FILL -> new Line(KEY + "cost.fill", List.of(c.fill()));
            case LaserModules.LIGHT -> new Line(KEY + "cost.light", List.of(c.light()));
            case LaserModules.PING -> new Line(KEY + "cost.ping", List.of(x.pingCost()));
            case LaserModules.SOULBOUND -> new Line(KEY + "cost.soulbound", List.of(soulboundOp));
            case LaserModules.MUFFLER -> new Line(KEY + "cost.none", List.of()); // #419: no energy
            case LaserModules.LIQUID_VOID -> new Line(KEY + "cost.liquid_void", List.of(c.liquidVoid()));
            case LaserModules.RESTORE -> new Line(KEY + "cost.restore", List.of(c.restore()));
            default -> new Line(KEY + "cost.none", List.of());
        };
    }

    /** #608 round 2: "20 / 10 / 5 / 0", every drill tier's number, zeros kept (Drake to Chaotic). */
    static String byDrill(int[] values) {
        StringBuilder b = new StringBuilder();
        for (int t = 0; t < LaserDrillMath.TIERS; t++) {
            if (!b.isEmpty()) b.append(" / ");
            b.append(t < values.length ? Math.max(0, values[t]) : 0);
        }
        return b.toString();
    }

    /** "2 / 5 / 10 / 15": the numbers of {@code tiers} (or every tier when none are given), zeros left out. */
    static String byTier(int[] values, List<Integer> tiers) {
        List<Integer> at = tiers.isEmpty() ? List.of(0, 1, 2, 3) : tiers;
        StringBuilder b = new StringBuilder();
        for (int t : at) {
            if (t < 0 || t >= values.length || values[t] <= 0) continue;
            if (!b.isEmpty()) b.append(" / ");
            b.append(values[t]);
        }
        return b.isEmpty() ? "0" : b.toString();
    }

    /**
     * How many of a kind are where: fitted in the drill (and on or off), and in the player's inventory. #401
     * {@code builtIn}: the drill is the Creative one, which has every kind built in.
     */
    public record Status(int fitted, boolean on, int carried, boolean tooLow, boolean builtIn) {
        public Status(int fitted, boolean on, int carried, boolean tooLow) {
            this(fitted, on, carried, tooLow, false);
        }
    }

    /**
     * The status line's lang key: fitted (on / off), carried, both, "needs a better drill" when the drill's tier is
     * below every tier of the kind and none is fitted, or none here. #401: on the Creative drill, "built in" (on / off).
     */
    public static String statusKey(Status s) {
        if (s.builtIn()) return KEY + (s.on() ? "status.built_in" : "status.built_in_off");
        if (s.fitted() > 0) return KEY + (s.carried() > 0 ? (s.on() ? "status.both" : "status.both_off") : (s.on() ? "status.fitted" : "status.fitted_off"));
        if (s.tooLow()) return KEY + "status.too_low";
        return KEY + (s.carried() > 0 ? "status.carried" : "status.none");
    }
}
