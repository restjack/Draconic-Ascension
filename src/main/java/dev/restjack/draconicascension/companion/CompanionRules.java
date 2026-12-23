package dev.restjack.draconicascension.companion;

/**
 * Crystal Companion rules that need no game (#613): the tail mood, the per-player limit, the health a placed creature
 * starts with and the chest heart's glow (part 1); the roles, the item that sets each, and the target filter (part 2).
 * Plain Java, so they are unit-tested ({@code CompanionRulesTest}).
 */
public final class CompanionRules {
    private CompanionRules() {}

    /** Tier names, lowest first (the numbers per tier are in {@link #TIERS}, part 5). */
    public static final String[] TIER_NAMES = {"draconium", "wyvern", "draconic", "chaos"};

    /** Max health of the first tier (a tamed wolf has 40); the other tiers' are in {@link #TIERS}. */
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
        int t = clampTier(tier);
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

    /** A Companion Charger's buffer is never smaller than this (OP). */
    public static final long CHARGER_MIN_BUFFER = 1_000L;
    /** A Companion Charger's buffer holds at least this many heals. */
    public static final int CHARGER_BUFFER_HEALS = 20;

    /**
     * A Companion Charger's buffer (#617): the Draconium regrow energy (so a full buffer regrows one), at least one tick
     * of the dearest regrowth (a Chaos upgrade with a short regrow time), at least {@link #CHARGER_BUFFER_HEALS} heals
     * and at least {@link #CHARGER_MIN_BUFFER}.
     */
    public static long chargerCapacity(long base, int ticks, long healEnergy) {
        long draconium = regrowEnergy(base, 0);
        long dearestTick = regrowPerTick(regrowEnergy(base, MAX_TIER), ticks);
        long heal = Math.max(0, healEnergy);
        long heals = heal > Long.MAX_VALUE / CHARGER_BUFFER_HEALS ? Long.MAX_VALUE : heal * CHARGER_BUFFER_HEALS;
        return Math.max(CHARGER_MIN_BUFFER, Math.max(Math.max(draconium, dearestTick), heals));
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
    /**
     * The crafting upgrade's extra item to each tier (four of it with the next tier's core), as in
     * {@code recipe/crystal_companion/upgrade_*.json}; index 0 (Draconium) has none.
     */
    public static final String[] CRAFT_EXTRA = {"", "draconicevolution:draconium_ingot", "draconicevolution:awakened_draconium_ingot",
            "draconicevolution:large_chaos_frag"};

    /** Most known crops one job pick reads (#624); a bigger field is read a part at a time, one part a pick. */
    public static final int CROP_READS_MAX = 256;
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
        /** #619: a claim or protection covers its chest (checked as its owner): it does not use the chest. */
        CHEST_PROTECTED("chest_protected"),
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
                        boolean neverCollectTag, boolean companionHolder, boolean otherPlayers) {}

    /**
     * #621: the persistent data key on an item a player threw or dropped when they died: that player's id (as text).
     * Set by {@link CompanionWork#tagDrop}; a Collector leaves such an item alone unless it is its owner's or their team's.
     */
    public static final String DROPPED_BY = "draconicascension:dropped_by";

    /**
     * The Collector's pickup filter. Never: an item whose pickup delay runs (a player just dropped it, or a mod set it
     * never to be picked up), a player's thrown item younger than {@link #THROWN_GRACE} ticks, an item flagged
     * {@code PreventRemoteMovement} (the other magnets' rule), an item in the {@code companion_never_collects} tag, a
     * companion's own item, core or seed (left where its owner looks for it), or (#621) an item another player threw or
     * dropped when they died ({@code otherPlayers}: not the owner, not the owner's team).
     */
    public static boolean mayCollect(Loose e) {
        if (e.pickupDelay() || e.preventRemoteMovement() || e.neverCollectTag() || e.companionHolder() || e.otherPlayers()) return false;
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
     * The slots of a worker's carry pouch at {@code tier} (part 5): none for Draconium, then 3, 6 and 9. A Farmer or
     * Collector puts what its chest can't take into the pouch, and empties the pouch into the chest when there is room.
     */
    public static int pouchSlots(int tier) {
        return stats(tier).pouchSlots();
    }

    // ---- tiers (part 5) ----

    /**
     * One tier's numbers (part 5): the whole table is {@link #TIERS}.
     *
     * @param health     max health (a tamed wolf has 40)
     * @param damageMul  bite damage, times the server's {@code damage} (5 by default)
     * @param speed      movement speed (a wolf has 0.3)
     * @param workBonus  blocks added to the server's {@code workRadius} for a Farmer or Collector
     * @param pouchSlots slots of the carry pouch of a Farmer or Collector
     * @param scale      model and hitbox size (1 = about 1 block tall)
     * @param lastStand  once a day it survives a killing blow
     * @param bite       what its bite does besides damage
     */
    public record TierStats(float health, double damageMul, double speed, int workBonus, int pouchSlots, float scale,
                            boolean lastStand, Bite bite) {}

    /** What a Fighter's or guard's bite does on top of its damage, by tier. */
    public enum Bite {
        /** Damage only (Draconium). */
        PLAIN,
        /** Slows the target for a moment (Wyvern). */
        SLOW,
        /** Knocks the target back (Draconic). */
        KNOCKBACK,
        /** Chaos damage that goes through armour, and the knockback (Chaos). */
        CHAOS
    }

    /** The tier table, lowest first: Draconium, Wyvern, Draconic, Chaos. */
    public static final TierStats[] TIERS = {
            new TierStats(30F, 1.0, 0.30, 0, 0, 1.0F, false, Bite.PLAIN),
            new TierStats(40F, 1.4, 0.31, 2, 3, 1.15F, false, Bite.SLOW),
            new TierStats(55F, 2.0, 0.32, 4, 6, 1.3F, true, Bite.KNOCKBACK),
            new TierStats(75F, 2.8, 0.33, 6, 9, 1.5F, true, Bite.CHAOS),
    };

    /** The highest tier (Chaos). */
    public static final int MAX_TIER = TIERS.length - 1;
    /** The most pouch slots of any tier (the size the creature keeps). */
    public static final int MAX_POUCH = 9;
    /** A Wyvern bite slows the target this many ticks (Slowness I). */
    public static final int SLOW_TICKS = 40;
    /** The extra knockback of a Draconic or Chaos bite (a Knockback I sword gives 0.5 on top of the hit's own). */
    public static final float BITE_KNOCKBACK = 1.0F;
    /** Ticks between two last stands: one in-game day. */
    public static final long LAST_STAND_COOLDOWN = 24_000L;
    /** Ticks of Resistance IV after a last stand. */
    public static final int LAST_STAND_TICKS = 100;
    /** "Never used" for the last stand's time. */
    public static final long NEVER = -1L;

    /** {@code tier} kept inside the table (an unknown tier from a newer save reads as the nearest one). */
    public static int clampTier(int tier) {
        return Math.max(0, Math.min(tier, MAX_TIER));
    }

    public static TierStats stats(int tier) {
        return TIERS[clampTier(tier)];
    }

    /** The tier's name, for lang keys and textures. */
    public static String tierName(int tier) {
        return TIER_NAMES[clampTier(tier)];
    }

    /** One bite's damage at {@code tier}, from the server's first-tier {@code base}. */
    public static double damage(double base, int tier) {
        return base * stats(tier).damageMul();
    }

    /** The work radius at {@code tier}, from the server's {@code base}: the tier's bonus on top. */
    public static int workRadius(int base, int tier) {
        return base + stats(tier).workBonus();
    }

    /** The tier one step up from {@code tier}, or -1 when it is the highest already. */
    public static int upgradeTo(int tier) {
        int t = clampTier(tier);
        return t >= MAX_TIER ? -1 : t + 1;
    }

    /**
     * True when the last stand saves a companion of {@code tier} now ({@code now} the world's game time): its tier has
     * one, and it was never used ({@code last} below 0), or a day has passed, or the clock went back (a world from
     * another save), so it never waits longer than a day.
     */
    public static boolean lastStandReady(int tier, long now, long last) {
        if (!stats(tier).lastStand()) return false;
        return last < 0 || now < last || now - last >= LAST_STAND_COOLDOWN;
    }

    /** Ticks until the last stand is ready again (0 when ready or never used). */
    public static long lastStandLeft(long now, long last) {
        if (last < 0 || now < last) return 0;
        return Math.max(0, LAST_STAND_COOLDOWN - (now - last));
    }

    // ---- part 6: the whistle, more crops, the given XP, dyes ----

    /** What the Companion Whistle does with one of its owner's companions. */
    public enum Call {
        /** Called back: it jumps to its owner (a Follow or Fighter companion, standing, in the owner's dimension). */
        CALL,
        /** Stays where it is: it sits, guards, works at a chest or is on a lead (it was put there on purpose). */
        STAYS,
        /** In another dimension: not called (moving a creature between dimensions is left to portals). */
        OTHER_DIMENSION,
        /** In a chunk that is not loaded: not called (the whistle never loads chunks). */
        UNLOADED
    }

    /** The whistle's rule for one companion. */
    public static Call whistle(Role role, boolean sitting, boolean leashed, boolean sameDimension, boolean loaded) {
        if (!loaded) return Call.UNLOADED;
        if (!sameDimension) return Call.OTHER_DIMENSION;
        if (sitting || leashed || !(role == Role.FOLLOW || role == Role.FIGHTER)) return Call.STAYS;
        return Call.CALL;
    }

    /** Ticks the whistle rests after a call. */
    public static final int WHISTLE_COOLDOWN = 40;

    /** A called companion closer than this (blocks) to its owner is left where it is (it is near already). */
    public static final double WHISTLE_NEAR = 4.0;

    /** Spots a called companion tries around its owner before it gives up (no room). */
    public static final int CALL_TRIES = 20;
    /** A called companion lands at least this many blocks from its owner (on x or z)... */
    public static final int CALL_RING_MIN = 2;
    /** ...and at most this many. */
    public static final int CALL_RING_MAX = 3;

    /** Follow and Fighter start walking to their owner from this many blocks away... */
    public static final float FOLLOW_START = 10.0F;
    /** ...and stop this close. */
    public static final float FOLLOW_STOP = 2.0F;

    /** What a Farmer harvests at a block. */
    public enum Harvest {
        /** A crop block (or nether wart): broken and planted again. */
        CROP,
        /** Cocoa on a jungle log: broken and planted again facing the same log. */
        COCOA,
        /** A melon or pumpkin grown by a stem: only the fruit block is taken; the stem is never touched. */
        FRUIT
    }

    /** True when a harvest of {@code kind} plants again (a fruit grows back from its stem by itself). */
    public static boolean replants(Harvest kind) {
        return kind != Harvest.FRUIT;
    }

    /**
     * True when a fruit block is grown by the attached stem {@code dx, dz} away from it: the stem faces it, so the
     * stem's facing ({@code faceX, faceZ}) points back from the stem to the fruit. A melon or pumpkin a player placed
     * next to nothing, or next to a stem that faces elsewhere, is left alone.
     */
    public static boolean stemFaces(int dx, int dz, int faceX, int faceZ) {
        return (dx != 0 || dz != 0) && faceX == -dx && faceZ == -dz;
    }

    /** Cocoa is ripe at age 2, its full age. */
    public static final int COCOA_MAX_AGE = 2;

    /**
     * The persistent-data flag on an XP orb a companion gave its owner: no companion takes such an orb again (so the
     * Collector never takes back what it just gave, also when the owner can't pick it up).
     */
    public static final String GIVEN_XP = "draconicascension:companion_given";

    /** True when a Collector may take an XP orb: never one a companion already gave out. */
    public static boolean mayTakeOrb(boolean givenByCompanion) {
        return !givenByCompanion;
    }

    /** True when a Collector gives its held XP to {@code player}: a real player in survival or creative, not a spectator. */
    public static boolean receivesXp(boolean fakePlayer, boolean spectator) {
        return !fakePlayer && !spectator;
    }

    /** The 16 dye colours ({@code DyeColor} ids 0 to 15). */
    public static final int DYES = 16;
    /** No dye: the crystals have the tier's own colour. */
    public static final int NO_DYE = -1;

    /** A stored dye kept to a real colour; anything else reads as no dye ({@link CompanionData#NO_DYE}). */
    public static int clampDye(int dye) {
        return dye >= 0 && dye < DYES ? dye : NO_DYE;
    }

    /**
     * The dye after the owner uses a dye of colour {@code used} ({@code wash}: sneaking, which washes it off): the new
     * colour, or {@link CompanionData#NO_DYE}.
     */
    public static int dyeAfter(int used, boolean wash) {
        return wash ? NO_DYE : clampDye(used);
    }

    /** True when a dye of colour {@code used} changes a companion dyed {@code current} (the same colour again uses none). */
    public static boolean dyeChanges(int current, int used, boolean wash) {
        return dyeAfter(used, wash) != clampDye(current);
    }

    // ---- #671: the settings screen ----

    /**
     * The box "Show area" draws, as {minX, minY, minZ, maxX, maxY, maxZ} blocks from its middle (inclusive): a guard's
     * radius around its point, from the block below to three above; a worker's radius around its chest, as high as a
     * Farmer looks for crops ({@link #FARM_HEIGHT} up and down).
     */
    public static int[] areaBox(Role role, int radius) {
        int r = Math.max(0, radius);
        if (role == Role.GUARD) return new int[]{-r, -1, -r, r, 3, r};
        return new int[]{-r, -FARM_HEIGHT, -r, r, FARM_HEIGHT, r};
    }

    // ---- sounds (#613 polish) ----

    /**
     * The companion's own sound events (sounds.json), all pointing at vanilla amethyst sounds with their own volume and
     * pitch. {@code CompanionSounds} registers exactly these; {@code CompanionSoundsTest} checks each has a sounds.json
     * entry and a subtitle.
     */
    public static final String[] SOUND_NAMES = {
            "entity.crystal_companion.ambient", "entity.crystal_companion.hurt", "entity.crystal_companion.death",
            "entity.crystal_companion.shatter", "entity.crystal_companion.step", "entity.crystal_companion.place",
            "entity.crystal_companion.pick_up", "entity.crystal_companion.eat", "entity.crystal_companion.role",
            "entity.crystal_companion.arrive", "entity.crystal_companion.last_stand", "entity.crystal_companion.farm",
            "entity.crystal_companion.collect", "item.companion_whistle.use", "item.companion_core.seed",
            "block.companion_charger.insert", "block.companion_charger.remove", "block.companion_charger.upgrade",
            "block.companion_charger.regrown", "block.companion_charger.upgraded",
    };

    /** The pitch step per tier: a bigger tier sounds deeper (Draconium 1, Chaos 0.79). */
    public static final float TIER_PITCH_STEP = 0.07F;
    /** Ticks between two of a worker's farm or collect sounds (the work itself is not slowed). */
    public static final int WORK_SOUND_GAP = 40;
    /** The least ticks between two ambient sounds (vanilla mobs: 80); a random wait follows on top. */
    public static final int AMBIENT_INTERVAL = 400;

    /** The pitch factor for {@code tier}: 1 for Draconium, lower for each tier up. */
    public static float tierPitch(int tier) {
        return 1.0F - TIER_PITCH_STEP * clampTier(tier);
    }

    /** True when a worker may play its farm or collect sound at {@code now} after the last one at {@code last}. */
    public static boolean workSoundDue(long now, long last) {
        return now - last >= WORK_SOUND_GAP;
    }
}
