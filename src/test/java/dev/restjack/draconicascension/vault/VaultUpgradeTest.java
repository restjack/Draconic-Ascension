package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

/** Run 2g: moving a channel's items up a tier merges them, all or nothing. */
class VaultUpgradeTest {
    @Test
    void movesIntoAnEmptyHigherChannel() {
        VaultModel<String> low = VaultModelTest.model(60, 4), high = VaultModelTest.model(90, 4);
        low.insert("stone", 1000, false);
        low.insert("sword", 3, false);
        assertNull(VaultUpgrade.refusal(high, low));
        assertTrue(VaultUpgrade.move(high, low));
        assertEquals(Map.of("stone", 1000L, "sword", 3L), high.totals());
        assertEquals(0, low.totalItems(), "the items are only ever in one channel");
    }

    @Test
    void mergesWithWhatTheHigherChannelHas() {
        VaultModel<String> low = VaultModelTest.model(4, 1), high = VaultModelTest.model(4, 1);
        low.insert("stone", 100, false);
        high.insert("stone", 20, false);
        high.insert("dirt", 64, false);
        assertTrue(VaultUpgrade.move(high, low));
        assertEquals(120, high.totals().get("stone"));
        assertEquals(64, high.totals().get("dirt"));
    }

    @Test
    void refusedWhenItDoesNotFit() {
        VaultModel<String> low = VaultModelTest.model(4, 1), high = VaultModelTest.model(4, 1);
        low.insert("stone", 200, false);
        high.insert("dirt", 128, false);
        assertEquals("full", VaultUpgrade.refusal(high, low));
        assertFalse(VaultUpgrade.move(high, low));
        assertEquals(Map.of("dirt", 128L), high.totals(), "nothing moved");
        assertEquals(200, low.totalItems());
    }

    @Test
    void anUnreadableItemStaysAndRefuses() {
        VaultModel<String> low = VaultModelTest.model(4, 1), high = VaultModelTest.model(8, 1);
        low.insert("stone", 10, false);
        low.lock(3, 5, 100);
        assertEquals("unreadable", VaultUpgrade.refusal(high, low));
        assertFalse(VaultUpgrade.move(high, low));
        assertEquals(0, high.totalItems());
    }

    @Test
    void aStrongerCardInTheHigherChannelTakesBigSlots() {
        VaultModel<String> low = VaultModelTest.model(2, 16), high = VaultModelTest.model(2, 64);
        low.insert(0, "stone", 1024, false);
        assertTrue(VaultUpgrade.move(high, low));
        assertEquals(1, high.usedSlots());
    }
}
