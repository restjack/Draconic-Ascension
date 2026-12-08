package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import dev.restjack.draconicascension.DraconicAscension;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Arrays;

/**
 * The [rift] section of config/draconicascension-common.toml: every Rift number (all of them are starting values, design
 * rule "numbers live in the config"). Rebuilt into {@link RiftLogic.Tuning} on load and on every save while the game
 * runs; bufferTicks and chunkLoadingPerPlayer wait for a world restart (#77).
 */
public final class RiftConfig {
    private RiftConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.COMMON;
    private static final ModConfigSpec.LongValue[] RATE = new ModConfigSpec.LongValue[5];
    private static final ModConfigSpec.IntValue[] RANGE = new ModConfigSpec.IntValue[5];
    private static final ModConfigSpec.BooleanValue[] CROSS = new ModConfigSpec.BooleanValue[5];
    private static final ModConfigSpec.DoubleValue[] TIER_FEE = new ModConfigSpec.DoubleValue[5];
    private static final ModConfigSpec.IntValue BUFFER_TICKS, SURGE_SECONDS, SURGE_COOLDOWN, PER_PLAYER, PER_TEAM, WORK_LIMIT, IDLE_TICKS, ALARM_PCT;
    private static final ModConfigSpec.EnumValue<FeeModel> FEE_MODEL;
    private static final ModConfigSpec.DoubleValue FEE_BASE, FEE_PER_K, FEE_MAX_SAME, FEE_CROSS, UPGRADE_MULT, SURGE_MULT, SURGE_FEE;
    private static final ModConfigSpec.DoubleValue[] PURPOSE = new ModConfigSpec.DoubleValue[5];
    private static final ModConfigSpec.LongValue FLAT_SAME, FLAT_CROSS, LOAD_COST;
    private static final ModConfigSpec.BooleanValue LOADING;
    // server limits (audit 2026-11-28 #9, #10, #18); read straight from the spec, not part of Tuning. Server only: no client
    // text shows them (RiftTickets and RiftEngine read them), so TuningSync doesn't send them (checked in #167)
    private static final ModConfigSpec.IntValue CHUNKS_PER_PLAYER;
    private static final ModConfigSpec.BooleanValue DRAW_AS_CHAOTIC;

    public enum FeeModel { PERCENT, FLAT }

    static {
        var d = RiftLogic.Tuning.DEFAULT;
        B.comment("Rift: wireless OP over channels.", ConfigFiles.LIVE).push("rift");
        String[] tiers = {"drake", "wyvern", "draconic", "chaotic", "creative"};
        for (int i = 0; i < 5; i++) {
            B.push(tiers[i]);
            RATE[i] = B.comment("Rate cap, OP per tick.").defineInRange("rate", d.rate()[i], 1L, 1L << 50);
            RANGE[i] = B.comment("Reach in blocks. -1 = the whole dimension, -2 = anywhere (any dimension).").defineInRange("range", d.range()[i], -2, 30_000_000);
            CROSS[i] = B.comment("Crosses dimensions without the Dimensional upgrade.").define("crossDimension", d.crossDim()[i]);
            TIER_FEE[i] = B.comment("Transfer fee multiplier for this tier (a transfer pays the mean of its two ends' multipliers).")
                    .defineInRange("feeMultiplier", d.tierFeeMult()[i], 0.0, 10.0);
            B.pop();
        }
        BUFFER_TICKS = B.comment("A crystal's buffer holds this many ticks of its rate (kept small: the channel record does the work).", ConfigFiles.WORLD_RESTART)
                .worldRestart().defineInRange("bufferTicks", d.bufferTicks(), 1, 200);
        B.comment("Transfer fee: some power is lost on the way. Also stops free-power loops.").push("fee");
        FEE_MODEL = B.comment("PERCENT of what is sent, or FLAT OP per tick per sending pair.").defineEnum("model", FeeModel.PERCENT);
        FEE_BASE = B.comment("Percent in the same dimension, next door.").defineInRange("basePercent", d.feeBasePct(), 0.0, 99.0);
        FEE_PER_K = B.comment("Extra percent per 1000 blocks in the same dimension.").defineInRange("percentPer1000Blocks", d.feePerKPct(), 0.0, 99.0);
        FEE_MAX_SAME = B.comment("Most percent in the same dimension.").defineInRange("maxSameDimensionPercent", d.feeMaxSamePct(), 0.0, 99.0);
        FEE_CROSS = B.comment("Percent across dimensions.").defineInRange("crossDimensionPercent", d.feeCrossPct(), 0.0, 99.0);
        UPGRADE_MULT = B.comment("Cross-dimension fee multiplier when a lower tier crosses with the Dimensional upgrade.").defineInRange("upgradeMultiplier", d.upgradeFeeMult(), 1.0, 10.0);
        FLAT_SAME = B.comment("FLAT model: OP per tick, same dimension.").defineInRange("flatSameDimension", d.flatSame(), 0L, 1L << 40);
        FLAT_CROSS = B.comment("FLAT model: OP per tick, across dimensions.").defineInRange("flatCrossDimension", d.flatCross(), 0L, 1L << 40);
        String[] purposes = {"block", "playerCharge", "magnet", "computer", "script"};
        String[] purposeText = {"Crystals and devices sending to blocks.", "Rift Chargers charging players straight from a channel.",
                "Rift Magnets paying their upkeep from a channel.", "ComputerCraft computers drawing from a channel.",
                "Scripts and other mods drawing through the Rift API."};
        B.comment("Fee multiplier by what the power is for (1.0 = the normal fee, 0 = free).").push("purposeMultiplier");
        for (int i = 0; i < 5; i++) PURPOSE[i] = B.comment(purposeText[i]).defineInRange(purposes[i], d.purposeMult()[i], 0.0, 20.0);
        B.pop(2);
        B.push("surge");
        SURGE_MULT = B.comment("Surge mode: rate multiplier.").defineInRange("rateMultiplier", d.surgeMult(), 1.0, 16.0);
        SURGE_SECONDS = B.comment("How long a surge lasts (seconds).").defineInRange("seconds", d.surgeSeconds(), 1, 3600);
        SURGE_COOLDOWN = B.comment("Cooldown after a surge (seconds).").defineInRange("cooldownSeconds", d.surgeCooldown(), 0, 86_400);
        SURGE_FEE = B.comment("Extra fee percent while surging.").defineInRange("extraFeePercent", d.surgeFeePct(), 0.0, 99.0);
        B.pop();
        LOADING = B.comment("Allow Rift crystals to keep their own chunk loaded.").define("allowChunkLoading", d.chunkLoading());
        LOAD_COST = B.comment("OP per tick for a crystal keeping its chunk loaded.").defineInRange("chunkLoadCost", d.chunkLoadCost(), 0L, 1L << 40);
        PER_PLAYER = B.comment("Most channels one player may own.").defineInRange("channelsPerPlayer", d.perPlayer(), 1, 1000);
        PER_TEAM = B.comment("Most channels one team may own.").defineInRange("channelsPerTeam", d.perTeam(), 1, 1000);
        WORK_LIMIT = B.comment("Engine work per server tick: one unit per loaded crystal plus one per 100 source x sink pairs (the rest wait a tick).").defineInRange("workLimitPerTick", d.workLimit(), 16, 1_000_000);
        IDLE_TICKS = B.comment("A channel that moved nothing this many ticks sleeps (checked once a second).").defineInRange("idleTicks", d.idleTicks(), 1, 12_000);
        ALARM_PCT = B.comment("Store-low alarm level (percent, 0 = off) for an old Rift Meter that never saved its own; it becomes that Monitor's Alarm below (#107).").defineInRange("alarmDefaultPercent", d.alarmDefaultPct(), 0, 100);
        CHUNKS_PER_PLAYER = B.comment("Most chunks one player's Rift crystals may keep loaded (0 = no limit). Crystals past the limit stay unloaded.",
                        ConfigFiles.WORLD_RESTART).worldRestart().defineInRange("chunkLoadingPerPlayer", 16, 0, 10_000);
        // #95: "dischargeSlotDirect" went with the crystal's item slots; a line left in an old file is ignored
        DRAW_AS_CHAOTIC = B.comment("false: a Charger or Magnet drawing from a channel uses its own block's tier for reach and fees.",
                "true: the old way, every such draw counts as Chaotic (no reach limit on that end, lowest fee).").define("drawsCountAsChaotic", false);
        B.pop();
    }


    private static volatile RiftLogic.Tuning tuning = RiftLogic.Tuning.DEFAULT;

    /** On a client connected to another server: that server's numbers (TuningSync, #165), else this game's own config. */
    public static RiftLogic.Tuning get() {
        var s = serverTuning;
        return s != null ? s : tuning;
    }

    /** This game's own numbers, read from its own file (what TuningSync sends). */
    public static RiftLogic.Tuning own() {
        return tuning;
    }

    // The server's numbers, set only on a client playing on another server (TuningSync); null = use our own.
    private static volatile RiftLogic.Tuning serverTuning;

    /** TuningSync: the server's Rift numbers, or null to go back to our own (on disconnect). */
    public static void useServer(RiftLogic.Tuning t) {
        serverTuning = t;
    }

    /** Most chunks one owner's crystals may load (0 = no limit). */
    public static int chunksPerPlayer() {
        return read(CHUNKS_PER_PLAYER, 16);
    }

    public static boolean drawAsChaotic() {
        return read(DRAW_AS_CHAOTIC, false);
    }

    private static <T> T read(ModConfigSpec.ConfigValue<T> v, T fallback) {
        try {
            return ConfigFiles.COMMON.isLoaded() ? v.get() : fallback;
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    public static void register(ModContainer container, IEventBus modBus) {
        modBus.addListener(ModConfigEvent.Loading.class, RiftConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, RiftConfig::onConfig);
    }

    private static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() != ConfigFiles.COMMON) return;
        long[] rate = new long[5];
        int[] range = new int[5];
        boolean[] cross = new boolean[5];
        double[] purpose = new double[5], tierFee = new double[5];
        for (int i = 0; i < 5; i++) {
            tierFee[i] = TIER_FEE[i].get();
            rate[i] = RATE[i].get();
            range[i] = RANGE[i].get();
            cross[i] = CROSS[i].get();
            purpose[i] = PURPOSE[i].get();
        }
        tuning = new RiftLogic.Tuning(rate, range, cross, BUFFER_TICKS.get(), FEE_MODEL.get() == FeeModel.FLAT ? RiftLogic.FEE_FLAT : RiftLogic.FEE_PERCENT,
                FEE_BASE.get(), FEE_PER_K.get(), FEE_MAX_SAME.get(), FEE_CROSS.get(), UPGRADE_MULT.get(), FLAT_SAME.get(), FLAT_CROSS.get(), tierFee,
                purpose, SURGE_MULT.get(), SURGE_SECONDS.get(), SURGE_COOLDOWN.get(), SURGE_FEE.get(), LOADING.get(), LOAD_COST.get(),
                PER_PLAYER.get(), PER_TEAM.get(), WORK_LIMIT.get(), IDLE_TICKS.get(), ALARM_PCT.get());
        DraconicAscension.LOG.info("Rift config: rate {} range {} cross {} | fee {} base {}% +{}%/1000 max {}% cross {}% (upgrade x{}) | tier x{} | "
                        + "surge x{} {}s cd {}s +{}% | chunk loading {} ({} OP/t) | channels {}/player {}/team | work {} idle {}",
                Arrays.toString(rate), Arrays.toString(range), Arrays.toString(cross), FEE_MODEL.get(), FEE_BASE.get(), FEE_PER_K.get(), FEE_MAX_SAME.get(),
                FEE_CROSS.get(), UPGRADE_MULT.get(), Arrays.toString(tierFee), SURGE_MULT.get(), SURGE_SECONDS.get(), SURGE_COOLDOWN.get(),
                SURGE_FEE.get(), LOADING.get(), LOAD_COST.get(), PER_PLAYER.get(), PER_TEAM.get(), WORK_LIMIT.get(), IDLE_TICKS.get());
    }
}
