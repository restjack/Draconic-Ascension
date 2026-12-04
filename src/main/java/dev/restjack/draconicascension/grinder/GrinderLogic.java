package dev.restjack.draconicascension.grinder;

import java.util.Locale;

/**
 * Mob Grinder maths, with no Minecraft classes so the unit tests can run it.
 * <p>
 * Tiers 0 Wyvern, 1 Draconic, 2 Chaotic (Draconic Evolution's own Grinder is the Drake tier). The kill zone is DE's: a
 * cube of side {@code 2 x size - 1} whose centre is {@code size} blocks in front of the grinder's face, at its height.
 */
public final class GrinderLogic {
    private GrinderLogic() {}

    public static final String[] TIER_NAMES = {"wyvern", "draconic", "chaotic"};
    public static final int WYVERN = 0, DRACONIC = 1, CHAOTIC = 2, TIERS = 3;
    /** Liquid XP: NeoForge's convention, as DE's grinder and the Rift Magnet. */
    public static final int MB_PER_XP = 20;
    /** A kill always costs at least this much health (DE: stops endless hurt loops on armoured mobs). */
    public static final float MIN_HEALTH = 5F;
    /** The grinder runs only with this many kills' worth of a point stored (DE: 50). */
    public static final int RUN_RESERVE = 50;
    /** Ticks to wait after a scan finds nothing to hit. */
    public static final int IDLE_WAIT = 40;

    /** Every number the config sets, per tier (3). */
    public record Tuning(int[] maxSize, int[] looting, int[] interval, int[] perStrike, int[] opPerHealth,
                         long[] buffer, long[] input, int[] xpTank) {
        public static final Tuning DEFAULT = new Tuning(
                new int[]{6, 8, 11},
                new int[]{2, 3, 5},
                new int[]{4, 3, 2},
                new int[]{1, 2, 4},
                new int[]{100, 160, 256},
                new long[]{4_000_000L, 16_000_000L, 64_000_000L},
                new long[]{512_000L, 2_000_000L, 8_000_000L},
                new int[]{50_000, 250_000, 1_500_000});
    }

    public static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    public static int tier(int t) {
        return clamp(t, 0, TIERS - 1);
    }

    // ------------------------------------------------------------------ range

    /** Width of the kill zone (blocks on each side) for a zone size setting. */
    public static int zoneWidth(int size) {
        return 2 * Math.max(1, size) - 1;
    }

    /**
     * The kill zone as block corners {minX, minY, minZ, maxX, maxY, maxZ} (inclusive) for a grinder at (x, y, z) facing
     * (stepX, stepZ). The box encloses those blocks.
     */
    public static int[] zone(int x, int y, int z, int stepX, int stepZ, int size) {
        int s = Math.max(1, size), r = s - 1;
        int cx = x + stepX * s, cz = z + stepZ * s;
        return new int[]{cx - r, y - r, cz - r, cx + r, y + r, cz + r};
    }

    /** The screen's zone button: up one size (wraps to 1 after the largest), or down (wraps to the largest). */
    public static int stepSize(int size, int max, boolean down) {
        int m = Math.max(1, max), s = clamp(size, 1, m);
        if (down) return s <= 1 ? m : s - 1;
        return s >= m ? 1 : s + 1;
    }

    // ------------------------------------------------------------------ speed

    /** Most kills a second: strikes a second times mobs per strike. */
    public static double killsPerSecond(int interval, int perStrike) {
        return 20.0 / Math.max(1, interval) * Math.max(1, perStrike);
    }

    // ------------------------------------------------------------------ looting

    /** Looting used for a kill: the higher of the tier's and the weapon's own (they do not stack). */
    public static int looting(int tierLevel, int weaponLevel) {
        return Math.max(0, Math.max(tierLevel, weaponLevel));
    }

    /** Roman numeral for a Looting level (1..10), else the number. */
    public static String roman(int n) {
        String[] r = {"0", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n >= 0 && n < r.length ? r[n] : String.valueOf(n);
    }

    // ------------------------------------------------------------------ power

    /** OP to kill a mob with this much health. */
    public static long killCost(float health, int opPerHealth) {
        return (long) Math.ceil(Math.max(MIN_HEALTH, health) * (double) Math.max(0, opPerHealth));
    }

    /** OP the grinder must hold before it starts (DE: 50 x the per-point cost). */
    public static long runReserve(int opPerHealth) {
        return (long) RUN_RESERVE * Math.max(0, opPerHealth);
    }

    /**
     * One strike with {@code stored} OP: {cost, kill (1/0)}. If the full kill is affordable it costs that much and
     * kills; otherwise it spends everything stored on a partial hit (as DE). Damage for a partial hit: {@link #partialDamage}.
     */
    public static long[] strike(float health, int opPerHealth, long stored) {
        long full = killCost(health, opPerHealth);
        if (full <= stored) return new long[]{full, 1};
        return new long[]{Math.max(0, stored), 0};
    }

    /** Damage dealt by a partial hit that spent {@code cost} OP (DE gives 10% extra). */
    public static float partialDamage(long cost, int opPerHealth) {
        return opPerHealth <= 0 ? 0F : (float) cost / opPerHealth * 1.1F;
    }

    // ------------------------------------------------------------------ xp

    /** mB of liquid XP for a number of points (capped at int). */
    public static int mb(long points) {
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0, points) * MB_PER_XP);
    }

    /** How many points of an orb fit: whole orbs only (a merged orb can't be split), so 0 if it doesn't fit. */
    public static int orbFits(long points, int stored, int tank) {
        return points <= 0 || points > (long) tank - stored ? 0 : (int) points;
    }

    /**
     * XP carried from Draconic Evolution's Grinder into a tier's tank by the fusion upgrade: {kept, lost}. The tank
     * keeps up to its size; anything above that is lost.
     */
    public static long[] carriedXp(long stored, long tank) {
        long s = Math.max(0, stored), keep = Math.min(s, Math.max(0, tank));
        return new long[]{keep, s - keep};
    }

    /** Comparator level 0..15 for the XP tank fill (1 as soon as there is anything). */
    public static int comparator(long xp, long tank) {
        if (xp <= 0 || tank <= 0) return 0;
        return clamp((int) (1 + xp * 14 / tank), 1, 15);
    }

    /** Most levels the XP request may move at once (H2: the client sends the number). */
    public static final int MAX_REQUEST_LEVELS = 10_000;
    /** Above this level {@link #totalXp} saturates at {@code Long.MAX_VALUE} (the exact value would overflow). */
    public static final long MAX_EXACT_LEVEL = 1_000_000_000L;

    /** The "take / store n levels" count from a packet, clamped to 0..{@link #MAX_REQUEST_LEVELS} (0 = all). */
    public static int clampLevels(int n) {
        return clamp(n, 0, MAX_REQUEST_LEVELS);
    }

    /** XP needed to go from level to level + 1 (vanilla). */
    public static int xpForNext(int level) {
        long l = Math.max(0, level);
        return (int) Math.min(Integer.MAX_VALUE, l >= 30 ? 112 + (l - 30) * 9 : l >= 15 ? 37 + (l - 15) * 5 : 7 + l * 2);
    }

    /** Total XP points to reach a level from 0 (vanilla's closed form; saturates past {@link #MAX_EXACT_LEVEL}). */
    public static long totalXp(long level) {
        if (level <= 0) return 0;
        if (level > MAX_EXACT_LEVEL) return Long.MAX_VALUE;
        if (level <= 16) return level * level + 6 * level;
        if (level <= 31) return (5 * level * level - 81 * level + 720) / 2;
        return (9 * level * level - 325 * level + 4440) / 2;
    }

    /** Level reached with this many points from 0, plus the fraction into the next level. */
    public static double levelOf(long xp) {
        if (xp <= 0) return 0;
        double x = xp;
        double guess = xp < 352 ? -3 + Math.sqrt(9 + x)
                : xp < 1_507 ? (81 + Math.sqrt(40 * x - 7_839)) / 10
                : (325 + Math.sqrt(72 * x - 54_215)) / 18;
        long level = Math.max(0, Math.min(MAX_EXACT_LEVEL, (long) guess));
        while (level > 0 && totalXp(level) > xp) level--;
        while (level < MAX_EXACT_LEVEL && totalXp(level + 1) <= xp) level++;
        long next = xpForNext((int) level);
        return level + (double) Math.min(xp - totalXp(level), next) / next;
    }

    private static long satAdd(long a, long b) {
        long r = a + b;
        return ((a ^ r) & (b ^ r)) < 0 ? Long.MAX_VALUE : r;
    }

    /**
     * Points to give a player at {@code level} with {@code progress} into it, for "take n levels" from a store of
     * {@code stored}: n &lt;= 0 means all of it.
     */
    public static long takeLevels(int level, float progress, int n, long stored) {
        if (n <= 0) return Math.max(0, stored);
        long have = satAdd(totalXp(level), Math.round(progress * xpForNext(level)));
        long want = totalXp((long) level + n) - have;
        return Math.max(0, Math.min(stored, want));
    }

    /**
     * Points to move from a player into the store for "store n levels" (a partial level counts as one; n &lt;= 0 means
     * all of it), limited by the space left.
     */
    public static long storeLevels(int level, float progress, int n, long space) {
        long have = satAdd(totalXp(level), Math.round(progress * xpForNext(level)));
        long target = n <= 0 ? 0 : Math.max(0, (long) level - n + (progress > 0 ? 1 : 0));
        return Math.max(0, Math.min(have - totalXp(target), space));
    }

    // ------------------------------------------------------------------ text

    public static String num(long v) {
        return String.format(Locale.ROOT, "%,d", v);
    }

    /** 1,234 / 12.3k / 4.5M style for tight spaces. */
    public static String shortNum(long v) {
        if (v < 10_000) return num(v);
        if (v < 1_000_000) return String.format(Locale.ROOT, "%.1fk", v / 1_000.0);
        if (v < 1_000_000_000) return String.format(Locale.ROOT, "%.1fM", v / 1_000_000.0);
        return String.format(Locale.ROOT, "%.1fG", v / 1_000_000_000.0);
    }

    /** Kills a second with at most one decimal (5, 13.3, 40). */
    public static String rate(double perSecond) {
        double r = Math.round(perSecond * 10) / 10.0;
        return r == Math.floor(r) ? String.valueOf((long) r) : String.format(Locale.ROOT, "%.1f", r);
    }
}
