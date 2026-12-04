package dev.restjack.draconicascension;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Audit L7: screen reads are answered at most once per player, key and interval. */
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
}
