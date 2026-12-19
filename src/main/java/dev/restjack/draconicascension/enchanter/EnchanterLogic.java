package dev.restjack.draconicascension.enchanter;

import java.util.List;
import java.util.Locale;

/**
 * Draconic Enchanter maths (#422), plain Java so it can be unit-tested: the level cap of an enchantment on a tier, the
 * OP and XP a step costs, the blocklist, and the level a book merge gives. The block, the screen and the server's checks
 * all use these, so the screen shows what the server will charge.
 * <p>
 * Tier index (#602, the DA scale, MIGRATIONS.md way 2): 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic. The tier is only in
 * the block id, never saved as a number, so old Wyvern / Draconic / Chaotic Enchanters keep their tier.
 * <p>
 * Caps: Drake and Wyvern the enchantment's vanilla max, Draconic +1, Chaotic +2 ({@link Tuning#bonus}). An enchantment on the
 * blocklist, a treasure enchantment while treasure is off, and (by default) a one-level enchantment stay at the
 * vanilla max. Nothing passes 255, the game's own top.
 * <p>
 * Costs (#434): one step to level L costs {@code baseOp x weight x L^2} OP, where weight is the enchantment's anvil
 * cost (registry data: 1 common .. 8 rare). Each level above the vanilla max multiplies that by {@link Tuning#steep}
 * once more (4x, 16x, ...). Each other enchantment already on the item adds {@link Tuning#workPercent} (the anvil's
 * prior-work idea). XP stays as before #434: {@code L x weight} units (steep above the max too) of
 * {@link Tuning#xpPerUnit} points, with the same work cost. A level the Enchanter has learned from a book
 * ({@link EnchanterLibrary}) costs no XP and {@link Tuning#learnedPercent} of the OP. A book merge pays
 * {@link Tuning#mergePercent} of the plain price for the levels the target gains.
 * <p>
 * #602, per tier: {@link Tuning#costPercent} (the OP price in percent; 100 on every tier by default),
 * {@link Tuning#maxEnchantments} (Drake 3: it adds no new enchantment to an item that already has that many; 0 = no
 * limit) and {@link Tuning#learnBooks} (Drake false: it learns no books, so it has no Auto or job list).
 */
public final class EnchanterLogic {
    private EnchanterLogic() {}

    public static final int TIERS = 4, DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3;
    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    /** The game's own top level (ItemEnchantments stores 1..255). */
    public static final int GAME_MAX = 255;

    /**
     * The server config's numbers. {@code bonus}, {@code buffer}, {@code input} per tier; {@code blocked} holds
     * enchantment ids ("minecraft:fortune") or whole mods ("somemod:*"). #602, per tier: {@code costPercent} (the OP
     * price in percent), {@code maxEnchantments} (0 = no limit) and {@code learnBooks}.
     */
    public record Tuning(int[] bonus, long[] buffer, long[] input, long baseOp, long xpPerUnit, int steep, int mergePercent,
                         int workPercent, int learnedPercent, boolean allowTreasure, boolean raiseSingleLevel, List<String> blocked,
                         int[] costPercent, int[] maxEnchantments, boolean[] learnBooks) {
        public static final Tuning DEFAULT = new Tuning(new int[]{0, 0, 1, 2}, new long[]{4_000_000L, 16_000_000L, 128_000_000L, 1_000_000_000L},
                new long[]{16_000L, 64_000L, 512_000L, 4_000_000L}, 4_000_000L, 20L, 4, 50, 25, 150, false, false,
                List.of("minecraft:fortune", "minecraft:looting", "minecraft:luck_of_the_sea", "minecraft:mending", "minecraft:quick_charge"),
                new int[]{100, 100, 100, 100}, new int[]{3, 0, 0, 0}, new boolean[]{false, true, true, true});

        /** Without the #602 keys: every tier at the normal price, no limit, learns books. */
        public Tuning(int[] bonus, long[] buffer, long[] input, long baseOp, long xpPerUnit, int steep, int mergePercent, int workPercent,
                      int learnedPercent, boolean allowTreasure, boolean raiseSingleLevel, List<String> blocked) {
            this(bonus, buffer, input, baseOp, xpPerUnit, steep, mergePercent, workPercent, learnedPercent, allowTreasure, raiseSingleLevel,
                    blocked, filled(bonus.length, 100), filled(bonus.length, 0), allTrue(bonus.length));
        }

        private static int[] filled(int n, int v) {
            int[] a = new int[n];
            java.util.Arrays.fill(a, v);
            return a;
        }

        private static boolean[] allTrue(int n) {
            boolean[] a = new boolean[n];
            java.util.Arrays.fill(a, true);
            return a;
        }
    }

    public static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    public static int tierOf(int t) {
        return clamp(t, DRAKE, CHAOTIC);
    }

    // ------------------------------------------------------------------ #602: per-tier price, limit and learning

    /** A tier's OP price in percent of the normal price (at least 0; 100 when the array is shorter). */
    public static int costPercent(Tuning u, int tier) {
        int t = tierOf(tier);
        int[] a = u.costPercent();
        return a != null && t < a.length ? clamp(a[t], 0, 100_000) : 100;
    }

    /** The most enchantments this tier lets an item have before it refuses a new one; 0 = no limit. */
    public static int maxEnchantments(Tuning u, int tier) {
        int t = tierOf(tier);
        int[] a = u.maxEnchantments();
        return a != null && t < a.length ? Math.max(0, a[t]) : 0;
    }

    /** May this tier learn books (Learn book, a Disenchanter feeding it) and so run Auto and the job list? */
    public static boolean learnsBooks(Tuning u, int tier) {
        int t = tierOf(tier);
        boolean[] a = u.learnBooks();
        return a == null || t >= a.length || a[t];
    }

    /**
     * #602: the lowest tier that learns books (Wyvern by default), for the screen's "Wyvern and up can" line on a tier
     * that can't; -1 when the config lets no tier learn them.
     */
    public static int lowestLearningTier(Tuning u) {
        for (int t = DRAKE; t <= CHAOTIC; t++) if (learnsBooks(u, t)) return t;
        return -1;
    }

    /**
     * #602: may an item that has {@code on} enchantments take one it does not have yet? Raising one already on it is
     * always fine; a tier with a limit refuses a new one once the item has that many.
     */
    public static boolean roomForNew(Tuning u, int tier, int on) {
        int max = maxEnchantments(u, tier);
        return max <= 0 || on < max;
    }

    /** #602: a cost at the tier's price: the OP at {@link #costPercent}, the XP as it is. */
    public static Cost atTier(Tuning u, int tier, Cost c) {
        int p = costPercent(u, tier);
        return p == 100 ? c : new Cost(percentOf(c.op(), p), c.xp());
    }

    // ------------------------------------------------------------------ blocklist and caps

    /** Is this enchantment id on the list (an exact id, or "mod:*" for a whole mod)? Case does not matter. */
    public static boolean blocked(List<String> list, String id) {
        String low = id.toLowerCase(Locale.ROOT);
        int colon = low.indexOf(':');
        String mod = colon < 0 ? "minecraft" : low.substring(0, colon);
        String full = colon < 0 ? "minecraft:" + low : low;
        for (String e : list) {
            String s = e.trim().toLowerCase(Locale.ROOT);
            if (s.isEmpty()) continue;
            if (s.equals(full) || s.equals(mod + ":*") || (s.indexOf(':') < 0 && ("minecraft:" + s).equals(full))) return true;
        }
        return false;
    }

    /**
     * The highest level this tier gives an enchantment whose vanilla max is {@code vanillaMax}. Blocked, treasure (when
     * treasure is off) and one-level enchantments (unless {@code raiseSingleLevel}) stay at the vanilla max.
     */
    public static int cap(Tuning u, int tier, int vanillaMax, boolean blocked, boolean treasure) {
        int max = clamp(vanillaMax, 1, GAME_MAX);
        if (blocked || (treasure && !u.allowTreasure()) || (max <= 1 && !u.raiseSingleLevel())) return max;
        int t = tierOf(tier);
        int bonus = t < u.bonus().length ? u.bonus()[t] : 0;
        return clamp(max + Math.max(0, bonus), 1, GAME_MAX);
    }

    /** May the screen offer this enchantment for picking at all? Curses never; treasure only when the config allows it. */
    public static boolean pickable(Tuning u, boolean treasure, boolean curse) {
        return !curse && (!treasure || u.allowTreasure());
    }

    // ------------------------------------------------------------------ costs

    static long satMul(long a, long b) {
        if (a <= 0 || b <= 0) return 0;
        return a > Long.MAX_VALUE / b ? Long.MAX_VALUE : a * b;
    }

    static long satAdd(long a, long b) {
        long r = a + b;
        return r < 0 ? Long.MAX_VALUE : r;
    }

    /** {@code v} times steep once per level above the vanilla max. */
    static long steep(Tuning u, long v, int level, int vanillaMax) {
        for (int i = Math.max(1, vanillaMax); i < level; i++) v = satMul(v, Math.max(1, u.steep()));
        return v;
    }

    /** #434: OP units of the step to {@code level}: weight x level^2, times steep once per level above the vanilla max. */
    public static long opUnits(Tuning u, int level, int vanillaMax, int weight) {
        long l = Math.max(1, level);
        return steep(u, satMul(satMul(l, l), Math.max(1, weight)), level, vanillaMax);
    }

    /** XP units of the step to {@code level} (as before #434): level x weight, times steep once per level above the vanilla max. */
    public static long units(Tuning u, int level, int vanillaMax, int weight) {
        return steep(u, satMul(Math.max(1, level), Math.max(1, weight)), level, vanillaMax);
    }

    /** XP units of going from {@code from} to {@code to} (each level in between paid once); 0 when it does not go up. */
    public static long unitsBetween(Tuning u, int from, int to, int vanillaMax, int weight) {
        long sum = 0;
        for (int l = Math.max(0, from) + 1; l <= to; l++) sum = satAdd(sum, units(u, l, vanillaMax, weight));
        return sum;
    }

    /** OP and XP points. */
    public record Cost(long op, long xp) {
        public static final Cost NONE = new Cost(0, 0);

        public Cost plus(Cost o) {
            return new Cost(satAdd(op, o.op), satAdd(xp, o.xp));
        }

        /** Both at {@code percent} (rounded up). */
        public Cost percent(int percent) {
            int p = clamp(percent, 0, 100_000);
            return p == 100 ? this : new Cost(percentOf(op, p), percentOf(xp, p));
        }
    }

    /** {@code v x p / 100}, rounded up, with no overflow. */
    static long percentOf(long v, int p) {
        if (v <= 0 || p <= 0) return 0;
        if (v > Long.MAX_VALUE / 100_000) return satMul(v / 100, p);
        return (v * p + 99) / 100;
    }

    /** #434: the work cost in percent when {@code others} other enchantments are on the item: 100 + workPercent each. */
    public static int workPercent(Tuning u, int others) {
        long p = 100L + (long) Math.max(0, u.workPercent()) * Math.max(0, others);
        return (int) Math.min(100_000L, p);
    }

    /**
     * #434: one step to {@code level}. Learned: no XP and learnedPercent of the OP. {@code others}: the other
     * enchantments on the item (work cost, on OP and XP).
     */
    public static Cost stepCost(Tuning u, int level, int vanillaMax, int weight, boolean learned, int others) {
        long op = satMul(opUnits(u, level, vanillaMax, weight), u.baseOp());
        long xp = learned ? 0 : satMul(units(u, level, vanillaMax, weight), u.xpPerUnit());
        if (learned) op = percentOf(op, clamp(u.learnedPercent(), 0, 100_000));
        return new Cost(op, xp).percent(workPercent(u, others));
    }

    /**
     * What raising one enchantment from {@code from} to {@code to} costs at the Enchanter: each level in between once.
     * Levels up to {@code learned} (the Enchanter's learned level, 0 none) are learned steps.
     */
    public static Cost enchantCost(Tuning u, int from, int to, int vanillaMax, int weight, int learned, int others) {
        Cost sum = Cost.NONE;
        for (int l = Math.max(0, from) + 1; l <= to; l++) sum = sum.plus(stepCost(u, l, vanillaMax, weight, l <= learned, others));
        return sum;
    }

    /** {@link #enchantCost(Tuning, int, int, int, int, int, int)} with nothing learned and nothing else on the item. */
    public static Cost enchantCost(Tuning u, int from, int to, int vanillaMax, int weight) {
        return enchantCost(u, from, to, vanillaMax, weight, 0, 0);
    }

    // ------------------------------------------------------------------ book merge

    /**
     * The level a merge gives: the anvil's rule (two equal levels make one more, else the higher one), held to the
     * tier's {@code cap}, and never lower than the target already had.
     */
    public static int mergedLevel(int target, int book, int cap) {
        int a = Math.max(0, target), b = Math.max(0, book);
        int combined = a == b ? a + 1 : Math.max(a, b);
        return Math.max(a, Math.min(cap, combined));
    }

    /** What a merge that lifts one enchantment from {@code from} to {@code to} costs. */
    public static Cost mergeCost(Tuning u, int from, int to, int vanillaMax, int weight) {
        return enchantCost(u, from, to, vanillaMax, weight).percent(u.mergePercent());
    }
}
