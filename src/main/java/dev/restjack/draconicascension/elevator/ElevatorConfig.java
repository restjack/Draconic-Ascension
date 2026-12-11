package dev.restjack.draconicascension.elevator;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * config/draconicascension-server.toml, section [elevator] (#358): the floor limit and the cooldown, then per tier the
 * range, the energy per use and the buffer.
 * <p>
 * SERVER config: NeoForge sends it to every player, so tooltips show the server's numbers. The numbers are kept in
 * {@link #tuning()} and only rebuilt when the file loads, so a use reads no config values.
 */
public final class ElevatorConfig {
    private ElevatorConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    public static final ModConfigSpec.IntValue[] RANGE = new ModConfigSpec.IntValue[ElevatorMath.TIERS];
    public static final ModConfigSpec.LongValue[] COST = new ModConfigSpec.LongValue[ElevatorMath.TIERS], BUFFER = new ModConfigSpec.LongValue[ElevatorMath.TIERS];
    public static final ModConfigSpec.IntValue FLOOR, COOLDOWN;

    static {
        ElevatorMath.Tuning d = ElevatorMath.Tuning.DEFAULT;
        B.comment("Elevator Crystal: jump on it to go up to the next one, sneak to go down, for a little energy.", ConfigFiles.LIVE).push("elevator");
        FLOOR = B.comment("The most solid blocks (floors) allowed between two Elevator Crystals.")
                .defineInRange("floorBlocks", d.floor(), 0, ElevatorMath.MAX_RANGE);
        COOLDOWN = B.comment("Ticks before the same player can use an Elevator Crystal again (20 = 1 s).")
                .defineInRange("cooldownTicks", d.cooldown(), 1, 200);
        for (int t = 0; t < ElevatorMath.TIERS; t++) {
            B.push(ElevatorMath.TIER_NAMES[t]);
            RANGE[t] = B.comment("How far up or down it looks for the next Elevator Crystal, in blocks.")
                    .defineInRange("range", d.range()[t], 1, ElevatorMath.MAX_RANGE);
            COST[t] = B.comment("Energy one use costs.").defineInRange("energyPerUse", d.cost()[t], 0L, 1_000_000_000L);
            BUFFER[t] = B.comment("Energy the crystal holds.", ConfigFiles.WORLD_RESTART).worldRestart()
                    .defineInRange("buffer", d.buffer()[t], 1L, 1_000_000_000_000L);
            B.pop();
        }
        B.pop();
    }

    private static volatile ElevatorMath.Tuning tuning = ElevatorMath.Tuning.DEFAULT;

    /** The current numbers (defaults until the file is loaded, e.g. item tooltips on the title screen). */
    public static ElevatorMath.Tuning tuning() {
        return tuning;
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER && ConfigFiles.SERVER.isLoaded()) tuning = read();
    }

    /** Leaving a world unloads the SERVER config: back to the defaults until the next world sends its numbers. */
    static void onUnload(ModConfigEvent.Unloading e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) tuning = ElevatorMath.Tuning.DEFAULT;
    }

    private static ElevatorMath.Tuning read() {
        int[] range = new int[ElevatorMath.TIERS];
        long[] cost = new long[ElevatorMath.TIERS], buffer = new long[ElevatorMath.TIERS];
        for (int t = 0; t < ElevatorMath.TIERS; t++) {
            range[t] = RANGE[t].get();
            cost[t] = COST[t].get();
            buffer[t] = BUFFER[t].get();
        }
        return new ElevatorMath.Tuning(range, FLOOR.get(), cost, buffer, COOLDOWN.get());
    }
}
