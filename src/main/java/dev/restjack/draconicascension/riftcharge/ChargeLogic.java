package dev.restjack.draconicascension.riftcharge;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Pure rules of Rift charging (DA 1.4.0, design items 41-53), free of Minecraft so they are unit tested:
 * charger selection with Primary / Backup failover (#44), fee and upkeep maths (#51), which inventory slots get power
 * and in what order (#46), card revocation (#43) and charger tiers (#41).
 */
public final class ChargeLogic {
    private ChargeLogic() {}

    // ------------------------------------------------------------------ tiers (#41)

    /** Charger tier index: 0 Wyvern, 1 Draconic, 2 Chaotic (design #68: no Basic tier). */
    public static final String[] TIER_NAMES = {"wyvern", "draconic", "chaotic"};
    public static final int WYVERN = 0, DRACONIC = 1, CHAOTIC = 2;
    public static final int[] CARD_SLOTS = {2, 6, 12};

    /** Range result: why a charger can or cannot reach a player. */
    public enum Reach { OK, TOO_FAR, OTHER_DIMENSION, NEEDS_DIMENSIONAL }

    /**
     * Can a charger of {@code tier} reach a player {@code distance} blocks away ({@code sameDim} false: in another
     * dimension)? Wyvern: {@code wyvernRange} blocks, same dimension. Draconic: whole dimension. Chaotic: anywhere,
     * but other dimensions only with a Dimensional card. A Local card always stays in the charger's own dimension.
     */
    public static Reach reach(int tier, boolean sameDim, double distance, boolean dimensionalCard, int wyvernRange) {
        if (!sameDim) {
            if (tier < CHAOTIC) return Reach.OTHER_DIMENSION;
            return dimensionalCard ? Reach.OK : Reach.NEEDS_DIMENSIONAL;
        }
        if (tier == WYVERN && distance > wyvernRange) return Reach.TOO_FAR;
        return Reach.OK;
    }

    // ------------------------------------------------------------------ selection + failover (#44)

    /**
     * One card slot holding the player's card, as the selector sees it this tick. {@code available} is what this
     * charger can deliver to this player right now (after its rate limits); {@code online} false = chunk unloaded or the
     * charger can't reach the player.
     */
    public record Candidate(long id, boolean primary, int priority, boolean online, long available) {
        public boolean usable() {
            return online && available > 0;
        }
    }

    /** What one charger sends this tick. Only these chargers pay fees: one allocation, one fee (#44 "no double charging"). */
    public record Allocation(long id, long amount, boolean primary) {}

    /**
     * Orders candidates the way the selector tries them: primaries before backups, then lower priority number first,
     * then the bigger supply, then id (stable between ticks, so the choice doesn't flicker).
     */
    public static final Comparator<Candidate> ORDER = Comparator.comparing((Candidate c) -> !c.primary())
            .thenComparingInt(Candidate::priority)
            .thenComparing(Comparator.comparingLong(Candidate::available).reversed())
            .thenComparingLong(Candidate::id);

    /**
     * Splits {@code need} OP over the candidates. The best usable Primary sends first; only one Primary is used. Backups
     * (in priority order) cover only what is still missing: the Primary is offline, empty or can't keep up. Without a
     * usable Primary the best Backup leads. Never asks a charger for more than its {@code available}; the sum never
     * exceeds {@code need}. The same charger appearing twice (two copies of a card in one charger) is used once.
     */
    public static List<Allocation> select(List<Candidate> candidates, long need) {
        List<Allocation> out = new ArrayList<>();
        if (need <= 0) return out;
        List<Candidate> sorted = new ArrayList<>(candidates);
        sorted.sort(ORDER);
        long left = need;
        boolean primaryUsed = false;
        List<Long> used = new ArrayList<>();
        for (Candidate c : sorted) {
            if (left <= 0) break;
            if (!c.usable() || used.contains(c.id())) continue;
            if (c.primary()) {
                if (primaryUsed) continue;
                primaryUsed = true;
            }
            long take = Math.min(left, c.available());
            out.add(new Allocation(c.id(), take, c.primary()));
            used.add(c.id());
            left -= take;
        }
        return out;
    }

    /** "No charger": lead value when nothing sends. Charger ids are hashes and may be negative, so not -1. */
    public static final long NONE = Long.MIN_VALUE;

    /** The charger the player page shows as "charging you now": the first allocation (the lead), or {@link #NONE}. */
    public static long lead(List<Allocation> allocations) {
        return allocations.isEmpty() ? NONE : allocations.get(0).id();
    }

    /** Failover alert (#45) to send when the lead charger changes. */
    public enum Switch { NONE, TO_BACKUP, TO_PRIMARY, LOST }

    /**
     * Compares last tick's lead with this tick's. Alerts only when the player actually loses their Primary (switches to
     * a backup), gets it back, or loses every charger while still needing power.
     */
    public static Switch failover(long before, boolean beforePrimary, long now, boolean nowPrimary, boolean stillNeeds) {
        if (before == now) return Switch.NONE;
        if (now == NONE) return before != NONE && stillNeeds ? Switch.LOST : Switch.NONE;
        if (before == NONE) return Switch.NONE; // started charging: not a failover
        if (beforePrimary && !nowPrimary) return Switch.TO_BACKUP;
        if (!beforePrimary && nowPrimary) return Switch.TO_PRIMARY;
        return Switch.NONE;
    }

    // ------------------------------------------------------------------ fees + upkeep (#51)

    /**
     * OP a source pays to deliver {@code delivered} OP with a fee of {@code feePercent} (rounded up, so a fee never rounds
     * to free). 0 delivered costs 0.
     */
    public static long cost(long delivered, double feePercent) {
        if (delivered <= 0) return 0;
        double c = delivered * (1 + Math.max(0, feePercent) / 100D);
        return c >= Long.MAX_VALUE ? Long.MAX_VALUE : (long) Math.ceil(c - 1e-9);
    }

    /** Largest delivery a source holding {@code stored} OP can pay for at {@code feePercent}. Inverse of {@link #cost}. */
    public static long affordable(long stored, double feePercent) {
        if (stored <= 0) return 0;
        long d = (long) Math.floor(stored / (1 + Math.max(0, feePercent) / 100D));
        while (d > 0 && cost(d, feePercent) > stored) d--;
        while (cost(d + 1, feePercent) <= stored) d++; // floating point can land one short
        return d;
    }

    /** Upkeep a charger pays per tick: a flat amount per active card (bound, valid, owner online), paused or not. */
    public static long upkeep(int activeCards, long perCard) {
        return activeCards <= 0 || perCard <= 0 ? 0 : activeCards * perCard;
    }

    /** Fee (percent) of one delivery: the charger fee, plus the Dimensional surcharge across dimensions. */
    public static double feePercent(double chargerFee, double dimensionalFee, boolean crossDimension) {
        return chargerFee + (crossDimension ? dimensionalFee : 0);
    }

    // ------------------------------------------------------------------ what to charge (#46)

    /** Inventory groups on the player page. Bit = 1 << ordinal in {@link Settings#groups}. */
    public enum Group { ARMOR, CURIOS, OFFHAND, HOTBAR, MAIN }

    /** Charging orders offered on the page (#46 "Charging order, including Curios first"). */
    public static final Group[][] ORDERS = {
            {Group.ARMOR, Group.CURIOS, Group.OFFHAND, Group.HOTBAR, Group.MAIN},
            {Group.CURIOS, Group.ARMOR, Group.OFFHAND, Group.HOTBAR, Group.MAIN},
            {Group.HOTBAR, Group.OFFHAND, Group.ARMOR, Group.CURIOS, Group.MAIN},
            {Group.MAIN, Group.HOTBAR, Group.OFFHAND, Group.ARMOR, Group.CURIOS}};
    public static final String[] ORDER_KEYS = {"armor", "curios", "held", "main"};
    public static final int ALL_GROUPS = (1 << Group.values().length) - 1;

    /**
     * A player's charging page settings. {@code pins}: slot keys ({@link #key}); when not empty only pinned slots charge.
     * {@code below}: only charge items under this fill percent (100 = always). {@code generation}: card revocation
     * counter (#43).
     */
    public record Settings(int groups, int order, int below, boolean skipBatteries, boolean paused, List<Integer> pins, int generation) {
        public static final Settings DEFAULT = new Settings(ALL_GROUPS, 0, 100, true, false, List.of(), 0);

        public boolean on(Group g) {
            return (groups & (1 << g.ordinal())) != 0;
        }

        public Settings withGroups(int v) { return new Settings(v & ALL_GROUPS, order, below, skipBatteries, paused, pins, generation); }
        public Settings withOrder(int v) { return new Settings(groups, Math.floorMod(v, ORDERS.length), below, skipBatteries, paused, pins, generation); }
        public Settings withBelow(int v) { return new Settings(groups, order, Math.max(1, Math.min(100, v)), skipBatteries, paused, pins, generation); }
        public Settings withSkipBatteries(boolean v) { return new Settings(groups, order, below, v, paused, pins, generation); }
        public Settings withPaused(boolean v) { return new Settings(groups, order, below, skipBatteries, v, pins, generation); }
        public Settings withPins(List<Integer> v) { return new Settings(groups, order, below, skipBatteries, paused, List.copyOf(v), generation); }
        public Settings withGeneration(int v) { return new Settings(groups, order, below, skipBatteries, paused, pins, v); }
    }

    /** Most pinned slots kept (the whole player inventory plus a generous Curios allowance). */
    public static final int MAX_PINS = 128;

    /** Slot key: group in the high byte, index in the group below (stable across sessions, saved in pins). */
    public static int key(Group g, int index) {
        return (g.ordinal() << 16) | (index & 0xFFFF);
    }

    public static Group groupOf(int key) {
        int g = key >>> 16;
        return g >= 0 && g < Group.values().length ? Group.values()[g] : Group.MAIN;
    }

    public static int indexOf(int key) {
        return key & 0xFFFF;
    }

    /** One energy item the player carries. {@code room} = how much more it takes this tick (its own input limit). */
    public record Item(int key, long stored, long capacity, long room, boolean battery) {}

    /**
     * Items to charge, in charging order: group switches, pins, battery skip (when on, or forced by the server), and the
     * "below X%" rule (an item at or above X% waits until it drops). Items within a group keep inventory order.
     */
    public static List<Item> targets(List<Item> items, Settings s, boolean serverForcesSkip) {
        List<Item> out = new ArrayList<>();
        if (s.paused()) return out;
        boolean skip = s.skipBatteries() || serverForcesSkip;
        Group[] order = ORDERS[Math.floorMod(s.order(), ORDERS.length)];
        for (Group g : order) {
            if (!s.on(g)) continue;
            for (Item it : items) {
                if (groupOf(it.key()) != g || it.room() <= 0 || it.capacity() <= 0) continue;
                if (!s.pins().isEmpty() && !s.pins().contains(it.key())) continue;
                if (skip && it.battery()) continue;
                if (s.below() < 100 && fillPercent(it.stored(), it.capacity()) >= s.below()) continue;
                out.add(it);
            }
        }
        return out;
    }

    public static double fillPercent(long stored, long capacity) {
        return capacity <= 0 ? 100 : 100D * stored / capacity;
    }

    /** Total this tick: what the targets take, capped by {@code cap} (the per-card rate limit / module limit). */
    public static long need(List<Item> targets, long cap) {
        long sum = 0;
        for (Item it : targets) {
            sum += it.room();
            if (sum >= cap || sum < 0) return cap;
        }
        return Math.min(sum, cap);
    }

    // ------------------------------------------------------------------ cards (#42, #43)

    /** Card kinds (#42): Local works in the charger's range, Dimensional also from other dimensions (Chaotic chargers). */
    public enum Kind { LOCAL, DIMENSIONAL }

    /**
     * A card is valid while its revocation generation matches its owner's. "Revoke all my cards" bumps the owner's
     * generation, which turns every card and every copy bound before it off at once.
     */
    public static boolean cardValid(int cardGeneration, int ownerGeneration) {
        return cardGeneration == ownerGeneration;
    }

    /** Shown as "Code A1B2-C3D4" so a player can tell their card sets apart. Copies share it (#43). */
    public static String codeText(long code) {
        String h = String.format(Locale.ROOT, "%08X", (int) (code ^ (code >>> 32)));
        return h.substring(0, 4) + "-" + h.substring(4);
    }

    // ------------------------------------------------------------------ owner controls (#50)

    /** Which cards a charger accepts: only its owner's, its owner's team's too, or anyone's. */
    public static final int ACCEPT_OWNER = 0, ACCEPT_TEAM = 1, ACCEPT_ANYONE = 2;

    public static boolean accepts(int mode, boolean isOwner, boolean sameTeam, boolean dimensional, boolean acceptDimensional) {
        if (dimensional && !acceptDimensional) return false;
        return switch (mode) {
            case ACCEPT_ANYONE -> true;
            case ACCEPT_TEAM -> isOwner || sameTeam;
            default -> isOwner;
        };
    }

    /**
     * Per-card rate: the slot's own limit if set (&gt; 0), never above the tier's per-card cap. 0 = tier cap.
     */
    public static long cardRate(long slotLimit, long tierCap) {
        return slotLimit > 0 ? Math.min(slotLimit, tierCap) : tierCap;
    }

    /** Player priority (0 = first) the charger owner gives a card slot: when throughput runs short, lower numbers go first. */
    public static final int MAX_PRIORITY = 9;

    public static int clampPriority(int v) {
        return Math.max(0, Math.min(MAX_PRIORITY, v));
    }

    // ------------------------------------------------------------------ text

    public static String shortNumber(long v) {
        if (v >= 1_000_000_000_000L) return trim(v / 1e12) + "T";
        if (v >= 1_000_000_000L) return trim(v / 1e9) + "G";
        if (v >= 1_000_000L) return trim(v / 1e6) + "M";
        if (v >= 10_000L) return trim(v / 1e3) + "k";
        return Long.toString(v);
    }

    private static String trim(double v) {
        String s = String.format(Locale.ROOT, v >= 100 ? "%.0f" : "%.1f", v);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }
}
