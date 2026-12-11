package dev.restjack.draconicascension.laserdrill;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * config/draconicascension-server.toml, section [laserDrill] (#375): how long a block takes and whether chests and
 * machines may be mined, then per tier the widest area, the range, the speed, the energy per block, the built-in
 * energy and the fill rate.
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
    public static final ModConfigSpec.LongValue CROSS_DIMENSION_FEE;
    public static final ModConfigSpec.BooleanValue HURTS_MOBS;
    /** Part 3b: Ore Ping reach per tier and its cost. */
    public static final ModConfigSpec.IntValue[] PING_RANGE = new ModConfigSpec.IntValue[LaserDrillMath.TIERS];
    public static final ModConfigSpec.LongValue PING_COST;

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
        CROSS_DIMENSION_FEE = B.comment("Rift Link module: energy per item the drill pays to send drops to another dimension (Rift Vaults are free).")
                .defineInRange("crossDimensionFee", x.crossDimensionFee(), 0L, 1_000_000_000L);
        PING_COST = B.comment("Ore Ping module: energy one ping takes.").defineInRange("orePingCost", x.pingCost(), 0L, 1_000_000_000L);
        for (int t = 0; t < LaserDrillMath.TIERS; t++) {
            B.push(LaserDrillMath.TIER_NAMES[t]);
            MAX_SIZE[t] = B.comment("Widest area (3 = 3x3). The Draconic AOE module in the drill sets the size up to this.")
                    .defineInRange("maxSize", d.maxSize()[t], 1, LaserDrillMath.MAX_SIZE);
            RANGE[t] = B.comment("Beam length in blocks.").defineInRange("range", d.range()[t], 1, LaserDrillMath.MAX_RANGE);
            SPEED[t] = B.comment("Mining speed (Drake 1). Draconic Speed modules multiply it.").defineInRange("speed", d.speed()[t], 0.01, 1000.0);
            COST[t] = B.comment("Energy one broken block costs.").defineInRange("energyPerBlock", d.energyPerBlock()[t], 0L, 1_000_000_000L);
            CAPACITY[t] = B.comment("Energy the drill holds before Energy modules.").defineInRange("capacity", d.capacity()[t], 1L, 1_000_000_000_000L);
            RECEIVE[t] = B.comment("Energy a tick the drill takes from a charger.").defineInRange("receive", d.receive()[t], 1L, 1_000_000_000_000L);
            VEIN_LIMIT[t] = B.comment("Vein mode: the most blocks of one ore vein the drill follows.")
                    .defineInRange("veinLimit", d.veinLimit()[t], 1, LaserDrillMath.MAX_VEIN);
            LINK_RANGE[t] = B.comment("Rift Link module: how far the linked container may be, in blocks. 0 = anywhere in the same dimension, -1 = any dimension.")
                    .defineInRange("linkRange", x.linkRange()[t], -1, 1_000_000);
            PING_RANGE[t] = B.comment("Ore Ping module: how far it finds ores, in blocks.").defineInRange("orePingRange", x.pingRange()[t], 1, 48);
            B.pop();
        }
        B.pop();
    }

    private static volatile LaserDrillMath.Tuning tuning = LaserDrillMath.Tuning.DEFAULT;
    private static volatile LaserDrillMath.Extras extras = LaserDrillMath.Extras.DEFAULT;

    /** Part 3: the Rift Link and mob numbers (defaults until the file is loaded). */
    public static LaserDrillMath.Extras extras() {
        return extras;
    }

    /** GameTests: other part 3 numbers for a while ({@code null} puts the file's back). */
    public static void testExtras(LaserDrillMath.Extras x) {
        extras = x != null ? x : ConfigFiles.SERVER.isLoaded() ? readExtras() : LaserDrillMath.Extras.DEFAULT;
    }

    /** The current numbers (defaults until the file is loaded, e.g. item tooltips on the title screen). */
    public static LaserDrillMath.Tuning tuning() {
        return tuning;
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER && ConfigFiles.SERVER.isLoaded()) {
            tuning = read();
            extras = readExtras();
        }
    }

    /** Leaving a world unloads the SERVER config: back to the defaults until the next world sends its numbers. */
    static void onUnload(ModConfigEvent.Unloading e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) {
            tuning = LaserDrillMath.Tuning.DEFAULT;
            extras = LaserDrillMath.Extras.DEFAULT;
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

    private static LaserDrillMath.Extras readExtras() {
        int[] link = new int[LaserDrillMath.TIERS], ping = new int[LaserDrillMath.TIERS];
        for (int t = 0; t < link.length; t++) {
            link[t] = LINK_RANGE[t].get();
            ping[t] = PING_RANGE[t].get();
        }
        return new LaserDrillMath.Extras(link, CROSS_DIMENSION_FEE.get(), HURTS_MOBS.get(), ping, PING_COST.get());
    }
}
