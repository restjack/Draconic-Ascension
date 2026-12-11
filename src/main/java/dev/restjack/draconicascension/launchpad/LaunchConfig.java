package dev.restjack.draconicascension.launchpad;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * config/draconicascension-server.toml, section [launchPad] (#357): strength steps, energy per launch and buffer per
 * tier, the switch that also launches mobs and items (off), the fall guard's longest time and the cooldown.
 * <p>
 * SERVER config: NeoForge sends it to every player, so tooltips show the server's numbers. The numbers are kept in
 * {@link #tuning()} and only rebuilt when the file loads, so a launch reads no config values.
 */
public final class LaunchConfig {
    private LaunchConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    public static final ModConfigSpec.IntValue[] STEPS = new ModConfigSpec.IntValue[LaunchMath.TIERS];
    public static final ModConfigSpec.LongValue[] COST = new ModConfigSpec.LongValue[LaunchMath.TIERS], BUFFER = new ModConfigSpec.LongValue[LaunchMath.TIERS];
    public static final ModConfigSpec.BooleanValue FLING_ALL;
    public static final ModConfigSpec.IntValue GUARD_SECONDS, COOLDOWN;

    static {
        LaunchMath.Tuning d = LaunchMath.Tuning.DEFAULT;
        B.comment("Launch Pad: flings a player who steps on it, aimed where it faces, for a little energy.", ConfigFiles.LIVE).push("launchPad");
        FLING_ALL = B.comment("Also launch mobs and dropped items, not only players (for farms).")
                .define("flingMobsAndItems", d.flingAll());
        GUARD_SECONDS = B.comment("No fall damage after a launch until the player lands, at most this many seconds.")
                .defineInRange("fallGuardSeconds", d.guardTicks() / 20, 1, 120);
        COOLDOWN = B.comment("Ticks before the same player, mob or item can be launched again (20 = 1 s).")
                .defineInRange("cooldownTicks", d.cooldown(), 1, 200);
        for (int t = 0; t < LaunchMath.TIERS; t++) {
            B.push(LaunchMath.TIER_NAMES[t]);
            STEPS[t] = B.comment("Strength steps (right-click steps through them; redstone signal 15 is the top one). Each step is 0.3 blocks a tick faster.")
                    .defineInRange("strengthSteps", d.steps()[t], 1, LaunchMath.MAX_STEPS);
            COST[t] = B.comment("Energy one launch costs.").defineInRange("energyPerLaunch", d.cost()[t], 0L, 1_000_000_000L);
            BUFFER[t] = B.comment("Energy the pad holds.", ConfigFiles.WORLD_RESTART).worldRestart()
                    .defineInRange("buffer", d.buffer()[t], 1L, 1_000_000_000_000L);
            B.pop();
        }
        B.pop();
    }

    private static volatile LaunchMath.Tuning tuning = LaunchMath.Tuning.DEFAULT;

    /** The current numbers (defaults until the file is loaded, e.g. item tooltips on the title screen). */
    public static LaunchMath.Tuning tuning() {
        return tuning;
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER && ConfigFiles.SERVER.isLoaded()) tuning = read();
    }

    /** Leaving a world unloads the SERVER config: back to the defaults until the next world sends its numbers. */
    static void onUnload(ModConfigEvent.Unloading e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) tuning = LaunchMath.Tuning.DEFAULT;
    }

    private static LaunchMath.Tuning read() {
        int[] steps = new int[LaunchMath.TIERS];
        long[] cost = new long[LaunchMath.TIERS], buffer = new long[LaunchMath.TIERS];
        for (int t = 0; t < LaunchMath.TIERS; t++) {
            steps[t] = STEPS[t].get();
            cost[t] = COST[t].get();
            buffer[t] = BUFFER[t].get();
        }
        return new LaunchMath.Tuning(steps, cost, buffer, FLING_ALL.get(), GUARD_SECONDS.get() * 20, COOLDOWN.get());
    }
}
