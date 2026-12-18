package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.quarry.QuarryModuleGuide.Line;
import dev.restjack.draconicascension.quarry.QuarryModuleGuide.State;
import dev.restjack.draconicascension.quarry.QuarryModules.Fit;
import dev.restjack.draconicascension.quarry.QuarryModules.Kind;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** #530: the All modules guide's rows and the Modules page's OP/t. */
class QuarryModuleGuideTest {
    private static final QuarryModules.Costs C = QuarryModules.Costs.DEFAULT;

    @Test
    void listsOnlyTheKindsInUse() {
        List<Kind> k = QuarryModuleGuide.kinds();
        assertEquals(16, k.size()); // #581: the XP Collector
        for (Kind r : List.of(Kind.OVERCLOCK, Kind.SAFE_EDGES, Kind.MUFFLER)) assertFalse(k.contains(r));
        assertTrue(k.containsAll(List.of(Kind.LIQUID_VOID, Kind.CLEAN_CUT, Kind.MOB_GUARD, Kind.RESTORE)));
    }

    @Test
    void whatMatchesTheTooltips() {
        QuarryModules.Effects e = QuarryModules.Effects.DEFAULT;
        // #529's quarry lines for the Laser Drill kinds that differ in a quarry
        assertEquals("tooltip.draconicascension.laser_restore_quarry", QuarryModuleGuide.what(Kind.RESTORE, e).key());
        assertEquals("tooltip.draconicascension.laser_liquid_void_quarry", QuarryModuleGuide.what(Kind.LIQUID_VOID, e).key());
        assertEquals("screen.draconicascension.quarry.module.fortune.info", QuarryModuleGuide.what(Kind.FORTUNE, e).key());
        // the quarry's own: the item tooltip, with the server's numbers
        Line speed = QuarryModuleGuide.what(Kind.SPEED, e);
        assertEquals("tooltip.draconicascension.quarry_module.speed", speed.key());
        assertEquals(List.of(e.speedPercent()), speed.args());
    }

    @Test
    void everyLineHasItsLangKey() throws IOException {
        String lang = Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"));
        QuarryModules.Effects e = QuarryModules.Effects.DEFAULT;
        for (Kind k : QuarryModuleGuide.kinds()) {
            assertTrue(lang.contains("\"" + QuarryModuleGuide.what(k, e).key() + "\""), k.key);
            assertTrue(lang.contains("\"screen.draconicascension.quarry.module." + k.key + "\""), k.key);
            for (int t = QuarryMath.DRAKE; t <= QuarryMath.CREATIVE; t++) {
                assertTrue(lang.contains("\"" + QuarryModuleGuide.cost(k, C, t).key() + "\""), k.key);
                assertTrue(lang.contains("\"" + QuarryModuleGuide.fits(k, t).key() + "\""), k.key);
            }
        }
        for (State s : State.values()) assertTrue(lang.contains("\"" + s.key() + "\""), s.name());
    }

    @Test
    void costFromTheLiveNumbers() {
        assertEquals(new Line(QuarryModuleGuide.KEY + "cost.fortune", 10, 20, 30), QuarryModuleGuide.cost(Kind.FORTUNE, C, QuarryMath.DRAKE));
        assertEquals(new Line(QuarryModuleGuide.KEY + "cost.each", 50), QuarryModuleGuide.cost(Kind.SPEED, C, QuarryMath.DRAKE));
        assertEquals(new Line(QuarryModuleGuide.KEY + "cost.less", 20), QuarryModuleGuide.cost(Kind.EFFICIENCY, C, QuarryMath.DRAKE));
        assertEquals(new Line(QuarryModuleGuide.KEY + "cost.restore", 10), QuarryModuleGuide.cost(Kind.RESTORE, C, QuarryMath.DRAKE));
        assertEquals(new Line(QuarryModuleGuide.KEY + "cost.none"), QuarryModuleGuide.cost(Kind.LAVA_POWER, C, QuarryMath.DRACONIC));
        assertEquals(new Line(QuarryModuleGuide.KEY + "cost.block", 5), QuarryModuleGuide.cost(Kind.CLEAN_CUT, C, QuarryMath.DRAKE));
        assertEquals(new Line(QuarryModuleGuide.KEY + "cost.free"), QuarryModuleGuide.cost(Kind.SPEED, C, QuarryMath.CREATIVE));
    }

    @Test
    void fitsAtThisTier() {
        assertEquals(new Line(QuarryModuleGuide.KEY + "fits.stack", 1, 4), QuarryModuleGuide.fits(Kind.SPEED, QuarryMath.DRAKE));
        assertEquals(new Line(QuarryModuleGuide.KEY + "fits.stack", 4, 4), QuarryModuleGuide.fits(Kind.SPEED, QuarryMath.CHAOTIC));
        assertEquals(new Line(QuarryModuleGuide.KEY + "fits.tier", "draconic"), QuarryModuleGuide.fits(Kind.EXTRA_HEAD, QuarryMath.WYVERN));
        assertEquals(new Line(QuarryModuleGuide.KEY + "fits.stack", 1, 2), QuarryModuleGuide.fits(Kind.EXTRA_HEAD, QuarryMath.DRACONIC));
        assertEquals(new Line(QuarryModuleGuide.KEY + "fits.one"), QuarryModuleGuide.fits(Kind.FILTER, QuarryMath.DRAKE));
        assertEquals(new Line(QuarryModuleGuide.KEY + "fits.built_in"), QuarryModuleGuide.fits(Kind.FILTER, QuarryMath.CREATIVE));
    }

    @Test
    void rowState() {
        List<Fit> fitted = List.of(new Fit(Kind.SPEED, 1), new Fit(Kind.FILTER, 1));
        assertEquals(State.ON, QuarryModuleGuide.state(Kind.SPEED, QuarryMath.WYVERN, fitted, Set.of()));
        assertEquals(State.OFF, QuarryModuleGuide.state(Kind.FILTER, QuarryMath.WYVERN, fitted, Set.of(Kind.FILTER)));
        assertEquals(State.FITS, QuarryModuleGuide.state(Kind.AUTO_SMELT, QuarryMath.WYVERN, fitted, Set.of()));
        assertEquals(State.NEEDS_TIER, QuarryModuleGuide.state(Kind.EXTRA_HEAD, QuarryMath.WYVERN, fitted, Set.of()));
        // Creative: every kind built in, on or off by its switch
        assertEquals(State.OFF, QuarryModuleGuide.state(Kind.SPEED, QuarryMath.CREATIVE, List.of(), QuarryModules.creativeDefaultOff()));
        assertEquals(State.ON, QuarryModuleGuide.state(Kind.SPEED, QuarryMath.CREATIVE, List.of(), Set.of()));
    }

    @Test
    void opPerTickRowsAddUpToTheTotal() {
        // 4,000 OP a block, 20 blocks a second, one head: 4,000 OP/t base
        long[] bt = QuarryModuleGuide.baseAndTotal(4_000, 35, 20, 1);
        assertEquals(4_000, bt[0]);
        assertEquals(5_400, bt[1]);
        long fortune = QuarryModuleGuide.rowOpt(4_000, 30, 1, 20, 1), shears = QuarryModuleGuide.rowOpt(4_000, 5, 1, 20, 1);
        assertEquals(1_200, fortune);
        assertEquals(200, shears);
        assertEquals(bt[1] - bt[0], fortune + shears);
        assertEquals(-800, QuarryModuleGuide.rowOpt(4_000, -20, 1, 20, 1), "Efficiency takes power off");
        assertEquals(2_400, QuarryModuleGuide.rowOpt(4_000, 30, 1, 20, 2), "two heads");
        assertEquals("+1,280", QuarryModuleGuide.signed(1_280, v -> String.format(java.util.Locale.ROOT, "%,d", v)));
        assertEquals("-640", QuarryModuleGuide.signed(-640, v -> Long.toString(v)));
        assertEquals("0", QuarryModuleGuide.signed(0, v -> Long.toString(v)));
    }
}
