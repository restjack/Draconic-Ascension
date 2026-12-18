package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MarkersTest {
    @Test
    void setIsSetAndMerge() {
        String m = Markers.set("", -1, -33);
        assertTrue(Markers.isSet(m, -1, -33));
        assertTrue(Markers.isSet(m, 31, 31));      // same bit in the region: -1&31=31, -33&31=31
        assertFalse(Markers.isSet(m, 0, -33));
        assertFalse(Markers.isSet("", -1, -33));
        // KubeJS layout: chunk (1,0) is bit 1 of byte 0 -> "02".
        assertEquals("02" + "0".repeat(254), Markers.set("", 1, 0));
        assertEquals("03" + "0".repeat(254), Markers.or("01" + "0".repeat(254), Markers.set("", 1, 0)));
        assertEquals(Markers.set("", 5, 5), Markers.or("", Markers.set("", 5, 5)));
    }

    @Test
    void nonHexReadsAsAllZeros() {
        String bad = "zz" + "0".repeat(254);
        String zero = "0".repeat(256);
        assertFalse(Markers.isSet(bad, 0, 0));
        assertFalse(Markers.isSet(null, 0, 0));
        assertFalse(Markers.isSet("0".repeat(255) + "g", 31, 31));
        assertEquals("01" + "0".repeat(254), Markers.set(bad, 0, 0), "a damaged map starts again from zero");
        assertEquals(Markers.set("", 3, 4), Markers.or(bad, Markers.set("", 3, 4)));
        assertEquals(Markers.set("", 3, 4), Markers.or(Markers.set("", 3, 4), bad));
        assertEquals(zero, Markers.or(bad, "short"));
        assertEquals(zero, Markers.norm("-1" + "0".repeat(254)), "a sign is not a hex digit");
        String upper = "FF" + "0".repeat(254);
        assertTrue(Markers.isSet(upper, 7, 0), "upper case hex is fine");
    }

    @Test
    void countsDoneChunks() {
        assertEquals(0, Markers.count(""));
        assertEquals(0, Markers.count("zz"));
        String m = Markers.set(Markers.set(Markers.set("", 0, 0), 31, 31), 5, -25);
        assertEquals(3, Markers.count(m));
        assertEquals(3, Markers.count(Markers.set(m, 0, 0)), "setting a chunk twice counts once");
        assertEquals(1024, Markers.count("f".repeat(256)));
    }
}
