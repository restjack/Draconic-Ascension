package dev.restjack.draconicascension.ui;

/**
 * XP maths for the shared XP panel (#125): points and levels (vanilla's table), how much "take / store n levels"
 * moves for a player, the Click / Shift / Ctrl steps, liquid XP and the tank's comparator level. Used by every block
 * with an XP tank (Mob Grinder, Rift Magnet) on the server and in its screen; the drawing part is {@link XpPanel}.
 * <p>
 * Plain Java (no Minecraft classes): the server passes the player's level and progress in, and still checks the
 * request (permission, {@link #clampLevels}).
 */
public final class XpMath {
    private XpMath() {}

    /** Liquid XP: 20 mB a point, the common rate (NeoForge's c:experience fluids, Ender IO, Mekanism, Create ...). */
    public static final int MB_PER_POINT = 20;
    /** Most levels one request may move (the client sends the number). */
    public static final int MAX_REQUEST_LEVELS = 10_000;
    /** Above this level {@link #totalXp} stops at {@code Long.MAX_VALUE} (the exact value would overflow). */
    public static final long MAX_EXACT_LEVEL = 1_000_000_000L;
    /** Levels for Click and Shift-click; Ctrl-click is {@link #ALL}. */
    public static final int CLICK_LEVELS = 1, SHIFT_LEVELS = 10;
    /** "All of it" in a request. */
    public static final int ALL = 0;
    /** Request ops, the same on every block. */
    public static final int TAKE = 0, STORE = 1;

    /** Levels for the held keys: Click 1, Shift 10, Ctrl (with or without Shift) all ({@link #ALL}). */
    public static int levelsFor(boolean shift, boolean ctrl) {
        return ctrl ? ALL : shift ? SHIFT_LEVELS : CLICK_LEVELS;
    }

    /** A request's level count clamped to 0..{@link #MAX_REQUEST_LEVELS} (0 = all). */
    public static int clampLevels(int n) {
        return Math.max(0, Math.min(MAX_REQUEST_LEVELS, n));
    }

    // ------------------------------------------------------------------ points and levels

    /** XP needed to go from level to level + 1 (vanilla). */
    public static int xpForNext(int level) {
        long l = Math.max(0, level);
        return (int) Math.min(Integer.MAX_VALUE, l >= 30 ? 112 + (l - 30) * 9 : l >= 15 ? 37 + (l - 15) * 5 : 7 + l * 2);
    }

    /** Total XP points to reach a level from 0 (vanilla's closed form; stops at Long.MAX_VALUE past {@link #MAX_EXACT_LEVEL}). */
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

    /** Whole levels these points give from 0 (what the panel shows as "Lv"). */
    public static long wholeLevels(long xp) {
        return (long) levelOf(xp);
    }

    /** A player's points: level plus progress into the next one. */
    public static long playerPoints(int level, float progress) {
        return satAdd(totalXp(level), Math.round(clampProgress(progress) * xpForNext(level)));
    }

    // ------------------------------------------------------------------ take / store

    /**
     * Points to give a player at {@code level} with {@code progress} into it, for "take n levels" from a tank holding
     * {@code stored}: n &lt;= 0 means all of it.
     */
    public static long takeLevels(int level, float progress, int n, long stored) {
        if (stored <= 0) return 0;
        if (n <= 0) return stored;
        long want = totalXp((long) level + n) - playerPoints(level, progress);
        return Math.max(0, Math.min(stored, want));
    }

    /**
     * Points to move from a player into the tank for "store n levels" (a part level counts as one; n &lt;= 0 means
     * all of it), limited by the {@code space} left.
     */
    public static long storeLevels(int level, float progress, int n, long space) {
        if (space <= 0) return 0;
        // a part level counts only when it is worth a point (float progress left over after giving points is often 1e-8)
        boolean part = Math.round(clampProgress(progress) * xpForNext(level)) > 0;
        long target = n <= 0 ? 0 : Math.max(0, (long) level - n + (part ? 1 : 0));
        return Math.max(0, Math.min(playerPoints(level, progress) - totalXp(target), space));
    }

    /** A player's XP after a store: the new level and progress. */
    public record After(int level, float progress) {}

    /** Where a player at {@code level} + {@code progress} ends up after giving {@code moved} points. */
    public static After afterStore(int level, float progress, long moved) {
        double left = levelOf(Math.max(0, playerPoints(level, progress) - Math.max(0, moved)));
        int whole = (int) Math.min(Integer.MAX_VALUE, (long) left);
        return new After(whole, (float) (left - whole));
    }

    // ------------------------------------------------------------------ tank

    /** mB of liquid XP for a number of points (stops at Integer.MAX_VALUE). */
    public static int mb(long points) {
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0, Math.min(points, Long.MAX_VALUE / MB_PER_POINT)) * MB_PER_POINT);
    }

    /** Whole points in this much liquid XP (a part point stays in the pipe). */
    public static long pointsIn(long mb) {
        return Math.max(0, mb) / MB_PER_POINT;
    }

    /** Comparator level 0..15 for an XP tank's fill (1 as soon as there is anything). */
    public static int comparator(long xp, long tank) {
        if (xp <= 0 || tank <= 0) return 0;
        return (int) Math.max(1, Math.min(15, 1 + Math.min(xp, tank) * 14 / tank));
    }

    /** The tank bar's fill, 0..1. */
    public static double fill(long xp, long tank) {
        return tank <= 0 ? 0 : Math.max(0, Math.min(1, (double) xp / tank));
    }

    private static float clampProgress(float p) {
        return Float.isNaN(p) ? 0 : Math.max(0, Math.min(1, p));
    }

    private static long satAdd(long a, long b) {
        long r = a + b;
        return ((a ^ r) & (b ^ r)) < 0 ? Long.MAX_VALUE : r;
    }
}
