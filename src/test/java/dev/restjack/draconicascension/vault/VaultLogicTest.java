package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import dev.restjack.draconicascension.vault.VaultKey.Scope;
import dev.restjack.draconicascension.vault.VaultLogic.Change;
import org.junit.jupiter.api.Test;

class VaultLogicTest {
    @Test
    void tierTables() {
        assertArrayEquals(new int[]{60, 90, 135, 180}, VaultLogic.DEFAULT_SLOTS);
        assertArrayEquals(new int[]{2, 4, 8, 16}, VaultLogic.DEFAULT_MULTIPLIER);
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

    // ------------------------------------------------------------------ the look (run 2b)

    @Test
    void lidTakesOneSecondAndBurstHoldsThenCloses() {
        assertEquals(0F, VaultLogic.lid(true, 0, 0));
        assertEquals(0.5F, VaultLogic.lid(true, 0, 10), 1e-6);
        assertEquals(1F, VaultLogic.lid(true, 0, 20));
        assertEquals(1F, VaultLogic.lid(true, 0, 500), "never past open");
        assertEquals(0.75F, VaultLogic.lid(false, 1, 5), 1e-6);
        assertEquals(0F, VaultLogic.lid(false, 0.3F, 100));
        assertEquals(0F, VaultLogic.burst(-1));
        assertEquals(1F, VaultLogic.burst(4), "snaps open in 4 ticks");
        assertEquals(1F, VaultLogic.burst(VaultLogic.BURST_TICKS), 1e-6);
        assertEquals(0F, VaultLogic.burst(VaultLogic.BURST_TICKS + 20), "closes slowly, then done");
        assertEquals(0F, VaultLogic.eased(0));
        assertEquals(1F, VaultLogic.eased(1));
        assertTrue(VaultLogic.eased(0.5F) > 0.5F);
        assertEquals(0F, VaultLogic.swirlAlpha(0), "no swirl while closed");
        assertEquals(1F, VaultLogic.swirlAlpha(0.7F));
    }

    @Test
    void pulseOnlyWhileSomeoneElseLooks() {
        assertFalse(VaultLogic.othersViewing(0, false));
        assertFalse(VaultLogic.othersViewing(1, true), "only me");
        assertTrue(VaultLogic.othersViewing(1, false));
        assertTrue(VaultLogic.othersViewing(2, true));
        assertEquals(1F, VaultLogic.pulse(false, 0.3, 0));
        for (double t = 0; t < 2; t += 0.05) {
            float p = VaultLogic.pulse(true, t, 1);
            assertTrue(p >= 0.55F - 1e-6 && p <= 1F + 1e-6, "pulse " + p);
        }
    }

    @Test
    void inlayColourKeepsBlackLit() {
        assertEquals(0xFF2A2A2A, VaultLogic.inlayColour(0x1D1D21, 1));
        assertEquals(0xFFFFFFFF, VaultLogic.inlayColour(0xFFFFFF, 1));
        assertEquals(0xFF802A2A, VaultLogic.inlayColour(0x800000, 1));
        assertEquals(0xFF151515, VaultLogic.inlayColour(0x000000, 0.5F));
    }

    @Test
    void swirlFramesStepEveryTwoTicks() {
        float[] f = VaultLogic.swirlFrame(0);
        assertEquals(0, f[0]);
        assertEquals(1, f[1]);
        assertEquals(0, f[2], 1e-6);
        f = VaultLogic.swirlFrame(3);
        assertEquals(1, f[0]);
        assertEquals(0.5F, f[2], 1e-6);
        f = VaultLogic.swirlFrame(31);
        assertEquals(15, f[0]);
        assertEquals(0, f[1], "wraps round");
    }

    @Test
    void inlayHitAreas() {
        assertEquals(0, VaultLogic.inlayAt(4, 11));
        assertEquals(1, VaultLogic.inlayAt(8, 11));
        assertEquals(2, VaultLogic.inlayAt(12, 10.2));
        assertEquals(-1, VaultLogic.inlayAt(6, 11), "gap");
        assertEquals(-1, VaultLogic.inlayAt(8, 7), "the latch");
        assertEquals(-1, VaultLogic.inlayAt(4, 13), "above the strip");
    }
}
