package dev.restjack.draconicascension.laserdrill;

import dev.restjack.draconicascension.laserdrill.LaserDrillMath.LiquidStep;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #417: the Laser Liquid Void module's rules: who gets a lava or water block, in order (a linked Rift Tank, then Freeze,
 * then Liquid Void, inside the dig area only; {@link LaserDrillMath#liquidSteps}), what counts as a liquid
 * ({@link LaserDrillMath#voidable}), its power and where it sits (switchable, guide row in Extras).
 */
class LaserLiquidVoidTest {
    @Test
    void freezeOnlySolidifiesSources() {
        // #681: a source freezes; flowing water or lava is cleared without leaving a block; other fluids are left alone
        assertEquals(LaserDrillMath.FreezeAction.SOLID, LaserDrillMath.freezeAction(true, true, true, false));
        assertEquals(LaserDrillMath.FreezeAction.SOLID, LaserDrillMath.freezeAction(true, true, false, true));
        assertEquals(LaserDrillMath.FreezeAction.CLEAR, LaserDrillMath.freezeAction(true, false, true, false));
        assertEquals(LaserDrillMath.FreezeAction.CLEAR, LaserDrillMath.freezeAction(true, false, false, true));
        assertEquals(LaserDrillMath.FreezeAction.NONE, LaserDrillMath.freezeAction(true, true, false, false), "a modded fluid");
        assertEquals(LaserDrillMath.FreezeAction.NONE, LaserDrillMath.freezeAction(false, true, true, false), "a waterlogged block");
    }

    @Test
    void tankThenFreezeThenVoid() {
        assertEquals(List.of(LiquidStep.TANK, LiquidStep.FREEZE, LiquidStep.VOID), LaserDrillMath.liquidSteps(true, true, true, true),
                "all three: the tank first, Freeze wins over Void");
        assertEquals(List.of(LiquidStep.TANK, LiquidStep.VOID), LaserDrillMath.liquidSteps(true, false, true, true),
                "tank and Void: Void clears what the tank refuses or can't hold");
        assertEquals(List.of(LiquidStep.FREEZE, LiquidStep.VOID), LaserDrillMath.liquidSteps(false, true, true, true),
                "Freeze and Void: Freeze first");
        assertEquals(List.of(LiquidStep.VOID), LaserDrillMath.liquidSteps(false, false, true, true), "Void alone");
        assertEquals(List.of(LiquidStep.TANK, LiquidStep.FREEZE), LaserDrillMath.liquidSteps(true, true, false, true), "no Void: as before #417");
        assertEquals(List.of(), LaserDrillMath.liquidSteps(false, false, false, true), "nothing on");
    }

    @Test
    void voidOnlyInsideTheDigArea() {
        assertEquals(List.of(), LaserDrillMath.liquidSteps(false, false, true, false), "beside the area: Void leaves it");
        assertEquals(List.of(LiquidStep.TANK, LiquidStep.FREEZE), LaserDrillMath.liquidSteps(true, true, true, false),
                "beside the area: the tank and Freeze still take it");
    }

    @Test
    void whatCountsAsALiquid() {
        assertTrue(LaserDrillMath.voidable(true, true, false), "water, source or flowing");
        assertTrue(LaserDrillMath.voidable(true, false, true), "lava, source or flowing");
        assertFalse(LaserDrillMath.voidable(true, false, false), "another fluid (a modded oil): left alone");
        assertFalse(LaserDrillMath.voidable(false, true, false), "a waterlogged block (not a fluid block): left alone");
        assertFalse(LaserDrillMath.voidable(false, false, false), "a plain block");
    }

    @Test
    void powerAndPlace() {
        LaserDrillMath.ModuleCosts c = LaserDrillMath.ModuleCosts.DEFAULT;
        assertEquals(5, c.liquidVoid(), "+5% of a block per block cleared, as Fill Holes");
        assertEquals(0, LaserDrillMath.workPercent(c, 0, 0, 0, 0, 0));
        assertEquals(15, LaserDrillMath.workPercent(c, 0, 0, 0, 0, 3), "three blocks cleared");
        assertEquals(0, LaserDrillMath.extraPercent(c, LaserDrillMath.Load.NONE), "nothing on every block: it pays only for what it clears");
        assertEquals("laser_liquid_void", LaserModules.LIQUID_VOID);
        assertTrue(LaserDrillMath.switchable(LaserModules.LIQUID_VOID), "on the wheel's Modules page");
        assertEquals(LaserDrillMath.SWITCHABLE.indexOf(LaserModules.MUFFLER) + 1, LaserDrillMath.pageOrder(LaserModules.LIQUID_VOID),
                "right after the Muffler");
        assertEquals(LaserModuleGuide.GROUPS.size() - 1, LaserModuleGuide.group(LaserModules.LIQUID_VOID), "in Extras");
        assertTrue(LaserModuleGuide.known().contains(LaserModules.LIQUID_VOID));
        var changed = new LaserDrillMath.ModuleCosts(new int[4], new int[4], 0, 0, 0, 0, new int[4], 0, 0, 0, 0, 0, 0, 0, 7);
        assertEquals(new LaserModuleGuide.Line(LaserModuleGuide.KEY + "cost.liquid_void", List.of(7)),
                LaserModuleGuide.cost(LaserModules.LIQUID_VOID, changed, LaserDrillMath.Extras.DEFAULT, 0, List.of(0)), "its own live number");
        assertEquals("tooltip.draconicascension.laser_liquid_void", LaserModuleGuide.tooltipKey(LaserModules.LIQUID_VOID));
    }
}
