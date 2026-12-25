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
    private static final ModConfigSpec.IntValue MAX_CHUNKS, FORGOTTEN, SOLIDIFY;
    private static final ModConfigSpec.DoubleValue[] SPEED = new ModConfigSpec.DoubleValue[TIERS], FEE = new ModConfigSpec.DoubleValue[TIERS];
    private static final ModConfigSpec.LongValue[] COST = new ModConfigSpec.LongValue[TIERS], BUFFER = new ModConfigSpec.LongValue[TIERS],
            INPUT = new ModConfigSpec.LongValue[TIERS];
    private static final ModConfigSpec.IntValue[] WIDTH = new ModConfigSpec.IntValue[TIERS], BOX = new ModConfigSpec.IntValue[TIERS];
    /** Part 4a: [crystalQuarry.moduleCost], percent of a block's cost each active module adds. */
    private static final ModConfigSpec.IntValue[] COST_FORTUNE = new ModConfigSpec.IntValue[QuarryModules.MAX_FORTUNE + 1];
    private static final ModConfigSpec.IntValue COST_SILK, COST_SHEARS, COST_LIQUID_VOID, COST_FILTER, COST_RESTORE;
    /** Part 4b: the quarry's own modules' costs, and [crystalQuarry.moduleEffect]. */
    private static final ModConfigSpec.IntValue COST_SPEED, COST_EFFICIENCY, COST_ORE_SCANNER, COST_EXTRA_HEAD, COST_AUTO_SMELT,
            COST_CLEAN_CUT, COST_MOB_GUARD, COST_LAVA_POWER, COST_RIFT_OUTPUT, SPEED_PERCENT, EFFICIENCY_SLOW, EXTRA_HEAD_PERCENT;
    /** #572: the section's one-time update mark ({@link QuarrySpeedMigration}); #673: its default is the current version. */
    private static final ModConfigSpec.ConfigValue<Integer> VERSION;
    private static final ModConfigSpec.LongValue LAVA_OP;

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
        MAX_CHUNKS = B.comment("Most chunks one job may cover, counting the whole job's area (every chunk of a lane or a",
                "tunnel; a box counts its area in whole chunks, a side rounded up). 144 is 12 x 12 chunks. Each queued job has",
                "its own cap. Creative quarries follow it too.").defineInRange("maxChunks", d.maxChunks(), 1, 4096);
        FORGOTTEN = B.comment("Forgotten quarry check: a quarry whose owner has been offline this many days pauses and lets all its",
                "chunks go (its own too); it carries on when the owner logs in. 0: never.").defineInRange("forgottenAfterDays", d.forgottenDays(), 0, 3650);
        SOLIDIFY = B.comment("Liquids in the area (#516): before mining a layer, water in it and the layer above is frozen to packed ice,",
                "a lava source turned to obsidian and flowing lava to cobblestone, then mined as blocks (packed ice drops nothing",
                "without Silk Touch). Liquid Void and Lava to Power take the liquid instead when fitted. Each liquid block made solid",
                "costs this many percent of a block's cost. Other fluids are stepped over.")
                .defineInRange("liquidSolidifyPercent", QuarryMath.SOLIDIFY_PERCENT, 0, 1000);
        for (int t = 0; t < TIERS; t++) {
            B.push(TIER_NAMES[t]);
            SPEED[t] = B.comment("Blocks mined per second with one head (each Extra Head adds moduleEffect.extraHeadPercent of it).")
                    .defineInRange("blocksPerSecond", d.speed()[t], 0.05, 4096.0);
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
            COST_FORTUNE[l] = B.comment("Fortune " + l + " (the " + fortune[l].substring(7) + " Fortune module).").defineInRange(fortune[l], c.fortune()[l], 0, 1000);
        COST_SILK = B.comment("Silk Touch.").defineInRange("silkTouch", c.silk(), 0, 1000);
        COST_SHEARS = B.comment("Shears.").defineInRange("shears", c.shears(), 0, 1000);
        COST_LIQUID_VOID = B.comment("Liquid Void (each lava or water block cleared also costs one block).").defineInRange("liquidVoid", c.liquidVoid(), 0, 1000);
        COST_FILTER = B.comment("Filter.").defineInRange("filter", c.filter(), 0, 1000);
        COST_RESTORE = B.comment("Restore: each block the restore pass puts back after the job costs this many percent of a block (not added",
                "to the blocks mined).").defineInRange("restore", c.restore(), 0, 1000);
        COST_SPEED = B.comment("Speed, each one (they stack: 1 / 2 / 3 / 4 by tier). 50 follows the power rule (each 2x speed costs 3x the power).").defineInRange("speed", c.speed(), 0, 1000);
        COST_EFFICIENCY = B.comment("Efficiency, each one (they stack: 1 / 2 / 3 / 4 by tier). Below 0: it takes power off.",
                "A block never costs less than 10% of its price.").defineInRange("efficiency", c.efficiency(), -90, 0);
        COST_ORE_SCANNER = B.comment("Ore Scanner (Wyvern and up).").defineInRange("oreScanner", c.oreScanner(), 0, 1000);
        COST_EXTRA_HEAD = B.comment("Extra Head, each one (Draconic and up; each head's blocks also pay their own distance fee).")
                .defineInRange("extraHead", c.extraHead(), 0, 1000);
        COST_AUTO_SMELT = B.comment("Auto-Smelt (Wyvern and up).").defineInRange("autoSmelt", c.autoSmelt(), 0, 1000);
        COST_CLEAN_CUT = B.comment("Clean Cut.").defineInRange("cleanCut", c.cleanCut(), 0, 1000);
        COST_MOB_GUARD = B.comment("Mob Guard.").defineInRange("mobGuard", c.mobGuard(), 0, 1000);
        COST_LAVA_POWER = B.comment("Lava to Power (Draconic and up).").defineInRange("lavaToPower", c.lavaPower(), 0, 1000);
        COST_RIFT_OUTPUT = B.comment("Rift Output (Draconic and up).").defineInRange("riftOutput", c.riftOutput(), 0, 1000);
        B.pop();
        QuarryModules.Effects fx = QuarryModules.Effects.DEFAULT;
        B.comment("What the quarry's own modules do (part 4b).").push("moduleEffect");
        SPEED_PERCENT = B.comment("Each Speed module adds this many percent of the tier's blocks a second.").defineInRange("speedPercent", fx.speedPercent(), 0, 1000);
        EXTRA_HEAD_PERCENT = B.comment("Each head past the first (Extra Head modules) adds this many percent of the tier's blocks a second;",
                "the heads share the quarry's speed (50: two heads mine 1.5x, three 2x). 100: each head as fast as one alone.",
                "Like every number here it applies when the file is saved or reloaded, no restart needed.")
                .defineInRange("extraHeadPercent", QuarryMath.EXTRA_HEAD_PERCENT, 0, 1000);
        EFFICIENCY_SLOW = B.comment("Each Efficiency module makes the quarry this many percent slower (one after another).")
                .defineInRange("efficiencySlowPercent", fx.efficiencySlowPercent(), 0, 90);
        LAVA_OP = B.comment("Lava to Power: OP for each lava source the quarry pumps away (what its store has room for).")
                .defineInRange("lavaOP", fx.lavaOP(), 0L, 100_000_000L);
        B.pop();
        QuarryXpConfig.define(B); // #581
        B.comment("Draconic Ascension's own record of the one-time updates this section has had. Leave it as it is.",
                "1 (#572): blocksPerSecond still at the old defaults (2 / 4 / 16 / 64 / 128) moved to the new ones (1 / 2 / 6 / 16 / 48) once.");
        VERSION = ConfigBuilders.versionMark(B, QuarrySpeedMigration.VERSION_KEY, QuarrySpeedMigration.CURRENT);
        B.pop();
    }

    private static volatile int extraHeadPercent = QuarryMath.EXTRA_HEAD_PERCENT;

    /** #572: each head past the first adds this many percent of one head's speed (the default until the file is loaded). */
    public static int extraHeadPercent() {
        return extraHeadPercent;
    }

    private static volatile QuarryModules.Costs moduleCosts = QuarryModules.Costs.DEFAULT;

    /** Part 4a: the module costs (defaults until the file is loaded). */
    public static QuarryModules.Costs moduleCosts() {
        return moduleCosts;
    }

    private static volatile QuarryModules.Effects moduleEffects = QuarryModules.Effects.DEFAULT;

    /** Part 4b: the module effects (defaults until the file is loaded). */
    public static QuarryModules.Effects moduleEffects() {
        return moduleEffects;
    }

    private static volatile QuarryMath.Tuning tuning = QuarryMath.Tuning.DEFAULT;

    /** The current numbers (defaults until the file is loaded). */
    public static QuarryMath.Tuning tuning() {
        return tuning;
    }

    /** The {@code crystalQuarry} feature switch (on by default; off also stops placed quarries). */
    public static boolean featureOn() {
        var v = Config.featureValue(Quarries.FEATURE);
        return v != null && ConfigFiles.COMMON.isLoaded() && v.getAsBoolean();
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER && ConfigFiles.SERVER.isLoaded()) {
            tuning = read();
            int[] f = new int[QuarryModules.MAX_FORTUNE + 1];
            for (int l = 1; l <= QuarryModules.MAX_FORTUNE; l++) f[l] = COST_FORTUNE[l].get();
            moduleCosts = new QuarryModules.Costs(f, COST_SILK.get(), COST_SHEARS.get(), COST_LIQUID_VOID.get(), COST_FILTER.get(),
                    COST_RESTORE.get(), COST_SPEED.get(), COST_EFFICIENCY.get(), COST_ORE_SCANNER.get(), COST_EXTRA_HEAD.get(), COST_AUTO_SMELT.get(),
                    COST_CLEAN_CUT.get(), COST_MOB_GUARD.get(), COST_LAVA_POWER.get(), COST_RIFT_OUTPUT.get());
            moduleEffects = new QuarryModules.Effects(SPEED_PERCENT.get(), EFFICIENCY_SLOW.get(), LAVA_OP.get(),
                    SOLIDIFY.get());
            extraHeadPercent = EXTRA_HEAD_PERCENT.get(); // #572
            QuarryXpConfig.read(); // #581
        }
    }

    /** Leaving a world unloads the SERVER config: back to the defaults until the next world sends its numbers. */
    static void onUnload(ModConfigEvent.Unloading e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) {
            tuning = QuarryMath.Tuning.DEFAULT;
            moduleCosts = QuarryModules.Costs.DEFAULT;
            moduleEffects = QuarryModules.Effects.DEFAULT;
            extraHeadPercent = QuarryMath.EXTRA_HEAD_PERCENT;
            QuarryXp.reset(); // #581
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
