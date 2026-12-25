package dev.restjack.draconicascension.laserdrill;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** #608 round 2: the one-time update of old Rift Link ranges ({@link LaserLinkMigration}), on plain maps. */
class LaserLinkMigrationTest {
    private static Map<String, Object> ranges(Object drake, Object wyvern, Object draconic, Object chaotic) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("drake", drake);
        m.put("wyvern", wyvern);
        m.put("draconic", draconic);
        m.put("chaotic", chaotic);
        return m;
    }

    private static Map<String, Object> dims() {
        return ranges("SAME", "SAME", "ANY_WITH_FEE", "ANY");
    }

    @Test
    void oldDefaultsMoveToNoLimit() {
        assertArrayEquals(new int[]{64, 256, 0, -1}, LaserDrillMath.Extras.OLD_LINK_RANGE, "the defaults as they shipped before round 2");
        var r = ranges(64, 256L, 0, -1);
        var d = dims();
        var m = LaserLinkMigration.migrate(0, r, d);
        assertEquals(1, m.version());
        assertEquals(List.of("drake", "wyvern", "chaotic"), m.ranges(), "Draconic's old 0 already means no limit");
        assertEquals(ranges(0, 0, 0, 0), r);
        assertEquals(dims(), d, "the dimensions stay at their new defaults");
        assertTrue(m.changed());
        assertTrue(LaserLinkMigration.logLine(m).contains("drake, wyvern, chaotic"));
    }

    @Test
    void changedValuesStay() {
        // #640: before round 2 any linkRange of 0 or more meant "this dimension only": the number stays and so does that
        var r = ranges(128, 1000, 50, 0);
        var d = dims();
        var m = LaserLinkMigration.migrate(0, r, d);
        assertEquals(ranges(128, 1000, 50, 0), r, "numbers an owner set stay");
        assertEquals(List.of(), m.ranges());
        assertEquals(List.of("draconic", "chaotic"), m.dimensions(), "Drake and Wyvern were already SAME");
        assertEquals(ranges("SAME", "SAME", "SAME", "SAME"), d, "every tier an owner set stays in its own dimension");
        assertTrue(m.changed());
        assertEquals(1, m.version(), "the version is still saved");
        assertTrue(LaserLinkMigration.logLine(m).contains("linkDimensions set for draconic, chaotic"));
        assertFalse(LaserLinkMigration.logLine(m).contains("set to 0"), "no range moved");
    }

    @Test
    void newFileIsLeftAlone() {
        // a file NeoForge just wrote has the version's default 0 and every range at the new default 0
        var d = dims();
        var m = LaserLinkMigration.migrate(0, ranges(0, 0, 0, 0), d);
        assertFalse(m.changed());
        assertEquals(1, m.version());
        assertEquals(dims(), d, "Chaotic keeps ANY");
    }

    @Test
    void draconicDefaultStillOpensDimensions() {
        // the owner's decision: Draconic's old 0 (its default) moves to ANY_WITH_FEE, the new default
        var d = dims();
        var m = LaserLinkMigration.migrate(0, ranges(64, 256, 0, -1), d);
        assertEquals("ANY_WITH_FEE", d.get("draconic"));
        assertFalse(m.dimensions().contains("draconic"));
    }

    @Test
    void vaultSwitchOffKeepsTheDistance() {
        // #641: Drake at its old default 64 with linkVaultAnywhere off meant "a Rift Vault only within 64 blocks"
        var r = ranges(64, 256, 0, -1);
        var d = dims();
        Map<String, Object> vault = new LinkedHashMap<>();
        vault.put("drake", false);
        vault.put("wyvern", true);
        vault.put("chaotic", false);
        var m = LaserLinkMigration.migrate(0, r, d, vault);
        assertEquals(ranges(64, 0, 0, 0), r, "Drake keeps 64; Chaotic's -1 (no limit) is no limit either way");
        assertEquals(List.of("drake"), m.vaultKept());
        assertEquals(List.of("wyvern", "chaotic"), m.ranges());
        assertEquals("SAME", d.get("drake"));
        assertTrue(LaserLinkMigration.logLine(m).contains("linkRange kept for drake"));
    }

    @Test
    void ownerAnyDimensionKeepsItsMeaning() {
        // before round 2, -1 meant "any dimension" (with the fee): an owner's -1 on Drake keeps that
        var r = ranges(-1, 256, -1, -1);
        var d = dims();
        var m = LaserLinkMigration.migrate(0, r, d);
        assertEquals(List.of("drake", "wyvern", "draconic", "chaotic"), m.ranges());
        assertEquals(List.of("drake", "draconic"), m.dimensions());
        assertEquals(ranges(0, 0, 0, 0), r);
        assertEquals(ranges("ANY_WITH_FEE", "SAME", "ANY_WITH_FEE", "ANY"), d, "Chaotic's -1 was its default: no fee now");
        assertTrue(LaserLinkMigration.logLine(m).contains("ANY_WITH_FEE"));
        assertFalse(LaserLinkMigration.logLine(m).contains("from the old default"), "#644: -1 was not the old default on Drake");
        assertTrue(LaserLinkMigration.logLine(m).contains("the old default, or -1"));
    }

    @Test
    void runsOnceAndSkipsOddValues() {
        var r = ranges(64, 256, 0, -1);
        assertFalse(LaserLinkMigration.migrate(1, r, dims()).changed(), "a current file is not touched");
        assertEquals(64, r.get("drake"));
        var odd = ranges(null, "64", 64.5, null);
        assertFalse(LaserLinkMigration.migrate(0, odd, dims()).changed(), "missing, text and fractions are left alone");
        assertEquals(0, LaserLinkMigration.version(null));
        assertEquals(0, LaserLinkMigration.version("1"));
        assertEquals(1, LaserLinkMigration.version(1L));
        assertEquals(1, LaserLinkMigration.version(0), "#673: a stored 0 came from the old Reset");
    }
}
