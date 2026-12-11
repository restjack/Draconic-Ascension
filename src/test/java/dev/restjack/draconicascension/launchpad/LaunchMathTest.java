package dev.restjack.draconicascension.launchpad;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #357: the Launch Pad maths: velocity from facing, angle and strength, the tier limits, redstone, cooldown and guard. */
class LaunchMathTest {
    private static final LaunchMath.Tuning U = LaunchMath.Tuning.DEFAULT;
    private static final double EPS = 1e-9;

    @Test
    void straightUpHasNoSidewaysPart() {
        double[] v = LaunchMath.velocity(0, -1, 0, 4);
        assertArrayEquals(new double[]{0, LaunchMath.speed(4), 0}, v, EPS);
    }

    @Test
    void velocityFollowsFacingAndAngle() {
        double s = LaunchMath.speed(6);
        // east (+x) at 45 degrees: equal up and sideways parts, nothing on z
        double[] east = LaunchMath.velocity(1, 0, 3, 6);
        assertEquals(s * Math.sqrt(0.5), east[0], EPS);
        assertEquals(s * Math.sqrt(0.5), east[1], EPS);
        assertEquals(0, east[2], EPS);
        // north (-z) at 30 degrees: half the speed up, the rest forward
        double[] north = LaunchMath.velocity(0, -1, 4, 6);
        assertEquals(0, north[0], EPS);
        assertEquals(s * 0.5, north[1], EPS);
        assertEquals(-s * Math.cos(Math.toRadians(30)), north[2], EPS);
        // the length is the step's speed at every angle
        for (int a = 0; a < LaunchMath.ANGLES.length; a++) {
            double[] v = LaunchMath.velocity(0, 1, a, 6);
            assertEquals(s, Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]), EPS, "angle " + a);
        }
    }

    @Test
    void flatterAnglesThrowFartherAndLower() {
        double lastHeight = Double.MAX_VALUE;
        for (int a = 0; a < LaunchMath.ANGLES.length; a++) {
            double h = LaunchMath.flight(a, 8)[0];
            assertTrue(h < lastHeight, "angle " + LaunchMath.degrees(a) + " is lower than the one before");
            lastHeight = h;
        }
        assertEquals(0, LaunchMath.flight(0, 8)[1], EPS, "straight up lands where it started");
        assertTrue(LaunchMath.flight(4, 8)[1] > LaunchMath.flight(1, 8)[1], "30 degrees goes farther than 75");
    }

    @Test
    void speedGrowsWithStepAndIsCapped() {
        assertEquals(0.7, LaunchMath.speed(1), EPS);
        assertEquals(3.4, LaunchMath.speed(10), EPS);
        for (int s = 2; s <= 11; s++) assertTrue(LaunchMath.speed(s) > LaunchMath.speed(s - 1), "step " + s);
        assertEquals(LaunchMath.SPEED_CAP, LaunchMath.speed(LaunchMath.MAX_STEPS), EPS);
    }

    @Test
    void tiersRaiseStepsAndRange() {
        assertArrayEquals(new int[]{4, 6, 8, 10}, new int[]{LaunchMath.steps(U, 0), LaunchMath.steps(U, 1), LaunchMath.steps(U, 2), LaunchMath.steps(U, 3)});
        for (int t = 1; t < LaunchMath.TIERS; t++) {
            assertTrue(LaunchMath.maxSpeed(U, t) > LaunchMath.maxSpeed(U, t - 1), "tier " + t + " is faster");
            assertTrue(LaunchMath.flight(3, LaunchMath.steps(U, t))[1] > LaunchMath.flight(3, LaunchMath.steps(U, t - 1))[1], "tier " + t + " throws farther");
            assertTrue(LaunchMath.cost(U, t, false) > LaunchMath.cost(U, t - 1, false), "tier " + t + " costs more a launch");
            assertTrue(LaunchMath.buffer(U, t) > LaunchMath.buffer(U, t - 1), "tier " + t + " holds more");
        }
        // the Drake pad straight up at its top step: about 14 blocks (the guide's table)
        assertEquals(14, Math.round(LaunchMath.flight(0, 4)[0]));
        assertEquals(49, Math.round(LaunchMath.flight(0, 10)[0]));
        assertEquals(0, LaunchMath.cost(U, 3, true), "Creative pays nothing");
        // out-of-range tiers and steps are held in range
        assertEquals(LaunchMath.steps(U, 3), LaunchMath.steps(U, 9));
        assertEquals(1, LaunchMath.steps(new LaunchMath.Tuning(new int[]{0, 0, 0, 0}, U.cost(), U.buffer(), false, 200, 10), 0));
    }

    @Test
    void clicksCycleStepAndAngle() {
        assertEquals(2, LaunchMath.nextStep(1, 4));
        assertEquals(1, LaunchMath.nextStep(4, 4), "wraps after the top step");
        assertEquals(1, LaunchMath.nextStep(9, 4), "a step above a lowered tier wraps too");
        assertEquals(4, LaunchMath.clampStep(9, 4));
        for (int a = 0; a < LaunchMath.ANGLES.length - 1; a++) assertEquals(a + 1, LaunchMath.nextAngle(a));
        assertEquals(0, LaunchMath.nextAngle(LaunchMath.ANGLES.length - 1), "wraps back to straight up");
        assertEquals(90, LaunchMath.degrees(0));
        assertEquals(60, LaunchMath.degrees(LaunchMath.DEFAULT_ANGLE));
    }

    @Test
    void redstoneMapsSignalToSteps() {
        for (int steps : new int[]{1, 4, 6, 8, 10, 15}) {
            assertEquals(0, LaunchMath.redstoneStep(0, steps), "no signal: the set step");
            assertEquals(1, LaunchMath.redstoneStep(1, steps), "signal 1 is step 1 (" + steps + " steps)");
            assertEquals(steps, LaunchMath.redstoneStep(15, steps), "signal 15 is the top step (" + steps + " steps)");
            int last = 0;
            for (int s = 1; s <= 15; s++) {
                int r = LaunchMath.redstoneStep(s, steps);
                assertTrue(r >= last && r >= 1 && r <= steps, "signal " + s + " gives step " + r);
                last = r;
            }
        }
        assertEquals(15, LaunchMath.redstoneStep(20, 15), "over 15 counts as 15");
        assertEquals(3, LaunchMath.redstoneStep(8, 4), "signal 8 of 4 steps (rounded up)");
        assertEquals(6, LaunchMath.redstoneStep(8, 10), "signal 8 of 10 steps (rounded up)");
        assertEquals(3, LaunchMath.effectiveStep(3, 0, 6), "no signal: the clicked step");
        assertEquals(6, LaunchMath.effectiveStep(1, 15, 6), "a signal wins over the click");
    }

    @Test
    void cooldownAndGuard() {
        assertFalse(LaunchMath.coolingDown(100, Long.MIN_VALUE, 10), "never launched");
        assertTrue(LaunchMath.coolingDown(100, 100, 10), "the same tick");
        assertTrue(LaunchMath.coolingDown(109, 100, 10));
        assertFalse(LaunchMath.coolingDown(110, 100, 10), "free again after the cooldown");
        long until = LaunchMath.guardUntil(1000, 200);
        assertEquals(1200, until);
        assertTrue(LaunchMath.guarded(1000, until));
        assertTrue(LaunchMath.guarded(1200, until));
        assertFalse(LaunchMath.guarded(1201, until), "the guard runs out");
        assertFalse(LaunchMath.guarded(0, Long.MIN_VALUE), "no guard");
    }
}
