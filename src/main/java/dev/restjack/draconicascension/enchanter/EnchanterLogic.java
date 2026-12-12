package dev.restjack.draconicascension.enchanter;

import java.util.List;
import java.util.Locale;

/**
 * Draconic Enchanter maths (#422), plain Java so it can be unit-tested: the level cap of an enchantment on a tier, the
 * OP and XP a step costs, the blocklist, and the level a book merge gives. The block, the screen and the server's checks
 * all use these, so the screen shows what the server will charge.
 * <p>
 * Caps: Wyvern the enchantment's vanilla max, Draconic +1, Chaotic +2 ({@link Tuning#bonus}). An enchantment on the
 * blocklist, a treasure enchantment while treasure is off, and (by default) a one-level enchantment stay at the
 * vanilla max. Nothing passes 255, the game's own top.
 * <p>
 * Costs: every level L an item gains costs {@code L x weight} units, where weight is the enchantment's anvil cost
 * (registry data: 1 common .. 8 rare). Each level above the vanilla max multiplies that by {@link Tuning#steep} once
 * more (4x, 16x, ...). One unit is {@link Tuning#opPerUnit} OP and {@link Tuning#xpPerUnit} XP points. A book merge
 * pays {@link Tuning#mergePercent} of the same price for the levels the target gains.
 */
public final class EnchanterLogic {
    private EnchanterLogic() {}

    public static final int TIERS = 3, WYVERN = 0, DRACONIC = 1, CHAOTIC = 2;
    public static final String[] TIER_NAMES = {"wyvern", "draconic", "chaotic"};
    /** The game's own top level (ItemEnchantments stores 1..255). */
    public static final int GAME_MAX = 255;

    /**
     * The server config's numbers. {@code bonus}, {@code buffer}, {@code input} per tier; {@code blocked} holds
     * enchantment ids ("minecraft:fortune") or whole mods ("somemod:*").
     */
    public record Tuning(int[] bonus, long[] buffer, long[] input, long opPerUnit, long xpPerUnit, int steep, int mergePercent,
                         boolean allowTreasure, boolean raiseSingleLevel, List<String> blocked) {
        public static final Tuning DEFAULT = new Tuning(new int[]{0, 1, 2}, new long[]{16_000_000L, 128_000_000L, 1_000_000_000L},
                new long[]{64_000L, 512_000L, 4_000_000L}, 250_000L, 20L, 4, 50, false, false,
                List.of("minecraft:fortune", "minecraft:looting", "minecraft:luck_of_the_sea", "minecraft:mending", "minecraft:quick_charge"));
    }

    public static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    public static int tierOf(int t) {
        return clamp(t, WYVERN, CHAOTIC);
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
        return clamp(max + Math.max(0, u.bonus()[tierOf(tier)]), 1, GAME_MAX);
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

    /** Cost units of reaching {@code level} (one step): level x weight, times steep once per level above the vanilla max. */
    public static long units(Tuning u, int level, int vanillaMax, int weight) {
        long v = satMul(Math.max(1, level), Math.max(1, weight));
        for (int i = Math.max(1, vanillaMax); i < level; i++) v = satMul(v, Math.max(1, u.steep()));
        return v;
    }

    /** Units of going from {@code from} to {@code to} (each level in between paid once); 0 when it does not go up. */
    public static long unitsBetween(Tuning u, int from, int to, int vanillaMax, int weight) {
        long sum = 0;
        for (int l = Math.max(0, from) + 1; l <= to; l++) sum = satAdd(sum, units(u, l, vanillaMax, weight));
        return sum;
    }

    /** OP and XP points of a number of units, at {@code percent} of the full price (100 = enchanting, mergePercent = merging). */
    public record Cost(long op, long xp) {
        public static final Cost NONE = new Cost(0, 0);

        public Cost plus(Cost o) {
            return new Cost(satAdd(op, o.op), satAdd(xp, o.xp));
        }
    }

    public static Cost price(Tuning u, long units, int percent) {
        if (units <= 0) return Cost.NONE;
        long op = satMul(units, u.opPerUnit()), xp = satMul(units, u.xpPerUnit());
        int p = clamp(percent, 0, 1000);
        if (p != 100) {
            op = percentOf(op, p);
            xp = percentOf(xp, p);
        }
        return new Cost(op, xp);
    }

    /** {@code v x p / 100}, rounded up, with no overflow. */
    static long percentOf(long v, int p) {
        if (v <= 0 || p <= 0) return 0;
        if (v > Long.MAX_VALUE / 1000) return satMul(v / 100, p);
        return (v * p + 99) / 100;
    }

    /** What raising one enchantment from {@code from} to {@code to} costs at the Enchanter. */
    public static Cost enchantCost(Tuning u, int from, int to, int vanillaMax, int weight) {
        return price(u, unitsBetween(u, from, to, vanillaMax, weight), 100);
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
        return price(u, unitsBetween(u, from, to, vanillaMax, weight), u.mergePercent());
    }
}
