package dev.restjack.draconicascension.ward;

import dev.restjack.draconicascension.team.TeamRules.Scope;
import dev.restjack.draconicascension.ui.Alerts;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.StatusLine;
import dev.restjack.draconicascension.ui.StatusState;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.LongPredicate;

/**
 * Ward Crystal rules with no Minecraft or Draconic types, so the unit test can load them.
 * Tier index 0..3 = Drake, Wyvern, Draconic, Chaotic. Chunk offsets are relative to the crystal's chunk.
 * Every number comes from {@link Tuning} (built from config/draconicascension-common.toml, section wardCrystal).
 */
public final class WardLogic {
    private WardLogic() {}

    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};

    // ---------------------------------------------------------------------------------------------- options (bit flags)
    public static final int HOSTILE = 1, PASSIVE = 1 << 1, SPAWNERS = 1 << 2, TP_LEAVE = 1 << 3, TP_ENTER = 1 << 4, TP_PLAYER = 1 << 5,
            GRIEF_PICK = 1 << 6, GRIEF_BLAST = 1 << 7, JOURNEYMAP = 1 << 8, CLEAR = 1 << 9, WARN = 1 << 10, LOADING = 1 << 11,
            OV_CLAIMS = 1 << 12, OV_HEAT = 1 << 13,
            /** #110: Oxygen and Food for players in warded chunks (moved from the Field Crystal); off on a new crystal. */
            OXYGEN = 1 << 14, FOOD = 1 << 15,
            /**
             * #133: the low-power warning ({@link #WARN}) goes to the owner; this also sends it to the owner's team.
             * Off on a new crystal (owner rule 13: nothing reaches other players by default).
             */
            WARN_TEAM = 1 << 16;
    /** The highest option flag; saved options are masked to the flags up to it. */
    public static final int LAST_OPT = WARN_TEAM;
    /** Saved with the options. 0 (none saved): from before #133, when {@link #WARN} always went to the team. */
    public static final int OPTS_VERSION = 1;
    /** New crystal: the Base preset, map overlays on, JourneyMap + low-power warning on, chunk loading OFF (owner, 2026-11-27). */
    public static final int DEFAULT_OPTS = HOSTILE | GRIEF_PICK | GRIEF_BLAST | JOURNEYMAP | OV_CLAIMS | OV_HEAT; // #111: low-power warning starts off
    /** Options a preset sets; the rest (overlays, JourneyMap, warning, clear, loading) a preset leaves alone. */
    public static final int PRESET_MASK = HOSTILE | PASSIVE | SPAWNERS | TP_LEAVE | TP_ENTER | TP_PLAYER | GRIEF_PICK | GRIEF_BLAST;

    /**
     * Saved options as they load: masked to the known flags, and a crystal saved before #133 (version 0) with the
     * warning on keeps sending it to its team, as it did then ({@link #WARN_TEAM}).
     */
    public static int loadOpts(int saved, int version) {
        int o = saved & ((LAST_OPT << 1) - 1);
        if (version < 1 && has(o, WARN)) o |= WARN_TEAM;
        return o;
    }

    /**
     * #167: the low-power warning's ways on the shared alerts ({@code ui.Alerts}): none with {@link #WARN} off; else chat
     * and toast ({@link Alerts#DEFAULT}) to the owner, plus the Team way with {@link #WARN_TEAM} on.
     */
    public static int alertBits(int opts) {
        if (!has(opts, WARN)) return 0;
        return Alerts.DEFAULT | (has(opts, WARN_TEAM) ? Alerts.Channel.TEAM.bit : 0);
    }

    public static final int LIST_OFF = 0, LIST_DENY = 1, LIST_ALLOW = 2;
    /** Saved redstone ints (#98: {@code RedstoneControl.STANDARD}; Always off is the new 3). */
    public static final int RS_IGNORE = 0, RS_NEED_SIGNAL = 1, RS_NEED_NO_SIGNAL = 2, RS_ALWAYS_OFF = 3;
    /**
     * Saved sharing ints (kept as they are). Anyone may always look at a ward; these only say who may change it.
     * {@link #SHARE_TEAM_VIEW} is the old "Team views": it always worked like Personal, so it shows as Personal (#252).
     */
    public static final int SHARE_PRIVATE = 0, SHARE_TEAM_EDIT = 1, SHARE_TEAM_VIEW = 2;

    /**
     * #252: a saved sharing int as the shared Scope word: Team for {@link #SHARE_TEAM_EDIT}, else Personal (the old
     * "Team views" too). Never Public: a ward has no setting that lets anyone change it.
     */
    public static Scope scope(int share) {
        return share == SHARE_TEAM_EDIT ? Scope.TEAM : Scope.PERSONAL;
    }

    /** #252: the int saved for a picked Scope: Team lets the owner's team change it; Personal (and Public, never offered) the owner alone. */
    public static int share(Scope scope) {
        return scope == Scope.TEAM ? SHARE_TEAM_EDIT : SHARE_PRIVATE;
    }
    public static final int PRESET_BASE = 0, PRESET_FARM = 1, PRESET_PEACEFUL = 2;

    /** Run states. OFF = redstone says stop; DOWN = buffer ran dry. */
    public static final int RUN = 0, LOW = 1, DOWN = 2, OFF = 3;

    /**
     * The status box state (#101) of a run state: RUN = working (waiting when the server's chunk cap left some chunks
     * out, {@code capped}), LOW = waiting (still paying, buffer falling), DOWN (no power) and OFF (redstone) = stopped.
     */
    public static StatusState statusState(int runState, boolean capped) {
        return switch (runState) {
            case RUN -> capped ? StatusState.WAITING : StatusState.WORKING;
            case LOW -> StatusState.WAITING;
            default -> StatusState.STOPPED;
        };
    }

    /** Lang key start of the screen's status lines. */
    public static final String SUM = "screen.draconicascension.ward_crystal.sum.";

    /**
     * The status line (#101) the screen and Jade show (#138). {@code refused}: chunks the server's load cap
     * ({@code serverCap}) left out; {@code secondsLeft}: buffer time at the current draw; {@code blocked}: mobs blocked a
     * minute. The screen shows its click message over every line but Low power and Ward down.
     */
    public static StatusLine status(int runState, int refused, int serverCap, int secondsLeft, RedstoneControl.Mode redMode,
                                    int warded, int budget, long blocked) {
        StatusState state = statusState(runState, refused > 0);
        return switch (runState) {
            case LOW -> StatusLine.of(state, SUM + "low", NumberFormat.duration(secondsLeft));
            case DOWN -> StatusLine.of(state, SUM + "down");
            // #487: a redstone stop reads as the Control panel says it ("Off (Always off)", "Waiting for redstone (...)")
            case OFF -> RedstoneControl.STANDARD.stopLine(RedstoneControl.STANDARD.code(redMode == null ? RedstoneControl.Mode.ALWAYS_OFF : redMode));
            default -> refused > 0 ? StatusLine.of(state, dev.restjack.draconicascension.ui.Plural.key(SUM + "cap", refused), refused, serverCap) : StatusLine.of(state, SUM + "run", warded, budget, blocked);
        };
    }

    /** Spawn reason classes (the MC enum is mapped in WardEvents). */
    public static final int REASON_NATURAL = 0, REASON_SPAWNER = 1, REASON_OTHER = 2;
    /** Mob groups (from MobCategory). */
    public static final int GROUP_HOSTILE = 0, GROUP_PASSIVE = 1, GROUP_NONE = 2;

    // ---------------------------------------------------------------------------------------------- tuning

    /** Every tunable number. Arrays are per tier (4 entries). Percent surcharges apply per warded chunk. */
    public record Tuning(int[] range, int[] budget, int[] extraLoaded, long perChunk, int passivePct, int tpLeavePct, int tpEnterPct,
                         int tpPlayerPct, int griefPickPct, int griefBlastPct, long ownChunkLoad, long extraChunkLoad, long clearPerChunk,
                         int graceSeconds, int restartPercent, int serverLoadedCap, boolean loadingAllowed, boolean respectClaims,
                         boolean playerLockAllowed, double costMultiplier, boolean allowOverlap) {
        public static final Tuning DEFAULT = new Tuning(new int[]{1, 3, 7, 12}, new int[]{9, 25, 100, 300}, new int[]{0, 2, 6, 12},
                1000, 50, 50, 25, 25, 15, 15, 2000, 20000, 250_000, 30, 25, 64, true, true, true, 1.0, false);

        public long scaled(long op) {
            return Math.round(op * costMultiplier);
        }
    }

    public static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    // ---------------------------------------------------------------------------------------------- chunk keys

    public static long key(int dx, int dz) {
        return ((long) dx << 32) | (dz & 0xFFFFFFFFL);
    }

    public static int dx(long key) {
        return (int) (key >> 32);
    }

    public static int dz(long key) {
        return (int) key;
    }

    /** No chunk: the map's margin, outside the grid. */
    public static final long NO_CELL = Long.MIN_VALUE;

    /**
     * The chunk under a point of the unzoomed map (#111): {@code lx, ly} in map pixels, cells {@code cell} px wide, the
     * grid {@code margin} px in from the map's corner, {@code radius} chunks each way. {@link #NO_CELL} in the margin.
     */
    public static long cellAt(double lx, double ly, int cell, int margin, int radius) {
        int n = 2 * radius + 1;
        int i = (int) Math.floor((lx - margin) / cell), j = (int) Math.floor((ly - margin) / cell);
        if (i < 0 || j < 0 || i >= n || j >= n) return NO_CELL;
        return key(i - radius, j - radius);
    }

    public static boolean inRange(int dx, int dz, int range) {
        return Math.max(Math.abs(dx), Math.abs(dz)) <= range;
    }

    /** Chunks shown on the map: reach plus one ring, so the range square has room around it. */
    public static int viewRadius(int range) {
        return range + 1;
    }

    // ---------------------------------------------------------------------------------------------- painting

    public enum Paint { OK, OUT_OF_RANGE, NO_BUDGET, OTHER_CLAIM, OTHER_WARD, OWN_CHUNK, NOT_WARDED, LOADING_OFF, LOAD_CAP, NO_LOAD_TIER, SERVER_CAP, NO_CHANGE }

    public static Paint canWard(Tuning t, int tier, int dx, int dz, int count, boolean already, boolean otherTeamClaim) {
        return canWard(t, tier, dx, dz, count, already, otherTeamClaim, false);
    }

    /**
     * Can this chunk be added to the ward? {@code count} = chunks warded now (the crystal's own included);
     * {@code otherWard} = another crystal already wards it (refused unless allowOverlap, DA 1.3.0).
     */
    public static Paint canWard(Tuning t, int tier, int dx, int dz, int count, boolean already, boolean otherTeamClaim, boolean otherWard) {
        if (already) return Paint.NO_CHANGE;
        if (!inRange(dx, dz, t.range()[tier])) return Paint.OUT_OF_RANGE;
        if (otherTeamClaim && t.respectClaims()) return Paint.OTHER_CLAIM;
        if (otherWard && !t.allowOverlap()) return Paint.OTHER_WARD;
        if (count >= t.budget()[tier]) return Paint.NO_BUDGET;
        return Paint.OK;
    }

    /** A saved chunk pattern re-applied to a crystal: chunks kept (own chunk first), pattern size, and why the rest was skipped. */
    public record Applied(long[] kept, int total, int outOfReach, int noBudget, int otherWard, int otherClaim) {}

    /**
     * Re-apply a pattern (offsets relative to the crystal's chunk) with the paint rules: own chunk always kept, the rest
     * nearest first, trimmed to reach and budget, skipping chunks another crystal holds or another team claims.
     */
    public static Applied applyPattern(Tuning t, int tier, long[] pattern, LongPredicate otherClaim, LongPredicate otherWard) {
        long own = key(0, 0);
        long[] rest = Arrays.stream(pattern).filter(k -> k != own).distinct().boxed()
                .sorted(Comparator.comparingLong((Long k) -> (long) dx(k) * dx(k) + (long) dz(k) * dz(k)).thenComparingLong(k -> k))
                .mapToLong(Long::longValue).toArray();
        List<Long> kept = new ArrayList<>(List.of(own));
        int reach = 0, budget = 0, ward = 0, claim = 0;
        for (long k : rest) {
            switch (canWard(t, tier, dx(k), dz(k), kept.size(), false, otherClaim.test(k), otherWard.test(k))) {
                case OK -> kept.add(k);
                case OUT_OF_RANGE -> reach++;
                case NO_BUDGET -> budget++;
                case OTHER_WARD -> ward++;
                default -> claim++;
            }
        }
        return new Applied(kept.stream().mapToLong(Long::longValue).toArray(), rest.length + 1, reach, budget, ward, claim);
    }

    public static Paint canUnward(int dx, int dz, boolean warded) {
        if (dx == 0 && dz == 0) return Paint.OWN_CHUNK;
        return warded ? Paint.OK : Paint.NO_CHANGE;
    }

    /** Can this chunk be kept loaded? {@code serverUsed} = loaded chunks counted against the server cap right now. */
    public static Paint canLoad(Tuning t, int tier, int dx, int dz, boolean loadingOn, boolean warded, boolean already, int loadedCount, int serverUsed) {
        if (already) return Paint.NO_CHANGE;
        if (!t.loadingAllowed() || !loadingOn) return Paint.LOADING_OFF;
        if (dx == 0 && dz == 0) return Paint.OWN_CHUNK;
        if (!warded) return Paint.NOT_WARDED;
        if (t.extraLoaded()[tier] <= 0) return Paint.NO_LOAD_TIER;
        if (loadedCount >= t.extraLoaded()[tier]) return Paint.LOAD_CAP;
        if (serverUsed >= t.serverLoadedCap()) return Paint.SERVER_CAP;
        return Paint.OK;
    }

    // ---------------------------------------------------------------------------------------------- presets

    public static int applyPreset(int opts, int preset) {
        int set = switch (preset) {
            case PRESET_FARM -> HOSTILE | TP_LEAVE | GRIEF_PICK | GRIEF_BLAST;
            case PRESET_PEACEFUL -> HOSTILE | PASSIVE | GRIEF_PICK | GRIEF_BLAST;
            default -> HOSTILE | GRIEF_PICK | GRIEF_BLAST;
        };
        return (opts & ~PRESET_MASK) | set;
    }

    /** Same test the mockup uses to light a preset button. */
    public static boolean presetIs(int opts, int listMode, int preset) {
        boolean h = has(opts, HOSTILE), p = has(opts, PASSIVE), s = has(opts, SPAWNERS), gp = has(opts, GRIEF_PICK), gb = has(opts, GRIEF_BLAST),
                tl = has(opts, TP_LEAVE);
        return switch (preset) {
            case PRESET_BASE -> h && !p && listMode == LIST_OFF && !s && gp && gb && !tl;
            case PRESET_FARM -> h && !p && !s && tl && gp && gb;
            default -> h && p && listMode == LIST_OFF && gp && gb;
        };
    }

    public static boolean has(int opts, int flag) {
        return (opts & flag) != 0;
    }

    /** #660: how far past its own box a mob may change blocks (an enderman picks up blocks up to two away). */
    public static final double GRIEF_REACH = 2.0;

    /**
     * #660: the chunks a box from (minX, minZ) to (maxX, maxZ), grown by {@code reach} on every side, touches, as
     * {first chunk x, first chunk z, last chunk x, last chunk z}.
     */
    public static int[] reachChunks(double minX, double minZ, double maxX, double maxZ, double reach) {
        return new int[] {(int) Math.floor(minX - reach) >> 4, (int) Math.floor(minZ - reach) >> 4,
                (int) Math.floor(maxX + reach) >> 4, (int) Math.floor(maxZ + reach) >> 4};
    }

    /** A single option flag the screen may toggle: one bit, positive, not above the highest flag (audit L8: MIN_VALUE has one bit). */
    public static boolean validOpt(int f) {
        return f > 0 && Integer.bitCount(f) == 1 && f <= LAST_OPT;
    }

    // ---------------------------------------------------------------------------------------------- power

    public record Row(String key, String rate, long value) {}

    /** Itemised draw per tick, as the Power page shows it. */
    public static List<Row> costRows(Tuning t, int chunks, int opts, int extraLoaded) {
        return costRows(t, chunks, chunks, opts, extraLoaded);
    }

    /**
     * {@code units}: warded chunks counted for cost, where a chunk two wards share counts 1/2 (overlap splits the cost);
     * {@code chunks} is the plain count shown in the rate column.
     */
    public static List<Row> costRows(Tuning t, int chunks, double units, int opts, int extraLoaded) {
        List<Row> rows = new ArrayList<>();
        long per = t.scaled(t.perChunk());
        // #211: every count row reads "count × price" in the same short numbers ("63 × 1k", "1 × 2k", "2 × 20k")
        rows.add(new Row("chunks", chunks + " × " + NumberFormat.shortNum(per), Math.round(units * per)));
        surcharge(rows, opts, PASSIVE, "passive", t.passivePct(), units, per);
        surcharge(rows, opts, TP_LEAVE, "tp_leave", t.tpLeavePct(), units, per);
        surcharge(rows, opts, TP_ENTER, "tp_enter", t.tpEnterPct(), units, per);
        surcharge(rows, opts, TP_PLAYER, "tp_player", t.tpPlayerPct(), units, per);
        surcharge(rows, opts, GRIEF_PICK, "grief_pick", t.griefPickPct(), units, per);
        surcharge(rows, opts, GRIEF_BLAST, "grief_blast", t.griefBlastPct(), units, per);
        boolean loading = has(opts, LOADING) && t.loadingAllowed();
        if (loading) rows.add(new Row("own_load", "1 × " + NumberFormat.shortNum(t.scaled(t.ownChunkLoad())), t.scaled(t.ownChunkLoad())));
        if (loading && extraLoaded > 0)
            rows.add(new Row("extra_load", extraLoaded + " × " + NumberFormat.shortNum(t.scaled(t.extraChunkLoad())), extraLoaded * t.scaled(t.extraChunkLoad())));
        return rows;
    }

    private static void surcharge(List<Row> rows, int opts, int flag, String key, int pct, double units, long per) {
        if (has(opts, flag) && pct > 0) rows.add(new Row(key, "+" + pct + "%", Math.round(units * per * pct / 100)));
    }

    public static long cost(Tuning t, int chunks, int opts, int extraLoaded) {
        return cost(t, chunks, chunks, opts, extraLoaded);
    }

    public static long cost(Tuning t, int chunks, double units, int opts, int extraLoaded) {
        long total = 0;
        for (Row r : costRows(t, chunks, units, opts, extraLoaded)) total += r.value();
        return total;
    }

    /** One-time price of "clear hostiles on start". */
    public static long clearCost(Tuning t, int chunks) {
        return chunks * t.scaled(t.clearPerChunk());
    }

    /** Grace buffer size: graceSeconds of the current draw (at least one second's worth). */
    public static long bufferFor(Tuning t, long costPerTick) {
        return Math.max(1, costPerTick) * 20L * Math.max(1, t.graceSeconds());
    }

    /**
     * Once a second. {@code stored} is the buffer before paying; the network tops it up between seconds.
     * RUN: buffer (nearly) full, pay. LOW: network fell short (buffer not full), still paying. DOWN: can't pay a second;
     * stays down until the buffer reaches restartPercent. OFF: redstone stop (no pay).
     */
    public static int nextState(Tuning t, int prev, boolean redstoneAllows, long stored, long capacity, long payPerSecond) {
        if (!redstoneAllows) return OFF;
        if (payPerSecond <= 0) return RUN;
        if (prev == DOWN || prev == OFF) {
            if (prev == OFF && stored >= payPerSecond) return stored >= capacity * 98 / 100 ? RUN : LOW;
            return stored * 100 >= capacity * (long) t.restartPercent() && stored >= payPerSecond ? RUN : DOWN;
        }
        if (stored < payPerSecond) return DOWN;
        return stored >= capacity * 98 / 100 ? RUN : LOW;
    }

    public static boolean pays(int state) {
        return state == RUN || state == LOW;
    }

    /** Seconds a ward may sit DOWN or OFF before it lets go of its own chunk's ticket (audit L22: 10 minutes). */
    public static final int OWN_TICKET_GRACE = 600;

    /**
     * Does a loading ward keep its own chunk loaded? Always while it pays; DOWN or OFF only for {@link #OWN_TICKET_GRACE}
     * seconds (time for cable power or the redstone to bring it back), then the ticket goes until the ward is up again.
     */
    public static boolean keepOwnTicket(int state, int secondsStopped) {
        return pays(state) || secondsStopped < OWN_TICKET_GRACE;
    }

    /** Whole seconds of draw left in the buffer. */
    public static int secondsLeft(long stored, long costPerTick) {
        return costPerTick <= 0 ? 0 : (int) Math.min(Integer.MAX_VALUE, stored / (costPerTick * 20));
    }

    /** Vanilla-style comparator: 0 only when empty, 15 only when full. */
    public static int comparator(long stored, long capacity) {
        if (capacity <= 0 || stored <= 0) return 0;
        if (stored >= capacity) return 15;
        return 1 + (int) (14 * (double) stored / capacity);
    }

    public static boolean redstoneAllows(int mode, boolean signal) {
        return dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.runs(mode, signal);
    }

    // ---------------------------------------------------------------------------------------------- filters

    /**
     * Does one ward block this spawn? Bosses ({@code protectedMob}), spawn eggs, breeding, commands and every other
     * reason outside natural / spawner never are; spawners only when SPAWNERS is on; group NONE (misc) never.
     */
    public static boolean blocksSpawn(int opts, int listMode, boolean inList, int group, int reason, boolean protectedMob) {
        if (protectedMob || group == GROUP_NONE) return false;
        if (reason == REASON_OTHER) return false;
        if (reason == REASON_SPAWNER && !has(opts, SPAWNERS)) return false;
        if (listMode == LIST_ALLOW) return !inList;
        if (listMode == LIST_DENY && inList) return true;
        return group == GROUP_HOSTILE ? has(opts, HOSTILE) : has(opts, PASSIVE);
    }

    /** Teleport lock for endermen / shulkers: leaving needs TP_LEAVE at the start, entering TP_ENTER at the target. */
    public static boolean blocksEnderTeleport(int fromOpts, boolean fromWarded, int toOpts, boolean toWarded) {
        if (fromWarded && !toWarded && has(fromOpts, TP_LEAVE)) return true;
        return !fromWarded && toWarded && has(toOpts, TP_ENTER);
    }

    /** Player pearls / chorus: crossing the edge either way, when the ward on that side opted in. */
    public static boolean blocksPlayerTeleport(Tuning t, int fromOpts, boolean fromWarded, int toOpts, boolean toWarded) {
        if (!t.playerLockAllowed() || fromWarded == toWarded) return false;
        return fromWarded ? has(fromOpts, TP_PLAYER) : has(toOpts, TP_PLAYER);
    }

    /** Who may change the ward. Viewing is always allowed. */
    public static boolean canEdit(boolean isOwner, boolean sameTeam, int share, boolean ownerLock) {
        if (isOwner) return true;
        if (ownerLock) return false;
        return share == SHARE_TEAM_EDIT && sameTeam;
    }
}
