package dev.restjack.draconicascension.chrono;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.chrono.ChronoGameTests.*;

/**
 * #559: the Chrono Crystal's list in a real world: each machine row runs at its own speed (Off, or any speed up to the
 * crystal's, never above the server cap) and the crystal pays for each at that speed; the All / Allow / Deny list; a
 * moved cube; and no stacking per block: a crystal that leaves a machine Off lets a slower one speed it up. Settings
 * go through the test hook the screen's packets use; no global config is changed.
 */
public final class ChronoRowGameTests {
    private ChronoRowGameTests() {}

    public static List<DAGameTests.Test> tests() {
        List<DAGameTests.Test> list = new ArrayList<>();
        list.add(new DAGameTests.Test("chrono_row_speed", DAGameTests.AIR_9x5x9, 200, ChronoRowGameTests::rowSpeed));
        list.add(new DAGameTests.Test("chrono_row_cap", DAGameTests.AIR_9x5x9, 200, ChronoRowGameTests::rowCap));
        list.add(new DAGameTests.Test("chrono_row_allow", DAGameTests.AIR_9x5x9, 200, ChronoRowGameTests::allowList));
        list.add(new DAGameTests.Test("chrono_row_moved_cube", DAGameTests.AIR_9x5x9, 200, ChronoRowGameTests::movedCube));
        list.add(new DAGameTests.Test("chrono_row_off_leaves_it", DAGameTests.AIR_9x5x9, 200, ChronoRowGameTests::offLeavesItToTheNext));
        return list;
    }

    private static BlockPos abs(GameTestHelper h, BlockPos rel) {
        return h.absolutePos(rel);
    }

    /** A Chaotic crystal: one furnace at 4x, one Off; it pays base x 1.5 x 4 a tick, only for the first. */
    static void rowSpeed(GameTestHelper h) {
        ChronoTile c = crystal(h, new BlockPos(4, 1, 4), 3, tuning());
        var a = furnace(h, new BlockPos(5, 1, 4));
        var b = furnace(h, new BlockPos(3, 1, 4));
        c.machineRowForTest(abs(h, new BlockPos(5, 1, 4)), 4, null);
        c.machineRowForTest(abs(h, new BlockPos(3, 1, 4)), ChronoLogic.SPEED_OFF, null);
        watch(h, List.of(a, b), List.of(c), (work, paid) -> {
            h.assertValueEqual(c.machinesForTest(), 1, "only the 4x furnace is sped up");
            h.assertValueEqual(work[0], (long) WINDOW * 4, "the first furnace runs 4x");
            h.assertValueEqual(work[1], (long) WINDOW, "the Off furnace runs at its own speed");
            h.assertValueEqual(paid[0], WINDOW * BASE * 3 * 4 / 2, "pays base x 1.5 x 4 a tick");
        });
    }

    /** A row set to 16x under a server cap of 4 runs at 4x. */
    static void rowCap(GameTestHelper h) {
        ChronoTile c = crystal(h, new BlockPos(4, 1, 4), 3, tuning().withCap(4));
        var a = furnace(h, new BlockPos(5, 1, 4));
        c.machineRowForTest(abs(h, new BlockPos(5, 1, 4)), 16, null);
        watch(h, List.of(a), List.of(c), (work, paid) -> {
            h.assertValueEqual(work[0], (long) WINDOW * 4, "never above the cap");
            h.assertValueEqual(c.machineSpeedsForTest().get(abs(h, new BlockPos(5, 1, 4)).asLong()), 4, "runs at the cap");
        });
    }

    /** Allow: only the ticked furnace is sped up. */
    static void allowList(GameTestHelper h) {
        ChronoTile c = crystal(h, new BlockPos(4, 1, 4), 1, tuning());
        var a = furnace(h, new BlockPos(5, 1, 4));
        var b = furnace(h, new BlockPos(3, 1, 4));
        c.listMode.set((byte) ChronoLogic.LIST_ALLOW);
        c.machineRowForTest(abs(h, new BlockPos(5, 1, 4)), ChronoLogic.SPEED_TOP, true);
        watch(h, List.of(a, b), List.of(c), (work, paid) -> {
            h.assertValueEqual(work[0], (long) WINDOW * 4, "the ticked furnace runs 4x");
            h.assertValueEqual(work[1], (long) WINDOW, "the unticked one is left alone");
        });
    }

    /** Radius 1 moved 3 east: the furnace 4 east is in the cube, the one next to the crystal is not. */
    static void movedCube(GameTestHelper h) {
        ChronoTile c = crystal(h, new BlockPos(1, 1, 4), 1, tuning());
        c.offX.set((byte) 3);
        ChronoIndex.changed();
        var far = furnace(h, new BlockPos(5, 1, 4));
        var near = furnace(h, new BlockPos(0, 1, 4));
        watch(h, List.of(far, near), List.of(c), (work, paid) -> {
            h.assertValueEqual(work[0], (long) WINDOW * 4, "the furnace in the moved cube runs 4x");
            h.assertValueEqual(work[1], (long) WINDOW, "the one beside the crystal is outside the cube now");
        });
    }

    /** A Chaotic crystal with the furnace Off leaves it to the Drake one in range, which speeds it up 2x. */
    static void offLeavesItToTheNext(GameTestHelper h) {
        ChronoTile chaotic = crystal(h, new BlockPos(3, 1, 4), 3, tuning());
        ChronoTile drake = crystal(h, new BlockPos(5, 1, 4), 0, tuning());
        var f = furnace(h, new BlockPos(4, 1, 4));
        chaotic.machineRowForTest(abs(h, new BlockPos(4, 1, 4)), ChronoLogic.SPEED_OFF, null);
        watch(h, List.of(f), List.of(chaotic, drake), (work, paid) -> {
            h.assertValueEqual(chaotic.machinesForTest(), 0, "the Chaotic one leaves it");
            h.assertValueEqual(drake.machinesForTest(), 1, "the Drake one has it");
            h.assertValueEqual(work[0], (long) WINDOW * 2, "it runs 2x, once (no stacking)");
        });
    }
}
