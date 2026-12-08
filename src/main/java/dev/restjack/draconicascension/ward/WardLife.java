package dev.restjack.draconicascension.ward;

/**
 * Ward Crystal Oxygen and Food (#110, moved from the Field Crystal, design #64): rules with no Minecraft types, so the
 * unit test can load them. Oxygen keeps the air of players in warded chunks full; Food feeds hungry players there from
 * food stored in the crystal. Both are paid per use from the ward's buffer, never from what the ward needs itself.
 * Tier index 0..3 = Drake, Wyvern, Draconic, Chaotic.
 */
public final class WardLife {
    private WardLife() {}

    /** Server config (draconicascension-gadgets.toml, section wardCrystal). */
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

    /** How many of {@code count} food items with {@code nutrition} each fit into the store (at least one if any room is left). */
    public static int foodItemsThatFit(int stored, int capacity, int nutrition, int count) {
        if (nutrition <= 0 || count <= 0 || stored >= capacity) return 0;
        return Math.min(count, Math.max(1, (capacity - stored) / nutrition));
    }

    /** Points to give a player at {@code foodLevel} (0..20): what is missing, limited by the store and by the OP to pay for it. */
    public static int feed(int foodLevel, int stored, long energy, long opPerPoint) {
        int want = Math.min(Math.max(0, FULL_BAR - foodLevel), stored);
        if (opPerPoint > 0) want = (int) Math.min(want, energy / opPerPoint);
        return Math.max(0, want);
    }

    /** Saturation that goes with {@code points} taken out of a store holding {@code stored} points and {@code saturation}. */
    public static float saturationShare(float saturation, int stored, int points) {
        return stored <= 0 ? 0 : saturation * points / stored;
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

    /** Points of one cooked beef and one dried kelp: an old Field Crystal's stored food comes back as these items. */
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
