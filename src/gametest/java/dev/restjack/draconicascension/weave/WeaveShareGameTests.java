package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.compactcore.CompactCoreTile;
import dev.restjack.draconicascension.rift.RiftContent;
import dev.restjack.draconicascension.rift.RiftCrystalTile;
import dev.restjack.draconicascension.rift.RiftLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import java.util.Arrays;
import java.util.List;

/**
 * #305: within one priority every Out end of a colour gets an equal share of a move first, then the rest goes nearest
 * first. Before, the first (nearest) Out end took the whole move when it never fills (an Unlimited void), and the other
 * Outs of that colour got nothing.
 */
public final class WeaveShareGameTests {
    private WeaveShareGameTests() {}

    private static final int YELLOW = DyeColor.YELLOW.getId();
    private static final BlockPos IO = new BlockPos(2, 1, 2);
    /** Out sides; UP comes first in the I/O's own list, so the void there is the end tried first. */
    private static final Direction[] OUTS = {Direction.UP, Direction.SOUTH, Direction.WEST, Direction.EAST};

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("weave_energy_shares_out_ends", DAGameTests.AIR_5x4x5, 40, WeaveShareGameTests::energy),
                new DAGameTests.Test("weave_items_share_out_ends", DAGameTests.AIR_5x4x5, 40, WeaveShareGameTests::items));
    }

    /** What a void has eaten: destroyed so far plus what came in since its last tick. */
    private static long ate(RiftCrystalTile v) {
        return v.voidTotal() + v.bufferStored();
    }

    /**
     * A full core on the I/O's energy In side (north); an Unlimited Creative Rift void on the first Out side (up) and
     * three empty cores on the other Out sides, all one colour and priority. One Drake move: all 4 get power, each an
     * equal share, and together exactly the move's budget, which is what the source core lost.
     */
    static void energy(GameTestHelper h) {
        WeaveTile io = WeaveGameTests.place(h, true, 0, IO);
        CompactCoreTile src = WeaveEnergyGameTests.core(h, IO.relative(Direction.NORTH), true);
        h.setBlock(IO.relative(Direction.UP), RiftContent.CRYSTALS.get(RiftLogic.CREATIVE).get());
        RiftCrystalTile v = h.getBlockEntity(IO.relative(Direction.UP), RiftCrystalTile.class);
        v.setVoidMode(true);
        v.setVoidCap(0);
        CompactCoreTile[] cores = new CompactCoreTile[3];
        for (int i = 1; i < OUTS.length; i++) cores[i - 1] = WeaveEnergyGameTests.core(h, IO.relative(OUTS[i]), false);
        io.test().sideModeForTest(WeaveSides.ENERGY, Direction.NORTH, WeaveSides.MODE_IN, YELLOW, YELLOW);
        for (Direction d : OUTS) io.test().sideModeForTest(WeaveSides.ENERGY, d, WeaveSides.MODE_OUT, YELLOW, YELLOW);
        long budget = WeaveConfig.energyPerMove(0, false);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    long s0 = src.storeStored(), v0 = ate(v);
                    long[] c0 = Arrays.stream(cores).mapToLong(CompactCoreTile::storeStored).toArray();
                    io.test().moveForTest();
                    long[] got = new long[4];
                    got[0] = ate(v) - v0;
                    for (int i = 0; i < 3; i++) got[i + 1] = cores[i].storeStored() - c0[i];
                    long sum = Arrays.stream(got).sum();
                    h.assertTrue(Arrays.stream(got).allMatch(x -> x > 0), "every Out end gets power in one move: " + Arrays.toString(got));
                    h.assertTrue(sum == budget, "together one move's budget " + budget + ", got " + sum + " " + Arrays.toString(got));
                    h.assertTrue(s0 - src.storeStored() == sum, "the source lost what the ends got: " + (s0 - src.storeStored()) + " vs " + sum);
                    long min = Arrays.stream(got).min().orElse(0), max = Arrays.stream(got).max().orElse(0);
                    h.assertTrue(max - min <= 1, "equal shares: " + Arrays.toString(got));
                })
                .thenSucceed();
    }

    private static int count(GameTestHelper h, BlockPos chest) {
        return WeaveFlowGameTests.count(h, chest, Items.COBBLESTONE);
    }

    /**
     * A chest of 64 cobblestone on the I/O's item In side (north), empty chests on 4 Out sides, one colour and priority.
     * One Drake move (8 items): every chest gets 2, and the source lost 8.
     */
    static void items(GameTestHelper h) {
        WeaveTile io = WeaveGameTests.place(h, true, 0, IO);
        BlockPos from = IO.relative(Direction.NORTH);
        h.setBlock(from, Blocks.CHEST);
        h.getBlockEntity(from, ChestBlockEntity.class).setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        for (Direction d : OUTS) h.setBlock(IO.relative(d), Blocks.CHEST);
        io.test().sidePartForTest(Direction.NORTH, false, YELLOW, WeaveCard.Flow.DEFAULT);
        for (Direction d : OUTS) io.test().sidePartForTest(d, false, YELLOW, WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.OUT));
        int budget = WeaveSides.perMove(false, 0, WeaveSides.MAX);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    int s0 = count(h, from);
                    int[] c0 = Arrays.stream(OUTS).mapToInt(d -> count(h, IO.relative(d))).toArray();
                    io.test().moveForTest();
                    int[] got = new int[OUTS.length];
                    for (int i = 0; i < got.length; i++) got[i] = count(h, IO.relative(OUTS[i])) - c0[i];
                    int sum = Arrays.stream(got).sum();
                    h.assertTrue(Arrays.stream(got).allMatch(x -> x == budget / OUTS.length), "each chest gets " + budget / OUTS.length + ": " + Arrays.toString(got));
                    h.assertTrue(s0 - count(h, from) == sum && sum == budget, "the source lost one move's " + budget + ": " + (s0 - count(h, from)) + ", ends got " + sum);
                })
                .thenSucceed();
    }
}
