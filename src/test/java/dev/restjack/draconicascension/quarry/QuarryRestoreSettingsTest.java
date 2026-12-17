package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.ui.SideControl;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #517, #527 redesign: the Restore tab's settings and old-save mapping, the estimate's sums and the storage sides' keys and resets. */
class QuarryRestoreSettingsTest {
    @Test
    void defaultsAndLegacy() {
        var d = QuarryRestoreSettings.DEFAULT;
        assertEquals(QuarryRestoreSettings.PUT_OFF, d.putBack(), "Off by default");
        assertFalse(d.asItDigs());
        assertEquals(QuarryRestoreSettings.FILL_LIKE_BEFORE, d.fillWith());
        assertFalse(d.solid());
        // #527 redesign: any old save maps to As it digs with the module fitted, else Off; old Picked (1) to Dirt and stone
        assertEquals(new QuarryRestoreSettings(QuarryRestoreSettings.PUT_AS_DIGS, QuarryRestoreSettings.FILL_LIKE_BEFORE), QuarryRestoreSettings.legacy(0, true));
        assertEquals(new QuarryRestoreSettings(QuarryRestoreSettings.PUT_OFF, QuarryRestoreSettings.FILL_LIKE_BEFORE), QuarryRestoreSettings.legacy(0, false));
        assertEquals(new QuarryRestoreSettings(QuarryRestoreSettings.PUT_AS_DIGS, QuarryRestoreSettings.FILL_DIRT_STONE), QuarryRestoreSettings.legacy(1, true));
        assertTrue(QuarryRestoreSettings.legacy(1, false).solid());
        assertFalse(QuarryRestoreSettings.legacy(7, true).solid(), "an unknown old fill: Like before");
    }

    @Test
    void clampsAndSteps() {
        var s = new QuarryRestoreSettings(9, -1);
        assertEquals(QuarryRestoreSettings.PUT_OFF, s.putBack());
        assertEquals(QuarryRestoreSettings.FILL_LIKE_BEFORE, s.fillWith());
        var t = QuarryRestoreSettings.DEFAULT.withPutBack(QuarryRestoreSettings.PUT_AS_DIGS).withFillWith(QuarryRestoreSettings.FILL_DIRT_STONE);
        assertTrue(t.asItDigs() && t.solid());
        assertTrue(t.withFillWith(0).asItDigs(), "each step keeps the other");
        assertEquals(QuarryRestoreSettings.PUTS, QuarryRestoreSettings.PUT_KEYS.length);
        assertEquals(QuarryRestoreSettings.FILLS, QuarryRestoreSettings.FILL_KEYS.length);
    }

    @Test
    void estimateOfAColumn() {
        long[] out = new long[QuarryRestoreSettings.NEEDS];
        QuarryRestoreSettings.column(out, "minecraft:grass_block", 5, 1, 300); // grass at 5: top, three dirt, stone at 1
        assertArrayEquals(new long[]{4, 1}, out);
        long[] sand = new long[QuarryRestoreSettings.NEEDS];
        QuarryRestoreSettings.column(sand, "minecraft:sand", 64, -63, 300); // a desert: sand on top (dirt when no sand), stone under it
        assertArrayEquals(new long[]{1, 127}, sand);
        long[] peak = new long[QuarryRestoreSettings.NEEDS];
        QuarryRestoreSettings.column(peak, "minecraft:stone", 10, 8, 300); // bare stone: stone at the top too
        assertArrayEquals(new long[]{0, 3}, peak);
        long[] cut = new long[QuarryRestoreSettings.NEEDS];
        QuarryRestoreSettings.column(cut, "minecraft:grass_block", 70, 60, 65); // a box top under the ground: only up to it
        assertArrayEquals(new long[]{0, 6}, cut);
    }

    @Test
    void haveGroups() {
        for (String id : new String[]{"minecraft:stone", "minecraft:cobblestone", "minecraft:deepslate", "minecraft:cobbled_deepslate"})
            assertEquals(QuarryRestoreSettings.NEED_STONE, QuarryRestoreSettings.haveGroup(id), id);
        assertEquals(QuarryRestoreSettings.NEED_DIRT, QuarryRestoreSettings.haveGroup("minecraft:dirt"));
        assertEquals(QuarryRestoreSettings.NEED_DIRT, QuarryRestoreSettings.haveGroup("minecraft:grass_block"));
        assertEquals(-1, QuarryRestoreSettings.haveGroup("minecraft:diamond"));
        assertEquals(-1, QuarryRestoreSettings.haveGroup("minecraft:andesite"), "only dirt and stone (and cobble) are fed");
    }

    @Test
    void sidesKeysDefaultsAndResets() {
        int k = QuarrySides.key(-2, 1, 3);
        assertEquals(-2, QuarrySides.dx(k));
        assertEquals(1, QuarrySides.dy(k));
        assertEquals(3, QuarrySides.dz(k));
        QuarrySides s = new QuarrySides();
        assertEquals(SideControl.Mode.OUT, s.mode(k, "minecraft:chest", false));
        assertEquals(SideControl.Mode.BOTH, s.mode(k, "draconicascension:drake_rift_vault", true));
        assertTrue(s.put(k, "minecraft:chest", false, SideControl.Mode.IN));
        assertEquals(SideControl.Mode.IN, s.mode(k, "minecraft:chest", false));
        assertEquals(SideControl.Mode.OUT, s.mode(k, "minecraft:barrel", false), "another block there: its default");
        assertTrue(s.check(Map.of(k, "minecraft:barrel")::get));
        assertTrue(s.isEmpty(), "a changed neighbour is forgotten");
        s.put(k, "minecraft:chest", false, SideControl.Mode.IN);
        assertTrue(s.put(k, "minecraft:chest", false, SideControl.Mode.OUT));
        assertTrue(s.isEmpty(), "a default is not kept");
        s.put(k, "minecraft:chest", false, SideControl.Mode.OFF);
        assertEquals(SideControl.Mode.OFF, s.mode(k, "minecraft:chest", false));
    }
}
