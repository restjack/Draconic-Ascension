package dev.restjack.draconicascension;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #93, #122: one switch per family of server-log lines; Celestial on by default, Rift channels off. */
class AuditLogTest {
    @AfterEach
    void reset() {
        AuditLog.reset();
    }

    @Test
    void defaults() {
        AuditLog.reset();
        assertFalse(AuditLog.on(AuditLog.Area.RIFT_CHANNELS), "Rift channel lines are off by default (owner, #93)");
        assertTrue(AuditLog.on(AuditLog.Area.CELESTIAL), "Celestial lines are on by default (owner, #122)");
    }

    @Test
    void switchesAreSeparate() {
        AuditLog.set(AuditLog.Area.RIFT_CHANNELS, true);
        AuditLog.set(AuditLog.Area.CELESTIAL, false);
        assertTrue(AuditLog.on(AuditLog.Area.RIFT_CHANNELS));
        assertFalse(AuditLog.on(AuditLog.Area.CELESTIAL));
    }

    @Test
    void riftLineReadsPlainly() {
        assertEquals("Rift channel 'Base' (1a2b3c4d): Alex joined a crystal at minecraft:overworld 1, 64, 2",
                AuditLog.riftText("Base", "1a2b3c4d-0000-0000-0000-000000000000", "Alex", "joined a crystal at minecraft:overworld 1, 64, 2"));
        assertEquals("Rift channel 'X' (ab): - left", AuditLog.riftText("X", "ab", "-", "left"));
    }

    @Test
    void configKeysAreUnique() {
        assertEquals(AuditLog.Area.values().length,
                java.util.Arrays.stream(AuditLog.Area.values()).map(a -> a.key).distinct().count());
    }
}
