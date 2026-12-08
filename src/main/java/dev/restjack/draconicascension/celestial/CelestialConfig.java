package dev.restjack.draconicascension.celestial;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import dev.restjack.draconicascension.DraconicAscension;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Arrays;

import static dev.restjack.draconicascension.celestial.CelestialLogic.*;

/**
 * config/draconicascension-server.toml (SERVER config, synced to players on login and reload).
 * Changes apply when the file is saved (also while running). Outside a world {@link #tuning()} returns the defaults.
 */
public final class CelestialConfig {
    private CelestialConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    public static final ModConfigSpec.BooleanValue ENABLED, NOTICE_DEFAULT;
    private static final ModConfigSpec.LongValue[] BUFFER = new ModConfigSpec.LongValue[4], WEATHER = new ModConfigSpec.LongValue[4],
            STORM = new ModConfigSpec.LongValue[4], LOCK = new ModConfigSpec.LongValue[4];
    private static final ModConfigSpec.IntValue[] PER_TICK = new ModConfigSpec.IntValue[4], DAYS = new ModConfigSpec.IntValue[4],
            WARP = new ModConfigSpec.IntValue[4], COOLDOWN = new ModConfigSpec.IntValue[4];
    private static final ModConfigSpec.EnumValue<?>[] RULE = new ModConfigSpec.EnumValue<?>[4];
    private static final ModConfigSpec.LongValue SPEED;

    /** Config-facing names for the permission rule. */
    public enum Rule { ANYONE, TEAM, OP }

    static {
        Tuning d = Tuning.DEFAULT;
        B.comment("Celestial Manipulator: the Wyvern, Draconic and Chaotic tiers. Drake is Draconic Evolution's own block and keeps DE's settings.",
                "Weather and the Overworld clock are shared by every dimension in Minecraft 26.1, so every tier changes them for the whole server.", ConfigFiles.LIVE)
                .push("celestialManipulator");
        ENABLED = B.comment("Master switch: when false, the DA tiers do nothing (no actions, no weather lock, no time speed).").define("enabled", true);
        NOTICE_DEFAULT = B.comment("New blocks start with the chat notice on (tells everyone who changed the time, weather, weather lock or time speed).").define("noticeByDefault", false);
        for (int t = WYVERN; t <= CHAOTIC; t++) {
            B.push(TIER_NAMES[t]);
            BUFFER[t] = B.comment("Energy buffer, OP.").defineInRange("bufferOP", d.buffer()[t], 1L, Long.MAX_VALUE / 4);
            WEATHER[t] = B.comment("OP to clear the sky or start rain.").defineInRange("weatherCost", d.weatherCost()[t], 0L, Long.MAX_VALUE / 4);
            STORM[t] = B.comment("OP to start a thunderstorm.").defineInRange("stormCost", d.stormCost()[t], 0L, Long.MAX_VALUE / 4);
            PER_TICK[t] = B.comment("OP per tick of time skipped (a day is 24,000 ticks).").defineInRange("opPerSkippedTick", d.opPerSkippedTick()[t], 0, 1_000_000);
            DAYS[t] = B.comment("Longest skip, in days.").defineInRange("maxSkipDays", d.maxDays()[t], 1, 365);
            WARP[t] = B.comment("Game ticks wound on per real tick during a skip.").defineInRange("skipSpeed", d.warpRate()[t], 1, 24_000);
            COOLDOWN[t] = B.comment("Seconds before any block of this tier can run another action after one starts (server-wide; saved across restarts). Operators skip it.")
                    .defineInRange("cooldownSeconds", d.cooldownSeconds()[t], 0, 86_400);
            RULE[t] = B.comment("Who may use it: ANYONE (the owner-lock toggle still works), TEAM (owner, owner's team, operators), OP (operators only).",
                    "The single-player host always counts as an operator.").defineEnum("rule", Rule.values()[d.rule()[t]]);
            if (hasLock(t)) LOCK[t] = B.comment("Weather lock: OP per tick while it holds the weather.").defineInRange("weatherLockOpPerTick", d.lockPerTick()[t], 0L, 1_000_000_000L);
            B.pop();
        }
        SPEED = B.comment("Chaotic time speed: OP per tick for each step away from normal (1/2 and 2 = one step, 1/4 and 4 = two, 0 and 8 = three).")
                .defineInRange("timeSpeedOpPerTickPerStep", d.speedPerStep(), 0L, 1_000_000_000L);
        B.pop();
    }


    private static volatile Tuning tuning = Tuning.DEFAULT;

    public static Tuning tuning() {
        return tuning;
    }

    public static boolean enabled() {
        return !ConfigFiles.SERVER.isLoaded() || ENABLED.get();
    }

    public static boolean noticeByDefault() {
        return !ConfigFiles.SERVER.isLoaded() || NOTICE_DEFAULT.get();
    }

    /** Leaving a world unloads the SERVER config: back to the defaults until the next world sends its numbers. */
    static void onUnload(ModConfigEvent.Unloading e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) tuning = Tuning.DEFAULT;
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() != ConfigFiles.SERVER || !ConfigFiles.SERVER.isLoaded()) return;
        Tuning d = Tuning.DEFAULT;
        long[] buf = d.buffer().clone(), wea = d.weatherCost().clone(), sto = d.stormCost().clone(), lock = d.lockPerTick().clone();
        int[] per = d.opPerSkippedTick().clone(), days = d.maxDays().clone(), warp = d.warpRate().clone(), cd = d.cooldownSeconds().clone(),
                rule = d.rule().clone();
        for (int t = WYVERN; t <= CHAOTIC; t++) {
            buf[t] = BUFFER[t].get();
            wea[t] = WEATHER[t].get();
            sto[t] = STORM[t].get();
            per[t] = PER_TICK[t].get();
            days[t] = DAYS[t].get();
            warp[t] = WARP[t].get();
            cd[t] = COOLDOWN[t].get();
            rule[t] = ((Rule) RULE[t].get()).ordinal();
            if (LOCK[t] != null) lock[t] = LOCK[t].get();
        }
        tuning = new Tuning(buf, wea, sto, per, days, warp, cd, rule, lock, SPEED.get());
        DraconicAscension.LOG.info("Celestial Manipulator config: buffer {}, weather {} / storm {}, {} OP per skipped tick, max days {}, rules {}, lock {} OP/t, speed {} OP/t per step",
                Arrays.toString(buf), Arrays.toString(wea), Arrays.toString(sto), Arrays.toString(per), Arrays.toString(days),
                Arrays.toString(rule), Arrays.toString(lock), SPEED.get());
    }
}
