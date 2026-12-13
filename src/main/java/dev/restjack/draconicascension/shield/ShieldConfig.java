package dev.restjack.draconicascension.shield;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import dev.restjack.draconicascension.DraconicAscension;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/**
 * config/draconicascension-server.toml, section [shieldGauntlet] (#500): how long the shield stays active after a hit,
 * whether it works against other players, the block list, then per tier the radius, how much it holds and its standby
 * and active drain.
 * <p>
 * SERVER config: NeoForge sends it to every player, so tooltips show the server's numbers. The numbers are kept in
 * {@link #tuning()} and {@link #blockList()} and only rebuilt when the file loads, so a tick reads no config values.
 */
public final class ShieldConfig {
    private ShieldConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    public static final ModConfigSpec.IntValue[] RADIUS = new ModConfigSpec.IntValue[ShieldMath.TIERS];
    public static final ModConfigSpec.LongValue[] CAPACITY = new ModConfigSpec.LongValue[ShieldMath.TIERS],
            STANDBY = new ModConfigSpec.LongValue[ShieldMath.TIERS], ACTIVE = new ModConfigSpec.LongValue[ShieldMath.TIERS];
    public static final ModConfigSpec.IntValue ACTIVE_SECONDS;
    public static final ModConfigSpec.BooleanValue PVP;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> BLOCK_LIST;

    static {
        ShieldMath.Tuning d = ShieldMath.Tuning.DEFAULT;
        B.comment("Shield Gauntlet: an area shield worn in a Curios hands slot (or held in the off hand). It keeps hostile mobs",
                "out and stops projectiles and thrown items at its edge, for energy from the gauntlet.", ConfigFiles.LIVE).push("shieldGauntlet");
        ACTIVE_SECONDS = B.comment("Seconds the shield stays active (bright, big drain) after a hit, then back to standby.")
                .defineInRange("activeSeconds", d.activeTicks() / 20, 1, 60);
        PVP = B.comment("The shield also stops other players' projectiles and wakes on their hits, where PvP and teams allow.",
                        "Off: other players and what they shoot or throw pass through. Players are never pushed out.")
                .define("worksInPvp", d.pvp());
        BLOCK_LIST = B.comment("Entities the shield ignores: ids (minecraft:zombie) or tags (#c:bosses). For a projectile, its own",
                        "type or its shooter's. Listed bosses walk through and their shots pass.")
                .defineListAllowEmpty("blockList", ShieldRules.DEFAULT_BLOCK_LIST, () -> "", o -> o instanceof String);
        for (int t = 0; t < ShieldMath.TIERS; t++) {
            B.push(ShieldMath.TIER_NAMES[t]);
            RADIUS[t] = B.comment("Radius of the shield sphere in blocks.").defineInRange("radius", d.radius()[t], 1, ShieldMath.MAX_RADIUS);
            CAPACITY[t] = B.comment("Energy the gauntlet holds.").defineInRange("capacity", d.capacity()[t], 1L, 1_000_000_000_000L);
            STANDBY[t] = B.comment("Energy per tick while the shield waits in standby (20 ticks = 1 s).")
                    .defineInRange("standbyDrain", d.standbyDrain()[t], 0L, 1_000_000_000L);
            ACTIVE[t] = B.comment("Energy per tick while the shield is active after a hit.")
                    .defineInRange("activeDrain", d.activeDrain()[t], 0L, 1_000_000_000L);
            B.pop();
        }
        B.pop();
    }

    private static volatile ShieldMath.Tuning tuning = ShieldMath.Tuning.DEFAULT;
    private static volatile ShieldRules.BlockList blockList = ShieldRules.parse(ShieldRules.DEFAULT_BLOCK_LIST);

    /** The current numbers (defaults until the file is loaded, e.g. item tooltips on the title screen). */
    public static ShieldMath.Tuning tuning() {
        return tuning;
    }

    public static ShieldRules.BlockList blockList() {
        return blockList;
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER && ConfigFiles.SERVER.isLoaded()) {
            tuning = read();
            List<? extends String> lines = BLOCK_LIST.get();
            blockList = ShieldRules.parse(lines);
            for (String bad : ShieldRules.bad(lines)) DraconicAscension.LOG.warn("[shieldGauntlet] blockList: skipped \"{}\" (not an id or #tag)", bad);
        }
    }

    /** Leaving a world unloads the SERVER config: back to the defaults until the next world sends its numbers. */
    static void onUnload(ModConfigEvent.Unloading e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) {
            tuning = ShieldMath.Tuning.DEFAULT;
            blockList = ShieldRules.parse(ShieldRules.DEFAULT_BLOCK_LIST);
        }
    }

    private static ShieldMath.Tuning read() {
        int[] radius = new int[ShieldMath.TIERS];
        long[] capacity = new long[ShieldMath.TIERS], standby = new long[ShieldMath.TIERS], active = new long[ShieldMath.TIERS];
        for (int t = 0; t < ShieldMath.TIERS; t++) {
            radius[t] = RADIUS[t].get();
            capacity[t] = CAPACITY[t].get();
            standby[t] = STANDBY[t].get();
            active[t] = ACTIVE[t].get();
        }
        return new ShieldMath.Tuning(radius, capacity, standby, active, ACTIVE_SECONDS.get() * 20, PVP.get());
    }
}
