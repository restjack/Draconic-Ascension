package dev.restjack.draconicascension.ward;

import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.ward.WardLogic.*;
import static org.junit.jupiter.api.Assertions.*;

class WardLogicTest {
    private static final Tuning T = Tuning.DEFAULT;

    @Test
    void keysRoundTrip() {
        for (int dx : new int[]{-12, -1, 0, 1, 12}) for (int dz : new int[]{-12, -1, 0, 3, 12}) {
            long k = key(dx, dz);
            assertEquals(dx, WardLogic.dx(k));
            assertEquals(dz, WardLogic.dz(k));
        }
    }

    @Test
    void mapCellsAndMargin() {
        // radius 2: 5 x 5 cells of 33 px on the 166 px map, grid at the corner (1 px spare on the far side)
        assertEquals(key(-2, -2), cellAt(0, 0, 33, 0, 2));
        assertEquals(key(0, 0), cellAt(82.5, 82.5, 33, 0, 2));
        assertEquals(key(2, 2), cellAt(164.9, 164.9, 33, 0, 2));
        assertEquals(NO_CELL, cellAt(165.5, 10, 33, 0, 2)); // right margin
        // radius 4: 9 cells of 18 px, 2 px margin each side
        assertEquals(NO_CELL, cellAt(1, 50, 18, 2, 4));
        assertEquals(NO_CELL, cellAt(50, 164.5, 18, 2, 4));
        assertEquals(key(-4, 4), cellAt(2, 163.9, 18, 2, 4));
    }

    @Test
    void rangeAndBudget() {
        // Wyvern: reach 3 (7x7), 25 chunks
        assertEquals(Paint.OK, canWard(T, 1, 3, -3, 24, false, false));
        assertEquals(Paint.OUT_OF_RANGE, canWard(T, 1, 4, 0, 1, false, false));
        assertEquals(Paint.NO_BUDGET, canWard(T, 1, 1, 1, 25, false, false));
        assertEquals(Paint.OTHER_CLAIM, canWard(T, 1, 1, 1, 2, false, true));
        assertEquals(Paint.NO_CHANGE, canWard(T, 1, 1, 1, 2, true, false));
        // Chaotic keeps 300 (owner, 2026-11-27)
        assertEquals(Paint.OK, canWard(T, 3, 12, 12, 299, false, false));
        assertEquals(Paint.NO_BUDGET, canWard(T, 3, 0, 1, 300, false, false));
        assertEquals(Paint.OWN_CHUNK, canUnward(0, 0, true));
        assertEquals(Paint.OK, canUnward(1, 0, true));
    }

    @Test
    void noDoubleWarding() {
        assertEquals(Paint.OTHER_WARD, canWard(T, 1, 1, 1, 2, false, false, true));
        assertEquals(Paint.OTHER_CLAIM, canWard(T, 1, 1, 1, 2, false, true, true)); // claim is named first
        assertEquals(Paint.OUT_OF_RANGE, canWard(T, 1, 9, 0, 2, false, false, true));
        Tuning overlap = new Tuning(T.range(), T.budget(), T.extraLoaded(), T.perChunk(), T.passivePct(), T.tpLeavePct(), T.tpEnterPct(),
                T.tpPlayerPct(), T.griefPickPct(), T.griefBlastPct(), T.ownChunkLoad(), T.extraChunkLoad(), T.clearPerChunk(), T.graceSeconds(),
                T.restartPercent(), T.serverLoadedCap(), T.loadingAllowed(), T.respectClaims(), T.playerLockAllowed(), T.costMultiplier(), true);
        assertEquals(Paint.OK, canWard(overlap, 1, 1, 1, 2, false, false, true));
    }

    @Test
    void patternShiftAndTrim() {
        // 7x7 pattern (reach 3) put on a Drake crystal (reach 1, 9 chunks): only the 3x3 survives
        long[] p = new long[49];
        int i = 0;
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) p[i++] = key(dx, dz);
        Applied a = applyPattern(T, 0, p, k -> false, k -> false);
        assertEquals(9, a.kept().length);
        assertEquals(49, a.total());
        assertEquals(40, a.outOfReach());
        assertEquals(key(0, 0), a.kept()[0]);
        // another crystal holds (1, 0); a claim on (0, 1); own chunk is kept even if another ward covers it
        a = applyPattern(T, 0, p, k -> k == key(0, 1), k -> k == key(1, 0) || k == key(0, 0));
        assertEquals(7, a.kept().length);
        assertEquals(1, a.otherWard());
        assertEquals(1, a.otherClaim());
        // budget trim keeps the nearest: Wyvern 25 from a full 15x15 Draconic pattern = the 5x5 core
        long[] big = new long[225];
        i = 0;
        for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) big[i++] = key(dx, dz);
        a = applyPattern(T, 1, big, k -> false, k -> false);
        assertEquals(25, a.kept().length);
        for (long k : a.kept()) assertTrue(inRange(WardLogic.dx(k), WardLogic.dz(k), 2));
        assertEquals(225 - 49, a.outOfReach());
        assertEquals(49 - 25, a.noBudget());
        // duplicates and a missing own chunk
        a = applyPattern(T, 1, new long[]{key(1, 1), key(1, 1)}, k -> false, k -> false);
        assertArrayEquals(new long[]{key(0, 0), key(1, 1)}, a.kept());
        assertEquals(2, a.total());
    }

    @Test
    void loadingRules() {
        assertEquals(Paint.LOADING_OFF, canLoad(T, 1, 1, 0, false, true, false, 0, 0));
        assertEquals(Paint.NOT_WARDED, canLoad(T, 1, 1, 0, true, false, false, 0, 0));
        assertEquals(Paint.NO_LOAD_TIER, canLoad(T, 0, 1, 0, true, true, false, 0, 0));
        assertEquals(Paint.OK, canLoad(T, 1, 1, 0, true, true, false, 1, 10));
        assertEquals(Paint.LOAD_CAP, canLoad(T, 1, 1, 0, true, true, false, 2, 10));
        assertEquals(Paint.SERVER_CAP, canLoad(T, 3, 1, 0, true, true, false, 0, 64));
        assertEquals(Paint.OWN_CHUNK, canLoad(T, 1, 0, 0, true, true, false, 0, 0));
    }

    @Test
    void powerMatchesMockupTable() {
        int base = applyPreset(DEFAULT_OPTS, PRESET_BASE);
        // Full budget, Base preset, loading off: 11.7k / 32.5k / 130k / 390k OP/t
        assertEquals(11_700, cost(T, 9, base, 0));
        assertEquals(32_500, cost(T, 25, base, 0));
        assertEquals(130_000, cost(T, 100, base, 0));
        assertEquals(390_000, cost(T, 300, base, 0));
        // Everything on incl. loading: 27.2k / 112k / 402k / 1.082M
        int all = PASSIVE | HOSTILE | TP_LEAVE | TP_ENTER | TP_PLAYER | GRIEF_PICK | GRIEF_BLAST | LOADING;
        assertEquals(27_200, cost(T, 9, all, 0));
        assertEquals(112_000, cost(T, 25, all, 2));
        assertEquals(402_000, cost(T, 100, all, 6));
        assertEquals(1_082_000, cost(T, 300, all, 12));
        // 21 chunks, Base, loading on with 1 extra: 21,000 + 2 × 3,150 + 2,000 + 20,000
        assertEquals(49_300, cost(T, 21, base | LOADING, 1));
        assertEquals(19_500_000, bufferFor(T, 32_500));
    }

    @Test
    void stateMachine() {
        long cap = bufferFor(T, 1000), pay = 20_000;
        assertEquals(RUN, nextState(T, RUN, true, cap, cap, pay));
        assertEquals(LOW, nextState(T, RUN, true, cap / 2, cap, pay));
        assertEquals(DOWN, nextState(T, LOW, true, pay - 1, cap, pay));
        assertEquals(DOWN, nextState(T, DOWN, true, cap / 5, cap, pay)); // below 25 %
        assertEquals(RUN, nextState(T, DOWN, true, cap / 4, cap, pay));
        assertEquals(OFF, nextState(T, RUN, false, cap, cap, pay));
        assertEquals(RUN, nextState(T, OFF, true, cap, cap, pay));
        assertEquals(30, secondsLeft(cap, 1000));
        assertEquals(15, comparator(cap, cap));
        assertEquals(0, comparator(0, cap));
    }

    @Test
    void spawnFilter() {
        int base = DEFAULT_OPTS;
        assertTrue(blocksSpawn(base, LIST_OFF, false, GROUP_HOSTILE, REASON_NATURAL, false));
        assertFalse(blocksSpawn(base, LIST_OFF, false, GROUP_PASSIVE, REASON_NATURAL, false));
        assertFalse(blocksSpawn(base, LIST_OFF, false, GROUP_HOSTILE, REASON_SPAWNER, false)); // spawners off by default
        assertTrue(blocksSpawn(base | SPAWNERS, LIST_OFF, false, GROUP_HOSTILE, REASON_SPAWNER, false));
        assertFalse(blocksSpawn(base | SPAWNERS, LIST_OFF, false, GROUP_HOSTILE, REASON_OTHER, false)); // eggs, breeding, commands
        assertFalse(blocksSpawn(-1, LIST_OFF, false, GROUP_HOSTILE, REASON_NATURAL, true)); // bosses
        assertFalse(blocksSpawn(-1, LIST_OFF, false, GROUP_NONE, REASON_NATURAL, false));
        assertTrue(blocksSpawn(0, LIST_DENY, true, GROUP_PASSIVE, REASON_NATURAL, false));
        assertFalse(blocksSpawn(0, LIST_DENY, false, GROUP_PASSIVE, REASON_NATURAL, false));
        assertFalse(blocksSpawn(0, LIST_ALLOW, true, GROUP_HOSTILE, REASON_NATURAL, false));
        assertTrue(blocksSpawn(0, LIST_ALLOW, false, GROUP_PASSIVE, REASON_NATURAL, false));
    }

    @Test
    void teleportAndEditRules() {
        assertTrue(blocksEnderTeleport(TP_LEAVE, true, 0, false));
        assertFalse(blocksEnderTeleport(TP_LEAVE, true, TP_LEAVE, true)); // moving inside the combined area
        assertTrue(blocksEnderTeleport(0, false, TP_ENTER, true));
        assertFalse(blocksEnderTeleport(0, false, TP_LEAVE, true));
        assertTrue(blocksPlayerTeleport(T, TP_PLAYER, true, 0, false));
        assertFalse(blocksPlayerTeleport(T, 0, true, 0, false));
        assertTrue(canEdit(true, false, SHARE_PRIVATE, true));
        assertTrue(canEdit(false, true, SHARE_TEAM_EDIT, false));
        assertFalse(canEdit(false, true, SHARE_TEAM_EDIT, true));
        assertFalse(canEdit(false, true, SHARE_TEAM_VIEW, false));
        assertFalse(canEdit(false, false, SHARE_TEAM_EDIT, false));
    }

    /** #252: saved sharing ints show as the shared Scope words; the old "Team views" (2) reads as Personal, as it worked. */
    @Test
    void sharingAsScope() {
        assertEquals(dev.restjack.draconicascension.team.TeamRules.Scope.PERSONAL, scope(SHARE_PRIVATE));
        assertEquals(dev.restjack.draconicascension.team.TeamRules.Scope.TEAM, scope(SHARE_TEAM_EDIT));
        assertEquals(dev.restjack.draconicascension.team.TeamRules.Scope.PERSONAL, scope(SHARE_TEAM_VIEW));
        for (int bad : new int[]{-1, 3, 99}) assertEquals(dev.restjack.draconicascension.team.TeamRules.Scope.PERSONAL, scope(bad));
        assertEquals(SHARE_PRIVATE, share(dev.restjack.draconicascension.team.TeamRules.Scope.PERSONAL));
        assertEquals(SHARE_TEAM_EDIT, share(dev.restjack.draconicascension.team.TeamRules.Scope.TEAM));
        assertEquals(SHARE_PRIVATE, share(dev.restjack.draconicascension.team.TeamRules.Scope.PUBLIC)); // never widens
        // what each saved int lets a teammate do is what its Scope word says (Team: change it; Personal: only look)
        for (int v = 0; v < 3; v++)
            assertEquals(scope(v) == dev.restjack.draconicascension.team.TeamRules.Scope.TEAM, canEdit(false, true, v, false), "share " + v);
        // a stranger never changes a ward, whatever the scope
        for (int v = 0; v < 3; v++) assertFalse(canEdit(false, false, v, false));
        // the round trip keeps the meaning of every saved int
        for (int v = 0; v < 3; v++) assertEquals(canEdit(false, true, v, false), canEdit(false, true, share(scope(v)), false));
    }

    @Test
    void presets() {
        int o = applyPreset(DEFAULT_OPTS | PASSIVE | LOADING, PRESET_BASE);
        assertTrue(presetIs(o, LIST_OFF, PRESET_BASE));
        assertTrue(has(o, LOADING)); // presets leave loading alone
        o = applyPreset(o, PRESET_FARM);
        assertTrue(presetIs(o, LIST_OFF, PRESET_FARM));
        assertFalse(presetIs(o, LIST_OFF, PRESET_BASE));
        o = applyPreset(o, PRESET_PEACEFUL);
        assertTrue(presetIs(o, LIST_OFF, PRESET_PEACEFUL));
        assertTrue(presetIs(DEFAULT_OPTS, LIST_OFF, PRESET_BASE));
    }

    @Test
    void validOptRefusesBadFlags() { // audit L8
        assertFalse(validOpt(Integer.MIN_VALUE)); // one bit, but negative
        assertFalse(validOpt(0));
        assertFalse(validOpt(-1));
        assertFalse(validOpt(-HOSTILE));
        assertFalse(validOpt(HOSTILE | PASSIVE));
        assertFalse(validOpt(LAST_OPT << 1));
        assertFalse(validOpt(1 << 30));
        assertFalse(validOpt(OV_HEAT + 1));
        for (int f = 1; f <= LAST_OPT; f <<= 1) assertTrue(validOpt(f), "flag " + f);
    }

    @Test
    void lowWarningGoesToTheOwnerAndTheTeamOnlyWhenAsked() { // #133, owner rule 13
        assertFalse(has(DEFAULT_OPTS, WARN), "warning off for a new crystal (#111)");
        assertFalse(has(DEFAULT_OPTS, WARN_TEAM), "team off for a new crystal");
        // #167/#171: owner always gets chat and toast; the Team way only with WARN_TEAM on; warning off: nobody
        int team = dev.restjack.draconicascension.ui.Alerts.Channel.TEAM.bit;
        assertEquals(0, alertBits(DEFAULT_OPTS), "nothing sent from a new crystal");
        assertEquals(dev.restjack.draconicascension.ui.Alerts.DEFAULT, alertBits(DEFAULT_OPTS | WARN));
        assertEquals(dev.restjack.draconicascension.ui.Alerts.DEFAULT | team, alertBits(DEFAULT_OPTS | WARN | WARN_TEAM));
        assertEquals(0, alertBits(DEFAULT_OPTS & ~WARN), "warning off: nobody");
        assertEquals(0, alertBits((DEFAULT_OPTS | WARN_TEAM) & ~WARN), "warning off: no alert");
    }

    @Test
    void oldCrystalsKeepWarningTheirTeam() { // #133: before it, the warning always went to the team
        assertEquals(DEFAULT_OPTS | WARN | WARN_TEAM, loadOpts(DEFAULT_OPTS | WARN, 0));
        assertEquals(DEFAULT_OPTS, loadOpts(DEFAULT_OPTS, 0), "warning was off: stays off, no team");
        assertEquals(DEFAULT_OPTS, loadOpts(DEFAULT_OPTS, OPTS_VERSION), "saved after #133: as saved");
        assertEquals(DEFAULT_OPTS | WARN_TEAM, loadOpts(DEFAULT_OPTS | WARN_TEAM, OPTS_VERSION));
        assertEquals(HOSTILE, loadOpts(HOSTILE | (LAST_OPT << 1), OPTS_VERSION), "unknown flags dropped");
    }

    @Test
    void ownTicketGoesAfterTenMinutesStopped() { // audit L22
        assertTrue(keepOwnTicket(RUN, 0));
        assertTrue(keepOwnTicket(LOW, 10_000)); // paying: always kept
        assertTrue(keepOwnTicket(DOWN, 0));
        assertTrue(keepOwnTicket(DOWN, 599));
        assertFalse(keepOwnTicket(DOWN, 600));
        assertTrue(keepOwnTicket(OFF, 599));
        assertFalse(keepOwnTicket(OFF, 601));
        assertEquals(600, OWN_TICKET_GRACE);
    }

    @Test
    void statusStateFollowsTheRunState() { // #101
        assertEquals(dev.restjack.draconicascension.ui.StatusState.WORKING, statusState(RUN, false));
        assertEquals(dev.restjack.draconicascension.ui.StatusState.WAITING, statusState(RUN, true));
        assertEquals(dev.restjack.draconicascension.ui.StatusState.WAITING, statusState(LOW, false));
        assertEquals(dev.restjack.draconicascension.ui.StatusState.STOPPED, statusState(DOWN, false));
        assertEquals(dev.restjack.draconicascension.ui.StatusState.STOPPED, statusState(OFF, false));
    }

    /** #138: the status line the screen and Jade share. */
    @Test
    void statusLine() {
        var mode = dev.restjack.draconicascension.ui.RedstoneControl.Mode.WITH_SIGNAL;
        var l = WardLogic.status(RUN, 0, 64, 30, mode, 4, 9, 7);
        assertEquals(dev.restjack.draconicascension.ui.StatusState.WORKING, l.state());
        assertEquals(SUM + "run", l.key());
        assertEquals(java.util.List.of("4", "9", "7"), l.args());
        l = WardLogic.status(RUN, 3, 64, 30, mode, 4, 9, 7);
        assertEquals(dev.restjack.draconicascension.ui.StatusState.WAITING, l.state());
        assertEquals(SUM + "cap", l.key());
        assertEquals(java.util.List.of("3", "64"), l.args());
        assertEquals(SUM + "low", WardLogic.status(LOW, 0, 64, 30, mode, 4, 9, 7).key());
        assertEquals(SUM + "down", WardLogic.status(DOWN, 0, 64, 30, mode, 4, 9, 7).key());
        assertEquals(dev.restjack.draconicascension.ui.StatusState.STOPPED, WardLogic.status(DOWN, 0, 64, 30, mode, 4, 9, 7).state());
        // #487: the Control panel's words
        String c = "ui.draconicascension.control.idle.";
        assertEquals(c + "needs_signal", WardLogic.status(OFF, 0, 64, 30, mode, 4, 9, 7).key());
        assertEquals(dev.restjack.draconicascension.ui.StatusState.WAITING, WardLogic.status(OFF, 0, 64, 30, mode, 4, 9, 7).state());
        assertEquals(c + "needs_no_signal", WardLogic.status(OFF, 0, 64, 30, dev.restjack.draconicascension.ui.RedstoneControl.Mode.WITHOUT_SIGNAL, 4, 9, 7).key());
        assertEquals(c + "off", WardLogic.status(OFF, 0, 64, 30, dev.restjack.draconicascension.ui.RedstoneControl.Mode.ALWAYS_OFF, 4, 9, 7).key());
        assertEquals(dev.restjack.draconicascension.ui.StatusState.STOPPED, WardLogic.status(OFF, 0, 64, 30, dev.restjack.draconicascension.ui.RedstoneControl.Mode.ALWAYS_OFF, 4, 9, 7).state());
    }

    /** #660: a mob's grief reach crosses the chunk border it stands next to, not one seven blocks off. */
    @Test
    void reachChunksCrossTheBorder() {
        // a sheep (0.9 wide) one block west of chunk 1's border (x 16): reach 2 touches chunk 1
        assertArrayEquals(new int[]{0, 0, 1, 0}, reachChunks(15.05, 5, 15.95, 5.9, GRIEF_REACH));
        // seven blocks off: its own chunk only
        assertArrayEquals(new int[]{0, 0, 0, 0}, reachChunks(9.05, 5, 9.95, 5.9, GRIEF_REACH));
        // negative coordinates floor down: x -0.5 grown by 2 reaches chunk -1 and chunk 0
        assertArrayEquals(new int[]{-1, -1, 0, 0}, reachChunks(-0.5, -0.5, 0.5, 0.5, GRIEF_REACH));
        // reach 0 is the box's own chunks
        assertArrayEquals(new int[]{2, -2, 2, -2}, reachChunks(40, -20, 41, -19, 0));
    }
}
