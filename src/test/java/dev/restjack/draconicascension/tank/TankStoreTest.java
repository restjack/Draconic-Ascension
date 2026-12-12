package dev.restjack.draconicascension.tank;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The shared fluid store of a Rift Tank channel (#11), with strings standing in for fluids. */
class TankStoreTest {
    private static TankStore<String> store() {
        return new TankStore<>(3, 1000);
    }

    @Test
    void fillsTheSlotHoldingTheFluidFirst() {
        TankStore<String> s = store();
        assertEquals(600, s.fill("water", 600, false));
        assertEquals(400, s.fill("water", 900, false)); // only room for 400 in its own slot
        assertEquals(1000, s.slot(0).amount);
        assertNull(s.slot(1).fluid, "a full slot does not spread into a second one");
        assertEquals(500, s.fill("lava", 500, false));
        assertEquals("lava", s.slot(1).fluid);
    }

    @Test
    void simulateChangesNothing() {
        TankStore<String> s = store();
        assertEquals(1000, s.fill("water", 5000, true));
        assertEquals(0, s.used());
        s.fill("water", 300, false);
        assertEquals(300, s.drain("water", 999, true));
        assertEquals(300, s.used());
    }

    @Test
    void drainEmptiesAndFreesTheSlot() {
        TankStore<String> s = store();
        s.fill("water", 300, false);
        assertEquals(300, s.drain("water", 999, false));
        assertNull(s.slot(0).fluid);
        assertEquals(0, s.drain("lava", 10, false));
    }

    @Test
    void lockKeepsAnEmptySlotForItsFluid() {
        TankStore<String> s = store();
        assertFalse(s.toggleLock(0), "an empty free slot cannot be locked");
        s.fill("water", 100, false);
        assertTrue(s.toggleLock(0));
        s.drain(0, 100, false);
        assertEquals("water", s.slot(0).shown());
        assertFalse(s.accepts(0, "lava"));
        assertEquals(1, s.target("lava"), "other fluids skip the kept slot");
        assertEquals(0, s.target("water"));
        assertTrue(s.toggleLock(0));
        assertTrue(s.accepts(0, "lava"));
    }

    @Test
    void fullWhenEverySlotIsFull() {
        TankStore<String> s = new TankStore<>(2, 100);
        s.fill("a", 100, false);
        assertFalse(s.full());
        s.fill("b", 100, false);
        assertTrue(s.full());
        assertEquals(-1, s.target("c"));
        assertEquals(200, s.total());
    }

    @Test
    void overflowModeComesFromTheTargetSlot() {
        TankStore<String> s = store();
        s.fill("water", 10, false);
        s.setOverflow(0, TankLogic.VOID);
        assertEquals(TankLogic.VOID, s.overflowFor("water"));
        assertEquals(TankLogic.STOP, s.overflowFor("lava"));
        s.setOverflow(0, 5);
        assertEquals(5 % TankLogic.OVERFLOWS, s.slot(0).overflow);
    }

    @Test
    void sortPutsTheFullestFirst() {
        TankStore<String> s = store();
        s.fill(1, "a", 200, false);
        s.fill(2, "b", 900, false);
        s.sort();
        assertEquals("b", s.slot(0).fluid);
        assertEquals("a", s.slot(1).fluid);
        assertNull(s.slot(2).fluid);
    }

    @Test
    void snapshotRestoresEverySlot() {
        TankStore<String> s = store();
        s.fill("water", 400, false);
        Object[] snap = s.snapshot();
        s.fill("water", 600, false);
        s.fill("lava", 10, false);
        s.toggleLock(0);
        s.restore(snap);
        assertEquals(400, s.slot(0).amount);
        assertNull(s.slot(0).lock);
        assertNull(s.slot(1).fluid);
    }

    @Test
    void growAndCapacity() {
        TankStore<String> s = store();
        s.grow(5);
        assertEquals(5, s.size());
        s.setCapacity(2000);
        assertEquals(2000, s.fill("water", 5000, false));
    }

    @Test
    void matchesItsSnapshotUntilSomethingChanges() { // #386: a transaction that moved nothing doesn't save
        TankStore<String> s = store();
        s.fill("water", 500, false);
        Object[] snap = s.snapshot();
        assertTrue(s.matches(snap));
        s.fill("water", 0, false);
        s.drain("lava", 100, false);
        assertTrue(s.matches(snap), "nothing moved");
        s.fill("water", 1, false);
        assertFalse(s.matches(snap));
        s.restore(snap);
        assertTrue(s.matches(snap));
        s.setOverflow(2, TankLogic.STOP + 1);
        assertFalse(s.matches(snap), "a slot setting changed");
        s.restore(snap);
        s.toggleLock(0);
        assertFalse(s.matches(snap), "a lock changed");
    }
}
