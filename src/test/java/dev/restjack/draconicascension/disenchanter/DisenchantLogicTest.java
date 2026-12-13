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
        Tuning half = new Tuning(CostType.XP, 1, 0.5, 0.1, false, List.of(), List.of(), false, D.buffer(), D.input(), D.ticksPerPull());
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
}
