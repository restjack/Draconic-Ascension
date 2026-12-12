package dev.restjack.draconicascension.laserdrill;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #419: the Laser Muffler's volume math ({@link LaserDrillMath#muffled}): the holder's own level (Volume slice or hum,
 * #403) times the Muffler's percent, only while it is fitted and on; and where it sits (switchable, guide row, no power).
 */
class LaserMufflerTest {
    @Test
    void withoutTheMufflerTheLevelIsUnchanged() {
        for (int level = 0; level <= 100; level += 10) assertEquals(level, LaserDrillMath.muffled(level, false, 20));
        assertEquals(100, LaserDrillMath.muffled(250, false, 20), "clamped");
        assertEquals(0, LaserDrillMath.muffled(-5, false, 20), "clamped");
    }

    @Test
    void theTwoPercentsMultiply() {
        int p = LaserDrillMath.MUFFLER_PERCENT;
        assertEquals(20, p, "default 20%");
        assertEquals(20, LaserDrillMath.muffled(100, true, p), "full volume: the Muffler's 20%");
        assertEquals(12, LaserDrillMath.muffled(60, true, p), "Volume 60% x 20% = 12%");
        assertEquals(10, LaserDrillMath.muffled(50, true, p), "Volume 50% x 20% = 10%");
        assertEquals(2, LaserDrillMath.muffled(10, true, p), "the lowest step: 2%");
        assertEquals(50, LaserDrillMath.muffled(50, true, 100), "a 100% Muffler changes nothing");
        assertEquals(25, LaserDrillMath.muffled(50, true, 50));
        assertEquals(1, LaserDrillMath.muffled(10, true, 5), "rounded, never down to silent");
    }

    @Test
    void silentStaysSilent() {
        assertEquals(0, LaserDrillMath.muffled(0, true, 20), "muted or Volume 0: still silent");
        assertEquals(0, LaserDrillMath.muffled(80, true, 0), "a 0% Muffler is silent");
        LaserDrillMath.Settings muted = LaserDrillMath.Settings.DEFAULT.with(LaserDrillMath.K_MUTE, 1);
        assertEquals(0, LaserDrillMath.muffled(muted.breakLevel(), true, 20));
        assertEquals(0, LaserDrillMath.muffled(muted.humLevel(), true, 20));
    }

    @Test
    void theHumAsHeard() {
        LaserDrillMath.Settings s = LaserDrillMath.Settings.DEFAULT.with(LaserDrillMath.K_HUM, 50);
        float heard = LaserDrillLook.humVolume(LaserDrillMath.muffled(s.humLevel(), true, 20));
        assertEquals(0.4F * 0.10F, heard, 1e-6F, "hum 50% with a 20% Muffler: a tenth of the loudest hum");
    }

    @Test
    void switchableWithAGuideRowAndNoPower() {
        assertTrue(LaserDrillMath.switchable(LaserModules.MUFFLER));
        assertEquals("laser_muffler", LaserModules.MUFFLER);
        assertEquals(LaserModuleGuide.GROUPS.size() - 1, LaserModuleGuide.group(LaserModules.MUFFLER), "in Extras");
        assertTrue(LaserModuleGuide.known().contains(LaserModules.MUFFLER));
        assertEquals(LaserModuleGuide.KEY + "cost.none", LaserModuleGuide.cost(LaserModules.MUFFLER, LaserDrillMath.ModuleCosts.DEFAULT,
                LaserDrillMath.Extras.DEFAULT, 0, List.of()).key());
        assertEquals("tooltip.draconicascension.laser_muffler", LaserModuleGuide.tooltipKey(LaserModules.MUFFLER));
    }
}
