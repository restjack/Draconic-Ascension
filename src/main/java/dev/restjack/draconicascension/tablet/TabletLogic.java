package dev.restjack.draconicascension.tablet;

import dev.restjack.draconicascension.pedestal.PedestalLogic;
import dev.restjack.draconicascension.pedestal.PedestalPoint;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Draconic Tablet maths (job 07), with no Minecraft classes so the unit tests can run it: the tier table, why a portal
 * can't open, its cost, where it opens in front of the player, the quick wheel's list and pages, what "home" is, the
 * active check marks and the charge.
 * <p>
 * Words: an <b>active</b> point has the check mark, so it can be opened; the tier sets how many can be active (Drake 1,
 * Wyvern 4, Draconic 16, Chaotic unlimited). Storage is unlimited.
 */
public final class TabletLogic {
    private TabletLogic() {}

    public static final String[] TIER_NAMES = PedestalLogic.TIER_NAMES;
    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3;
    /** What a portal is for: a point, the Back point, Recall home, or a party portal to a point. */
    public static final int NORMAL = 0, BACK = 1, RECALL = 2, PARTY = 3;
    /** Points on one quick wheel page. */
    public static final int WHEEL_PAGE = 8;
    /** Longest point name (as the pedestal's). */
    public static final int NAME_MAX = 32;

    /** Every number the {@code [tablet]} config sets. Arrays are per tier (4). */
    public record Tuning(int[] activePoints, int[] portalsAtOnce, long[] capacity, boolean[] crossDimension, boolean[] recallHome,
                         boolean[] partyPortal, boolean enabled, int cooldownTicks, int openTicks, int partyOpenTicks,
                         double partyCostMultiplier, int portalWidth, int portalHeight, int partyWidth, int partyHeight,
                         int portalDistance, int receivePerTickDivisor, int maxPoints, int autoSyncMinTicks) {
        public static final Tuning DEFAULT = new Tuning(
                new int[]{1, 4, 16, 0}, new int[]{1, 1, 2, 3},
                new long[]{2_000_000L, 8_000_000L, 32_000_000L, 128_000_000L},
                new boolean[]{false, false, true, true}, new boolean[]{false, false, true, true}, new boolean[]{false, false, false, true},
                true, 300, 200, 400, 2.0, 1, 2, 2, 3, 2, 20, 0, 40);
    }

    public static int tier(int t) {
        return PedestalLogic.tier(t);
    }

    /** How many points may be active at this tier; 0 = unlimited. */
    public static int activeMax(Tuning t, int tier) {
        return Math.max(0, t.activePoints()[tier(tier)]);
    }

    public static int portalsAtOnce(Tuning t, int tier) {
        return Math.max(1, t.portalsAtOnce()[tier(tier)]);
    }

    public static long capacity(Tuning t, int tier) {
        return Math.max(1, t.capacity()[tier(tier)]);
    }

    public static boolean crossDim(Tuning t, int tier) {
        return t.crossDimension()[tier(tier)];
    }

    public static boolean recall(Tuning t, int tier) {
        return t.recallHome()[tier(tier)];
    }

    public static boolean party(Tuning t, int tier) {
        return t.partyPortal()[tier(tier)];
    }

    // ------------------------------------------------------------------ refusals and cost

    /**
     * Why a portal can't open, or null when it can. Checked in this order: {@code not_active} (a point without the
     * check mark; Back and Recall home don't need one), {@code no_cross_dim}, {@code cooldown}, {@code max_open},
     * {@code low_charge}, {@code no_recall} (below Draconic), {@code no_party} (below Chaotic).
     */
    public static String why(Tuning t, int tier, int kind, boolean active, boolean cross, long cooldownLeft, int openNow, long stored, long cost) {
        if ((kind == NORMAL || kind == PARTY) && !active) return "not_active";
        if (cross && !crossDim(t, tier)) return "no_cross_dim";
        if (cooldownLeft > 0) return "cooldown";
        if (openNow >= portalsAtOnce(t, tier)) return "max_open";
        if (stored < cost) return "low_charge";
        if (kind == RECALL && !recall(t, tier)) return "no_recall";
        if (kind == PARTY && !party(t, tier)) return "no_party";
        return null;
    }

    /** OP to open: the pedestal's opening cost (base + per block, x4 to another dimension), x2 for a party portal. */
    public static long cost(PedestalLogic.Tuning pedestal, Tuning t, long distance, boolean cross, boolean party) {
        long base = PedestalLogic.openCost(pedestal, distance, cross);
        if (!party) return base;
        double c = base * Math.max(1.0, t.partyCostMultiplier());
        return (long) Math.min(Long.MAX_VALUE / 2, Math.ceil(c));
    }

    /** Ticks a portal of this kind stays open. */
    public static int openTicks(Tuning t, boolean party) {
        return Math.max(20, party ? t.partyOpenTicks() : t.openTicks());
    }

    // ------------------------------------------------------------------ where a portal opens

    /**
     * One place a portal could stand: its cells as (dx, dy, dz) offsets from the player's feet block, bottom row first,
     * left to right; {@code spansX}: the plane runs along X (it faces north / south).
     */
    public record Placement(int[][] cells, int width, boolean spansX) {}

    /**
     * The candidate places for a portal {@code width} x {@code height} in front of a player facing (fx, fz) (a unit
     * horizontal vector), facing them, at feet level. In order: {@code dist} in front, {@code dist + 1} in front, then
     * {@code dist} in front shifted 2 to the left, 2 to the right, then {@code dist + 1} in front shifted left, right.
     * Right is the facing turned clockwise seen from above (north -> east), as {@link PedestalLogic#toWorld}.
     */
    public static List<Placement> placements(int fx, int fz, int dist, int width, int height) {
        int d = Math.max(1, dist), w = Math.max(1, width), h = Math.max(1, height);
        int[][] order = {{d, 0}, {d + 1, 0}, {d, -2}, {d, 2}, {d + 1, -2}, {d + 1, 2}};
        int start = -((w - 1) / 2);
        List<Placement> out = new ArrayList<>();
        for (int[] o : order) {
            int[][] cells = new int[w * h][];
            for (int y = 0; y < h; y++)
                for (int i = 0; i < w; i++) {
                    int[] xz = PedestalLogic.toWorld(o[1] + start + i, o[0], fx, fz);
                    cells[y * w + i] = new int[]{xz[0], y, xz[1]};
                }
            out.add(new Placement(cells, w, fz != 0));
        }
        return out;
    }

    // ------------------------------------------------------------------ the quick wheel

    /** The points the wheel shows: the favourites among {@code active} (in that order), or every active one when none is a favourite. */
    public static <T> List<T> wheelList(List<T> active, Predicate<T> fav) {
        List<T> favs = new ArrayList<>();
        for (T p : active) if (fav.test(p)) favs.add(p);
        return favs.isEmpty() ? new ArrayList<>(active) : favs;
    }

    /** How many wheel pages {@code n} points make (at least 1). */
    public static int wheelPages(int n) {
        return Math.max(1, (n + WHEEL_PAGE - 1) / WHEEL_PAGE);
    }

    /** Page {@code page} (wrapped round) of the wheel list. */
    public static <T> List<T> wheelPage(List<T> list, int page) {
        int pages = wheelPages(list.size());
        int pg = Math.floorMod(page, pages);
        int from = pg * WHEEL_PAGE;
        return from >= list.size() ? List.of() : list.subList(from, Math.min(list.size(), from + WHEEL_PAGE));
    }

    // ------------------------------------------------------------------ home

    public static final int HOME_NONE = 0, HOME_POINT = 1, HOME_PEDESTAL = 2;

    /** What Recall home goes to: the point marked home, else the linked pedestal's front, else nothing. */
    public static int homeTarget(boolean hasHomePoint, boolean hasLinkedPedestal) {
        if (hasHomePoint) return HOME_POINT;
        if (hasLinkedPedestal) return HOME_PEDESTAL;
        return HOME_NONE;
    }

    // ------------------------------------------------------------------ active check marks

    /**
     * Ticks or unticks a point. Returns null when done, or {@code active_full} when the tier's limit ({@code max}, 0 =
     * unlimited) is reached. Points above an old limit (after a tier change) stay; only adding is refused.
     */
    public static String toggleActive(List<UUID> active, UUID id, int max) {
        if (active.remove(id)) return null;
        if (max > 0 && active.size() >= max) return "active_full";
        active.add(id);
        return null;
    }

    /** Is there room for one more active point? */
    public static boolean roomToActivate(int activeCount, int max) {
        return max <= 0 || activeCount < max;
    }

    /** A new point's name from the biome, made unique in the list ("Birch Forest", "Birch Forest 2"...). */
    public static String captureName(String biome, List<PedestalPoint> list) {
        return PedestalPoint.uniqueName(list, biome == null || biome.isBlank() ? "Point" : biome);
    }

    // ------------------------------------------------------------------ charge

    /** OP taken in by one receive: no more than {@code rate} per call and the room left. Never negative. */
    public static long receive(long stored, long capacity, long rate, long offered) {
        long room = Math.max(0, capacity - Math.max(0, stored));
        return Math.max(0, Math.min(Math.min(room, Math.max(0, rate)), Math.max(0, offered)));
    }

    /** The receive rate: capacity / divisor per tick (at least 1). */
    public static long receiveRate(long capacity, int divisor) {
        return Math.max(1, capacity / Math.max(1, divisor));
    }

    /** Stored OP after spending {@code op}, or -1 when there is not enough (nothing is taken then). */
    public static long afterSpend(long stored, long op) {
        if (op <= 0) return Math.max(0, stored);
        return stored < op ? -1 : stored - op;
    }

    /** Seconds (rounded up) of a cooldown of {@code ticks}. */
    public static long seconds(long ticks) {
        return ticks <= 0 ? 0 : (ticks + 19) / 20;
    }
}
