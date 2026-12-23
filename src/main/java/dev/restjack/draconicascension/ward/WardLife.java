package dev.restjack.draconicascension.ward;

/**
 * Ward Crystal Oxygen and Food (#110, moved from the Field Crystal, design #64): rules with no Minecraft types, so the
 * unit test can load them. Oxygen keeps the air of players in warded chunks full; Food feeds hungry players there from
 * food stored in the crystal. Both are paid per use from the ward's buffer, never from what the ward needs itself.
 * Tier index 0..3 = Drake, Wyvern, Draconic, Chaotic.
 */
public final class WardLife {
    private WardLife() {}

    /** Common config (draconicascension-common.toml, section wardCrystal). */
    public record Tuning(boolean oxygenAllowed, long oxygenOp, boolean foodAllowed, long foodOp, int foodPerTier) {
        /** Same numbers as the Field Crystal had: 2,000 OP/t per player short of air, 20,000 OP per food point. */
        public static final Tuning DEFAULT = new Tuning(true, 2_000L, true, 20_000L, 640);
    }

    /** Seconds of one player's air the buffer grows by while Oxygen is on. */
    public static final int OXYGEN_RESERVE_SECONDS = 10;
    /** A full hunger bar, in food points. */
    public static final int FULL_BAR = 20;

    /** Food points a crystal can store: the per-tier config value times the tier (Drake 1 .. Chaotic 4). */
    public static int foodCapacity(int tier, int perTier) {
        return perTier * (tier + 1);
    }

    /** #662: at most this many stacks of food in one crystal (as many as a double chest), whatever the points left. */
    public static final int FOOD_STACKS = 54;
    /** #662: below this food level a player no longer heals by hunger, so a food bigger than the gap is eaten anyway. */
    public static final int HEAL_LEVEL = 18;

    /**
     * #662: how many of {@code count} food items with {@code nutrition} each fit into the store: whole items only, so an
     * item is never taken for less than it is worth.
     */
    public static int foodItemsThatFit(int stored, int capacity, int nutrition, int count) {
        if (nutrition <= 0 || count <= 0 || stored >= capacity) return 0;
        return Math.min(count, (capacity - stored) / nutrition);
    }

    /**
     * #662: which stored food a player at {@code foodLevel} (0..20) eats next, as an index into {@code nutrition} (one
     * entry per stored stack, 0 for an empty one), or -1 for none. The biggest one that fits in what is missing; when none
     * fits and the player is below {@link #HEAL_LEVEL}, the smallest one. Only foods the OP can pay for (all points of
     * the item at {@code opPerPoint} each; a cost of 0 is free).
     */
    public static int eatPick(int foodLevel, int[] nutrition, long energy, long opPerPoint) {
        int missing = FULL_BAR - foodLevel;
        if (missing <= 0) return -1;
        int best = -1, small = -1;
        for (int i = 0; i < nutrition.length; i++) {
            int n = nutrition[i];
            if (n <= 0 || opPerPoint > 0 && energy / opPerPoint < n) continue;
            if (n <= missing && (best < 0 || n > nutrition[best])) best = i;
            if (small < 0 || n < nutrition[small]) small = i;
        }
        if (best >= 0) return best;
        return foodLevel < HEAL_LEVEL ? small : -1;
    }

    /** Oxygen: refill a player whose air is below max, if the crystal can pay this tick. */
    public static boolean refillAir(int air, int maxAir, long energy, long opPerTick) {
        return air < maxAir && energy >= opPerTick;
    }

    /**
     * OP Oxygen and Food may use now: what is in the buffer above one second of the ward's own draw, so helping players
     * never makes the ward itself run short.
     */
    public static long spendable(long energy, long drawPerTick) {
        return Math.max(0, energy - Math.max(0, drawPerTick) * 20L);
    }

    /**
     * Extra buffer while Oxygen / Food are on, on top of the ward's grace buffer: 10 s of one player's air, and one full
     * hunger bar. The network keeps it topped up like the rest of the buffer.
     */
    public static long reserve(Tuning t, boolean oxygen, boolean food) {
        long r = 0;
        if (oxygen && t.oxygenAllowed()) r += t.oxygenOp() * 20L * OXYGEN_RESERVE_SECONDS;
        if (food && t.foodAllowed()) r += t.foodOp() * FULL_BAR;
        return r;
    }

    // ------------------------------------------------------------------ old Field Crystals (#110 migration)

    /**
     * Points of one cooked beef and one dried kelp: an old Field Crystal's stored food comes back as these items, and so
     * does the food of a Ward Crystal saved before #662 (it kept points, not items).
     */
    public static final int BEEF_POINTS = 8, KELP_POINTS = 1;

    /**
     * Stored food points of an old Field Crystal as items: {cooked beef, dried kelp}. Exactly the same points (beef for
     * every 8, kelp for the rest), so nothing is lost when they go to a Ward Crystal or drop on the block.
     */
    public static int[] foodAsItems(int points) {
        int p = Math.max(0, points);
        return new int[]{p / BEEF_POINTS, p % BEEF_POINTS};
    }

    /**
     * An old Field Crystal had Oxygen / Food on: turn the same on in the Ward Crystal that wards its chunk, but only when
     * the same player owns both (it costs the ward's energy) and only to turn on, never off. Returns the flags to add.
     */
    public static int carryOver(boolean fieldOxygen, boolean fieldFood, boolean sameOwner) {
        if (!sameOwner) return 0;
        return (fieldOxygen ? WardLogic.OXYGEN : 0) | (fieldFood ? WardLogic.FOOD : 0);
    }
}
