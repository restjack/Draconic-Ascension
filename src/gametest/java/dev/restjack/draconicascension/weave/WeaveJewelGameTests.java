package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.ui.RedstoneControl;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import java.util.List;

/**
 * #565: the Weave I/O's channel jewels. A colour a side, thread or link uses sets its "use" bit; items moving on it set
 * its traffic bit, which clears again within a second (plus one throttle step) after the last move; a stopped I/O
 * sends the grey (off) bit.
 */
public final class WeaveJewelGameTests {
    private WeaveJewelGameTests() {}

    private static final int BLUE = DyeColor.BLUE.getId(), RED = DyeColor.RED.getId();

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("weave_jewel_use_and_traffic", DAGameTests.AIR_9x5x9, 300, WeaveJewelGameTests::useAndTraffic),
                new DAGameTests.Test("weave_jewel_grey_when_stopped", DAGameTests.AIR_9x5x9, 100, WeaveJewelGameTests::stopped));
    }

    private static boolean bit(int mask, int dye) {
        return (mask >> dye & 1) != 0;
    }

    /**
     * Chest -> I/O A (In, blue) -- I/O C (nothing of its own) -- I/O B (Out, blue) -> chest. A and B use blue on a
     * side; C sees blue on its links. One cobblestone goes across: A's and B's traffic bits come on, and are off again
     * once the window has passed; C never has traffic of its own. Red is used by none.
     */
    static void useAndTraffic(GameTestHelper h) {
        BlockPos from = new BlockPos(1, 2, 4), to = new BlockPos(7, 2, 4);
        h.setBlock(from, Blocks.CHEST);
        h.setBlock(to, Blocks.CHEST);
        WeaveTile a = WeaveGameTests.place(h, true, 0, new BlockPos(1, 1, 4));
        WeaveTile c = WeaveGameTests.place(h, true, 0, new BlockPos(4, 1, 4));
        WeaveTile b = WeaveGameTests.place(h, true, 0, new BlockPos(7, 1, 4));
        a.test().moverForTest(false, h.absolutePos(from), Direction.DOWN, BLUE, WeaveCard.Flow.DEFAULT);
        b.test().moverForTest(false, h.absolutePos(to), Direction.DOWN, BLUE, WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.OUT));
        a.test().linkForTest(c);
        c.test().linkForTest(b);
        long[] lastMove = {-1};
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(bit(a.jewelUse(), BLUE) && bit(b.jewelUse(), BLUE), "side colour not in use: " + a.jewelUse() + " / " + b.jewelUse());
                    h.assertTrue(bit(c.jewelUse(), BLUE), "link colour not in use on the middle I/O: " + c.jewelUse());
                })
                .thenExecute(() -> {
                    for (WeaveTile t : new WeaveTile[]{a, b, c}) {
                        h.assertFalse(bit(t.jewelUse(), RED), "red in use: " + t.jewelUse());
                        h.assertFalse((t.jewelUse() & WeaveJewels.OFF) != 0, "off while running");
                    }
                    h.assertTrue(a.jewelTraffic() == 0 && b.jewelTraffic() == 0, "traffic before anything moved");
                    h.getBlockEntity(from, ChestBlockEntity.class).setItem(0, new ItemStack(Items.COBBLESTONE, 1));
                })
                .thenWaitUntil(() -> {
                    h.assertTrue(WeaveFlowGameTests.count(h, to, Items.COBBLESTONE) == 1, "cobblestone not across yet");
                    lastMove[0] = h.getLevel().getGameTime();
                })
                .thenWaitUntil(() -> h.assertTrue(bit(a.jewelTraffic(), BLUE) && bit(b.jewelTraffic(), BLUE),
                        "traffic bit not set: " + a.jewelTraffic() + " / " + b.jewelTraffic()))
                .thenExecute(() -> h.assertTrue(h.getLevel().getGameTime() - lastMove[0] <= WeaveJewels.STEP,
                        "traffic bit came " + (h.getLevel().getGameTime() - lastMove[0]) + " ticks after the move"))
                .thenWaitUntil(() -> h.assertTrue(a.jewelTraffic() == 0 && b.jewelTraffic() == 0,
                        "traffic bit not cleared: " + a.jewelTraffic() + " / " + b.jewelTraffic()))
                .thenExecute(() -> {
                    long after = h.getLevel().getGameTime() - lastMove[0];
                    h.assertTrue(after >= WeaveJewels.WINDOW - WeaveJewels.STEP && after <= WeaveJewels.WINDOW + WeaveJewels.STEP,
                            "traffic cleared " + after + " ticks after the move");
                    h.assertTrue(c.jewelTraffic() == 0, "middle I/O had traffic: " + c.jewelTraffic());
                    h.assertTrue(bit(a.jewelUse(), BLUE), "still in use after the traffic");
                })
                .thenSucceed();
    }

    /** An I/O its Control stops (Always off) sends the off bit (every jewel grey); back on, the bit goes. */
    static void stopped(GameTestHelper h) {
        BlockPos chest = new BlockPos(1, 2, 4);
        h.setBlock(chest, Blocks.CHEST);
        WeaveTile a = WeaveGameTests.place(h, true, 0, new BlockPos(1, 1, 4));
        a.test().moverForTest(false, h.absolutePos(chest), Direction.DOWN, RED, WeaveCard.Flow.DEFAULT);
        a.test().redstoneForTest(RedstoneControl.STANDARD.code(RedstoneControl.Mode.ALWAYS_OFF));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue((a.jewelUse() & WeaveJewels.OFF) != 0, "off bit not set: " + a.jewelUse()))
                .thenExecute(() -> {
                    h.assertTrue(bit(a.jewelUse(), RED), "the colour in use is still sent while off");
                    a.test().redstoneForTest(RedstoneControl.STANDARD.code(RedstoneControl.Mode.ALWAYS_ON));
                })
                .thenWaitUntil(() -> h.assertTrue((a.jewelUse() & WeaveJewels.OFF) == 0, "off bit still set: " + a.jewelUse()))
                .thenSucceed();
    }
}
