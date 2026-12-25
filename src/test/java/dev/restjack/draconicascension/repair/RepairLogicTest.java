package dev.restjack.draconicascension.repair;

import dev.restjack.draconicascension.ui.StatusState;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static dev.restjack.draconicascension.repair.RepairLogic.*;
import static org.junit.jupiter.api.Assertions.*;

/** #421: the Repair Station's tier rules, blocklist, skips, cost per point, steps and states. */
class RepairLogicTest {
    private static final Tuning U = Tuning.DEFAULT;

    static Item item(String id, String... tags) {
        return new Item(id, Set.of(tags), true, false);
    }

    static Tuning with(boolean worn, List<String> blocklist) {
        return new Tuning(U.pointsPerTick(), U.buffer(), U.input(), U.opPerPoint(), U.missingScale(), U.enchantScale(), worn,
                U.wornStep(), U.wornMax(), U.rules(), U.otherTier(), blocklist);
    }

    // ------------------------------------------------------------------ patterns

    @Test
    void patterns() {
        Item pick = item("minecraft:diamond_pickaxe", "minecraft:pickaxes", "c:tools");
        assertTrue(matches("*", pick));
        assertTrue(matches("minecraft:diamond_pickaxe", pick));
        assertTrue(matches("diamond_pickaxe", pick), "no namespace means minecraft");
        assertTrue(matches("minecraft:diamond_*", pick));
        assertTrue(matches("minecraft:*_pickaxe", pick));
        assertTrue(matches("minecraft:*mond*", pick));
        assertFalse(matches("minecraft:netherite_*", pick));
        assertTrue(matches("#minecraft:pickaxes", pick));
        assertTrue(matches("#pickaxes", pick), "a tag with no namespace means minecraft");
        assertTrue(matches("#c:tools", pick));
        assertFalse(matches("#c:armors", pick));
        assertTrue(matches("@minecraft", pick));
        assertFalse(matches("@othermod", pick));
        assertTrue(matches(" MINECRAFT:Diamond_Pickaxe ", pick), "case and spaces do not matter");
        assertFalse(matches("", pick));
        assertFalse(matches("minecraft:diamond", pick), "an id is matched whole");
    }

    @Test
    void globEdges() {
        assertTrue(glob("a*", "a"));
        assertTrue(glob("*", ""));
        assertFalse(glob("ab*ba", "aba"), "the two ends may not overlap");
        assertTrue(glob("ab*ba", "abba"));
        assertTrue(glob("a*b*c", "axxbyyc"));
        assertFalse(glob("a*b*c", "axxcyyb"));
    }

    // ------------------------------------------------------------------ tier rules

    @Test
    void defaultTiers() {
        assertEquals(DRAKE, needTier(U, item("minecraft:iron_sword")), "#602: vanilla below diamond is Drake");
        assertEquals(DRAKE, needTier(U, item("minecraft:golden_helmet")));
        assertEquals(DRAKE, needTier(U, item("minecraft:chainmail_boots")));
        assertEquals(DRAKE, needTier(U, item("minecraft:leather_chestplate")));
        assertEquals(DRAKE, needTier(U, item("minecraft:stone_axe")));
        assertEquals(DRAKE, needTier(U, item("minecraft:shears")));
        assertEquals(DRAKE, needTier(U, item("minecraft:bow")));
        assertEquals(WYVERN, needTier(U, item("minecraft:diamond_chestplate")));
        assertEquals(WYVERN, needTier(U, item("minecraft:diamond_pickaxe")));
        assertEquals(DRACONIC, needTier(U, item("minecraft:netherite_pickaxe")));
        assertEquals(DRACONIC, needTier(U, item("minecraft:netherite_boots")));
        assertEquals(DRACONIC, needTier(U, item("minecraft:elytra")));
        assertEquals(DRACONIC, needTier(U, item("minecraft:mace")));
        assertEquals(DRACONIC, needTier(U, item("minecraft:trident")));
        assertEquals(CHAOTIC, needTier(U, item("othermod:big_hammer")), "other mods' items need Chaotic");
    }

    @Test
    void higherTiersTakeWhatLowerOnesTake() {
        Item iron = item("minecraft:iron_axe"), diamond = item("minecraft:diamond_axe"), netherite = item("minecraft:netherite_axe"),
                modded = item("othermod:saw");
        assertTrue(accepts(U, DRAKE, iron));
        assertFalse(accepts(U, DRAKE, diamond), "#602: Drake refuses diamond");
        assertFalse(accepts(U, DRAKE, netherite));
        assertFalse(accepts(U, DRAKE, modded));
        assertTrue(accepts(U, WYVERN, iron));
        assertTrue(accepts(U, WYVERN, diamond));
        assertFalse(accepts(U, WYVERN, netherite));
        assertFalse(accepts(U, WYVERN, modded));
        assertTrue(accepts(U, DRACONIC, diamond));
        assertTrue(accepts(U, DRACONIC, netherite));
        assertFalse(accepts(U, DRACONIC, modded));
        for (Item i : List.of(diamond, netherite, modded)) assertTrue(accepts(U, CHAOTIC, i), i.id());
    }

    @Test
    void firstRuleWins() {
        List<Rule> rules = parseRules(List.of("minecraft:diamond_axe=chaotic", "minecraft:*=wyvern"), null);
        Tuning u = new Tuning(U.pointsPerTick(), U.buffer(), U.input(), U.opPerPoint(), U.missingScale(), U.enchantScale(), false,
                U.wornStep(), U.wornMax(), rules, DRACONIC, List.of());
        assertEquals(CHAOTIC, needTier(u, item("minecraft:diamond_axe")));
        assertEquals(WYVERN, needTier(u, item("minecraft:diamond_hoe")));
        assertEquals(DRACONIC, needTier(u, item("othermod:saw")), "otherItemsTier");
    }

    @Test
    void parseRulesSkipsBrokenLines() {
        List<String> bad = new ArrayList<>();
        List<Rule> rules = parseRules(List.of("minecraft:elytra=Draconic", "=wyvern", "minecraft:bow", "minecraft:bow=creative",
                "#c:tools = chaotic", "minecraft:shears=Drake"), bad);
        assertEquals(List.of(new Rule("minecraft:elytra", DRACONIC), new Rule("#c:tools", CHAOTIC), new Rule("minecraft:shears", DRAKE)), rules);
        assertEquals(List.of("=wyvern", "minecraft:bow", "minecraft:bow=creative"), bad);
        assertEquals(-1, tierOf("creative"));
        assertEquals(CHAOTIC, tierOf(" CHAOTIC "));
    }

    @Test
    void defaultRulesRoundTripThroughTheConfigText() {
        List<String> text = U.rules().stream().map(r -> r.pattern() + "=" + TIER_NAMES[r.tier()]).toList();
        assertEquals(Tuning.DEFAULT_RULES, text);
    }

    // ------------------------------------------------------------------ skips and blocklist

    @Test
    void skipsInOrder() {
        Item plain = item("minecraft:diamond_sword");
        assertNull(skip(U, WYVERN, plain));
        assertEquals(State.NO_DURABILITY, skip(U, CHAOTIC, new Item("draconicevolution:wyvern_pickaxe", Set.of(), false, true)));
        assertEquals(State.ENERGY, skip(U, CHAOTIC, new Item("draconicascension:drake_pickaxe", Set.of(), true, true)),
                "energy wins even with durability");
        Tuning blocked = with(false, List.of("minecraft:diamond_sword"));
        assertEquals(State.BLOCKED, skip(blocked, CHAOTIC, plain));
        assertEquals(State.TOO_HARD, skip(U, WYVERN, item("minecraft:netherite_sword")));
        assertEquals(State.BLOCKED, skip(with(false, List.of("@minecraft")), WYVERN, item("minecraft:netherite_sword")),
                "the blocklist comes before the tier");
    }

    @Test
    void blocklistPatterns() {
        Item axe = item("othermod:axe", "c:tools/axe");
        assertTrue(blocked(List.of("#c:tools/axe"), axe));
        assertTrue(blocked(List.of("@othermod"), axe));
        assertTrue(blocked(List.of("othermod:*"), axe));
        assertFalse(blocked(List.of("minecraft:*"), axe));
        assertFalse(blocked(List.of(), axe));
    }

    // ------------------------------------------------------------------ cost

    @Test
    void enchantWeightIsLevelTimesAnvilCost() {
        assertEquals(0, enchantWeight());
        assertEquals(5 + 6 + 12, enchantWeight(5, 1, 3, 2, 3, 4), "Efficiency V, Unbreaking III, Fortune III");
        assertEquals(4, enchantWeight(1, 4, 7), "an odd tail is ignored");
        assertEquals(0, enchantWeight(-3, 2));
    }

    @Test
    void costScalesWithWhatIsMissing() {
        long base = U.opPerPoint();
        assertEquals(base, pointCost(U, 0, 100, 0, 0));
        assertEquals(2 * base, pointCost(U, 50, 100, 0, 0), "half missing: 1 + 2.0 x 0.5");
        assertEquals(3 * base, pointCost(U, 100, 100, 0, 0), "all missing: 1 + 2.0");
        assertTrue(pointCost(U, 90, 100, 0, 0) > pointCost(U, 10, 100, 0, 0));
    }

    @Test
    void costScalesWithEnchantments() {
        long plain = pointCost(U, 50, 100, 0, 0);
        assertEquals(Math.round(plain * 3.3), pointCost(U, 50, 100, 23, 0), "weight 23: 1 + 0.1 x 23");
        assertTrue(pointCost(U, 50, 100, 1, 0) > plain);
    }

    @Test
    void wornCountsOnlyWhenOn() {
        long plain = pointCost(U, 50, 100, 0, 0);
        assertEquals(plain, pointCost(U, 50, 100, 0, 7), "the counter is off by default");
        assertFalse(U.worn());
        Tuning on = with(true, List.of());
        assertEquals(Math.round(plain * 1.75), pointCost(on, 50, 100, 0, 3), "3 earlier repairs: 1 + 0.25 x 3");
        assertEquals(pointCost(on, 50, 100, 0, on.wornMax()), pointCost(on, 50, 100, 0, 500), "capped at wornMax");
        assertEquals(0, wornCount(U, 9));
        assertEquals(on.wornMax(), wornCount(on, 9_999));
        assertEquals(0, wornCount(on, -4));
    }

    @Test
    void costIsAtLeastOneAndCapped() {
        Tuning cheap = new Tuning(U.pointsPerTick(), U.buffer(), U.input(), 0, 0, 0, false, 0, 0, U.rules(), U.otherTier(), List.of());
        assertEquals(1, pointCost(cheap, 10, 100, 0, 0));
        Tuning huge = new Tuning(U.pointsPerTick(), U.buffer(), U.input(), 1_000_000_000L, 100, 100, true, 10, 1000, U.rules(), U.otherTier(), List.of());
        assertEquals(MAX_POINT_COST, pointCost(huge, 100, 100, Integer.MAX_VALUE, 1000));
        assertTrue(fullCost(huge, 1_000_000, 1_000_000, Integer.MAX_VALUE, 1000) > 0, "no overflow");
    }

    @Test
    void fullCostAddsEveryPoint() {
        long sum = 0;
        for (int d = 40; d > 0; d--) sum += pointCost(U, d, 100, 6, 0);
        assertEquals(sum, fullCost(U, 40, 100, 6, 0));
        assertEquals(0, fullCost(U, 0, 100, 6, 0));
        assertEquals(6_246_000, fullCost(U, 1561, 1561, 0, 0), "a broken diamond pickaxe, no enchantments (the guide's number)");
    }

    // ------------------------------------------------------------------ steps

    @Test
    void stepRepairsUpToTheTierSpeed() {
        long plenty = 1_000_000_000L;
        assertEquals(1, step(U, DRAKE, 500, 1000, 0, 0, plenty).points());
        assertEquals(1, step(U, WYVERN, 500, 1000, 0, 0, plenty).points());
        assertEquals(4, step(U, DRACONIC, 500, 1000, 0, 0, plenty).points());
        assertEquals(16, step(U, CHAOTIC, 500, 1000, 0, 0, plenty).points());
        assertEquals(3, step(U, CHAOTIC, 3, 1000, 0, 0, plenty).points(), "never past damage 0");
        assertEquals(0, step(U, CHAOTIC, 0, 1000, 0, 0, plenty).points());
    }

    @Test
    void stepPaysEachPointAndStopsWhenShort() {
        long p1 = pointCost(U, 500, 1000, 0, 0), p2 = pointCost(U, 499, 1000, 0, 0), p3 = pointCost(U, 498, 1000, 0, 0);
        Step s = step(U, CHAOTIC, 500, 1000, 0, 0, p1 + p2 + p3 - 1);
        assertEquals(2, s.points());
        assertEquals(p1 + p2, s.energy());
        assertEquals(new Step(0, 0), step(U, CHAOTIC, 500, 1000, 0, 0, p1 - 1));
    }

    // ------------------------------------------------------------------ states and redstone

    @Test
    void statesInOrder() {
        Item pick = item("minecraft:diamond_pickaxe");
        long cost = 1_000, cap = 10_000;
        assertEquals(State.EMPTY, state(U, WYVERN, null, 0, true, cost, cap, cap));
        assertEquals(State.TOO_HARD, state(U, WYVERN, item("minecraft:netherite_hoe"), 0, true, cost, cap, cap),
                "a skip wins over done");
        assertEquals(State.DONE, state(U, WYVERN, pick, 0, false, 0, 0, cap), "done also while switched off");
        assertEquals(State.OFF, state(U, WYVERN, pick, 10, false, cost, cap, cap));
        assertEquals(State.TOO_COSTLY, state(U, WYVERN, pick, 10, true, cap + 1, cap, cap));
        assertEquals(State.NO_POWER, state(U, WYVERN, pick, 10, true, cost, cost - 1, cap));
        assertEquals(State.REPAIRING, state(U, WYVERN, pick, 10, true, cost, cost, cap));
    }

    @Test
    void redstoneOnlyWhenDone() {
        for (State s : State.values()) assertEquals(s == State.DONE ? 15 : 0, signal(s), s.name());
    }

    @Test
    void stateIndexRoundTrips() {
        for (State s : State.values()) assertEquals(s, State.of(s.ordinal()));
        assertEquals(State.EMPTY, State.of(-1));
        assertEquals(State.EMPTY, State.of(99));
        assertTrue(State.ENERGY.skipped() && State.NO_DURABILITY.skipped() && State.BLOCKED.skipped() && State.TOO_HARD.skipped());
        assertFalse(State.DONE.skipped() || State.REPAIRING.skipped() || State.NO_POWER.skipped());
    }

    @Test
    void defaultsCanAlwaysPayAPlainItem() {
        // the dearest point of an unenchanted, never repaired item (all missing) fits the store, and a full tick of them
        // fits the input, on every tier
        for (int t = 0; t < TIERS; t++) {
            long worst = pointCost(U, t, 100, 100, 0, 0);
            assertTrue(buffer(U, t) >= worst * perSecond(U, t), TIER_NAMES[t] + ": a second of work fits the store");
            assertTrue(input(U, t) * ticksPerPoint(U, t) >= worst * speed(U, t), TIER_NAMES[t] + ": the input keeps up");
            if (t > 0) assertTrue(perSecond(U, t) > perSecond(U, t - 1), "higher tiers repair faster");
        }
    }

    /** #436: finished items and ones it never repairs go on to the output; ones it works on or waits for stay. */
    @Test
    void passesToOutput() {
        for (State s : State.values()) {
            boolean want = s == State.DONE || s == State.TOO_COSTLY || s == State.NO_DURABILITY || s == State.ENERGY
                    || s == State.BLOCKED || s == State.TOO_HARD;
            assertEquals(want, passes(s), s.name());
        }
        assertFalse(passes(State.OFF), "redstone off keeps the item");
        assertFalse(passes(State.NO_POWER), "waiting for energy keeps it");
        assertFalse(passes(State.EMPTY));
    }

    /** #488: the Control's line stands in for exactly the states the station reaches only when it would run. */
    @Test
    void controlSaysForTheRunningStates() {
        for (State s : State.values())
            assertEquals(s == State.OFF || s == State.TOO_COSTLY || s == State.NO_POWER || s == State.REPAIRING, controlSays(s), s.name());
    }

    /** #497: off with the master switch on is a Control stop, in the Control panel's words; with it off, the config's words. */
    @Test
    void offLineSaysTheControlPanelWords() {
        dev.restjack.draconicascension.ui.RedstoneControl rc = dev.restjack.draconicascension.ui.RedstoneControl.STANDARD;
        int withSignal = rc.code(dev.restjack.draconicascension.ui.RedstoneControl.Mode.WITH_SIGNAL);
        int withoutSignal = rc.code(dev.restjack.draconicascension.ui.RedstoneControl.Mode.WITHOUT_SIGNAL);
        int alwaysOff = rc.code(dev.restjack.draconicascension.ui.RedstoneControl.Mode.ALWAYS_OFF);
        assertEquals("ui.draconicascension.control.idle.needs_signal", offLine(true, withSignal).key());
        assertEquals(StatusState.WAITING, offLine(true, withSignal).state());
        assertEquals("ui.draconicascension.control.idle.needs_no_signal", offLine(true, withoutSignal).key());
        assertEquals("ui.draconicascension.control.idle.off", offLine(true, alwaysOff).key());
        assertEquals(StatusState.STOPPED, offLine(true, alwaysOff).state());
        assertEquals("screen.draconicascension.repair_station.state.off", offLine(false, withSignal).key());
        assertEquals(StatusState.STOPPED, offLine(false, withSignal).state());
    }

    // ------------------------------------------------------------------ #602: the Drake tier

    /** The approved numbers: Drake a point every 4 ticks at 125%, 250k store, 25k input; the old tiers unchanged. */
    @Test
    void drakeNumbers() {
        assertArrayEquals(new String[]{"drake", "wyvern", "draconic", "chaotic"}, TIER_NAMES);
        assertEquals(0, DRAKE);
        assertEquals(4, TIERS);
        assertArrayEquals(new int[]{1, 1, 4, 16}, U.pointsPerTick());
        assertArrayEquals(new int[]{4, 1, 1, 1}, U.ticksPerPoint());
        assertArrayEquals(new int[]{125, 100, 100, 100}, U.costPercent());
        assertArrayEquals(new long[]{250_000, 1_000_000, 4_000_000, 16_000_000}, U.buffer());
        assertArrayEquals(new long[]{25_000, 100_000, 400_000, 1_600_000}, U.input());
        assertEquals(2_000, U.opPerPoint(), "the shared price stays");
        assertEquals(CHAOTIC, U.otherTier(), "otherItemsTier stays chaotic");
        assertEquals(5.0, perSecond(U, DRAKE));
        assertEquals(20.0, perSecond(U, WYVERN));
        assertEquals(80.0, perSecond(U, DRACONIC));
        assertEquals(320.0, perSecond(U, CHAOTIC));
        assertEquals(2_500, basePrice(U, DRAKE));
        assertEquals(2_000, basePrice(U, WYVERN));
    }

    @Test
    void drakePaysAQuarterMore() {
        for (int dmg : new int[]{1, 50, 100}) {
            long plain = pointCost(U, dmg, 100, 3, 0);
            assertEquals(plain, pointCost(U, WYVERN, dmg, 100, 3, 0), "Wyvern pays the plain price");
            assertEquals(plain, pointCost(U, CHAOTIC, dmg, 100, 3, 0));
            assertEquals(Math.round(plain * 1.25), pointCost(U, DRAKE, dmg, 100, 3, 0), "Drake pays 125%");
        }
        long sum = 0;
        for (int d = 40; d > 0; d--) sum += pointCost(U, DRAKE, d, 100, 0, 0);
        assertEquals(sum, fullCost(U, DRAKE, 40, 100, 0, 0));
        assertEquals(fullCost(U, 40, 100, 0, 0), fullCost(U, WYVERN, 40, 100, 0, 0), "the untiered sum is the Wyvern price");
        long p = pointCost(U, DRAKE, 50, 100, 0, 0);
        assertEquals(new Step(1, p), step(U, DRAKE, 50, 100, 0, 0, p), "a Drake step pays the Drake price");
        assertEquals(new Step(0, 0), step(U, DRAKE, 50, 100, 0, 0, p - 1));
    }

    @Test
    void drakeStepsEveryFourthTick() {
        int steps = 0, wait = 0;
        for (int tick = 0; tick < 80; tick++) {
            if (stepDue(U, DRAKE, wait)) {
                steps++;
                wait = 0;
            } else wait++;
        }
        assertEquals(20, steps, "80 ticks: 20 steps of one point (5 a second)");
        for (int w = 0; w < 5; w++) assertTrue(stepDue(U, WYVERN, w), "the old tiers step every tick");
        assertFalse(stepDue(U, DRAKE, 0));
        assertFalse(stepDue(U, DRAKE, 2));
        assertTrue(stepDue(U, DRAKE, 3));
        // the proposal's example: an iron pickaxe (250 points) from broken takes about 50 s
        assertEquals(50.0, 250 / perSecond(U, DRAKE), 1e-9);
    }

    @Test
    void oldTuningWithoutTheNewKeysActsAsBefore() {
        Tuning old = new Tuning(new int[]{1, 4, 16}, new long[]{1, 2, 3}, new long[]{1, 2, 3}, 2_000, 2.0, 0.1, false, 0.25, 20, U.rules(),
                CHAOTIC, List.of());
        assertArrayEquals(new int[]{1, 1, 1}, old.ticksPerPoint());
        assertArrayEquals(new int[]{100, 100, 100}, old.costPercent());
        assertEquals(1, ticksPerPoint(old, CHAOTIC), "a short array reads as 1");
        assertEquals(100, costPercent(old, CHAOTIC), "and as 100%");
    }

    /** The config keys of the Drake section and the new per-tier keys, read from RepairConfig's source. */
    @Test
    void configKeys() throws java.io.IOException {
        String src = java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/java/dev/restjack/draconicascension/repair/RepairConfig.java"));
        int loop = src.indexOf("B.push(TIER_NAMES[t]);");
        assertTrue(loop > 0, "one section per tier name, so a [repairStation.drake] section");
        String perTier = src.substring(loop, src.indexOf("B.pop();", loop));
        for (String key : new String[]{"pointsPerTick", "ticksPerPoint", "costPercent", "bufferOP", "inputPerTick"})
            assertTrue(perTier.contains("\"" + key + "\""), "[repairStation.<tier>] " + key);
        assertTrue(src.contains("versionMark(B, RepairRulesMigration.VERSION_KEY, RepairRulesMigration.CURRENT)"), "[repairStation] configVersion");
        assertTrue(src.contains("push(\"repairStation\")"));
    }
}
