package dev.restjack.draconicascension.disenchanter;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

import static dev.restjack.draconicascension.disenchanter.DisenchantLogic.TIERS;
import static dev.restjack.draconicascension.disenchanter.DisenchantLogic.TIER_NAMES;

/**
 * config/draconicascension-server.toml, section [disenchanter] (#499): the master switch, what a pull costs (energy,
 * XP levels or, step 3, liquid XP) and the XP tank's size, the Drake (#602) and Wyvern wear, the filters (curses, allow and deny lists, levels over the max), the step 2 switches
 * (Split level, Drop level and its XP, enchanted books in the input), and store, input and Auto pace per tier; #602 per
 * tier also All ({@code pullAll}) and Split level ({@code splitLevel}), both off on the Drake one.
 * <p>
 * SERVER config: NeoForge sends it to every player, so the screen shows the server's rules. The numbers are kept in
 * {@link #tuning()} and only rebuilt when the file loads, so a tick reads no config values.
 */
public final class DisenchanterConfig {
    private DisenchanterConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    public static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.ConfigValue<String> COST;
    private static final ModConfigSpec.LongValue OP_PER_POINT, XP_TANK;
    private static final ModConfigSpec.DoubleValue XP_PER_POINT, WYVERN_DAMAGE, DRAKE_DAMAGE, DROP_XP;
    private static final ModConfigSpec.BooleanValue CURSES, OVER_MAX, SPLIT, DROP, BOOKS;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> ALLOW, DENY;
    private static final ModConfigSpec.LongValue[] BUFFER = new ModConfigSpec.LongValue[TIERS], INPUT = new ModConfigSpec.LongValue[TIERS];
    private static final ModConfigSpec.IntValue[] PACE = new ModConfigSpec.IntValue[TIERS];
    private static final ModConfigSpec.BooleanValue[] PULL_ALL = new ModConfigSpec.BooleanValue[TIERS], SPLIT_LEVEL = new ModConfigSpec.BooleanValue[TIERS];

    static {
        DisenchantLogic.Tuning d = DisenchantLogic.Tuning.DEFAULT;
        B.comment("Disenchanter: pulls enchantments off an item, each onto its own enchanted book (one plain book each).",
                "Works on any enchantment in the item's enchantments, from vanilla, datapacks or other mods.",
                "Drake and Wyvern wear the item down, Draconic leaves it as it was, Chaotic also sets the anvil's repair cost back to 0.",
                "Drake takes one enchantment a press and has no Split level.",
                ConfigFiles.LIVE).push("disenchanter");
        ENABLED = B.comment("Master switch: when false, the Disenchanters pull nothing.").define("enabled", true);
        COST = B.comment("What a pull costs: \"energy\" (from the block's store; automation works), \"xp\" (levels from the",
                        "player who presses Pull; Auto waits) or \"liquid_xp\" (the XP points those levels hold from level 0, from the",
                        "block's own XP tank, then from Rift Tanks next to it on a side set Out or Both; automation works).")
                .define("costType", d.cost().id(), o -> o instanceof String s && DisenchantLogic.CostType.of(s) != null);
        OP_PER_POINT = B.comment("Energy (OP) for one cost point. Points: each pulled enchantment's level times its anvil cost",
                "(1 common to 8 very rare). Sharpness V is 5 points, Mending 4.").defineInRange("opPerPoint", d.opPerPoint(), 1L, 1_000_000_000L);
        XP_PER_POINT = B.comment("XP levels for one cost point (rounded up for the whole pull). Liquid XP uses the same levels.")
                .defineInRange("xpLevelsPerPoint", d.xpPerPoint(), 0.0, 100.0);
        XP_TANK = B.comment("XP points the block's own liquid XP tank holds (20 mB a point). Pipes fill it with any c:experience",
                "fluid; with the liquid_xp cost, Drop level puts its XP back here (or into a Rift Tank next to it) while there is room.")
                .defineInRange("xpTankPoints", d.xpTank(), 0L, 100_000_000L);
        WYVERN_DAMAGE = B.comment("Wyvern Disenchanter: the share of the item's max durability it wears off for each pulled enchantment",
                "(0.1: a tenth). It never breaks the item: at least one point of durability is left.")
                .defineInRange("wyvernDamage", d.wyvernDamage(), 0.0, 1.0);
        DRAKE_DAMAGE = B.comment("Drake Disenchanter: the share of the item's max durability it wears off for each pulled enchantment",
                "(0.2: a fifth). It never breaks the item: at least one point of durability is left.")
                .defineInRange("drakeDamage", d.drakeDamage(), 0.0, 1.0);
        CURSES = B.comment("Curses can be pulled. Off: curses stay on the item.").define("allowCurses", d.curses());
        ALLOW = B.comment("When not empty, only these enchantments can be pulled. Patterns: an id (\"minecraft:sharpness\",",
                        "* for any letters: \"minecraft:*_protection\"), a tag (\"#minecraft:curse\") or a mod or datapack (\"@somemod\").")
                .defineListAllowEmpty("allowList", List.of(), () -> "", o -> o instanceof String);
        DENY = B.comment("Enchantments never pulled, in the same patterns. The deny list wins over the allow list.")
                .defineListAllowEmpty("denyList", List.of(), () -> "", o -> o instanceof String);
        OVER_MAX = B.comment("Levels above an enchantment's normal max level (Sharpness X) can be pulled. Off: they stay on the item.")
                .define("overMaxLevels", d.overMax());
        SPLIT = B.comment("Split level mode: takes one level onto a level I book and leaves the rest on the item",
                "(Sharpness V becomes IV plus a Sharpness I book). Costs one level's points.").define("splitLevels", d.split());
        DROP = B.comment("Drop level mode: takes one level off with no book and gives XP back (to the player who pressed,",
                "or as XP orbs at the block with Auto). Costs nothing.").define("dropLevels", d.drop());
        DROP_XP = B.comment("Drop level: XP points back for one point of the dropped level (its level times its anvil cost).",
                "5: Sharpness V to IV gives 25 XP. 0: no XP back.").defineInRange("dropXpPerPoint", d.dropXp(), 0.0, 1000.0);
        BOOKS = B.comment("Enchanted books can go in: Pull splits a book into one book per enchantment (one plain book each;",
                "an emptied book comes back as a plain book), and Split level or Drop level work on a book's levels.")
                .define("splitBooks", d.books());
        for (int t = 0; t < TIERS; t++) {
            B.push(TIER_NAMES[t]);
            BUFFER[t] = B.comment("Energy buffer, OP.").defineInRange("bufferOP", d.buffer()[t], 1_000L, Long.MAX_VALUE / 4);
            INPUT[t] = B.comment("Most OP per tick it takes in.").defineInRange("inputPerTick", d.input()[t], 1L, Long.MAX_VALUE / 4);
            PACE[t] = B.comment("With Auto on: ticks between two pulls.").defineInRange("ticksPerPull", d.ticksPerPull()[t], 1, 72_000);
            // #602: the Drake tier's limits
            PULL_ALL[t] = B.comment("May it take every enchantment in one press (\"All\")? Off: one enchantment a press (with \"All\" picked,",
                    "the first one it may take).").define("pullAll", d.pullAll()[t]);
            SPLIT_LEVEL[t] = B.comment("May it use Split level? Off turns Split level off for this tier only; splitLevels above turns it off",
                    "for all.").define("splitLevel", d.splitLevel()[t]);
            B.pop();
        }
        B.pop();
    }

    private static volatile DisenchantLogic.Tuning tuning = DisenchantLogic.Tuning.DEFAULT;

    /** The current numbers (defaults until the file is loaded). */
    public static DisenchantLogic.Tuning tuning() {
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
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) tuning = DisenchantLogic.Tuning.DEFAULT;
    }

    private static DisenchantLogic.Tuning read() {
        long[] buffer = new long[TIERS], input = new long[TIERS];
        int[] pace = new int[TIERS];
        boolean[] all = new boolean[TIERS], split = new boolean[TIERS];
        for (int t = 0; t < TIERS; t++) {
            buffer[t] = BUFFER[t].get();
            input[t] = INPUT[t].get();
            pace[t] = PACE[t].get();
            all[t] = PULL_ALL[t].get();
            split[t] = SPLIT_LEVEL[t].get();
        }
        DisenchantLogic.CostType cost = DisenchantLogic.CostType.of(COST.get());
        return new DisenchantLogic.Tuning(cost == null ? DisenchantLogic.CostType.ENERGY : cost, OP_PER_POINT.get(), XP_PER_POINT.get(),
                WYVERN_DAMAGE.get(), CURSES.get(), List.copyOf(ALLOW.get()), List.copyOf(DENY.get()), OVER_MAX.get(), buffer, input, pace,
                SPLIT.get(), DROP.get(), BOOKS.get(), DROP_XP.get(), XP_TANK.get(), DRAKE_DAMAGE.get(), all, split);
    }
}
