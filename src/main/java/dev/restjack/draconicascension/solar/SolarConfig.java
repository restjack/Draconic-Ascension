package dev.restjack.draconicascension.solar;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * config/draconicascension-common.toml (DA 1.5.0): Solar Crystal numbers. Starting values from the owner's design
 * (2026-11-29), sized against the pack's other solars (FTB IC EV and Energized Power VII top out near 16k FE/t).
 * Changes apply when the file is saved, also while the server runs.
 */
public final class SolarConfig {
    private SolarConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.COMMON;
    public static final ModConfigSpec.LongValue[] PEAK = new ModConfigSpec.LongValue[4];
    public static final ModConfigSpec.DoubleValue[] NIGHT = new ModConfigSpec.DoubleValue[4], DARK = new ModConfigSpec.DoubleValue[4];
    public static final ModConfigSpec.DoubleValue RAIN, THUNDER;
    public static final ModConfigSpec.IntValue BUFFER_SECONDS;
    public static final ModConfigSpec.IntValue[] CAP_MULT = new ModConfigSpec.IntValue[3];

    static {
        SolarLogic.Tuning d = SolarLogic.Tuning.DEFAULT;
        B.comment("Solar Crystal: makes OP from sunlight and sends it to linked crystals, then to blocks on its output faces.", ConfigFiles.LIVE).push("solarCrystal");
        for (int t = 0; t < 4; t++) {
            B.push(SolarLogic.TIER_NAMES[t]);
            PEAK[t] = B.comment("OP per tick at noon, clear sky.").defineInRange("peakPerTick", d.peak()[t], 0L, 1_000_000_000L);
            NIGHT[t] = B.comment("Night floor: share of peak it never drops below while it can see the sky (0 = nothing at night).")
                    .defineInRange("nightFloor", d.nightFloor()[t], 0.0, 1.0);
            DARK[t] = B.comment("Share of peak in a dimension with no sky (Nether, End), and for Chaotic also without sky access. 0 = does not work there.")
                    .defineInRange("darkFactor", d.darkFactor()[t], 0.0, 1.0);
            B.pop();
        }
        RAIN = B.comment("Output multiplier while it rains (every tier).").defineInRange("rainMultiplier", d.rain(), 0.0, 1.0);
        THUNDER = B.comment("Output multiplier during a thunderstorm (every tier).").defineInRange("thunderMultiplier", d.thunder(), 0.0, 1.0);
        BUFFER_SECONDS = B.comment("Buffer: seconds of peak output the crystal holds with no capacitor.").defineInRange("bufferSeconds", d.bufferSeconds(), 1, 86_400);
        String[] caps = {"wyvern", "draconic", "chaotic"};
        for (int i = 0; i < 3; i++)
            CAP_MULT[i] = B.comment("Buffer multiplier with a " + caps[i] + " capacitor in the slot under the energy bar.")
                    .defineInRange(caps[i] + "CapacitorMultiplier", d.capMult()[i + 1], 1, 100_000);
        B.pop();
    }


    /**
     * #426: one tier's peak, as {@code tuning().peak()[tier]} gives it, without building the whole set (the block
     * renderer asks every frame for every Solar Crystal; that was about 20 config reads and five new arrays each).
     */
    public static long peak(int tier) {
        if (!ConfigFiles.COMMON.isLoaded()) return SolarLogic.Tuning.DEFAULT.peak()[tier];
        return PEAK[tier].get();
    }

    /** The current numbers (defaults until the file is loaded, e.g. item tooltips during start-up). */
    public static SolarLogic.Tuning tuning() {
        if (!ConfigFiles.COMMON.isLoaded()) return SolarLogic.Tuning.DEFAULT;
        long[] peak = new long[4];
        double[] night = new double[4], dark = new double[4];
        for (int t = 0; t < 4; t++) {
            peak[t] = PEAK[t].get();
            night[t] = NIGHT[t].get();
            dark[t] = DARK[t].get();
        }
        return new SolarLogic.Tuning(peak, night, dark, RAIN.get(), THUNDER.get(), BUFFER_SECONDS.get(),
                new int[]{1, CAP_MULT[0].get(), CAP_MULT[1].get(), CAP_MULT[2].get()});
    }
}
