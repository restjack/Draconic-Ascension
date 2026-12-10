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
 */
public final class WeaveEnergyGameTests {
    private WeaveEnergyGameTests() {}

    private static final int YELLOW = DyeColor.YELLOW.getId();

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("weave_energy_moves", DAGameTests.AIR_5x4x5, 40, WeaveEnergyGameTests::moves),
                new DAGameTests.Test("weave_energy_old_save", DAGameTests.AIR_5x4x5, 20, WeaveEnergyGameTests::oldSave));
    }

    /** A Chaotic core filled with 50M OP on its Out sides, or an empty one on its In sides. */
    private static CompactCoreTile core(GameTestHelper h, BlockPos at, boolean full) {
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
        io.sideModeForTest(WeaveSides.ENERGY, Direction.NORTH, WeaveSides.MODE_IN, YELLOW, YELLOW);
        io.sideModeForTest(WeaveSides.ENERGY, Direction.SOUTH, WeaveSides.MODE_OUT, YELLOW, YELLOW);
        int perMove = WeaveConfig.energyPerMove(0, false);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    long a0 = a.storeStored(), b0 = b.storeStored();
                    io.moveForTest();
                    long got = b.storeStored() - b0;
                    h.assertTrue(got > 0 && got <= perMove, "one Drake move gave " + got + " (at most " + perMove + ")");
                    h.assertTrue(a0 - a.storeStored() == got, "what A lost is what B got: " + (a0 - a.storeStored()) + " vs " + got);
                    // Half: at most half the tier's amount
                    io.speedForTest(WeaveSides.ENERGY, Direction.NORTH, WeaveSides.IN, WeaveSides.HALF);
                    long b1 = b.storeStored();
                    io.moveForTest();
                    long half = b.storeStored() - b1;
                    h.assertTrue(half > 0 && half <= WeaveSides.perMoveEnergy(perMove, WeaveSides.HALF), "a Half move gave " + half);
                })
                .thenSucceed();
    }

    static void oldSave(GameTestHelper h) {
        WeaveTile io = WeaveGameTests.place(h, true, 2, new BlockPos(2, 1, 2));
        io.sidePartForTest(Direction.WEST, false, YELLOW, WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.OUT).withPriority(3));
        io.sideModeForTest(WeaveSides.ENERGY, Direction.EAST, WeaveSides.MODE_OUT, YELLOW, YELLOW);
        CompoundTag tag = new CompoundTag();
        io.writeExtraNBT(tag);
        // the new save keeps the energy side
        WeaveTile again = WeaveGameTests.place(h, true, 2, new BlockPos(2, 1, 0));
        again.readExtraNBT(tag.copy());
        h.assertTrue(again.sideMode(WeaveSides.ENERGY, Direction.EAST.ordinal()) == WeaveSides.MODE_OUT
                && again.dirState(WeaveSides.ENERGY, Direction.EAST, WeaveSides.OUT).colour() == YELLOW, "energy Out east saved");
        // a save from before #81: no "e" on any side
        CompoundTag weave = tag.getCompound("weave").orElseThrow();
        ListTag sides = weave.getList("io").orElseThrow();
        for (var t : sides) if (t instanceof CompoundTag c) c.remove("e");
        h.assertTrue(!tag.getCompound("weave").orElseThrow().getList("io").orElseThrow().getCompoundOrEmpty(5).contains("e"), "the test tag has no energy");
        WeaveTile old = WeaveGameTests.place(h, true, 2, new BlockPos(2, 1, 4));
        old.readExtraNBT(tag);
        for (Direction d : Direction.values())
            h.assertTrue(old.sideMode(WeaveSides.ENERGY, d.ordinal()) == WeaveSides.OFF, "energy Off on " + d);
        int[] w = old.sidePartState(Direction.WEST, false);
        WeaveTile.DirState ws = old.dirState(WeaveSides.ITEMS, Direction.WEST, WeaveSides.OUT);
        h.assertTrue(w[0] == 1 && w[1] == WeaveLogic.OUT && w[2] == YELLOW && ws.flow().priority() == 3, "items West as before " + java.util.Arrays.toString(w));
        h.succeed();
    }
}
