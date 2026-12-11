package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.ui.StatusLine;
import dev.restjack.draconicascension.ui.StatusState;

/**
 * Crystal Weave numbers and rules (#80, part 1), plain Java so they can be unit-tested: what each tier allows (colours,
 * wireless cards, Weave links, range), the fixed colour order, and the link / remote range checks.
 */
public final class WeaveLogic {
    private WeaveLogic() {}

    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3;
    public static final int COLOURS = 16;

    /**
     * Dye ids (DyeColor ordinal) in channel order: a tier allows the first {@code colours} of these, and the I/O's 16
     * jewels sit in this order round the slab, so a colour is always in the same spot. Red first (the redstone card).
     */
    public static final int[] ORDER = {14, 11, 13, 4, 10, 9, 1, 0, 6, 5, 3, 2, 12, 8, 7, 15};

    /**
     * The server's numbers (the [weave] section of config/draconicascension-server.toml), per tier Drake..Chaotic.
     * #189: {@code remotes} and {@code remoteRange} are the threads per crystal and their reach (the config keys kept
     * their old names, {@code wirelessCards} and {@code remoteRange}, so server files keep their values);
     * {@code threadSpeed} is the fastest speed a thread may move at ({@link WeaveSides#HALF} by default).
     */
    public record Tuning(int[] colours, int[] remotes, int[] links, int[] range, int[] remoteRange, int clockLimit, int threadSpeed) {
        public Tuning(int[] colours, int[] remotes, int[] links, int[] range, int[] remoteRange, int clockLimit) {
            this(colours, remotes, links, range, remoteRange, clockLimit, WeaveSides.HALF);
        }
    }

    public static final Tuning DEFAULT = new Tuning(new int[]{4, 8, 16, 16}, new int[]{2, 4, 8, 16},
            new int[]{2, 4, 8, 16}, new int[]{16, 32, 64, 128}, new int[]{8, 12, 16, 24}, 10, WeaveSides.HALF);

    /**
     * Creative Weave Relay / I/O (#181): the Chaotic row raised to the most the config allows: 16 colours, 32 links,
     * 256 blocks of link range, 32 threads reaching 64 blocks. Only the Creative crystal's own numbers change.
     */
    public static final int CREATIVE_COLOURS = 16, CREATIVE_LINKS = 32, CREATIVE_RANGE = 256, CREATIVE_THREADS = 32, CREATIVE_THREAD_RANGE = 64;

    /** {@code u} with the Chaotic row (the row a Creative crystal reads) at the Creative numbers. */
    public static Tuning creative(Tuning u) {
        return new Tuning(withTop(u.colours(), CREATIVE_COLOURS), withTop(u.remotes(), CREATIVE_THREADS), withTop(u.links(), CREATIVE_LINKS),
                withTop(u.range(), CREATIVE_RANGE), withTop(u.remoteRange(), CREATIVE_THREAD_RANGE), u.clockLimit(), u.threadSpeed());
    }

    private static int[] withTop(int[] row, int value) {
        int[] r = row.clone();
        r[CHAOTIC] = Math.max(r[CHAOTIC], value);
        return r;
    }

    public static int tier(int t) {
        return Math.clamp(t, 0, 3);
    }

    /**
     * #320: why a Weave Upgrade Kit that makes tier {@code kitTier} can't go on a crystal of tier {@code have} (lang key
     * suffix under {@code msg.draconicascension.weave_kit}), or "" when it can. A kit takes only the tier just below it,
     * like the Vault and Injector kits; Chaotic and Creative crystals are the top.
     */
    public static String kitRefusal(int kitTier, int have, boolean creative) {
        if (creative || have >= CHAOTIC) return "top";
        if (have >= kitTier) return "already";
        if (have < kitTier - 1) return "too_low";
        return "";
    }

    /** Position of a dye in {@link #ORDER} (its jewel), or -1. */
    public static int slotOf(int dye) {
        for (int i = 0; i < ORDER.length; i++) if (ORDER[i] == dye) return i;
        return -1;
    }

    /** May a crystal of this tier use this dye colour? */
    public static boolean colourAllowed(Tuning u, int tier, int dye) {
        int at = slotOf(dye);
        return at >= 0 && at < u.colours()[tier(tier)];
    }

    /** The next allowed colour after (d = 1) or before (d = -1) {@code dye}, in channel order. */
    public static int nextColour(Tuning u, int tier, int dye, int d) {
        int n = Math.max(1, u.colours()[tier(tier)]);
        int at = Math.max(0, slotOf(dye));
        return ORDER[Math.floorMod(Math.min(at, n - 1) + d, n)];
    }

    /** Distance check for a Weave link: both ends must reach (each end's own range). */
    public static boolean linkInRange(Tuning u, int tierA, int tierB, double distSq) {
        int r = Math.min(u.range()[tier(tierA)], u.range()[tier(tierB)]);
        return distSq <= (long) r * r;
    }

    public static boolean remoteInRange(Tuning u, int tier, double distSq) {
        int r = u.remoteRange()[tier(tier)];
        return distSq <= (long) r * r;
    }

    // ------------------------------------------------------------------ item and fluid cards (#69, part 2)

    /** Ticks between two moves of an In card. */
    public static final int MOVE_TICKS = 10;
    /** Items an In card moves per move, by the tier of its I/O (Drake..Chaotic). */
    public static final int[] ITEMS_PER_MOVE = {8, 16, 32, 64};
    /** Millibuckets a fluid In card moves per move (XP is a fluid too: 20 mB a point). */
    public static final int[] MB_PER_MOVE = {1000, 4000, 16000, 64000};
    /**
     * #81: energy (OP; 1 OP = 1 FE) an energy end moves per move, by tier: 2k, 16k, 128k and 1.024M per tick. The
     * server's numbers are {@code energyPerMove} in {@code [weave]} ({@link WeaveConfig#energyPerMove}).
     */
    public static final int[] ENERGY_PER_MOVE = {20_000, 160_000, 1_280_000, 10_240_000};
    /** #81: the most a server may set per move (so a Creative crystal's 16 times still fits an int). */
    public static final int ENERGY_MAX = 100_000_000;
    /** #81: a Creative Weave I/O moves this many times the Chaotic energy. */
    public static final int CREATIVE_ENERGY_TIMES = 16;

    /** #81: energy per move at Max for a crystal of {@code tier} ({@code creative}: the Chaotic row times {@link #CREATIVE_ENERGY_TIMES}). */
    public static int energyPerMove(int[] row, int tier, boolean creative) {
        int base = Math.clamp(row[tier(tier)], 1, ENERGY_MAX);
        return creative ? base * CREATIVE_ENERGY_TIMES : base;
    }

    /** A card's priority runs -9..9; higher ends are filled first. */
    public static final int PRIORITY_MAX = 9;
    /** Entries on one card's filter. */
    public static final int CARD_FILTER_MAX = 9;
    /** Card modes: take from the target, give to it, or give until it holds {@code stock} of what the filter lets in. */
    public static final int IN = 0, OUT = 1, STOCK = 2;

    /** #185: Binder links a Weave Tap may have (it is small; a Relay carries further). */
    public static final int TAP_LINKS = 1;

    /**
     * #185: a side's item or fluid part as one code for the screen's mode button: 0 Off, 1 In, 2 Out, 3 Stock (the
     * part saves on / off and its mode apart, like a card's).
     */
    public static int partCode(boolean on, int mode) {
        return on ? Math.clamp(mode, IN, STOCK) + 1 : 0;
    }

    public static int perMove(boolean fluid, int tier) {
        return (fluid ? MB_PER_MOVE : ITEMS_PER_MOVE)[tier(tier)];
    }

    /**
     * The order an In card tries its ends: highest priority first, nearest first within a priority; with round-robin
     * each priority's ends start one further along every move ({@code turn}), so they take turns. #305: without
     * round-robin, {@link #spread} shares a move within each priority first and uses this order for the rest.
     */
    public static <T> java.util.List<T> order(java.util.List<T> ends, java.util.function.ToIntFunction<T> priority,
                                              java.util.function.ToDoubleFunction<T> distSq, boolean roundRobin, int turn) {
        java.util.List<T> sorted = new java.util.ArrayList<>(ends);
        sorted.sort(java.util.Comparator.<T>comparingInt(priority).reversed().thenComparingDouble(distSq));
        if (!roundRobin) return sorted;
        java.util.List<T> out = new java.util.ArrayList<>(sorted.size());
        int i = 0;
        while (i < sorted.size()) {
            int j = i;
            int p = priority.applyAsInt(sorted.get(i));
            while (j < sorted.size() && priority.applyAsInt(sorted.get(j)) == p) j++;
            int n = j - i, start = Math.floorMod(turn, n);
            for (int k = 0; k < n; k++) out.add(sorted.get(i + (start + k) % n));
            i = j;
        }
        return out;
    }

    /** #305: one end's part of a move: gives up to {@code limit}, returns what went. */
    @FunctionalInterface
    public interface Give<T> {
        long give(T end, long limit);
    }

    /** #305: rounds of equal shares within one priority before the rest goes nearest first (as RiftLogic's Fill evenly). */
    public static final int SHARE_ROUNDS = 4;

    /**
     * #305: hands one move's {@code budget} to the ends in {@code order} (from {@link #order}); returns what went. Highest
     * priority first, as before. Within one priority each end first gets an equal share, a few rounds (an end that takes
     * less than its share is done for this move), then the rest goes nearest first. Before, the nearest end was offered
     * the whole move, so one that never fills (an Unlimited void) took it all every move. With round-robin, each end in
     * turn is offered the rest, as before. Never gives more than {@code budget} in all.
     */
    public static <T> long spread(java.util.List<T> order, java.util.function.ToIntFunction<T> priority, long budget, boolean roundRobin, Give<T> give) {
        long moved = 0;
        if (roundRobin) {
            for (T e : order) {
                if (moved >= budget) break;
                moved += Math.max(0, give.give(e, budget - moved));
            }
            return moved;
        }
        int i = 0;
        while (i < order.size() && moved < budget) {
            int j = i, p = priority.applyAsInt(order.get(i));
            while (j < order.size() && priority.applyAsInt(order.get(j)) == p) j++;
            java.util.List<T> open = new java.util.ArrayList<>(order.subList(i, j));
            for (int round = 0; round < SHARE_ROUNDS && open.size() > 1 && moved < budget; round++) {
                long share = Math.max(1, (budget - moved) / open.size());
                java.util.List<T> still = new java.util.ArrayList<>(open.size());
                for (T e : open) {
                    if (moved >= budget) {
                        still.add(e);
                        continue;
                    }
                    long offer = Math.min(share, budget - moved), n = Math.max(0, give.give(e, offer));
                    moved += n;
                    if (n >= offer) still.add(e);
                }
                open = still;
            }
            // what is left: nearest first, among the ends that took every share
            for (T e : open) {
                if (moved >= budget) break;
                moved += Math.max(0, give.give(e, budget - moved));
            }
            i = j;
        }
        return moved;
    }

    /** How much a Stock end still takes: up to {@code stock} of what its filter lets in, counting what it holds. */
    public static int stockRoom(int stock, long holds) {
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, stock - holds));
    }

    /** Lang keys of the status line (the screen's, so Jade says the same words). */
    public static final String SUM = "screen.draconicascension.weave.sum.";

    /**
     * The crystal's status line (#80, #138), the same for the screen and Jade: a card or side that can't work (target
     * gone) stops it; held cards (clock guard), an I/O with every side Off, or no links make it wait; else it works,
     * with how many colours are on. {@code used}: sides that are In or Out plus wireless cards.
     */
    public static StatusLine status(boolean io, int links, int used, int broken, int held, int coloursOn) {
        return status(io, links, used, broken, held, 0, coloursOn);
    }

    /** {@code lone}: item / fluid ends with nothing on the Weave to pair with (an In with no Out of its colour, or back). */
    public static StatusLine status(boolean io, int links, int used, int broken, int held, int lone, int coloursOn) {
        return status(io, links, used, broken, 0, held, lone, coloursOn);
    }

    /**
     * #192: {@code guarded}: how many of the {@code broken} ends stopped because their thread's block is protected
     * (another team's claim or Ward Crystal). When every stopped end is protected the line says so.
     */
    public static StatusLine status(boolean io, int links, int used, int broken, int guarded, int held, int lone, int coloursOn) {
        if (broken > 0 && guarded >= broken) return StatusLine.of(StatusState.STOPPED, SUM + "protected", broken);
        if (broken > 0) return StatusLine.of(StatusState.STOPPED, SUM + "problem", broken);
        if (held > 0) return StatusLine.of(StatusState.WAITING, SUM + "held", held);
        if (io && used == 0) return StatusLine.of(StatusState.WAITING, SUM + "no_sides");
        if (links == 0) return StatusLine.of(StatusState.WAITING, SUM + "no_links");
        if (lone > 0) return StatusLine.of(StatusState.WAITING, SUM + "lone", lone);
        return StatusLine.of(StatusState.WORKING, SUM + "working", coloursOn);
    }
}
