package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.Config;
import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import static dev.restjack.draconicascension.quarry.QuarryMath.TIERS;
import static dev.restjack.draconicascension.quarry.QuarryMath.TIER_NAMES;

/**
 * config/draconicascension-server.toml, section [crystalQuarry] (#511): chunk loading, the chunk cap of a job, and per
 * tier the speed, the cost per block, the distance fee, the lane width, the energy store and its input.
 * <p>
 * SERVER config: NeoForge sends it to every player, so the screen shows the server's numbers. The numbers are kept in
 * {@link #tuning()} and only rebuilt when the file loads, so a tick reads no config values.
 */
public final class QuarryConfig {
    private QuarryConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    private static final ModConfigSpec.BooleanValue LOADING, OWNER_ONLINE;
    private static final ModConfigSpec.IntValue MAX_CHUNKS, FORGOTTEN;
    private static final ModConfigSpec.DoubleValue[] SPEED = new ModConfigSpec.DoubleValue[TIERS], FEE = new ModConfigSpec.DoubleValue[TIERS];
    private static final ModConfigSpec.LongValue[] COST = new ModConfigSpec.LongValue[TIERS], BUFFER = new ModConfigSpec.LongValue[TIERS],
            INPUT = new ModConfigSpec.LongValue[TIERS];
    private static final ModConfigSpec.IntValue[] WIDTH = new ModConfigSpec.IntValue[TIERS], BOX = new ModConfigSpec.IntValue[TIERS];
    /** Part 4a: [crystalQuarry.moduleCost], percent of a block's cost each active module adds. */
    private static final ModConfigSpec.IntValue[] COST_FORTUNE = new ModConfigSpec.IntValue[QuarryModules.MAX_FORTUNE + 1];
    private static final ModConfigSpec.IntValue COST_SILK, COST_SHEARS, COST_LIQUID_VOID, COST_MUFFLER, COST_FILTER, COST_RESTORE;

    static {
        QuarryMath.Tuning d = QuarryMath.Tuning.DEFAULT;
        B.comment("Crystal Quarry: a 3x3 multiblock (Quarry Casings round a Quarry Controller, the Quarry Crystal on top) that mines",
                "a lane of chunks, a box or a tunnel, one chunk at a time, from the top down to a set Y. Output goes into inventories touching a casing;",
                "it waits when they are full and never drops items. It also waits at Ward Crystals, claims, spawn protection and",
                "the world border. Recipes behind the crystalQuarry feature switch.", ConfigFiles.LIVE).push("crystalQuarry");
        LOADING = B.comment("Quarries keep chunks loaded: the controller's chunk and the chunk being mined (finished chunks unload",
                "at once; out of power, only the controller's chunk stays). Off: a quarry only works while players keep it loaded.")
                .define("chunkLoading", d.chunkLoading());
        OWNER_ONLINE = B.comment("Only while the owner is online: a quarry whose owner is offline pauses and lets its chunks go;",
                "it starts again when the owner logs in.").define("onlyWhileOwnerOnline", d.onlyOwnerOnline());
        MAX_CHUNKS = B.comment("Most chunks one job may cover, counting the whole job's area (every chunk of the lane, and the way",
                "back with Turn; a box counts its area in whole chunks, a side rounded up). 144 is 12 x 12 chunks. Each queued job has",
                "its own cap. Creative quarries follow it too.").defineInRange("maxChunks", d.maxChunks(), 1, 4096);
        FORGOTTEN = B.comment("Forgotten quarry check: a quarry whose owner has been offline this many days pauses and lets all its",
                "chunks go (its own too); it carries on when the owner logs in. 0: never.").defineInRange("forgottenAfterDays", d.forgottenDays(), 0, 3650);
        for (int t = 0; t < TIERS; t++) {
            B.push(TIER_NAMES[t]);
            SPEED[t] = B.comment("Blocks mined per second.").defineInRange("blocksPerSecond", d.speed()[t], 0.05, 4096.0);
            COST[t] = B.comment("OP per block mined, before the distance fee. Creative: free whatever this says.")
                    .defineInRange("opPerBlock", d.opPerBlock()[t], 0L, 1_000_000_000L);
            FEE[t] = B.comment("Distance fee: percent of the cost added for each chunk between the controller's chunk and the",
                    "chunk being mined (2: a block 10 chunks away costs 20% more).").defineInRange("feePercentPerChunk", d.feePercent()[t], 0.0, 1000.0);
            WIDTH[t] = B.comment("Lane width in chunks.").defineInRange("laneWidth", d.laneWidth()[t], 1, 9);
            BOX[t] = B.comment("Box mode: the widest and longest box, in blocks (its height is the world's).").defineInRange("maxBoxSide", d.boxSide()[t], 1, 1024);
            BUFFER[t] = B.comment("Energy store, OP.").defineInRange("bufferOP", d.buffer()[t], 1L, Long.MAX_VALUE / 4);
            INPUT[t] = B.comment("Most OP per tick it takes in.").defineInRange("inputPerTick", d.input()[t], 0L, Long.MAX_VALUE / 4);
            B.pop();
        }
        QuarryModules.Costs c = QuarryModules.Costs.DEFAULT;
        B.comment("Modules (part 4): each module in the controller and switched on adds this many percent of a block's cost (with the",
                "distance fee). The Laser Drill's module items fit the quarry too. Creative quarries stay free.").push("moduleCost");
        String[] fortune = {null, "fortuneWyvern", "fortuneDraconic", "fortuneChaotic"};
        for (int l = 1; l <= QuarryModules.MAX_FORTUNE; l++)
            COST_FORTUNE[l] = B.comment("Fortune " + l + " (the " + fortune[l].substring(7) + " Laser Fortune module).").defineInRange(fortune[l], c.fortune()[l], 0, 1000);
        COST_SILK = B.comment("Silk Touch.").defineInRange("silkTouch", c.silk(), 0, 1000);
        COST_SHEARS = B.comment("Shears.").defineInRange("shears", c.shears(), 0, 1000);
        COST_LIQUID_VOID = B.comment("Liquid Void (each lava or water block cleared also costs one block).").defineInRange("liquidVoid", c.liquidVoid(), 0, 1000);
        COST_MUFFLER = B.comment("Muffler.").defineInRange("muffler", c.muffler(), 0, 1000);
        COST_FILTER = B.comment("Filter.").defineInRange("filter", c.filter(), 0, 1000);
        COST_RESTORE = B.comment("Restore (only ores are mined, their stone put back).").defineInRange("restore", c.restore(), 0, 1000);
        B.pop();
        B.pop();
    }

    private static volatile QuarryModules.Costs moduleCosts = QuarryModules.Costs.DEFAULT;

    /** Part 4a: the module costs (defaults until the file is loaded). */
    public static QuarryModules.Costs moduleCosts() {
        return moduleCosts;
    }

    private static volatile QuarryMath.Tuning tuning = QuarryMath.Tuning.DEFAULT;

    /** The current numbers (defaults until the file is loaded). */
    public static QuarryMath.Tuning tuning() {
        return tuning;
    }

    /** The {@code crystalQuarry} feature switch (off by default; off also stops placed quarries). */
    public static boolean featureOn() {
        var v = Config.featureValue(Quarries.FEATURE);
        return v != null && ConfigFiles.COMMON.isLoaded() && v.getAsBoolean();
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER && ConfigFiles.SERVER.isLoaded()) {
            tuning = read();
            int[] f = new int[QuarryModules.MAX_FORTUNE + 1];
            for (int l = 1; l <= QuarryModules.MAX_FORTUNE; l++) f[l] = COST_FORTUNE[l].get();
            moduleCosts = new QuarryModules.Costs(f, COST_SILK.get(), COST_SHEARS.get(), COST_LIQUID_VOID.get(), COST_MUFFLER.get(), COST_FILTER.get(),
                    COST_RESTORE.get());
        }
    }

    /** Leaving a world unloads the SERVER config: back to the defaults until the next world sends its numbers. */
    static void onUnload(ModConfigEvent.Unloading e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) {
            tuning = QuarryMath.Tuning.DEFAULT;
            moduleCosts = QuarryModules.Costs.DEFAULT;
        }
    }

    private static QuarryMath.Tuning read() {
        double[] speed = new double[TIERS], fee = new double[TIERS];
        long[] cost = new long[TIERS], buffer = new long[TIERS], input = new long[TIERS];
        int[] width = new int[TIERS], box = new int[TIERS];
        for (int t = 0; t < TIERS; t++) {
            speed[t] = SPEED[t].get();
            fee[t] = FEE[t].get();
            cost[t] = COST[t].get();
            buffer[t] = BUFFER[t].get();
            input[t] = INPUT[t].get();
            width[t] = WIDTH[t].get();
            box[t] = BOX[t].get();
        }
        return new QuarryMath.Tuning(LOADING.get(), OWNER_ONLINE.get(), MAX_CHUNKS.get(), speed, cost, fee, width, buffer, input, box, FORGOTTEN.get());
    }
}
