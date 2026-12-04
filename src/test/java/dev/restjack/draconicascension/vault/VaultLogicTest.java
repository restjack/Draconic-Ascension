package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import dev.restjack.draconicascension.vault.VaultKey.Scope;
import dev.restjack.draconicascension.vault.VaultLogic.Change;
import org.junit.jupiter.api.Test;

class VaultLogicTest {
    @Test
    void tierTables() {
        assertArrayEquals(new int[]{60, 90, 135, 180}, VaultLogic.DEFAULT_SLOTS);
        assertArrayEquals(new int[]{1, 2, 4, 8}, VaultLogic.DEFAULT_MULTIPLIER);
        for (int s : VaultLogic.DEFAULT_SLOTS) assertEquals(0, s % VaultLogic.COLUMNS, "whole rows");
        assertEquals(4, VaultLogic.rows(60));
        assertEquals(12, VaultLogic.rows(180));
        assertEquals(0, VaultLogic.maxScroll(90, 6), "Wyvern needs no scroll");
        assertEquals(6, VaultLogic.maxScroll(180, 6));
        assertEquals(VaultLogic.CHAOTIC, VaultLogic.joinedTier(VaultLogic.CHAOTIC, VaultLogic.DRAKE), "a lower vault never lowers a channel");
        assertEquals(VaultLogic.DRACONIC, VaultLogic.joinedTier(VaultLogic.WYVERN, VaultLogic.DRACONIC));
        assertEquals(1 << 20, VaultLogic.DEFAULT_CHANNEL_BYTES);
        assertEquals(64 * 1024, VaultLogic.DEFAULT_ITEM_BYTES);
    }

    @Test
    void sideTable() {
        // mode x export x whitelist
        for (int mode = 0; mode < VaultLogic.MODES; mode++)
            for (boolean wl : new boolean[]{true, false}) {
                boolean in = mode == VaultLogic.INSERT || mode == VaultLogic.BOTH;
                assertEquals(in && wl, VaultLogic.mayInsert(mode, wl), "insert " + mode + " " + wl);
                boolean out = mode == VaultLogic.EXTRACT || mode == VaultLogic.BOTH;
                assertEquals(out && wl, VaultLogic.mayExtract(mode, wl), "extract " + mode + " export " + wl);
            }
        assertTrue(VaultLogic.whitelistAllows(true, false), "empty list lets all in");
        assertTrue(VaultLogic.whitelistAllows(false, true));
        assertFalse(VaultLogic.whitelistAllows(false, false));
        assertEquals(VaultLogic.DEFAULT_MODE, VaultLogic.mode(99));
        assertEquals(VaultLogic.OFF, VaultLogic.nextMode(VaultLogic.BOTH, false));
        assertEquals(VaultLogic.BOTH, VaultLogic.nextMode(VaultLogic.OFF, true));
    }

    @Test
    void accessMatrix() {
        // scope x (key owner, team member, left the team, stranger) x op
        assertTrue(VaultLogic.mayUse(Scope.PUBLIC, false, false, false));
        assertTrue(VaultLogic.mayUse(Scope.TEAM, false, true, false), "member");
        assertFalse(VaultLogic.mayUse(Scope.TEAM, false, false, false), "left the team / stranger");
        assertTrue(VaultLogic.mayUse(Scope.TEAM, false, false, true), "op");
        assertTrue(VaultLogic.mayUse(Scope.PERSONAL, true, false, false), "owner");
        assertFalse(VaultLogic.mayUse(Scope.PERSONAL, false, true, false), "a team mate is not the owner");
        assertTrue(VaultLogic.mayUse(Scope.PERSONAL, false, false, true), "op");
    }

    @Test
    void leaveTeamRule() {
        assertTrue(VaultLogic.automationAllowed(Scope.TEAM, false, true));
        assertFalse(VaultLogic.automationAllowed(Scope.TEAM, false, false), "owner left: pipes stop");
        assertTrue(VaultLogic.automationAllowed(Scope.PUBLIC, false, false));
        assertFalse(VaultLogic.automationAllowed(Scope.PERSONAL, false, false), "someone else's personal key");
        assertTrue(VaultLogic.mayTakeOver(Scope.TEAM, true, false, false));
        assertFalse(VaultLogic.mayTakeOver(Scope.TEAM, true, true, false), "owner still in the team");
        assertFalse(VaultLogic.mayTakeOver(Scope.TEAM, false, false, false), "not a member");
        assertFalse(VaultLogic.mayTakeOver(Scope.PERSONAL, true, false, false));
    }

    /** Rule A (Eli, 2026-12-03): scope, name and colours change only when the screen was opened at the vault. */
    @Test
    void ruleAChangesOnlyAtTheVault() {
        for (Change c : Change.values()) {
            assertEquals("not_at_vault", VaultLogic.refusal(c, false, true, true, true), c + " from a remote screen, even owner and op");
            assertFalse(VaultLogic.showsControl(c, false), c + " control hidden remotely");
            assertTrue(VaultLogic.showsControl(c, true));
        }
        assertNull(VaultLogic.refusal(Change.NAME, true, true, false, false));
        assertNull(VaultLogic.refusal(Change.COLOURS, true, true, false, false));
        assertEquals("no_access", VaultLogic.refusal(Change.COLOURS, true, false, true, false));
        assertEquals("not_owner", VaultLogic.refusal(Change.SCOPE, true, true, false, false));
        assertNull(VaultLogic.refusal(Change.SCOPE, true, true, true, false));
        assertNull(VaultLogic.refusal(Change.SCOPE, true, true, false, true), "ops may");
    }

    @Test
    void confirmRules() {
        assertFalse(VaultLogic.needsConfirm(0, 0, false), "empty to empty: no question");
        assertTrue(VaultLogic.needsConfirm(5, 0, false), "leaving items behind");
        assertTrue(VaultLogic.needsConfirm(0, 5, false), "joining a channel with items");
        assertFalse(VaultLogic.needsConfirm(5, 5, true), "same channel");
        assertTrue(VaultLogic.confirmValid(100, 100 + VaultLogic.CONFIRM_TICKS));
        assertFalse(VaultLogic.confirmValid(100, 101 + VaultLogic.CONFIRM_TICKS));
        assertFalse(VaultLogic.confirmValid(100, 99));
    }

    @Test
    void colourNames() {
        assertEquals(16, VaultLogic.COLOUR_NAMES.length);
        assertEquals(14, VaultLogic.colourId("RED"));
        assertEquals(3, VaultLogic.colourId("3"));
        assertEquals(-1, VaultLogic.colourId("16"));
        assertEquals(-1, VaultLogic.colourId("teal"));
        assertEquals("1 MB", VaultLogic.bytes(1 << 20));
        assertEquals("64 KB", VaultLogic.bytes(64 << 10));
        assertEquals("1,234", VaultLogic.num(1234));
    }
}
