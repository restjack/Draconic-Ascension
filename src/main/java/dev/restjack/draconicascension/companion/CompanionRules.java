package dev.restjack.draconicascension.companion;

/**
 * Crystal Companion rules that need no game (#613): the tail mood, the per-player limit, the health a placed creature
 * starts with and the chest heart's glow (part 1); the roles, the item that sets each, and the target filter (part 2).
 * Plain Java, so they are unit-tested ({@code CompanionRulesTest}).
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

    // ---- roles (part 2) ----

    /** What the creature does. Saved on the creature and on its item by {@link #id}. */
    public enum Role {
        /** Follows its owner like a tamed wolf and never fights (part 1's only role, and the default). */
        FOLLOW("follow"),
        /** Follows its owner and defends them like a tamed wolf: attacks what hurts its owner and what its owner attacks. */
        FIGHTER("fighter"),
        /** Stays at the spot where it was set and attacks hostile mobs that come near it, like an Iron Golem. */
        GUARD("guard");

        /** The saved name and the lang key part. */
        public final String id;

        Role(String id) {
            this.id = id;
        }

        /** The role saved as {@code id}; Follow for an unknown or missing one, so an old save loads as part 1 left it. */
        public static Role fromId(String id) {
            for (Role r : values()) if (r.id.equals(id)) return r;
            return FOLLOW;
        }

        /** True when this role fights at all. */
        public boolean fights() {
            return this != FOLLOW;
        }
    }

    /** The kinds of held item that set a role when the owner right-clicks the creature with them. */
    public enum RoleItem { SWORD, SHIELD, BONE, OTHER }

    /**
     * The role a right-click with {@code item} sets: a sword makes it a Fighter, a shield makes it guard where it stands,
     * a bone sets it back to Follow. Null for any other item (it goes on to vanilla: name tags, leads).
     */
    public static Role roleFor(RoleItem item) {
        return switch (item) {
            case SWORD -> Role.FIGHTER;
            case SHIELD -> Role.GUARD;
            case BONE -> Role.FOLLOW;
            case OTHER -> null;
        };
    }

    /** First-tier melee damage, against a tamed wolf's 4. */
    public static final double BASE_DAMAGE = 5.0;

    /** The guard radius in blocks, around the guard point. */
    public static final int GUARD_RADIUS = 8;

    /** A target this far past the guard radius (blocks) is let go, so a guard never chases far from its point. */
    public static final int GUARD_CHASE_SLACK = 4;

    /** True when a target {@code distSqr} (squared blocks) from the guard point is too far to keep chasing. */
    public static boolean beyondGuard(double distSqr, int radius) {
        double r = radius + GUARD_CHASE_SLACK;
        return distSqr > r * r;
    }

    /**
     * What the target filter needs to know about a would-be target.
     *
     * @param mob       a mob at all (not an armor stand or other non-mob living thing)
     * @param player    a player, in any game mode
     * @param owner     its own owner
     * @param tamed     someone's pet: a tamed animal or horse (so also its owner's other pets)
     * @param villager  a villager or wandering trader
     * @param golem     an Iron Golem or Snow Golem
     * @param companion another Crystal Companion
     * @param creeper   a creeper (never attacked, so it can't blow up next to its owner's base)
     */
    public record Target(boolean mob, boolean player, boolean owner, boolean tamed, boolean villager, boolean golem,
                         boolean companion, boolean creeper) {}

    /**
     * The target filter: may a creature with {@code role} attack {@code t}? Follow never attacks. Fighter and Guard
     * attack mobs, but never players (also on PvP servers), its owner, pets, villagers, golems, other companions or
     * creepers.
     */
    public static boolean mayTarget(Role role, Target t) {
        if (!role.fights()) return false;
        if (t.player() || t.owner() || !t.mob()) return false;
        return !(t.tamed() || t.villager() || t.golem() || t.companion() || t.creeper());
    }

    // ---- regrowth and healing (part 3) ----

    /** Energy (OP) to regrow a Draconium companion in a Companion Charger. */
    public static final long REGROW_ENERGY = 1_000_000L;
    /** Seconds a regrowth takes while the charger has power. */
    public static final int REGROW_SECONDS = 30;
    /** Energy (OP) a charger pays for each health point it heals. */
    public static final long HEAL_ENERGY = 1_000L;
    /** Health a fed amethyst shard gives back. */
    public static final float SHARD_HEAL = 4F;
    /** Blocks around a charger in which a companion heals slowly. */
    public static final int HEAL_RADIUS = 8;
    /** Ticks between slow heals near a charger (one point each). */
    public static final int HEAL_NEAR_TICKS = 100;
    /** Ticks between fast heals on top of a charger (one point each). */
    public static final int HEAL_ON_TOP_TICKS = 20;

    /** The energy to regrow a companion of {@code tier} (0 Draconium): {@code base}, times 4 for each tier above. */
    public static long regrowEnergy(long base, int tier) {
        int t = Math.max(0, Math.min(tier, TIER_NAMES.length - 1));
        long cost = Math.max(0, base);
        for (int i = 0; i < t; i++) cost = cost > Long.MAX_VALUE / 4 ? Long.MAX_VALUE : cost * 4;
        return cost;
    }

    /** The energy one tick of regrowth takes: the whole cost spread over {@code ticks}, rounded up. */
    public static long regrowPerTick(long total, int ticks) {
        if (total <= 0) return 0;
        int t = Math.max(1, ticks);
        return total / t + (total % t == 0 ? 0 : 1);
    }

    /**
     * How often (ticks) a charger heals a companion one point: fast on top of it, slowly within {@link #HEAL_RADIUS},
     * never further out. 0 means not at all.
     */
    public static int healEvery(boolean onTop, double distSqr) {
        if (onTop) return HEAL_ON_TOP_TICKS;
        return distSqr <= (double) HEAL_RADIUS * HEAL_RADIUS ? HEAL_NEAR_TICKS : 0;
    }

    /** True when a companion with {@code health} of {@code max} eats a shard: only when hurt, so a shard is never wasted. */
    public static boolean eatsShard(float health, float max) {
        return health < max;
    }

    /** Health after healing {@code amount}, never above {@code max}. */
    public static float healed(float health, float max, float amount) {
        return Math.min(max, health + Math.max(0, amount));
    }
}
