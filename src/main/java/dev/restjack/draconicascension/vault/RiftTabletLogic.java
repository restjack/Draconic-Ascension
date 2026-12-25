package dev.restjack.draconicascension.vault;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Vault Tablet and Vault Terminal rules (job 19, part 2), no Minecraft types so they can be unit-tested.
 * <p>
 * The owner, 2026-12-05: four tablet tiers (Drake / Wyvern / Draconic / Chaotic) pair 3 / 6 / 12 / 24 vault channels and hold
 * 2M / 8M / 32M / 128M OP. Pairing is free; a remote open costs 20,000 OP, x4 into another dimension. Reach: Drake
 * 256 blocks, Wyvern 1,024, Draconic the whole dimension, Chaotic any dimension. A Remote Range card on the channel lets
 * any tablet reach it from anywhere. The Vault Terminal runs on cable power, has no per-open cost and opens channels
 * with a vault in its own dimension.
 */
public final class RiftTabletLogic {
    private RiftTabletLogic() {}

    /** Reach values: blocks, or one of these. */
    public static final int WHOLE_DIMENSION = -1, ANY_DIMENSION = -2;

    public static final int[] DEFAULT_PAIRS = {3, 6, 12, 24};
    public static final long[] DEFAULT_CAPACITY = {2_000_000L, 8_000_000L, 32_000_000L, 128_000_000L};
    public static final int[] DEFAULT_REACH = {256, 1024, WHOLE_DIMENSION, ANY_DIMENSION};
    public static final long DEFAULT_OPEN_COST = 20_000L;
    public static final int DEFAULT_CROSS_DIM_MULTIPLIER = 4;
    /** Terminal: OP per tick for each screen it has open, and its own store. */
    public static final long DEFAULT_TERMINAL_USE = 100L, DEFAULT_TERMINAL_STORE = 1_000_000L;

    /** The numbers in use (the server config's {@code [riftVault.remote]} section). */
    public record Tuning(int[] pairs, long[] capacity, int[] reach, long openCost, int crossDimMultiplier, long terminalUse, long terminalStore) {
        public static final Tuning DEFAULT = new Tuning(DEFAULT_PAIRS.clone(), DEFAULT_CAPACITY.clone(), DEFAULT_REACH.clone(), DEFAULT_OPEN_COST,
                DEFAULT_CROSS_DIM_MULTIPLIER, DEFAULT_TERMINAL_USE, DEFAULT_TERMINAL_STORE);

        public int pairs(int tier) {
            return Math.max(1, pairs[VaultLogic.tier(tier)]);
        }

        public long capacity(int tier) {
            return Math.max(1, capacity[VaultLogic.tier(tier)]);
        }

        public int reach(int tier) {
            return reach[VaultLogic.tier(tier)];
        }
    }

    /** OP for one remote open from a tablet. */
    public static long cost(Tuning t, boolean sameDimension) {
        long c = Math.max(0, t.openCost());
        return sameDimension ? c : c * Math.max(1, t.crossDimMultiplier());
    }

    /**
     * May a tablet of {@code tier} reach a channel? {@code sameDim}: a vault of the channel is in the player's dimension;
     * {@code distance}: blocks to the nearest such vault (ignored when not sameDim). A channel with no vault at all (lost,
     * listed for recovery) is reached from anywhere, so its items can be taken out.
     */
    public static boolean reaches(Tuning t, int tier, boolean anyVault, boolean sameDim, double distance, boolean rangeCard) {
        if (rangeCard || !anyVault) return true;
        int r = t.reach(tier);
        if (r == ANY_DIMENSION) return true;
        if (!sameDim) return false;
        return r == WHOLE_DIMENSION || distance <= r;
    }

    /**
     * Why a tablet can't open a channel, or null when it can. Checked in this order: {@code no_access} (scope),
     * {@code dimension} (the vaults are in another dimension and the tier doesn't cross), {@code reach} (too far),
     * {@code charge} (not enough OP).
     */
    public static String tabletRefusal(Tuning t, int tier, boolean mayUse, boolean anyVault, boolean sameDim, double distance, boolean rangeCard, long stored) {
        if (!mayUse) return "no_access";
        if (!reaches(t, tier, anyVault, sameDim, distance, rangeCard)) return sameDim ? "reach" : "dimension";
        if (stored < cost(t, sameDim || !anyVault)) return "charge";
        return null;
    }

    /** Why a terminal can't open a channel, or null when it can: {@code no_access}, {@code dimension}, {@code power}. */
    public static String terminalRefusal(Tuning t, boolean mayUse, boolean vaultInThisDim, long stored) {
        if (!mayUse) return "no_access";
        if (!vaultInThisDim) return "dimension";
        if (stored < Math.max(1, t.terminalUse())) return "power";
        return null;
    }

    /** Why pairing is refused, or null: {@code no_access}, {@code paired} (already), {@code full} (the tier's limit). */
    public static String pairRefusal(Tuning t, int tier, boolean mayUse, boolean already, int pairedNow) {
        if (!mayUse) return "no_access";
        if (already) return "paired";
        if (pairedNow >= t.pairs(tier)) return "full";
        return null;
    }

    /** One paired channel, as the list orders it. */
    public record Pair<T>(T channel, boolean favourite, long lastOpen, int order) {}

    /** The list order: favourites first, then the most recently opened, then the order they were paired in. */
    public static <T> List<Pair<T>> ordered(List<Pair<T>> pairs) {
        List<Pair<T>> out = new ArrayList<>(pairs);
        out.sort(Comparator.<Pair<T>>comparingInt(p -> p.favourite() ? 0 : 1).thenComparing(Comparator.<Pair<T>>comparingLong(Pair::lastOpen).reversed())
                .thenComparingInt(Pair::order));
        return out;
    }

    /**
     * Most entries (pins and recent opens) one player keeps on one Vault Terminal. The list shows every channel the
     * player may use anyway; the entries only mark the few they pin, and the Recent section shows 5. 64 is well above
     * what a player pins by hand, and keeps each entry small in the world save.
     */
    public static final int TERMINAL_PAIRS = 64;

    /**
     * A full terminal entry gets a new channel: which pair makes room. The one opened longest ago that is not pinned
     * (never opened counts as oldest), or -1 when every pair is pinned (the new one is refused).
     */
    public static <T> int makeRoom(List<Pair<T>> pairs) {
        int best = -1;
        for (int i = 0; i < pairs.size(); i++) {
            Pair<T> p = pairs.get(i);
            if (p.favourite()) continue;
            if (best < 0 || p.lastOpen() < pairs.get(best).lastOpen()) best = i;
        }
        return best;
    }

    /**
     * A terminal entry on load: the channels kept, in their saved order. Only channels that still exist, and at most
     * {@code max}: pins first, then the most recently opened (the list order).
     */
    public static <T> List<T> keep(List<Pair<T>> pairs, java.util.function.Predicate<T> exists, int max) {
        List<Pair<T>> live = new ArrayList<>();
        for (Pair<T> p : pairs) if (exists.test(p.channel())) live.add(p);
        List<Pair<T>> kept = ordered(live).subList(0, Math.min(max, live.size()));
        List<T> out = new ArrayList<>();
        for (Pair<T> p : live) if (kept.contains(p)) out.add(p.channel());
        return out;
    }

    /** Right-click (the owner, 2026-12-05): the pair opened last, or null when none was ever opened (show the list). */
    public static <T> T last(List<Pair<T>> pairs) {
        Pair<T> best = null;
        for (Pair<T> p : pairs) if (p.lastOpen() > 0 && (best == null || p.lastOpen() > best.lastOpen())) best = p;
        return best == null ? null : best.channel();
    }

    public static final int LABEL_MAX = 32;

    /** A label from the list's rename box: no formatting codes or control characters, trimmed, at most 32 characters. */
    public static String cleanLabel(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '§') i++; // a formatting code and its letter
            else if (c >= ' ' && c != 127) b.append(c);
        }
        String out = b.toString().trim();
        return out.length() > LABEL_MAX ? out.substring(0, LABEL_MAX).trim() : out;
    }

    /** The list's visibility filter: all, or one scope ({@code public}, {@code team}, {@code personal}). */
    public static boolean shows(String filter, String scope) {
        return filter.equals("all") || filter.equals(scope);
    }

    /** Terminal OP use for this tick: per open screen. */
    public static long terminalUse(Tuning t, int screens) {
        return Math.max(0, t.terminalUse()) * Math.max(0, screens);
    }
}
