package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.laserdrill.LaserFilter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #580: the Filter's Trash list, and what Restore keeps from it. */
class QuarryTrashTest {
    @Test
    void trashesTheJunk() {
        for (String id : QuarryTrash.LIST) assertTrue(QuarryTrash.trashes(id, false), id);
        assertFalse(QuarryTrash.trashes("minecraft:raw_iron", false));
        assertFalse(QuarryTrash.trashes("minecraft:diamond", true));
    }

    @Test
    void restoreKeepsDirtAndStone() {
        assertFalse(QuarryTrash.trashes("minecraft:cobblestone", true));
        assertFalse(QuarryTrash.trashes("minecraft:cobbled_deepslate", true));
        assertFalse(QuarryTrash.trashes("minecraft:dirt", true));
        assertTrue(QuarryTrash.trashes("minecraft:gravel", true));
        assertTrue(QuarryTrash.trashes("minecraft:netherrack", true));
        assertEquals(java.util.List.of("minecraft:cobblestone", "minecraft:cobbled_deepslate", "minecraft:dirt"), QuarryTrash.keptForRestore());
        for (String id : QuarryRestoreSettings.DIRT_ITEMS) assertTrue(QuarryTrash.kept(id));
        for (String id : QuarryRestoreSettings.STONE_ITEMS) assertTrue(QuarryTrash.kept(id));
    }

    @Test
    void listFitsADrakeFilter() {
        assertTrue(QuarryTrash.LIST.size() <= LaserFilter.slots(QuarryMath.DRAKE));
    }
}
