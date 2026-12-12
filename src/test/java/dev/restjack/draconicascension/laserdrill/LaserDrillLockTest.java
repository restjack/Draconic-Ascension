package dev.restjack.draconicascension.laserdrill;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.restjack.draconicascension.laserdrill.LaserDrillLock.Phase;
import dev.restjack.draconicascension.laserdrill.LaserDrillLock.Step;
import org.junit.jupiter.api.Test;

/** #406: sneak while firing locks the dig to the outline; the server lets go when the box is out of range or unloaded. */
class LaserDrillLockTest {
    private static final int AREA = LaserDrillMath.AREA, ORE = LaserDrillMath.ORE, VEIN = LaserDrillMath.VEIN, TUNNEL = LaserDrillMath.TUNNEL;

    @Test
    void onlyAreaOreAndTunnelLock() {
        assertTrue(LaserDrillLock.lockable(AREA));
        assertTrue(LaserDrillLock.lockable(ORE));
        assertTrue(LaserDrillLock.lockable(TUNNEL));
        assertFalse(LaserDrillLock.lockable(VEIN), "Vein already sticks to its vein");
        assertEquals(Step.NONE, LaserDrillLock.step(Phase.OFF, VEIN, true, true, true, true));
        assertEquals(Step.UNLOCK, LaserDrillLock.step(Phase.ON, VEIN, true, true, true, true), "switched to Vein: let go");
    }

    @Test
    void sneakWhileFiringLocksOnABlock() {
        assertEquals(Step.LOCK, LaserDrillLock.step(Phase.OFF, TUNNEL, true, true, true, true));
        assertEquals(Step.LOCK, LaserDrillLock.step(Phase.OFF, AREA, true, true, true, true));
        assertEquals(Step.NONE, LaserDrillLock.step(Phase.OFF, AREA, true, false, true, true), "aimed at nothing: no box to lock");
        assertEquals(Step.NONE, LaserDrillLock.step(Phase.OFF, AREA, false, true, true, true), "not sneaking");
    }

    @Test
    void keptWhileSneakingWhereverTheAim() {
        assertEquals(Step.KEEP, LaserDrillLock.step(Phase.ON, TUNNEL, true, false, true, true), "looking at the sky keeps it");
        assertEquals(Step.KEEP, LaserDrillLock.step(Phase.ON, AREA, true, true, true, true));
    }

    @Test
    void lettingGoOfSneakUnlocks() {
        assertEquals(Step.UNLOCK, LaserDrillLock.step(Phase.ON, TUNNEL, false, true, true, true));
        assertEquals(Phase.OFF, LaserDrillLock.next(Phase.ON, Step.UNLOCK, false));
    }

    @Test
    void outOfRangeOrUnloadedDropsAndWaitsForSneakToBeLetGo() {
        assertEquals(Step.DROP, LaserDrillLock.step(Phase.ON, AREA, true, true, false, true), "too far");
        assertEquals(Step.DROP, LaserDrillLock.step(Phase.ON, AREA, true, true, true, false), "unloaded");
        Phase p = LaserDrillLock.next(Phase.ON, Step.DROP, true);
        assertEquals(Phase.DROPPED, p);
        assertEquals(Step.NONE, LaserDrillLock.step(p, AREA, true, true, true, true), "never jumps to a new box on its own");
        assertEquals(Phase.DROPPED, LaserDrillLock.next(p, Step.NONE, true));
        assertEquals(Phase.OFF, LaserDrillLock.next(p, LaserDrillLock.step(p, AREA, false, true, true, true), false), "sneak let go");
    }

    @Test
    void aWholeHold() {
        // fire, sneak, look away, walk off, let go, sneak again
        boolean[] sneak = {false, true, true, true, true, false, true};
        boolean[] aimed = {true, true, false, false, true, true, true};
        boolean[] inRange = {true, true, true, true, false, true, true};
        Step[] want = {Step.NONE, Step.LOCK, Step.KEEP, Step.KEEP, Step.DROP, Step.NONE, Step.LOCK};
        Phase phase = Phase.OFF;
        for (int t = 0; t < sneak.length; t++) {
            Step s = LaserDrillLock.step(phase, TUNNEL, sneak[t], aimed[t], inRange[t], true);
            assertEquals(want[t], s, "tick " + t);
            phase = LaserDrillLock.next(phase, s, sneak[t]);
        }
        assertEquals(Phase.ON, phase);
    }

    @Test
    void rangeIsToTheNearestPartOfTheBox() {
        int[] box = {0, 0, 0, 3, 3, 10};
        assertEquals(0, LaserDrillLock.distanceSq(1.5, 1.5, 5, box), 1e-9, "inside");
        assertEquals(4, LaserDrillLock.distanceSq(1.5, 1.5, -2, box), 1e-9, "two in front");
        assertEquals(25, LaserDrillLock.distanceSq(-3, 1, -4, box), 1e-9, "a corner: 3 and 4");
        assertTrue(LaserDrillLock.inRange(1.5, 1.5, -9, box, 8), "range 8 reaches 9 (one more for the beam's reach)");
        assertFalse(LaserDrillLock.inRange(1.5, 1.5, -9.5, box, 8));
    }

    @Test
    void lockedOutlineIsSolidAndPaler() {
        int c = LaserDrillLook.lockedOutline(0xFF0000);
        assertEquals(0xFF, c >>> 24, "solid");
        assertEquals(0xFF, c >> 16 & 0xFF);
        assertEquals(0x55, c >> 8 & 0xFF, "a third of the way to white");
        assertTrue((c >>> 24) > LaserDrillLook.outlineAlpha(true), "brighter than drilling");
    }
}
