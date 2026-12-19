package dev.restjack.draconicascension.enchanter;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import dev.restjack.draconicascension.DraconicAscension;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Arrays;
import java.util.List;

import static dev.restjack.draconicascension.enchanter.EnchanterLogic.TIERS;
import static dev.restjack.draconicascension.enchanter.EnchanterLogic.TIER_NAMES;

/**
 * The {@code [enchanter]} section of config/draconicascension-server.toml (#422), the {@code SpawnerConfig} pattern: a
 * SERVER config, sent to players, so the screen and tooltips show the server's caps and prices. Changes apply when the
 * file is saved.
 */
public final class EnchanterConfig {
    private EnchanterConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    public static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.BooleanValue TREASURE, SINGLE;
    private static final ModConfigSpec.LongValue BASE_OP, XP_UNIT;
    private static final ModConfigSpec.IntValue STEEP, MERGE, WORK, LEARNED;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> BLOCKED;
    private static final ModConfigSpec.IntValue[] BONUS = new ModConfigSpec.IntValue[TIERS], COST = new ModConfigSpec.IntValue[TIERS],
            MAX_ENCH = new ModConfigSpec.IntValue[TIERS];
    private static final ModConfigSpec.BooleanValue[] LEARN = new ModConfigSpec.BooleanValue[TIERS];
    private static final ModConfigSpec.LongValue[] BUFFER = new ModConfigSpec.LongValue[TIERS], INPUT = new ModConfigSpec.LongValue[TIERS];

    static {
        EnchanterLogic.Tuning d = EnchanterLogic.Tuning.DEFAULT;
        B.comment("Draconic Enchanter: pick an enchantment and its level, pay OP and XP (or teach it books: no XP). Drake to Chaotic.", ConfigFiles.LIVE).push("enchanter");
        ENABLED = B.comment("Master switch: when false, the Enchanters enchant and merge nothing.").define("enabled", true);
        BASE_OP = B.comment("OP of one step: the step to level L costs baseOP x the enchantment's anvil cost (1 common to 8 rare) x L x L.",
                "Each level above the vanilla max multiplies that by steepFactor once more. The Enchanter fills the cost over time",
                "from its buffer, so a step may cost more than the buffer holds. (Replaces opPerUnit from before 2026-12.)")
                .defineInRange("baseOP", d.baseOp(), 0L, Long.MAX_VALUE / 4);
        XP_UNIT = B.comment("XP points per cost unit (a level L is L x the anvil cost units), taken from the player who presses the button",
                "(none in creative mode, none for a learned level).").defineInRange("xpPerUnit", d.xpPerUnit(), 0L, 1_000_000L);
        STEEP = B.comment("How much more each level above the vanilla max costs: 4 = the first extra level costs 4x, the next 16x.")
                .defineInRange("steepFactor", d.steep(), 1, 100);
        MERGE = B.comment("A book merge costs this percent of what enchanting the same levels costs.").defineInRange("mergeCostPercent", d.mergePercent(), 0, 1000);
        WORK = B.comment("Work cost: each other enchantment already on the item adds this percent to the price (OP and XP).")
                .defineInRange("workCostPercent", d.workPercent(), 0, 1000);
        LEARNED = B.comment("A level the Enchanter has learned from a book costs no XP and this percent of the OP.")
                .defineInRange("learnedOpPercent", d.learnedPercent(), 0, 10000);
        TREASURE = B.comment("Offer treasure enchantments (Mending, Frost Walker, Soul Speed ...) and let them pass the vanilla max.",
                "Off: they can't be picked, and a book merge keeps them at the vanilla max. Curses are never offered.").define("allowTreasure", d.allowTreasure());
        SINGLE = B.comment("Let one-level enchantments (Silk Touch, Infinity ...) go above level 1 on the higher tiers.").define("raiseSingleLevel", d.raiseSingleLevel());
        BLOCKED = B.comment("Enchantments that never pass their vanilla max: ids (\"minecraft:fortune\") or a whole mod (\"somemod:*\").")
                .defineListAllowEmpty("blockedEnchantments", d.blocked(), () -> "", o -> o instanceof String);
        for (int t = 0; t < TIERS; t++) {
            B.push(TIER_NAMES[t]);
            BONUS[t] = B.comment("Levels above each enchantment's vanilla max this tier can give.").defineInRange("levelsAboveMax", d.bonus()[t], 0, 10);
            BUFFER[t] = B.comment("Energy buffer, OP.").defineInRange("bufferOP", d.buffer()[t], 1_000L, Long.MAX_VALUE / 4);
            INPUT[t] = B.comment("Most OP per tick it takes in.").defineInRange("inputPerTick", d.input()[t], 1L, Long.MAX_VALUE / 4);
            // #602: per-tier price, enchantment limit and book learning (the Drake tier's limits)
            COST[t] = B.comment("The OP price of an enchant or merge in percent of the normal price (125: a quarter dearer). XP is not changed.")
                    .defineInRange("costPercent", d.costPercent()[t], 0, 100_000);
            MAX_ENCH[t] = B.comment("It adds no new enchantment to an item that already has this many (raising one already on it still works). 0: no limit.")
                    .defineInRange("maxEnchantments", d.maxEnchantments()[t], 0, 1000);
            LEARN[t] = B.comment("May it learn books (Learn book, a Disenchanter feeding it)? Auto and the job list run on learned levels, so off also means no Auto.")
                    .define("learnBooks", d.learnBooks()[t]);
            B.pop();
        }
        B.pop();
    }

    private static volatile EnchanterLogic.Tuning tuning = EnchanterLogic.Tuning.DEFAULT;

    public static EnchanterLogic.Tuning tuning() {
        return tuning;
    }

    /** The master switch (true outside a world). */
    public static boolean enabled() {
        return !ConfigFiles.SERVER.isLoaded() || ENABLED.get();
    }

    static void onUnload(ModConfigEvent e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) tuning = EnchanterLogic.Tuning.DEFAULT;
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() != ConfigFiles.SERVER || !ConfigFiles.SERVER.isLoaded()) return;
        int[] bonus = new int[TIERS], cost = new int[TIERS], max = new int[TIERS];
        boolean[] learn = new boolean[TIERS];
        long[] buf = new long[TIERS], in = new long[TIERS];
        for (int t = 0; t < TIERS; t++) {
            bonus[t] = BONUS[t].get();
            cost[t] = COST[t].get();
            max[t] = MAX_ENCH[t].get();
            learn[t] = LEARN[t].get();
            buf[t] = BUFFER[t].get();
            in[t] = INPUT[t].get();
        }
        List<String> blocked = BLOCKED.get().stream().map(String::valueOf).toList();
        tuning = new EnchanterLogic.Tuning(bonus, buf, in, BASE_OP.get(), XP_UNIT.get(), STEEP.get(), MERGE.get(), WORK.get(), LEARNED.get(),
                TREASURE.get(), SINGLE.get(), blocked, cost, max, learn);
        DraconicAscension.LOG.info("Draconic Enchanter config: levels above max {}, price {}%, most enchantments {}, learns books {}, buffer {} in {}, base {} OP, {} XP a unit, steep x{}, merge {}%, work +{}%, learned {}%, treasure {}, blocked {}",
                Arrays.toString(bonus), Arrays.toString(cost), Arrays.toString(max), Arrays.toString(learn), Arrays.toString(buf), Arrays.toString(in), BASE_OP.get(), XP_UNIT.get(), STEEP.get(), MERGE.get(), WORK.get(),
                LEARNED.get(), TREASURE.get(), blocked);
    }
}
