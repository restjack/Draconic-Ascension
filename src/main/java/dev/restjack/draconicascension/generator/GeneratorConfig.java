package dev.restjack.draconicascension.generator;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import dev.restjack.draconicascension.DraconicAscension;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Arrays;

import static dev.restjack.draconicascension.generator.GeneratorLogic.MODE_KEYS;
import static dev.restjack.draconicascension.generator.GeneratorLogic.TIER_NAMES;

/**
 * config/draconicascension-server.toml (a SERVER config, kept in {@code config/} on NeoForge 26.1, so NeoForge sends the server's
 * numbers to each player on login and on every reload). Changes apply when the file is saved (also while running).
 * Outside a world (main menu, JEI before joining) nothing is loaded and {@link #tuning()} returns the defaults.
 */
public final class GeneratorConfig {
    private GeneratorConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    public static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.LongValue[] OUTPUT = new ModConfigSpec.LongValue[4], BUFFER = new ModConfigSpec.LongValue[4];
    private static final ModConfigSpec.IntValue[] OP_PER_BURN = new ModConfigSpec.IntValue[4], TANK = new ModConfigSpec.IntValue[4];
    private static final ModConfigSpec.DoubleValue[] MODE_OUT = new ModConfigSpec.DoubleValue[5], MODE_FUEL = new ModConfigSpec.DoubleValue[5];

    static {
        GeneratorLogic.Tuning d = GeneratorLogic.Tuning.DEFAULT;
        B.comment("Compact Generator: burns fuel into OP. Drake and Wyvern burn items, Draconic and Chaotic burn fluids.",
                "Fluid fuel values come from the data map draconicascension:fluid_fuels (burn ticks per mB), else the fluid's bucket burn time / 1000.", ConfigFiles.LIVE).push("compactGenerator");
        ENABLED = B.comment("Master switch: when false, generators make nothing.").define("enabled", true);
        for (int t = 0; t < 4; t++) {
            B.push(TIER_NAMES[t]);
            OUTPUT[t] = B.comment("OP per tick in Normal mode.").defineInRange("outputPerTick", d.output()[t], 1L, 1_000_000_000L);
            OP_PER_BURN[t] = B.comment("OP per burn tick of fuel in Normal mode (coal = 1,600 burn ticks, lava = 20 per mB).")
                    .defineInRange("opPerBurnTick", d.opPerBurnTick()[t], 1, 1_000_000);
            BUFFER[t] = B.comment("Energy buffer, OP.").defineInRange("bufferOP", d.buffer()[t], 1L, Long.MAX_VALUE / 4);
            if (GeneratorLogic.burnsFluid(t))
                TANK[t] = B.comment("Fuel tank, mB.").defineInRange("tankMb", d.tankMb()[t], 1_000, 1_000_000);
            B.pop();
        }
        B.comment("Modes: output multiplier and fuel value multiplier (energy made per burn tick).").push("modes");
        for (int m = 0; m < 5; m++) {
            B.push(MODE_KEYS[m]);
            MODE_OUT[m] = B.comment("Output multiplier.").defineInRange("outputMultiplier", d.modeOutput()[m], 0.0, 100.0);
            MODE_FUEL[m] = B.comment("Fuel value multiplier.").defineInRange("fuelMultiplier", d.modeFuel()[m], 0.01, 100.0);
            B.pop();
        }
        B.pop();
        B.pop();
    }


    private static volatile GeneratorLogic.Tuning tuning = GeneratorLogic.Tuning.DEFAULT;

    public static GeneratorLogic.Tuning tuning() {
        return tuning;
    }

    public static boolean enabled() {
        return !ConfigFiles.SERVER.isLoaded() || ENABLED.get();
    }

    /** Leaving a world unloads the SERVER config: go back to the defaults until the next world sends its numbers. */
    static void onUnload(ModConfigEvent.Unloading e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) tuning = GeneratorLogic.Tuning.DEFAULT;
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() != ConfigFiles.SERVER || !ConfigFiles.SERVER.isLoaded()) return;
        long[] out = new long[4], buf = new long[4];
        int[] op = new int[4], tank = new int[4];
        double[] mo = new double[5], mf = new double[5];
        for (int t = 0; t < 4; t++) {
            out[t] = OUTPUT[t].get();
            op[t] = OP_PER_BURN[t].get();
            buf[t] = BUFFER[t].get();
            tank[t] = TANK[t] == null ? 0 : TANK[t].get();
        }
        for (int m = 0; m < 5; m++) {
            mo[m] = MODE_OUT[m].get();
            mf[m] = MODE_FUEL[m].get();
        }
        tuning = new GeneratorLogic.Tuning(out, op, buf, tank, mo, mf);
        DraconicAscension.LOG.info("Compact Generator config: output {} OP/t, {} OP per burn tick, buffer {}, tank {} mB, modes x{} / fuel x{}",
                Arrays.toString(out), Arrays.toString(op), Arrays.toString(buf), Arrays.toString(tank), Arrays.toString(mo), Arrays.toString(mf));
    }
}
