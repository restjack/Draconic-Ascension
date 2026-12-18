package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.quarry.QuarryModules.Fit;
import dev.restjack.draconicascension.quarry.QuarryModules.Kind;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** #554: the Heads setting: the most heads, the clamp, what is saved, and the modules at work for the heads in use. */
class QuarryHeadsTest {
    private static final QuarryModules.Costs C = QuarryModules.Costs.DEFAULT;

    private static QuarryModules.Active chaotic(int extraHeads, Kind... more) {
        List<Fit> f = new java.util.ArrayList<>();
        for (int i = 0; i < extraHeads; i++) f.add(new Fit(Kind.EXTRA_HEAD, 1));
        for (Kind k : more) f.add(new Fit(k, 1));
        return QuarryModules.active(f, Set.of(), QuarryMath.CHAOTIC);
    }

    @Test
    void maxFollowsModulesAndTier() {
        assertEquals(1, QuarryHeads.max(chaotic(0), QuarryMath.CHAOTIC));
        assertEquals(3, QuarryHeads.max(chaotic(2), QuarryMath.CHAOTIC));
        assertEquals(2, QuarryHeads.max(chaotic(2), QuarryMath.DRACONIC)); // the tier's most
        assertEquals(1, QuarryHeads.max(chaotic(2), QuarryMath.WYVERN));
        QuarryModules.Active off = QuarryModules.active(List.of(new Fit(Kind.EXTRA_HEAD, 1)), Set.of(Kind.EXTRA_HEAD), QuarryMath.CHAOTIC);
        assertEquals(1, QuarryHeads.max(off, QuarryMath.CHAOTIC)); // switched off: none
    }

    @Test
    void clampAndSave() {
        assertEquals(3, QuarryHeads.use(QuarryHeads.ALL, 3));
        assertEquals(2, QuarryHeads.use(2, 3));
        assertEquals(2, QuarryHeads.use(5, 2)); // over the most: the most
        assertEquals(1, QuarryHeads.use(1, 0));
        assertEquals(2, QuarryHeads.store(2, 3));
        assertEquals(1, QuarryHeads.store(-4, 3)); // below 1: 1
        assertEquals(QuarryHeads.ALL, QuarryHeads.store(3, 3)); // the most: all
        assertEquals(QuarryHeads.ALL, QuarryHeads.store(9, 3));
        assertEquals(QuarryHeads.ALL, QuarryHeads.store(1, 1));
    }

    @Test
    void keptWhenModulesChange() {
        assertEquals(2, QuarryHeads.keep(2, 3)); // an Extra Head added: still 2
        assertEquals(1, QuarryHeads.keep(1, 2));
        assertEquals(QuarryHeads.ALL, QuarryHeads.keep(2, 2)); // one taken out: 2 is now the most
        assertEquals(QuarryHeads.ALL, QuarryHeads.keep(2, 1));
        assertEquals(QuarryHeads.ALL, QuarryHeads.keep(QuarryHeads.ALL, 1));
    }

    @Test
    void limitDropsUnusedExtraHeads() {
        QuarryModules.Active a = chaotic(2, Kind.SPEED);
        assertSame(a, QuarryHeads.limit(a, 3));
        QuarryModules.Active two = QuarryHeads.limit(a, 2);
        assertEquals(2, two.heads());
        assertEquals(1, two.count(Kind.SPEED));
        assertEquals(50 + 10, QuarryModules.percent(C, two)); // one Extra Head paid for, not two
        QuarryModules.Active one = QuarryHeads.limit(a, 1);
        assertEquals(1, one.heads());
        assertFalse(one.has(Kind.EXTRA_HEAD));
        assertTrue(one.has(Kind.SPEED));
        assertEquals(50, QuarryModules.percent(C, one));
        assertEquals(2, a.count(Kind.EXTRA_HEAD)); // the one given is not changed
        QuarryModules.Active creative = QuarryHeads.limit(QuarryModules.active(List.of(), Set.of(), QuarryMath.CREATIVE), 2);
        assertEquals(2, creative.heads());
    }
}
