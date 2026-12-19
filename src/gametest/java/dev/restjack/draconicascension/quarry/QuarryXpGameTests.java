package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #581: the XP Collector and the controller's XP tank ({@link QuarryXp}). With the module and XP on, mined diamond ores'
 * XP (3 to 7 each) is kept; a small tank fills and the rest is lost; without the module, or with XP off on the server,
 * none is kept; the tank goes onto the dropped controller's data. XP on and the tank size are set on the test's own
 * quarry, never in the shared config.
 */
public final class QuarryXpGameTests {
    private QuarryXpGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_xp_collects", box, 200, QuarryXpGameTests::collects),
                new DAGameTests.Test("quarry_xp_tank_full", box, 200, QuarryXpGameTests::tankFull),
                new DAGameTests.Test("quarry_xp_needs_module_and_switch", box, 200, QuarryXpGameTests::needsModuleAndSwitch),
                new DAGameTests.Test("quarry_xp_on_by_default", box, 200, QuarryXpGameTests::onByDefault),
                new DAGameTests.Test("quarry_xp_off_costs_nothing", box, 200, QuarryXpGameTests::offCostsNothing));
    }

    private static BlockPos ores(GameTestHelper h, Site s) {
        for (int i = 0; i < 4; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIAMOND_ORE);
        return s.controller().offset(0, 0, 2);
    }

    /** Four diamond ores: 12 to 28 points kept, saved with the controller's data. */
    static void collects(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = QuarryModuleGameTests.ready(h, s, QuarryMath.DRAKE, ores(h, s));
        t.testXpOn = true;
        QuarryModuleGameTests.put(h, t, "quarry_module_xp_collector");
        QuarryModuleGameTests.runToEnd(h, t, () -> {
            h.assertTrue(t.xp() >= 12 && t.xp() <= 28, "XP kept: " + t.xp());
            h.assertValueEqual(t.testXpLost, 0, "none lost");
            h.assertValueEqual(t.data(true).getIntOr("xp", 0), t.xp(), "on the dropped controller");
        });
    }

    /** A 5-point tank: it fills, the rest is lost; more added later is lost too. */
    static void tankFull(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = QuarryModuleGameTests.ready(h, s, QuarryMath.DRAKE, ores(h, s));
        t.testXpOn = true;
        t.testXpTank = 5;
        QuarryModuleGameTests.put(h, t, "quarry_module_xp_collector");
        QuarryModuleGameTests.runToEnd(h, t, () -> {
            h.assertValueEqual(t.xp(), 5, "the tank is full");
            h.assertTrue(t.testXpLost >= 7, "the rest lost: " + t.testXpLost);
            t.addXp((ServerLevel) t.getLevel(), 3);
            h.assertValueEqual(t.xp(), 5, "still full");
        });
    }

    /** #599: the switch is on by default: no per-quarry override, the module keeps the ores' XP. */
    static void onByDefault(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = QuarryModuleGameTests.ready(h, s, QuarryMath.DRAKE, ores(h, s));
        h.assertTrue(QuarryXpConfig.enabledDefault(), "the config's default is on");
        h.assertTrue(t.testXpOn == null && t.xpOn(), "XP on with the server's own config");
        QuarryModuleGameTests.put(h, t, "quarry_module_xp_collector");
        QuarryModuleGameTests.runToEnd(h, t, () -> h.assertTrue(t.xp() >= 12 && t.xp() <= 28, "XP kept: " + t.xp()));
    }

    /**
     * #599: with XP off (this quarry only) the XP Collector, still switched on, is not active and adds no cost to a block,
     * so the Modules page shows no OP/t for it; with XP on it adds its 5%.
     */
    static void offCostsNothing(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = QuarryModuleGameTests.ready(h, s, QuarryMath.DRAKE, ores(h, s));
        t.testCosts = QuarryModules.Costs.DEFAULT;
        t.testXpOn = false;
        QuarryModuleGameTests.put(h, t, "quarry_module_xp_collector");
        h.assertTrue(t.switchedModules().has(QuarryModules.Kind.XP_COLLECTOR), "still switched on");
        h.assertTrue(!t.activeModules().has(QuarryModules.Kind.XP_COLLECTOR), "XP off: not active");
        h.assertValueEqual(t.modulePercent(), 0, "XP off: no cost");
        t.testXpOn = true;
        h.assertTrue(t.activeModules().has(QuarryModules.Kind.XP_COLLECTOR), "XP on: active");
        h.assertValueEqual(t.modulePercent(), QuarryXp.COST_PERCENT, "XP on: its 5%");
        t.testXpOn = false;
        QuarryModuleGameTests.runToEnd(h, t, () -> {
            h.assertValueEqual(t.modulePercent(), 0, "still no cost");
            h.assertValueEqual(t.xp(), 0, "no XP kept");
        });
    }

    /** XP on but no module: nothing; the module in but XP off on the server: nothing, and no tank. */
    static void needsModuleAndSwitch(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = QuarryModuleGameTests.ready(h, s, QuarryMath.WYVERN, ores(h, s));
        t.testXpOn = true;
        h.assertValueEqual(t.xpTank(), QuarryXp.TANK[QuarryMath.WYVERN], "Wyvern's tank");
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> QuarryGameTests.ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.xp(), 0, "no module: no XP");
                    t.testXpOn = false;
                    h.assertValueEqual(t.xpTank(), 0, "XP off: no tank");
                    QuarryModuleGameTests.put(h, t, "quarry_module_xp_collector");
                    t.addXp((ServerLevel) t.getLevel(), 10);
                    h.assertValueEqual(t.xp(), 0, "XP off: nothing kept");
                })
                .thenSucceed();
    }
}
