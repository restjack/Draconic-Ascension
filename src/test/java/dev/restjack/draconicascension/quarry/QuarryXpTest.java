package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.quarry.QuarryModules.Kind;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #581: the XP tank's numbers and the XP Collector module kind. */
class QuarryXpTest {
    @Test
    void tanksGrowByTier() {
        assertEquals(QuarryMath.TIERS, QuarryXp.TANK.length);
        for (int t = 1; t < QuarryXp.TANK.length; t++) assertTrue(QuarryXp.TANK[t] > QuarryXp.TANK[t - 1]);
        assertTrue(QuarryXp.enabled(), "on by default (#599) until a server config says off");
        assertEquals(QuarryXp.TANK[QuarryMath.CHAOTIC], QuarryXp.tank(QuarryMath.CHAOTIC));
    }

    @Test
    void fitsAndLiquid() {
        assertEquals(5, QuarryXp.fits(0, 5, 10));
        assertEquals(3, QuarryXp.fits(7, 5, 10));
        assertEquals(0, QuarryXp.fits(10, 5, 10));
        assertEquals(0, QuarryXp.fits(12, 5, 10));
        assertEquals(2, QuarryXp.pointsFor(59));
        assertEquals(0, QuarryXp.pointsFor(19));
    }

    @Test
    void moduleKind() {
        Kind k = Kind.ofKey("xp_collector");
        assertSame(Kind.XP_COLLECTOR, k);
        assertTrue(k.own());
        assertFalse(k.retired());
        assertEquals("quarry_xp_collector", k.type);
        for (int t = QuarryMath.DRAKE; t <= QuarryMath.CHAOTIC; t++) assertEquals(1, k.stackLimit(t));
        assertEquals(QuarryXp.COST_PERCENT, QuarryModules.percent(QuarryModules.Costs.DEFAULT, k, 1));
    }

    /** #599: an XP Collector taken out of the active modules (XP off on the server) adds no cost; the others stay. */
    @Test
    void offModuleCostsNothing() {
        var fits = java.util.List.of(new QuarryModules.Fit(Kind.XP_COLLECTOR, 1), new QuarryModules.Fit(Kind.CLEAN_CUT, 1));
        QuarryModules.Active on = QuarryModules.active(fits, java.util.Set.of(), QuarryMath.DRAKE);
        assertEquals(QuarryXp.COST_PERCENT + QuarryModules.Costs.DEFAULT.cleanCut(), QuarryModules.percent(QuarryModules.Costs.DEFAULT, on));
        QuarryModules.Active off = QuarryModules.without(on, Kind.XP_COLLECTOR);
        assertFalse(off.has(Kind.XP_COLLECTOR));
        assertEquals(0, off.count(Kind.XP_COLLECTOR));
        assertTrue(off.has(Kind.CLEAN_CUT));
        assertEquals(QuarryModules.Costs.DEFAULT.cleanCut(), QuarryModules.percent(QuarryModules.Costs.DEFAULT, off));
        assertSame(off, QuarryModules.without(off, Kind.XP_COLLECTOR));
    }
}
