package dev.restjack.draconicascension.repair;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import dev.restjack.draconicascension.DraconicAscension;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.repair.RepairLogic.TIERS;
import static dev.restjack.draconicascension.repair.RepairLogic.TIER_NAMES;

/**
 * config/draconicascension-server.toml, section [repairStation] (#421): the master switch, the cost of a point, the
 * tier rules, the blocklist, the optional worn counter, and speed, store and input per tier (#602: Drake to Chaotic, with
 * ticksPerPoint and costPercent).
 * <p>
 * SERVER config: NeoForge sends it to every player, so tooltips and the screen show the server's numbers. The numbers
 * are kept in {@link #tuning()} and only rebuilt when the file loads, so a tick reads no config values.
 */
public final class RepairConfig {
    private RepairConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    public static final ModConfigSpec.BooleanValue ENABLED, WORN;
    private static final ModConfigSpec.LongValue OP_PER_POINT;
    private static final ModConfigSpec.DoubleValue MISSING_SCALE, ENCHANT_SCALE, WORN_STEP;
    private static final ModConfigSpec.IntValue WORN_MAX;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> RULES, BLOCKLIST;
    private static final ModConfigSpec.ConfigValue<String> OTHER_TIER;
    private static final ModConfigSpec.IntValue[] SPEED = new ModConfigSpec.IntValue[TIERS], TICKS = new ModConfigSpec.IntValue[TIERS],
            COST = new ModConfigSpec.IntValue[TIERS];
    /** #602: the section's one-time update marker ({@link RepairRulesMigration}). */
    public static final ModConfigSpec.ConfigValue<Integer> VERSION;
    private static final ModConfigSpec.LongValue[] BUFFER = new ModConfigSpec.LongValue[TIERS], INPUT = new ModConfigSpec.LongValue[TIERS];

    static {
        RepairLogic.Tuning d = RepairLogic.Tuning.DEFAULT;
        B.comment("Repair Station: repairs an item's durability with energy. No XP, no materials. It never adds Mending",
                "and never changes the anvil's repair cost. Items without durability and items that run on energy are skipped.",
                ConfigFiles.LIVE).push("repairStation");
        ENABLED = B.comment("Master switch: when false, the Repair Stations repair nothing.").define("enabled", true);
        OP_PER_POINT = B.comment("Base energy (OP) for one point of durability.").defineInRange("opPerPoint", d.opPerPoint(), 1L, 1_000_000_000L);
        MISSING_SCALE = B.comment("Extra cost per point for how much is missing: a point costs (1 + this x missing share) times the base.",
                "2.0: a nearly broken item pays 3 times the base per point, a nearly whole one about the base.")
                .defineInRange("missingScale", d.missingScale(), 0.0, 100.0);
        ENCHANT_SCALE = B.comment("Extra cost per point for enchantments: times (1 + this x weight), where the weight adds up each",
                "enchantment's level times its anvil cost (1 common to 8 very rare).").defineInRange("enchantScale", d.enchantScale(), 0.0, 100.0);
        RULES = B.comment("Which tier an item needs, first match wins: \"pattern=tier\" (drake, wyvern, draconic or chaotic).",
                        "Patterns: an item id (\"minecraft:elytra\", * for any letters: \"minecraft:netherite_*\"), a tag (\"#c:tools\") or a mod (\"@somemod\").",
                        "Higher tiers take everything lower tiers take.")
                .defineListAllowEmpty("tierRules", d.rules().stream().map(r -> r.pattern() + "=" + TIER_NAMES[r.tier()]).toList(), () -> "", o -> o instanceof String);
        OTHER_TIER = B.comment("The tier an item no rule matches needs (drake, wyvern, draconic or chaotic).")
                .define("otherItemsTier", TIER_NAMES[d.otherTier()], o -> o instanceof String s && RepairLogic.tierOf(s) >= 0);
        BLOCKLIST = B.comment("Items never repaired, in the same patterns as tierRules (no \"=tier\").")
                .defineListAllowEmpty("blocklist", List.of(), () -> "", o -> o instanceof String);
        WORN = B.comment("The worn counter: each finished repair of the same item makes its next repair cost more.",
                "Off by default. The count is kept on the item, so it stays when the item moves.").define("wornCounter", d.worn());
        WORN_STEP = B.comment("Worn counter: extra cost for each earlier repair (0.25: the 4th repair pays 1.75 times).")
                .defineInRange("wornStep", d.wornStep(), 0.0, 10.0);
        WORN_MAX = B.comment("Worn counter: it stops counting here.").defineInRange("wornMax", d.wornMax(), 0, 1000);
        for (int t = 0; t < TIERS; t++) {
            B.push(TIER_NAMES[t]);
            SPEED[t] = B.comment("Points of durability repaired per step (a step every ticksPerPoint ticks).").defineInRange("pointsPerTick", d.pointsPerTick()[t], 1, 10_000);
            TICKS[t] = B.comment("Ticks between two repair steps (1: every tick; 4: a quarter point a tick).")
                    .defineInRange("ticksPerPoint", d.ticksPerPoint()[t], 1, 1_200);
            COST[t] = B.comment("The price of a point in percent of the normal price (125: a quarter dearer).")
                    .defineInRange("costPercent", d.costPercent()[t], 1, 100_000);
            BUFFER[t] = B.comment("Energy buffer, OP.").defineInRange("bufferOP", d.buffer()[t], 1_000L, Long.MAX_VALUE / 4);
            INPUT[t] = B.comment("Most OP per tick it takes in.").defineInRange("inputPerTick", d.input()[t], 1L, Long.MAX_VALUE / 4);
            B.pop();
        }
        B.comment("Draconic Ascension's own record of the one-time updates this section has had. Leave it as it is.",
                        "1 (#602): tierRules still exactly at the old default (no Drake tier) moved to the new default once.");
        VERSION = ConfigBuilders.versionMark(B, RepairRulesMigration.VERSION_KEY, RepairRulesMigration.CURRENT); // #673
        B.pop();
    }

    private static volatile RepairLogic.Tuning tuning = RepairLogic.Tuning.DEFAULT;

    /** The current numbers (defaults until the file is loaded, e.g. item tooltips on the title screen). */
    public static RepairLogic.Tuning tuning() {
        return tuning;
    }

    public static boolean enabled() {
        return !ConfigFiles.SERVER.isLoaded() || ENABLED.get();
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER && ConfigFiles.SERVER.isLoaded()) tuning = read();
    }

    /** Leaving a world unloads the SERVER config: back to the defaults until the next world sends its numbers. */
    static void onUnload(ModConfigEvent.Unloading e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) tuning = RepairLogic.Tuning.DEFAULT;
    }

    private static RepairLogic.Tuning read() {
        int[] speed = new int[TIERS], ticks = new int[TIERS], cost = new int[TIERS];
        long[] buffer = new long[TIERS], input = new long[TIERS];
        for (int t = 0; t < TIERS; t++) {
            speed[t] = SPEED[t].get();
            ticks[t] = TICKS[t].get();
            cost[t] = COST[t].get();
            buffer[t] = BUFFER[t].get();
            input[t] = INPUT[t].get();
        }
        List<String> bad = new ArrayList<>();
        List<RepairLogic.Rule> rules = RepairLogic.parseRules(List.copyOf(RULES.get()), bad);
        if (!bad.isEmpty()) DraconicAscension.LOG.warn("Repair Station config: tierRules lines skipped (need \"pattern=tier\"): {}", bad);
        int other = RepairLogic.tierOf(OTHER_TIER.get());
        return new RepairLogic.Tuning(speed, buffer, input, OP_PER_POINT.get(), MISSING_SCALE.get(), ENCHANT_SCALE.get(), WORN.get(),
                WORN_STEP.get(), WORN_MAX.get(), rules, other < 0 ? RepairLogic.CHAOTIC : other, List.copyOf(BLOCKLIST.get()),
                ticks, cost);
    }
}
