package dev.restjack.draconicascension.quarry;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** #572: the one-time speed update of an old server file ({@link QuarrySpeedMigration}) and the shared head speed. */
class QuarrySpeedMigrationTest {
    @Test
    void oldDefaultsMoveOnce() {
        Map<String, Object> m = new HashMap<>(Map.of("drake", 2.0, "wyvern", 4.0, "draconic", 16.0, "chaotic", 64.0, "creative", 128.0));
        var r = QuarrySpeedMigration.migrate(0, m);
        assertEquals(1, r.version());
        assertEquals(List.of("drake", "wyvern", "draconic", "chaotic", "creative"), r.changed());
        assertEquals(1.0, m.get("drake"));
        assertEquals(2.0, m.get("wyvern"));
        assertEquals(6.0, m.get("draconic"));
        assertEquals(16.0, m.get("chaotic"));
        assertEquals(48.0, m.get("creative"));
        var again = QuarrySpeedMigration.migrate(r.version(), m);
        assertTrue(again.changed().isEmpty(), "a current file is not touched");
    }

    @Test
    void changedValuesStay() {
        Map<String, Object> m = new HashMap<>();
        m.put("drake", 3.5); // the admin's own
        m.put("wyvern", 4); // an int in the file still counts
        m.put("draconic", 16.0);
        var r = QuarrySpeedMigration.migrate(0, m);
        assertEquals(List.of("wyvern", "draconic"), r.changed());
        assertEquals(3.5, m.get("drake"));
        assertNull(m.get("chaotic"), "a missing value stays missing");
    }

    @Test
    void newDefaultsAreTheTuningDefaults() {
        assertArrayEquals(QuarrySpeedMigration.NEW, QuarryMath.Tuning.DEFAULT.speed());
        assertEquals(0, QuarrySpeedMigration.version(null));
        assertEquals(1, QuarrySpeedMigration.version(1));
        assertEquals(1, QuarrySpeedMigration.version(0), "#673: a stored 0 came from the old Reset");
    }

    @Test
    void extraHeadsAddHalfEach() {
        assertEquals(1.0, QuarryMath.headsFactor(1, 50), 1e-9);
        assertEquals(1.5, QuarryMath.headsFactor(2, 50), 1e-9);
        assertEquals(2.0, QuarryMath.headsFactor(3, 50), 1e-9);
        assertEquals(3.0, QuarryMath.headsFactor(3, 100), 1e-9, "100: each head as fast as one alone");
        assertEquals(16.0 * 2 / 3, QuarryMath.perHead(16, 3, 50), 1e-9, "three heads share 2x");
        assertEquals(16.0, QuarryMath.perHead(16, 1, 50), 1e-9);
        // the owner's maxed numbers: four Speed modules on Chaotic (+50% each, 3x) and three heads: 96 blocks a second
        assertEquals(96.0, 16 * 3 * QuarryMath.headsFactor(3, 50), 1e-9);
    }
}
