package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.laserdrill.LaserRestore;
import dev.restjack.draconicascension.ui.SideControl;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #517: the Restore tab's settings, the estimate's sums and the storage sides' keys and resets. */
class QuarryRestoreSettingsTest {
    @Test
    void defaultsAndLegacy() {
        var d = QuarryRestoreSettings.DEFAULT;
        assertEquals(LaserRestore.DIRT_STONE, d.material());
        assertEquals(QuarryRestoreSettings.CHUNK, d.timing());
        assertEquals(QuarryRestoreSettings.MINED_STORAGE, d.source());
        assertTrue(d.allowed("minecraft:dirt") && d.allowed("minecraft:grass_block") && d.allowed("minecraft:stone") && d.allowed("minecraft:cobblestone"));
        for (String off : new String[]{"minecraft:cobbled_deepslate", "minecraft:deepslate", "minecraft:andesite", "minecraft:diorite", "minecraft:granite",
                "minecraft:tuff", "minecraft:sand", "minecraft:red_sand", "minecraft:gravel", "minecraft:terracotta", "minecraft:clay"})
            assertFalse(d.allowed(off), off);
        var old = QuarryRestoreSettings.LEGACY;
        assertEquals(QuarryRestoreSettings.AFTER, old.timing());
        assertTrue(old.allowed("minecraft:andesite") && old.allowed("minecraft:sand"));
    }

    @Test
    void clampsAndSteps() {
        var s = new QuarryRestoreSettings(9, -1, 7, 500, 3);
        assertEquals(LaserRestore.DIRT_STONE, s.material());
        assertEquals(QuarryRestoreSettings.ALL_SWITCHES, s.switches());
        assertEquals(QuarryRestoreSettings.MINED_STORAGE, s.source());
        assertEquals(QuarryRestoreSettings.MAX_RESERVE, s.reserve());
        assertEquals(QuarryRestoreSettings.CHUNK, s.timing());
        var t = QuarryRestoreSettings.DEFAULT.withSwitch(QuarryRestoreSettings.DIRT, false).withSwitch(QuarryRestoreSettings.TUFF, true);
        assertFalse(t.allowed("minecraft:dirt"));
        assertTrue(t.allowed("minecraft:tuff"));
        assertEquals(128, QuarryRestoreSettings.DEFAULT.withReserve(2).keepBack(64));
        assertFalse(QuarryRestoreSettings.DEFAULT.withSource(QuarryRestoreSettings.STORAGE).usesMined());
        assertFalse(QuarryRestoreSettings.DEFAULT.withSource(QuarryRestoreSettings.MINED).usesStorage());
    }

    @Test
    void keepsOnlyFiller() {
        var d = QuarryRestoreSettings.DEFAULT.withSwitch(QuarryRestoreSettings.OTHER, true);
        assertTrue(d.keeps("minecraft:dirt"));
        assertTrue(d.keeps("minecraft:terracotta")); // a surface block the drill's store knows
        assertFalse(d.keeps("minecraft:raw_iron")); // an ore's drop goes to Output
        assertFalse(QuarryRestoreSettings.DEFAULT.keeps("minecraft:sand")); // switched off
    }

    @Test
    void estimateOfAColumn() {
        long[] out = new long[QuarryRestoreSettings.NEEDS];
        QuarryRestoreSettings.column(out, "minecraft:grass_block", 5, 1, 300); // grass at 5: top, three dirt, stone at 1
        assertArrayEquals(new long[]{4, 1, 0, 0, 0}, out);
        long[] sand = new long[QuarryRestoreSettings.NEEDS];
        QuarryRestoreSettings.column(sand, "minecraft:sand", 64, -63, 300); // a desert: sand on top, stone under it
        assertEquals(1, sand[QuarryRestoreSettings.NEED_SAND]);
        assertEquals(127, sand[QuarryRestoreSettings.NEED_STONE]);
        long[] cut = new long[QuarryRestoreSettings.NEEDS];
        QuarryRestoreSettings.column(cut, "minecraft:grass_block", 70, 60, 65); // a box top under the ground: only up to it
        assertArrayEquals(new long[]{0, 6, 0, 0, 0}, cut);
        assertEquals(QuarryRestoreSettings.NEED_STONE, QuarryRestoreSettings.haveGroup("minecraft:cobbled_deepslate"));
        assertEquals(-1, QuarryRestoreSettings.haveGroup("minecraft:diamond"));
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
