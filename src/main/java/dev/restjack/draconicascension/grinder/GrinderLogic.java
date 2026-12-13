package dev.restjack.draconicascension.grinder;

import dev.restjack.draconicascension.ui.BoxPicker;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.StatusState;


/**
 * Mob Grinder maths, with no Minecraft classes so the unit tests can run it.
 * <p>
 * Tiers 0 Wyvern, 1 Draconic, 2 Chaotic (Draconic Evolution's own Grinder is the Drake tier). The kill zone is DE's: a
 * cube of side {@code 2 x size - 1} whose centre is {@code size} blocks in front of the grinder's face, at its height.
 */
public final class GrinderLogic {
    private GrinderLogic() {}

    /**
     * Status codes (#156): the tile's synced status, the screen and Jade read them. The tile, screen, Jade and tests all
     * use these, so they cannot drift.
     */
    public static final int ST_IDLE = 0, ST_RUNNING = 1, ST_NO_POWER = 2, ST_OFF = 3, ST_DISABLED = 4;
    /** Each status code's word, by code: {@code screen.draconicascension.mob_grinder.state.<word>}; #497: "off" has no lang key, {@link #lineKey} says the Control's words. */
    private static final String[] STATE_KEYS = {"idle", "running", "no_power", "off", "disabled"};

    /** The lang word of a status code ({@link #ST_IDLE} ...); an unknown code reads as idle. */
    public static String stateKey(int status) {
        return status >= 0 && status < STATE_KEYS.length ? STATE_KEYS[status] : STATE_KEYS[ST_IDLE];
    }

    /**
     * #497: the full lang key of the status line. Stopped by the Control ({@link #ST_OFF}) it says what the Control panel
     * says ("Waiting for redstone (needs a signal)"), from the saved redstone code {@code rs}, as the Soul Spawner does (#494).
     */
    public static String lineKey(int status, int rs) {
        return status == ST_OFF ? RedstoneControl.STANDARD.stopKey(rs) : "screen.draconicascension.mob_grinder.state." + stateKey(status);
    }

    /** #497: the colour of {@link #lineKey}. */
    public static StatusState lineState(int status, int rs) {
        return status == ST_OFF ? RedstoneControl.STANDARD.stopState(rs) : statusState(status);
    }

    /**
     * The status box state (#101) of a grinder status code ({@link #ST_IDLE} ...): running = working, idle (nothing to
     * kill) = waiting, the rest (no power, off by redstone, off in the config) = stopped.
     */
    public static StatusState statusState(int status) {
        return switch (status) {
            case ST_RUNNING -> StatusState.WORKING;
            case ST_IDLE -> StatusState.WAITING;
            default -> StatusState.STOPPED;
        };
    }

    public static final String[] TIER_NAMES = {"wyvern", "draconic", "chaotic"};
    public static final int WYVERN = 0, DRACONIC = 1, CHAOTIC = 2, TIERS = 3;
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
     * The zone as a shared box (#126 on #109's {@code BoxPicker}): radius per axis, offset per axis, anchored in front of
     * the face. An old zone size s is radius s - 1 on every axis at offset 0, which is the very same cube as DE's old
     * zone (the front anchor puts the centre radius + 1 = s blocks out; GrinderLogicTest keeps that cube to check it).
     */
    public static int[] radiusFromSize(int size) {
        int r = Math.max(1, size) - 1;
        return new int[]{r, r, r};
    }

    /**
     * The zone box of a new grinder (#160): the tier's largest radius ({@link #radiusFromSize}), no offset, in front of
     * {@code face}. Relative to the grinder, inclusive: {minX, minY, minZ, maxX, maxY, maxZ} (as MobGrinderTile.box).
     */
    public static int[] newBox(int maxSize, BoxPicker.Face face) {
        return BoxPicker.box(radiusFromSize(maxSize), new int[3], BoxPicker.Anchor.FRONT, face);
    }

    /** The tier's box limits: radius up to largest size - 1 on each axis, offset up to the same either way. */
    public static BoxPicker.Limits limits(int maxSize) {
        int r = Math.max(1, maxSize) - 1;
        return BoxPicker.Limits.perAxis(r, r);
    }

    // ------------------------------------------------------------------ drop sides (#126 on #87's sides picker)

    /** Every side on: drops go into touching inventories on all six sides (new grinders and old saves). */
    public static final int ALL_SIDES = 0b111111;

    /** Is world side {@code side} (0 down .. 5 east) on in the mask? */
    public static boolean sideOn(int mask, int side) {
        return side >= 0 && side < 6 && (mask & (1 << side)) != 0;
    }

    /** The mask with one side flipped (a bad side changes nothing). */
    public static int toggleSide(int mask, int side) {
        return side >= 0 && side < 6 ? (mask ^ (1 << side)) & ALL_SIDES : mask & ALL_SIDES;
    }

    // ------------------------------------------------------------------ power from a Rift channel

    /** OP to ask a Rift channel for: the free room, at most ten ticks of the tier's input rate. */
    public static long channelWant(long room, long inputPerTick) {
        return Math.max(0, Math.min(room, Math.max(0, inputPerTick) * 10));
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

    // ------------------------------------------------------------------ xp (points, levels, take / store, liquid: ui.XpMath, #125)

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

    // ------------------------------------------------------------------ text

    /** Kills a second with at most one decimal (5, 13.3, 40). */
    public static String rate(double perSecond) {
        return dev.restjack.draconicascension.ui.NumberFormat.decimal(perSecond);
    }
}
