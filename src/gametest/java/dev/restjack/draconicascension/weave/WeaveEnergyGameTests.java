package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.compactcore.CompactCoreLogic;
import dev.restjack.draconicascension.compactcore.CompactCoreTile;
import dev.restjack.draconicascension.gadget.Gadgets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.DyeColor;

import java.util.List;

/**
 * #81: energy as a Weave type. A Compact Energy Core (Out sides) next to a Weave I/O's energy In side feeds another
 * core (In sides) on the I/O's energy Out side of the same colour, at most the tier's energy per move; Half moves half.
 * A save from before #81 (no energy on the sides) loads with energy Off and every other setting as it was.
 * <p>
 * #228: Weave energy is local. Energy goes from an I/O's side to its own thread, but never over a link to another
 * crystal, while items still cross the same link. An energy end whose partner is over a link keeps its settings.
 */
public final class WeaveEnergyGameTests {
    private WeaveEnergyGameTests() {}

    private static final int YELLOW = DyeColor.YELLOW.getId();

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("weave_energy_moves", DAGameTests.AIR_5x4x5, 40, WeaveEnergyGameTests::moves),
                new DAGameTests.Test("weave_energy_old_save", DAGameTests.AIR_5x4x5, 20, WeaveEnergyGameTests::oldSave),
                new DAGameTests.Test("weave_energy_local_only", DAGameTests.AIR_9x5x9, 200, WeaveEnergyGameTests::localOnly));
    }

    /** A Chaotic core filled with 50M OP on its Out sides, or an empty one on its In sides. */
    static CompactCoreTile core(GameTestHelper h, BlockPos at, boolean full) {
        h.setBlock(at, Gadgets.CORES.get(3).get());
        CompactCoreTile t = h.getBlockEntity(at, CompactCoreTile.class);
        CompoundTag s = new CompoundTag();
        s.putLong("e", full ? 50_000_000L : 0L);
        int side = full ? CompactCoreLogic.SIDE_OUT : CompactCoreLogic.SIDE_IN;
        s.putIntArray("sides", new int[]{side, side, side, side, side, side});
        CompoundTag root = new CompoundTag();
        root.put("cc", s);
        t.readExtraNBT(root);
        return t;
    }

    static void moves(GameTestHelper h) {
        BlockPos aAt = new BlockPos(2, 1, 1), ioAt = new BlockPos(2, 1, 2), bAt = new BlockPos(2, 1, 3);
        WeaveTile io = WeaveGameTests.place(h, true, 0, ioAt);
        CompactCoreTile a = core(h, aAt, true), b = core(h, bAt, false);
        io.test().sideModeForTest(WeaveSides.ENERGY, Direction.NORTH, WeaveSides.MODE_IN, YELLOW, YELLOW);
        io.test().sideModeForTest(WeaveSides.ENERGY, Direction.SOUTH, WeaveSides.MODE_OUT, YELLOW, YELLOW);
        int perMove = WeaveConfig.energyPerMove(0, false);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    long a0 = a.storeStored(), b0 = b.storeStored();
                    io.test().moveForTest();
                    long got = b.storeStored() - b0;
                    h.assertTrue(got > 0 && got <= perMove, "one Drake move gave " + got + " (at most " + perMove + ")");
                    h.assertTrue(a0 - a.storeStored() == got, "what A lost is what B got: " + (a0 - a.storeStored()) + " vs " + got);
                    // Half: at most half the tier's amount
                    io.test().speedForTest(WeaveSides.ENERGY, Direction.NORTH, WeaveSides.IN, WeaveSides.HALF);
                    long b1 = b.storeStored();
                    io.test().moveForTest();
                    long half = b.storeStored() - b1;
                    h.assertTrue(half > 0 && half <= WeaveSides.perMoveEnergy(perMove, WeaveSides.HALF), "a Half move gave " + half);
                })
                .thenSucceed();
    }

    static void oldSave(GameTestHelper h) {
        WeaveTile io = WeaveGameTests.place(h, true, 2, new BlockPos(2, 1, 2));
        io.test().sidePartForTest(Direction.WEST, false, YELLOW, WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.OUT).withPriority(3));
        io.test().sideModeForTest(WeaveSides.ENERGY, Direction.EAST, WeaveSides.MODE_OUT, YELLOW, YELLOW);
        CompoundTag tag = new CompoundTag();
        io.writeExtraNBT(tag);
        // the new save keeps the energy side
        WeaveTile again = WeaveGameTests.place(h, true, 2, new BlockPos(2, 1, 0));
        again.readExtraNBT(tag.copy());
        h.assertTrue(again.sideMode(WeaveSides.ENERGY, Direction.EAST.ordinal()) == WeaveSides.MODE_OUT
                && again.test().dirState(WeaveSides.ENERGY, Direction.EAST, WeaveSides.OUT).colour() == YELLOW, "energy Out east saved");
        // a save from before #81: no "e" on any side
        CompoundTag weave = tag.getCompound("weave").orElseThrow();
        ListTag sides = weave.getList("io").orElseThrow();
        for (var t : sides) if (t instanceof CompoundTag c) c.remove("e");
        h.assertTrue(!tag.getCompound("weave").orElseThrow().getList("io").orElseThrow().getCompoundOrEmpty(5).contains("e"), "the test tag has no energy");
        WeaveTile old = WeaveGameTests.place(h, true, 2, new BlockPos(2, 1, 4));
        old.readExtraNBT(tag);
        for (Direction d : Direction.values())
            h.assertTrue(old.sideMode(WeaveSides.ENERGY, d.ordinal()) == WeaveSides.OFF, "energy Off on " + d);
        int[] w = old.test().sidePartState(Direction.WEST, false);
        WeaveTestAccess.DirState ws = old.test().dirState(WeaveSides.ITEMS, Direction.WEST, WeaveSides.OUT);
        h.assertTrue(w[0] == 1 && w[1] == WeaveLogic.OUT && w[2] == YELLOW && ws.flow().priority() == 3, "items West as before " + java.util.Arrays.toString(w));
        h.succeed();
    }

    /**
     * #228: I/O A (a full core west, energy In) is linked through a Relay to I/O B (an empty core east, energy Out),
     * and A also has an energy Out thread to a third, empty core. A chest pair on item threads shares the same links.
     * The thread's core fills, B's core stays empty, and the items still cross. B's energy side keeps its setting and
     * says its partner is over a link; a save of B keeps it too.
     */
    static void localOnly(GameTestHelper h) {
        int blue = DyeColor.BLUE.getId();
        BlockPos aAt = new BlockPos(2, 1, 4), rAt = new BlockPos(4, 1, 4), bAt = new BlockPos(6, 1, 4);
        BlockPos srcAt = new BlockPos(1, 1, 4), farAt = new BlockPos(7, 1, 4), nearAt = new BlockPos(2, 1, 7);
        BlockPos chestA = new BlockPos(2, 1, 1), chestB = new BlockPos(6, 1, 1);
        WeaveTile a = WeaveGameTests.place(h, true, 0, aAt), r = WeaveGameTests.place(h, false, 0, rAt), b = WeaveGameTests.place(h, true, 0, bAt);
        CompactCoreTile src = core(h, srcAt, true), far = core(h, farAt, false), near = core(h, nearAt, false);
        a.test().sideModeForTest(WeaveSides.ENERGY, Direction.WEST, WeaveSides.MODE_IN, YELLOW, YELLOW);
        b.test().sideModeForTest(WeaveSides.ENERGY, Direction.EAST, WeaveSides.MODE_OUT, YELLOW, YELLOW);
        a.test().energyThreadForTest(h.absolutePos(nearAt), Direction.UP, YELLOW, false);
        h.setBlock(chestA, net.minecraft.world.level.block.Blocks.CHEST);
        h.setBlock(chestB, net.minecraft.world.level.block.Blocks.CHEST);
        h.getBlockEntity(chestA, net.minecraft.world.level.block.entity.ChestBlockEntity.class)
                .setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 20));
        a.test().moverForTest(false, h.absolutePos(chestA), Direction.UP, blue, WeaveCard.Flow.DEFAULT);
        b.test().moverForTest(false, h.absolutePos(chestB), Direction.UP, blue, WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.OUT));
        a.test().linkForTest(r);
        r.test().linkForTest(b);
        h.startSequence()
                .thenIdle(2)
                // A's own 10-tick timer moves it (a thread is paced per window, so no extra moveForTest)
                .thenWaitUntil(() -> h.assertTrue(near.storeStored() > 0, "energy over the thread: " + near.storeStored()))
                .thenWaitUntil(() -> h.assertTrue(WeaveFlowGameTests.count(h, chestB, net.minecraft.world.item.Items.COBBLESTONE) == 20,
                        "items over the same links: " + WeaveFlowGameTests.count(h, chestB, net.minecraft.world.item.Items.COBBLESTONE)))
                .thenExecute(() -> {
                    h.assertTrue(far.storeStored() == 0, "no energy over the links: B's core has " + far.storeStored());
                    h.assertTrue(src.storeStored() < 50_000_000L, "the source gave to the thread");
                    boolean[] bf = b.test().energyLoneFarForTest(Direction.EAST, WeaveSides.OUT);
                    h.assertTrue(bf[0] && bf[1], "B's energy Out is lone, with its partner over a link: " + java.util.Arrays.toString(bf));
                    boolean[] af = a.test().energyLoneFarForTest(Direction.WEST, WeaveSides.IN);
                    h.assertTrue(!af[0] && !af[1], "A's energy In pairs with its own thread: " + java.util.Arrays.toString(af));
                    h.assertTrue(b.energyFarCount() == 1 && a.energyFarCount() == 0, "far counts " + a.energyFarCount() + ", " + b.energyFarCount());
                    // the old setting stays, in the tile and in a save
                    h.assertTrue(b.sideMode(WeaveSides.ENERGY, Direction.EAST.ordinal()) == WeaveSides.MODE_OUT, "B keeps energy Out east");
                    CompoundTag tag = new CompoundTag();
                    b.writeExtraNBT(tag);
                    WeaveTile again = WeaveGameTests.place(h, true, 0, new BlockPos(6, 1, 7));
                    again.readExtraNBT(tag);
                    h.assertTrue(again.sideMode(WeaveSides.ENERGY, Direction.EAST.ordinal()) == WeaveSides.MODE_OUT
                            && again.test().dirState(WeaveSides.ENERGY, Direction.EAST, WeaveSides.OUT).colour() == YELLOW, "the save keeps energy Out east, yellow");
                })
                .thenSucceed();
    }
}
