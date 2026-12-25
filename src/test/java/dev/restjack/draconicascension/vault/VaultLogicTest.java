package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import dev.restjack.draconicascension.vault.VaultKey.Scope;
import dev.restjack.draconicascension.vault.VaultLogic.Change;
import org.junit.jupiter.api.Test;

class VaultLogicTest {
    @Test
    void tierTables() {
        assertArrayEquals(new int[]{60, 90, 135, 180}, VaultLogic.DEFAULT_SLOTS);
        assertArrayEquals(new int[]{1, 2, 3, 4}, VaultLogic.DEFAULT_CARD_SLOTS, "card slots (run 2g)");
        assertArrayEquals(new int[]{4, 16, 64, 1024}, VaultLogic.DEFAULT_STACK_CARD, "stack cards (run 2g)");
        for (int s : VaultLogic.DEFAULT_SLOTS) assertEquals(0, s % VaultLogic.COLUMNS, "whole rows");
        assertEquals(4, VaultLogic.rows(60));
        assertEquals(12, VaultLogic.rows(180));
        assertEquals(0, VaultLogic.maxScroll(90, 6), "Wyvern needs no scroll");
        assertEquals(6, VaultLogic.maxScroll(180, 6));
        assertEquals(120, VaultLogic.effectiveSlots(60, VaultLogic.DRAKE, VaultLogic.DEFAULT_SLOTS, true), "a double vault doubles the slots");
        assertEquals(360, VaultLogic.effectiveSlots(0, VaultLogic.CHAOTIC, VaultLogic.DEFAULT_SLOTS, true));
        assertEquals(120, VaultLogic.effectiveSlots(120, VaultLogic.DRAKE, VaultLogic.DEFAULT_SLOTS, false), "the slots never shrink after a half is broken");
        assertEquals(1 << 20, VaultLogic.DEFAULT_CHANNEL_BYTES);
        assertEquals(64 * 1024, VaultLogic.DEFAULT_ITEM_BYTES);
    }

    /**
     * #186: "double" in the screen title follows the opened block. #218: a once-double channel has no title end (it said
     * "2x slots"); the tooltips say why the slots are doubled, in words.
     */
    @Test
    void titleSuffixFollowsTheBlock() {
        assertNull(VaultLogic.titleSuffixKey(false), "single vault");
        assertEquals("tier_title.double", VaultLogic.titleSuffixKey(true), "a real double vault");
        assertNull(VaultLogic.slotsNoteKey(false, false), "single vault, fresh channel");
        assertEquals("slots.kept", VaultLogic.slotsNoteKey(false, true), "single vault, once-double channel");
        assertEquals("slots.double", VaultLogic.slotsNoteKey(true, true), "a real double vault");
        assertEquals("slots.double", VaultLogic.slotsNoteKey(true, false), "a double half before the channel flag is set");
    }

    /** Run 2c: the screen shows every slot like Draconic's chest, and scrolls only when the window can't fit. */
    @Test
    void gridShowsEverySlotAndScrollsOnlyWhenTheScreenIsTooSmall() {
        int[][] want = {{15, 4}, {15, 6}, {15, 9}, {18, 10}};
        for (int t = 0; t < VaultLogic.TIERS; t++) {
            VaultLogic.Grid g = VaultLogic.grid(VaultLogic.DEFAULT_SLOTS[t], 99, 99);
            assertEquals(want[t][0], g.columns(), VaultLogic.TIER_NAMES[t]);
            assertEquals(want[t][1], g.rows(), VaultLogic.TIER_NAMES[t]);
            assertFalse(g.scrolls(), VaultLogic.TIER_NAMES[t] + " shows every slot");
            assertEquals(VaultLogic.DEFAULT_SLOTS[t], g.columns() * g.rows(), "whole rows");
        }
        // other counts from the config
        assertEquals(15, VaultLogic.columnsFor(150), "10 rows of 15");
        assertEquals(17, VaultLogic.columnsFor(165));
        assertEquals(20, VaultLogic.columnsFor(195));
        assertEquals(24, VaultLogic.columnsFor(600), "most columns");
        VaultLogic.Grid big = VaultLogic.grid(600, 99, 12);
        assertEquals(24, big.columns());
        assertEquals(25, big.rows());
        assertTrue(big.scrolls());
        assertEquals(15, big.maxScroll(), "run 2g: never more than 10 rows show");
        // run 2g, double vaults: Drake 120 = 15 x 8 (no scroll), Chaotic 360 = 24 x 15 (10 show, scrolls)
        assertFalse(VaultLogic.grid(120, 99, 99).scrolls());
        VaultLogic.Grid dbl = VaultLogic.grid(360, 99, 99);
        assertEquals(24, dbl.columns());
        assertEquals(10, dbl.visibleRows());
        assertEquals(5, dbl.maxScroll());
        // a narrow screen: 15 columns instead of 18, and a short one: rows scroll
        VaultLogic.Grid narrow = VaultLogic.grid(180, 15, 7);
        assertEquals(15, narrow.columns());
        assertEquals(12, narrow.rows());
        assertEquals(7, narrow.visibleRows());
        assertEquals(5, narrow.maxScroll());
        assertEquals(3, VaultLogic.grid(180, 2, 1).visibleRows(), "at least 3 rows");
        assertEquals(9, VaultLogic.grid(180, 2, 1).columns(), "at least 9 columns");
        // clicks
        VaultLogic.Grid g = VaultLogic.grid(180, 99, 99);
        assertEquals(0, g.slotAt(0, 0, 0, 180));
        assertEquals(179, g.slotAt(0, 17, 9, 180));
        assertEquals(-1, g.slotAt(0, 18, 0, 180));
        assertEquals(-1, VaultLogic.grid(170, 99, 99).slotAt(0, 17, 9, 170), "past the last slot");
        assertEquals(2 * 15 + 3, narrow.slotAt(2, 3, 0, 180), "scrolled two rows");
        assertEquals(9, g.row(179));
    }

    @Test
    void sideTable() {
        // mode x filter (run 2f: no export switch, the sides alone decide)
        for (int mode = 0; mode < VaultLogic.MODES; mode++)
            for (boolean f : new boolean[]{true, false}) {
                boolean in = mode == VaultLogic.INSERT || mode == VaultLogic.BOTH;
                assertEquals(in && f, VaultLogic.mayInsert(mode, f), "insert " + mode + " " + f);
            }
        for (int mode = 0; mode < VaultLogic.MODES; mode++)
            assertEquals(mode == VaultLogic.EXTRACT || mode == VaultLogic.BOTH, VaultLogic.mayExtract(mode), "extract " + mode);
        assertEquals(VaultLogic.OFF, VaultLogic.mode(99), "a broken side value is Off");
        assertEquals(VaultLogic.DEFAULT_MODE, VaultLogic.mode(-1));
        assertEquals(VaultLogic.OFF, VaultLogic.nextMode(VaultLogic.BOTH, false));
        assertEquals(VaultLogic.BOTH, VaultLogic.nextMode(VaultLogic.OFF, true));
        // Off -> In -> Out -> Both
        assertEquals(VaultLogic.INSERT, VaultLogic.nextMode(VaultLogic.OFF, false));
        assertEquals(VaultLogic.EXTRACT, VaultLogic.nextMode(VaultLogic.INSERT, false));
        assertEquals(VaultLogic.BOTH, VaultLogic.nextMode(VaultLogic.EXTRACT, false));
    }

    @Test
    void newVaultDefaultsAndExportMigration() {
        assertEquals(VaultLogic.BOTH, VaultLogic.defaultMode(VaultKey.Scope.PUBLIC));
        assertEquals(VaultLogic.INSERT, VaultLogic.defaultMode(VaultKey.Scope.TEAM));
        assertEquals(VaultLogic.INSERT, VaultLogic.defaultMode(VaultKey.Scope.PERSONAL));
        // export off took every side's output away: Both -> In, Out -> Off; In and Off stay
        assertEquals(VaultLogic.INSERT, VaultLogic.migrateMode(VaultLogic.BOTH, false));
        assertEquals(VaultLogic.OFF, VaultLogic.migrateMode(VaultLogic.EXTRACT, false));
        assertEquals(VaultLogic.INSERT, VaultLogic.migrateMode(VaultLogic.INSERT, false));
        assertEquals(VaultLogic.OFF, VaultLogic.migrateMode(VaultLogic.OFF, false));
        for (int m = 0; m < VaultLogic.MODES; m++) {
            assertEquals(m, VaultLogic.migrateMode(m, true), "export on keeps " + m);
            assertFalse(VaultLogic.mayExtract(VaultLogic.migrateMode(m, false)), "export off never gives output: " + m);
        }
        assertTrue(VaultLogic.oldExportDefault(VaultKey.Scope.PUBLIC));
        assertFalse(VaultLogic.oldExportDefault(VaultKey.Scope.PERSONAL));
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

    /** Rule A (the owner, 2026-12-03): scope, name and colours change only when the screen was opened at the vault. */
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
    void inlayColourLiftsDarkDyesAndKeepsTheSixteenApart() {
        assertEquals(0xFFF9FFFE, VaultLogic.inlayColour(0xF9FFFE, 1), "light dyes stay as they are");
        assertEquals(0xFFFED83D, VaultLogic.inlayColour(0xFED83D, 1));
        int[] lifted = new int[16];
        for (int i = 0; i < 16; i++) {
            lifted[i] = VaultLogic.inlayColour(VaultLogic.DYE_RGB[i], 1);
            int r = lifted[i] >> 16 & 0xFF, g = lifted[i] >> 8 & 0xFF, b = lifted[i] & 0xFF;
            float l = (Math.max(r, Math.max(g, b)) + Math.min(r, Math.min(g, b))) / 2F / 255F;
            assertTrue(l >= VaultLogic.INLAY_MIN_LIGHTNESS + 0.05F, VaultLogic.COLOUR_NAMES[i] + " is lit: L " + l);
        }
        // black, gray, brown, blue and purple come up; their hue order stays (blue still bluest)
        int black = lifted[15], blue = lifted[11];
        assertTrue((black & 0xFF) > 0x1D + 0x18, "black lifted");
        assertTrue((blue & 0xFF) > (blue >> 16 & 0xFF) + 80, "blue stays blue");
        // all 16 stay clearly apart
        for (int i = 0; i < 16; i++)
            for (int j = i + 1; j < 16; j++) {
                double d = Math.sqrt(Math.pow((lifted[i] >> 16 & 0xFF) - (lifted[j] >> 16 & 0xFF), 2)
                        + Math.pow((lifted[i] >> 8 & 0xFF) - (lifted[j] >> 8 & 0xFF), 2) + Math.pow((lifted[i] & 0xFF) - (lifted[j] & 0xFF), 2));
                assertTrue(d > 40, VaultLogic.COLOUR_NAMES[i] + " vs " + VaultLogic.COLOUR_NAMES[j] + ": " + d);
            }
        // the pulse scales it
        assertEquals(0xFF7D807F, VaultLogic.inlayColour(0xF9FFFE, 0.5F));
    }

    @Test
    void fillTextShowsLessThanOnePercent() {
        assertEquals("0%", VaultLogic.fillText(0, 180));
        assertEquals("<1%", VaultLogic.fillText(1, 180), "1 of 180 is not empty");
        assertEquals("1%", VaultLogic.fillText(2, 180));
        assertEquals("50%", VaultLogic.fillText(30, 60));
        assertEquals("99%", VaultLogic.fillText(179, 180), "rounded down: 100% only when full");
        assertEquals("100%", VaultLogic.fillText(180, 180));
        assertEquals("0%", VaultLogic.fillText(0, 0));
        assertEquals("0%", VaultLogic.fillText(5, 0));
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

    /** #480: the shut lid is in the chunk mesh only while shut and still; the renderer draws it while it moves, and a moment after. */
    @Test
    void lidGoesToTheChunkMeshOnlyWhenShutAndStill() {
        float never = VaultLogic.since(100, Long.MIN_VALUE / 2, 0);
        assertTrue(VaultLogic.lidShut(false, 0, never), "a closed vault");
        assertFalse(VaultLogic.lidShut(true, 0, never), "told to open: out at once, before it moves");
        assertFalse(VaultLogic.lidShut(false, 0.4F, never), "still closing");
        assertTrue(VaultLogic.lidShut(false, VaultLogic.lid(false, 1, 1 / VaultLogic.LID_SPEED), never), "closed again after a second");
        for (int t = 0; t <= VaultLogic.BURST_LENGTH; t++) assertFalse(VaultLogic.lidShut(false, 0, t), "kit burst, tick " + t);
        assertEquals(0, VaultLogic.burst(VaultLogic.BURST_LENGTH), "the burst is over by then");
        assertTrue(VaultLogic.burst(VaultLogic.BURST_LENGTH - 1) > 0, "and not before");
        assertTrue(VaultLogic.lidShut(false, 0, VaultLogic.BURST_LENGTH + 1));

        assertTrue(VaultLogic.rendererDrawsLid(false, 1000), "out of the chunk: the renderer draws it");
        assertTrue(VaultLogic.rendererDrawsLid(true, 0), "just back: drawn until the chunk is built again");
        assertTrue(VaultLogic.rendererDrawsLid(true, VaultLogic.LID_HANDOVER_TICKS - 0.5F));
        assertFalse(VaultLogic.rendererDrawsLid(true, VaultLogic.LID_HANDOVER_TICKS), "then the chunk alone");
        assertFalse(VaultLogic.rendererDrawsLid(true, VaultLogic.since(100, Long.MIN_VALUE / 2, 0)), "a vault that never opened");
    }

    @Test
    void sidesShowContents() {
        // #677: Off and In sides of a Personal or Team channel show empty slots; Public shows on every side
        assertFalse(VaultLogic.showsContents(false, VaultLogic.OFF));
        assertFalse(VaultLogic.showsContents(false, VaultLogic.INSERT));
        assertTrue(VaultLogic.showsContents(false, VaultLogic.EXTRACT));
        assertTrue(VaultLogic.showsContents(false, VaultLogic.BOTH));
        assertTrue(VaultLogic.showsContents(true, VaultLogic.OFF));
        assertFalse(VaultLogic.computerReads(false, new int[]{VaultLogic.OFF, VaultLogic.INSERT, VaultLogic.INSERT}));
        assertTrue(VaultLogic.computerReads(false, new int[]{VaultLogic.INSERT, VaultLogic.EXTRACT}));
        assertTrue(VaultLogic.computerReads(true, new int[]{VaultLogic.OFF}));
    }
}
