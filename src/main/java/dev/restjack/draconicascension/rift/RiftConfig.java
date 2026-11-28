package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.DraconicAscension;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Arrays;

/**
 * config/draconicascension-rift.toml: every Rift number (all of them are starting values, design rule "numbers live in
 * the config"). Its own file so the Rift section never collides with the main DA config. Rebuilt into
 * {@link RiftLogic.Tuning} on load and on every save while the game runs.
 */
public final class RiftConfig {
    private RiftConfig() {}

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    private static final ModConfigSpec.LongValue[] RATE = new ModConfigSpec.LongValue[5];
    private static final ModConfigSpec.IntValue[] RANGE = new ModConfigSpec.IntValue[5];
    private static final ModConfigSpec.BooleanValue[] CROSS = new ModConfigSpec.BooleanValue[5];
    private static final ModConfigSpec.IntValue BUFFER_TICKS, MAX_RELAYS, SURGE_SECONDS, SURGE_COOLDOWN, PER_PLAYER, PER_TEAM, WORK_LIMIT, IDLE_TICKS, LOG_SIZE, ALARM_PCT;
    private static final ModConfigSpec.EnumValue<FeeModel> FEE_MODEL;
    private static final ModConfigSpec.DoubleValue FEE_BASE, FEE_PER_K, FEE_MAX_SAME, FEE_CROSS, UPGRADE_MULT, RELAY_CUT, SURGE_MULT, SURGE_FEE;
    private static final ModConfigSpec.DoubleValue[] PURPOSE = new ModConfigSpec.DoubleValue[5];
    private static final ModConfigSpec.LongValue FLAT_SAME, FLAT_CROSS, LOAD_COST, CELL_CAP;
    private static final ModConfigSpec.BooleanValue LOADING;

    public enum FeeModel { PERCENT, FLAT }

    static {
        var d = RiftLogic.Tuning.DEFAULT;
        B.comment("Rift: wireless OP over channels (DA 1.4.0). Every number is a starting value; changes apply when the file is saved.").push("rift");
        String[] tiers = {"basic", "wyvern", "draconic", "chaotic", "creative"};
        for (int i = 0; i < 5; i++) {
            B.push(tiers[i]);
            RATE[i] = B.comment("Rate cap, OP per tick.").defineInRange("rate", d.rate()[i], 1L, 1L << 50);
            RANGE[i] = B.comment("Reach in blocks. -1 = the whole dimension, -2 = anywhere (any dimension).").defineInRange("range", d.range()[i], -2, 30_000_000);
            CROSS[i] = B.comment("Crosses dimensions without the Dimensional upgrade.").define("crossDimension", d.crossDim()[i]);
            B.pop();
        }
        BUFFER_TICKS = B.comment("A crystal's buffer holds this many ticks of its rate (kept small: the channel record does the work).").defineInRange("bufferTicks", d.bufferTicks(), 1, 200);
        B.comment("Transfer fee: power is spent moving it. Also stops free-power loops.").push("fee");
        FEE_MODEL = B.comment("PERCENT of what is sent, or FLAT OP per tick per sending pair.").defineEnum("model", FeeModel.PERCENT);
        FEE_BASE = B.comment("Percent in the same dimension, next door.").defineInRange("basePercent", d.feeBasePct(), 0.0, 99.0);
        FEE_PER_K = B.comment("Extra percent per 1000 blocks in the same dimension.").defineInRange("percentPer1000Blocks", d.feePerKPct(), 0.0, 99.0);
        FEE_MAX_SAME = B.comment("Most percent in the same dimension.").defineInRange("maxSameDimensionPercent", d.feeMaxSamePct(), 0.0, 99.0);
        FEE_CROSS = B.comment("Percent across dimensions.").defineInRange("crossDimensionPercent", d.feeCrossPct(), 0.0, 99.0);
        UPGRADE_MULT = B.comment("Cross fee multiplier when a lower tier crosses with the Dimensional upgrade.").defineInRange("upgradeMultiplier", d.upgradeFeeMult(), 1.0, 10.0);
        FLAT_SAME = B.comment("FLAT model: OP per tick, same dimension.").defineInRange("flatSameDimension", d.flatSame(), 0L, 1L << 40);
        FLAT_CROSS = B.comment("FLAT model: OP per tick, across dimensions.").defineInRange("flatCrossDimension", d.flatCross(), 0L, 1L << 40);
        RELAY_CUT = B.comment("Each online Rift Relay on a channel cuts the part of the fee above basePercent by this much (percent).").defineInRange("relayCutPercent", d.relayCutPct(), 0.0, 100.0);
        MAX_RELAYS = B.comment("Most relays that count.").defineInRange("maxRelays", d.maxRelays(), 0, 16);
        String[] purposes = {"block", "playerCharge", "magnet", "computer", "script"};
        B.comment("Fee multiplier per use (RiftApi purpose).").push("purposeMultiplier");
        for (int i = 0; i < 5; i++) PURPOSE[i] = B.defineInRange(purposes[i], d.purposeMult()[i], 0.0, 20.0);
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
        WORK_LIMIT = B.comment("Most crystals the engine handles per server tick (the rest wait a tick).").defineInRange("workLimitPerTick", d.workLimit(), 16, 1_000_000);
        IDLE_TICKS = B.comment("A channel that moved nothing this many ticks sleeps (checked once a second).").defineInRange("idleTicks", d.idleTicks(), 1, 12_000);
        CELL_CAP = B.comment("Rift Cell: OP one cell adds to its channel's store.").defineInRange("cellCapacity", d.cellCapacity(), 1L, 1L << 50);
        LOG_SIZE = B.comment("Channel log lines kept per channel.").defineInRange("logSize", d.logSize(), 0, 500);
        ALARM_PCT = B.comment("Rift Alarm default 'low' threshold (percent of the channel store).").defineInRange("alarmDefaultPercent", d.alarmDefaultPct(), 0, 100);
        B.pop();
    }

    public static final ModConfigSpec SPEC = B.build();

    private static volatile RiftLogic.Tuning tuning = RiftLogic.Tuning.DEFAULT;

    public static RiftLogic.Tuning get() {
        return tuning;
    }

    public static void register(ModContainer container, IEventBus modBus) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC, "draconicascension-rift.toml");
        modBus.addListener(ModConfigEvent.Loading.class, RiftConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, RiftConfig::onConfig);
    }

    private static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() != SPEC) return;
        long[] rate = new long[5];
        int[] range = new int[5];
        boolean[] cross = new boolean[5];
        double[] purpose = new double[5];
        for (int i = 0; i < 5; i++) {
            rate[i] = RATE[i].get();
            range[i] = RANGE[i].get();
            cross[i] = CROSS[i].get();
            purpose[i] = PURPOSE[i].get();
        }
        tuning = new RiftLogic.Tuning(rate, range, cross, BUFFER_TICKS.get(), FEE_MODEL.get() == FeeModel.FLAT ? RiftLogic.FEE_FLAT : RiftLogic.FEE_PERCENT,
                FEE_BASE.get(), FEE_PER_K.get(), FEE_MAX_SAME.get(), FEE_CROSS.get(), UPGRADE_MULT.get(), FLAT_SAME.get(), FLAT_CROSS.get(), RELAY_CUT.get(),
                MAX_RELAYS.get(), purpose, SURGE_MULT.get(), SURGE_SECONDS.get(), SURGE_COOLDOWN.get(), SURGE_FEE.get(), LOADING.get(), LOAD_COST.get(),
                PER_PLAYER.get(), PER_TEAM.get(), WORK_LIMIT.get(), IDLE_TICKS.get(), CELL_CAP.get(), LOG_SIZE.get(), ALARM_PCT.get());
        DraconicAscension.LOG.info("Rift config: rate {} range {} cross {} | fee {} base {}% +{}%/1000 max {}% cross {}% (upgrade x{}) | relays -{}% x{} | "
                        + "surge x{} {}s cd {}s +{}% | chunk loading {} ({} OP/t) | channels {}/player {}/team | work {} idle {}",
                Arrays.toString(rate), Arrays.toString(range), Arrays.toString(cross), FEE_MODEL.get(), FEE_BASE.get(), FEE_PER_K.get(), FEE_MAX_SAME.get(),
                FEE_CROSS.get(), UPGRADE_MULT.get(), RELAY_CUT.get(), MAX_RELAYS.get(), SURGE_MULT.get(), SURGE_SECONDS.get(), SURGE_COOLDOWN.get(),
                SURGE_FEE.get(), LOADING.get(), LOAD_COST.get(), PER_PLAYER.get(), PER_TEAM.get(), WORK_LIMIT.get(), IDLE_TICKS.get());
    }
}
