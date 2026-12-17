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
        assertEquals("slots_full", QuarryModules.refusal(List.of(new Fit(Kind.FORTUNE, 1), new Fit(Kind.SHEARS, 1)), Kind.FILTER, QuarryMath.DRAKE));
        assertEquals("built_in", QuarryModules.refusal(List.of(), Kind.FILTER, QuarryMath.CREATIVE));
    }

    @Test
    void overflowGoesToHeld() {
        assertEquals(0, QuarryModules.overflow(2, QuarryMath.DRAKE));
        assertEquals(2, QuarryModules.overflow(4, QuarryMath.DRAKE));
        assertEquals(0, QuarryModules.overflow(4, QuarryMath.WYVERN));
    }

    @Test
    void activeLeavesOutSwitchedOff() {
        List<Fit> f = List.of(new Fit(Kind.FORTUNE, 2), new Fit(Kind.SHEARS, 1), new Fit(Kind.FILTER, 1));
        QuarryModules.Active a = QuarryModules.active(f, Set.of(Kind.SHEARS), QuarryMath.DRACONIC);
        assertEquals(2, a.fortune());
        assertFalse(a.shears());
        assertTrue(a.filter());
        assertEquals(25, QuarryModules.percent(C, a)); // Fortune II +20, Filter +5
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

    // ------------------------------------------------------------------ part 4b

    @Test
    void ownModulesTierGatesAndStacks() {
        assertEquals("tier", QuarryModules.refusal(List.of(), Kind.ORE_SCANNER, QuarryMath.DRAKE));
        assertNull(QuarryModules.refusal(List.of(), Kind.ORE_SCANNER, QuarryMath.WYVERN));
        assertEquals("tier", QuarryModules.refusal(List.of(), Kind.EXTRA_HEAD, QuarryMath.WYVERN));
        int[] limits = {1, 2, 3, 4};
        int[] tiers = {QuarryMath.DRAKE, QuarryMath.WYVERN, QuarryMath.DRACONIC, QuarryMath.CHAOTIC};
        for (int i = 0; i < tiers.length; i++) {
            List<Fit> f = new java.util.ArrayList<>();
            for (int n = 0; n < limits[i]; n++) {
                assertNull(QuarryModules.refusal(f, Kind.SPEED, tiers[i]));
                f.add(new Fit(Kind.SPEED, 1));
            }
            assertEquals("stack_full", QuarryModules.refusal(f, Kind.SPEED, tiers[i]));
        }
        assertEquals(1, Kind.EXTRA_HEAD.stackLimit(QuarryMath.DRACONIC));
        assertEquals(2, Kind.EXTRA_HEAD.stackLimit(QuarryMath.CHAOTIC));
        assertEquals("has", QuarryModules.refusal(List.of(new Fit(Kind.MOB_GUARD, 1)), Kind.MOB_GUARD, QuarryMath.CHAOTIC));
    }

    @Test
    void keepHoldsWhatATierCannotTake() {
        List<Fit> f = List.of(new Fit(Kind.SPEED, 1), new Fit(Kind.SPEED, 1), new Fit(Kind.ORE_SCANNER, 1), new Fit(Kind.MOB_GUARD, 1));
        assertArrayEquals(new boolean[]{true, false, false, true}, QuarryModules.keep(f, QuarryMath.DRAKE));
        assertArrayEquals(new boolean[]{true, true, true, true}, QuarryModules.keep(f, QuarryMath.WYVERN));
    }

    @Test
    void stacksCountAndCostEach() {
        List<Fit> f = List.of(new Fit(Kind.SPEED, 1), new Fit(Kind.SPEED, 1), new Fit(Kind.EFFICIENCY, 1), new Fit(Kind.EXTRA_HEAD, 1));
        QuarryModules.Active a = QuarryModules.active(f, Set.of(), QuarryMath.DRACONIC);
        assertEquals(2, a.count(Kind.SPEED));
        assertEquals(2, a.heads());
        assertEquals(2 * 50 - 20 + 10, QuarryModules.percent(C, a)); // Speed +50% each (the power rule)
        assertEquals(7_650, QuarryModules.withPercent(5_100, 50)); // one Speed: 1.5x a block
        QuarryModules.Active eff = QuarryModules.active(List.of(new Fit(Kind.EFFICIENCY, 1), new Fit(Kind.EFFICIENCY, 1)), Set.of(), QuarryMath.WYVERN);
        assertEquals(-40, QuarryModules.percent(C, eff));
        assertEquals(4_080, QuarryModules.withPercent(5_100, -20));
        assertEquals(510, QuarryModules.withPercent(5_100, -500)); // never below -90%
        QuarryModules.Active creative = QuarryModules.active(List.of(), Set.of(), QuarryMath.CREATIVE);
        assertEquals(4, creative.count(Kind.SPEED));
        assertEquals(3, creative.heads());
        assertFalse(creative.has(Kind.OVERCLOCK));
    }

    @Test
    void speedFactor() {
        QuarryModules.Effects e = QuarryModules.Effects.DEFAULT;
        assertEquals(1.0, QuarryModules.speedFactor(e, QuarryModules.Active.NONE), 1e-9);
        QuarryModules.Active two = QuarryModules.active(List.of(new Fit(Kind.SPEED, 1), new Fit(Kind.SPEED, 1)), Set.of(), QuarryMath.WYVERN);
        assertEquals(2.0, QuarryModules.speedFactor(e, two), 1e-9);
        QuarryModules.Active slow = QuarryModules.active(List.of(new Fit(Kind.EFFICIENCY, 1), new Fit(Kind.EFFICIENCY, 1)), Set.of(), QuarryMath.WYVERN);
        assertEquals(0.75 * 0.75, QuarryModules.speedFactor(e, slow), 1e-9);
        // 1.5x a block at 2x speed (two Speed modules): 3x the power a tick
        assertEquals(3_000, QuarryModules.withPercent(2_000, 50));
    }

    // ------------------------------------------------------------------ #530

    @Test
    void retiredKindsNeverGoInAndDoNothing() {
        Set<Kind> retired = EnumSet.of(Kind.OVERCLOCK, Kind.SAFE_EDGES, Kind.MUFFLER);
        for (Kind k : Kind.values()) assertEquals(retired.contains(k), k.retired(), k.key);
        assertEquals(Kind.values().length - 3, Kind.used().size());
        for (Kind k : retired) {
            assertFalse(Kind.used().contains(k));
            for (int t = QuarryMath.DRAKE; t <= QuarryMath.CREATIVE; t++) {
                assertEquals("retired", QuarryModules.refusal(List.of(), k, t), k.key);
                assertEquals(0, k.stackLimit(t), k.key);
            }
            assertEquals(0, QuarryModules.percent(C, k, 1));
        }
        // an old save with them fitted: they are not kept (they go to the held items) and do nothing meanwhile
        List<Fit> old = List.of(new Fit(Kind.OVERCLOCK, 1), new Fit(Kind.SPEED, 1), new Fit(Kind.SAFE_EDGES, 1), new Fit(Kind.MUFFLER, 1));
        assertArrayEquals(new boolean[]{false, true, false, false}, QuarryModules.keep(old, QuarryMath.CHAOTIC));
        QuarryModules.Active a = QuarryModules.active(old, Set.of(), QuarryMath.CHAOTIC);
        assertEquals(Set.of(Kind.SPEED), a.on());
        assertEquals(50, QuarryModules.percent(C, a));
        assertEquals(1.5, QuarryModules.speedFactor(QuarryModules.Effects.DEFAULT, a), 1e-9);
        // Creative lists only the kinds in use
        assertEquals(Kind.used().size(), QuarryModules.present(List.of(), QuarryMath.CREATIVE).size());
        QuarryModules.Active creative = QuarryModules.active(List.of(), Set.of(), QuarryMath.CREATIVE);
        for (Kind k : retired) assertFalse(creative.has(k));
    }

    @Test
    void soundVolumeSteps() {
        assertEquals(QuarryVolume.FULL, QuarryVolume.load(100));
        assertEquals(50, QuarryVolume.load(40));
        assertEquals(QuarryVolume.MUFFLED, QuarryVolume.load(20));
        assertEquals(0, QuarryVolume.load(-5));
        assertEquals(QuarryVolume.FULL, QuarryVolume.load(300));
        assertEquals(50, QuarryVolume.step(100, 1));
        assertEquals(0, QuarryVolume.step(100, -1));
        assertEquals(100, QuarryVolume.step(0, 1));
        assertEquals(0.2F, QuarryVolume.scale(1F, QuarryVolume.MUFFLED), 1e-6);
        assertEquals(0F, QuarryVolume.scale(1F, 0), 1e-6);
    }
}
