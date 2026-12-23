package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;

/**
 * Crystal Weave #185: old Weave I/O saves load unchanged (every redstone side, card and card flow, item and fluid parts
 * Off) and the new side parts save and load; a side's item part on an I/O sends to a Weave Tap's Out part through a
 * Relay; the Crystal Binder links a Tap to a Relay, and a Tap takes one link only.
 */
public final class WeaveTapGameTests {
    private WeaveTapGameTests() {}

    private static final int BLUE = DyeColor.BLUE.getId(), RED = DyeColor.RED.getId(), GREEN = DyeColor.GREEN.getId();

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("weave_old_save_loads", DAGameTests.AIR_5x4x5, 20, WeaveTapGameTests::oldSave),
                new DAGameTests.Test("weave_side_parts_save", DAGameTests.AIR_5x4x5, 20, WeaveTapGameTests::partsSave),
                new DAGameTests.Test("weave_tap_moves_items", DAGameTests.AIR_9x5x9, 200, WeaveTapGameTests::tapMoves),
                new DAGameTests.Test("weave_tap_binder_relay", DAGameTests.AIR_9x5x9, 40, WeaveTapGameTests::binder));
    }

    static WeaveTile tap(GameTestHelper h, int tier, BlockPos at, Direction facing) {
        h.setBlock(at, Weave.TAPS.get(tier).get().defaultBlockState().setValue(WeaveTapBlock.FACING, facing));
        return h.getBlockEntity(at, WeaveTile.class);
    }

    private static CompoundTag side(WeaveCard.Settings s, boolean on, boolean set) {
        CompoundTag c = new CompoundTag();
        c.put("s", s.save());
        c.putBoolean("on", on);
        c.putBoolean("set", set);
        c.putIntArray("st", new int[]{0, -1, 0, 0, 0});
        c.putLongArray("tm", new long[]{-1, -1});
        return c;
    }

    /** A Weave I/O tag as saved before #185 (no "items" / "fluids" on the sides). */
    static CompoundTag oldTag(BlockPos card) {
        CompoundTag t = new CompoundTag();
        t.putLongArray("links", new long[0]);
        t.putString("name", "Old Weave");
        ListTag cn = new ListTag();
        for (int i = 0; i < WeaveLogic.COLOURS; i++) cn.add(StringTag.valueOf(i == RED ? "Doors" : ""));
        t.put("cn", cn);
        t.putBoolean("lock", false);
        t.putInt("cmp", BLUE);
        ListTag sides = new ListTag();
        for (int i = 0; i < 6; i++) {
            WeaveCard.Settings s = i == 2 ? new WeaveCard.Settings(2, true, BLUE, true, 5, true, 4, 3)
                    : WeaveCard.Settings.DEFAULT.with(i, false, i == 1 ? GREEN : RED);
            sides.add(side(s, i == 1 || i == 2, i == 2));
        }
        t.put("sides", sides);
        ListTag wl = new ListTag();
        CompoundTag c = side(new WeaveCard.Settings(WeaveCard.Settings.WIRELESS, false, GREEN, false, 0, false, 0, 0), true, false);
        c.putLong("at", card.asLong());
        c.putInt("face", Direction.EAST.ordinal());
        c.put("fl", new WeaveCard.Flow(WeaveLogic.STOCK, 3, true, 32, 1, List.of("minecraft:cobblestone")).save());
        c.putString("item", "draconicascension:weave_item_card");
        wl.add(c);
        t.put("wireless", wl);
        CompoundTag root = new CompoundTag();
        root.put("weave", t);
        return root;
    }

    /** An I/O saved before #185 loads every value as it was; its sides' item and fluid parts are Off. */
    static void oldSave(GameTestHelper h) {
        WeaveTile io = WeaveGameTests.place(h, true, 3, new BlockPos(2, 1, 2));
        BlockPos card = h.absolutePos(new BlockPos(0, 1, 0));
        io.readExtraNBT(oldTag(card));
        check(h, io);
        // and the same after a save and load in the new format
        CompoundTag again = new CompoundTag();
        io.writeExtraNBT(again);
        WeaveTile other = WeaveGameTests.place(h, true, 3, new BlockPos(2, 1, 0));
        other.readExtraNBT(again);
        check(h, other);
        h.succeed();
    }

    private static void check(GameTestHelper h, WeaveTile io) {
        h.assertTrue("Old Weave".equals(io.networkName()), "network name: " + io.networkName());
        h.assertTrue("Doors".equals(io.channelName(RED)), "channel name");
        h.assertTrue(io.rowOn(1) && io.card(1).colour() == GREEN && !io.card(1).out(), "side Up: In on green");
        WeaveCard.Settings s = io.card(2);
        h.assertTrue(io.rowOn(2) && io.rowSet(2) && s.out() && s.colour() == BLUE && s.invert() && s.threshold() == 5 && s.toggle()
                && s.pulse() == 4 && s.delay() == 3, "side North: Out with its options " + s);
        h.assertTrue(!io.rowOn(0) && !io.rowOn(3), "Off sides stay Off");
        // #189: the item card is now a thread (items Out, Stock), its item waiting to drop
        h.assertTrue(io.threadCount() == 1 && io.card(6).colour() == GREEN, "the item card's thread");
        WeaveTestAccess.DirState td = io.test().threadDir(0, WeaveSides.ITEMS, WeaveSides.OUT);
        WeaveCard.Flow f = td.flow();
        h.assertTrue(td.on() && f.mode() == WeaveLogic.STOCK && f.priority() == 3 && f.roundRobin() && f.stock() == 32
                && f.filter().equals(List.of("minecraft:cobblestone")), "the thread's flow " + f);
        h.assertTrue(io.test().threadFace(0) == Direction.EAST.ordinal(), "the thread's face");
        h.assertTrue(io.test().looseCount() == 1, "the card item drops at the crystal: " + io.test().looseCount());
        for (Direction d : Direction.values())
            for (boolean fluid : new boolean[]{false, true})
                h.assertTrue(io.test().sidePartState(d, fluid)[0] == 0, "side " + d + (fluid ? " fluids" : " items") + " Off");
    }

    /** A side's item and fluid parts keep mode, colour, face and flow through a save. */
    static void partsSave(GameTestHelper h) {
        WeaveTile io = WeaveGameTests.place(h, true, 2, new BlockPos(2, 1, 2));
        io.test().sidePartForTest(Direction.WEST, false, BLUE, WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.OUT).withPriority(4));
        io.test().sidePartForTest(Direction.UP, true, GREEN, WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.STOCK).withStock(8000));
        CompoundTag tag = new CompoundTag();
        io.writeExtraNBT(tag);
        WeaveTile other = WeaveGameTests.place(h, true, 2, new BlockPos(2, 1, 0));
        other.readExtraNBT(tag);
        int[] w = other.test().sidePartState(Direction.WEST, false), u = other.test().sidePartState(Direction.UP, true);
        h.assertTrue(w[0] == 1 && w[1] == WeaveLogic.OUT && w[2] == BLUE && w[3] == Direction.EAST.ordinal(), "items West " + java.util.Arrays.toString(w));
        h.assertTrue(u[0] == 1 && u[1] == WeaveLogic.STOCK && u[2] == GREEN, "fluids Up " + java.util.Arrays.toString(u));
        h.assertTrue(other.test().sidePartState(Direction.EAST, false)[0] == 0, "untouched side Off");
        h.succeed();
    }

    /**
     * Chest A touches an I/O (items In on that side, no card); chest B has a Tap on it (items Out); I/O and Tap are
     * linked through a Relay: the 20 cobblestone go from A to B.
     */
    static void tapMoves(GameTestHelper h) {
        BlockPos a = new BlockPos(2, 1, 2), b = new BlockPos(6, 1, 2), tapAt = new BlockPos(6, 1, 3);
        h.setBlock(a, Blocks.CHEST);
        h.setBlock(b, Blocks.CHEST);
        h.getBlockEntity(a, ChestBlockEntity.class).setItem(0, new ItemStack(Items.COBBLESTONE, 20));
        WeaveTile io = WeaveGameTests.place(h, true, 0, new BlockPos(1, 1, 2)); // chest A is on its east
        WeaveTile relay = WeaveGameTests.place(h, false, 0, new BlockPos(4, 1, 5));
        WeaveTile tap = tap(h, 0, tapAt, Direction.NORTH); // faces chest B
        h.assertTrue(tap.tap() && tap.tapSide() == Direction.NORTH.ordinal(), "the Tap faces north");
        io.test().sidePartForTest(Direction.EAST, false, BLUE, WeaveCard.Flow.DEFAULT);
        tap.test().sidePartForTest(Direction.NORTH, false, BLUE, WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.OUT));
        io.test().linkForTest(relay);
        tap.test().linkForTest(relay);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    // the I/O's own 10-tick timer may already have moved: measure this move only
                    int before = WeaveFlowGameTests.count(h, b, Items.COBBLESTONE);
                    io.test().moveForTest();
                    int moved = WeaveFlowGameTests.count(h, b, Items.COBBLESTONE) - before;
                    h.assertTrue(moved == WeaveLogic.ITEMS_PER_MOVE[0], "one Drake move took " + moved);
                })
                .thenWaitUntil(() -> h.assertTrue(WeaveFlowGameTests.count(h, b, Items.COBBLESTONE) == 20,
                        "not all across: " + WeaveFlowGameTests.count(h, b, Items.COBBLESTONE)))
                .thenSucceed();
    }

    private static void use(GameTestHelper h, ServerPlayer p, BlockPos rel, boolean sneak) {
        BlockPos abs = h.absolutePos(rel);
        p.setShiftKeyDown(sneak);
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(p, InteractionHand.MAIN_HAND, abs,
                new BlockHitResult(abs.getCenter(), Direction.UP, abs, false)));
    }

    /** The Crystal Binder: sneak-click the Tap, click a Relay: linked both ways. A second Relay is refused (one link). */
    static void binder(GameTestHelper h) {
        BlockPos tapAt = new BlockPos(2, 1, 2), r1 = new BlockPos(5, 1, 2), r2 = new BlockPos(5, 1, 6);
        h.setBlock(new BlockPos(2, 1, 1), Blocks.CHEST);
        WeaveTile tap = tap(h, 1, tapAt, Direction.NORTH);
        WeaveTile relay = WeaveGameTests.place(h, false, 1, r1);
        WeaveTile relay2 = WeaveGameTests.place(h, false, 1, r2);
        var binder = BuiltInRegistries.ITEM.getValue(Identifier.parse("draconicevolution:crystal_binder"));
        ServerPlayer p = WeaveGameTests.player(h);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(binder));
        h.startSequence()
                .thenExecute(() -> use(h, p, tapAt, true))
                .thenIdle(2)
                .thenExecute(() -> use(h, p, r1, false))
                .thenIdle(10)
                .thenExecute(() -> {
                    h.assertTrue(tap.links().contains(relay.getBlockPos()) && relay.links().contains(tap.getBlockPos()), "Tap and Relay linked");
                    h.assertTrue(tap.linkMax() == WeaveLogic.TAP_LINKS, "a Tap takes " + WeaveLogic.TAP_LINKS + " link");
                })
                .thenExecute(() -> use(h, p, tapAt, true))
                .thenIdle(2)
                .thenExecute(() -> use(h, p, r2, false))
                .thenIdle(10)
                .thenExecute(() -> h.assertTrue(tap.links().size() == 1 && relay2.links().isEmpty(), "the second link is refused"))
                .thenSucceed();
    }
}
