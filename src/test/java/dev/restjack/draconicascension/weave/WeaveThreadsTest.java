package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.weave.WeaveThreads.Block;
import dev.restjack.draconicascension.weave.WeaveThreads.End;
import dev.restjack.draconicascension.weave.WeaveThreads.Used;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.restjack.draconicascension.weave.WeaveSides.*;
import static org.junit.jupiter.api.Assertions.*;

/** #189: a new thread's smart default, its colour, its speed cap and how old cards turn into threads. */
class WeaveThreadsTest {
    private static final Block FURNACE = new Block(true, true, false, 0), CHEST = new Block(false, true, false, 0),
            TANK = new Block(false, false, true, 0), LEVER = new Block(false, false, false, 1), LAMP = new Block(false, false, false, 2),
            STONE = new Block(false, false, false, 0);
    private static final int DOWN = 0, UP = 1, NORTH = 2, EAST = 5;
    private static final int RED = 14, BLUE = 11, GREEN = 13, FREE = 4;

    @Test
    void furnaceFacesFollowTheFurnace() {
        assertEquals(new End(ITEMS, OUT, false), WeaveThreads.smart(FURNACE, UP), "top: its input");
        assertEquals(new End(ITEMS, IN, false), WeaveThreads.smart(FURNACE, DOWN), "bottom: takes the output");
        assertEquals(new End(ITEMS, OUT, true), WeaveThreads.smart(FURNACE, NORTH), "side: fuel");
        assertEquals(new End(ITEMS, OUT, true), WeaveThreads.smart(FURNACE, EAST));
    }

    @Test
    void otherBlocksGetOneEnd() {
        assertEquals(new End(ITEMS, IN, false), WeaveThreads.smart(CHEST, UP));
        assertEquals(new End(FLUIDS, OUT, false), WeaveThreads.smart(TANK, NORTH));
        assertEquals(new End(REDSTONE, IN, false), WeaveThreads.smart(LEVER, NORTH));
        assertSame(WeaveThreads.NEEDS_POWER, WeaveThreads.smart(LAMP, NORTH), "a thread can't give power");
        assertSame(WeaveThreads.NOTHING, WeaveThreads.smart(STONE, NORTH));
        assertEquals(new End(ITEMS, IN, false), WeaveThreads.smart(new Block(false, true, true, 1), NORTH), "items come first");
    }

    @Test
    void sameBlockAndFaceKeepsItsColour() {
        List<Used> used = List.of(new Used("block.minecraft.furnace", WeaveThreads.TOP, true, ITEMS, OUT, RED));
        End top = WeaveThreads.smart(FURNACE, UP);
        assertEquals(RED, WeaveThreads.colour("block.minecraft.furnace", UP, top, used, c -> true, FREE), "a row of furnaces shares one colour");
        End bottom = WeaveThreads.smart(FURNACE, DOWN);
        assertEquals(FREE, WeaveThreads.colour("block.minecraft.furnace", DOWN, bottom, used, c -> true, FREE),
                "a furnace's bottom never takes its top's colour");
        assertEquals(FREE, WeaveThreads.colour("block.minecraft.blast_furnace", UP, top, used, c -> true, FREE), "another block: no reuse");
    }

    @Test
    void oppositeEndOnAnotherBlockSharesItsColour() {
        List<Used> used = List.of(new Used("block.minecraft.furnace", WeaveThreads.BOTTOM, true, ITEMS, IN, BLUE),
                new Used("", WeaveThreads.SIDE, false, FLUIDS, IN, GREEN));
        End chestOut = new End(ITEMS, OUT, false);
        assertEquals(BLUE, WeaveThreads.colour("block.minecraft.chest", NORTH, chestOut, used, c -> true, FREE), "furnace output into the chest");
        assertEquals(GREEN, WeaveThreads.colour("block.minecraft.cauldron", UP, new End(FLUIDS, OUT, false), used, c -> true, FREE),
                "a side's end counts too");
        assertEquals(FREE, WeaveThreads.colour("block.minecraft.chest", NORTH, new End(ITEMS, OUT, true), used, c -> true, FREE),
                "a fuel thread gets its own colour");
        assertEquals(FREE, WeaveThreads.colour("block.minecraft.chest", NORTH, chestOut, used, c -> c != BLUE, FREE), "colours above the tier are skipped");
    }

    @Test
    void threadsNeverGoFasterThanTheCap() {
        assertEquals(HALF, WeaveThreads.speed(MAX, HALF));
        assertEquals(QUARTER, WeaveThreads.speed(QUARTER, HALF));
        assertEquals(MAX, WeaveThreads.speed(MAX, MAX));
        assertEquals(SLOW, WeaveThreads.speed(99, HALF), "bad saved speed clamps");
    }

    @Test
    void redstoneThreadsOnlyRead() {
        assertTrue(WeaveThreads.modeAllowed(REDSTONE, OFF));
        assertTrue(WeaveThreads.modeAllowed(REDSTONE, MODE_IN));
        assertFalse(WeaveThreads.modeAllowed(REDSTONE, MODE_OUT));
        assertFalse(WeaveThreads.modeAllowed(REDSTONE, BOTH));
        assertTrue(WeaveThreads.modeAllowed(ITEMS, BOTH));
        assertTrue(WeaveThreads.modeAllowed(FLUIDS, MODE_OUT));
    }

    @Test
    void scrollStepsTheMode() {
        assertEquals(MODE_IN, WeaveThreads.scrollMode(ITEMS, OFF, 1));
        assertEquals(MODE_OUT, WeaveThreads.scrollMode(ITEMS, MODE_IN, 1));
        assertEquals(OFF, WeaveThreads.scrollMode(ITEMS, MODE_OUT, 1));
        assertEquals(MODE_OUT, WeaveThreads.scrollMode(ITEMS, OFF, -1));
        assertEquals(OFF, WeaveThreads.scrollMode(ITEMS, BOTH, 1));
        assertEquals(MODE_IN, WeaveThreads.scrollMode(ITEMS, BOTH, -1));
        assertEquals(MODE_IN, WeaveThreads.scrollMode(REDSTONE, OFF, 1));
        assertEquals(OFF, WeaveThreads.scrollMode(REDSTONE, MODE_IN, 1));
        assertEquals(MODE_IN, WeaveThreads.scrollMode(REDSTONE, OFF, -1));
    }

    @Test
    void oldCardsBecomeThreadEnds() {
        assertArrayEquals(new int[]{REDSTONE, IN}, WeaveThreads.cardEnd(WeaveCard.REDSTONE, WeaveLogic.OUT), "a wireless card only read");
        assertArrayEquals(new int[]{ITEMS, IN}, WeaveThreads.cardEnd(WeaveCard.ITEM, WeaveLogic.IN));
        assertArrayEquals(new int[]{ITEMS, OUT}, WeaveThreads.cardEnd(WeaveCard.ITEM, WeaveLogic.OUT));
        assertArrayEquals(new int[]{FLUIDS, OUT}, WeaveThreads.cardEnd(WeaveCard.FLUID, WeaveLogic.STOCK), "Stock stays on the Out end");
        assertArrayEquals(new int[]{FLUIDS, IN}, WeaveThreads.cardEnd(WeaveCard.FLUID, WeaveLogic.IN));
    }

    @Test
    void faceKinds() {
        assertEquals(WeaveThreads.BOTTOM, WeaveThreads.faceKind(DOWN));
        assertEquals(WeaveThreads.TOP, WeaveThreads.faceKind(UP));
        for (int f = 2; f < 6; f++) assertEquals(WeaveThreads.SIDE, WeaveThreads.faceKind(f));
    }

    /** #192: the protection check runs on the slow timer, or soon after a Ward Crystal changed, but never twice in a second. */
    @Test
    void protectionCheckTimer() {
        // the timer
        assertFalse(WeaveThreads.checkDue(99, 100, 0, 5, 5));
        assertTrue(WeaveThreads.checkDue(100, 100, 0, 5, 5));
        // a ward changed: at once when the last check was a second ago or more ...
        assertTrue(WeaveThreads.checkDue(50, 100, 30, 5, 6));
        // ... else wait for that second to pass
        assertFalse(WeaveThreads.checkDue(40, 100, 30, 5, 6));
        assertTrue(WeaveThreads.checkDue(30 + WeaveThreads.WARD_GAP, 100, 30, 5, 6));
    }

    @Test
    void firstCheckIsWithinASecondAndSpread() {
        for (long seed : new long[]{0, 7, -3, Long.MIN_VALUE, Long.MAX_VALUE}) {
            long at = WeaveThreads.firstCheck(1000, seed);
            assertTrue(at >= 1000 && at < 1000 + WeaveThreads.WARD_GAP, "seed " + seed + ": " + at);
        }
        assertNotEquals(WeaveThreads.firstCheck(0, 1), WeaveThreads.firstCheck(0, 2));
    }

    @Test
    void checkSecondsAsTicks() {
        assertEquals(100, WeaveThreads.checkTicks(5));
        assertEquals(20, WeaveThreads.checkTicks(0));
    }
}
