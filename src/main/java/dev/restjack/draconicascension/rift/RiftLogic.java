package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.ui.RedstoneOutput;
import dev.restjack.draconicascension.ui.StatusState;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Rift pure logic: no Minecraft classes, so every rule here has a JUnit test (RiftLogicTest). Tiers, reach, fees, the
 * per-tick channel ledger (who sends what to whom), refunds when a delivery falls short, roles, redstone, surge,
 * comparator and the flow history. Every number comes from {@link Tuning} (config/draconicascension-common.toml).
 */
public final class RiftLogic {

    private RiftLogic() {}

    /**
     * The status box state (#101) of a crystal's or device's status code (the "hud...rift.status." lang suffix):
     * working while power moves, waiting while it could move but has nothing to do, stopped until the player changes
     * something. Unknown codes are waiting.
     */
    /** Lang key start of the crystals' status words (the HUD, the screen and Jade share them). */
    public static final String STATUS = "hud.draconicascension.rift.status.";

    /**
     * #487: the status words' lang key for a status and the crystal's saved redstone int: a redstone stop says what the
     * Control panel says ("Off (Always off)", "Waiting for redstone (needs a signal)"), the rest their own words.
     */
    public static String statusKey(String st, int rs) {
        return "redstone".equals(st) ? dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.stopKey(rs) : STATUS + st;
    }

    /** #487: {@link #statusState(String)}, with a redstone stop coloured as the Control panel colours it. */
    public static StatusState statusState(String st, int rs) {
        return "redstone".equals(st) ? dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.stopState(rs) : statusState(st);
    }

    /** #490: the member row field of a member's redstone mode code (the saved int); only sent with a redstone stop. */
    public static final String MEMBER_RS = "rs";

    /**
     * #490: a member row's status for the Rift screen's member list: the status code and, only when the member's
     * Control stops it, its redstone mode code, so the list says "Off" or "Waiting for redstone" like the block's own
     * screen. Other rows stay as small as before.
     */
    public static void memberStatus(com.google.gson.JsonObject row, String st, int rs) {
        row.addProperty("st", st);
        if ("redstone".equals(st)) row.addProperty(MEMBER_RS, rs);
    }

    /**
     * #490: a member row's status as the list shows it: "unloaded" when its chunk is not loaded, else the row's status
     * code (old rows without one read as unloaded).
     */
    public static String memberStatusCode(com.google.gson.JsonObject row) {
        if (row.has("ld") && !row.get("ld").getAsBoolean()) return "unloaded";
        return row.has("st") ? row.get("st").getAsString() : "unloaded";
    }

    /** #490: a member row's redstone mode code (0, Always on, when the row has none). */
    public static int memberRedstone(com.google.gson.JsonObject row) {
        return row.has(MEMBER_RS) ? row.get(MEMBER_RS).getAsInt() : 0;
    }

    public static StatusState statusState(String st) {
        return switch (st) {
            case "running", "rate_limit", "void" -> StatusState.WORKING;
            case "channel_gone", "no_access", "disabled", "redstone", "forbidden" -> StatusState.STOPPED;
            default -> StatusState.WAITING;
        };
    }

    // ------------------------------------------------------------------ constants

    /** Crystal tiers. Drake (was the Rift Gate, #34) is the cheap entry tier; Creative (#24) has no limits and no fee. */
    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3, CREATIVE = 4;
    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic", "creative"};
    /** Range value meaning "the whole dimension" and "anywhere" (any dimension, any distance). */
    public static final int RANGE_DIM = -1, RANGE_ANY = -2;

    /**
     * What a channel member is: a crystal, a Compact Energy Core with "Channel storage" on (the channel's store), or the
     * Rift Meter. 1 and 3 were the Rift Relay and Rift Alarm (removed in the rework; old blocks load as Meters).
     */
    public static final int KIND_CRYSTAL = 0, KIND_STORE = 2, KIND_METER = 4, KIND_SENSOR = 5;
    public static final String[] KIND_NAMES = {"crystal", "meter", "core", "meter", "meter", "sensor"};

    /** Crystal mode (#10). */
    public static final int MODE_IN = 0, MODE_OUT = 1, MODE_BOTH = 2;
    /** Face setting (#11). */
    public static final int FACE_OFF = 0, FACE_PUSH = 1, FACE_PULL = 2;
    /** Channel balancing (#28). */
    public static final int BAL_PRIORITY = 0, BAL_RR = 1, BAL_EVEN = 2, BAL_LOWEST = 3;
    public static final String[] BAL_NAMES = {"priority", "rr", "even", "lowest"};
    /**
     * Visibility names for the server log (index = VIS_*). #163: "personal" is the word list's word (#135); log lines
     * already written with "private" stay as they are, and the saved int does not change.
     */
    public static final String[] VIS_NAMES = {"personal", "team", "public"};
    /** Redstone control (#40, #98: {@code RedstoneControl.STANDARD}): saved ints, Always off is the new 3. */
    public static final int RS_IGNORE = 0, RS_HIGH = 1, RS_LOW = 2, RS_ALWAYS_OFF = 3;
    /** The Rift Meter alarm's own redstone output option (#148): "On while the alarm rings". */
    public static final RedstoneOutput.Option ON_WHILE_RINGING = RedstoneOutput.own("on_while_ringing",
            "screen.draconicascension.rift.alarm.rs.ringing", "screen.draconicascension.rift.alarm.rs.ringing.info", false);
    /**
     * The Rift Meter alarm's redstone output (#148): 0 Off, 1 On while the alarm rings. Saved as the old boolean
     * {@code rso} (true = 1, the default), so old Meters keep their setting with no migration ({@link #alarmOutput}).
     * The Monitor merge (#107) adds the Meter's other outputs here.
     */
    public static final RedstoneOutput ALARM_OUTPUT = new RedstoneOutput(RedstoneOutput.OFF, ON_WHILE_RINGING);

    /** The alarm output's code for the saved boolean {@code rso}. */
    public static int alarmOutput(boolean rsOut) {
        return rsOut ? ALARM_OUTPUT.code(ON_WHILE_RINGING) : 0;
    }

    /** The boolean to save for an alarm output code (Off = false). */
    public static boolean alarmOutputSaved(int code) {
        return !ALARM_OUTPUT.isOff(code);
    }

    /** The Meter's redstone signal: 15 while ringing with the output on, else 0. */
    public static int alarmSignal(int code, boolean alarming) {
        return RedstoneOutput.on(ALARM_OUTPUT.option(code) == ON_WHILE_RINGING && alarming);
    }
    /**
     * Wireless redstone (#60) was removed from the Rift Crystal (#90); redstone over distance comes back with the Crystal
     * Weave redstone card (#80). Old crystals and items may still carry the saved key: 0 Off, 1 Send, 2 Give. Every
     * value loads as Off (the setting is gone); the key is never written again.
     */
    public static final String OLD_WIRELESS_KEY = "wr";
    public static final int OLD_WIRELESS_OFF = 0, OLD_WIRELESS_SEND = 1, OLD_WIRELESS_GIVE = 2;

    /** True when an old save had the crystal giving out a channel signal: its neighbours must be told once that it stopped. */
    public static boolean oldWirelessGave(int saved) {
        return saved == OLD_WIRELESS_GIVE;
    }
    /** Comparator mode (#58). */
    public static final int CMP_BUFFER = 0, CMP_FLOW = 1;
    /** Visibility (#9), same order as RiftApi.Visibility. */
    public static final int VIS_PRIVATE = 0, VIS_TEAM = 1, VIS_PUBLIC = 2;
    /** Fee model (#13). */
    public static final int FEE_PERCENT = 0, FEE_FLAT = 1;

    /** Saved-data version (#25). Bump when the saved layout changes and add a step to {@link #migrationSteps}. */
    public static final int DATA_VERSION = 3;

    public static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    public static long clamp(long v, long min, long max) {
        return Math.max(min, Math.min(max, v));
    }

    // ------------------------------------------------------------------ tuning

    /**
     * @param rate        rate cap per tier, OP/t (index = tier)
     * @param range       reach per tier in blocks, or RANGE_DIM / RANGE_ANY
     * @param crossDim    tier may cross dimensions without the Dimensional upgrade
     * @param bufferTicks a crystal's buffer holds this many ticks of its rate (small on purpose: #25)
     * @param tierFeeMult fee multiplier per tier (higher tier = cheaper); a pair pays the mean of its two ends
     */
    public record Tuning(long[] rate, int[] range, boolean[] crossDim, int bufferTicks, int feeModel, double feeBasePct, double feePerKPct,
                         double feeMaxSamePct, double feeCrossPct, double upgradeFeeMult, long flatSame, long flatCross, double[] tierFeeMult,
                         double[] purposeMult, double surgeMult, int surgeSeconds, int surgeCooldown, double surgeFeePct,
                         boolean chunkLoading, long chunkLoadCost, int perPlayer, int perTeam, int workLimit, int idleTicks,
                         int alarmDefaultPct) {
        public static final Tuning DEFAULT = new Tuning(new long[]{4_096, 256_000, 8_000_000, 128_000_000, 1L << 40},
                new int[]{500, 2_000, RANGE_DIM, RANGE_ANY, RANGE_ANY}, new boolean[]{false, false, false, true, true}, 2,
                FEE_PERCENT, 2.0, 0.5, 6.0, 8.0, 1.5, 100, 400, new double[]{1.0, 0.75, 0.5, 0.25, 0.0}, new double[]{1.0, 1.5, 1.0, 1.0, 1.0},
                2.0, 10, 60, 4.0, true, 5_000, 8, 16, 4_000, 40, 0);

        /** Fee multiplier of a pair: the mean of both ends' tier multipliers. */
        public double tierMult(int a, int b) {
            return (tierFeeMult[clamp(a, 0, tierFeeMult.length - 1)] + tierFeeMult[clamp(b, 0, tierFeeMult.length - 1)]) / 2;
        }

        public long rate(int tier) {
            return rate[clamp(tier, 0, rate.length - 1)];
        }

        public long buffer(int tier) {
            long r = rate(tier);
            return tier == CREATIVE ? Long.MAX_VALUE / 4 : Math.max(1, r) * Math.max(1, bufferTicks);
        }
    }

    // ------------------------------------------------------------------ reach and fees

    /** Where one end of a transfer is: dimension id, block position, tier, Dimensional upgrade. */
    public record End(String dim, long x, long y, long z, int tier, boolean upgrade, boolean surge) {
        public End(String dim, long x, long y, long z, int tier, boolean upgrade) {
            this(dim, x, y, z, tier, upgrade, false);
        }

        boolean crosses(Tuning t) {
            return t.crossDim()[clamp(tier, 0, 4)] || upgrade;
        }

        int range(Tuning t) {
            return t.range()[clamp(tier, 0, 4)];
        }

        double dist(End o) {
            double dx = x - o.x, dy = y - o.y, dz = z - o.z;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
    }

    /** May these two ends exchange power? Both ends' limits apply (#7, #14). */
    public static boolean reaches(Tuning t, End a, End b) {
        if (!a.dim.equals(b.dim)) return a.crosses(t) && b.crosses(t);
        double d = a.dist(b);
        return within(a.range(t), d) && within(b.range(t), d);
    }

    private static boolean within(int range, double d) {
        return range == RANGE_DIM || range == RANGE_ANY || d <= range;
    }

    /**
     * Transfer fee in percent of what is sent (#13): base in the same dimension, rising with distance up to a cap; across
     * dimensions the cross fee (times the upgrade factor when a lower tier crosses with the Dimensional upgrade). The tiers
     * of both ends scale it (higher tier = lower fee). Creative at either end: no fee (#24). Purpose (RiftApi.Purpose) multiplies it.
     */
    public static double feePct(Tuning t, End a, End b, int purpose, boolean surge) {
        if (a.tier == CREATIVE || b.tier == CREATIVE) return 0;
        double pct;
        if (!a.dim.equals(b.dim)) {
            pct = t.feeCrossPct();
            boolean viaUpgrade = !t.crossDim()[clamp(a.tier, 0, 4)] || !t.crossDim()[clamp(b.tier, 0, 4)];
            if (viaUpgrade) pct *= t.upgradeFeeMult();
        } else pct = Math.min(t.feeMaxSamePct(), t.feeBasePct() + a.dist(b) / 1000.0 * t.feePerKPct());
        pct *= t.tierMult(a.tier, b.tier);
        if (surge || a.surge || b.surge) pct += t.surgeFeePct();
        return pct * t.purposeMult()[clamp(purpose, 0, t.purposeMult().length - 1)];
    }

    /** Flat-model fee per tick for one pair (#13, config feeModel = flat). */
    public static long flatFee(Tuning t, End a, End b) {
        if (a.tier == CREATIVE || b.tier == CREATIVE) return 0;
        return a.dim.equals(b.dim) ? t.flatSame() : t.flatCross();
    }

    /**
     * The fee taken out of {@code gross} OP sent. Percent model: rounded up and never 0 while a fee applies, so no loop of
     * crystals can move power for free (#13). Flat model: the flat amount (all of it when gross is smaller).
     */
    public static long feeOf(long gross, double pct, long flat, int model) {
        if (gross <= 0) return 0;
        if (model == FEE_FLAT) return Math.min(gross, flat);
        if (pct <= 0) return 0;
        long f = (long) Math.ceil(gross * pct / 100.0);
        return Math.min(gross, Math.max(1, f));
    }

    /** Gross OP needed so that {@code net} arrives (inverse of {@link #feeOf}, never too little). */
    public static long grossFor(long net, double pct, long flat, int model) {
        if (net <= 0) return 0;
        if (model == FEE_FLAT) return net + flat;
        if (pct <= 0) return net;
        if (pct >= 100) return Long.MAX_VALUE / 4;
        long g = (long) Math.ceil(net / (1 - pct / 100.0));
        while (g - feeOf(g, pct, flat, model) < net) g++;
        return g;
    }

    // ------------------------------------------------------------------ the ledger (#25, #28)

    /** A sender this tick: how much it can give (buffer, already within its rate). */
    public record Source(int id, End end, long available) {}

    /**
     * A receiver this tick: how much it can take (free buffer, within its rate), priority (higher first), overflow (#28:
     * only gets what is left), fill fraction for "lowest % first". {@code isVoid}: a Creative Rift Crystal in Void mode
     * (#306: under Lowest % first it takes a share, then counts as full).
     */
    public record Sink(int id, End end, long want, int priority, boolean overflow, double fill, boolean isVoid) {
        public Sink(int id, End end, long want, int priority, boolean overflow, double fill) {
            this(id, end, want, priority, overflow, fill, false);
        }
    }

    /**
     * Whether a crystal's priority changes anything right now (#89), for its screen. Priority only orders the channel's
     * outputs (Output and Send + Receive crystals), higher number first, equal numbers in no set order. It is used for
     * every output under Priority balancing, and always among Overflow outputs (they are served by priority whatever the
     * balancing; see {@link #plan}). Under the other balancing modes a normal output ignores it.
     */
    public enum PriorityUse {
        USED, USED_OVERFLOW, NO_CHANNEL, SENDS_ONLY, OTHER_BALANCING, UNKNOWN;

        public boolean used() {
            return this == USED || this == USED_OVERFLOW;
        }

        /** Lang key suffix, e.g. "prio.use.other_balancing". */
        public String key() {
            return "prio.use." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** @param balance the channel's balancing, or -1 when the viewer may not see it */
    public static PriorityUse priorityUse(boolean onChannel, int mode, int balance, boolean overflow) {
        if (!onChannel) return PriorityUse.NO_CHANNEL;
        if (mode == MODE_IN) return PriorityUse.SENDS_ONLY;
        if (balance == BAL_PRIORITY) return PriorityUse.USED;
        if (overflow) return PriorityUse.USED_OVERFLOW;
        return balance < 0 ? PriorityUse.UNKNOWN : PriorityUse.OTHER_BALANCING;
    }

    /**
     * One of the channel's stores this tick (#33, a Compact Energy Core with "Channel storage" on): where it is (its own
     * place and tier, so reach, the cross-dimension rule and fees apply to it like to a crystal), the power in it and the
     * room left. Audit M3: before 1.8.0 a store ignored reach and paid only the base fee.
     */
    public record Store(int id, End end, long have, long room) {}

    /**
     * One move, gross sent, fee, net received. {@code source} indexes the sources given to {@link #plan}, or is
     * {@code -1 - k} for store k (store power feeding a sink). {@code sink} indexes the sinks, or is {@code -1 - k} for
     * store k (what is left filling the store).
     */
    public record Move(int source, int sink, long gross, long fee, long net) {
        /** Store index this move takes from, or -1 when a crystal source sends it. */
        public int fromStore() {
            return source < 0 ? -1 - source : -1;
        }

        /** Store index this move fills, or -1 when it goes to a sink. */
        public int toStore() {
            return sink < 0 ? -1 - sink : -1;
        }
    }

    /**
     * What happens this tick. {@code storeOut[k]} / {@code storeIn[k]}: taken from and put into store k (#33). Conservation:
     * sum(taken) + fromStore == sum(gross), sum(net) == sum(received) + toStore, and every gross == fee + net.
     */
    public record Plan(List<Move> moves, long[] taken, long[] received, long[] storeOut, long[] storeIn, long fees) {
        public long totalNet() {
            return Arrays.stream(received).sum();
        }

        public long totalTaken() {
            return Arrays.stream(taken).sum();
        }

        /** Power taken out of all stores. */
        public long fromStore() {
            return Arrays.stream(storeOut).sum();
        }

        /** Power put into all stores (net, after the fill fees). */
        public long toStore() {
            return Arrays.stream(storeIn).sum();
        }
    }

    /** Fee context the plan needs per pair. */
    public interface Fees {
        double pct(End a, End b);

        long flat(End a, End b);

        boolean reaches(End a, End b);

        int model();
    }

    public static Fees fees(Tuning t, boolean surge) {
        return fees(t, surge, 0);
    }

    public static Fees fees(Tuning t, boolean surge, int purpose) {
        return new Fees() {
            public double pct(End a, End b) { return feePct(t, a, b, purpose, surge); }
            public long flat(End a, End b) { return flatFee(t, a, b); }
            public boolean reaches(End a, End b) { return RiftLogic.reaches(t, a, b); }
            public int model() { return t.feeModel(); }
        };
    }

    /**
     * #12: the fees of a channel a Chaotic Rift Nexus links ({@code linked}): any two ends in different dimensions reach
     * each other at every tier, and pay the normal cross-dimension fee (never the Dimensional Upgrade's factor). Pairs in
     * one dimension keep their reach and fee. {@code linked} false is {@link #fees(Tuning, boolean, int)}.
     */
    public static Fees fees(Tuning t, boolean surge, int purpose, boolean linked) {
        if (!linked) return fees(t, surge, purpose);
        return new Fees() {
            public double pct(End a, End b) { return a.dim.equals(b.dim) ? feePct(t, a, b, purpose, surge) : linkedCrossPct(t, a, b, purpose, surge); }
            public long flat(End a, End b) { return flatFee(t, a, b); }
            public boolean reaches(End a, End b) { return !a.dim.equals(b.dim) || RiftLogic.reaches(t, a, b); }
            public int model() { return t.feeModel(); }
        };
    }

    /** #12: a cross-dimension pair's fee while a Nexus links its channel: the cross fee and tier factor, no upgrade factor. */
    public static double linkedCrossPct(Tuning t, End a, End b, int purpose, boolean surge) {
        if (a.tier == CREATIVE || b.tier == CREATIVE) return 0;
        double pct = t.feeCrossPct() * t.tierMult(a.tier, b.tier);
        if (surge || a.surge || b.surge) pct += t.surgeFeePct();
        return pct * t.purposeMult()[clamp(purpose, 0, t.purposeMult().length - 1)];
    }

    /** Senders of one kind (crystals or stores) while a tick is planned. */
    private record Pool(List<End> ends, int[] ids, long[] left, boolean stores) {
        static Pool ofSources(List<Source> s) {
            int[] ids = new int[s.size()];
            long[] left = new long[s.size()];
            List<End> ends = new ArrayList<>();
            for (int i = 0; i < ids.length; i++) {
                ids[i] = s.get(i).id;
                left[i] = Math.max(0, s.get(i).available);
                ends.add(s.get(i).end);
            }
            return new Pool(ends, ids, left, false);
        }

        static Pool ofStores(List<Store> s) {
            int[] ids = new int[s.size()];
            long[] left = new long[s.size()];
            List<End> ends = new ArrayList<>();
            for (int i = 0; i < ids.length; i++) {
                ids[i] = s.get(i).id;
                left[i] = Math.max(0, s.get(i).have);
                ends.add(s.get(i).end);
            }
            return new Pool(ends, ids, left, true);
        }

        /** May sender j give to a receiver at {@code to}? A crystal never sends to itself (Send + Receive). */
        boolean able(int j, int toId, End to, boolean self, Fees fees) {
            return left[j] > 0 && (!self || ids[j] != toId) && fees.reaches(ends.get(j), to);
        }

        int moveIndex(int j) {
            return stores ? -1 - j : j;
        }
    }

    /**
     * Plan one tick of a channel. Sinks are served in balancing order from the sources they can reach, each drained evenly
     * (#28 "inputs can drain several sources evenly"); a crystal never sends to itself (Send + Receive). Stores feed sinks
     * only after the crystals ran dry, and what the crystals have left fills the stores. Both store legs follow reach, the
     * cross-dimension rule and the pair's fee, as between two crystals (audit M3).
     *
     * @param rr     round-robin start (the engine bumps it every tick)
     * @param stores the channel's stores; room 0 means "only drain it" (a RiftApi draw)
     */
    public static Plan plan(List<Source> sources, List<Sink> sinks, int balance, int rr, List<Store> stores, Fees fees) {
        Pool src = Pool.ofSources(sources), st = Pool.ofStores(stores);
        long[] got = new long[sinks.size()];
        List<Move> moves = new ArrayList<>();
        List<Integer> main = new ArrayList<>(), over = new ArrayList<>();
        for (int i = 0; i < sinks.size(); i++) (sinks.get(i).overflow ? over : main).add(i);
        serve(order(main, sinks, balance, rr), balance, sinks, src, got, moves, fees);
        serve(order(over, sinks, BAL_PRIORITY, rr), BAL_PRIORITY, sinks, src, got, moves, fees);
        // store power only after every crystal source is used up
        serve(order(main, sinks, balance, rr), balance, sinks, st, got, moves, fees);
        serve(order(over, sinks, BAL_PRIORITY, rr), BAL_PRIORITY, sinks, st, got, moves, fees);
        // what is left fills the stores the sources reach
        long[] storeIn = fillStores(stores, src, moves, fees);
        long[] taken = new long[sources.size()];
        for (int i = 0; i < taken.length; i++) taken[i] = Math.max(0, sources.get(i).available) - src.left[i];
        long[] storeOut = new long[stores.size()];
        for (int k = 0; k < storeOut.length; k++) storeOut[k] = Math.max(0, stores.get(k).have) - st.left[k];
        long fees0 = moves.stream().mapToLong(Move::fee).sum();
        return new Plan(moves, taken, got, storeOut, storeIn, fees0);
    }

    private static List<Integer> order(List<Integer> idx, List<Sink> sinks, int balance, int rr) {
        List<Integer> o = new ArrayList<>(idx);
        switch (balance) {
            // higher priority first (#89); equal priorities take turns, one further along every tick (#302: before, the
            // engine's list order decided, so an Unlimited void always went first and its equals never got power)
            case BAL_PRIORITY -> {
                o.sort(Comparator.comparingInt((Integer i) -> -sinks.get(i).priority).thenComparingInt(i -> sinks.get(i).id));
                rotateTies(o, i -> sinks.get(i).priority, rr);
            }
            case BAL_LOWEST -> o.sort(Comparator.comparingDouble((Integer i) -> sinks.get(i).fill).thenComparingInt(i -> sinks.get(i).id));
            case BAL_RR -> {
                o.sort(Comparator.comparingInt(i -> sinks.get(i).id));
                if (!o.isEmpty()) java.util.Collections.rotate(o, -Math.floorMod(rr, o.size()));
            }
            default -> o.sort(Comparator.comparingInt(i -> sinks.get(i).id));
        }
        return o;
    }

    /** #302: each run of equal keys in {@code o} (already sorted) starts {@code rr} further along, so equals take turns. */
    static void rotateTies(List<Integer> o, java.util.function.IntUnaryOperator key, int rr) {
        int i = 0;
        while (i < o.size()) {
            int j = i, k = key.applyAsInt(o.get(i));
            while (j < o.size() && key.applyAsInt(o.get(j)) == k) j++;
            if (j - i > 1) java.util.Collections.rotate(o.subList(i, j), -Math.floorMod(rr, j - i));
            i = j;
        }
    }

    private static void serve(List<Integer> order, int balance, List<Sink> sinks, Pool pool, long[] got, List<Move> moves, Fees fees) {
        if (order.isEmpty()) return;
        if (balance == BAL_EVEN) {
            // equal shares, a few rounds so what one sink can't take goes to the others
            for (int round = 0; round < 4; round++) {
                List<Integer> open = new ArrayList<>();
                for (int i : order) if (sinks.get(i).want - got[i] > 0) open.add(i);
                if (open.isEmpty()) return;
                long supply = reachableSupply(open, sinks, pool, fees);
                if (supply <= 0) return;
                long share = Math.max(1, supply / open.size());
                boolean moved = false;
                for (int i : open) {
                    Sink k = sinks.get(i);
                    long n = drain(k.end, k.id, i, Math.min(share, k.want - got[i]), pool, moves, fees);
                    got[i] += n;
                    moved |= n > 0;
                }
                if (!moved) return;
            }
            return;
        }
        if (balance == BAL_LOWEST && order.stream().anyMatch(i -> sinks.get(i).isVoid)) {
            lowestWithVoids(order, sinks, pool, got, moves, fees);
            return;
        }
        for (int i : order) {
            Sink k = sinks.get(i);
            got[i] += drain(k.end, k.id, i, k.want - got[i], pool, moves, fees);
        }
    }

    /**
     * #306: Lowest % first with voids. A void empties every tick, so its fill is always about 0 and it was served first,
     * taking the whole supply (an Unlimited void wants the creative rate). As #302 did for a Draconic relay, a void now
     * sees a buffer the size of its share: the supply split over the outputs still open. It takes that share and then
     * counts as full: the other outputs are served by fill as before, and what they leave goes to the voids. Each output
     * still gets at most what it wants and each sender gives at most what it has, so nothing is lost or made up.
     */
    private static void lowestWithVoids(List<Integer> order, List<Sink> sinks, Pool pool, long[] got, List<Move> moves, Fees fees) {
        List<Integer> open = new ArrayList<>();
        for (int i : order) if (sinks.get(i).want - got[i] > 0) open.add(i);
        if (open.isEmpty()) return;
        long share = voidShare(reachableSupply(open, sinks, pool, fees), open.size());
        for (int i : open) {
            Sink k = sinks.get(i);
            long want = k.want - got[i];
            got[i] += drain(k.end, k.id, i, k.isVoid ? Math.min(share, want) : want, pool, moves, fees);
        }
        for (int i : open) {
            Sink k = sinks.get(i);
            if (k.isVoid) got[i] += drain(k.end, k.id, i, k.want - got[i], pool, moves, fees);
        }
    }

    private static long reachableSupply(List<Integer> open, List<Sink> sinks, Pool pool, Fees fees) {
        long s = 0;
        for (int j = 0; j < pool.left.length; j++) {
            for (int i : open)
                if (pool.able(j, sinks.get(i).id, sinks.get(i).end, !pool.stores, fees)) {
                    s += pool.left[j];
                    break;
                }
        }
        return s;
    }

    /**
     * Deliver up to {@code net} to the receiver at {@code to} (move index {@code into}: a sink, or {@code -1 - k} for store
     * k) from the senders in {@code pool} that reach it, drained evenly: an equal net share per sender, a few rounds, each
     * paying its own pair's fee. Returns net delivered.
     */
    private static long drain(End to, int toId, int into, long net, Pool pool, List<Move> moves, Fees fees) {
        if (net <= 0) return 0;
        boolean self = !pool.stores && into >= 0; // a crystal never sends to itself; stores and the fill leg have other ids
        List<Integer> able = new ArrayList<>();
        for (int j = 0; j < pool.left.length; j++) if (pool.able(j, toId, to, self, fees)) able.add(j);
        long done = 0;
        for (int round = 0; round < 4 && done < net && !able.isEmpty(); round++) {
            long share = Math.max(1, (net - done) / able.size());
            List<Integer> still = new ArrayList<>();
            for (int j : able) {
                if (done >= net) break;
                End from = pool.ends.get(j);
                double pct = fees.pct(from, to);
                long flat = fees.flat(from, to);
                long wantNet = Math.min(share, net - done);
                long gross = Math.min(pool.left[j], grossFor(wantNet, pct, flat, fees.model()));
                long fee = feeOf(gross, pct, flat, fees.model());
                long n = Math.min(wantNet, gross - fee);
                if (n <= 0) continue;
                gross = n + fee;
                pool.left[j] -= gross;
                done += n;
                moves.add(new Move(pool.moveIndex(j), into, gross, fee, n));
                if (pool.left[j] > 0) still.add(j);
            }
            able = still;
        }
        return done;
    }

    /**
     * Fill the stores from what the sources have left (#33): each store only from the sources that reach it, with that
     * pair's fee; equal shares over the open stores for a few rounds, then whatever room is left in id order. Returns the
     * net put into each store.
     */
    private static long[] fillStores(List<Store> stores, Pool src, List<Move> moves, Fees fees) {
        long[] in = new long[stores.size()];
        if (stores.isEmpty() || src.left.length == 0) return in;
        List<Integer> ids = new ArrayList<>();
        for (int k = 0; k < stores.size(); k++) if (stores.get(k).room > 0) ids.add(k);
        ids.sort(Comparator.comparingInt(k -> stores.get(k).id));
        for (int round = 0; round < 4; round++) {
            List<Integer> open = new ArrayList<>();
            long supply = 0;
            boolean[] counted = new boolean[src.left.length];
            for (int k : ids) {
                if (stores.get(k).room - in[k] <= 0) continue;
                boolean any = false;
                for (int j = 0; j < src.left.length; j++)
                    if (src.able(j, 0, stores.get(k).end, false, fees)) {
                        any = true;
                        if (!counted[j]) {
                            counted[j] = true;
                            supply += src.left[j];
                        }
                    }
                if (any) open.add(k);
            }
            if (open.isEmpty() || supply <= 0) return in;
            long share = Math.max(1, supply / open.size());
            boolean moved = false;
            for (int k : open) {
                long n = drain(stores.get(k).end, 0, -1 - k, Math.min(share, stores.get(k).room - in[k]), src, moves, fees);
                in[k] += n;
                moved |= n > 0;
            }
            if (!moved) break;
        }
        for (int k : ids) in[k] += drain(stores.get(k).end, 0, -1 - k, stores.get(k).room - in[k], src, moves, fees);
        return in;
    }

    /** Split {@code amount} over {@code have} evenly (water fill), never more than each has. */
    public static long[] evenSplit(long[] have, long amount) {
        long[] out = new long[have.length];
        long need = amount;
        for (int round = 0; round < 8 && need > 0; round++) {
            int open = 0;
            for (int i = 0; i < have.length; i++) if (have[i] - out[i] > 0) open++;
            if (open == 0) break;
            long share = Math.max(1, need / open);
            for (int i = 0; i < have.length && need > 0; i++) {
                long g = Math.min(Math.min(share, need), have[i] - out[i]);
                if (g <= 0) continue;
                out[i] += g;
                need -= g;
            }
        }
        return out;
    }

    /**
     * A receiver took less than planned (#25 "if a transfer fails partway, the power goes back to the source"). For each
     * move, the part not delivered goes back where it came from (a source, or the store it was drawn from) with its share
     * of the fee, so nothing is charged for it. Returns the refund per source and per store, and the fee actually kept.
     */
    public record Refund(long[] toSource, long[] toStores, long feeKept) {
        /** Refund to all stores together. */
        public long toStore() {
            return Arrays.stream(toStores).sum();
        }
    }

    /** {@link #refund(Plan, int, long[], long[])} with every store taking all that was planned for it. */
    public static Refund refund(Plan p, int sourceCount, long[] accepted) {
        return refund(p, sourceCount, accepted, p.storeIn());
    }

    /**
     * @param accepted      net each sink really took
     * @param storeAccepted net each store really took (a store that could not hold its fill sends the rest back)
     */
    public static Refund refund(Plan p, int sourceCount, long[] accepted, long[] storeAccepted) {
        long[] back = new long[sourceCount];
        long[] stores = new long[p.storeOut().length];
        long kept = 0;
        long[] room = accepted.clone(), sroom = storeAccepted.clone();
        for (Move m : p.moves) {
            long take;
            if (m.sink >= 0) {
                take = Math.min(m.net, Math.max(0, room[m.sink]));
                room[m.sink] -= take;
            } else {
                int k = m.toStore();
                take = Math.min(m.net, Math.max(0, sroom[k]));
                sroom[k] -= take;
            }
            long fee = m.net == 0 ? m.fee : (long) Math.ceil((double) m.fee * take / m.net);
            if (take == 0) fee = 0;
            fee = Math.min(fee, m.fee);
            long ret = m.gross - take - fee;
            kept += fee;
            if (m.source < 0) stores[m.fromStore()] += ret;
            else back[m.source] += ret;
        }
        return new Refund(back, stores, kept);
    }

    // ------------------------------------------------------------------ Send + Receive, rate, surge

    /** Send + Receive (#10): sends what is above half its buffer, takes up to half, so two of them never ping-pong. */
    public static long bothAvailable(long stored, long buffer) {
        return Math.max(0, stored - buffer / 2);
    }

    public static long bothWant(long stored, long buffer) {
        return Math.max(0, buffer / 2 - stored);
    }

    /** The rate a crystal runs at now: its limit (#12, 0 = tier cap) below the tier cap, times the surge factor (#35). */
    public static long effectiveRate(Tuning t, int tier, long limit, boolean surging) {
        long cap = t.rate(tier);
        long r = limit <= 0 ? cap : Math.min(limit, cap);
        if (surging && tier != CREATIVE) r = (long) Math.min(Long.MAX_VALUE / 8, r * t.surgeMult());
        return r;
    }

    /** Surge (#35): ticks left of the boost, then the cooldown. Returns {active ticks left, cooldown ticks left}. */
    public static int[] surgeTick(int active, int cooldown) {
        if (active > 0) return active == 1 ? new int[]{0, cooldown} : new int[]{active - 1, cooldown};
        return new int[]{0, Math.max(0, cooldown - 1)};
    }

    public static boolean canSurge(int active, int cooldown) {
        return active == 0 && cooldown == 0;
    }

    /** Whole seconds left of a tick count, rounded up, so the last second of a surge or cooldown still reads 1 (#153). */
    public static int secondsLeft(int ticks) {
        return ticks <= 0 ? 0 : (ticks + 19) / 20;
    }

    // ------------------------------------------------------------------ redstone, comparator

    /** M4: how often (in crystal seconds) a crystal re-checks claims and wards. */
    public static final int CLAIM_CHECK_SECONDS = 5;

    /** M4: is the claim check due on this second? {@code counter} counts seconds since load, from 0 (so load checks). */
    public static boolean claimCheckDue(int counter) {
        return Math.floorMod(counter, CLAIM_CHECK_SECONDS) == 0;
    }

    public static boolean redstoneAllows(int mode, boolean signal) {
        return dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.runs(mode, signal);
    }

    /** 0..15 from a fill fraction; never 0 while anything is stored. */
    public static int comparator(long value, long max) {
        if (value <= 0 || max <= 0) return 0;
        return clamp(1 + (int) (14.0 * Math.min(1.0, (double) value / max)), 1, 15);
    }

    // ------------------------------------------------------------------ roles (#29)

    /** Owner / Manager / Member, or NONE (not on it; a listed NONE = blocked, even on a public or team channel). */
    public enum Role {
        OWNER(true, true, true, true), MANAGER(true, true, true, true), MEMBER(true, true, false, true), NONE(false, false, false, false);

        public final boolean send, receive, manage, view;

        Role(boolean send, boolean receive, boolean manage, boolean view) {
            this.send = send;
            this.receive = receive;
            this.manage = manage;
            this.view = view;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Role of(int i) {
            Role[] v = values();
            return v[clamp(i, 0, v.length - 1)];
        }

        /** Saved by name ("owner", "manager", "member", "none"); anything else reads as Member. */
        public static Role saved(String name) {
            for (Role r : values()) if (r.key().equals(name)) return r;
            return MEMBER;
        }

        /**
         * A role saved before the rework (commit 185b639) as the old ordinal "r": 0 Owner, 1 Manager, 2 Member, 3 Send,
         * 4 Receive, 5 Viewer, 6 None. Blocked stays Blocked, Manager stays Manager, the rest are Members (audit #5).
         */
        public static Role legacy(int r) {
            return r >= 6 ? NONE : r == 1 ? MANAGER : MEMBER;
        }
    }

    /**
     * Edit rule for every owned block (audit 2026-11-28 #1, #3, #13, #14): an op, the owner, or the owner's team.
     * A block with no owner (placed by a machine, or saved before it had one) is open, and the first player to edit it
     * becomes its owner (the caller saves them).
     */
    /** Per-player chunk-loading cap (audit #10): a chunk already held is always fine; else under the cap (0 = none). */
    public static boolean mayLoadChunk(int chunksHeld, boolean thisChunkHeld, int cap) {
        return thisChunkHeld || cap <= 0 || chunksHeld < cap;
    }

    /** Only the channel owner (or an admin) makes, removes, demotes or blocks a Manager (audit #11). Null = no role. */
    public static boolean mayChangeRole(boolean owner, Role current, Role next) {
        return owner || (current != Role.MANAGER && next != Role.MANAGER);
    }

    /** Engine work units for one channel per tick: one per loaded node plus one per 100 source x sink pairs (audit #15). */
    public static int workCost(int nodes, long pairs) {
        return (int) Math.min(Integer.MAX_VALUE / 2, nodes + Math.max(0, pairs) / 100);
    }

    public static boolean mayEdit(boolean admin, UUID owner, UUID player, boolean sameTeam) {
        return dev.restjack.draconicascension.team.TeamRules.mayEdit(admin, owner, player, sameTeam); // issue #14: one rule
    }

    /**
     * Visibility (audit L6): the owner, their team or an op (and anyone, for a block nobody owns yet) see a block's full
     * data; everyone else gets its status and counts only, with no coordinates, player names or overlay.
     */
    public static boolean seesAll(boolean admin, UUID owner, UUID player, boolean sameTeam) {
        return mayEdit(admin, owner, player, sameTeam);
    }

    /**
     * Role of a player on a channel: the owner is owner; a listed role (the allow list) wins otherwise, and a listed NONE
     * blocks; members of the owning team (team channel) or of the owner's team (Team / Public channel) are members;
     * anyone is a member of a Public channel.
     */
    public static Role roleOf(boolean isOwner, boolean inOwningTeam, boolean teamChannel, Role listed, int visibility, boolean sameTeamAsOwner) {
        if (isOwner) return Role.OWNER;
        if (listed != null && listed != Role.OWNER) return listed;
        if (teamChannel && inOwningTeam) return Role.MEMBER;
        if (visibility >= VIS_TEAM && sameTeamAsOwner) return Role.MEMBER;
        if (visibility == VIS_PUBLIC) return Role.MEMBER;
        return Role.NONE;
    }

    // ------------------------------------------------------------------ flow history (#62)

    /** 60 one-second samples, newest last. */
    public static long[] pushSample(long[] hist, long v) {
        long[] out = new long[hist.length];
        System.arraycopy(hist, 1, out, 0, hist.length - 1);
        out[hist.length - 1] = v;
        return out;
    }

    // ------------------------------------------------------------------ saved data versions (#25)

    /**
     * Steps to bring saved data from {@code from} up to {@link #DATA_VERSION}, in order. Empty when it is current; a
     * newer save than this build (a downgrade) is read as-is and never rewritten down.
     */
    public static int[] migrationSteps(int from) {
        if (from >= DATA_VERSION) return new int[0];
        int start = Math.max(0, from);
        int[] s = new int[DATA_VERSION - start];
        for (int i = 0; i < s.length; i++) s[i] = start + i + 1;
        return s;
    }

    // ------------------------------------------------------------------ Rift Void Crystal (creative energy trash can)

    /** Intake presets in OP/t; 0 = unlimited. */
    public static final long[] VOID_PRESETS = {1_000, 10_000, 100_000, 1_000_000, 10_000_000, 100_000_000, 1_000_000_000, 0};
    /** "Unlimited": what the void accepts per tick then (its buffer size). */
    public static final long VOID_UNLIMITED = Long.MAX_VALUE / 4;

    /** The void's buffer for a cap (it is emptied every tick, so the buffer IS the per-tick cap). */
    public static long voidBuffer(long cap) {
        return cap <= 0 ? VOID_UNLIMITED : cap;
    }

    /** How much of {@code offered} the void takes when it already took {@code taken} this tick. */
    public static long voidAccept(long cap, long taken, long offered) {
        if (offered <= 0) return 0;
        return Math.max(0, Math.min(offered, voidBuffer(cap) - Math.max(0, taken)));
    }

    /** Comparator from intake: share of the cap, or (unlimited) 1 OP/t = 1 ... 1G OP/t = 15 on a log scale. */
    public static int voidComparator(long intake, long cap) {
        if (intake <= 0) return 0;
        if (cap > 0) return comparator(intake, cap);
        return clamp(1 + (int) (Math.log10(intake) * 14 / 9), 1, 15);
    }

    /**
     * #302: a void's share of what a Draconic crystal holds, when {@code left} open voids (this one included) still come
     * after it in that crystal's link order this pass. Equal shares (rounded up); the last void takes the rest.
     */
    public static long voidShare(long have, int left) {
        if (have <= 0) return 0;
        if (left <= 1) return have;
        return have / left + (have % left == 0 ? 0 : 1);
    }

    /**
     * #302: the capacity a void shows Draconic's balance loop (with 0 stored) so that one pass sends it exactly
     * {@code x}. DE sends an empty output crystal {@code (int) (capacity / 2.1)} (TileCrystalBase.balanceTransfer,
     * capped by the sender's own buffer), so the capacity is about 2.1 x. {@code x} stops at the int DE moves.
     */
    public static long deCapacityFor(long x) {
        if (x <= 0) return 1;
        x = Math.min(x, Integer.MAX_VALUE - 1L);
        long m = (long) Math.ceil(x * 2.1);
        while (m > 1 && deSends(m - 1) >= x) m--;
        while (deSends(m) < x) m++;
        return m;
    }

    /** What DE's balance pass sends an empty output crystal of this capacity (before the sender's buffer caps it). */
    public static long deSends(long capacity) {
        return (int) ((1.0 * (double) capacity) / 2.1);
    }

    /** Adds without wrapping past Long.MAX_VALUE (total destroyed). */
    public static long addCapped(long a, long b) {
        long r = a + b;
        return ((a ^ r) & (b ^ r)) < 0 ? Long.MAX_VALUE : r;
    }

    /**
     * The intake limit as a number setting (#88, #128): typed with the shared box ("2.5M", "10k", "1,000"); "0",
     * "Unlimited", "inf", "∞" and "max" mean no limit. Steps of 1k OP/t.
     */
    public static final dev.restjack.draconicascension.ui.NumberInput VOID_INPUT =
            dev.restjack.draconicascension.ui.NumberInput.numbers(0, VOID_UNLIMITED).unit(1_000).suffix(" " + dev.restjack.draconicascension.ui.EnergyUnit.RATE_TOKEN).unlimited(0);

    /** The limit a typed value sets: -1 when it can't be read or is below 0; at or past the unlimited size, Unlimited (0). */
    public static long voidCapOf(dev.restjack.draconicascension.ui.NumberInput.Typed t) {
        if (!t.ok() || t.asked() < 0) return -1;
        return t.value() >= VOID_UNLIMITED ? 0 : t.value();
    }

    // ------------------------------------------------------------------ Creative Rift Crystal: Source / Void (#128)

    /** Settings key of the Source / Void switch (true = Void). Only Creative Rift Crystals write it. */
    public static final String VOID_KEY = "void";
    /** Tile key of the total destroyed. Before #128 only the Creative Rift Void Crystal wrote it, so it marks an old void. */
    public static final String OLD_VOID_TOTAL = "rv_total";

    /**
     * Does a Creative Rift Crystal load in Void mode? The saved switch when there is one; else (saved before #128) when
     * the save has the void's totals, which only a Creative Rift Void Crystal wrote.
     */
    public static boolean loadsAsVoid(boolean hasSwitch, boolean savedVoid, boolean hasOldVoidTotals) {
        return hasSwitch ? savedVoid : hasOldVoidTotals;
    }

    /** The crystal mode after the switch: Void is always an output (it takes from its channel), Source an input. */
    public static int switchMode(boolean toVoid) {
        return toVoid ? MODE_OUT : MODE_IN;
    }

    /** Switching to Void: sides set by the player stay; with no pull side at all, every side pulls (the void's default). */
    public static void voidSides(int[] faces) {
        for (int f : faces) if (f == FACE_PULL) return;
        java.util.Arrays.fill(faces, FACE_PULL);
    }

    // ------------------------------------------------------------------ text

    public static String pct(double p) {
        return String.format(Locale.ROOT, p >= 10 ? "%.0f" : "%.1f", p);
    }

    /** Channel name: trimmed, printable, at most 32 characters; empty becomes "Channel". */
    /** Most listed roles a channel keeps (audit L27); existing entries may still change or go. */
    public static final int MAX_ROLES = 256;

    public static boolean roomForRole(boolean listed, int size) {
        return listed || size < MAX_ROLES;
    }

    /**
     * Can a crystal pay for keeping its chunk loaded (audit L20)? It pays {@code costPerTick * 20} once a second from
     * its buffer, so the buffer must hold that much; a Drake's 8,192 OP never holds the default 100,000. Creative pays nothing.
     */
    public static boolean canChunkLoad(int tier, long capacity, long costPerTick) {
        if (tier == CREATIVE || costPerTick <= 0) return true;
        return capacity / 20 >= costPerTick;
    }

    /** {@code have} is below {@code pct}% of {@code cap}, without overflow (audit L24; was {@code have * 100 < cap * pct}). */
    public static boolean belowPct(long have, long cap, int pct) {
        if (cap <= 0 || pct <= 0) return false;
        if (pct >= 100) return have < cap;
        // have < cap * pct / 100, exactly: compare the whole and the remainder parts
        long whole = cap / 100 * pct, rest = cap % 100 * pct; // rest < 100 * 100
        long limit = whole + rest / 100;
        return have < limit || (have == limit && rest % 100 != 0);
    }

    public static String cleanName(String s) {
        return cleanName(s, "Channel");
    }

    /** {@link #cleanName(String)} with {@code empty} for a name that has nothing left. */
    public static String cleanName(String s, String empty) {
        StringBuilder b = new StringBuilder();
        for (char c : (s == null ? "" : s).toCharArray()) if (c >= 32 && c != 127 && c != '§' && b.length() < 32) b.append(c);
        String r = b.toString().trim();
        return r.isEmpty() ? empty : r;
    }

    /** The 16 channel colours (#15): Draconic-ish, readable on dark and light themes. */
    public static final int[] COLOURS = {0xA850FF, 0x4FF0E0, 0xFF6FB0, 0xFFB020, 0x55E055, 0x4A8CFF, 0xFF4040, 0xF2F2F6,
            0xC890FF, 0x00B0B0, 0xD03070, 0xC07020, 0x2E9E3E, 0x2050C0, 0x900020, 0x707080};
    public static final int ICONS = 8;
}
