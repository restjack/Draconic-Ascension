package dev.restjack.draconicascension.chrono;

import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.restjack.draconicascension.chrono.ChronoLogic.*;
import static org.junit.jupiter.api.Assertions.*;

/** #512: the Chrono Crystal's rules with no game: the power formula, the cap, no stacking, the state order, the blocked list. */
class ChronoLogicTest {
    private static final Tuning U = Tuning.DEFAULT;

    @Test
    void tierNumbersAsDecided() {
        assertArrayEquals(new int[]{2, 4, 8, 16}, MULTIPLIER);
        assertArrayEquals(new int[]{3, 4, 5, 6}, U.radius());
        assertEquals(6, U.creativeRadius());
        assertEquals(8, U.baseCost());
        assertEquals(16, U.maxMultiplier());
        for (int t = 0; t < TIERS; t++) assertEquals(MULTIPLIER[t], multiplier(U, t, false));
        assertEquals(16, multiplier(U, 0, true), "Creative runs at the cap");
    }

    @Test
    void powerIsThreeTimesBaseAt2xAndDoublesWithEachDoubling() {
        // the owner: "per 2x speed each time cost is 3x power cost so that a 4x would cost 6x power"
        assertEquals(3, costPerBlock(1, 2));
        assertEquals(6, costPerBlock(1, 4));
        assertEquals(12, costPerBlock(1, 8));
        assertEquals(24, costPerBlock(1, 16));
        assertEquals(24 * 8, costPerBlock(U.baseCost(), 16));
        assertEquals(30 * 7, cost(10, 2, 7), "per block times the blocks");
        assertEquals(0, cost(10, 4, 0));
        assertEquals(0, cost(0, 4, 5), "a base of 0 makes it free");
        assertEquals(5, cost(1, 3, 1), "an odd multiplier from a low cap rounds up: 4.5 -> 5");
        assertEquals(Long.MAX_VALUE, cost(Long.MAX_VALUE / 2, 16, 10), "saturates, never wraps");
    }

    @Test
    void aCrystalThatRanDryRestartsWithASecondOfPower() {
        // #512 follow-up: no flicker at the edge of its power
        assertEquals(20, RESTART_TICKS);
        assertEquals(20 * 30, restartNeed(30));
        assertEquals(0, restartNeed(0));
        assertEquals(Long.MAX_VALUE, restartNeed(Long.MAX_VALUE / 3), "saturates, never wraps");
        assertEquals(NO_POWER, decide(true, true, true, 1, false, 30 * 19, restartNeed(30)));
        assertEquals(RUNNING, decide(true, true, true, 1, false, 30 * 20, restartNeed(30)));
    }

    @Test
    void theCapLimitsEveryTier() {
        Tuning capped = U.withCap(4);
        assertEquals(2, multiplier(capped, 0, false));
        assertEquals(4, multiplier(capped, 1, false));
        assertEquals(4, multiplier(capped, 3, false));
        assertEquals(4, multiplier(capped, 0, true));
        assertEquals(64, multiplier(U.withCap(64), 0, true), "Creative follows a raised cap");
        assertEquals(16, multiplier(U.withCap(64), 3, false), "a tier never goes above its own speed");
        assertEquals(1, multiplier(U.withCap(0), 3, false), "a cap below 1 counts as 1");
    }

    @Test
    void radiusAndCube() {
        assertEquals(3, radiusMax(U, 0, false));
        assertEquals(6, radiusMax(U, 3, false));
        assertEquals(6, radiusMax(U, 0, true));
        assertTrue(inRange(3, 3, -3, 0));
        assertFalse(inRange(3, 4, 0, 0));
        assertFalse(inRange(3, 0, 0, -4));
    }

    @Test
    void noStackingHighestWinsAndTiesAreStable() {
        assertTrue(beats(16, 100, 2, 5));
        assertFalse(beats(2, 5, 16, 100));
        assertTrue(beats(4, 5, 4, 100), "same speed: the lower position wins");
        assertFalse(beats(4, 100, 4, 5));
        assertFalse(beats(4, 5, 4, 5), "never beats itself");
    }

    @Test
    void stateOrder() {
        assertEquals(DISABLED, decide(false, true, true, 5, false, 1000, 10));
        assertEquals(OFF, decide(true, false, true, 5, false, 1000, 10));
        assertEquals(REDSTONE, decide(true, true, false, 5, false, 1000, 10));
        assertEquals(IDLE, decide(true, true, true, 0, false, 0, 0));
        assertEquals(NO_POWER, decide(true, true, true, 5, false, 9, 10));
        assertEquals(RUNNING, decide(true, true, true, 5, false, 10, 10));
        assertEquals(RUNNING, decide(true, true, true, 5, true, 0, 0), "Creative needs no power");
        assertEquals(15, comparator(RUNNING));
        assertEquals(0, comparator(NO_POWER));
    }

    @Test
    void modes() {
        assertTrue(machines(MODE_MACHINES) && !growth(MODE_MACHINES));
        assertTrue(growth(MODE_GROWTH) && !machines(MODE_GROWTH));
        assertTrue(machines(MODE_BOTH) && growth(MODE_BOTH));
        assertEquals(MODE_BOTH, mode(99));
        assertEquals(MODE_MACHINES, mode(-1));
    }

    @Test
    void randomTicksMatchTheMultiplier() {
        // vanilla: 3 / 4096 a block a tick; at 4x the crystal adds 3 times that
        assertEquals(4096 * 3.0 * 3 / 4096, extraRandomTicks(4096, 4, 3), 1e-9);
        assertEquals(0, extraRandomTicks(100, 1, 3));
        assertEquals(0, extraRandomTicks(100, 4, 0), "randomTickSpeed 0: no growth anywhere");
    }

    @Test
    void blockedListByIdAndMod() {
        List<String> l = List.of("minecraft:spawner", "@torcherino", "#minecraft:logs", " ");
        assertTrue(listedById(l, "minecraft:spawner"));
        assertTrue(listedById(l, "torcherino:torcherino"));
        assertFalse(listedById(l, "minecraft:furnace"));
        assertFalse(listedById(l, "minecraft:logs"), "tags are checked against the block, not the id");
        assertFalse(listedById(l, "torcherinox:thing"));
    }

    /** #559: a row's speed: the top speed by default, Off, or its own, never above the crystal's (so the cap). */
    @Test
    void rowSpeeds() {
        assertEquals(16, speed(SPEED_TOP, 16));
        assertEquals(1, speed(SPEED_OFF, 16));
        assertEquals(4, speed(4, 16));
        assertEquals(4, speed(16, 4), "never above the crystal's speed");
        assertEquals(SPEED_TOP, setting(16, 16), "the top speed is saved as the default");
        assertEquals(SPEED_OFF, setting(1, 16));
        assertEquals(8, setting(8, 16));
        assertArrayEquals(new int[]{1, 2, 4, 8, 16}, speedSteps(16));
        assertArrayEquals(new int[]{1, 2, 4, 8, 12}, speedSteps(12), "a cap that is not a power of two is the last step");
        assertArrayEquals(new int[]{1}, speedSteps(1));
        assertEquals(SPEED_OFF, stepSpeed(SPEED_TOP, 16, 1), "faster from the top wraps to Off");
        assertEquals(2, stepSpeed(SPEED_OFF, 16, 1));
        assertEquals(8, stepSpeed(SPEED_TOP, 16, -1));
        assertEquals(SPEED_TOP, stepSpeed(SPEED_OFF, 16, -1));
    }

    /** #559: All / Allow / Deny. */
    @Test
    void listModes() {
        assertTrue(allowed(LIST_ALL, false));
        assertTrue(allowed(LIST_ALLOW, true));
        assertFalse(allowed(LIST_ALLOW, false));
        assertFalse(allowed(LIST_DENY, true));
        assertTrue(allowed(LIST_DENY, false));
        assertEquals(LIST_DENY, listMode(9));
    }

    /** #559: the cube from a radius and an offset per axis, and when two crystals' cubes meet. */
    @Test
    void movedCube() {
        int[] b = box(new int[]{1, 0, 2}, new int[]{3, 0, -1});
        assertArrayEquals(new int[]{2, 0, -3, 4, 0, 1}, b);
        assertTrue(inBox(b, 4, 0, 1));
        assertFalse(inBox(b, 1, 0, 0));
        assertFalse(inBox(b, 3, 1, 0));
        int[] one = box(new int[]{1, 1, 1}, new int[]{0, 0, 0});
        assertTrue(boxesMeet(one, 0, 0, 0, one, 2, 0, 0), "touching cubes share a block");
        assertFalse(boxesMeet(one, 0, 0, 0, one, 3, 0, 0));
        assertEquals(radiusMax(Tuning.DEFAULT, 2, false), offsetMax(Tuning.DEFAULT, 2, false), "the cube moves by up to the radius limit");
    }

    /** #587: a sped-up block's normal and extra draw from the measured one; the server switch for DA blocks. */
    @Test
    void blockDrawAndDaSwitch() {
        assertEquals(32_400, normalDraw(518_400, 16));
        assertEquals(486_000, extraDraw(518_400, 16));
        assertEquals(500, normalDraw(500, 1), "not sped up: the measured draw is its normal one");
        assertEquals(0, extraDraw(500, 1));
        assertEquals(-1, normalDraw(-1, 16), "not known stays not known");
        assertEquals(0, extraDraw(-1, 16));
        assertTrue(Tuning.DEFAULT.daBlocks(), "DA blocks can be sped up by default");
        assertFalse(Tuning.DEFAULT.withDaBlocks(false).daBlocks());
        assertTrue(daStopped(false, "draconicascension:chaotic_quarry_controller"));
        assertFalse(daStopped(true, "draconicascension:chaotic_quarry_controller"));
        assertFalse(daStopped(false, "minecraft:furnace"));
        assertEquals("tip.not.server", notKey(NOT_SERVER));
        assertEquals("tip.not.server", notKey(99), "an unknown reason reads as blocked by the server");
        assertEquals("tip.not.growth", notKey(NOT_GROWTH));
    }
}
