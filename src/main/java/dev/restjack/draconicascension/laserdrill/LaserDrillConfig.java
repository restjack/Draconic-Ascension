package dev.restjack.draconicascension.laserdrill;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * config/draconicascension-server.toml, section [laserDrill] (#375): how long a block takes and whether chests and
 * machines may be mined, then per tier the widest area, the range, the speed, the energy per block, the built-in
 * energy and the fill rate. #400: [laserDrill.moduleCost], what each active module adds to the energy a block. #418:
 * undoDigs and undoMinutes. #608 round 2: per tier linkDimensions and the moduleCost riftLink per drill tier;
 * {@code configVersion} marks the one-time linkRange update ({@link LaserLinkMigration}).
 * <p>
 * SERVER config: NeoForge sends it to every player, so tooltips and the beam length show the server's numbers. The
 * numbers are kept in {@link #tuning()} and only rebuilt when the file loads.
 */
public final class LaserDrillConfig {
    private LaserDrillConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    public static final ModConfigSpec.IntValue[] MAX_SIZE = new ModConfigSpec.IntValue[LaserDrillMath.TIERS], RANGE = new ModConfigSpec.IntValue[LaserDrillMath.TIERS];
    public static final ModConfigSpec.DoubleValue[] SPEED = new ModConfigSpec.DoubleValue[LaserDrillMath.TIERS];
    public static final ModConfigSpec.LongValue[] COST = new ModConfigSpec.LongValue[LaserDrillMath.TIERS],
            CAPACITY = new ModConfigSpec.LongValue[LaserDrillMath.TIERS], RECEIVE = new ModConfigSpec.LongValue[LaserDrillMath.TIERS];
    /** Part 2: most blocks one vein takes in Vein mode. */
    public static final ModConfigSpec.IntValue[] VEIN_LIMIT = new ModConfigSpec.IntValue[LaserDrillMath.TIERS];
    public static final ModConfigSpec.DoubleValue TICKS_PER_HARDNESS;
    public static final ModConfigSpec.BooleanValue MINE_TILE_ENTITIES;
    /** Part 3: Rift Link reach per tier, the cross-dimension fee, and whether the beam hurts mobs. */
    public static final ModConfigSpec.IntValue[] LINK_RANGE = new ModConfigSpec.IntValue[LaserDrillMath.TIERS];
    /** #608: per tier, a linked Rift Vault is reached from anywhere (on for every tier by default). */
    public static final ModConfigSpec.BooleanValue[] LINK_VAULT_ANYWHERE = new ModConfigSpec.BooleanValue[LaserDrillMath.TIERS];
    /** #608 round 2: per tier, the dimensions the Rift Link reaches a plain container in. */
    @SuppressWarnings("unchecked")
    public static final ModConfigSpec.EnumValue<LaserDrillMath.LinkDimensions>[] LINK_DIMENSIONS = new ModConfigSpec.EnumValue[LaserDrillMath.TIERS];
    /** #608 round 2: the section's one-time update marker ({@link LaserLinkMigration}). */
    public static final ModConfigSpec.ConfigValue<Integer> VERSION;
    public static final ModConfigSpec.LongValue CROSS_DIMENSION_FEE;
    public static final ModConfigSpec.BooleanValue HURTS_MOBS;
    /** #403: one break sound per dig (default) or one per block. */
    public static final ModConfigSpec.BooleanValue ONE_BREAK_SOUND;
    /** #419: the Muffler module's percent. */
    public static final ModConfigSpec.IntValue MUFFLER;
    /** #418: digs the undo keeps per player (0 = undo off) and for how long (minutes, 0 = until logout). */
    public static final ModConfigSpec.IntValue UNDO_DIGS, UNDO_MINUTES;
    /** #437 (437c): the Restore store's size (blocks) and the Original material's energy (percent of a restored block's). */
    public static final ModConfigSpec.IntValue RESTORE_STORE, RESTORE_ORIGINAL_PERCENT;
    /** #438: area restore: the widest box, the work a tick and the Undo's size. */
    public static final ModConfigSpec.IntValue AREA_MAX_SIDE, AREA_COLUMNS, AREA_BLOCKS, AREA_UNDO;
    /** Part 3b: Ore Ping reach per tier and its cost. */
    public static final ModConfigSpec.IntValue[] PING_RANGE = new ModConfigSpec.IntValue[LaserDrillMath.TIERS];
    public static final ModConfigSpec.LongValue PING_COST;
    /** #400: [laserDrill.moduleCost], percent of the base energy a block each active module adds. */
    public static final ModConfigSpec.IntValue[] COST_RANGE = new ModConfigSpec.IntValue[LaserDrillMath.TIERS],
            COST_FORTUNE = new ModConfigSpec.IntValue[LaserDrillMath.TIERS];
    /** #608 round 2: the Rift Link's percent per drill tier. */
    public static final ModConfigSpec.IntValue[] COST_RIFT_LINK = new ModConfigSpec.IntValue[LaserDrillMath.TIERS];
    public static final ModConfigSpec.IntValue COST_SILK, COST_SMELT, COST_MAGNET, COST_XP, COST_FILTER,
            COST_SPEED, COST_TANK_LINK, COST_FREEZE, COST_FILL, COST_LIGHT, COST_SHEARS, COST_LIQUID_VOID, COST_RESTORE;

    static {
        LaserDrillMath.Tuning d = LaserDrillMath.Tuning.DEFAULT;
        B.comment("Crystal Laser Drill: hold use to mine the blocks the beam hits, each over its own time. Each block takes energy from the drill; Rift charging refills it.", ConfigFiles.LIVE).push("laserDrill");
        TICKS_PER_HARDNESS = B.comment("Ticks a block of hardness 1 takes at speed 1 (stone is 1.5, obsidian 50; 20 ticks = 1 s).")
                .defineInRange("ticksPerHardness", d.ticksPerHardness(), 0.0, 1000.0);
        MINE_TILE_ENTITIES = B.comment("The drill may mine blocks that hold things (chests, machines). They drop as if broken by hand.")
                .define("mineTileEntities", d.mineTileEntities());
        LaserDrillMath.Extras x = LaserDrillMath.Extras.DEFAULT;
        HURTS_MOBS = B.comment("The beam hurts the first mob in its way a little (players only where PvP is on).")
                .define("hurtsMobs", x.hurtsMobs());
        ONE_BREAK_SOUND = B.comment("One break sound per dig: a dig of many blocks plays one block's break sound once, a bit louder. False plays one per block, as before. Particles show for every block either way.")
                .define("oneBreakSoundPerDig", true);
        MUFFLER = B.comment("Laser Muffler module: a drill with one plays its break sounds, fizzle and laser hum at this percent, for everyone near.",
                "The holder's own Volume and Hum settings on the settings strip multiply with it (Volume 50% and 20% here play at 10%). No energy.")
                .defineInRange("mufflerPercent", LaserDrillMath.MUFFLER_PERCENT, 0, 100);
        UNDO_DIGS = B.comment("Undo on the settings strip: how many of a player's last digs it can put back (one dig = one hold of use). 0 turns undo off.",
                        "Kept in memory only: gone when the player logs out.")
                .defineInRange("undoDigs", LaserUndo.DEFAULT_DIGS, 0, LaserUndo.MAX_DIGS);
        UNDO_MINUTES = B.comment("Undo: minutes a dig can still be undone. 0 = until the player logs out.")
                .defineInRange("undoMinutes", LaserUndo.DEFAULT_MINUTES, 0, LaserUndo.MAX_MINUTES);
        RESTORE_STORE = B.comment("Restore module (#437): how many blocks of dirt, stone and biome surface blocks a drill keeps in its own Restore store, all kinds together.",
                        "With Keep fill on (the Restore tab, #479; off by default) the drill puts those it digs there first; filling takes from it first, then the inventory. 0 = no store.")
                .defineInRange("restoreStore", LaserRestore.STORE_CAP, 0, LaserRestore.MAX_STORE_CAP);
        RESTORE_ORIGINAL_PERCENT = B.comment("Restore module (#437): energy of a block put back with the Original material, in percent of a Dirt & stone block (200 = twice).",
                        "Original still takes the real block (or its plain drop) from the store or inventory.")
                .defineInRange("restoreOriginalPercent", LaserRestore.ORIGINAL_PERCENT, 100, LaserRestore.MAX_ORIGINAL_PERCENT);
        AREA_MAX_SIDE = B.comment("Restore area (#438, Chaotic and Creative drills): the widest box two corners may mark, in blocks across (x and z).",
                        "Any height. The job works only in loaded chunks and never loads one.")
                .defineInRange("restoreAreaMaxSide", LaserRestore.AREA_SIDE, 1, LaserRestore.MAX_AREA_SIDE);
        AREA_COLUMNS = B.comment("Restore area (#438): columns one job looks at per server tick. Lower it if the server's tick time goes up while a job runs.")
                .defineInRange("restoreAreaColumnsPerTick", LaserRestore.AREA_COLUMNS, 1, LaserRestore.MAX_AREA_COLUMNS);
        AREA_BLOCKS = B.comment("Restore area (#438): blocks one job places per server tick, at most. Undo takes a job back " + LaserRestore.AREA_TAKE_BACK
                        + " times this fast. Lower it if the server's tick time goes up while a job runs.")
                .defineInRange("restoreAreaBlocksPerTick", LaserRestore.AREA_BLOCKS, 1, LaserRestore.MAX_AREA_BLOCKS);
        AREA_UNDO = B.comment("Restore area (#438): most blocks the Undo of one area job keeps (about 40 bytes each, in memory only, gone on logout).",
                        "Past it the job goes on, but blocks placed after that can't be undone (the player is told). 0 = area jobs can't be undone.")
                .defineInRange("restoreAreaUndoBlocks", LaserRestore.AREA_UNDO, 0, LaserRestore.MAX_AREA_UNDO);
        CROSS_DIMENSION_FEE = B.comment("Rift Link module: energy per item the drill pays to send drops to another dimension, on a tier whose linkDimensions is ANY_WITH_FEE (Rift Vaults are free).")
                .defineInRange("crossDimensionFee", x.crossDimensionFee(), 0L, 1_000_000_000L);
        PING_COST = B.comment("Ore Ping module: energy one ping takes.").defineInRange("orePingCost", x.pingCost(), 0L, 1_000_000_000L);
        for (int t = 0; t < LaserDrillMath.TIERS; t++) {
            B.push(LaserDrillMath.TIER_NAMES[t]);
            MAX_SIZE[t] = B.comment("Widest area (3 = 3x3). The Draconic AOE module in the drill sets the size up to this. The Creative drill has its own 15x15.")
                    .defineInRange("maxSize", d.maxSize()[t], 1, LaserDrillMath.MAX_SIZE);
            RANGE[t] = B.comment("Beam length in blocks.").defineInRange("range", d.range()[t], 1, LaserDrillMath.MAX_RANGE);
            SPEED[t] = B.comment("Mining speed (Drake 1). Draconic Speed modules multiply it.").defineInRange("speed", d.speed()[t], 0.01, 1000.0);
            COST[t] = B.comment("Energy one broken block costs.").defineInRange("energyPerBlock", d.energyPerBlock()[t], 0L, 1_000_000_000L);
            CAPACITY[t] = B.comment("Energy the drill holds before Energy modules.").defineInRange("capacity", d.capacity()[t], 1L, 1_000_000_000_000L);
            RECEIVE[t] = B.comment("Energy a tick the drill takes from a charger.").defineInRange("receive", d.receive()[t], 1L, 1_000_000_000_000L);
            VEIN_LIMIT[t] = B.comment("Vein mode: the most blocks of one ore vein the drill follows.")
                    .defineInRange("veinLimit", d.veinLimit()[t], 1, LaserDrillMath.MAX_VEIN);
            LINK_RANGE[t] = B.comment("Rift Link module: an optional distance limit for a linked chest or other container, in blocks, in the same dimension.",
                            "0 = no limit (the default). -1 (from older files) means no limit too. Which dimensions it reaches is linkDimensions.")
                    .defineInRange("linkRange", x.linkRange()[t], -1, 1_000_000);
            LINK_DIMENSIONS[t] = B.comment("Rift Link module: where a linked chest or other container is reached from. SAME = this dimension only,",
                            "ANY_WITH_FEE = any dimension, paying crossDimensionFee per item when crossing, ANY = any dimension, no fee.",
                            "The container's area must be loaded either way; the link never loads a chunk. Rift Vaults follow linkVaultAnywhere.")
                    .defineEnum("linkDimensions", x.linkDimensions()[t]);
            LINK_VAULT_ANYWHERE[t] = B.comment("Rift Link module: a linked Rift Vault is reached from anywhere, in any dimension, for no fee.",
                    "false = a Rift Vault follows the chest rules (linkDimensions, linkRange), still with no fee.").define("linkVaultAnywhere", x.vaultAnywhere()[t]);
            PING_RANGE[t] = B.comment("Ore Ping module: how far it finds ores, in blocks.").defineInRange("orePingRange", x.pingRange()[t], 1, 48);
            B.pop();
        }
        LaserDrillMath.ModuleCosts c = LaserDrillMath.ModuleCosts.DEFAULT;
        B.comment("Energy for active modules: each module that is in the drill and switched on adds this many percent of the drill's",
                "energy a block. Efficiency modules then take their share off the total. A module switched off on the settings strip costs nothing.").push("moduleCost");
        // display names and key suffixes, from TIER_NAMES ("drake" -> "Drake") so they can't drift from it
        String[] tiers = new String[LaserDrillMath.TIERS];
        for (int t = 0; t < tiers.length; t++)
            tiers[t] = Character.toUpperCase(LaserDrillMath.TIER_NAMES[t].charAt(0)) + LaserDrillMath.TIER_NAMES[t].substring(1);
        for (int t = 0; t < LaserDrillMath.TIERS; t++) {
            String range = "range" + tiers[t], fortune = "fortune" + tiers[t]; // rangeDrake, fortuneWyvern, ...
            COST_RANGE[t] = B.comment(tiers[t] + " Laser Range module, each.").defineInRange(range, c.range()[t], 0, 1000);
            if (t > 0) COST_FORTUNE[t] = B.comment(tiers[t] + " Fortune module.").defineInRange(fortune, c.fortune()[t], 0, 1000);
        }
        COST_SILK = B.comment("Silk Touch module.").defineInRange("silkTouch", c.silk(), 0, 1000);
        COST_SMELT = B.comment("Laser Smelt module.").defineInRange("smelt", c.smelt(), 0, 1000);
        COST_MAGNET = B.comment("Laser Magnet module (Magnet on).").defineInRange("laserMagnet", c.magnet(), 0, 1000);
        COST_XP = B.comment("Laser XP module.").defineInRange("xp", c.xp(), 0, 1000);
        for (int t = 0; t < LaserDrillMath.TIERS; t++) {
            String link = "riftLink" + tiers[t]; // riftLinkDrake, ...
            COST_RIFT_LINK[t] = B.comment("Laser Rift Link module in a " + tiers[t] + " drill while it sends drops (Chest on, linked, the container within the tier's reach), in any dimension or to a Rift Vault.")
                    .defineInRange(link, c.riftLink()[t], 0, 1000);
        }
        COST_FILTER = B.comment("Filter module (Filter on).").defineInRange("filter", c.filter(), 0, 1000);
        COST_SHEARS = B.comment("Shears module (#416).").defineInRange("shears", c.shears(), 0, 1000);
        COST_SPEED = B.comment("Draconic Speed module, each.").defineInRange("speedModule", c.speed(), 0, 1000);
        COST_TANK_LINK = B.comment("Laser Tank Link module: per bucket of lava or water it moves (not per block).").defineInRange("tankLink", c.tankLink(), 0, 1000);
        COST_FREEZE = B.comment("Laser Freeze module: per block of lava or water it turns solid.").defineInRange("freeze", c.freeze(), 0, 1000);
        COST_FILL = B.comment("Laser Fill Holes module: per block it places.").defineInRange("fillHoles", c.fill(), 0, 1000);
        COST_LIGHT = B.comment("Laser Light Placer module: per torch it places.").defineInRange("lightPlacer", c.light(), 0, 1000);
        COST_LIQUID_VOID = B.comment("Liquid Void module (#417): per block of lava or water it clears away.")
                .defineInRange("liquidVoid", c.liquidVoid(), 0, 1000);
        COST_RESTORE = B.comment("Restore module (#437): per block it puts back (the block's item is taken too).")
                .defineInRange("restore", c.restore(), 0, 1000);
        B.pop();
        B.comment("Draconic Ascension's own record of the one-time updates this section has had. Leave it as it is.",
                        "1 (#608): each tier's linkRange still at its old default (Drake 64, Wyvern 256, Chaotic -1) moved to 0, no limit, once;",
                        "a range set by hand kept its tier in its own dimension (linkDimensions = SAME), and a tier with linkVaultAnywhere = false kept its range.");
        VERSION = ConfigBuilders.versionMark(B, LaserLinkMigration.VERSION_KEY, LaserLinkMigration.CURRENT); // #673
        B.pop();
    }

    private static volatile LaserDrillMath.Tuning tuning = LaserDrillMath.Tuning.DEFAULT;
    private static volatile LaserDrillMath.Extras extras = LaserDrillMath.Extras.DEFAULT;
    private static volatile LaserDrillMath.ModuleCosts moduleCosts = LaserDrillMath.ModuleCosts.DEFAULT;

    private static volatile boolean oneBreakSound = true;
    private static volatile int mufflerPercent = LaserDrillMath.MUFFLER_PERCENT;
    private static volatile int undoDigs = LaserUndo.DEFAULT_DIGS, undoMinutes = LaserUndo.DEFAULT_MINUTES;
    private static volatile int restoreStore = LaserRestore.STORE_CAP, restoreOriginalPercent = LaserRestore.ORIGINAL_PERCENT;
    private static volatile LaserRestore.Limits areaLimits = LaserRestore.Limits.DEFAULT;

    /** #438: the area restore limits (box side, work a tick, Undo size). */
    public static LaserRestore.Limits areaLimits() {
        return areaLimits;
    }

    /** #437 (437c): blocks a drill's Restore store holds (0 = no store). */
    public static int restoreStore() {
        return restoreStore;
    }

    /** #437 (437c): the Original material's energy, percent of a Dirt & stone block's. */
    public static int restoreOriginalPercent() {
        return restoreOriginalPercent;
    }

    /** #418: digs the undo keeps per player (0 = undo off). The SERVER config reaches every player, so the strip knows too. */
    public static int undoDigs() {
        return undoDigs;
    }

    /** #418: minutes a dig can be undone (0 = until logout). */
    public static int undoMinutes() {
        return undoMinutes;
    }

    /** #419: the Muffler's percent (20 until the file is loaded; the SERVER config reaches every player for the hum). */
    public static int mufflerPercent() {
        return mufflerPercent;
    }

    /** #403: one break sound per dig (true, the default) or one per block. */
    public static boolean oneBreakSound() {
        return oneBreakSound;
    }

    /** {@link #oneBreakSound()}, or the GameTest-only value on {@code p} (#484). */
    public static boolean oneBreakSound(Entity p) {
        LaserDrills.State s = testState(p);
        return s != null && s.testOneBreakSound != null ? s.testOneBreakSound : oneBreakSound;
    }

    /** #400: the active module costs (defaults until the file is loaded). */
    public static LaserDrillMath.ModuleCosts moduleCosts() {
        return moduleCosts;
    }

    /** Part 3: the Rift Link and mob numbers (defaults until the file is loaded). */
    public static LaserDrillMath.Extras extras() {
        return extras;
    }

    /** {@link #extras()}, or the GameTest-only numbers on {@code p} (#484). */
    public static LaserDrillMath.Extras extras(Entity p) {
        LaserDrills.State s = testState(p);
        return s != null && s.testExtras != null ? s.testExtras : extras;
    }

    /** The current numbers (defaults until the file is loaded, e.g. item tooltips on the title screen). */
    public static LaserDrillMath.Tuning tuning() {
        return tuning;
    }

    /** {@link #tuning()}, or the GameTest-only numbers on {@code p} (#484). */
    public static LaserDrillMath.Tuning tuning(Entity p) {
        LaserDrills.State s = testState(p);
        return s != null && s.testTuning != null ? s.testTuning : tuning;
    }

    /**
     * #484: the drill state of {@code p} when it already has one (null otherwise, so this never adds one). GameTests put
     * their own numbers there instead of changing the shared config: a config save in another test makes NeoForge reload
     * the file about half a second later, which put the file's numbers back mid-test (#483).
     */
    private static LaserDrills.State testState(Entity p) {
        return p == null ? null : p.getExistingDataOrNull(LaserDrills.STATE.get());
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER && ConfigFiles.SERVER.isLoaded()) {
            tuning = read();
            extras = readExtras();
            moduleCosts = readCosts();
            oneBreakSound = ONE_BREAK_SOUND.get();
            mufflerPercent = MUFFLER.get();
            undoDigs = UNDO_DIGS.get();
            undoMinutes = UNDO_MINUTES.get();
            restoreStore = RESTORE_STORE.get();
            restoreOriginalPercent = RESTORE_ORIGINAL_PERCENT.get();
            areaLimits = new LaserRestore.Limits(AREA_MAX_SIDE.get(), AREA_COLUMNS.get(), AREA_BLOCKS.get(), AREA_UNDO.get()).clamped();
        }
    }

    /** Leaving a world unloads the SERVER config: back to the defaults until the next world sends its numbers. */
    static void onUnload(ModConfigEvent.Unloading e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) {
            tuning = LaserDrillMath.Tuning.DEFAULT;
            extras = LaserDrillMath.Extras.DEFAULT;
            moduleCosts = LaserDrillMath.ModuleCosts.DEFAULT;
            oneBreakSound = true;
            mufflerPercent = LaserDrillMath.MUFFLER_PERCENT;
            undoDigs = LaserUndo.DEFAULT_DIGS;
            undoMinutes = LaserUndo.DEFAULT_MINUTES;
            restoreStore = LaserRestore.STORE_CAP;
            restoreOriginalPercent = LaserRestore.ORIGINAL_PERCENT;
            areaLimits = LaserRestore.Limits.DEFAULT;
        }
    }

    private static LaserDrillMath.Tuning read() {
        int n = LaserDrillMath.TIERS;
        int[] size = new int[n], range = new int[n], vein = new int[n];
        double[] speed = new double[n];
        long[] cost = new long[n], capacity = new long[n], receive = new long[n];
        for (int t = 0; t < n; t++) {
            size[t] = MAX_SIZE[t].get();
            range[t] = RANGE[t].get();
            speed[t] = SPEED[t].get();
            cost[t] = COST[t].get();
            capacity[t] = CAPACITY[t].get();
            receive[t] = RECEIVE[t].get();
            vein[t] = VEIN_LIMIT[t].get();
        }
        return new LaserDrillMath.Tuning(size, range, speed, cost, capacity, receive, TICKS_PER_HARDNESS.get(), MINE_TILE_ENTITIES.get(), vein);
    }

    private static LaserDrillMath.ModuleCosts readCosts() {
        int[] range = new int[LaserDrillMath.TIERS], fortune = new int[LaserDrillMath.TIERS], link = new int[LaserDrillMath.TIERS];
        for (int t = 0; t < range.length; t++) {
            range[t] = COST_RANGE[t].get();
            link[t] = COST_RIFT_LINK[t].get();
            fortune[t] = COST_FORTUNE[t] == null ? 0 : COST_FORTUNE[t].get();
        }
        return new LaserDrillMath.ModuleCosts(range, fortune, COST_SILK.get(), COST_SMELT.get(), COST_MAGNET.get(), COST_XP.get(), link,
                COST_FILTER.get(), COST_SPEED.get(), COST_TANK_LINK.get(), COST_FREEZE.get(), COST_FILL.get(), COST_LIGHT.get(),
                COST_SHEARS.get(), COST_LIQUID_VOID.get(), COST_RESTORE.get());
    }

    private static LaserDrillMath.Extras readExtras() {
        int[] link = new int[LaserDrillMath.TIERS], ping = new int[LaserDrillMath.TIERS];
        boolean[] vault = new boolean[LaserDrillMath.TIERS];
        LaserDrillMath.LinkDimensions[] dims = new LaserDrillMath.LinkDimensions[LaserDrillMath.TIERS];
        for (int t = 0; t < link.length; t++) {
            link[t] = LINK_RANGE[t].get();
            dims[t] = LINK_DIMENSIONS[t].get();
            vault[t] = LINK_VAULT_ANYWHERE[t].get();
            ping[t] = PING_RANGE[t].get();
        }
        return new LaserDrillMath.Extras(link, CROSS_DIMENSION_FEE.get(), HURTS_MOBS.get(), ping, PING_COST.get(), vault, dims);
    }
}
