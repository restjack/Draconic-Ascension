package dev.restjack.draconicascension.enchanter;

import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.restjack.draconicascension.enchanter.EnchanterLogic.*;
import static org.junit.jupiter.api.Assertions.*;

/** #422: the Draconic Enchanter's caps, costs, blocklist and book merge levels. #434: rarity x level² prices, work cost, learned levels. */
class EnchanterLogicTest {
    private static final Tuning D = Tuning.DEFAULT;

    private static Tuning with(boolean treasure, boolean single, List<String> blocked) {
        return new Tuning(D.bonus(), D.buffer(), D.input(), D.baseOp(), D.xpPerUnit(), D.steep(), D.mergePercent(), D.workPercent(), D.learnedPercent(),
                treasure, single, blocked);
    }

    /** Default numbers with another base, XP per unit, steep and merge percent. */
    private static Tuning num(long base, long xp, int steep, int merge) {
        return new Tuning(D.bonus(), D.buffer(), D.input(), base, xp, steep, merge, D.workPercent(), D.learnedPercent(), false, false, List.of());
    }

    @Test
    void capsByTier() {
        // Sharpness (max 5): Drake and Wyvern V, Draconic VI, Chaotic VII
        assertEquals(5, cap(D, DRAKE, 5, false, false));
        assertEquals(5, cap(D, WYVERN, 5, false, false));
        assertEquals(6, cap(D, DRACONIC, 5, false, false));
        assertEquals(7, cap(D, CHAOTIC, 5, false, false));
        // a bad tier index is held to Drake .. Chaotic
        assertEquals(7, cap(D, 9, 5, false, false));
        assertEquals(5, cap(D, -1, 5, false, false));
        // the config's levels above max
        Tuning big = new Tuning(new int[]{0, 1, 3, 10}, D.buffer(), D.input(), 1, 1, 4, 50, 25, 150, false, false, List.of());
        assertEquals(6, cap(big, WYVERN, 5, false, false));
        assertEquals(15, cap(big, CHAOTIC, 5, false, false));
        // never past the game's 255
        assertEquals(GAME_MAX, cap(big, CHAOTIC, 250, false, false));
    }

    @Test
    void blockedTreasureAndOneLevelStayAtVanillaMax() {
        assertEquals(3, cap(D, CHAOTIC, 3, true, false), "blocked (Fortune III)");
        assertEquals(1, cap(D, CHAOTIC, 1, false, true), "treasure while off (Mending)");
        assertEquals(1, cap(D, CHAOTIC, 1, false, false), "one-level (Silk Touch)");
        assertEquals(3, cap(with(false, true, List.of()), CHAOTIC, 1, false, false), "one-level when raiseSingleLevel");
        assertEquals(5, cap(with(true, false, List.of()), CHAOTIC, 3, false, true), "treasure when allowed (Swift Sneak III)");
        assertEquals(3, cap(with(true, false, List.of()), CHAOTIC, 3, true, true), "blocked wins over allowTreasure");
        assertFalse(pickable(D, true, false), "treasure is not offered by default");
        assertTrue(pickable(with(true, false, List.of()), true, false));
        assertFalse(pickable(with(true, false, List.of()), true, true), "curses never");
        assertTrue(pickable(D, false, false));
    }

    @Test
    void blocklistDefaultsAndMatching() {
        for (String id : List.of("minecraft:fortune", "minecraft:looting", "minecraft:mending"))
            assertTrue(blocked(D.blocked(), id), id);
        assertFalse(blocked(D.blocked(), "minecraft:sharpness"));
        assertTrue(blocked(List.of("Minecraft:Fortune"), "minecraft:fortune"), "case does not matter");
        assertTrue(blocked(List.of("fortune"), "minecraft:fortune"), "a bare name is minecraft's");
        assertTrue(blocked(List.of("somemod:*"), "somemod:zap"), "a whole mod");
        assertFalse(blocked(List.of("somemod:*"), "othermod:zap"));
        assertFalse(blocked(List.of("", "  "), "minecraft:fortune"), "blank entries match nothing");
    }

    private static final long M = 1_000_000L;

    @Test
    void theIssueTable() {
        // #434's reference table, base 4M: one step to level L = 4M x rarity x L^2, x4 per level above the vanilla max
        assertEquals(4 * M, enchantCost(D, 0, 1, 5, 1).op(), "Sharpness I");
        assertEquals(32 * M, enchantCost(D, 0, 1, 3, 8).op(), "Thorns I");
        assertEquals(100 * M, enchantCost(D, 4, 5, 5, 1).op(), "Sharpness IV to V");
        assertEquals(220 * M, enchantCost(D, 0, 5, 5, 1).op(), "Sharpness 0 to V");
        assertEquals(448 * M, enchantCost(D, 0, 3, 3, 8).op(), "Thorns 0 to III");
        assertEquals(576 * M, enchantCost(D, 5, 6, 5, 1).op(), "Sharpness VI (Draconic)");
        assertEquals(3136 * M, enchantCost(D, 6, 7, 5, 1).op(), "Sharpness VII (Chaotic)");
    }

    @Test
    void opIsRarityTimesLevelSquared() {
        assertEquals(1, opUnits(D, 1, 5, 1));
        assertEquals(25, opUnits(D, 5, 5, 1));
        assertEquals(8 * 9, opUnits(D, 3, 3, 8));
        assertEquals(36 * 4, opUnits(D, 6, 5, 1), "one above the max: x4");
        assertEquals(49 * 16, opUnits(D, 7, 5, 1), "two above: x16");
        // steepFactor 1: no extra
        assertEquals(36, opUnits(num(10, 1, 1, 100), 6, 5, 1));
    }

    @Test
    void xpStaysAsBefore() {
        // XP units: level x weight, steep above the max (as before #434)
        assertEquals(15, unitsBetween(D, 0, 5, 5, 1));
        assertEquals(15 * D.xpPerUnit(), enchantCost(D, 0, 5, 5, 1).xp());
        assertEquals(2 * (1 + 2 + 3), unitsBetween(D, 0, 3, 3, 2));
        assertEquals(4 + 5, unitsBetween(D, 3, 5, 5, 1), "only the levels gained are paid");
        assertEquals(0, unitsBetween(D, 5, 5, 5, 1));
        assertEquals(0, unitsBetween(D, 5, 3, 5, 1));
        assertEquals(6 * 4, units(D, 6, 5, 1));
        assertEquals(7 * 16, units(D, 7, 5, 1));
        Cost vi = enchantCost(D, 5, 6, 5, 1), vii = enchantCost(D, 6, 7, 5, 1);
        assertTrue(vii.op() > 4 * vi.op() && vii.xp() > 4 * vi.xp());
    }

    @Test
    void hugeNumbersSaturate() {
        Tuning huge = new Tuning(new int[]{10, 10, 10, 10}, D.buffer(), D.input(), Long.MAX_VALUE / 4, 1_000_000, 100, 1000, 1000, 10000, true, true, List.of());
        Cost c = enchantCost(huge, 0, 255, 245, 8, 100, 50);
        assertEquals(Long.MAX_VALUE, c.op());
        assertTrue(c.xp() > 0);
        assertEquals(100_000, workPercent(huge, Integer.MAX_VALUE), "work percent is held");
    }

    @Test
    void bigStepsCostMoreThanTheBuffer() {
        // #434: pay over time, so the top steps may cost more than the tier's buffer
        assertTrue(enchantCost(D, 5, 6, 5, 1).op() > D.buffer()[DRACONIC], "Sharpness VI on Draconic");
        assertTrue(enchantCost(D, 6, 7, 5, 1).op() > D.buffer()[CHAOTIC], "Sharpness VII on Chaotic");
    }

    @Test
    void workCostAddsAQuarterPerOtherEnchantment() {
        assertEquals(100, workPercent(D, 0));
        assertEquals(125, workPercent(D, 1));
        assertEquals(175, workPercent(D, 3));
        assertEquals(100, workPercent(D, -2), "never below 100");
        Cost bare = enchantCost(D, 0, 1, 5, 1), two = enchantCost(D, 0, 1, 5, 1, 0, 2);
        assertEquals(6 * M, two.op(), "Sharpness I with two others: +50%");
        assertEquals((bare.xp() * 150 + 99) / 100, two.xp(), "the XP too");
        Tuning none = new Tuning(D.bonus(), D.buffer(), D.input(), D.baseOp(), D.xpPerUnit(), D.steep(), D.mergePercent(), 0, 150, false, false, List.of());
        assertEquals(bare, enchantCost(none, 0, 1, 5, 1, 0, 5), "workCostPercent 0: no work cost");
    }

    @Test
    void learnedLevelsCostNoXpAndMoreOp() {
        Cost learned = enchantCost(D, 0, 1, 5, 1, 1, 0);
        assertEquals(new Cost(6 * M, 0), learned, "Sharpness I learned: 1.5x OP, no XP");
        // learned up to III: I to III learned, IV and V as usual
        Cost mixed = enchantCost(D, 0, 5, 5, 1, 3, 0);
        assertEquals((1 + 4 + 9) * 6 * M + (16 + 25) * 4 * M, mixed.op());
        assertEquals((4 + 5) * D.xpPerUnit(), mixed.xp());
        // above the vanilla max learned (a VI book) too
        assertEquals(0, enchantCost(D, 5, 6, 5, 1, 6, 0).xp());
        assertEquals(stepCost(D, 6, 5, 1, true, 2), enchantCost(D, 5, 6, 5, 1, 6, 2));
        Tuning same = new Tuning(D.bonus(), D.buffer(), D.input(), D.baseOp(), D.xpPerUnit(), D.steep(), D.mergePercent(), 25, 100, false, false, List.of());
        assertEquals(4 * M, enchantCost(same, 0, 1, 5, 1, 1, 0).op(), "learnedOpPercent 100: the same OP");
    }

    @Test
    void mergeLevels() {
        assertEquals(6, mergedLevel(5, 5, 7), "two V make VI on Chaotic");
        assertEquals(5, mergedLevel(5, 5, 5), "held at the Wyvern cap");
        assertEquals(5, mergedLevel(3, 5, 7), "different levels: the higher");
        assertEquals(5, mergedLevel(5, 3, 7), "a lower book changes nothing");
        assertEquals(6, mergedLevel(0, 6, 6), "onto a bare item");
        assertEquals(6, mergedLevel(0, 9, 6), "a book above the cap gives the cap");
        assertEquals(8, mergedLevel(8, 8, 6), "never lowers the target");
        assertEquals(8, mergedLevel(7, 7, 8), "two VII make VIII when the cap allows");
    }

    @Test
    void mergeCostsAreAPercent() {
        Cost full = enchantCost(D, 5, 6, 5, 1), half = mergeCost(D, 5, 6, 5, 1);
        assertEquals((full.op() * D.mergePercent() + 99) / 100, half.op());
        assertEquals((full.xp() * D.mergePercent() + 99) / 100, half.xp());
        assertEquals(Cost.NONE, mergeCost(num(D.baseOp(), D.xpPerUnit(), D.steep(), 0), 5, 6, 5, 1));
        assertEquals(new Cost(3, 1), new Cost(5, 1).percent(50), "rounded up");
    }

    // ------------------------------------------------------------------ #602: the Drake tier

    /** The approved numbers: Drake vanilla max, 4M store, 16k input, price 100%, 3 enchantments at most, no books. */
    @Test
    void drakeNumbers() {
        assertArrayEquals(new String[]{"drake", "wyvern", "draconic", "chaotic"}, TIER_NAMES);
        assertEquals(0, DRAKE);
        assertEquals(1, WYVERN);
        assertEquals(4, TIERS);
        assertArrayEquals(new int[]{0, 0, 1, 2}, D.bonus());
        assertArrayEquals(new long[]{4 * M, 16 * M, 128 * M, 1_000 * M}, D.buffer());
        assertArrayEquals(new long[]{16_000, 64_000, 512_000, 4 * M}, D.input());
        assertArrayEquals(new int[]{100, 100, 100, 100}, D.costPercent(), "the owner kept the Drake price at 100%");
        assertArrayEquals(new int[]{3, 0, 0, 0}, D.maxEnchantments());
        assertArrayEquals(new boolean[]{false, true, true, true}, D.learnBooks());
        assertEquals(4 * M, D.baseOp(), "the shared price stays");
        assertEquals(D.buffer()[WYVERN] / 4, D.buffer()[DRAKE], "a quarter of Wyvern's store");
        assertEquals(D.input()[WYVERN] / 4, D.input()[DRAKE], "a quarter of Wyvern's input");
        for (int t = 0; t < TIERS; t++) assertEquals(100, costPercent(D, t));
        assertEquals(3, maxEnchantments(D, DRAKE));
        for (int t = WYVERN; t <= CHAOTIC; t++) {
            assertEquals(0, maxEnchantments(D, t), TIER_NAMES[t] + ": no limit");
            assertTrue(learnsBooks(D, t), TIER_NAMES[t] + " learns books");
        }
        assertFalse(learnsBooks(D, DRAKE), "Drake learns no books");
    }

    /** #602: the Drake screen's Library and Learn book are greyed and their tooltip names the lowest tier that learns. */
    @Test
    void lowestLearningTierComesFromTheConfig() {
        assertEquals(WYVERN, lowestLearningTier(D), "Wyvern and up learn books by default");
        Tuning late = new Tuning(D.bonus(), D.buffer(), D.input(), D.baseOp(), D.xpPerUnit(), D.steep(), D.mergePercent(), D.workPercent(),
                D.learnedPercent(), false, false, List.of(), D.costPercent(), D.maxEnchantments(), new boolean[]{false, false, true, true});
        assertEquals(DRACONIC, lowestLearningTier(late), "read from the config, not fixed to Wyvern");
        Tuning none = new Tuning(D.bonus(), D.buffer(), D.input(), D.baseOp(), D.xpPerUnit(), D.steep(), D.mergePercent(), D.workPercent(),
                D.learnedPercent(), false, false, List.of(), D.costPercent(), D.maxEnchantments(), new boolean[]{false, false, false, false});
        assertEquals(-1, lowestLearningTier(none), "no tier learns");
        Tuning all = new Tuning(D.bonus(), D.buffer(), D.input(), D.baseOp(), D.xpPerUnit(), D.steep(), D.mergePercent(), D.workPercent(),
                D.learnedPercent(), false, false, List.of(), D.costPercent(), D.maxEnchantments(), new boolean[]{true, true, true, true});
        assertEquals(DRAKE, lowestLearningTier(all));
    }

    @Test
    void drakeAddsNoFourthEnchantment() {
        for (int on = 0; on < 3; on++) assertTrue(roomForNew(D, DRAKE, on), on + " on it: room for one more");
        assertFalse(roomForNew(D, DRAKE, 3), "3 on it: no new one");
        assertFalse(roomForNew(D, DRAKE, 7), "more (from elsewhere): still none");
        for (int t = WYVERN; t <= CHAOTIC; t++) assertTrue(roomForNew(D, t, 50), TIER_NAMES[t] + ": no limit");
        // a bad tier index is held to Drake .. Chaotic
        assertFalse(roomForNew(D, -3, 3));
        assertTrue(roomForNew(D, 99, 3));
    }

    @Test
    void tierPriceIsOnTheOpOnly() {
        Cost c = enchantCost(D, 0, 5, 5, 1);
        for (int t = 0; t < TIERS; t++) assertEquals(c, atTier(D, t, c), "100% on every tier: the plain price");
        Tuning dear = new Tuning(D.bonus(), D.buffer(), D.input(), D.baseOp(), D.xpPerUnit(), D.steep(), D.mergePercent(), D.workPercent(),
                D.learnedPercent(), false, false, List.of(), new int[]{125, 100, 100, 100}, D.maxEnchantments(), D.learnBooks());
        assertEquals(new Cost(275 * M, c.xp()), atTier(dear, DRAKE, c), "125%: a quarter more OP, the same XP");
        assertEquals(c, atTier(dear, WYVERN, c));
        assertEquals(new Cost(5, 3), atTier(dear, DRAKE, new Cost(4, 3)), "rounded up");
    }

    @Test
    void oldTuningWithoutTheNewKeysActsAsBefore() {
        Tuning old = new Tuning(new int[]{0, 1, 2}, new long[]{1, 2, 3}, new long[]{1, 2, 3}, 4 * M, 20, 4, 50, 25, 150, false, false, List.of());
        assertArrayEquals(new int[]{100, 100, 100}, old.costPercent());
        assertArrayEquals(new int[]{0, 0, 0}, old.maxEnchantments());
        assertArrayEquals(new boolean[]{true, true, true}, old.learnBooks());
        assertEquals(100, costPercent(old, CHAOTIC), "a short array reads as 100%");
        assertEquals(0, maxEnchantments(old, CHAOTIC), "and as no limit");
        assertTrue(learnsBooks(old, CHAOTIC), "and as learning books");
        assertEquals(5, cap(old, CHAOTIC, 5, false, false), "a short bonus array reads as 0");
    }

    /** The config keys of the Drake section and the new per-tier keys, read from EnchanterConfig's source. */
    @Test
    void configKeys() throws java.io.IOException {
        String src = java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/java/dev/restjack/draconicascension/enchanter/EnchanterConfig.java"));
        int loop = src.indexOf("B.push(TIER_NAMES[t]);");
        assertTrue(loop > 0, "one section per tier name, so an [enchanter.drake] section");
        String perTier = src.substring(loop, src.indexOf("B.pop();", loop));
        for (String key : new String[]{"levelsAboveMax", "bufferOP", "inputPerTick", "costPercent", "maxEnchantments", "learnBooks"})
            assertTrue(perTier.contains("\"" + key + "\""), "[enchanter.<tier>] " + key);
        assertTrue(src.contains("push(\"enchanter\")"));
    }
}
