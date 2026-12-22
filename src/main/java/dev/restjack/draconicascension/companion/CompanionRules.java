package dev.restjack.draconicascension.companion;

/**
 * Crystal Companion rules that need no game (#613 part 1): the tail mood, the per-player limit, the health a placed
 * creature starts with, and the chest heart's glow. Plain Java, so they are unit-tested ({@code CompanionRulesTest}).
 */
public final class CompanionRules {
    private CompanionRules() {}

    /** Tier names, lowest first. Part 1 has only the first. */
    public static final String[] TIER_NAMES = {"draconium", "wyvern", "draconic", "chaos"};

    /** Max health of the first tier (a tamed wolf has 40). */
    public static final float BASE_HEALTH = 30F;

    /** The tail's mood: up when healthy and following, down when hurt or sitting. */
    public enum Tail {
        UP(0.85F), LEVEL(0.2F), DOWN(-0.95F);

        /** The tail's angle from straight back, in radians, up being positive. */
        public final float angle;

        Tail(float angle) {
            this.angle = angle;
        }
    }

    /** Below this share of max health the tail hangs down. */
    public static final float HURT = 0.4F;

    /**
     * The tail for a creature with {@code health} of {@code maxHealth}. Sitting or hurt: down. Healthy and moving
     * (following): up. Healthy and standing: level.
     */
    public static Tail tail(float health, float maxHealth, boolean sitting, boolean moving) {
        if (sitting || maxHealth <= 0 || health / maxHealth < HURT) return Tail.DOWN;
        return moving ? Tail.UP : Tail.LEVEL;
    }

    /** True when {@code player} may place or command a creature owned by {@code owner} (null: no owner yet, anyone may). */
    public static boolean mayCommand(java.util.UUID owner, java.util.UUID player) {
        return owner == null || owner.equals(player);
    }

    /** True when a player who has {@code owned} companions out may place one more. {@code limit} 0 means no limit. */
    public static boolean mayPlace(int owned, int limit) {
        return limit <= 0 || owned < limit;
    }

    /** The health a placed creature starts with: the stored health, or full when none was stored (a new item). */
    public static float placeHealth(float stored, float maxHealth) {
        if (!(stored > 0)) return maxHealth;
        return Math.min(stored, maxHealth);
    }

    /**
     * The glow layer's strength, 0 to 1: a slow pulse (about every 3 seconds), brighter at night. {@code ticks} is the
     * entity's age in ticks (with the partial tick), {@code night} 0 (day) to 1 (night).
     */
    public static float heartGlow(float ticks, float night) {
        float pulse = 0.5F + 0.5F * (float) Math.sin(ticks * 0.1F);
        float base = 0.55F + 0.25F * night;
        return Math.min(1F, base + (0.2F + 0.1F * night) * pulse);
    }

    /** Idle moves, picked from the entity's id and time so they need no syncing. */
    public enum Idle { NONE, SNIFF, STRETCH }

    /** Ticks in one idle slot. */
    public static final int IDLE_SLOT = 160;

    /** The idle move for an entity with id {@code entityId} at {@code ticks}: one in three slots sniffs, one stretches. */
    public static Idle idle(int entityId, float ticks) {
        int slot = Math.floorMod((int) (ticks / IDLE_SLOT) * 31 + entityId * 7, 6);
        return slot == 1 ? Idle.SNIFF : slot == 4 ? Idle.STRETCH : Idle.NONE;
    }

    /** 0 to 1 to 0 over an idle slot's first 60 ticks, so an idle move eases in and out. */
    public static float idleWeight(float ticks) {
        float t = ticks % IDLE_SLOT;
        if (t >= 60) return 0;
        return (float) Math.sin(t / 60F * Math.PI);
    }

    /** Sitting longer than this (ticks) lies it down. */
    public static final int LIE_DOWN_AFTER = 600;
}
