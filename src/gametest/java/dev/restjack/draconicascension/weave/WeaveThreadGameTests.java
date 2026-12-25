package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** #189: Weave Threads: the Binder makes them with a smart default, they move items at most at Half, break and get fixed, old cards become threads. */
public final class WeaveThreadGameTests {
    private WeaveThreadGameTests() {}

    private static final int GREEN = DyeColor.GREEN.getId();

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("weave_thread_binder_smart", DAGameTests.AIR_20x4x5, 20, WeaveThreadGameTests::binderSmart),
                new DAGameTests.Test("weave_thread_moves_at_half", DAGameTests.AIR_9x5x9, 100, WeaveThreadGameTests::movesAtHalf),
                new DAGameTests.Test("weave_thread_broken_fixed", DAGameTests.AIR_9x5x9, 100, WeaveThreadGameTests::brokenFixed),
                new DAGameTests.Test("weave_thread_old_wireless_card", DAGameTests.AIR_5x4x5, 100, WeaveThreadGameTests::oldWirelessCard),
                new DAGameTests.Test("weave_thread_scroll", DAGameTests.AIR_9x5x9, 20, WeaveThreadGameTests::scroll),
                new DAGameTests.Test("weave_thread_ward_later", DAGameTests.AIR_32x4x32, 500, WeaveThreadGameTests::wardLater),
                new DAGameTests.Test("weave_strands_hidden_from_strangers", DAGameTests.AIR_9x5x9, 100, WeaveThreadGameTests::strandsHidden));
    }

    private static void click(GameTestHelper h, WeaveTile io, ServerPlayer p, BlockPos rel, Direction face) {
        io.test().binderForTest(p, h.absolutePos(rel), face, null);
    }

    /**
     * A Wyvern I/O (4 threads, 12 blocks): a chest gets items In; a lamp is refused (a thread can't give power); a
     * furnace's top gets items Out on the chest's colour, its bottom items In on another, its side items Out with the
     * fuel filter. A fifth thread is refused (full); a Drake I/O can't reach 14 blocks.
     */
    static void binderSmart(GameTestHelper h) {
        WeaveTile io = WeaveGameTests.place(h, true, 1, new BlockPos(1, 1, 2));
        BlockPos chest = new BlockPos(4, 1, 2), lamp = new BlockPos(4, 1, 0), furnace = new BlockPos(7, 1, 2), chest2 = new BlockPos(9, 1, 2);
        h.setBlock(chest, Blocks.CHEST);
        h.setBlock(lamp, Blocks.REDSTONE_LAMP);
        h.setBlock(furnace, Blocks.FURNACE);
        h.setBlock(chest2, Blocks.CHEST);
        ServerPlayer p = WeaveGameTests.player(h);
        click(h, io, p, chest, Direction.UP);
        h.assertTrue(io.threadCount() == 1, "chest thread made");
        WeaveTestAccess.DirState c = io.test().threadDir(0, WeaveSides.ITEMS, WeaveSides.IN);
        h.assertTrue(c.on() && !io.test().threadDir(0, WeaveSides.ITEMS, WeaveSides.OUT).on(), "a chest: items In");
        click(h, io, p, lamp, Direction.UP);
        h.assertTrue(io.threadCount() == 1, "a lamp gets no thread");
        click(h, io, p, furnace, Direction.UP);
        click(h, io, p, furnace, Direction.DOWN);
        click(h, io, p, furnace, Direction.NORTH);
        h.assertTrue(io.threadCount() == 4, "three furnace threads: " + io.threadCount());
        WeaveTestAccess.DirState top = io.test().threadDir(1, WeaveSides.ITEMS, WeaveSides.OUT), bottom = io.test().threadDir(2, WeaveSides.ITEMS, WeaveSides.IN),
                side = io.test().threadDir(3, WeaveSides.ITEMS, WeaveSides.OUT);
        h.assertTrue(top.on() && top.colour() == c.colour(), "top: items Out on the chest's colour " + top.colour() + " vs " + c.colour());
        h.assertTrue(bottom.on() && bottom.colour() != top.colour(), "bottom: items In on another colour");
        h.assertTrue(side.on() && side.flow().filterMode() == 1 && side.flow().filter().equals(List.of(WeaveThreads.FUEL_TAG)), "side: fuel " + side.flow());
        h.assertTrue(side.colour() != top.colour(), "fuel has its own colour");
        h.assertTrue(side.speed() == WeaveSides.HALF, "threads run at Half: " + side.speed());
        click(h, io, p, chest2, Direction.UP);
        h.assertTrue(io.threadCount() == 4, "a fifth thread is refused");
        click(h, io, p, furnace, Direction.UP);
        h.assertTrue(io.threadCount() == 4, "the same face twice is one thread");

        WeaveTile drake = WeaveGameTests.place(h, true, 0, new BlockPos(1, 1, 4));
        BlockPos far = new BlockPos(15, 1, 4);
        h.setBlock(far, Blocks.CHEST);
        click(h, drake, p, far, Direction.UP);
        h.assertTrue(drake.threadCount() == 0, "14 blocks is too far for a Drake I/O");
        h.succeed();
    }

    /** Chest A (not touching) has an items In thread; chest B touches the I/O with items Out on the same colour: one move takes the Half amount. */
    static void movesAtHalf(GameTestHelper h) {
        BlockPos ioAt = new BlockPos(2, 1, 2), a = new BlockPos(6, 1, 2), b = new BlockPos(2, 1, 3);
        WeaveTile io = WeaveGameTests.place(h, true, 0, ioAt);
        h.setBlock(a, Blocks.CHEST);
        h.setBlock(b, Blocks.CHEST);
        ((Container) h.getBlockEntity(a, ChestBlockEntity.class)).setItem(0, new ItemStack(Items.COBBLESTONE, 40));
        io.test().binderForTest(WeaveGameTests.player(h), h.absolutePos(a), Direction.UP, null);
        int colour = io.test().threadDir(0, WeaveSides.ITEMS, WeaveSides.IN).colour();
        io.test().sidePartForTest(Direction.SOUTH, false, colour, WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.OUT));
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    int before = WeaveFlowGameTests.count(h, b, Items.COBBLESTONE);
                    io.test().moveForTest();
                    int moved = WeaveFlowGameTests.count(h, b, Items.COBBLESTONE) - before;
                    int half = WeaveSides.perMove(false, 0, WeaveSides.HALF);
                    h.assertTrue(moved == half && half < WeaveLogic.ITEMS_PER_MOVE[0], "one move took " + moved + ", Half is " + half);
                })
                .thenSucceed();
    }

    /** A chest's thread turns broken when the chest becomes a barrel; the Binder on the same face fixes it; Jade on the block finds it. */
    static void brokenFixed(GameTestHelper h) {
        BlockPos ioAt = new BlockPos(2, 1, 2), a = new BlockPos(6, 1, 2);
        WeaveTile io = WeaveGameTests.place(h, true, 0, ioAt);
        h.setBlock(a, Blocks.CHEST);
        ServerPlayer p = WeaveGameTests.player(h);
        io.test().binderForTest(p, h.absolutePos(a), Direction.UP, null);
        h.assertTrue(WeaveTile.threadsOnto(h.getLevel(), h.absolutePos(a)).size() == 1, "Jade on the chest lists the thread");
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    io.test().moveForTest();
                    h.assertTrue(io.threadRows().get(0)[4] == 0, "the chest's thread works");
                    h.setBlock(a, Blocks.BARREL);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    io.test().moveForTest();
                    h.assertTrue(io.threadRows().get(0)[4] == 1, "a barrel instead of the chest: broken");
                    io.test().binderForTest(p, h.absolutePos(a), Direction.UP, null);
                    h.assertTrue(io.threadCount() == 1, "fixing makes no second thread");
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    io.test().moveForTest();
                    h.assertTrue(io.threadRows().get(0)[4] == 0, "fixed: the thread uses the barrel");
                })
                .thenSucceed();
    }

    /** An I/O saved with a Weave Wireless Card loads it as a redstone In thread on the card's colour, and the card item drops at the crystal. */
    static void oldWirelessCard(GameTestHelper h) {
        BlockPos ioAt = new BlockPos(2, 1, 2), lever = new BlockPos(0, 1, 0);
        WeaveTile io = WeaveGameTests.place(h, true, 1, ioAt);
        CompoundTag root = WeaveTapGameTests.oldTag(h.absolutePos(lever));
        CompoundTag c = root.getCompoundOrEmpty("weave").getListOrEmpty("wireless").getCompoundOrEmpty(0);
        c.remove("fl");
        c.putString("item", "draconicascension:weave_redstone_card");
        io.readExtraNBT(root);
        h.assertTrue(io.threadCount() == 1 && io.test().threadFace(0) == Direction.EAST.ordinal(), "one thread on the card's face");
        h.assertTrue(io.test().threadTarget(0).equals(h.absolutePos(lever)), "on the card's block");
        WeaveTestAccess.DirState d = io.test().threadDir(0, WeaveSides.REDSTONE, WeaveSides.IN);
        h.assertTrue(d.on() && d.colour() == GREEN, "redstone In on green: " + d);
        h.assertTrue(!io.test().threadDir(0, WeaveSides.ITEMS, WeaveSides.IN).on() && !io.test().threadDir(0, WeaveSides.ITEMS, WeaveSides.OUT).on(), "no items");
        h.assertTrue(io.test().looseCount() == 1, "the card waits to drop");
        h.succeedWhen(() -> {
            h.assertTrue(io.test().looseCount() == 0, "the card dropped");
            AABB box = new AABB(h.absolutePos(ioAt)).inflate(3);
            h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class, box, e -> e.getItem().is(Weave.REDSTONE_CARD.get())).size() == 1,
                    "the Weave Wireless Card lies at the crystal");
        });
    }

    /**
     * #189 / #191: the Binder's mouse wheel. On a threaded face: scroll steps the mode (a chest In to Out), sneak-scroll
     * the colour (the next one the tier allows). On the crystal: thread k is shown without a change (d 0), scroll steps
     * it (a lever's redstone In to Off and back: no Out), the packet path works for a player holding the Binder next to
     * the crystal, and a thread number past the end does nothing.
     */
    static void scroll(GameTestHelper h) {
        BlockPos ioAt = new BlockPos(2, 1, 2), chest = new BlockPos(6, 1, 2), lever = new BlockPos(2, 1, 6);
        WeaveTile io = WeaveGameTests.place(h, true, 1, ioAt);
        h.setBlock(chest, Blocks.CHEST);
        h.setBlock(lever, Blocks.LEVER);
        ServerPlayer p = WeaveGameTests.player(h);
        click(h, io, p, chest, Direction.UP);
        click(h, io, p, lever, Direction.UP);
        h.assertTrue(io.threadCount() == 2, "two threads: " + io.threadCount());
        h.assertTrue(io.test().threadDir(1, WeaveSides.REDSTONE, WeaveSides.IN).on(), "the lever: redstone In");
        BlockPos chestAbs = h.absolutePos(chest);

        // on the chest's face
        h.assertTrue(io.threadOps.scrollThread(p, chestAbs, Direction.UP.ordinal(), 1, false) != null, "scroll on the face answers");
        h.assertTrue(io.test().threadDir(0, WeaveSides.ITEMS, WeaveSides.OUT).on() && !io.test().threadDir(0, WeaveSides.ITEMS, WeaveSides.IN).on(), "chest In -> Out");
        int c = io.test().threadDir(0, WeaveSides.ITEMS, WeaveSides.OUT).colour();
        io.threadOps.scrollThread(p, chestAbs, Direction.UP.ordinal(), 1, true);
        int c2 = io.test().threadDir(0, WeaveSides.ITEMS, WeaveSides.OUT).colour();
        h.assertTrue(c2 == WeaveLogic.nextColour(WeaveConfig.tuning(), 1, c, 1) && c2 != c, "sneak-scroll: next colour " + c + " -> " + c2);
        h.assertTrue(WeaveLogic.colourAllowed(WeaveConfig.tuning(), 1, c2), "a colour the tier allows");
        h.assertTrue(io.test().threadDir(0, WeaveSides.ITEMS, WeaveSides.OUT).on(), "the colour step keeps the mode");

        // on the crystal: thread 2 (the lever)
        h.assertTrue(io.threadOps.scrollPicked(p, 1, 0) != null, "picking shows the thread");
        h.assertTrue(io.test().threadDir(1, WeaveSides.REDSTONE, WeaveSides.IN).on(), "picking changes nothing");
        io.threadOps.scrollPicked(p, 1, 1);
        h.assertTrue(!io.test().threadDir(1, WeaveSides.REDSTONE, WeaveSides.IN).on() && !io.test().threadDir(1, WeaveSides.REDSTONE, WeaveSides.OUT).on(), "lever In -> Off");
        io.threadOps.scrollPicked(p, 1, 1);
        h.assertTrue(io.test().threadDir(1, WeaveSides.REDSTONE, WeaveSides.IN).on() && !io.test().threadDir(1, WeaveSides.REDSTONE, WeaveSides.OUT).on(),
                "lever Off -> In (a thread never gives power)");
        h.assertTrue(io.test().threadDir(0, WeaveSides.ITEMS, WeaveSides.OUT).on(), "the other thread is untouched");
        h.assertTrue(io.threadOps.scrollPicked(p, 2, 1) == null && io.threadOps.scrollPicked(p, -1, 1) == null, "no thread 3");

        // the packet from a player holding the Binder next to the crystal: thread 1 (the chest) Out -> Off
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("draconicevolution:crystal_binder"))));
        BlockPos abs = h.absolutePos(ioAt);
        p.snapTo(abs.getX() + 1.5, abs.getY(), abs.getZ() + 0.5);
        WeaveStrands.scroll(p, new WeaveStrands.Scroll(abs, WeaveStrands.PICKED, 1, false));
        h.assertTrue(!io.test().threadDir(0, WeaveSides.ITEMS, WeaveSides.OUT).on() && !io.test().threadDir(0, WeaveSides.ITEMS, WeaveSides.IN).on(), "packet: chest Out -> Off");
        WeaveStrands.scroll(p, new WeaveStrands.Scroll(abs, WeaveStrands.PICKED, 0, false));
        h.assertTrue(!io.test().threadDir(0, WeaveSides.ITEMS, WeaveSides.IN).on(), "packet with d 0 only shows");
        h.succeed();
    }

    /**
     * #192: a chest's items In thread works; another player's Creative Ward Crystal is put in the chest's chunk later.
     * The thread was there first, so it keeps working. The same crystal loaded as from a save made before paint times
     * were kept counts as warded from the start: within a few seconds the thread stops and says "protected" (Binder
     * line code 2, Jade, status line) and moves nothing. The ward is taken away: the thread works again on the next check.
     */
    static void wardLater(GameTestHelper h) {
        BlockPos zero = h.absolutePos(BlockPos.ZERO);
        // rel (16, 1, 16) always lies in a chunk the 32 x 32 box holds whole; the chest sits next to the ward in that chunk
        BlockPos wardAbs = h.absolutePos(new BlockPos(16, 1, 16));
        BlockPos chestAbs = (wardAbs.getX() & 15) == 15 ? wardAbs.west() : wardAbs.east();
        BlockPos ward = wardAbs.subtract(zero), a = chestAbs.subtract(zero);
        BlockPos ioAt = a.offset(0, 0, -4), b = ioAt.north();
        WeaveTile io = WeaveGameTests.place(h, true, 0, ioAt);
        h.setBlock(a, Blocks.CHEST);
        h.setBlock(b, Blocks.CHEST);
        ((Container) h.getBlockEntity(a, ChestBlockEntity.class)).setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        io.test().binderForTest(WeaveGameTests.player(h), chestAbs, Direction.UP, null);
        h.assertTrue(io.threadCount() == 1, "thread made");
        io.test().ownerForTest(java.util.UUID.randomUUID());
        int colour = io.test().threadDir(0, WeaveSides.ITEMS, WeaveSides.IN).colour();
        io.test().sidePartForTest(Direction.NORTH, false, colour, WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.OUT));
        int[] before = new int[1];
        String stranger = java.util.UUID.randomUUID().toString();
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    int n = WeaveFlowGameTests.count(h, b, Items.COBBLESTONE);
                    io.test().moveForTest();
                    h.assertTrue(WeaveFlowGameTests.count(h, b, Items.COBBLESTONE) > n, "the thread moves items before the ward");
                    h.assertTrue(io.threadRows().get(0)[4] == 0, "the thread works");
                    h.setBlock(ward, dev.restjack.draconicascension.ward.WardCrystals.CREATIVE.get());
                    CompoundTag wt = new CompoundTag();
                    wt.putString("wc_owner", stranger);
                    h.getBlockEntity(ward, dev.restjack.draconicascension.ward.WardCrystalTile.class).readExtraNBT(wt);
                })
                .thenWaitUntil(() -> h.assertTrue(h.getBlockEntity(ward, dev.restjack.draconicascension.ward.WardCrystalTile.class).active(), "the ward is on"))
                .thenIdle(3 * WeaveThreads.WARD_GAP)
                .thenExecute(() -> {
                    h.assertTrue(io.threadRows().get(0)[4] == 0, "a ward painted after the thread was made: the thread keeps working");
                    int n = WeaveFlowGameTests.count(h, b, Items.COBBLESTONE);
                    io.test().moveForTest();
                    h.assertTrue(WeaveFlowGameTests.count(h, b, Items.COBBLESTONE) > n, "it still moves items");
                    h.assertTrue(WeaveThreadOps.foreignWard(h.getLevel(), chestAbs, WeaveGameTests.player(h)), "the ward was there first for a new thread: the Binder refuses it");
                    // the same crystal as loaded from a save made before paint times: its chunk counts as warded first
                    CompoundTag old = new CompoundTag();
                    old.putString("wc_owner", stranger);
                    old.putLongArray("wc_w", new long[]{dev.restjack.draconicascension.ward.WardLogic.key(0, 0)});
                    var w = h.getBlockEntity(ward, dev.restjack.draconicascension.ward.WardCrystalTile.class);
                    w.readExtraNBT(old);
                    h.assertValueEqual(w.wardedSince(chestAbs.getX() >> 4, chestAbs.getZ() >> 4), 0L, "an old save's chunk: warded from the start");
                })
                .thenWaitUntil(() -> h.assertTrue(io.threadRows().get(0)[4] == 2, "the ward's chunk: the thread turns protected"))
                .thenExecute(() -> {
                    h.assertValueEqual(io.statusLine().key(), WeaveLogic.SUM + "protected", "status line");
                    h.assertTrue(io.threadParts().get(0)[5] == 2, "Jade on the crystal: protected");
                    h.assertTrue(WeaveTile.threadsOnto(h.getLevel(), chestAbs).get(0)[5] == 2, "Jade on the chest: protected");
                    before[0] = WeaveFlowGameTests.count(h, b, Items.COBBLESTONE);
                    io.test().moveForTest();
                    h.assertTrue(WeaveFlowGameTests.count(h, b, Items.COBBLESTONE) == before[0], "a protected thread moves nothing");
                    h.setBlock(ward, Blocks.AIR);
                })
                .thenWaitUntil(() -> h.assertTrue(io.threadRows().get(0)[4] == 0, "the ward went: the thread works again"))
                .thenExecute(() -> {
                    int n = WeaveFlowGameTests.count(h, b, Items.COBBLESTONE);
                    io.test().moveForTest();
                    h.assertTrue(WeaveFlowGameTests.count(h, b, Items.COBBLESTONE) > n, "it moves items again");
                    h.assertTrue(!io.statusLine().key().equals(WeaveLogic.SUM + "protected"), "status line no longer protected");
                })
                .thenSucceed();
    }

    /**
     * #659: an I/O with a chest thread, linked to a second I/O, both owned by one player. The Binder data sent to the
     * owner holds the link and the thread; a player from another team gets neither (plain crystals, no targets).
     */
    static void strandsHidden(GameTestHelper h) {
        BlockPos ioAt = new BlockPos(2, 1, 2), chest = new BlockPos(4, 1, 2);
        WeaveTile io = WeaveGameTests.place(h, true, 0, ioAt);
        WeaveTile other = WeaveGameTests.place(h, true, 0, new BlockPos(2, 1, 6));
        h.setBlock(chest, Blocks.CHEST);
        ServerPlayer owner = WeaveGameTests.player(h), stranger = WeaveGameTests.player(h);
        io.test().binderForTest(owner, h.absolutePos(chest), Direction.UP, null);
        h.assertTrue(io.threadCount() == 1, "thread made");
        io.test().ownerForTest(owner.getUUID());
        other.test().ownerForTest(owner.getUUID());
        io.test().linkForTest(other);
        BlockPos at = h.absolutePos(ioAt), to = h.absolutePos(new BlockPos(2, 1, 6));
        h.startSequence()
                .thenWaitUntil(() -> {
                    com.google.gson.JsonObject o = WeaveStrands.near(h.getLevel(), at, owner);
                    h.assertTrue(rows(o.getAsJsonArray("t"), at) == 1, "the owner gets the thread");
                    h.assertTrue(rows(o.getAsJsonArray("l"), at) + rows(o.getAsJsonArray("l"), to) == 1, "the owner gets the link");
                })
                .thenExecute(() -> {
                    com.google.gson.JsonObject o = WeaveStrands.near(h.getLevel(), at, stranger);
                    h.assertTrue(rows(o.getAsJsonArray("t"), at) == 0, "another team gets no thread targets");
                    h.assertTrue(rows(o.getAsJsonArray("l"), at) + rows(o.getAsJsonArray("l"), to) == 0, "another team gets no link layout");
                })
                .thenSucceed();
    }

    /** Rows (other tests' crystals may be in range too) that start at {@code p}. */
    private static int rows(com.google.gson.JsonArray a, BlockPos p) {
        int n = 0;
        for (var e : a) {
            com.google.gson.JsonArray r = e.getAsJsonArray();
            if (r.get(0).getAsInt() == p.getX() && r.get(1).getAsInt() == p.getY() && r.get(2).getAsInt() == p.getZ()) n++;
        }
        return n;
    }
}
