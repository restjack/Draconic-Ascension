package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.AttachFace;

import java.util.List;

/**
 * Crystal Weave #187: the side model with a mode, an In and an Out colour per side and type, and settings per
 * direction. A #185 save (one item and one fluid part per side, Stock included) loads into the right directions with
 * every value and keeps them through a new save; a Both side sends on one colour and takes on another; an In speed
 * below Max moves less per move; an Out filter stops what it denies; a redstone Out's power level.
 */
public final class WeaveSidesGameTests {
    private WeaveSidesGameTests() {}

    private static final int BLUE = DyeColor.BLUE.getId(), RED = DyeColor.RED.getId(), GREEN = DyeColor.GREEN.getId(),
            YELLOW = DyeColor.YELLOW.getId();
    private static final int R = WeaveSides.REDSTONE, I = WeaveSides.ITEMS, F = WeaveSides.FLUIDS, IN = WeaveSides.IN, OUT = WeaveSides.OUT;

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("weave_185_save_loads", DAGameTests.AIR_5x4x5, 20, WeaveSidesGameTests::save185),
                new DAGameTests.Test("weave_both_side_swaps", DAGameTests.AIR_9x5x9, 300, WeaveSidesGameTests::bothSwap),
                new DAGameTests.Test("weave_in_speed_paces", DAGameTests.AIR_9x5x9, 60, WeaveSidesGameTests::speed),
                new DAGameTests.Test("weave_out_filter", DAGameTests.AIR_9x5x9, 300, WeaveSidesGameTests::outFilter),
                new DAGameTests.Test("weave_power_level", DAGameTests.AIR_9x5x9, 100, WeaveSidesGameTests::power),
                new DAGameTests.Test("weave_link_strands", DAGameTests.AIR_9x5x9, 100, WeaveSidesGameTests::strands));
    }

    /**
     * #188: I/O A (items In on red) - Relay - I/O B (items Out on red, redstone In on blue): both links carry red items
     * from A toward B; blue redstone has no Out, so it is on no link. Turning A's side off clears the strands.
     */
    static void strands(GameTestHelper h) {
        WeaveTile a = WeaveGameTests.place(h, true, 0, new BlockPos(1, 1, 4));
        WeaveTile r = WeaveGameTests.place(h, false, 0, new BlockPos(4, 1, 4));
        WeaveTile b = WeaveGameTests.place(h, true, 0, new BlockPos(7, 1, 4));
        a.test().sideModeForTest(I, Direction.EAST, WeaveSides.MODE_IN, RED, RED);
        b.test().sideModeForTest(I, Direction.WEST, WeaveSides.MODE_OUT, RED, RED);
        b.test().sideModeForTest(R, Direction.UP, WeaveSides.MODE_IN, BLUE, BLUE);
        a.test().linkForTest(r);
        r.test().linkForTest(b);
        var level = h.getLevel();
        List<WeaveLinkChannels.Strand> want = List.of(new WeaveLinkChannels.Strand(I, RED, true, false));
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(WeaveStrands.on(level, a.getBlockPos(), r.getBlockPos()).equals(want),
                            "A to Relay: " + WeaveStrands.on(level, a.getBlockPos(), r.getBlockPos()));
                    h.assertTrue(WeaveStrands.on(level, r.getBlockPos(), b.getBlockPos()).equals(want),
                            "Relay to B: " + WeaveStrands.on(level, r.getBlockPos(), b.getBlockPos()));
                    h.assertTrue(WeaveStrands.on(level, b.getBlockPos(), r.getBlockPos()).equals(List.of(new WeaveLinkChannels.Strand(I, RED, false, true))),
                            "seen from B it comes in");
                })
                .thenExecute(() -> a.test().sideModeForTest(I, Direction.EAST, WeaveSides.OFF, RED, RED))
                .thenWaitUntil(() -> h.assertTrue(WeaveStrands.on(level, a.getBlockPos(), r.getBlockPos()).isEmpty(), "no In: no strand"))
                .thenSucceed();
    }

    /** A #185 item or fluid part as it was saved: on, colour, face, flow. */
    private static CompoundTag part185(boolean on, int colour, Direction face, WeaveCard.Flow flow) {
        CompoundTag c = new CompoundTag();
        c.putBoolean("on", on);
        c.putInt("c", colour);
        c.putInt("face", face.ordinal());
        c.put("fl", flow.save());
        return c;
    }

    /** A Weave I/O tag as #185 saved it: redstone sides plus "items" / "fluids" on some sides. */
    static CompoundTag tag185() {
        CompoundTag root = WeaveTapGameTests.oldTag(BlockPos.ZERO);
        ListTag sides = root.getCompoundOrEmpty("weave").getListOrEmpty("sides");
        // East (5): items Out on blue, priority 4, round-robin, Deny filter, face Up
        sides.getCompoundOrEmpty(5).put("items", part185(true, BLUE, Direction.UP,
                new WeaveCard.Flow(WeaveLogic.OUT, 4, true, 64, 2, List.of("minecraft:dirt", "#c:ingots"))));
        // West (4): items In on yellow; fluids Stock 8000 mB on green
        sides.getCompoundOrEmpty(4).put("items", part185(true, YELLOW, Direction.EAST, WeaveCard.Flow.DEFAULT.withPriority(-2)));
        sides.getCompoundOrEmpty(4).put("fluids", part185(true, GREEN, Direction.EAST,
                WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.STOCK).withStock(8000)));
        // South (3): items set but Off, saved as Out on red with a filter: kept on the Out direction
        sides.getCompoundOrEmpty(3).put("items", part185(false, RED, Direction.NORTH,
                WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.OUT).withFilterMode(1).withFilter(List.of("minecraft:stone"))));
        return root;
    }

    /** Every value of a #185 save is in the new model, and a save and load in the new format keeps it. */
    static void save185(GameTestHelper h) {
        WeaveTile io = WeaveGameTests.place(h, true, 3, new BlockPos(2, 1, 2));
        io.readExtraNBT(tag185());
        check185(h, io);
        CompoundTag again = new CompoundTag();
        io.writeExtraNBT(again);
        h.assertTrue(again.getCompoundOrEmpty("weave").getList("io").isPresent(), "new saves use the \"io\" key");
        WeaveTile other = WeaveGameTests.place(h, true, 3, new BlockPos(2, 1, 0));
        other.readExtraNBT(again);
        check185(h, other);
        h.succeed();
    }

    private static void check185(GameTestHelper h, WeaveTile io) {
        // redstone (from before #185): Up In green, North Out blue with every Out option
        h.assertTrue(io.sideMode(R, Direction.UP.ordinal()) == WeaveSides.MODE_IN && io.test().dirState(R, Direction.UP, IN).colour() == GREEN, "Up redstone In green");
        WeaveTestAccess.DirState n = io.test().dirState(R, Direction.NORTH, OUT);
        WeaveCard.Settings s = n.settings();
        h.assertTrue(io.sideMode(R, Direction.NORTH.ordinal()) == WeaveSides.MODE_OUT && n.colour() == BLUE && s.invert() && s.threshold() == 5
                && s.toggle() && s.pulse() == 4 && s.delay() == 3 && n.set(), "North redstone Out " + s);
        h.assertTrue(n.power() == WeaveSides.POWER_SAME, "an old Out passes the strength as before");
        // East items Out
        WeaveTestAccess.DirState e = io.test().dirState(I, Direction.EAST, OUT);
        h.assertTrue(io.sideMode(I, Direction.EAST.ordinal()) == WeaveSides.MODE_OUT && e.on() && e.colour() == BLUE && e.face() == Direction.UP.ordinal(),
                "East items Out blue, face Up: " + e);
        h.assertTrue(e.flow().priority() == 4 && e.flow().roundRobin() && e.flow().filterMode() == 2
                && e.flow().filter().equals(List.of("minecraft:dirt", "#c:ingots")) && e.speed() == WeaveSides.MAX, "East items Out flow " + e.flow());
        h.assertTrue(io.test().dirState(I, Direction.EAST, IN).face() == Direction.UP.ordinal(), "the face is the side's (both directions)");
        // West items In, fluids Stock
        WeaveTestAccess.DirState w = io.test().dirState(I, Direction.WEST, IN);
        h.assertTrue(io.sideMode(I, Direction.WEST.ordinal()) == WeaveSides.MODE_IN && w.colour() == YELLOW && w.flow().priority() == -2
                && w.flow().mode() == WeaveLogic.IN, "West items In " + w);
        WeaveTestAccess.DirState wf = io.test().dirState(F, Direction.WEST, OUT);
        h.assertTrue(io.sideMode(F, Direction.WEST.ordinal()) == WeaveSides.MODE_OUT && wf.colour() == GREEN && wf.flow().mode() == WeaveLogic.STOCK
                && wf.flow().stock() == 8000, "West fluids Stock on Out " + wf);
        // South items: Off, its Out settings kept
        WeaveTestAccess.DirState so = io.test().dirState(I, Direction.SOUTH, OUT);
        h.assertTrue(io.sideMode(I, Direction.SOUTH.ordinal()) == WeaveSides.OFF && !so.on() && so.colour() == RED && so.flow().filterMode() == 1
                && so.flow().filter().equals(List.of("minecraft:stone")) && so.face() == Direction.NORTH.ordinal(), "South items kept, Off " + so);
        // untouched
        h.assertTrue(io.sideMode(I, Direction.DOWN.ordinal()) == WeaveSides.OFF && io.sideMode(F, Direction.EAST.ordinal()) == WeaveSides.OFF, "others Off");
        h.assertTrue(io.threadCount() == 1 && io.test().threadDir(0, WeaveSides.ITEMS, WeaveSides.OUT).flow().mode() == WeaveLogic.STOCK, "the card's thread");
    }

    private static ChestBlockEntity chest(GameTestHelper h, BlockPos at) {
        h.setBlock(at, Blocks.CHEST);
        return h.getBlockEntity(at, ChestBlockEntity.class);
    }

    /**
     * Chest X by I/O A (items Both: In on blue, Out on green), chest Y by I/O B (Both: In on green, Out on blue): the
     * cobblestone goes X to Y on blue and the dirt Y to X on green.
     */
    static void bothSwap(GameTestHelper h) {
        BlockPos x = new BlockPos(2, 1, 4), y = new BlockPos(6, 1, 4);
        chest(h, x).setItem(0, new ItemStack(Items.COBBLESTONE, 10));
        chest(h, y).setItem(0, new ItemStack(Items.DIRT, 10));
        WeaveTile a = WeaveGameTests.place(h, true, 0, new BlockPos(1, 1, 4)); // X on its east
        WeaveTile b = WeaveGameTests.place(h, true, 0, new BlockPos(7, 1, 4)); // Y on its west
        a.test().sideModeForTest(I, Direction.EAST, WeaveSides.BOTH, BLUE, GREEN);
        b.test().sideModeForTest(I, Direction.WEST, WeaveSides.BOTH, GREEN, BLUE);
        a.test().linkForTest(b);
        h.succeedWhen(() -> {
            h.assertTrue(WeaveFlowGameTests.count(h, y, Items.COBBLESTONE) == 10, "cobblestone in Y: " + WeaveFlowGameTests.count(h, y, Items.COBBLESTONE));
            h.assertTrue(WeaveFlowGameTests.count(h, x, Items.DIRT) == 10, "dirt in X: " + WeaveFlowGameTests.count(h, x, Items.DIRT));
        });
    }

    /** An In side at Quarter speed on a Drake I/O moves 8 / 4 = 2 items per move. */
    static void speed(GameTestHelper h) {
        BlockPos x = new BlockPos(2, 1, 4), y = new BlockPos(6, 1, 4);
        chest(h, x).setItem(0, new ItemStack(Items.COBBLESTONE, 40));
        chest(h, y);
        WeaveTile a = WeaveGameTests.place(h, true, 0, new BlockPos(1, 1, 4));
        WeaveTile b = WeaveGameTests.place(h, true, 0, new BlockPos(7, 1, 4));
        a.test().sideModeForTest(I, Direction.EAST, WeaveSides.MODE_IN, BLUE, BLUE);
        b.test().sideModeForTest(I, Direction.WEST, WeaveSides.MODE_OUT, BLUE, BLUE);
        a.test().speedForTest(I, Direction.EAST, IN, WeaveSides.QUARTER);
        a.test().linkForTest(b);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    // the I/O's own 10-tick timer may already have moved: measure this move only
                    int before = WeaveFlowGameTests.count(h, y, Items.COBBLESTONE);
                    a.test().moveForTest();
                    int moved = WeaveFlowGameTests.count(h, y, Items.COBBLESTONE) - before;
                    int want = WeaveSides.perMove(false, 0, WeaveSides.QUARTER);
                    h.assertTrue(want == 2 && moved == want, "a Quarter Drake move took " + moved + ", wanted " + want);
                })
                .thenSucceed();
    }

    /** The Out side denies dirt: only the cobblestone arrives, the dirt stays. */
    static void outFilter(GameTestHelper h) {
        BlockPos x = new BlockPos(2, 1, 4), y = new BlockPos(6, 1, 4);
        ChestBlockEntity cx = chest(h, x);
        cx.setItem(0, new ItemStack(Items.COBBLESTONE, 5));
        cx.setItem(1, new ItemStack(Items.DIRT, 5));
        chest(h, y);
        WeaveTile a = WeaveGameTests.place(h, true, 1, new BlockPos(1, 1, 4));
        WeaveTile b = WeaveGameTests.place(h, true, 1, new BlockPos(7, 1, 4));
        a.test().sideModeForTest(I, Direction.EAST, WeaveSides.MODE_IN, GREEN, GREEN);
        b.test().sideModeForTest(I, Direction.WEST, WeaveSides.MODE_OUT, GREEN, GREEN);
        var p = WeaveGameTests.player(h); // the first click makes this player the owner
        WeaveGameTests.clickDir(b, p, Direction.WEST.ordinal(), I, OUT, "fadd", "minecraft:dirt");
        WeaveGameTests.clickDir(b, p, Direction.WEST.ordinal(), I, OUT, "fmo", 2); // Deny
        a.test().linkForTest(b);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WeaveFlowGameTests.count(h, y, Items.COBBLESTONE) == 5,
                        "cobblestone across: " + WeaveFlowGameTests.count(h, y, Items.COBBLESTONE) + ", Out " + b.test().dirState(I, Direction.WEST, OUT).flow()))
                .thenIdle(30)
                .thenExecute(() -> h.assertTrue(WeaveFlowGameTests.count(h, y, Items.DIRT) == 0 && WeaveFlowGameTests.count(h, x, Items.DIRT) == 5,
                        "the denied dirt moved"))
                .thenSucceed();
    }

    /** A lever (15) on red In; the Out side's power level 8 gives 8, not 15. */
    static void power(GameTestHelper h) {
        WeaveTile a = WeaveGameTests.place(h, true, 0, new BlockPos(1, 1, 4));
        WeaveTile b = WeaveGameTests.place(h, true, 0, new BlockPos(7, 1, 4));
        BlockPos lever = new BlockPos(2, 1, 4);
        h.setBlock(lever.below(), Blocks.STONE);
        h.setBlock(lever, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.POWERED, true));
        a.test().sideForTest(Direction.EAST, false, RED);
        b.test().sideForTest(Direction.WEST, true, RED);
        WeaveGameTests.clickDir(b, WeaveGameTests.player(h), Direction.WEST.ordinal(), R, OUT, "pw", 8);
        a.test().linkForTest(b);
        h.succeedWhen(() -> h.assertTrue(b.sideOutput(Direction.WEST) == 8, "B gives " + b.sideOutput(Direction.WEST)));
    }
}
