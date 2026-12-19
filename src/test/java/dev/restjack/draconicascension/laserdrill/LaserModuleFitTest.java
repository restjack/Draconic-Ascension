package dev.restjack.draconicascension.laserdrill;

import dev.restjack.draconicascension.quarry.QuarryModules;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #529: the fit line of a Laser Drill module, with the crystalQuarry switch on and off. */
class LaserModuleFitTest {
    private static final List<String> QUARRY_KINDS = List.of(LaserModules.FORTUNE, LaserModules.SILK, LaserModules.SHEARS,
            LaserModules.LIQUID_VOID, LaserModules.FILTER, LaserModules.RESTORE);

    @Test
    void restoreSaysQuarryOnlyWhileSwitchOn() {
        assertEquals(List.of(LaserModuleFit.DRILL_OR_QUARRY, "tooltip.draconicascension.laser_restore_quarry"),
                LaserModuleFit.keys(LaserModules.RESTORE, true));
        assertEquals(List.of(LaserModuleFit.DRILL_ONLY), LaserModuleFit.keys(LaserModules.RESTORE, false));
        // #604: the item tooltip adds the drill's own line between them, with the switch off too
        assertEquals(List.of(LaserModuleFit.DRILL_OR_QUARRY, "tooltip.draconicascension.laser_restore_drill",
                "tooltip.draconicascension.laser_restore_quarry"), LaserModuleFit.tooltipKeys(LaserModules.RESTORE, true));
        assertEquals(List.of(LaserModuleFit.DRILL_ONLY, "tooltip.draconicascension.laser_restore_drill"),
                LaserModuleFit.tooltipKeys(LaserModules.RESTORE, false));
        assertEquals(List.of(LaserModuleFit.DRILL_OR_QUARRY), LaserModuleFit.tooltipKeys(LaserModules.FORTUNE, true));
    }

    @Test
    void sameAsQuarryKinds() {
        for (QuarryModules.Kind k : QuarryModules.Kind.values()) {
            if (k.own() || k.retired()) continue;
            assertTrue(QUARRY_KINDS.contains(k.type), k.type);
        }
        for (String kind : QUARRY_KINDS) {
            assertTrue(LaserModuleFit.quarryTakes(kind), kind);
            assertEquals(LaserModuleFit.DRILL_OR_QUARRY, LaserModuleFit.fitKey(kind, true), kind);
            assertEquals(LaserModuleFit.DRILL_ONLY, LaserModuleFit.fitKey(kind, false), kind);
        }
    }

    @Test
    void drillOnlyKindsNeverMentionQuarry() {
        for (String kind : List.of(LaserModules.RANGE, LaserModules.EFFICIENCY, LaserModules.MAGNET, LaserModules.SMELT, LaserModules.XP,
                LaserModules.RIFT_LINK, LaserModules.LIGHT, LaserModules.FREEZE, LaserModules.FILL, LaserModules.PING, LaserModules.TANK_LINK,
                LaserModules.MUFFLER)) { // #530: the quarry has a Sound volume instead of the Muffler
            assertFalse(LaserModuleFit.quarryTakes(kind), kind);
            assertEquals(List.of(LaserModuleFit.DRILL_ONLY), LaserModuleFit.keys(kind, true), kind);
        }
    }

    @Test
    void quarryLinesOnlyWhereItDiffers() {
        for (String kind : List.of(LaserModules.RESTORE, LaserModules.FILTER, LaserModules.LIQUID_VOID))
            assertNotNull(LaserModuleFit.quarryKey(kind), kind);
        for (String kind : List.of(LaserModules.FORTUNE, LaserModules.SILK, LaserModules.SHEARS))
            assertEquals(List.of(LaserModuleFit.DRILL_OR_QUARRY), LaserModuleFit.keys(kind, true), kind);
    }
}
