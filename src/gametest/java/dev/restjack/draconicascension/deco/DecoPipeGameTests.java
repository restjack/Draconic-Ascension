package dev.restjack.draconicascension.deco;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.generator.CompactGenerators;
import dev.restjack.draconicascension.grinder.MobGrinders;
import dev.restjack.draconicascension.spawner.SoulSpawners;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;

/**
 * #373: the Decorative Pipes. Their joins in the world: the same pipe joins on any side and the shape follows (end,
 * straight, corner, T, cross, junction; a lone pipe), a pipe of another tier or any other block doesn't, the four DA
 * machines show a flange and lose it when broken; a player's placing works the joins out, in water it holds water;
 * the hit box follows the shape; each drops itself and carries nothing (no block entity).
 */
public final class DecoPipeGameTests {
    private DecoPipeGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("deco_pipe_shapes_follow_joins", DAGameTests.AIR_5x4x5, 40, DecoPipeGameTests::shapes),
                new DAGameTests.Test("deco_pipe_joins_only_pipe_and_machines", DAGameTests.AIR_5x4x5, 40, DecoPipeGameTests::joins),
                new DAGameTests.Test("deco_pipe_placing_and_water", DAGameTests.AIR_5x4x5, 40, DecoPipeGameTests::placing),
                new DAGameTests.Test("deco_pipe_box_drops_no_tile", DAGameTests.AIR_5x4x5, 40, DecoPipeGameTests::boxAndDrops));
    }

    private static DecoPipeBlock pipe(int tier) {
        return Deco.PIPES.get(tier).get();
    }

    /** Places {@code block} with its joins worked out (neighbours update themselves, as when a player places it). */
    private static void put(GameTestHelper helper, BlockPos pos, Block block) {
        helper.setBlock(pos, Block.updateFromNeighbourShapes(block.defaultBlockState(), helper.getLevel(), helper.absolutePos(pos)));
    }

    private static PipeJoin.Shape shape(GameTestHelper helper, BlockPos pos) {
        return PipeJoin.shape(DecoPipeBlock.links(helper.getBlockState(pos)));
    }

    private static DecoPipeBlock.Link link(GameTestHelper helper, BlockPos pos, Direction side) {
        return helper.getBlockState(pos).getValue(DecoPipeBlock.SIDES[side.ordinal()]);
    }

    private static void expect(GameTestHelper helper, BlockPos pos, PipeJoin.Shape want, String what) {
        PipeJoin.Shape got = shape(helper, pos);
        helper.assertTrue(got == want, what + ": " + want + " expected, got " + got + " " + helper.getBlockState(pos));
    }

    static void shapes(GameTestHelper helper) {
        helper.assertValueEqual(Deco.PIPES.size(), 4, "one pipe per tier");
        DecoPipeBlock p = pipe(1);
        BlockPos c = new BlockPos(2, 1, 2);
        put(helper, c, p);
        expect(helper, c, PipeJoin.Shape.NODE, "a lone pipe");
        put(helper, c.west(), p);
        expect(helper, c, PipeJoin.Shape.END, "one neighbour");
        expect(helper, c.west(), PipeJoin.Shape.END, "the neighbour joined back");
        put(helper, c.east(), p);
        expect(helper, c, PipeJoin.Shape.STRAIGHT, "west and east");
        put(helper, c.north(), p);
        expect(helper, c, PipeJoin.Shape.T, "west, east and north");
        put(helper, c.south(), p);
        expect(helper, c, PipeJoin.Shape.CROSS, "four flat");
        put(helper, c.above(), p);
        expect(helper, c, PipeJoin.Shape.JUNCTION, "five");
        helper.setBlock(c.west(), Blocks.AIR);
        helper.setBlock(c.east(), Blocks.AIR);
        helper.setBlock(c.north(), Blocks.AIR);
        expect(helper, c, PipeJoin.Shape.CORNER, "south and up, the others broken");
        helper.assertTrue(link(helper, c, Direction.WEST) == DecoPipeBlock.Link.NONE, "a broken neighbour lets go");
        expect(helper, c.above(), PipeJoin.Shape.END, "the riser joins down");
        helper.succeed();
    }

    static void joins(GameTestHelper helper) {
        BlockPos c = new BlockPos(2, 1, 2);
        put(helper, c, pipe(0));
        put(helper, c.west(), pipe(3)); // another tier: no join either way
        helper.assertTrue(link(helper, c, Direction.WEST) == DecoPipeBlock.Link.NONE, "another tier doesn't join");
        helper.assertTrue(link(helper, c.west(), Direction.EAST) == DecoPipeBlock.Link.NONE, "nor the other way");
        put(helper, c.north(), Blocks.STONE); // a plain block
        helper.assertTrue(link(helper, c, Direction.NORTH) == DecoPipeBlock.Link.NONE, "stone doesn't join");
        put(helper, c.east(), CompactGenerators.BLOCK_LIST.get(0).get());
        put(helper, c.south(), Gadgets.CORES.get(2).get());
        put(helper, c.below(), MobGrinders.BLOCK_LIST.get(0).get());
        put(helper, c.above(), SoulSpawners.BLOCK_LIST.get(1).get());
        for (Direction d : List.of(Direction.EAST, Direction.SOUTH, Direction.DOWN, Direction.UP))
            helper.assertTrue(link(helper, c, d) == DecoPipeBlock.Link.MACHINE, d + ": a DA machine shows a flange");
        helper.assertTrue(DecoPipeBlock.machine(CompactGenerators.CREATIVE.get()), "the Creative generator too");
        helper.assertTrue(!DecoPipeBlock.machine(Deco.PEDESTALS.get(0).get()) && !DecoPipeBlock.machine(pipe(0)), "deco blocks are no machines");
        helper.setBlock(c.east(), Blocks.AIR);
        helper.assertTrue(link(helper, c, Direction.EAST) == DecoPipeBlock.Link.NONE, "the flange goes with the machine");
        helper.succeed();
    }

    static void placing(GameTestHelper helper) {
        FakePlayer p = DecoGameTests.fake(helper, "pipe");
        BlockPos a = new BlockPos(1, 1, 2);
        put(helper, a, pipe(2));
        put(helper, a.east().east(), CompactGenerators.BLOCK_LIST.get(2).get());
        ItemStack stack = new ItemStack(pipe(2), 4);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        helper.placeAt(p, stack, a, Direction.EAST); // lands between the pipe and the generator
        BlockPos b = a.east();
        helper.assertTrue(helper.getBlockState(b).getBlock() == pipe(2), "placed");
        helper.assertTrue(link(helper, b, Direction.WEST) == DecoPipeBlock.Link.PIPE && link(helper, b, Direction.EAST) == DecoPipeBlock.Link.MACHINE,
                "a placed pipe joins the pipe and shows a flange on the generator: " + helper.getBlockState(b));
        helper.assertTrue(link(helper, a, Direction.EAST) == DecoPipeBlock.Link.PIPE, "the old pipe joined the new one");
        // in water it holds the water, like a fence
        BlockPos w = new BlockPos(3, 1, 4);
        helper.setBlock(w, Blocks.WATER);
        helper.setBlock(w.below(), Blocks.STONE);
        ItemStack wet = new ItemStack(pipe(0));
        p.setItemInHand(InteractionHand.MAIN_HAND, wet);
        helper.placeAt(p, wet, w.below(), Direction.UP);
        BlockState s = helper.getBlockState(w);
        helper.assertTrue(s.getBlock() == pipe(0) && s.getValue(DecoPipeBlock.WATERLOGGED), "placed in water, waterlogged: " + s);
        helper.succeed();
    }

    static void boxAndDrops(GameTestHelper helper) {
        BlockPos c = new BlockPos(2, 1, 2);
        put(helper, c, pipe(3));
        var lone = helper.getBlockState(c).getShape(helper.getLevel(), helper.absolutePos(c), CollisionContext.empty()).bounds();
        helper.assertTrue(lone.minX == 4 / 16.0 && lone.maxX == 12 / 16.0, "a lone pipe is its joint collar: " + lone);
        put(helper, c.west(), pipe(3));
        put(helper, c.east(), pipe(3));
        var run = helper.getBlockState(c).getShape(helper.getLevel(), helper.absolutePos(c), CollisionContext.empty()).bounds();
        helper.assertTrue(run.minX == 0 && run.maxX == 1 && run.minY == 5 / 16.0 && run.maxY == 11 / 16.0, "a straight run is a thin tube: " + run);
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(c)) == null, "no block entity: it carries nothing");
        for (var holder : Deco.PIPES) {
            Block b = holder.get();
            List<ItemStack> drops = Block.getDrops(b.defaultBlockState(), helper.getLevel(), helper.absolutePos(c), null);
            helper.assertTrue(drops.size() == 1 && drops.getFirst().is(b.asItem()) && drops.getFirst().getCount() == 1, b + " drops itself: " + drops);
        }
        helper.succeed();
    }
}
