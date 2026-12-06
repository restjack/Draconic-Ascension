package dev.restjack.draconicascension.sensor;

import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * config/draconicascension-sensor.toml (job 09): Draconic Sensor box sizes and scan intervals. The sensor uses no power;
 * these limits are what keep its server cost down. Changes apply when the file is saved, also while the server runs.
 * <p>
 * SERVER config (issue #9): NeoForge sends it to every player on login and reload, so item tooltips show the server's
 * ranges. The numbers are kept in {@link #tuning()} and only rebuilt when the file loads, so a sensor's tick reads no
 * config values.
 */
public final class SensorConfig {
    private SensorConfig() {}

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    public static final ModConfigSpec.IntValue[] MAX_RANGE = new ModConfigSpec.IntValue[4], MIN_INTERVAL = new ModConfigSpec.IntValue[4];
    public static final ModConfigSpec.IntValue WARD_MIN_INTERVAL, WARD_MAX_CHUNKS, ENERGY_MIN_INTERVAL;

    static {
        SensorLogic.Tuning d = SensorLogic.Tuning.DEFAULT;
        B.comment("Draconic Sensor: weather, time, entities and energy to redstone. No power use; scans are limited here.").push("sensor");
        for (int t = 0; t < 4; t++) {
            B.push(SensorLogic.TIER_NAMES[t]);
            if (t > 0) MAX_RANGE[t] = B.comment("Largest box radius in blocks for entity scans (a cube around the sensor).")
                    .defineInRange("maxRange", d.maxRange()[t], 1, 128);
            MIN_INTERVAL[t] = B.comment("Shortest time between two entity scans, in ticks (20 = 1 s). Weather and time are read once a second.")
                    .defineInRange("minScanTicks", d.minInterval()[t], 1, 200);
            B.pop();
        }
        WARD_MIN_INTERVAL = B.comment("Chaotic ward scans: shortest time between two scans, in ticks.").defineInRange("wardMinScanTicks", d.wardMinInterval(), 1, 200);
        WARD_MAX_CHUNKS = B.comment("Chaotic ward scans: at most this many loaded chunks of the ward are scanned.").defineInRange("wardMaxChunks", d.wardMaxChunks(), 1, 1024);
        ENERGY_MIN_INTERVAL = B.comment("Energy watch: shortest time between two reads, in ticks.").defineInRange("energyMinScanTicks", d.energyMinInterval(), 1, 200);
        B.pop();
    }

    public static final ModConfigSpec SPEC = B.build();

    private static volatile SensorLogic.Tuning tuning = SensorLogic.Tuning.DEFAULT;

    /** The current numbers (defaults until the file is loaded, e.g. item tooltips on the title screen). */
    public static SensorLogic.Tuning tuning() {
        return tuning;
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() == SPEC && SPEC.isLoaded()) tuning = read();
    }

    /** Leaving a world unloads the SERVER config: back to the defaults until the next world sends its numbers. */
    static void onUnload(ModConfigEvent.Unloading e) {
        if (e.getConfig().getSpec() == SPEC) tuning = SensorLogic.Tuning.DEFAULT;
    }

    private static SensorLogic.Tuning read() {
        int[] range = new int[4], min = new int[4];
        for (int t = 0; t < 4; t++) {
            range[t] = t == 0 ? 0 : MAX_RANGE[t].get();
            min[t] = MIN_INTERVAL[t].get();
        }
        return new SensorLogic.Tuning(range, min, WARD_MIN_INTERVAL.get(), WARD_MAX_CHUNKS.get(), ENERGY_MIN_INTERVAL.get());
    }
}
