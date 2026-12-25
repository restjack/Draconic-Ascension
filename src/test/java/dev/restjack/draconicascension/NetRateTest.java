package dev.restjack.draconicascension;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Screen reads are answered at most once per player, key and interval; real edits at most 20 a second. */
class NetRateTest {
    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2);

    @Test
    void getEveryFiveTicks() {
        NetRate r = new NetRate();
        assertTrue(r.allow(A, "get@1", 100, NetRate.GET));
        for (long t = 100; t < 105; t++) assertFalse(r.allow(A, "get@1", t, NetRate.GET), "tick " + t);
        assertTrue(r.allow(A, "get@1", 105, NetRate.GET));
        assertFalse(r.allow(A, "get@1", 106, NetRate.GET)); // stamped at 105
    }

    @Test
    void mapEveryFortyTicks() {
        NetRate r = new NetRate();
        assertTrue(r.allow(A, "ward_map@1", 0, NetRate.MAP));
        assertFalse(r.allow(A, "ward_map@1", 39, NetRate.MAP));
        assertTrue(r.allow(A, "ward_map@1", 40, NetRate.MAP));
        assertEquals(5, NetRate.GET);
        assertEquals(40, NetRate.MAP);
    }

    @Test
    void playersAndKeysAreSeparate() {
        NetRate r = new NetRate();
        assertTrue(r.allow(A, "get@1", 10, NetRate.GET));
        assertTrue(r.allow(B, "get@1", 10, NetRate.GET)); // another player
        assertTrue(r.allow(A, "get@2", 10, NetRate.GET)); // another block
        assertTrue(r.allow(A, "ward_map@1", 10, NetRate.MAP)); // another request
        assertFalse(r.allow(A, "get@1", 11, NetRate.GET));
    }

    @Test
    void clockGoingBackAllows() {
        NetRate r = new NetRate();
        assertTrue(r.allow(A, "get@1", 5000, NetRate.GET));
        assertTrue(r.allow(A, "get@1", 3, NetRate.GET)); // tick count restarted with a new server
    }

    @Test
    void forgetAndSweep() {
        NetRate r = new NetRate();
        assertTrue(r.allow(A, "get@1", 10, NetRate.GET));
        r.forget(A);
        assertTrue(r.allow(A, "get@1", 11, NetRate.GET));
        for (int i = 0; i < 200; i++) r.allow(B, "get@" + i, i * 100L, NetRate.GET);
        assertTrue(r.keys(B) <= 65, "old keys are swept: " + r.keys(B));
        r.clear();
        assertEquals(0, r.keys(A));
    }

    @Test
    void editsTwentyASecond() {
        NetRate r = new NetRate();
        assertEquals(20, NetRate.EDITS);
        assertEquals(20, NetRate.EDIT_WINDOW);
        for (int i = 0; i < NetRate.EDITS; i++) assertTrue(r.allowCount(A, "edit@1", 100 + i / 4, NetRate.EDIT_WINDOW, NetRate.EDITS), "edit " + i);
        assertFalse(r.allowCount(A, "edit@1", 105, NetRate.EDIT_WINDOW, NetRate.EDITS)); // the 21st in the same second
        assertFalse(r.allowCount(A, "edit@1", 119, NetRate.EDIT_WINDOW, NetRate.EDITS));
        assertTrue(r.allowCount(B, "edit@1", 105, NetRate.EDIT_WINDOW, NetRate.EDITS)); // another player
        assertTrue(r.allowCount(A, "edit@2", 105, NetRate.EDIT_WINDOW, NetRate.EDITS)); // another block
        assertTrue(r.allowCount(A, "edit@1", 120, NetRate.EDIT_WINDOW, NetRate.EDITS)); // a new second
        assertTrue(r.allowCount(A, "edit@1", 3, NetRate.EDIT_WINDOW, NetRate.EDITS)); // the clock went back
        for (int i = 1; i < NetRate.EDITS; i++) r.allowCount(A, "edit@1", 3, NetRate.EDIT_WINDOW, NetRate.EDITS);
        assertFalse(r.allowCount(A, "edit@1", 3, NetRate.EDIT_WINDOW, NetRate.EDITS));
        r.forget(A);
        assertTrue(r.allowCount(A, "edit@1", 3, NetRate.EDIT_WINDOW, NetRate.EDITS));
        for (int i = 0; i < 200; i++) r.allowCount(B, "edit@" + i, i * 100L, NetRate.EDIT_WINDOW, NetRate.EDITS);
        r.clear();
        assertTrue(r.allowCount(B, "edit@199", 19_900, NetRate.EDIT_WINDOW, NetRate.EDITS));
    }

    @Test
    void screenSteps() {
        boolean[] asked = new boolean[2];
        java.util.function.BooleanSupplier getYes = () -> asked[0] = true, getNo = () -> !(asked[0] = true);
        java.util.function.BooleanSupplier editYes = () -> asked[1] = true, editNo = () -> !(asked[1] = true);
        assertEquals(NetRate.Step.ACT, NetRate.step(true, false, false, getYes, editNo));
        assertEquals(NetRate.Step.DROP, NetRate.step(true, false, true, getNo, editYes));
        // an unknown action is dropped without asking either limit
        asked[0] = asked[1] = false;
        assertEquals(NetRate.Step.DROP, NetRate.step(false, false, true, getYes, editYes));
        assertFalse(asked[0] || asked[1]);
        // a player who may not change the block: answered within the read limit only, never handled
        asked[0] = asked[1] = false;
        assertEquals(NetRate.Step.ANSWER, NetRate.step(false, true, false, getYes, editYes));
        assertTrue(asked[0] && !asked[1]);
        assertEquals(NetRate.Step.DROP, NetRate.step(false, true, false, getNo, editYes));
        // a real edit: handled within the edit limit
        asked[0] = asked[1] = false;
        assertEquals(NetRate.Step.ACT, NetRate.step(false, true, true, getNo, editYes));
        assertTrue(asked[1] && !asked[0]);
        assertEquals(NetRate.Step.DROP, NetRate.step(false, true, true, getYes, editNo));
    }
}
