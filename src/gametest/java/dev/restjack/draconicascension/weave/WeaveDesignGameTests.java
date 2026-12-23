package dev.restjack.draconicascension.weave;

import com.google.gson.JsonObject;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/**
 * #81: Weave designs on the Crystal Binder. Copy from one I/O (Settings button) and Paste on another: sides with every
 * setting, a thread where the same block sits at the same offset, a thread left out where it doesn't, colour names on
 * unnamed colours. "Keep my colours": a colour the target had picked stays. Tap to Tap goes front to front and the
 * thread turns with it. #319: an I/O design turns by the player's facing at copy and paste; an old design without one
 * pastes to the same world sides.
 */
public final class WeaveDesignGameTests {
    private WeaveDesignGameTests() {}

    private static final int BLUE = DyeColor.BLUE.getId(), RED = DyeColor.RED.getId(), GREEN = DyeColor.GREEN.getId();

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("weave_design_copy_paste", DAGameTests.AIR_9x5x9, 20, WeaveDesignGameTests::copyPaste),
                new DAGameTests.Test("weave_design_keep_colours", DAGameTests.AIR_9x5x9, 20, WeaveDesignGameTests::keepColours),
                new DAGameTests.Test("weave_design_tap_turns", DAGameTests.AIR_9x5x9, 20, WeaveDesignGameTests::tapTurns),
                new DAGameTests.Test("weave_design_io_turns", DAGameTests.AIR_9x5x9, 20, WeaveDesignGameTests::ioTurns));
    }

    private static ServerPlayer withBinder(GameTestHelper h) {
        ServerPlayer p = WeaveGameTests.player(h);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("draconicevolution:crystal_binder"))));
        return p;
    }

    private static void act(WeaveTile t, ServerPlayer p, String a) {
        JsonObject m = new JsonObject();
        m.addProperty("a", a);
        t.action(p, m);
    }

    /**
     * I/O A: items In on the chest south of it (blue, priority 4, a filter), redstone Out west (red, Inverted), a thread
     * to a chest 3 east, a thread to a chest 2 north, blue named "Ore". I/O B has a chest 3 east only. Paste: both
     * sides, the east thread, the north one left out, blue named "Ore" on B.
     */
    static void copyPaste(GameTestHelper h) {
        BlockPos aAt = new BlockPos(2, 1, 2), bAt = new BlockPos(2, 1, 6);
        h.setBlock(aAt.south(), Blocks.CHEST);
        h.setBlock(aAt.east(3), Blocks.CHEST);
        h.setBlock(aAt.north(2), Blocks.CHEST);
        h.setBlock(bAt.east(3), Blocks.CHEST);
        WeaveTile a = WeaveGameTests.place(h, true, 2, aAt);
        WeaveTile b = WeaveGameTests.place(h, true, 2, bAt);
        ServerPlayer p = withBinder(h);
        a.test().sidePartForTest(Direction.SOUTH, false, BLUE, WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.IN).withPriority(4)
                .withFilterMode(1).withFilter(List.of("minecraft:cobblestone")));
        a.test().sideModeForTest(WeaveSides.REDSTONE, Direction.WEST, WeaveSides.MODE_OUT, RED, RED);
        WeaveGameTests.clickDir(a, p, Direction.WEST.ordinal(), WeaveSides.REDSTONE, WeaveSides.OUT, "inv", true);
        a.test().binderForTest(p, h.absolutePos(aAt.east(3)), Direction.UP, null);
        a.test().binderForTest(p, h.absolutePos(aAt.north(2)), Direction.UP, null);
        h.assertTrue(a.threadCount() == 2, "A's two threads");
        JsonObject name = new JsonObject();
        name.addProperty("a", "cname");
        name.addProperty("i", BLUE);
        name.addProperty("v", "Ore");
        a.action(p, name);

        act(a, p, "dcopy");
        CompoundTag d = Weave.design(p.getMainHandItem());
        h.assertTrue(d != null && d.getIntOr("ns", 0) == 2 && d.getIntOr("nt", 0) == 2, "design on the Binder: " + d);
        act(b, p, "dpaste");

        WeaveTestAccess.DirState items = b.test().dirState(WeaveSides.ITEMS, Direction.SOUTH, WeaveSides.IN);
        h.assertTrue(items.on() && items.colour() == BLUE && items.flow().priority() == 4 && items.flow().filter().equals(List.of("minecraft:cobblestone")),
                "items In south: " + items);
        h.assertTrue(items.face() == Direction.NORTH.ordinal(), "the touching face: " + items.face());
        WeaveTestAccess.DirState red = b.test().dirState(WeaveSides.REDSTONE, Direction.WEST, WeaveSides.OUT);
        h.assertTrue(red.on() && red.colour() == RED && red.invert(), "redstone Out west, Inverted: " + red);
        h.assertTrue(b.threadCount() == 1 && b.test().threadTarget(0).equals(h.absolutePos(bAt.east(3))), "only the east thread: " + b.threadCount());
        h.assertTrue(b.test().threadDir(0, WeaveSides.ITEMS, WeaveSides.IN).on(), "the thread's items In");
        h.assertTrue("Ore".equals(b.channelName(BLUE)), "blue named on B: " + b.channelName(BLUE));
        WeaveDesigns.Pasted again = b.designs.applyDesign(d, false, p);
        h.assertTrue(again.sides() == 2 && again.threads() == 1 && again.leftOut() == 1, "counts: " + again);
        h.assertTrue(b.threadCount() == 1, "pasting twice makes no second thread");
        h.succeed();
    }

    /** B's north items Out was red (picked); with "keep my colours" on it stays red, its east side takes the design's green. */
    static void keepColours(GameTestHelper h) {
        BlockPos aAt = new BlockPos(2, 1, 2), bAt = new BlockPos(2, 1, 6);
        WeaveTile a = WeaveGameTests.place(h, true, 2, aAt);
        WeaveTile b = WeaveGameTests.place(h, true, 2, bAt);
        ServerPlayer p = withBinder(h);
        a.test().sideModeForTest(WeaveSides.ITEMS, Direction.NORTH, WeaveSides.MODE_OUT, GREEN, GREEN);
        a.test().sideModeForTest(WeaveSides.ITEMS, Direction.EAST, WeaveSides.MODE_OUT, GREEN, GREEN);
        b.test().sideModeForTest(WeaveSides.ITEMS, Direction.NORTH, WeaveSides.MODE_OUT, RED, RED);
        act(a, p, "dcopy");
        act(a, p, "dkeep");
        h.assertTrue(Weave.keepColours(p.getMainHandItem()), "the toggle is on the Binder");
        act(b, p, "dpaste");
        h.assertTrue(b.test().dirState(WeaveSides.ITEMS, Direction.NORTH, WeaveSides.OUT).colour() == RED, "kept red");
        WeaveTestAccess.DirState east = b.test().dirState(WeaveSides.ITEMS, Direction.EAST, WeaveSides.OUT);
        h.assertTrue(east.on() && east.colour() == GREEN, "east takes the design's green: " + east);
        act(a, p, "dkeep");
        act(b, p, "dpaste");
        h.assertTrue(b.test().dirState(WeaveSides.ITEMS, Direction.NORTH, WeaveSides.OUT).colour() == GREEN, "toggle off: the design's green");
        h.succeed();
    }

    /** Tap A faces north (chest there, items In blue, a thread to a chest 4 north); Tap B faces east: front to front, the thread 4 east. */
    static void tapTurns(GameTestHelper h) {
        BlockPos aAt = new BlockPos(2, 1, 5), bAt = new BlockPos(4, 1, 7);
        h.setBlock(aAt.north(), Blocks.CHEST);
        h.setBlock(aAt.north(4), Blocks.CHEST);
        h.setBlock(bAt.east(), Blocks.CHEST);
        h.setBlock(bAt.east(4), Blocks.CHEST);
        WeaveTile a = WeaveTapGameTests.tap(h, 1, aAt, Direction.NORTH);
        WeaveTile b = WeaveTapGameTests.tap(h, 1, bAt, Direction.EAST);
        ServerPlayer p = withBinder(h);
        a.test().sidePartForTest(Direction.NORTH, false, BLUE, WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.IN));
        a.test().binderForTest(p, h.absolutePos(aAt.north(4)), Direction.UP, null);
        act(a, p, "dcopy");
        act(b, p, "dpaste");
        WeaveTestAccess.DirState front = b.test().dirState(WeaveSides.ITEMS, Direction.EAST, WeaveSides.IN);
        h.assertTrue(front.on() && front.colour() == BLUE && front.face() == Direction.WEST.ordinal(), "front to front: " + front);
        h.assertTrue(!b.test().dirState(WeaveSides.ITEMS, Direction.NORTH, WeaveSides.IN).on(), "nothing on a Tap's other side");
        h.assertTrue(b.threadCount() == 1 && b.test().threadTarget(0).equals(h.absolutePos(bAt.east(4))), "the thread turned east");
        h.succeed();
    }

    /**
     * #319: I/O A has items In on a chest south and a thread to a chest 3 east, copied facing north. Pasted on B facing
     * east (a quarter turn): items In west, the thread 3 south. The same design without its facing (copied before
     * #319) pasted on C: the same world sides, the thread 3 east.
     */
    static void ioTurns(GameTestHelper h) {
        BlockPos aAt = new BlockPos(1, 1, 1), bAt = new BlockPos(6, 1, 4), cAt = new BlockPos(1, 1, 5);
        h.setBlock(aAt.south(), Blocks.CHEST);
        h.setBlock(aAt.east(3), Blocks.CHEST);
        h.setBlock(bAt.west(), Blocks.CHEST);
        h.setBlock(bAt.south(3), Blocks.CHEST);
        h.setBlock(cAt.south(), Blocks.CHEST);
        h.setBlock(cAt.east(3), Blocks.CHEST);
        WeaveTile a = WeaveGameTests.place(h, true, 2, aAt);
        WeaveTile b = WeaveGameTests.place(h, true, 2, bAt);
        WeaveTile c = WeaveGameTests.place(h, true, 2, cAt);
        ServerPlayer p = withBinder(h);
        a.test().sidePartForTest(Direction.SOUTH, false, BLUE, WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.IN));
        a.test().binderForTest(p, h.absolutePos(aAt.east(3)), Direction.UP, null);
        p.setYRot(180); // facing north
        act(a, p, "dcopy");
        CompoundTag d = Weave.design(p.getMainHandItem());
        h.assertTrue(d != null && d.getIntOr("pf", -1) == Direction.NORTH.get3DDataValue(), "the design keeps the facing: " + d);

        p.setYRot(-90); // facing east
        act(b, p, "dpaste");
        WeaveTestAccess.DirState west = b.test().dirState(WeaveSides.ITEMS, Direction.WEST, WeaveSides.IN);
        h.assertTrue(west.on() && west.colour() == BLUE && west.face() == Direction.EAST.ordinal(), "south turned to west: " + west);
        h.assertTrue(!b.test().dirState(WeaveSides.ITEMS, Direction.SOUTH, WeaveSides.IN).on(), "nothing left on the south");
        h.assertTrue(b.threadCount() == 1 && b.test().threadTarget(0).equals(h.absolutePos(bAt.south(3))), "the thread turned south: " + b.threadCount());

        CompoundTag old = d.copy();
        old.remove("pf");
        old.putInt("v", 1);
        c.designs.applyDesign(old, false, p);
        h.assertTrue(c.test().dirState(WeaveSides.ITEMS, Direction.SOUTH, WeaveSides.IN).on(), "an old design: the same world side");
        h.assertTrue(c.threadCount() == 1 && c.test().threadTarget(0).equals(h.absolutePos(cAt.east(3))), "an old design: the thread stays east");
        h.succeed();
    }
}
