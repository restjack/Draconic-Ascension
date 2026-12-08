package dev.restjack.draconicascension.pedestal;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.RedstoneOutput;
import dev.restjack.draconicascension.ui.StatusLine;
import dev.restjack.draconicascension.ui.StatusState;

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;

/**
 * Portal Pedestal maths, with no Minecraft classes so the unit tests can run it: tiers, the portal spots
 * around the pedestal, opening costs, access, the blocked rule, the landing search, redstone and comparator values.
 * <p>
 * Spots stand on a circle of {@code ringRadius} (3) around the pedestal (job 14, "Riftglass"): spot i at 360·i/n degrees,
 * clockwise from the front, its pane along the circle and facing the pedestal. The trigger cells under a pane are every
 * grid cell its centre line crosses. When panes would share a cell, the fallback chain trims them, then makes them one
 * cell narrower, then uses the old square ring (the middle 5 cells of each side). Offsets use the pedestal's own frame:
 * {@code r} to its right, {@code f} out of its front.
 */
public final class PedestalLogic {
    private PedestalLogic() {}

    /** Lang prefix of the pedestal screen's words. */
    private static final String SCREEN = "screen.draconicascension.dislocator_pedestal.";

    /**
     * The status box line (#101) of the pedestal screen and wheel: locked (stopped), no points (waiting), a portal open
     * (working), loading (waiting), too little power for any point (stopped), the next opening in N s (waiting), or
     * ready (working). {@code bestEta}: seconds until the cheapest point can open, -1 never, {@link Long#MAX_VALUE} no
     * point to check.
     */
    public static StatusLine summary(boolean canUse, String owner, int points, boolean open, boolean loading, long bestEta) {
        if (!canUse) return StatusLine.of(StatusState.STOPPED, SCREEN + "locked", owner);
        if (points == 0) return StatusLine.of(StatusState.WAITING, SCREEN + "sum.no_points");
        if (open) return StatusLine.of(StatusState.WORKING, SCREEN + "sum.open");
        if (loading) return StatusLine.of(StatusState.WAITING, SCREEN + "sum.loading");
        if (bestEta < 0) return StatusLine.of(StatusState.STOPPED, SCREEN + "eta.never");
        if (bestEta > 0 && bestEta < Long.MAX_VALUE) return StatusLine.of(StatusState.WAITING, SCREEN + "eta.wait", NumberFormat.duration(bestEta));
        return StatusLine.of(StatusState.WORKING, SCREEN + "sum.idle");
    }

    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3;
    /** Use access: owner only, owner's team (default), anyone. */
    public static final int PRIVATE = 0, TEAM = 1, PUBLIC = 2;
    public static final String[] ACCESS_KEYS = {"private", "team", "public"};
    /** Cells on each side of the ring that may hold a portal (the middle 5, -2..2). */
    public static final int SIDE_CELLS = 5;
    /** Most spots any config may ask for: 4 sides x 5 one-wide cells. */
    public static final int MAX_SPOTS = 4 * SIDE_CELLS;
    /** A point added with "Add this pedestal" lands this many blocks in front of that pedestal, facing it. */
    public static final int PEDESTAL_POINT_DISTANCE = 2;

    /** Every number the config sets. Arrays are per tier (4). */
    public record Tuning(int[] spots, int[] width, int height, int ringRadius, boolean[] crossDimension, int[] openTicks,
                         long holdOpenPerTick, long openingCost, long perBlock, double crossDimMultiplier,
                         long buffer, long capacitorFeed, long riftFeed,
                         int loadTimeout, int landingSearchRadius, int maxSafeFall, int ticketRadius, int ticketLinger,
                         boolean bringPets, int petRadius, int leashRadius, boolean allowMobs, int arrivalCooldown,
                         boolean respectWards, boolean respectFtbClaims, int defaultAccess, int maxPoints) {
        public static final Tuning DEFAULT = new Tuning(
                new int[]{1, 4, 8, 10}, new int[]{3, 3, 2, 1}, 3, 3, new boolean[]{false, false, true, true}, new int[]{200, 200, 200, 200},
                20_000, 50_000, 25, 4.0,
                10_000_000, 256_000, 256_000,
                200, 4, 3, 1, 100,
                true, 16, 10, false, 60,
                true, true, TEAM, 500);
    }

    public static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    public static int tier(int t) {
        return clamp(t, DRAKE, CHAOTIC);
    }

    // ------------------------------------------------------------------ spots

    /**
     * One portal spot. {@code cells}: the bottom row of trigger cells as (r, f) offsets from the pedestal, from the
     * viewer's left to right as seen from the pedestal. {@code yaw}: degrees clockwise from the pedestal's front to the
     * pane's centre (the pane faces back along it). {@code centreR}, {@code centreF}: the pane's centre line.
     * {@code paneWidthPx}: the pane's width after the end trim. {@code lead}: the bottom-row cell that draws the pane.
     */
    public record Spot(int index, int[][] cells, double yaw, double centreR, double centreF, int paneWidthPx, int[] lead) {
        /** The cell that holds the pane's centre (for messages and the two-way landing). */
        public int[] middle() {
            return lead;
        }
    }

    /** The end trim tries 1 px first, then up to this many. */
    public static final int MAX_TRIM_PX = 4;

    /**
     * The circle layout (job 14): {@code spots} panes {@code width} blocks wide on a circle of {@code radius}. Falls
     * back as decided: trim 1 to 4 px, then one cell narrower (trim 1 to 4 again), then the square ring.
     */
    public static List<Spot> ringLayout(int spots, int width, int radius) {
        int n = clamp(spots, 1, MAX_SPOTS), w = Math.max(1, width);
        for (int ww = w; ww >= Math.max(1, w - 1); ww--)
            for (int trim = 1; trim <= MAX_TRIM_PX; trim++) {
                List<Spot> s = circle(n, ww, radius, trim);
                if (s != null) return s;
            }
        return layout(n, w, radius);
    }

    /** True when {@link #ringLayout} had to use the square ring for these numbers. */
    public static boolean fallsBackToSquare(int spots, int width, int radius) {
        int n = clamp(spots, 1, MAX_SPOTS), w = Math.max(1, width);
        for (int ww = w; ww >= Math.max(1, w - 1); ww--)
            for (int trim = 1; trim <= MAX_TRIM_PX; trim++) if (circle(n, ww, radius, trim) != null) return false;
        return true;
    }

    /**
     * The circle with one trim, or null when two spots share a cell or a cell lands in the pedestal's 3x3. Spot i sits
     * at a = 360·i/n clockwise from the front: centre R·(sin a, cos a), tangent (cos a, -sin a).
     */
    static List<Spot> circle(int n, int w, int radius, int trimPx) {
        int widthPx = w * 16 - 2 * trimPx;
        if (widthPx <= 0) return null;
        double half = widthPx / 32.0;
        List<Spot> out = new ArrayList<>();
        java.util.Set<Long> taken = new java.util.HashSet<>();
        for (int i = 0; i < n; i++) {
            double a = 360.0 * i / n, rad = Math.toRadians(a);
            double sin = Math.sin(rad), cos = Math.cos(rad);
            double cr = radius * sin, cf = radius * cos;
            int[][] cells = supercover(cr, cf, cos, -sin, half);
            for (int[] c : cells) {
                if (Math.abs(c[0]) <= 1 && Math.abs(c[1]) <= 1) return null;
                if (!taken.add(key(c[0], c[1]))) return null;
            }
            out.add(new Spot(i, cells, a, cr, cf, widthPx, new int[]{cellOf(cr), cellOf(cf)}));
        }
        return out;
    }

    /** The grid cell (cells are centred on whole numbers) that holds a coordinate: floor(x + 0.5), as JS's Math.round. */
    public static int cellOf(double x) {
        return (int) Math.floor(x + 0.5);
    }

    private static long key(int r, int f) {
        return (long) r << 32 | (f & 0xFFFFFFFFL);
    }

    /**
     * Every cell the segment centre ± tangent·half passes over, in order from -half to +half: sampled every 1/64 block,
     * both ends and the centre included.
     */
    static int[][] supercover(double cr, double cf, double tr, double tf, double half) {
        int steps = 2 * (int) Math.ceil(half * 64);
        java.util.LinkedHashMap<Long, int[]> cells = new java.util.LinkedHashMap<>();
        for (int k = 0; k <= steps; k++) {
            double t = -half + 2 * half * k / steps;
            int r = cellOf(cr + t * tr), f = cellOf(cf + t * tf);
            cells.putIfAbsent(key(r, f), new int[]{r, f});
        }
        return cells.values().toArray(new int[0][]);
    }

    /** How many spots each ring side gets, front first and then clockwise (front, right, back, left). */
    public static int[] perSide(int spots) {
        int n = clamp(spots, 1, MAX_SPOTS);
        int[] out = new int[4];
        for (int s = 0; s < 4; s++) out[s] = n / 4;
        // leftovers go to front and back first, then right: 1 = front; 2 = front + back; 3 = front + back + right
        int[] order = {0, 2, 1, 3};
        for (int k = 0; k < n % 4; k++) out[order[k]]++;
        return out;
    }

    /**
     * Where k spots of width w sit on one side, as the first cell (-2..2) of each. Gaps of one cell between them when
     * they fit, centred; else packed together, centred; the width shrinks when even that does not fit.
     */
    public static int[] sideStarts(int k, int w) {
        if (k <= 0) return new int[0];
        int width = Math.max(1, Math.min(w, SIDE_CELLS / k));
        int gap = k * width + (k - 1) <= SIDE_CELLS ? 1 : 0;
        int total = k * width + (k - 1) * gap;
        int start = -2 + (SIDE_CELLS - total) / 2;
        int[] out = new int[k];
        for (int i = 0; i < k; i++) out[i] = start + i * (width + gap);
        return out;
    }

    /** Width each spot really gets on a side with k spots (the config width, shrunk to fit). */
    public static int sideWidth(int k, int w) {
        return k <= 0 ? 0 : Math.max(1, Math.min(w, SIDE_CELLS / k));
    }

    /**
     * The square ring (the fallback since job 14): {@code spots} portals {@code width} wide at distance {@code radius}.
     * Spot 0 is in the middle of the front side; numbering goes clockwise seen from above. Cells are (r, f). Panes stand
     * on the cells' centre line, 1 px in from each end.
     */
    public static List<Spot> layout(int spots, int width, int radius) {
        int[] side = perSide(spots);
        List<Spot> out = new ArrayList<>();
        for (int s = 0; s < 4; s++) {
            int k = side[s], w = sideWidth(k, width);
            for (int start : sideStarts(k, w)) {
                int[][] cells = new int[w][];
                double cr = 0, cf = 0;
                for (int i = 0; i < w; i++) {
                    cells[i] = sideCell(s, start + i, radius);
                    cr += cells[i][0];
                    cf += cells[i][1];
                }
                out.add(new Spot(out.size(), cells, 90.0 * s, cr / w, cf / w, w * 16 - 2, cells[w / 2]));
            }
        }
        return out;
    }

    /** Cell {@code along} (-2..2, left to right as seen from the pedestal looking out) on ring side {@code side}. */
    static int[] sideCell(int side, int along, int radius) {
        return switch (side) {
            case 0 -> new int[]{along, radius};    // front: f = +R, r runs left to right
            case 1 -> new int[]{radius, -along};   // right: r = +R, looking out its right is backwards
            case 2 -> new int[]{-along, -radius};  // back
            default -> new int[]{-radius, along};  // left
        };
    }

    /** The "One portal" spot: one cell right in front of the pedestal, a 14 px pane parallel to the front face. */
    public static Spot onePortal() {
        return new Spot(0, new int[][]{{0, 1}}, 0, 0, 1, 14, new int[]{0, 1});
    }

    /** Layout for a tier with the config's numbers (or the single portal). */
    public static List<Spot> spots(Tuning t, int tier, boolean one) {
        if (one) return List.of(onePortal());
        int ti = tier(tier);
        return ringLayout(t.spots()[ti], t.width()[ti], t.ringRadius());
    }

    /**
     * (r, f) to world (dx, dz) for a pedestal facing (fx, fz) (a unit horizontal vector). Right is the front turned
     * clockwise seen from above: north -> east.
     */
    public static int[] toWorld(int r, int f, int fx, int fz) {
        int rx = -fz, rz = fx;
        return new int[]{r * rx + f * fx, r * rz + f * fz};
    }

    /** {@link #toWorld(int, int, int, int)} for points (a pane's centre). */
    public static double[] toWorld(double r, double f, int fx, int fz) {
        int rx = -fz, rz = fx;
        return new double[]{r * rx + f * fx, r * rz + f * fz};
    }

    // ------------------------------------------------------------------ power

    /** The orb's power states (job 14): filling, low, not linked. */
    public static final int FILLING = 0, LOW = 1, NOT_LINKED = 2;

    /**
     * Not linked: no crystal link, no Rift channel, nothing in the Battery slot and no cable feeding it ({@link #cableFed},
     * #124). Low: less stored than the base opening cost. Otherwise filling.
     */
    public static int powerState(boolean crystalLinked, boolean riftChannel, boolean battery, boolean cable, long stored, long openingCost) {
        if (!crystalLinked && !riftChannel && !battery && !cable) return NOT_LINKED;
        return stored < openingCost ? LOW : FILLING;
    }

    /** How long a cable's last OP keeps the orb lit (5 s, the Power page's average). */
    public static final long CABLE_TICKS = 100;

    /**
     * #124: do cables count as a power source for the orb? Yes when OP came in from outside (cables) within the last
     * {@link #CABLE_TICKS}, or when it came at all since the pedestal loaded and the buffer is full now (a full buffer
     * takes nothing, so the cable can't show itself). {@code ticksSinceCable}: -1 when no cable OP came yet.
     */
    public static boolean cableFed(long ticksSinceCable, boolean full) {
        return ticksSinceCable >= 0 && (ticksSinceCable <= CABLE_TICKS || full);
    }


    /** Whole blocks between two points, rounded up (coordinates as they are, also across dimensions). */
    public static long distance(double x0, double y0, double z0, double x1, double y1, double z1) {
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        return (long) Math.ceil(Math.sqrt(dx * dx + dy * dy + dz * dz));
    }

    /** OP to open one portal: base + per block, times the multiplier to another dimension. Never negative. */
    public static long openCost(Tuning t, long distance, boolean crossDim) {
        double c = t.openingCost() + (double) t.perBlock() * Math.max(0, distance);
        if (crossDim) c *= t.crossDimMultiplier();
        return (long) Math.min(Long.MAX_VALUE / 2, Math.max(0, Math.ceil(c)));
    }

    /** May this tier open a portal to another dimension? */
    public static boolean crossDimAllowed(Tuning t, int tier) {
        return t.crossDimension()[tier(tier)];
    }

    /**
     * Seconds until {@code cost} is affordable from {@code stored} with {@code avgInPerTick} coming in. 0 = now;
     * -1 = never at the current input (nothing coming in, or more than the buffer can hold).
     */
    public static long secondsUntil(long cost, long stored, double avgInPerTick, long capacity) {
        if (stored >= cost) return 0;
        if (cost > capacity || avgInPerTick <= 0) return -1;
        return (long) Math.ceil((cost - stored) / avgInPerTick / 20.0);
    }

    /** The hold-open warning: ticks of no power before the portal closes. */
    public static final int HOLD_WARNING_TICKS = 60;

    /**
     * One tick of a held-open portal. Returns the new count of unpaid ticks: 0 when paid, +1 when the buffer could not
     * pay; the portal closes once it reaches {@link #HOLD_WARNING_TICKS}.
     */
    public static int holdStep(int unpaidTicks, boolean paid) {
        return paid ? 0 : unpaidTicks + 1;
    }

    public static boolean holdExpired(int unpaidTicks) {
        return unpaidTicks >= HOLD_WARNING_TICKS;
    }

    // ------------------------------------------------------------------ access and rules

    /** May a player walk through / open this pedestal's portals? */
    public static boolean mayUse(int access, boolean isOwner, boolean sameTeam) {
        // issue #14: the shared scopes (PRIVATE is Personal); ops are let in by PedestalTile.mayUse
        return dev.restjack.draconicascension.team.TeamRules.allows(dev.restjack.draconicascension.team.TeamRules.Scope.of(clamp(access, PRIVATE, PUBLIC)), false, isOwner, sameTeam);
    }

    /**
     * The blocked rule: no portal into a chunk claimed by another team, or into a ward with the player-teleport lock
     * whose owner is not on the opener's team. Each half can be switched off in the config.
     */
    public static boolean blocked(boolean respectClaims, boolean claimedByOtherTeam, boolean respectWards, boolean foreignWardLock) {
        return respectClaims && claimedByOtherTeam || respectWards && foreignWardLock;
    }

    /**
     * M1 (the owner, 2026-12-04): whose rights the claim and ward check at the landing uses. A walker the pedestal lets in
     * (both pedestals for a return portal) is checked with the pedestal owner's rights, so a friend on the access list
     * may walk into the owner's claimed base; anyone else (and an unowned pedestal) is checked as themselves.
     */
    public static java.util.UUID rightsHolder(boolean allowed, java.util.UUID owner, java.util.UUID walker) {
        return allowed && owner != null ? owner : walker;
    }

    /**
     * Does a claim by {@code claimTeam} keep {@code subject} out? Not when it is the subject's own (personal or party)
     * team, or when that team lists the subject as an FTB ally. An unclaimed chunk ({@code null}) never does.
     */
    public static boolean claimBlocks(java.util.UUID claimTeam, java.util.UUID subject, java.util.UUID subjectTeam, boolean subjectAllied) {
        if (claimTeam == null) return false;
        return !claimTeam.equals(subject) && !claimTeam.equals(subjectTeam) && !subjectAllied;
    }

    /**
     * M1: may this walker go through a portal now? Needs this pedestal's access and no claim or ward lock at the
     * landing ({@code blocked}, checked with {@link #rightsHolder}'s rights); a return portal also needs its origin
     * pedestal loaded and that pedestal's access.
     */
    public static boolean mayWalk(boolean ret, boolean farMayUse, boolean originLoaded, boolean originMayUse, boolean blocked) {
        if (!farMayUse || blocked) return false;
        return !ret || originLoaded && originMayUse;
    }

    /** Audit L27: a broken pedestal's saved entry is kept this long, then dropped. */
    public static final int PRUNE_DAYS = 90;

    /** The break time to keep: a placed pedestal has none; an unplaced one from before 1.8.0 (0) gets {@code now}. */
    public static long stampBroken(boolean placed, long brokenAt, long now) {
        if (placed) return 0;
        return brokenAt > 0 ? brokenAt : now;
    }

    /** Is this broken pedestal's entry old enough to drop? Never while placed or unstamped. */
    public static boolean pruneBroken(boolean placed, long brokenAt, long now) {
        return !placed && brokenAt > 0 && now - brokenAt > PRUNE_DAYS * 86_400_000L;
    }

    /** Audit L17: OP given back when a portal closes: all it paid while still loading, nothing once it opened. */
    public static long closeRefund(boolean loading, long paid) {
        return loading ? Math.max(0, paid) : 0;
    }

    /**
     * Audit L17: the buffer as saved: what is stored plus what loading portals paid (they are gone after an unload or a
     * restart, and their refund would land after the save). Never overflows.
     */
    public static long savedEnergy(long stored, long[] loadingPaid) {
        long e = Math.max(0, stored);
        for (long p : loadingPaid) {
            if (p <= 0) continue;
            e = e > Long.MAX_VALUE - p ? Long.MAX_VALUE : e + p;
        }
        return e;
    }

    /** The pedestal's own redstone output option (#148): "On while a portal is loading or open". */
    public static final RedstoneOutput.Option ON_WHILE_PORTAL = RedstoneOutput.own("on_while_portal",
            "screen.draconicascension.dislocator_pedestal.red.on_portal", "screen.draconicascension.dislocator_pedestal.red.on_portal.info", false);
    /**
     * The pedestal's redstone output table (#148). It has nothing to set: it always gives {@link #OUTPUT_NOW}. Not saved,
     * so no migration; a setting later would save these ints (0 Off, 1 On while a portal is loading or open).
     */
    public static final RedstoneOutput OUTPUT = new RedstoneOutput(RedstoneOutput.OFF, ON_WHILE_PORTAL);
    /** The option the pedestal always gives. */
    public static final RedstoneOutput.Option OUTPUT_NOW = ON_WHILE_PORTAL;

    /** Redstone out of the pedestal: 15 while any portal is loading or open. */
    public static int redstone(boolean anyLoading, boolean anyOpen) {
        return RedstoneOutput.on(anyLoading || anyOpen);
    }

    /** Comparator: 15 with a portal open, 8 while one is loading, else 0. */
    public static int comparator(boolean anyLoading, boolean anyOpen) {
        return anyOpen ? 15 : anyLoading ? 8 : 0;
    }

    // ------------------------------------------------------------------ Back point (job 06)

    /**
     * Where a Back portal opens: in One portal mode the single portal (0) when it is free; otherwise the first free spot.
     * {@code busy[i]}: spot i already shows a portal. Returns -1 when every spot is busy.
     */
    public static int backSpot(boolean one, boolean[] busy) {
        if (one) return busy.length > 0 && !busy[0] ? 0 : -1;
        for (int i = 0; i < busy.length; i++) if (!busy[i]) return i;
        return -1;
    }

    /** Pets and leashed mobs go along only when the server allows it and this pedestal's toggle is on. */
    public static boolean petsGo(boolean serverAllows, boolean pedestalAllows) {
        return serverAllows && pedestalAllows;
    }

    /** Is a Back point worth saving: set, and not where the player is standing right now (same block). */
    public static boolean backUseful(boolean has, String backDim, int bx, int by, int bz, String hereDim, int x, int y, int z) {
        return has && !(backDim.equals(hereDim) && bx == x && by == y && bz == z);
    }

    /** Can one more point be stored? {@code max} 0 = unlimited. */
    // ------------------------------------------------------------------ chunk caps (audit M7)

    /** Defaults for the config keys maxLoadedChunksServer and maxLoadedChunksPerPlayer (one full Chaotic pedestal: 10 portals at radius 1). */
    public static final int MAX_CHUNKS_SERVER = 256, MAX_CHUNKS_PER_PLAYER = 90;

    /** Chunks one portal ticket loads: (2r+1)^2, so radius 1 is 3x3 = 9. */
    public static int chunksFor(int ticketRadius) {
        int side = 2 * Math.max(0, ticketRadius) + 1;
        return side * side;
    }

    /**
     * May a new portal load {@code adding} more chunks? Null when it may, else "chunk_cap". {@code ownerNow} and
     * {@code serverNow} count every ticket held now, lingering ones included. A cap of 0 means no cap.
     */
    public static String chunkCap(long ownerNow, long serverNow, int adding, int maxPerPlayer, int maxServer) {
        if (adding <= 0) return null;
        if (maxPerPlayer > 0 && ownerNow + adding > maxPerPlayer) return "chunk_cap";
        if (maxServer > 0 && serverNow + adding > maxServer) return "chunk_cap";
        return null;
    }

    public static boolean roomForPoint(int count, int max) {
        return max <= 0 || count < max;
    }

    // ------------------------------------------------------------------ landing

    /** What the landing search may ask about the world, at offsets from the point's block. */
    public interface Cells {
        /** A player can stand in this cell: no collision, no fluid, nothing that hurts. */
        boolean open(int dx, int dy, int dz);

        /** This cell is something safe to stand on (sturdy top, not magma, not a campfire...). */
        boolean floor(int dx, int dy, int dz);
    }

    /**
     * The nearest safe place to arrive near a point: feet and head cells open, and a floor at most {@code maxFall}
     * blocks below the feet (the player drops onto it). Columns are tried nearest first (within {@code radius}), and in
     * each column the point's height first, then 1 up, 1 down, 2 up... Returns the feet cell offset, or null.
     */
    public static int[] findLanding(Cells c, int radius, int maxFall) {
        int r = Math.max(0, radius);
        List<int[]> columns = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) columns.add(new int[]{dx, dz});
        columns.sort((a, b) -> Integer.compare(a[0] * a[0] + a[1] * a[1], b[0] * b[0] + b[1] * b[1]));
        for (int[] col : columns) {
            for (int step = 0; step <= 2 * r; step++) {
                int dy = step % 2 == 1 ? (step + 1) / 2 : -step / 2;
                int[] hit = landAt(c, col[0], dy, col[1], maxFall);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    /** Audit L19: a landing (feet cell 0,0,0) is still good: feet and head open, a floor right below. */
    public static boolean landingOk(Cells c) {
        return c.open(0, 0, 0) && c.open(0, 1, 0) && c.floor(0, -1, 0);
    }

    /** Standing (or dropping at most maxFall) from feet cell (dx, dy, dz). */
    static int[] landAt(Cells c, int dx, int dy, int dz, int maxFall) {
        if (!c.open(dx, dy, dz) || !c.open(dx, dy + 1, dz)) return null;
        for (int k = 1; k <= Math.max(0, maxFall) + 1; k++) {
            int y = dy - k;
            if (c.floor(dx, y, dz)) return new int[]{dx, y + 1, dz};
            if (!c.open(dx, y, dz)) return null;
        }
        return null;
    }

    // ------------------------------------------------------------------ text

    // ------------------------------------------------------------------ tuning as JSON (TuningSync)

    private static final Gson GSON = new Gson();

    /**
     * A tuning record (pedestal, tablet or chaos crop) as JSON, one key per record field. The server sends this to the
     * client so tooltips show the server's numbers (the configs are COMMON, which NeoForge doesn't sync).
     */
    public static JsonObject tuningToJson(Record tuning) {
        JsonObject o = new JsonObject();
        try {
            for (RecordComponent c : tuning.getClass().getRecordComponents())
                o.add(c.getName(), GSON.toJsonTree(c.getAccessor().invoke(tuning), c.getType()));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return o;
    }

    /**
     * Reads {@link #tuningToJson} back. A field the JSON lacks, or can't be read, keeps {@code fallback}'s value, so an
     * older or newer server never breaks the client. Returns {@code fallback} when nothing can be built.
     */
    public static <T extends Record> T tuningFromJson(JsonObject json, Class<T> type, T fallback) {
        try {
            RecordComponent[] cs = type.getRecordComponents();
            Object[] args = new Object[cs.length];
            Class<?>[] types = new Class<?>[cs.length];
            for (int i = 0; i < cs.length; i++) {
                types[i] = cs[i].getType();
                Object v = cs[i].getAccessor().invoke(fallback);
                if (json != null && json.has(cs[i].getName())) {
                    try {
                        Object read = GSON.fromJson(json.get(cs[i].getName()), types[i]);
                        if (read != null && sameLength(read, v)) v = read;
                    } catch (RuntimeException ignored) {
                        // keep the fallback's value
                    }
                }
                args[i] = v;
            }
            return type.getDeclaredConstructor(types).newInstance(args);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return fallback;
        }
    }

    /** Per-tier arrays must keep their length (4), or a tier lookup would fail. */
    private static boolean sameLength(Object read, Object fallback) {
        return !read.getClass().isArray() || java.lang.reflect.Array.getLength(read) == java.lang.reflect.Array.getLength(fallback);
    }
}
