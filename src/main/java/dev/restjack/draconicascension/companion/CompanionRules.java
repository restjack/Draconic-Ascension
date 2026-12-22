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
        GUARD("guard"),
        /** Part 4: works the crops around its linked chest: harvests ripe ones, replants and bonemeals from the chest. */
        FARMER("farmer"),
        /** Part 4: picks up dropped items and XP orbs around its linked chest; the items go into the chest. */
        COLLECTOR("collector");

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

        /** True when this role fights at all (Fighter and Guard; the workers never fight). */
        public boolean fights() {
            return this == FIGHTER || this == GUARD;
        }

        /** True for the roles that work at a linked chest (part 4): Farmer and Collector. */
        public boolean works() {
            return this == FARMER || this == COLLECTOR;
        }
    }

    /** The kinds of held item that set a role when the owner right-clicks the creature with them. */
    public enum RoleItem { SWORD, SHIELD, BONE, HOE, HOPPER, OTHER }

    /**
     * The role a right-click with {@code item} sets: a sword makes it a Fighter, a shield makes it guard where it stands,
     * a bone sets it back to Follow; part 4: a hoe makes it a Farmer and a hopper a Collector, each linked to the nearest
     * chest. Null for any other item (it goes on to vanilla: name tags, leads).
     */
    public static Role roleFor(RoleItem item) {
        return switch (item) {
            case SWORD -> Role.FIGHTER;
            case SHIELD -> Role.GUARD;
            case BONE -> Role.FOLLOW;
            case HOE -> Role.FARMER;
            case HOPPER -> Role.COLLECTOR;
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

    // ---- Farmer and Collector (part 4) ----

    /** The work radius in blocks around the linked chest (Farmer and Collector). */
    public static final int WORK_RADIUS = 8;
    /** Blocks above and below the chest's level that a Farmer looks at for crops. */
    public static final int FARM_HEIGHT = 2;
    /** A hoe or hopper links the nearest container this many blocks (or fewer) from the companion. */
    public static final int LINK_REACH = 4;
    /** Further than this from its chest (or in another dimension), a worker follows its owner instead of working. */
    public static final int WORK_REACH = 32;
    /** Ticks between a Farmer's crop scans. */
    public static final int SCAN_EVERY = 40;
    /** Most blocks one crop scan looks at; the whole area is covered over a few scans. */
    public static final int SCAN_MAX = 512;
    /** Ticks between picking the next job (a crop to harvest or bonemeal, an item to pick up). */
    public static final int JOB_EVERY = 20;
    /** Ticks between two bone meals: a Farmer uses bone meal sparingly. */
    public static final int BONEMEAL_EVERY = 100;
    /** How close (blocks, to the block's middle or the item) it must be to do a job. */
    public static final double JOB_REACH = 2.0;
    /** A job it can't reach in this many ticks is given up until the next full scan. */
    public static final int JOB_GIVE_UP = 200;
    /** An item or orb given up (out of reach, or the chest was full) is tried again after this many ticks. */
    public static final int SKIP_CLEAR = 600;
    /** A player's own thrown item is left alone this long (ticks), so they can drop things near a Collector. */
    public static final int THROWN_GRACE = 100;
    /** Most XP points a Collector holds for its owner. */
    public static final int XP_MAX = 10_000;
    /** The owner gets the held XP within this many blocks of the Collector. */
    public static final double XP_GIVE_REACH = 4.0;
    /** The persistent data flag other mods' magnets honour: an item with it is never pulled (Botania, and others). */
    public static final String PREVENT_REMOTE_MOVEMENT = "PreventRemoteMovement";

    /** Why a worker is or is not working, for Jade and the action bar. */
    public enum WorkStatus {
        /** At work. */
        WORKING("working"),
        /** No chest linked (a hoe or hopper links one). */
        NO_CHEST("no_chest"),
        /** The linked chest is gone (broken, or no longer holds items). */
        CHEST_MISSING("chest_missing"),
        /** Its chest is in another dimension or too far away: it follows its owner until it is back near it. */
        TOO_FAR("too_far"),
        /** The server turned farming off ({@code farming = false}). */
        FARMING_OFF("farming_off"),
        /** A claim or protection stopped its last harvest. */
        PROTECTED("protected"),
        /** The chest is full: the Collector leaves the items where they are. */
        CHEST_FULL("chest_full"),
        /** Ordered to sit: it waits. */
        SITTING("sitting");

        public final String id;

        WorkStatus(String id) {
            this.id = id;
        }

        public static WorkStatus fromId(String id) {
            for (WorkStatus s : values()) if (s.id.equals(id)) return s;
            return NO_CHEST;
        }
    }

    /**
     * Where a worker stands with its chest: none linked, too far ({@code sameDimension} false, or more than
     * {@link #WORK_REACH} blocks away, {@code distSqr} squared), or at work.
     */
    public static WorkStatus workStatus(boolean linked, boolean sameDimension, double distSqr) {
        if (!linked) return WorkStatus.NO_CHEST;
        if (!sameDimension || distSqr > (double) WORK_REACH * WORK_REACH) return WorkStatus.TOO_FAR;
        return WorkStatus.WORKING;
    }

    /** A crop of {@code age} out of {@code maxAge} is ripe (harvested) only at its full age. */
    public static boolean ripe(int age, int maxAge) {
        return maxAge > 0 && age >= maxAge;
    }

    /** A crop that is not ripe yet may get bone meal. */
    public static boolean wantsBonemeal(int age, int maxAge) {
        return maxAge > 0 && age < maxAge;
    }

    /** True when a Farmer may use bone meal again: {@link #BONEMEAL_EVERY} ticks after the last one. */
    public static boolean bonemealReady(long now, long last, int every) {
        return now - last >= every;
    }

    /** Where the seed to replant comes from: the chest first, else the harvest's own drops, else none (left empty). */
    public enum SeedFrom { CHEST, DROPS, NONE }

    /** The seed source when the chest holds {@code inChest} of the crop's seed and the harvest dropped {@code inDrops}. */
    public static SeedFrom seedFrom(int inChest, int inDrops) {
        if (inChest > 0) return SeedFrom.CHEST;
        return inDrops > 0 ? SeedFrom.DROPS : SeedFrom.NONE;
    }

    /** What the Collector's pickup filter needs to know about a dropped item. */
    public record Loose(boolean pickupDelay, boolean thrownByPlayer, int age, boolean preventRemoteMovement,
                        boolean neverCollectTag, boolean companionHolder) {}

    /**
     * The Collector's pickup filter. Never: an item whose pickup delay runs (a player just dropped it, or a mod set it
     * never to be picked up), a player's thrown item younger than {@link #THROWN_GRACE} ticks, an item flagged
     * {@code PreventRemoteMovement} (the other magnets' rule), an item in the {@code companion_never_collects} tag, or
     * a companion's own item, core or seed (left where its owner looks for it).
     */
    public static boolean mayCollect(Loose e) {
        if (e.pickupDelay() || e.preventRemoteMovement() || e.neverCollectTag() || e.companionHolder()) return false;
        return !(e.thrownByPlayer() && e.age() < THROWN_GRACE);
    }

    /** How many XP points of an orb worth {@code points} a Collector holding {@code stored} takes: all, or none when full. */
    public static int xpTaken(int stored, int points) {
        if (points <= 0) return 0;
        return (long) stored + points <= XP_MAX ? points : 0;
    }

    /** The blocks a Farmer's area holds: a square of {@code radius} around the chest, {@code 2 * height + 1} high. */
    public static int areaBlocks(int radius, int height) {
        int side = 2 * Math.max(0, radius) + 1;
        return side * side * (2 * Math.max(0, height) + 1);
    }

    /**
     * The block a scan cursor {@code i} stands for, as {dx, dy, dz} from the chest, in an area of {@code radius} and
     * {@code height}: rows of x, then z, then the layers from the chest's level outwards (so the likely layer is first).
     */
    public static int[] areaOffset(int i, int radius, int height) {
        int side = 2 * radius + 1, layer = side * side;
        int l = Math.floorMod(i, areaBlocks(radius, height)) / layer, in = Math.floorMod(i, layer);
        int dy = l == 0 ? 0 : (l % 2 == 1 ? -(l + 1) / 2 : l / 2);
        return new int[]{in % side - radius, dy, in / side - radius};
    }

    /** The cursor after one scan of at most {@code max} blocks from {@code cursor}; a full pass wraps to 0. */
    public static int nextCursor(int cursor, int max, int total) {
        if (total <= 0) return 0;
        int next = cursor + Math.max(1, max);
        return next >= total ? 0 : next;
    }

    /**
     * Part 5 hook: the slots of a worker's carry pouch at {@code tier} (higher tiers get a small one). None yet: a
     * Farmer puts each harvest straight into its chest, and a Collector each item it picks up.
     */
    public static int pouchSlots(int tier) {
        return 0;
    }
}
