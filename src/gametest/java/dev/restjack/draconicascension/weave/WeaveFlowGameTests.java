package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;

import java.util.List;

/**
 * Crystal Weave part 2 (#69): an item card takes from one chest and an Out card fills another over the Weave; Stock
 * keeps a set count of what its filter lets in; a fluid card moves water between cauldrons.
 */
public final class WeaveFlowGameTests {
    private WeaveFlowGameTests() {}

    private static final int BLUE = DyeColor.BLUE.getId();

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("weave_item_card_moves", DAGameTests.AIR_9x5x9, 200, WeaveFlowGameTests::items),
                new DAGameTests.Test("weave_item_card_stock_filter", DAGameTests.AIR_9x5x9, 200, WeaveFlowGameTests::stock),
                new DAGameTests.Test("weave_fluid_card_moves", DAGameTests.AIR_9x5x9, 200, WeaveFlowGameTests::fluid),
                new DAGameTests.Test("weave_fluid_thread_fills_cauldron", DAGameTests.AIR_9x5x9, 200, WeaveFlowGameTests::tankToCauldron));
    }

    static int count(GameTestHelper h, BlockPos chest, Item item) {
        Container c = (Container) h.getBlockEntity(chest, net.minecraft.world.level.block.entity.ChestBlockEntity.class);
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(item)) n += c.getItem(i).getCount();
        return n;
    }

    /** Two I/Os, a chest at each; In on the first, Out on the second: all 20 cobblestone go across, a few at a time. */
    static void items(GameTestHelper h) {
        BlockPos from = new BlockPos(2, 1, 4), to = new BlockPos(6, 1, 4);
        h.setBlock(from, Blocks.CHEST);
        h.setBlock(to, Blocks.CHEST);
        h.getBlockEntity(from, net.minecraft.world.level.block.entity.ChestBlockEntity.class).setItem(0, new ItemStack(Items.COBBLESTONE, 20));
        WeaveTile a = WeaveGameTests.place(h, true, 0, new BlockPos(1, 1, 4));
        WeaveTile b = WeaveGameTests.place(h, true, 0, new BlockPos(7, 1, 4));
        a.test().moverForTest(false, h.absolutePos(from), Direction.WEST, BLUE, WeaveCard.Flow.DEFAULT);
        b.test().moverForTest(false, h.absolutePos(to), Direction.EAST, BLUE, WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.OUT));
        a.test().linkForTest(b);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    // the I/O's own 10-tick timer may already have moved once: measure this move only
                    int before = count(h, to, Items.COBBLESTONE);
                    a.test().moveForTest();
                    int moved = count(h, to, Items.COBBLESTONE) - before;
                    int half = WeaveSides.perMove(false, 0, WeaveSides.HALF); // #189: card ends are threads now, at most Half
                    // Half is a budget per 10-tick window: if the timer already moved, this move adds nothing in the same
                    // window, or one more Half if a new window began
                    if (before > 0) h.assertTrue(before == half && (moved == 0 || moved == half), "timer moved " + before + ", then " + moved + ", wanted " + half + " then 0 or " + half);
                    else h.assertTrue(moved == half, "one Drake move took " + moved + ", wanted " + half);
                })
                .thenWaitUntil(() -> h.assertTrue(count(h, to, Items.COBBLESTONE) == 20 && count(h, from, Items.COBBLESTONE) == 0,
                        "not all across: " + count(h, to, Items.COBBLESTONE)))
                .thenSucceed();
    }

    /** Out card on Stock 16 with an Allow filter of cobblestone: the second chest ends with 16 cobblestone and no dirt. */
    static void stock(GameTestHelper h) {
        BlockPos from = new BlockPos(2, 1, 4), to = new BlockPos(6, 1, 4);
        h.setBlock(from, Blocks.CHEST);
        h.setBlock(to, Blocks.CHEST);
        var src = h.getBlockEntity(from, net.minecraft.world.level.block.entity.ChestBlockEntity.class);
        src.setItem(0, new ItemStack(Items.DIRT, 30));
        src.setItem(1, new ItemStack(Items.COBBLESTONE, 40));
        WeaveTile a = WeaveGameTests.place(h, true, 1, new BlockPos(1, 1, 4));
        WeaveTile b = WeaveGameTests.place(h, true, 1, new BlockPos(7, 1, 4));
        a.test().moverForTest(false, h.absolutePos(from), Direction.WEST, BLUE, WeaveCard.Flow.DEFAULT);
        b.test().moverForTest(false, h.absolutePos(to), Direction.EAST, BLUE,
                new WeaveCard.Flow(WeaveLogic.STOCK, 0, false, 16, 1, List.of("minecraft:cobblestone")));
        a.test().linkForTest(b);
        h.startSequence()
                .thenIdle(2)
                .thenWaitUntil(() -> h.assertTrue(count(h, to, Items.COBBLESTONE) >= 16, "stocking: " + count(h, to, Items.COBBLESTONE)))
                .thenIdle(25)
                .thenExecute(() -> {
                    h.assertTrue(count(h, to, Items.COBBLESTONE) == 16, "stocked " + count(h, to, Items.COBBLESTONE) + " cobblestone, wanted 16");
                    h.assertTrue(count(h, to, Items.DIRT) == 0, "dirt got through the filter");
                    h.assertTrue(count(h, from, Items.COBBLESTONE) == 24, "source has " + count(h, from, Items.COBBLESTONE));
                })
                .thenSucceed();
    }

    /** A full water cauldron to an empty one over a fluid thread pair (Drake at Half: #190, a fluid moves at least a bucket a move, so one go). */
    static void fluid(GameTestHelper h) {
        BlockPos from = new BlockPos(2, 1, 4), to = new BlockPos(6, 1, 4);
        h.setBlock(from, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        h.setBlock(to, Blocks.CAULDRON);
        WeaveTile a = WeaveGameTests.place(h, true, 0, new BlockPos(1, 1, 4));
        WeaveTile b = WeaveGameTests.place(h, true, 0, new BlockPos(7, 1, 4));
        a.test().moverForTest(true, h.absolutePos(from), Direction.UP, BLUE, WeaveCard.Flow.DEFAULT);
        b.test().moverForTest(true, h.absolutePos(to), Direction.UP, BLUE, WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.OUT));
        a.test().linkForTest(b);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(a.test()::moveForTest)
                .thenExecute(() -> {
                    h.assertTrue(h.getBlockState(to).is(Blocks.WATER_CAULDRON), "water did not arrive: " + h.getBlockState(to));
                    h.assertTrue(h.getBlockState(from).is(Blocks.CAULDRON), "source not empty: " + h.getBlockState(from));
                })
                .thenSucceed();
    }

    /**
     * #190: a Drake fluid thread at Half (500 mB before #190) fills an empty cauldron from a Rift Tank in one move: a
     * cauldron takes only a whole bucket, so a fluid thread moves at least 1,000 mB.
     */
    static void tankToCauldron(GameTestHelper h) {
        BlockPos from = new BlockPos(2, 1, 4), to = new BlockPos(6, 1, 4);
        h.setBlock(from, dev.restjack.draconicascension.tank.Tanks.block(0));
        var tank = h.getBlockEntity(from, dev.restjack.draconicascension.tank.TankTile.class);
        tank.keyForTest(DyeColor.ORANGE.getId(), DyeColor.PURPLE.getId(), DyeColor.BROWN.getId());
        tank.sideForTest(Direction.UP, dev.restjack.draconicascension.tank.TankLogic.OUT); // the top gives fluid out
        h.setBlock(to, Blocks.CAULDRON);
        WeaveTile a = WeaveGameTests.place(h, true, 0, new BlockPos(1, 1, 4));
        WeaveTile b = WeaveGameTests.place(h, true, 0, new BlockPos(7, 1, 4));
        a.test().moverForTest(true, h.absolutePos(from), Direction.UP, BLUE, WeaveCard.Flow.DEFAULT);
        b.test().moverForTest(true, h.absolutePos(to), Direction.UP, BLUE, WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.OUT));
        a.test().linkForTest(b);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    var ch = tank.channel();
                    h.assertTrue(ch != null, "tank has no channel");
                    h.assertTrue(ch.store.fill(net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.WATER), 3000, false) == 3000,
                            "water not put in the tank");
                })
                // the I/O's own 10-tick timer may already have moved this window: either way, after this move the cauldron is full
                .thenExecute(a.test()::moveForTest)
                .thenExecute(() -> {
                    h.assertTrue(h.getBlockState(to).is(Blocks.WATER_CAULDRON), "water did not arrive: " + h.getBlockState(to));
                    long left = tank.channel().store.drain(net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.WATER), Long.MAX_VALUE, true);
                    h.assertTrue(left == 2000, "the tank should have 2,000 mB left, has " + left);
                })
                .thenSucceed();
    }
}
