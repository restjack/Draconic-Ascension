package dev.restjack.draconicascension.disenchanter;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.disenchanter.DisenchantLogic.*;

/** #499: the Disenchanter's rules, plain Java. */
class DisenchantLogicTest {
    static final Tuning D = Tuning.DEFAULT;

    static Ench e(String id, int level, int max, int anvil) {
        return new Ench(id, level, max, anvil, false, Set.of());
    }

    static final Ench SHARP = e("minecraft:sharpness", 5, 5, 1);
    static final Ench UNB = e("minecraft:unbreaking", 3, 3, 2);
    static final Ench CURSE = new Ench("minecraft:vanishing_curse", 1, 1, 8, true, Set.of("minecraft:curse"));
    static final Ench MOD = e("somemod:deep_pull", 2, 3, 4);

    @Test
    void allTakesEveryAllowedOne() {
        Plan p = plan(D, List.of(SHARP, UNB, CURSE), ALL);
        assertEquals(List.of(SHARP, UNB), p.pulled());
        assertEquals(List.of(CURSE), p.refused());
        assertFalse(p.targetMissing());
        assertEquals(2, p.books());
    }

    @Test
    void oneTakesOnlyThePicked() {
        Plan p = plan(D, List.of(SHARP, UNB), "minecraft:unbreaking");
        assertEquals(List.of(UNB), p.pulled());
        assertTrue(plan(D, List.of(SHARP), "minecraft:unbreaking").targetMissing());
    }

    @Test
    void filters() {
        assertEquals(Refusal.CURSE, refusal(D, CURSE));
        assertNull(refusal(D.withFilters(true, List.of(), List.of(), false), CURSE));
        Tuning deny = D.withFilters(true, List.of(), List.of("#minecraft:curse", "minecraft:sharp*"), false);
        assertEquals(Refusal.DENIED, refusal(deny, CURSE), "a tag on the deny list, even with curses allowed");
        assertEquals(Refusal.DENIED, refusal(deny, SHARP), "a glob");
        Tuning allow = D.withFilters(false, List.of("@somemod"), List.of(), false);
        assertNull(refusal(allow, MOD), "a mod on the allow list");
        assertEquals(Refusal.DENIED, refusal(allow, SHARP), "not on a non-empty allow list");
        Tuning both = D.withFilters(false, List.of("*"), List.of("somemod:deep_pull"), false);
        assertEquals(Refusal.DENIED, refusal(both, MOD), "the deny list wins");
        Ench ten = e("minecraft:sharpness", 10, 5, 1);
        assertEquals(Refusal.OVER_MAX, refusal(D, ten));
        assertNull(refusal(D.withFilters(false, List.of(), List.of(), true), ten));
        assertTrue(matches("sharpness", SHARP), "no namespace means minecraft");
    }

    @Test
    void cost() {
        assertEquals(5 + 6, points(List.of(SHARP, UNB)));
        Cost c = DisenchantLogic.cost(D, List.of(SHARP, UNB));
        assertEquals(11 * D.opPerPoint(), c.op());
        assertEquals(11, c.levels());
        assertEquals(new Cost(0, 0), DisenchantLogic.cost(D, List.of()));
        Tuning half = new Tuning(CostType.XP, 1, 0.5, 0.1, false, List.of(), List.of(), false, D.buffer(), D.input(), D.ticksPerPull(),
                true, true, true, 5.0);
        assertEquals(3, DisenchantLogic.cost(half, List.of(SHARP)).levels(), "2.5 rounds up");
        assertEquals(CostType.XP, CostType.of(" XP "));
        assertNull(CostType.of("liquid"));
    }

    @Test
    void tiers() {
        assertTrue(damages(WYVERN));
        assertFalse(damages(DRACONIC));
        assertFalse(damages(CHAOTIC));
        assertTrue(resetsRepairCost(CHAOTIC));
        assertFalse(resetsRepairCost(DRACONIC));
        assertEquals(10 + 157, damageAfter(10, 1561, 1, 0.1), "a tenth, rounded up");
        assertEquals(1560, damageAfter(1500, 1561, 3, 0.1), "never broken: one point left");
        assertEquals(0, damageAfter(0, 0, 2, 0.1), "no durability: untouched");
        assertEquals(10, damageAfter(10, 100, 2, 0), "no wear set");
    }

    @Test
    void states() {
        Plan p = plan(D, List.of(SHARP), ALL);
        long op = DisenchantLogic.cost(D, p.pulled()).op();
        assertEquals(State.EMPTY, state(D, null, false, true, 9, 6, op, op, false));
        assertEquals(State.NOTHING, state(D, plan(D, List.of(), ALL), false, true, 9, 6, op, op, false));
        assertEquals(State.REFUSED, state(D, plan(D, List.of(CURSE), ALL), true, true, 9, 6, op, op, false));
        assertEquals(State.NOT_ON_ITEM, state(D, plan(D, List.of(SHARP), "minecraft:unbreaking"), true, true, 9, 6, op, op, false));
        assertEquals(State.OFF, state(D, p, true, false, 9, 6, op, op, false));
        assertEquals(State.NO_BOOKS, state(D, p, true, true, 0, 6, op, op, false));
        assertEquals(State.OUTPUT_FULL, state(D, p, true, true, 9, 0, op, op, false));
        assertEquals(State.TOO_COSTLY, state(D, p, true, true, 9, 6, op, op - 1, false));
        assertEquals(State.NO_POWER, state(D, p, true, true, 9, 6, op - 1, op, false));
        assertEquals(State.READY, state(D, p, true, true, 9, 6, op, op, false));
        assertEquals(State.PULLING, state(D, p, true, true, 9, 6, op, op, true));
        Tuning xp = D.withCost(CostType.XP);
        assertEquals(State.READY, state(xp, p, true, true, 9, 6, 0, 1, false), "XP: no energy needed");
        assertEquals(State.NEEDS_PLAYER, state(xp, p, true, true, 9, 6, 0, 1, true), "XP with Auto: waits for a player");
        assertTrue(State.REFUSED.skipped() && State.NOTHING.skipped() && State.NOT_ON_ITEM.skipped());
        assertFalse(State.NO_BOOKS.skipped());
        assertTrue(controlSays(State.READY) && !controlSays(State.EMPTY));
        assertTrue(offLine(true, 1).key().endsWith(".idle.needs_signal"), "a Control stop in the Control panel's words");
        assertEquals("screen.draconicascension.disenchanter.state.off", offLine(false, 1).key());
    }

    // ------------------------------------------------------------------ step 2: modes and books

    @Test
    void splitLevel() {
        Plan p = plan(D, List.of(SHARP, UNB), "minecraft:sharpness", Mode.SPLIT, false);
        assertEquals(List.of(SHARP), p.pulled());
        assertEquals(1, p.taken(SHARP), "one level onto the book");
        assertEquals(4, p.left(SHARP), "Sharpness V keeps IV");
        assertEquals(1, p.books());
        assertEquals(D.opPerPoint(), DisenchantLogic.cost(D, p).op(), "one level of Sharpness: 1 point");
        Ench one = e("minecraft:looting", 1, 3, 2);
        assertEquals(Refusal.MIN_LEVEL, refusal(D, one, Mode.SPLIT));
        assertNull(refusal(D, one, Mode.PULL));
        Plan lone = plan(D, List.of(one), ALL, Mode.SPLIT, false);
        assertTrue(onlyLevelOne(D, lone));
        assertEquals(State.MIN_LEVEL, state(D, lone, true, true, 9, 6, 1L << 40, 1L << 40, false));
        assertTrue(State.MIN_LEVEL.skipped(), "Auto moves an item split down to level I on");
        Plan mixed = plan(D, List.of(one, CURSE), ALL, Mode.SPLIT, false);
        assertFalse(onlyLevelOne(D, mixed), "a curse too: the usual refused line");
        assertEquals(Refusal.CURSE, refusal(D, CURSE, Mode.SPLIT), "the filters come first");
    }

    @Test
    void dropLevel() {
        Plan p = plan(D, List.of(SHARP, UNB, CURSE), ALL, Mode.DROP, false);
        assertEquals(List.of(SHARP, UNB), p.pulled(), "curses stay, as for Pull");
        assertEquals(0, p.books(), "no books");
        assertEquals(4, p.left(SHARP));
        assertEquals(new Cost(0, 0), DisenchantLogic.cost(D, p), "free");
        assertEquals(Math.round(5.0 * (5 + 6)), xpBack(D, p), "5 XP a point of the dropped levels");
        assertEquals(0, xpBack(D, plan(D, List.of(SHARP), ALL, Mode.SPLIT, false)), "only Drop gives XP");
        Tuning xp = D.withCost(CostType.XP);
        assertEquals(State.PULLING, state(xp, p, true, true, 0, 0, 0, 1, true), "Drop costs nothing: Auto runs with an XP cost");
    }

    @Test
    void bookSplitter() {
        Plan p = plan(D, List.of(SHARP, UNB, MOD, CURSE), ALL, Mode.PULL, true);
        assertTrue(p.book());
        assertEquals(List.of(SHARP, UNB, MOD), p.pulled());
        assertEquals(3, p.books(), "a plain book each");
        Plan one = plan(D, List.of(SHARP), ALL, Mode.PULL, true);
        assertTrue(one.single(), "a one-enchantment book: nothing to split");
        assertEquals(State.SINGLE, state(D, one, true, true, 9, 6, 1L << 40, 1L << 40, false));
        Plan lvl = plan(D, List.of(SHARP), ALL, Mode.SPLIT, true);
        assertFalse(lvl.single(), "Split level works on a one-enchantment book");
        assertEquals(List.of(SHARP), lvl.pulled());
    }

    @Test
    void modeSwitches() {
        Tuning off = D.withModes(false, false, false);
        assertTrue(off.allows(Mode.PULL, false));
        assertFalse(off.allows(Mode.SPLIT, false));
        assertFalse(off.allows(Mode.DROP, false));
        assertFalse(off.allows(Mode.PULL, true), "books off");
        assertTrue(D.withModes(true, true, false).allows(Mode.SPLIT, false));
        Plan p = plan(off, List.of(SHARP), ALL, Mode.SPLIT, false);
        assertEquals(State.MODE_OFF, state(off, p, true, true, 9, 6, 1L << 40, 1L << 40, false));
        assertTrue(State.MODE_OFF.skipped());
        assertEquals(Mode.PULL, Mode.of(9), "a bad saved index is Pull");
        assertEquals(Mode.DROP, Mode.of(2));
    }

    // ------------------------------------------------------------------ step 3

    @Test
    void blockFilterAfterTheServer() {
        Tuning curses = D.withFilters(true, List.of(), List.of(), false);
        Ench mending = e("minecraft:mending", 1, 1, 4);
        Filter f = new Filter(true, List.of(" Minecraft:Mending ", "minecraft:mending", ""));
        assertEquals(List.of("minecraft:mending"), f.keep(), "trimmed, lower case, once, no blanks");
        Plan p = plan(curses, List.of(SHARP, mending, CURSE), ALL, Mode.PULL, false, f);
        assertEquals(List.of(SHARP), p.pulled());
        assertEquals(Refusal.KEPT, refusal(curses, mending, Mode.PULL, f));
        assertEquals(Refusal.KEPT, refusal(curses, CURSE, Mode.PULL, f), "skip curses even when the server allows them");
        assertEquals(Refusal.CURSE, refusal(D, CURSE, Mode.PULL, f), "the server's reason comes first");
        assertEquals(Refusal.KEPT, refusal(D, e("minecraft:mending", 1, 1, 4), Mode.SPLIT, f), "kept before level I");
        assertTrue(new Filter(false, List.of("#minecraft:curse")).keeps(CURSE), "patterns as on the server lists");
        assertNull(refusal(D, SHARP, Mode.PULL, Filter.NONE));
    }

    @Test
    void filterSavesAndToggles() {
        assertEquals("", Filter.NONE.encode(), "no filter saves as before");
        assertEquals(Filter.NONE, Filter.decode(""));
        assertEquals(Filter.NONE, Filter.decode(null));
        Filter f = Filter.NONE.withSkipCurses(true).toggled("minecraft:mending").toggled("minecraft:unbreaking");
        assertEquals("c;minecraft:mending;minecraft:unbreaking", f.encode());
        assertEquals(f, Filter.decode(f.encode()));
        Filter g = f.toggled("minecraft:mending");
        assertEquals(List.of("minecraft:unbreaking"), g.keep());
        assertEquals("-;minecraft:unbreaking", g.withSkipCurses(false).encode());
        assertEquals(g.withSkipCurses(false), Filter.decode("-;minecraft:unbreaking"));
        assertFalse(new Filter(false, List.of("a;b")).listed("a;b"), "no ';' in an entry");
        List<String> many = new java.util.ArrayList<>();
        for (int i = 0; i < 50; i++) many.add("m:e" + i);
        assertEquals(Filter.MAX_KEEP, new Filter(false, many).keep().size());
    }

    @Test
    void liquidXpCost() {
        assertEquals(CostType.LIQUID_XP, CostType.of("liquid_xp"));
        assertEquals("liquid_xp", CostType.LIQUID_XP.id());
        assertEquals(0, liquidPoints(0));
        assertEquals(7, liquidPoints(1));
        assertEquals(55, liquidPoints(5));
        assertEquals(1395, liquidPoints(30));
        Tuning liquid = D.withCost(CostType.LIQUID_XP);
        Plan p = plan(liquid, List.of(SHARP), ALL);
        assertEquals(55, DisenchantLogic.cost(liquid, p).points(), "Sharpness V: 5 levels, 55 XP");
        assertEquals(State.NO_LIQUID, state(liquid, p, true, true, 9, 6, 0, 0, true, 54));
        assertEquals(State.PULLING, state(liquid, p, true, true, 9, 6, 0, 0, true, 55), "Auto runs: the tank pays");
        assertEquals(State.READY, state(liquid, p, true, true, 9, 6, 0, 0, false, 55));
        Plan drop = plan(liquid, List.of(SHARP), ALL, Mode.DROP, false);
        assertEquals(State.PULLING, state(liquid, drop, true, true, 0, 0, 0, 0, true, 0), "Drop level costs nothing");
        assertEquals(30_000, D.xpTank());
        assertEquals(12, D.withXpTank(12).xpTank());
    }

    /** #541: the target a player or computer sends is capped at 128 and must look like an id. */
    @Test
    void targetIsCappedAndChecked() {
        assertEquals(ALL, cleanTarget(null));
        assertEquals(ALL, cleanTarget("   "));
        assertEquals("minecraft:sharpness", cleanTarget(" Minecraft:Sharpness "));
        assertEquals("dagametest:deep_pull", cleanTarget("dagametest:deep_pull"));
        assertNull(cleanTarget("sharpness"), "no namespace");
        assertNull(cleanTarget("minecraft:sharp ness"), "a space");
        String ns = "a:";
        assertEquals(ns + "b".repeat(TARGET_MAX - 2), cleanTarget(ns + "b".repeat(TARGET_MAX - 2)), "exactly 128 is fine");
        assertNull(cleanTarget(ns + "b".repeat(TARGET_MAX - 1)), "129 is too long");
        assertNull(cleanTarget("x".repeat(32_000)), "a huge string");
    }

    // ------------------------------------------------------------------ #602: the Drake tier

    /** #602: the tier scale (0 Drake .. 3 Chaotic) and the Drake numbers: a quarter of Wyvern's store and input, half its pace. */
    @Test
    void drakeNumbers() {
        assertEquals(4, TIERS);
        assertArrayEquals(new String[]{"drake", "wyvern", "draconic", "chaotic"}, TIER_NAMES);
        assertEquals(0, DRAKE);
        assertEquals("wyvern", TIER_NAMES[WYVERN]);
        assertEquals("chaotic", TIER_NAMES[CHAOTIC]);
        assertEquals(250_000, buffer(D, DRAKE));
        assertEquals(12_500, input(D, DRAKE));
        assertEquals(80, ticksPerPull(D, DRAKE));
        assertEquals(0.2, D.drakeDamage());
        assertFalse(pullsAll(D, DRAKE));
        assertFalse(splitsAt(D, DRAKE));
        // the old tiers keep their numbers and features
        assertEquals(1_000_000, buffer(D, WYVERN));
        assertEquals(50_000, input(D, WYVERN));
        assertEquals(40, ticksPerPull(D, WYVERN));
        assertEquals(16_000_000, buffer(D, CHAOTIC));
        assertEquals(10, ticksPerPull(D, CHAOTIC));
        assertEquals(0.1, D.wyvernDamage());
        for (int t = WYVERN; t <= CHAOTIC; t++) {
            assertTrue(pullsAll(D, t), TIER_NAMES[t]);
            assertTrue(splitsAt(D, t), TIER_NAMES[t]);
        }
    }

    /** #602: Drake wears 0.2 a pull, Wyvern 0.1, the others nothing; Chaotic alone resets the repair cost. */
    @Test
    void drakeWear() {
        assertTrue(damages(DRAKE));
        assertTrue(damages(WYVERN));
        assertFalse(damages(DRACONIC));
        assertFalse(resetsRepairCost(DRAKE));
        assertEquals(0.2, wear(D, DRAKE));
        assertEquals(0.1, wear(D, WYVERN));
        assertEquals(0.0, wear(D, DRACONIC));
        assertEquals(0.0, wear(D, CHAOTIC));
        assertEquals(10 + 313, damageAfter(10, 1561, 1, wear(D, DRAKE)), "a fifth, rounded up");
        assertEquals(1560, damageAfter(1000, 1561, 2, wear(D, DRAKE)), "never broken");
    }

    /** #602: the Drake one takes one enchantment a press; with All that is the first one it may take. */
    @Test
    void drakeTakesOneAPress() {
        Plan p = plan(D, DRAKE, List.of(CURSE, SHARP, UNB), ALL, Mode.PULL, false, Filter.NONE);
        assertEquals(List.of(SHARP), p.pulled(), "the first one it may take (the curse stays on)");
        assertEquals(1, p.books());
        assertEquals(DisenchantLogic.cost(D, List.of(SHARP)), DisenchantLogic.cost(D, p), "the cost of that one only");
        Plan wy = plan(D, WYVERN, List.of(CURSE, SHARP, UNB), ALL, Mode.PULL, false, Filter.NONE);
        assertEquals(List.of(SHARP, UNB), wy.pulled(), "Wyvern takes all");
        Plan one = plan(D, DRAKE, List.of(SHARP, UNB), "minecraft:unbreaking", Mode.PULL, false, Filter.NONE);
        assertEquals(List.of(UNB), one.pulled(), "a picked one");
        Plan book = plan(D, DRAKE, List.of(SHARP, UNB, MOD), ALL, Mode.PULL, true, Filter.NONE);
        assertEquals(List.of(SHARP), book.pulled(), "a book: one enchantment off it a press");
        Plan drop = plan(D, DRAKE, List.of(SHARP, UNB), ALL, Mode.DROP, false, Filter.NONE);
        assertEquals(List.of(SHARP), drop.pulled(), "Drop level: one enchantment a press too");
        assertEquals(State.READY, state(D, DRAKE, p, true, true, 9, 6, 1_000_000, 1_000_000, false, 0));
    }

    /** #602: the Drake one has no Split level: its state says so and Auto passes the item on. */
    @Test
    void drakeHasNoSplitLevel() {
        assertFalse(D.allows(Mode.SPLIT, false, DRAKE));
        assertTrue(D.allows(Mode.PULL, false, DRAKE));
        assertTrue(D.allows(Mode.DROP, false, DRAKE));
        assertTrue(D.allows(Mode.SPLIT, false, WYVERN));
        Plan p = plan(D, DRAKE, List.of(SHARP), ALL, Mode.SPLIT, false, Filter.NONE);
        State s = state(D, DRAKE, p, true, true, 9, 6, 1_000_000, 1_000_000, true, 0);
        assertEquals(State.TIER_MODE_OFF, s);
        assertTrue(s.skipped(), "Auto moves the item on");
        assertEquals(State.PULLING, state(D, WYVERN, plan(D, WYVERN, List.of(SHARP), ALL, Mode.SPLIT, false, Filter.NONE),
                true, true, 9, 6, 1_000_000, 1_000_000, true, 0));
        Tuning off = D.withModes(false, true, true);
        assertEquals(State.MODE_OFF, state(off, DRAKE, p, true, true, 9, 6, 1_000_000, 1_000_000, true, 0), "the server switch first");
    }

    /** #602: numbers made without the new keys (an old caller, a test) keep every tier as it was. */
    @Test
    void oldTuningsKeepEveryTier() {
        Tuning old = new Tuning(CostType.ENERGY, 20_000, 1.0, 0.1, false, List.of(), List.of(), false,
                new long[]{1, 2, 3}, new long[]{1, 2, 3}, new int[]{1, 2, 3}, true, true, true, 5.0, 30_000);
        for (int t = 0; t < TIERS; t++) {
            assertTrue(pullsAll(old, t));
            assertTrue(splitsAt(old, t));
        }
        assertEquals(3, buffer(old, CHAOTIC), "a short array: its last entry");
        assertEquals(0.0, old.drakeDamage());
        Tuning set = D.withTierKeys(0.5, new boolean[]{true, true, true, true}, new boolean[]{true, false, true, true});
        assertTrue(pullsAll(set, DRAKE));
        assertFalse(splitsAt(set, WYVERN));
        assertEquals(0.5, wear(set, DRAKE));
        assertEquals(0.5, D.withCost(CostType.XP).withFilters(true, List.of(), List.of(), true).withModes(true, true, true)
                .withXpTank(5).withTierKeys(0.5, new boolean[4], new boolean[4]).drakeDamage(), "the with-copies keep the keys");
        assertFalse(splitsAt(D.withXpTank(5), DRAKE), "withXpTank keeps the Drake keys");
    }
}
