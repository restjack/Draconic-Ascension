package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Run 2g: index version 1 to 2 (each tier its own channel) and the free stack card check. */
class VaultMigrationTest {
    static final UUID A = UUID.fromString("11111111-2222-3333-4444-555555555555");

    @Test
    void versionOneKeysTakeTheirSavedTier() {
        assertEquals(new VaultKey(VaultKey.Scope.PERSONAL, A, 14, 14, 11, VaultLogic.CHAOTIC),
                VaultMigration.key("personal/" + A + "/14.14.11", VaultLogic.CHAOTIC), "the highest tier it had");
        assertEquals(VaultLogic.DRAKE, VaultMigration.key("public/0.0.0", VaultLogic.DRAKE).tier());
        assertEquals(VaultLogic.CHAOTIC, VaultMigration.key("public/0.0.0", 9).tier(), "an out of range tier is clamped");
        assertNull(VaultMigration.key("nonsense", 1), "unreadable: kept as an orphan by the caller");
    }

    @Test
    void versionTwoKeysKeepTheirTier() {
        assertEquals(VaultLogic.WYVERN, VaultMigration.key("public/1.2.3/wyvern", VaultLogic.CHAOTIC).tier());
    }

    @Test
    void distinctOldKeysStayDistinct() {
        // one version 1 channel per scope and colours: whatever tiers they get, no two can meet
        VaultKey a = VaultMigration.key("personal/" + A + "/1.2.3", VaultLogic.WYVERN);
        VaultKey b = VaultMigration.key("personal/" + A + "/1.2.4", VaultLogic.WYVERN);
        VaultKey c = VaultMigration.key("public/1.2.3", VaultLogic.WYVERN);
        assertNotEquals(a, b);
        assertNotEquals(a, c);
    }

    @Test
    void freeCardCheckOnlyForOldChannels() {
        assertTrue(VaultMigration.freeCardCheck(1, false));
        assertFalse(VaultMigration.freeCardCheck(2, false));
        assertTrue(VaultMigration.freeCardCheck(2, true), "a check not done yet stays pending");
        assertEquals(2, VaultMigration.INDEX_VERSION);
    }
}
