package dev.restjack.draconicascension.chaoscrop;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import dev.restjack.draconicascension.DraconicAscension;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/** config/draconicascension-common.toml (COMMON). Changes apply when the file is saved (also while running). */
public final class CropConfig {
    private CropConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.COMMON;
    public static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.DoubleValue HOURS;
    private static final ModConfigSpec.LongValue OP_PER_TICK, CRUX_BUFFER, FEEDER_BUFFER;
    private static final ModConfigSpec.IntValue ESSENCE;

    static {
        CropLogic.Tuning d = CropLogic.Tuning.DEFAULT;
        B.comment("Chaos crop (Mystical Agriculture): grows Chaos Essence on a Chaos Crux or in an AgriTech planter with a Chaos Planter Feeder.",
                "729 Chaos Essence = 1 Chaos Shard. All times are real time while the chunk is loaded.", ConfigFiles.LIVE).push("chaosCrop");
        ENABLED = B.comment("Master switch: when false the crop is turned off (its recipes too, after a reload) and nothing grows.")
                .define("enabled", true);
        HOURS = B.comment("Real hours of growing per plant for one Chaos Shard (729 essence).")
                .defineInRange("hoursPerShard", d.hoursPerShard(), 0.25, 720.0);
        OP_PER_TICK = B.comment("OP per tick each plant draws while it grows (crux or feeder). No power = no growth.")
                .defineInRange("opPerTick", d.opPerTick(), 0L, 100_000_000L);
        CRUX_BUFFER = B.comment("Chaos Crux energy buffer, OP.").defineInRange("cruxBufferOP", d.cruxBuffer(), 1L, Long.MAX_VALUE / 4);
        FEEDER_BUFFER = B.comment("Chaos Planter Feeder energy buffer, OP.").defineInRange("feederBufferOP", d.feederBuffer(), 1L, Long.MAX_VALUE / 4);
        ESSENCE = B.comment("Chaos Essence per harvest. A shard takes 729 / this many harvests, so the harvest interval follows.")
                .defineInRange("essencePerHarvest", d.essencePerHarvest(), 1, CropLogic.ESSENCE_PER_SHARD);
        B.pop();
    }


    private static volatile CropLogic.Tuning tuning = CropLogic.Tuning.DEFAULT;
    private static volatile boolean enabled = true;

    /** On a client connected to another server: that server's numbers (TuningSync), else this game's own config. */
    public static CropLogic.Tuning tuning() {
        CropLogic.Tuning s = serverTuning;
        return s != null ? s : tuning;
    }

    /** This game's own numbers, read from its own file (what TuningSync sends). */
    public static CropLogic.Tuning ownTuning() {
        return tuning;
    }

    // The server's numbers, set only on a client playing on another server (TuningSync); null = use our own.
    private static volatile CropLogic.Tuning serverTuning;

    /** TuningSync: the server's numbers, or null to go back to our own (on disconnect). */
    public static void useServer(CropLogic.Tuning crop) {
        serverTuning = crop;
    }

    public static boolean enabled() {
        return enabled;
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() != ConfigFiles.COMMON) return;
        tuning = new CropLogic.Tuning(HOURS.get(), OP_PER_TICK.get(), CRUX_BUFFER.get(), FEEDER_BUFFER.get(), ESSENCE.get());
        enabled = ENABLED.get();
        ChaosCrop.applyEnabled(enabled);
        CropLogic.Tuning u = tuning;
        DraconicAscension.LOG.info("Chaos crop config: enabled {}, {} h per shard, {} OP/t, {} essence per harvest (one every {} ticks), buffers {} / {}",
                enabled, u.hoursPerShard(), u.opPerTick(), u.essencePerHarvest(), String.format(java.util.Locale.ROOT, "%.1f", CropLogic.harvestTicks(u)),
                u.cruxBuffer(), u.feederBuffer());
        if (e instanceof ModConfigEvent.Reloading) dev.restjack.draconicascension.TuningSync.configChanged();
    }
}
