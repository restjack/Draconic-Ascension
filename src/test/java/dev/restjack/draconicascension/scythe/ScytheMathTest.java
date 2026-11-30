package dev.restjack.draconicascension.scythe;

import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.scythe.ScytheMath.*;
import static org.junit.jupiter.api.Assertions.*;

class ScytheMathTest {
    private static final double E = 1e-9;

    @Test
    void arcsAreTheDecidedOnes() {
        assertArrayEquals(new double[]{90, 120, 160, 213}, ARC, E);
    }

    @Test
    void eachTierIsAThirdBigger() {
        for (int t = 1; t < 4; t++) {
            assertEquals(ARC[t - 1] * 4 / 3, ARC[t], 0.5, "arc " + t);
            assertEquals(RADIUS[t - 1] * 4 / 3, RADIUS[t], 0.02, "radius " + t);
            assertEquals(thirdBigger(RADIUS[0], t), RADIUS[t], 0.01, "radius " + t + " vs the exact rule");
        }
        assertEquals(3.0, RADIUS[0], E);
    }

    @Test
    void shownStatsWithDraconicDefaults() {
        double[] tierDamage = {1.125, 1.25, 1.75, 2.5}, tierSwing = {1.125, 1.25, 1.5, 2.0};
        double[] damage = {9, 10, 14, 20}, swing = {1.125, 1.25, 1.5, 2.0};
        for (int t = 0; t < 4; t++) {
            assertEquals(damage[t], shown(tierDamage[t], DAMAGE_MULTIPLIER), E);
            assertEquals(swing[t], shown(tierSwing[t], SWING_MULTIPLIER), E);
            // more per hit than Draconic's sword (x7), slower than it (x1.6)
            assertTrue(shown(tierDamage[t], DAMAGE_MULTIPLIER) > tierDamage[t] * 7);
            assertTrue(shown(tierSwing[t], SWING_MULTIPLIER) < tierSwing[t] * 1.6);
        }
    }

    @Test
    void angleFollowsMinecraftYaw() {
        assertEquals(0, angleOff(0, 0, 1), 1e-6);      // yaw 0 looks south (+Z)
        assertEquals(180, angleOff(0, 0, -1), 1e-6);   // straight behind
        assertEquals(90, angleOff(0, 1, 0), 1e-6);     // east is to the side
        assertEquals(0, angleOff(90, -1, 0), 1e-6);    // yaw 90 looks west (-X)
        assertEquals(0, angleOff(-90, 1, 0), 1e-6);    // yaw -90 looks east
        assertEquals(45, angleOff(0, 1, 1), 1e-6);
        assertEquals(45, angleOff(360, -1, 1), 1e-6);  // yaw wraps
    }

    @Test
    void sweepArcEdges() {
        // Drake: 90 degrees, 3 blocks. A thin target 2 blocks out, at 44 and 46 degrees off the look line
        assertTrue(inSweep(2 * Math.sin(Math.toRadians(44)), 2 * Math.cos(Math.toRadians(44)), 0, 0, 90, 3));
        assertFalse(inSweep(2 * Math.sin(Math.toRadians(46)), 2 * Math.cos(Math.toRadians(46)), 0, 0, 90, 3));
        // Chaotic: 213 degrees reaches a little behind the shoulder (106.5 each side)
        assertTrue(inSweep(2 * Math.sin(Math.toRadians(105)), 2 * Math.cos(Math.toRadians(105)), 0, 0, 213, 7.11));
        assertFalse(inSweep(0, -2, 0, 0, 213, 7.11)); // straight behind: never
        // a full circle takes everything
        assertTrue(inSweep(0, -2, 0, 0, 360, 3));
    }

    @Test
    void sweepRadiusCountsTheTargetsWidth() {
        assertTrue(inSweep(0, 3.0, 0, 0, 90, 3));
        assertFalse(inSweep(0, 3.31, 0, 0, 90, 3));
        assertTrue(inSweep(0, 3.29, 0.3, 0, 90, 3)); // its near edge is inside
        // a wide target just outside the arc still counts if its side reaches in
        double off = Math.toRadians(50);
        assertFalse(inSweep(2 * Math.sin(off), 2 * Math.cos(off), 0, 0, 90, 3));
        assertTrue(inSweep(2 * Math.sin(off), 2 * Math.cos(off), 0.7, 0, 90, 3));
    }

    @Test
    void targetOnTopOfThePlayerIsIn() {
        assertTrue(inSweep(0, -0.2, 0.3, 0, 90, 3));
        assertTrue(inSweep(0, 0, 0, 0, 90, 3));
    }

    @Test
    void zeroRadiusOrArcSweepsNothing() {
        assertFalse(inSweep(0, 1, 0.3, 0, 90, 0));
        assertFalse(inSweep(0, 1, 0.3, 0, 0, 3));
    }

    @Test
    void heightReach() {
        // player box 64..65.8, reach 1.5
        assertTrue(inHeight(64, 66, 64, 65.8, 1.5));
        assertTrue(inHeight(67.2, 69, 64, 65.8, 1.5));
        assertFalse(inHeight(67.4, 69, 64, 65.8, 1.5));
        assertTrue(inHeight(61, 62.6, 64, 65.8, 1.5));
        assertFalse(inHeight(61, 62.4, 64, 65.8, 1.5));
    }

    @Test
    void sweepDamageScalesWithCharge() {
        assertEquals(10, sweepDamage(10, 1, 1), E);
        assertEquals(5, sweepDamage(10, 0.5, 1), E);
        assertEquals(2, sweepDamage(10, 1, 0), E);
        assertEquals(10 * (0.2 + 0.81 * 0.8), sweepDamage(10, 1, 0.9), E);
        assertEquals(10, sweepDamage(10, 1, 3), E); // charge is clamped
        assertEquals(0, sweepDamage(-5, 1, 1), E);
    }

    @Test
    void radiusSliderIsCapped() {
        assertEquals(4, effectiveRadius(4, 9), E);
        assertEquals(2.5, effectiveRadius(4, 2.5), E);
        assertEquals(0, effectiveRadius(4, -1), E);
        assertEquals(4, effectiveRadius(4, Double.NaN), E);
    }

    @Test
    void lootingDoesNotStack() {
        assertArrayEquals(new int[]{1, 2, 3, 4}, LOOTING);
        assertEquals(3, looting(3, 2));
        assertEquals(4, looting(3, 4));
        assertEquals(0, looting(0, 0));
        assertEquals(2, looting(2, -1));
    }

    private static Target mob() {
        return new Target(false, false, false, false, false, false, false, false, false, false, false);
    }

    @Test
    void whoMayBeHit() {
        Rules r = Rules.DEFAULT;
        assertTrue(mayHit(mob(), r));
        assertFalse(mayHit(new Target(true, false, false, false, false, false, true, false, false, false, false), r), "self");
        assertFalse(mayHit(new Target(false, true, false, false, false, false, false, false, false, false, false), r), "clicked: vanilla hits it");
        assertFalse(mayHit(new Target(false, false, true, false, false, false, false, false, false, false, false), r), "ally");
        assertFalse(mayHit(new Target(false, false, false, true, false, false, false, false, false, false, false), r), "own mount");
        assertFalse(mayHit(new Target(false, false, false, false, true, false, false, false, false, false, false), r), "dead / invulnerable");
        assertFalse(mayHit(new Target(false, false, false, false, false, true, false, false, false, false, false), r), "armour stand");
        Target pet = new Target(false, false, false, false, false, false, false, false, true, false, false);
        Target villager = new Target(false, false, false, false, false, false, false, false, false, true, false);
        Target named = new Target(false, false, false, false, false, false, false, false, false, false, true);
        Target pvpPlayer = new Target(false, false, false, false, false, false, true, true, false, false, false);
        Target safePlayer = new Target(false, false, false, false, false, false, true, false, false, false, false);
        assertFalse(mayHit(pet, r));
        assertFalse(mayHit(villager, r));
        assertFalse(mayHit(named, r));
        assertFalse(mayHit(pvpPlayer, r));
        Rules open = new Rules(false, false, false, false);
        assertTrue(mayHit(pet, open));
        assertTrue(mayHit(villager, open));
        assertTrue(mayHit(named, open));
        assertTrue(mayHit(pvpPlayer, open));
        assertFalse(mayHit(safePlayer, open), "players only where PvP allows");
        // a switch only frees its own group
        assertFalse(mayHit(pet, new Rules(true, true, false, false)));
        assertTrue(mayHit(villager, new Rules(true, true, false, false)));
    }
}
