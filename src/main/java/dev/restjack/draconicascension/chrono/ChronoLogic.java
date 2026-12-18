package dev.restjack.draconicascension.chrono;

import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.StatusLine;
import dev.restjack.draconicascension.ui.StatusState;

import java.util.List;

/**
 * Chrono Crystal rules (#512, idea I43) with no Minecraft types, so {@code ChronoLogicTest} checks them. Tier index 0..3 =
 * Drake, Wyvern, Draconic, Chaotic; the Creative crystal runs on the server's multiplier cap and pays nothing.
 * <p>
 * The owner's power rule: each doubling of speed costs 3x power, linear in the multiplier. Per tick, for each block it
 * speeds up, a crystal pays {@code base x 1.5 x multiplier}: 2x costs 3 base, 4x 6, 8x 12, 16x 24. Short of that it
 * speeds up nothing (never half).
 */
public final class ChronoLogic {
    private ChronoLogic() {}

    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    public static final int TIERS = 4;
    /** The speed per tier: 2x, 4x, 8x, 16x. */
    public static final int[] MULTIPLIER = {2, 4, 8, 16};

    /** What it speeds up (saved int): machines (block entities), growth (random ticks), or both. */
    public static final int MODE_MACHINES = 0, MODE_GROWTH = 1, MODE_BOTH = 2;
    public static final String[] MODE_KEYS = {"machines", "growth", "both"};

    /** States, decided every tick (synced, never saved). */
    public static final int OFF = 0, RUNNING = 1, IDLE = 2, NO_POWER = 3, DISABLED = 4, REDSTONE = 5;
    public static final String[] STATE_KEYS = {"off", "running", "idle", "no_power", "disabled", "redstone"};

    /** Vanilla's random tick: {@code randomTickSpeed} picks per 16 x 16 x 16 section a tick, so each block gets speed / 4096. */
    public static final int SECTION_BLOCKS = 4096;

    /**
     * The server numbers ({@code [chronoCrystal]} in the server config): OP per sped-up block per tick before the
     * multiplier, the multiplier cap, the radius limit and the buffer per tier, and the blocked list (ids, {@code #tags},
     * {@code @mod}). #587: {@code daBlocks} false stops it speeding up any Draconic Ascension block (default true).
     */
    public record Tuning(long baseCost, int maxMultiplier, int[] radius, int creativeRadius, long[] buffer, List<String> blocked, boolean daBlocks) {
        public static final Tuning DEFAULT = new Tuning(8L, 16, new int[]{3, 4, 5, 6}, 6,
                new long[]{1_000_000L, 4_000_000L, 16_000_000L, 64_000_000L}, List.of(), true);

        public Tuning withBase(long base) {
            return new Tuning(base, maxMultiplier, radius, creativeRadius, buffer, blocked, daBlocks);
        }

        public Tuning withCap(int cap) {
            return new Tuning(baseCost, cap, radius, creativeRadius, buffer, blocked, daBlocks);
        }

        public Tuning withBlocked(List<String> list) {
            return new Tuning(baseCost, maxMultiplier, radius, creativeRadius, buffer, List.copyOf(list), daBlocks);
        }

        /** #587: the server switch for Draconic Ascension blocks. */
        public Tuning withDaBlocks(boolean on) {
            return new Tuning(baseCost, maxMultiplier, radius, creativeRadius, buffer, blocked, on);
        }
    }

    /** #587: the block id's mod is Draconic Ascension, and the server stopped crystals speeding those up. */
    public static boolean daStopped(boolean daBlocks, String id) {
        return !daBlocks && id.startsWith("draconicascension:");
    }

    /**
     * #513: the Chrono burst of a Shield Gauntlet with the Chrono Burst Module ({@code [chronoCrystal]} burst numbers):
     * the speed, how long a burst lasts and the wait after it ends, in ticks.
     */
    public record Burst(int multiplier, int ticks, int cooldown) {
        public static final Burst DEFAULT = new Burst(4, 200, 600);
    }

    /** #513: the speed a burst runs at: the configured one, never above the server cap, at least 1. */
    public static int burstMultiplier(Tuning t, Burst b) {
        return Math.max(1, Math.min(b.multiplier(), Math.max(1, t.maxMultiplier())));
    }

    /**
     * #513: the ticks until the next burst may start, at {@code now}, for a gauntlet whose next burst is allowed at
     * {@code readyAt} (0: never used). Never below 0.
     */
    public static long burstWait(long now, long readyAt) {
        return Math.max(0, readyAt - now);
    }

    /**
     * #513: a burst and a crystal both reach a machine: the higher multiplier wins; on a tie the crystal keeps it (it
     * was there first and stays). True when the burst wins.
     */
    public static boolean burstBeats(int burstMult, int crystalMult) {
        return burstMult > crystalMult;
    }

    /** The multiplier a crystal runs at: its tier's, never above the server cap; Creative: the cap itself. */
    public static int multiplier(Tuning t, int tier, boolean creative) {
        int cap = Math.max(1, t.maxMultiplier());
        return creative ? cap : Math.min(MULTIPLIER[Math.clamp(tier, 0, TIERS - 1)], cap);
    }

    /** The largest radius a crystal may be set to (it covers a cube 2r+1 blocks wide, centred on itself). */
    public static int radiusMax(Tuning t, int tier, boolean creative) {
        return Math.max(1, creative ? t.creativeRadius() : t.radius()[Math.clamp(tier, 0, TIERS - 1)]);
    }

    /** The buffer of a tier (Creative: the Chaotic one; it never needs it). */
    public static long buffer(Tuning t, int tier) {
        return Math.max(1, t.buffer()[Math.clamp(tier, 0, TIERS - 1)]);
    }

    /**
     * OP per tick for {@code blocks} sped-up blocks at {@code multiplier}: base x 1.5 x multiplier each (rounded up for
     * an odd multiplier from a low cap). Saturates at {@link Long#MAX_VALUE}.
     */
    public static long cost(long base, int multiplier, long blocks) {
        if (base <= 0 || multiplier <= 0 || blocks <= 0) return 0;
        try {
            long triple = Math.multiplyExact(Math.multiplyExact(Math.multiplyExact(base, 3L), multiplier), blocks);
            return triple / 2 + (triple & 1);
        } catch (ArithmeticException e) {
            return Long.MAX_VALUE;
        }
    }

    /** OP per tick for one block: base x 1.5 x multiplier. */
    public static long costPerBlock(long base, int multiplier) {
        return cost(base, multiplier, 1);
    }

    /** Ticks of power a crystal that ran dry must hold before it starts again (#512 follow-up: no flicker at the edge). */
    public static final int RESTART_TICKS = 20;

    /** What a crystal that ran dry needs stored to start again: {@link #RESTART_TICKS} ticks of {@code cost}. Saturates. */
    public static long restartNeed(long cost) {
        if (cost <= 0) return 0;
        return cost > Long.MAX_VALUE / RESTART_TICKS ? Long.MAX_VALUE : cost * RESTART_TICKS;
    }

    public static boolean machines(int mode) {
        return mode == MODE_MACHINES || mode == MODE_BOTH;
    }

    public static boolean growth(int mode) {
        return mode == MODE_GROWTH || mode == MODE_BOTH;
    }

    public static int mode(int saved) {
        return Math.clamp(saved, MODE_MACHINES, MODE_BOTH);
    }

    /**
     * No stacking: of two powered crystals that both reach a block, the one with the higher multiplier speeds it up; on a tie
     * the one at the lower packed position ({@code BlockPos.asLong}), so the pick never changes between ticks.
     */
    public static boolean beats(int multA, long posA, int multB, long posB) {
        return multA > multB || multA == multB && posA < posB;
    }

    /** Is {@code (dx, dy, dz)} from a crystal inside its cube of radius {@code r}? */
    public static boolean inRange(int r, int dx, int dy, int dz) {
        return Math.abs(dx) <= r && Math.abs(dy) <= r && Math.abs(dz) <= r;
    }

    /**
     * Extra random ticks a tick for {@code targets} growing blocks: vanilla gives each block {@code randomTickSpeed / 4096}
     * a tick, the crystal adds {@code multiplier - 1} times that, so each block grows {@code multiplier} times as fast.
     */
    public static double extraRandomTicks(int targets, int multiplier, int randomTickSpeed) {
        if (targets <= 0 || multiplier <= 1 || randomTickSpeed <= 0) return 0;
        return targets * (double) (multiplier - 1) * randomTickSpeed / SECTION_BLOCKS;
    }

    /**
     * A blocked-list pattern for an id with no tag: the id itself ({@code minecraft:spawner}) or a whole mod
     * ({@code @somemod}). Tags ({@code #mod:tag}) are checked by the block entity, which has the block.
     */
    public static boolean listedById(List<String> patterns, String id) {
        for (String p : patterns) {
            if (p == null || p.isBlank()) continue;
            String s = p.trim();
            if (s.startsWith("@")) {
                if (id.startsWith(s.substring(1) + ":")) return true;
            } else if (!s.startsWith("#") && s.equals(id)) return true;
        }
        return false;
    }

    /** The state for this tick. Checked in this order: the feature switch, the On switch, redstone, targets, power. */
    public static int decide(boolean featureOn, boolean switchOn, boolean redstoneRuns, int targets, boolean creative, long stored, long cost) {
        if (!featureOn) return DISABLED;
        if (!switchOn) return OFF;
        if (!redstoneRuns) return REDSTONE;
        if (targets <= 0) return IDLE;
        if (!creative && stored < cost) return NO_POWER;
        return RUNNING;
    }

    public static String stateKey(int state) {
        return STATE_KEYS[Math.clamp(state, 0, STATE_KEYS.length - 1)];
    }

    /** Lang key start of the status lines. */
    public static final String SUM = "screen.draconicascension.chrono_crystal.state.";

    /**
     * The status line (#101) the screen and Jade show (#138). {@code cost} is the OP a tick the blocks in range would
     * need; {@code rs} the redstone mode (a redstone stop reads as the Control panel says it, #487).
     */
    public static StatusLine status(int state, int rs, int blocks, int multiplier, long cost) {
        return switch (state) {
            case RUNNING -> StatusLine.of(StatusState.WORKING, SUM + "running", blocks, multiplier);
            case IDLE -> StatusLine.of(StatusState.WAITING, SUM + "idle");
            case NO_POWER -> StatusLine.of(StatusState.WAITING, SUM + "no_power", NumberFormat.shortNum(cost));
            case DISABLED -> StatusLine.of(StatusState.STOPPED, SUM + "disabled");
            case REDSTONE -> RedstoneControl.STANDARD.stopLine(rs);
            default -> StatusLine.of(StatusState.STOPPED, SUM + "off");
        };
    }

    // ------------------------------------------------------------------ #559: the box, the list and the speed per row

    /** #559: the list mode (saved int), as the Field Crystal's: every block, only the ticked ones, all but the ticked ones. */
    public static final int LIST_ALL = 0, LIST_ALLOW = 1, LIST_DENY = 2;
    /** #559: a row's speed setting: 0 = the crystal's top speed (the default), 1 = Off, 2 and up = that speed (capped). */
    public static final int SPEED_TOP = 0, SPEED_OFF = 1;

    public static int listMode(int saved) {
        return Math.clamp(saved, LIST_ALL, LIST_DENY);
    }

    /** #559: does a block with this tick get sped up under {@code listMode}? */
    public static boolean allowed(int listMode, boolean ticked) {
        return switch (listMode(listMode)) {
            case LIST_ALLOW -> ticked;
            case LIST_DENY -> !ticked;
            default -> true;
        };
    }

    /**
     * #559: the speed a row runs at for its setting, never above {@code max} (the crystal's multiplier, itself under the
     * server cap). 1 = not sped up.
     */
    public static int speed(int setting, int max) {
        int m = Math.max(1, max);
        if (setting == SPEED_TOP) return m;
        if (setting <= SPEED_OFF) return 1;
        return Math.min(setting, m);
    }

    /** #559: the setting to save for a picked speed: Off, a lower speed, or the top speed (saved as the default). */
    public static int setting(int picked, int max) {
        int m = Math.max(1, max);
        if (picked <= SPEED_OFF) return SPEED_OFF;
        return picked >= m ? SPEED_TOP : picked;
    }

    /** #559: the speeds a row can pick, slowest first: 1 (Off), 2, 4, 8 ... and the top speed itself (a cap of 12: ... 8, 12). */
    public static int[] speedSteps(int max) {
        int m = Math.max(1, max);
        List<Integer> l = new java.util.ArrayList<>();
        l.add(1);
        for (int v = 2; v < m; v *= 2) l.add(v);
        if (m > 1) l.add(m);
        return l.stream().mapToInt(Integer::intValue).toArray();
    }

    /** #559: the next speed setting from {@code setting} ({@code dir} 1 faster, -1 slower), wrapping round. */
    public static int stepSpeed(int setting, int max, int dir) {
        int[] steps = speedSteps(max);
        int now = speed(setting, max), i = 0;
        for (int k = 0; k < steps.length; k++) if (steps[k] == now) i = k;
        int next = steps[Math.floorMod(i + (dir < 0 ? -1 : 1), steps.length)];
        return setting(next, max);
    }

    /** #559: how far the cube may be moved off the crystal on each axis: the tier's radius limit. */
    public static int offsetMax(Tuning t, int tier, boolean creative) {
        return radiusMax(t, tier, creative);
    }

    /** #559: the cube relative to the crystal, {minX, minY, minZ, maxX, maxY, maxZ}, from a radius and an offset per axis. */
    public static int[] box(int[] radius, int[] offset) {
        return new int[]{offset[0] - radius[0], offset[1] - radius[1], offset[2] - radius[2],
                offset[0] + radius[0], offset[1] + radius[1], offset[2] + radius[2]};
    }

    /** #559: is {@code (dx, dy, dz)} from the crystal inside its cube {@code box} (from {@link #box})? */
    public static boolean inBox(int[] box, int dx, int dy, int dz) {
        return dx >= box[0] && dx <= box[3] && dy >= box[1] && dy <= box[4] && dz >= box[2] && dz <= box[5];
    }

    /** #559: do the cubes of two crystals ({@code a} at {@code (ax, ay, az)}, {@code b} at {@code (bx, by, bz)}) meet? */
    public static boolean boxesMeet(int[] a, int ax, int ay, int az, int[] b, int bx, int by, int bz) {
        return ax + a[0] <= bx + b[3] && bx + b[0] <= ax + a[3] && ay + a[1] <= by + b[4] && by + b[1] <= ay + a[4]
                && az + a[2] <= bz + b[5] && bz + b[2] <= az + a[5];
    }

    // ------------------------------------------------------------------ #590: why a block is not sped up

    /**
     * #590: why a block in the cube is not sped up, shown on its greyed list row: none, another Chrono Crystal, unsafe or
     * an exploit (the {@code chrono_blocked} tag), storage or energy that gains nothing ({@code chrono_no_gain}), blocked
     * by the server (its config list), or a random-ticking block that is not a growing plant ({@code chrono_growth}).
     */
    public static final int NOT_NONE = 0, NOT_CRYSTAL = 1, NOT_UNSAFE = 2, NOT_NO_GAIN = 3, NOT_SERVER = 4, NOT_GROWTH = 5;
    /** #590: the lang key end of each reason, after the screen's prefix. */
    public static final String[] NOT_KEYS = {"", "tip.not.crystal", "tip.not.unsafe", "tip.not.no_gain", "tip.not.server", "tip.not.growth"};

    /** #590: the lang key end for a reason ({@link #NOT_KEYS}); an unknown one reads as blocked by the server. */
    public static String notKey(int reason) {
        return reason > NOT_NONE && reason < NOT_KEYS.length ? NOT_KEYS[reason] : NOT_KEYS[NOT_SERVER];
    }

    // ------------------------------------------------------------------ #587: the blocks' own draw

    /**
     * #587: a sped-up block's normal draw, OP a tick, from what it {@code measured} now at {@code speed}: its ticks all run
     * {@code speed} times, so its unsped rate is the measured one shared out. -1 (not known) stays -1.
     */
    public static long normalDraw(long measured, int speed) {
        if (measured < 0) return -1;
        return speed <= 1 ? measured : Math.round(measured / (double) speed);
    }

    /** #587: what a block draws on top of its normal rate because it is sped up (0 when not known or not sped up). */
    public static long extraDraw(long measured, int speed) {
        if (measured <= 0 || speed <= 1) return 0;
        return Math.max(0, measured - normalDraw(measured, speed));
    }

    /** Comparator: 15 while it speeds something up, else 0. */
    public static int comparator(int state) {
        return state == RUNNING ? 15 : 0;
    }
}
