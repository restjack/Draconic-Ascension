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
        assertEquals("49.3k", shortNumber(49_300));
        assertEquals("9,000", shortNumber(9_000));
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
}
