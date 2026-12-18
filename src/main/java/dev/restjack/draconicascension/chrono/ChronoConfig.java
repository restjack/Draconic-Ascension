package dev.restjack.draconicascension.chrono;

import dev.restjack.draconicascension.Config;
import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

import static dev.restjack.draconicascension.chrono.ChronoLogic.TIERS;
import static dev.restjack.draconicascension.chrono.ChronoLogic.TIER_NAMES;

/**
 * config/draconicascension-server.toml, section [chronoCrystal] (#512): the base cost, the multiplier cap, the blocked
 * list, and the radius limit and buffer per tier. Synced to players, so the screen and tooltip show the server's
 * numbers. The numbers are kept in {@link #tuning()} and only rebuilt when the file loads, so a tick reads no config.
 */
public final class ChronoConfig {
    private ChronoConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    private static final ModConfigSpec.LongValue BASE;
    private static final ModConfigSpec.IntValue CAP, CREATIVE_RADIUS, BURST_MULT, BURST_SECONDS, BURST_COOLDOWN;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> BLOCKED;
    private static final ModConfigSpec.BooleanValue DA_BLOCKS;
    private static final ModConfigSpec.IntValue[] RADIUS = new ModConfigSpec.IntValue[TIERS];
    private static final ModConfigSpec.LongValue[] BUFFER = new ModConfigSpec.LongValue[TIERS];

    static {
        ChronoLogic.Tuning d = ChronoLogic.Tuning.DEFAULT;
        B.comment("Chrono Crystal: speeds up machines (block entities) and growth (random ticks) in a cube around it, for energy.",
                "The recipes and the crystals' work are behind the chronoCrystal feature switch.", ConfigFiles.LIVE).push("chronoCrystal");
        BASE = B.comment("Base energy (OP) per sped-up block per tick. A crystal pays base x 1.5 x its multiplier for each block:",
                "2x pays 3 x base, 4x 6 x base, 8x 12 x base, 16x 24 x base. Short of that it speeds up nothing.")
                .defineInRange("baseCostPerBlock", d.baseCost(), 0L, 1_000_000_000L);
        CAP = B.comment("The most any crystal speeds up: a higher tier runs at this cap. The Creative crystal always runs at it.")
                .defineInRange("maxMultiplier", d.maxMultiplier(), 1, 256);
        BLOCKED = B.comment("Blocks never sped up, on top of the block tag draconicascension:chrono_blocked (spawners, Chrono Crystals,",
                        "reactors, storage, energy crystals, wards, the Chaos Crux and Feeder, AgriTech planters). Growth only speeds up the",
                        "block tag draconicascension:chrono_growth. Patterns: an id (\"minecraft:hopper\"), a tag (\"#c:chests\") or a whole mod (\"@somemod\").")
                .defineListAllowEmpty("blocked", List.of(), () -> "", o -> o instanceof String);
        DA_BLOCKS = B.comment("#587: false stops every Chrono Crystal and Chrono burst speeding up Draconic Ascension blocks (machines, the",
                        "Crystal Quarry). To stop only some, list their ids in blocked, e.g. \"draconicascension:chaotic_quarry_controller\".")
                .define("speedDaBlocks", d.daBlocks());
        CREATIVE_RADIUS = B.comment("The Creative crystal's radius limit.").defineInRange("creativeRadius", d.creativeRadius(), 1, 16);
        ChronoLogic.Burst db = ChronoLogic.Burst.DEFAULT;
        B.comment("#513: the Chrono burst of a Shield Gauntlet with the Chrono Burst Module: it speeds up the machine the wearer",
                "looks at for a short time. It pays base x 1.5 x its multiplier a tick from the gauntlet, like a crystal.").push("burst");
        BURST_MULT = B.comment("The burst's speed. Never above maxMultiplier.").defineInRange("multiplier", db.multiplier(), 1, 256);
        BURST_SECONDS = B.comment("How long a burst lasts, in seconds.").defineInRange("seconds", db.ticks() / 20, 1, 3600);
        BURST_COOLDOWN = B.comment("The wait after a burst ends before the next one, in seconds.").defineInRange("cooldownSeconds", db.cooldown() / 20, 0, 86400);
        B.pop();
        for (int t = 0; t < TIERS; t++) {
            B.push(TIER_NAMES[t]);
            RADIUS[t] = B.comment("Radius limit: the crystal covers a cube 2 x radius + 1 blocks wide.").defineInRange("radius", d.radius()[t], 1, 16);
            BUFFER[t] = B.comment("Energy buffer, OP.").defineInRange("bufferOP", d.buffer()[t], 1_000L, Long.MAX_VALUE / 4);
            B.pop();
        }
        B.pop();
    }

    private static volatile ChronoLogic.Tuning tuning = ChronoLogic.Tuning.DEFAULT;
    private static volatile ChronoLogic.Burst burst = ChronoLogic.Burst.DEFAULT;

    /** #513: the burst numbers (defaults until the file is loaded). */
    public static ChronoLogic.Burst burst() {
        return burst;
    }

    /** The current numbers (defaults until the file is loaded). */
    public static ChronoLogic.Tuning tuning() {
        return tuning;
    }

    /** The feature switch: off (the default) stops placed crystals too. */
    public static boolean featureOn() {
        var v = Config.featureValue(Chronos.FEATURE);
        return v != null && ConfigFiles.COMMON.isLoaded() && v.getAsBoolean();
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER && ConfigFiles.SERVER.isLoaded()) {
            tuning = read();
            burst = new ChronoLogic.Burst(BURST_MULT.get(), BURST_SECONDS.get() * 20, BURST_COOLDOWN.get() * 20);
        }
    }

    /** Leaving a world unloads the SERVER config: back to the defaults until the next world sends its numbers. */
    static void onUnload(ModConfigEvent.Unloading e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) {
            tuning = ChronoLogic.Tuning.DEFAULT;
            burst = ChronoLogic.Burst.DEFAULT;
        }
    }

    private static ChronoLogic.Tuning read() {
        int[] radius = new int[TIERS];
        long[] buffer = new long[TIERS];
        for (int t = 0; t < TIERS; t++) {
            radius[t] = RADIUS[t].get();
            buffer[t] = BUFFER[t].get();
        }
        return new ChronoLogic.Tuning(BASE.get(), CAP.get(), radius, CREATIVE_RADIUS.get(), buffer, List.copyOf(BLOCKED.get()), DA_BLOCKS.get());
    }
}
