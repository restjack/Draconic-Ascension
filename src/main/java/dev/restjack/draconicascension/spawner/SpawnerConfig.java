package dev.restjack.draconicascension.spawner;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import dev.restjack.draconicascension.DraconicAscension;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Arrays;
import java.util.List;

import static dev.restjack.draconicascension.spawner.SpawnerLogic.TIERS;
import static dev.restjack.draconicascension.spawner.SpawnerLogic.TIER_NAMES;

/**
 * The {@code [soulSpawner]} section of config/draconicascension-server.toml (#16), the {@code GrinderConfig} pattern:
 * a SERVER config, sent to players, so tooltips and Jade show the server's numbers. Changes apply when the file is
 * saved. Draconic Evolution's {@code spawnerList}, {@code spawnerListWhiteList} and {@code allowBossSouls} are also
 * checked at spawn time.
 */
public final class SpawnerConfig {
    private SpawnerConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    public static final ModConfigSpec.BooleanValue ENABLED, OBEY_MOB_CAP;
    private static final ModConfigSpec.IntValue NEARBY, PER_TICK, KEEP;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> BLOCKED;
    private static final ModConfigSpec.IntValue[] MIN = new ModConfigSpec.IntValue[TIERS], MAX = new ModConfigSpec.IntValue[TIERS],
            PER_SPAWN = new ModConfigSpec.IntValue[TIERS], LOCAL_CAP = new ModConfigSpec.IntValue[TIERS], OP_PER_HP = new ModConfigSpec.IntValue[TIERS];
    private static final ModConfigSpec.LongValue[] BUFFER = new ModConfigSpec.LongValue[TIERS], INPUT = new ModConfigSpec.LongValue[TIERS];
    private static final ModConfigSpec.BooleanValue[] IGNORE_RULES = new ModConfigSpec.BooleanValue[TIERS];
    /** #313: upgrade card slots and the player check, per tier; the cards' own numbers. */
    private static final ModConfigSpec.IntValue[] UP_SLOTS = new ModConfigSpec.IntValue[TIERS], PLAYER_RANGE = new ModConfigSpec.IntValue[TIERS];
    private static final ModConfigSpec.IntValue SPEED_DELAY, COUNT_PCT, RANGE_AREA, RANGE_PLAYER;
    private static final ModConfigSpec.IntValue[] CARD_COST = new ModConfigSpec.IntValue[SpawnerUpgrades.Kind.values().length];

    static {
        SpawnerLogic.Tuning d = SpawnerLogic.Tuning.DEFAULT;
        SpawnerUpgrades.Tuning up = SpawnerUpgrades.Tuning.DEFAULT;
        B.comment("Soul Spawner: the Wyvern, Draconic and Chaotic tiers above Draconic Evolution's Stabilized Spawner.",
                "Draconic Evolution's spawnerList, spawnerListWhiteList and allowBossSouls are checked when it spawns.", ConfigFiles.LIVE).push("soulSpawner");
        ENABLED = B.comment("Master switch: when false, the Soul Spawners spawn nothing.").define("enabled", true);
        NEARBY = B.comment("A Soul Spawner waits while this many mobs (any kind) are within 16 blocks of it.")
                .defineInRange("maxMobsNearby", d.maxMobsNearby(), 1, 1000);
        PER_TICK = B.comment("Most mobs all Soul Spawners in one dimension make in one tick; the rest wait a tick.")
                .defineInRange("maxSpawnsPerTick", d.maxSpawnsPerTick(), 1, 10_000);
        OBEY_MOB_CAP = B.comment("Also stop at the dimension's natural mob cap for the mob's kind (hostile, animal, ...).",
                "Off by default, as vanilla and Draconic Evolution spawners.").define("obeyMobCap", d.obeyMobCap());
        KEEP = B.comment("Seconds a spawned mob is kept from despawning (Draconic Evolution's spawner: 30).")
                .defineInRange("keepSeconds", d.keepSeconds(), 0, 3600);
        BLOCKED = B.comment("Mobs the Soul Spawners never make, on top of Draconic Evolution's spawnerList: mob ids",
                        "(\"minecraft:wither\") or a whole mod (\"somemod:*\"). Draconic's list also changes which souls drop; this one does not.")
                .defineListAllowEmpty("blockedMobs", List.of(), () -> "", o -> o instanceof String);
        for (int t = 0; t < TIERS; t++) {
            B.push(TIER_NAMES[t]);
            MIN[t] = B.comment("Shortest wait between spawns, in ticks.").defineInRange("minDelayTicks", d.minDelay()[t], 1, 72_000);
            MAX[t] = B.comment("Longest wait between spawns, in ticks (below the shortest counts as the shortest).")
                    .defineInRange("maxDelayTicks", d.maxDelay()[t], 1, 72_000);
            PER_SPAWN[t] = B.comment("Mobs made in each spawn.").defineInRange("mobsPerSpawn", d.perSpawn()[t], 1, 64);
            LOCAL_CAP[t] = B.comment("It waits while this many mobs of the soul's kind are in its spawn area plus 4 blocks.")
                    .defineInRange("localCap", d.localCap()[t], 1, 1000);
            OP_PER_HP[t] = B.comment("OP per health point of the mob made, at least 5 points.")
                    .defineInRange("opPerHealthPoint", d.opPerHealth()[t], 0, 1_000_000);
            BUFFER[t] = B.comment("Energy buffer, OP.").defineInRange("bufferOP", d.buffer()[t], 1_000L, Long.MAX_VALUE / 4);
            INPUT[t] = B.comment("Most OP per tick it takes in.").defineInRange("inputPerTick", d.input()[t], 1L, Long.MAX_VALUE / 4);
            IGNORE_RULES[t] = B.comment("Ignore the mob's own spawn rules (light level, ground). Free space is always needed.")
                    .define("ignoreSpawnRules", d.ignoreSpawnRules()[t]);
            UP_SLOTS[t] = B.comment("Upgrade card slots that work on this tier (#313).").defineInRange("upgradeSlots", up.slots()[t], 0, SpawnerUpgrades.MAX_SLOTS);
            PLAYER_RANGE[t] = B.comment("It waits until a player is this many blocks away or closer. 0: no player needed (the default).",
                    "The No Player card removes the check; the Range card makes it longer.").defineInRange("playerRange", up.playerRange()[t], 0, 128);
            B.pop();
        }
        B.comment("Soul Spawner upgrade cards (#313). Each card in use adds its cost percent to the OP every mob costs.").push("upgrades");
        SPEED_DELAY = B.comment("Speed card: the waits between spawns, in percent of the tier's.").defineInRange("speedDelayPercent", up.speedDelayPercent(), 10, 100);
        COUNT_PCT = B.comment("Count card: mobs each spawn, in percent of the tier's (at least one more).").defineInRange("countPercent", up.countPercent(), 100, 400);
        RANGE_AREA = B.comment("Range card: the spawn area reaches this many blocks around on X and Z (without it: 4).")
                .defineInRange("rangeSpawnArea", up.rangeSpawnArea(), SpawnerLogic.SPAWN_RANGE, SpawnerUpgrades.MAX_RANGE);
        RANGE_PLAYER = B.comment("Range card: the player check, in percent of the tier's playerRange.").defineInRange("rangePlayerPercent", up.rangePlayerPercent(), 100, 1000);
        for (SpawnerUpgrades.Kind k : SpawnerUpgrades.Kind.values())
            CARD_COST[k.ordinal()] = B.comment("Extra OP a mob while this card is in use, in percent. A card that does nothing here costs nothing.")
                    .defineInRange(k.configId() + "CostPercent", up.cost(k), 0, 1000);
        B.pop();
        B.pop();
    }

    private static volatile SpawnerLogic.Tuning tuning = SpawnerLogic.Tuning.DEFAULT;
    private static volatile List<String> blocked = List.of();
    private static volatile SpawnerUpgrades.Tuning upgrades = SpawnerUpgrades.Tuning.DEFAULT;

    /** #313: the upgrade cards' numbers. */
    public static SpawnerUpgrades.Tuning upgrades() {
        return upgrades;
    }

    /** GameTests only (#313): swaps the upgrade numbers; returns the old ones. */
    static SpawnerUpgrades.Tuning swapUpgradesForTest(SpawnerUpgrades.Tuning t) {
        SpawnerUpgrades.Tuning old = upgrades;
        upgrades = t;
        return old;
    }

    /** {@code blockedMobs}: DA's own list of mobs the Soul Spawners never make (empty outside a world). */
    public static List<String> blockedMobs() {
        return blocked;
    }

    public static SpawnerLogic.Tuning tuning() {
        return tuning;
    }

    /**
     * GameTests only (#227): swaps the numbers and the blocked list; returns the old ones as {@code Object[]{tuning, blocked}}
     * so the test puts them back in the same tick.
     */
    static Object[] swapForTest(SpawnerLogic.Tuning t, List<String> b) {
        Object[] old = {tuning, blocked};
        tuning = t;
        blocked = List.copyOf(b);
        return old;
    }

    @SuppressWarnings("unchecked")
    static void restoreForTest(Object[] old) {
        tuning = (SpawnerLogic.Tuning) old[0];
        blocked = (List<String>) old[1];
    }

    /** The master switch (true outside a world: tooltips then show the defaults). */
    public static boolean enabled() {
        return !ConfigFiles.SERVER.isLoaded() || ENABLED.get();
    }

    /** Left the world (or the server stopped): back to the defaults until the next world's config loads. */
    static void onUnload(ModConfigEvent e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) {
            tuning = SpawnerLogic.Tuning.DEFAULT;
            blocked = List.of();
            upgrades = SpawnerUpgrades.Tuning.DEFAULT;
        }
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() != ConfigFiles.SERVER || !ConfigFiles.SERVER.isLoaded()) return;
        int[] min = new int[TIERS], max = new int[TIERS], per = new int[TIERS], cap = new int[TIERS], op = new int[TIERS];
        long[] buf = new long[TIERS], in = new long[TIERS];
        boolean[] ignore = new boolean[TIERS];
        int[] slots = new int[TIERS], player = new int[TIERS], cost = new int[CARD_COST.length];
        for (int t = 0; t < TIERS; t++) {
            min[t] = MIN[t].get();
            max[t] = Math.max(min[t], MAX[t].get());
            per[t] = PER_SPAWN[t].get();
            cap[t] = LOCAL_CAP[t].get();
            op[t] = OP_PER_HP[t].get();
            buf[t] = BUFFER[t].get();
            in[t] = INPUT[t].get();
            ignore[t] = IGNORE_RULES[t].get();
            slots[t] = UP_SLOTS[t].get();
            player[t] = PLAYER_RANGE[t].get();
        }
        for (int k = 0; k < cost.length; k++) cost[k] = CARD_COST[k].get();
        upgrades = new SpawnerUpgrades.Tuning(slots, player, SPEED_DELAY.get(), COUNT_PCT.get(), RANGE_AREA.get(), RANGE_PLAYER.get(), cost);
        blocked = List.copyOf(BLOCKED.get().stream().map(String::valueOf).toList());
        tuning = new SpawnerLogic.Tuning(min, max, per, cap, op, buf, in, ignore, NEARBY.get(), PER_TICK.get(), OBEY_MOB_CAP.get(), KEEP.get());
        DraconicAscension.LOG.info("Soul Spawner config: delay {}-{} ticks x{} mobs, local cap {}, {} OP/HP, buffer {} in {}, nearby cap {}, {} a tick, blocked {}",
                Arrays.toString(min), Arrays.toString(max), Arrays.toString(per), Arrays.toString(cap), Arrays.toString(op),
                Arrays.toString(buf), Arrays.toString(in), NEARBY.get(), PER_TICK.get(), blocked);
        DraconicAscension.LOG.info("Soul Spawner upgrades: slots {}, player range {}, speed {}%, count {}%, range {}, cost % {}",
                Arrays.toString(slots), Arrays.toString(player), SPEED_DELAY.get(), COUNT_PCT.get(), RANGE_AREA.get(), Arrays.toString(cost));
    }
}
