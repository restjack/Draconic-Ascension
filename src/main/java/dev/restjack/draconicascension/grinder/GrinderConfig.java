package dev.restjack.draconicascension.grinder;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import dev.restjack.draconicascension.DraconicAscension;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Arrays;

import static dev.restjack.draconicascension.grinder.GrinderLogic.TIERS;
import static dev.restjack.draconicascension.grinder.GrinderLogic.TIER_NAMES;

/**
 * {@code config/draconicascension-server.toml} (a SERVER config; NeoForge 26.1 keeps these in {@code config/}). Changes apply when the file is saved
 * (also while running). NeoForge sends the server's file to each player at login and on every change, so screens and
 * tooltips show the server's numbers; outside a world (main menu, JEI before joining) {@link #tuning()} is the defaults.
 * Draconic Evolution's own Grinder keeps its numbers in DE's config; its player switch and blacklist apply to these too.
 */
public final class GrinderConfig {
    private GrinderConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    public static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.IntValue[] SIZE = new ModConfigSpec.IntValue[TIERS], LOOTING = new ModConfigSpec.IntValue[TIERS],
            INTERVAL = new ModConfigSpec.IntValue[TIERS], PER_STRIKE = new ModConfigSpec.IntValue[TIERS],
            OP_PER_HP = new ModConfigSpec.IntValue[TIERS], XP_TANK = new ModConfigSpec.IntValue[TIERS];
    private static final ModConfigSpec.LongValue[] BUFFER = new ModConfigSpec.LongValue[TIERS], INPUT = new ModConfigSpec.LongValue[TIERS];

    static {
        GrinderLogic.Tuning d = GrinderLogic.Tuning.DEFAULT;
        B.comment("Mob Grinder: the Wyvern, Draconic and Chaotic tiers above Draconic Evolution's Grinder.",
                "Draconic Evolution's allowGrindingPlayers and grinderBlackList apply to these too.", ConfigFiles.LIVE).push("mobGrinder");
        ENABLED = B.comment("Master switch: when false, the tiered grinders kill nothing.").define("enabled", true);
        for (int t = 0; t < TIERS; t++) {
            B.push(TIER_NAMES[t]);
            SIZE[t] = B.comment("Largest kill zone size: the zone is a cube (2 x size - 1) blocks wide in front of the grinder (DE's Grinder: 4 = 7x7x7).")
                    .defineInRange("maxZoneSize", d.maxSize()[t], 1, 32);
            LOOTING[t] = B.comment("Looting level used for every kill (the weapon's own Looting counts if it is higher; they do not add up).")
                    .defineInRange("looting", d.looting()[t], 0, 10);
            INTERVAL[t] = B.comment("Ticks between strikes (DE's Grinder: 5).").defineInRange("strikeIntervalTicks", d.interval()[t], 1, 200);
            PER_STRIKE[t] = B.comment("Mobs hit in each strike.").defineInRange("mobsPerStrike", d.perStrike()[t], 1, 64);
            OP_PER_HP[t] = B.comment("OP per health point of the mob killed, at least 5 points (DE's Grinder: 80).")
                    .defineInRange("opPerHealthPoint", d.opPerHealth()[t], 0, 1_000_000);
            BUFFER[t] = B.comment("Energy buffer, OP.").defineInRange("bufferOP", d.buffer()[t], 1_000L, Long.MAX_VALUE / 4);
            INPUT[t] = B.comment("Most OP per tick it takes in.").defineInRange("inputPerTick", d.input()[t], 1L, Long.MAX_VALUE / 4);
            XP_TANK[t] = B.comment("XP points the tank holds (liquid XP: 20 mB a point).").defineInRange("xpTank", d.xpTank()[t], 0, Integer.MAX_VALUE / 32);
            B.pop();
        }
        B.pop();
    }


    private static volatile GrinderLogic.Tuning tuning = GrinderLogic.Tuning.DEFAULT;

    public static GrinderLogic.Tuning tuning() {
        return tuning;
    }

    public static boolean enabled() {
        return !ConfigFiles.SERVER.isLoaded() || ENABLED.get();
    }

    /** Left the world (or the server stopped): back to the defaults until the next world's config loads. */
    static void onUnload(ModConfigEvent e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) tuning = GrinderLogic.Tuning.DEFAULT;
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() != ConfigFiles.SERVER || !ConfigFiles.SERVER.isLoaded()) return;
        int[] size = new int[TIERS], loot = new int[TIERS], iv = new int[TIERS], per = new int[TIERS], op = new int[TIERS], xp = new int[TIERS];
        long[] buf = new long[TIERS], in = new long[TIERS];
        for (int t = 0; t < TIERS; t++) {
            size[t] = SIZE[t].get();
            loot[t] = LOOTING[t].get();
            iv[t] = INTERVAL[t].get();
            per[t] = PER_STRIKE[t].get();
            op[t] = OP_PER_HP[t].get();
            buf[t] = BUFFER[t].get();
            in[t] = INPUT[t].get();
            xp[t] = XP_TANK[t].get();
        }
        tuning = new GrinderLogic.Tuning(size, loot, iv, per, op, buf, in, xp);
        DraconicAscension.LOG.info("Mob Grinder config: zone {} looting {} every {} ticks x{} mobs, {} OP/HP, buffer {} in {}, XP tank {}",
                Arrays.toString(size), Arrays.toString(loot), Arrays.toString(iv), Arrays.toString(per), Arrays.toString(op),
                Arrays.toString(buf), Arrays.toString(in), Arrays.toString(xp));
    }
}
