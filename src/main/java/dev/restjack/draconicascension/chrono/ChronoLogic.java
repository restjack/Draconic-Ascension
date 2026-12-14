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
     * {@code @mod}).
     */
    public record Tuning(long baseCost, int maxMultiplier, int[] radius, int creativeRadius, long[] buffer, List<String> blocked) {
        public static final Tuning DEFAULT = new Tuning(8L, 16, new int[]{3, 4, 5, 6}, 6,
                new long[]{1_000_000L, 4_000_000L, 16_000_000L, 64_000_000L}, List.of());

        public Tuning withBase(long base) {
            return new Tuning(base, maxMultiplier, radius, creativeRadius, buffer, blocked);
        }

        public Tuning withCap(int cap) {
            return new Tuning(baseCost, cap, radius, creativeRadius, buffer, blocked);
        }

        public Tuning withBlocked(List<String> list) {
            return new Tuning(baseCost, maxMultiplier, radius, creativeRadius, buffer, List.copyOf(list));
        }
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

    /** Comparator: 15 while it speeds something up, else 0. */
    public static int comparator(int state) {
        return state == RUNNING ? 15 : 0;
    }
}
