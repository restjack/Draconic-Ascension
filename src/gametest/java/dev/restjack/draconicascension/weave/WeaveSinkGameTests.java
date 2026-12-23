package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.List;

/**
 * #668: a Weave I/O on a bottom slab sits down onto it (sink 8), a carpet pulls a Relay down 15, and the sink goes back
 * to 0 when the block below becomes a full block. The click box stays inside the crystal's own block. A Weave Tap has
 * no sink.
 */
public final class WeaveSinkGameTests {
    private WeaveSinkGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("weave_sits_on_low_blocks", DAGameTests.AIR_5x4x5, 20, WeaveSinkGameTests::sits));
    }

    private static int sinkAt(GameTestHelper h, BlockPos p) {
        return WeaveBlock.sink(h.getBlockState(p));
    }

    static void sits(GameTestHelper h) {
        BlockPos slab = new BlockPos(1, 1, 1), io = slab.above();
        h.setBlock(slab, Blocks.STONE_SLAB); // a bottom slab
        WeaveGameTests.place(h, true, 0, io);
        h.assertValueEqual(sinkAt(h, io), 8, "I/O on a bottom slab: sink");
        var box = h.getBlockState(io).getShape(h.getLevel(), h.absolutePos(io), CollisionContext.empty());
        h.assertTrue(!box.isEmpty() && box.min(Direction.Axis.Y) >= 0 && box.max(Direction.Axis.Y) <= 1, "the click box left the block: " + box.bounds());
        h.assertTrue(box.max(Direction.Axis.Y) == 0.5, "the click box did not move down with the look: " + box.bounds());

        BlockPos carpet = new BlockPos(3, 2, 1), relay = carpet.above();
        h.setBlock(carpet.below(), Blocks.STONE); // a carpet needs a block under it
        h.setBlock(carpet, Blocks.RED_CARPET);
        WeaveGameTests.place(h, false, 0, relay);
        h.assertValueEqual(sinkAt(h, relay), 15, "Relay on a carpet: sink");

        h.setBlock(slab, Blocks.STONE); // the slab becomes a full block: back up
        h.assertValueEqual(sinkAt(h, io), 0, "I/O after the slab became stone: sink");
        h.setBlock(carpet, Blocks.AIR); // nothing below: floats as before
        h.assertValueEqual(sinkAt(h, relay), 0, "Relay after the carpet went: sink");

        BlockPos under = new BlockPos(1, 1, 3), tap = under.above();
        h.setBlock(under, Blocks.STONE_SLAB);
        WeaveTapGameTests.tap(h, 0, tap, Direction.DOWN);
        h.assertFalse(h.getBlockState(tap).hasProperty(WeaveBlock.SINK), "a Weave Tap has a sink");
        h.succeed();
    }
}
