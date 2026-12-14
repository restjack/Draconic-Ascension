package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.quarry.QuarryModules.Fit;
import dev.restjack.draconicascension.quarry.QuarryModules.Kind;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** #511 part 4a: the quarry's module rules (slots, refusals, switches, costs), no game needed. */
class QuarryModulesTest {
    private static final QuarryModules.Costs C = QuarryModules.Costs.DEFAULT;

    @Test
    void slotsByTier() {
        assertEquals(2, QuarryModules.slots(QuarryMath.DRAKE));
        assertEquals(4, QuarryModules.slots(QuarryMath.WYVERN));
        assertEquals(6, QuarryModules.slots(QuarryMath.DRACONIC));
        assertEquals(8, QuarryModules.slots(QuarryMath.CHAOTIC));
        assertEquals(0, QuarryModules.slots(QuarryMath.CREATIVE));
        assertTrue(QuarryModules.builtIn(QuarryMath.CREATIVE));
        assertFalse(QuarryModules.builtIn(QuarryMath.CHAOTIC));
    }

    @Test
    void refusals() {
        List<Fit> one = List.of(new Fit(Kind.FORTUNE, 2));
        assertNull(QuarryModules.refusal(one, Kind.SHEARS, QuarryMath.DRAKE));
        assertEquals("has", QuarryModules.refusal(one, Kind.FORTUNE, QuarryMath.CHAOTIC));
        assertEquals("clash", QuarryModules.refusal(one, Kind.SILK, QuarryMath.CHAOTIC));
        assertEquals("clash", QuarryModules.refusal(List.of(new Fit(Kind.SILK, 1)), Kind.FORTUNE, QuarryMath.CHAOTIC));
        assertEquals("slots_full", QuarryModules.refusal(List.of(new Fit(Kind.FORTUNE, 1), new Fit(Kind.SHEARS, 1)), Kind.MUFFLER, QuarryMath.DRAKE));
        assertEquals("built_in", QuarryModules.refusal(List.of(), Kind.MUFFLER, QuarryMath.CREATIVE));
    }

    @Test
    void overflowGoesToHeld() {
        assertEquals(0, QuarryModules.overflow(2, QuarryMath.DRAKE));
        assertEquals(2, QuarryModules.overflow(4, QuarryMath.DRAKE));
        assertEquals(0, QuarryModules.overflow(4, QuarryMath.WYVERN));
    }

    @Test
    void activeLeavesOutSwitchedOff() {
        List<Fit> f = List.of(new Fit(Kind.FORTUNE, 2), new Fit(Kind.SHEARS, 1), new Fit(Kind.MUFFLER, 1));
        QuarryModules.Active a = QuarryModules.active(f, Set.of(Kind.SHEARS), QuarryMath.DRACONIC);
        assertEquals(2, a.fortune());
        assertFalse(a.shears());
        assertTrue(a.muffler());
        assertEquals(20, QuarryModules.percent(C, a)); // Fortune II, Muffler free
    }

    @Test
    void creativeHasEverythingOffAtFirstAndFortuneOrSilk() {
        Set<Kind> off = QuarryModules.creativeDefaultOff();
        assertTrue(QuarryModules.active(List.of(), off, QuarryMath.CREATIVE).on().isEmpty());
        Set<Kind> next = QuarryModules.switched(off, Kind.FORTUNE, true, true);
        assertEquals(3, QuarryModules.active(List.of(), next, QuarryMath.CREATIVE).fortune());
        next = QuarryModules.switched(next, Kind.SILK, true, true);
        QuarryModules.Active a = QuarryModules.active(List.of(), next, QuarryMath.CREATIVE);
        assertTrue(a.silk());
        assertEquals(0, a.fortune());
        // a save with both on: Silk Touch gives way
        assertFalse(QuarryModules.active(List.of(), EnumSet.noneOf(Kind.class), QuarryMath.CREATIVE).silk());
    }

    @Test
    void costPercent() {
        assertEquals(30, QuarryModules.percent(C, Kind.FORTUNE, 3));
        assertEquals(10, QuarryModules.percent(C, Kind.SILK, 1));
        assertEquals(6_885, QuarryModules.withPercent(5_100, 35));
        assertEquals(5_100, QuarryModules.withPercent(5_100, 0));
        assertEquals(0, QuarryModules.withPercent(0, 50)); // Creative stays free
    }

    @Test
    void keysRoundTrip() {
        Set<Kind> k = EnumSet.of(Kind.FILTER, Kind.FORTUNE);
        assertEquals(List.of("fortune", "filter"), QuarryModules.keys(k));
        assertEquals(k, QuarryModules.kinds(List.of("filter", "fortune", "nope")));
        for (Kind kind : Kind.values()) {
            assertEquals(kind, Kind.ofType(kind.type));
            assertEquals(kind, Kind.ofKey(kind.key));
        }
        assertNull(Kind.ofType("laser_range"));
    }
}
