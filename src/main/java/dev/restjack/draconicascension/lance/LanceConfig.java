package dev.restjack.draconicascension.lance;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * config/draconicascension-server.toml, section [chaosLance] (#374): the cooldown and whether the beam may hurt other
 * players, then per tier the damage, beam length, energy per shot, how much it holds and how many it pierces. #428: then
 * [chaosLance.creative], the Creative Chaos Lance's own damage, length, targets and wait (no energy).
 * <p>
 * SERVER config: NeoForge sends it to every player, so tooltips show the server's numbers. The numbers are kept in
 * {@link #tuning()} and only rebuilt when the file loads, so a shot reads no config values.
 */
public final class LanceConfig {
    private LanceConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    public static final ModConfigSpec.DoubleValue[] DAMAGE = new ModConfigSpec.DoubleValue[LanceMath.TIERS];
    public static final ModConfigSpec.IntValue[] RANGE = new ModConfigSpec.IntValue[LanceMath.TIERS], PIERCE = new ModConfigSpec.IntValue[LanceMath.TIERS];
    public static final ModConfigSpec.LongValue[] COST = new ModConfigSpec.LongValue[LanceMath.TIERS], CAPACITY = new ModConfigSpec.LongValue[LanceMath.TIERS];
    public static final ModConfigSpec.IntValue COOLDOWN;
    public static final ModConfigSpec.BooleanValue HIT_PLAYERS;
    /** #428: the Creative Chaos Lance. */
    public static final ModConfigSpec.DoubleValue CREATIVE_DAMAGE;
    public static final ModConfigSpec.IntValue CREATIVE_RANGE, CREATIVE_PIERCE, CREATIVE_COOLDOWN;

    static {
        LanceMath.Tuning d = LanceMath.Tuning.DEFAULT;
        B.comment("Chaos Lance: a hand-held beam weapon. Each shot takes energy from the lance; Rift charging refills it.", ConfigFiles.LIVE).push("chaosLance");
        COOLDOWN = B.comment("Ticks between two shots of the same player (20 = 1 s).")
                .defineInRange("cooldownTicks", d.cooldown(), 1, 1200);
        HIT_PLAYERS = B.comment("The beam may hurt other players, where PvP and teams allow. Off: it passes through them.")
                .define("hitPlayers", d.hitPlayers());
        for (int t = 0; t < LanceMath.TIERS; t++) {
            B.push(LanceMath.TIER_NAMES[t]);
            DAMAGE[t] = B.comment("Damage to each thing the beam hits (2 = one heart).").defineInRange("damage", d.damage()[t], 0.0, 10_000.0);
            RANGE[t] = B.comment("Beam length in blocks. It stops at the first solid block.").defineInRange("range", d.range()[t], 1, LanceMath.MAX_RANGE);
            PIERCE[t] = B.comment("The most living things one beam hits, nearest first.").defineInRange("pierce", d.pierce()[t], 1, 64);
            COST[t] = B.comment("Energy one shot costs, hit or miss.").defineInRange("energyPerShot", d.cost()[t], 0L, 1_000_000_000_000L);
            CAPACITY[t] = B.comment("Energy the lance holds.").defineInRange("capacity", d.capacity()[t], 1L, 1_000_000_000_000L);
            B.pop();
        }
        LanceMath.Creative c = LanceMath.Creative.DEFAULT;
        B.comment("#428: the Creative Chaos Lance (creative tab only, no recipe). It needs no energy. Its damage, length and",
                "targets are never below the Chaotic lance's, and its wait never longer than cooldownTicks.").push("creative");
        CREATIVE_DAMAGE = B.comment("Damage to each thing the beam hits (2 = one heart).").defineInRange("damage", c.damage(), 0.0, 10_000.0);
        CREATIVE_RANGE = B.comment("Beam length in blocks. It stops at the first solid block.").defineInRange("range", c.range(), 1, LanceMath.MAX_RANGE);
        CREATIVE_PIERCE = B.comment("The most living things one beam hits, nearest first.").defineInRange("pierce", c.pierce(), 1, 64);
        CREATIVE_COOLDOWN = B.comment("Ticks between two of its shots (0 = no wait).").defineInRange("cooldownTicks", c.cooldown(), 0, 1200);
        B.pop();
        B.pop();
    }

    private static volatile LanceMath.Tuning tuning = LanceMath.Tuning.DEFAULT;
    private static volatile LanceMath.Creative creative = LanceMath.Creative.DEFAULT;

    /** The current numbers (defaults until the file is loaded, e.g. item tooltips on the title screen). */
    public static LanceMath.Tuning tuning() {
        return tuning;
    }

    /** #428: the Creative lance's numbers (defaults until the file is loaded). */
    public static LanceMath.Creative creative() {
        return creative;
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER && ConfigFiles.SERVER.isLoaded()) {
            tuning = read();
            creative = new LanceMath.Creative(CREATIVE_DAMAGE.get(), CREATIVE_RANGE.get(), CREATIVE_PIERCE.get(), CREATIVE_COOLDOWN.get());
        }
    }

    /** Leaving a world unloads the SERVER config: back to the defaults until the next world sends its numbers. */
    static void onUnload(ModConfigEvent.Unloading e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) {
            tuning = LanceMath.Tuning.DEFAULT;
            creative = LanceMath.Creative.DEFAULT;
        }
    }

    private static LanceMath.Tuning read() {
        double[] damage = new double[LanceMath.TIERS];
        int[] range = new int[LanceMath.TIERS], pierce = new int[LanceMath.TIERS];
        long[] cost = new long[LanceMath.TIERS], capacity = new long[LanceMath.TIERS];
        for (int t = 0; t < LanceMath.TIERS; t++) {
            damage[t] = DAMAGE[t].get();
            range[t] = RANGE[t].get();
            pierce[t] = PIERCE[t].get();
            cost[t] = COST[t].get();
            capacity[t] = CAPACITY[t].get();
        }
        return new LanceMath.Tuning(damage, range, cost, capacity, pierce, COOLDOWN.get(), HIT_PLAYERS.get());
    }
}
