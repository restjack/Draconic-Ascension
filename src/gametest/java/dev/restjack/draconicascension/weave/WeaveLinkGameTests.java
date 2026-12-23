package dev.restjack.draconicascension.weave;

import com.google.gson.JsonObject;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/**
 * Fixes from the 2026-12 audit of the Crystal Weave. #658: a one-way link (its far end was broken or unlinked while
 * this end was not loaded) is dropped, never listed twice, shown as not working, and the Binder makes it whole.
 * #661: a block change on an item thread's block starts no network pass; one on a redstone In thread's block does.
 * #664: an old card can't make a thread onto a block a foreign Ward Crystal protects.
 */
public final class WeaveLinkGameTests {
    private WeaveLinkGameTests() {}

    private static final int RED = DyeColor.RED.getId();

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("weave_one_way_link_dropped", DAGameTests.AIR_9x5x9, 60, WeaveLinkGameTests::oneWayDropped),
                new DAGameTests.Test("weave_link_never_twice", DAGameTests.AIR_9x5x9, 20, WeaveLinkGameTests::neverTwice),
                new DAGameTests.Test("weave_notify_redstone_threads_only", DAGameTests.AIR_9x5x9, 60, WeaveLinkGameTests::notifyRedstoneOnly),
                new DAGameTests.Test("weave_old_card_protected", DAGameTests.AIR_32x4x32, 200, WeaveLinkGameTests::oldCardProtected));
    }

    /**
     * B lists A (a new crystal on the spot of one that was broken while B was away, so A does not list B back) and an
     * empty spot. The screen shows both as not working; the network walk the screen makes drops them at once.
     */
    static void oneWayDropped(GameTestHelper h) {
        WeaveTile b = WeaveGameTests.place(h, false, 0, new BlockPos(2, 1, 2));
        WeaveTile a = WeaveGameTests.place(h, false, 0, new BlockPos(6, 1, 2));
        WeaveTile c = WeaveGameTests.place(h, false, 0, new BlockPos(2, 1, 6));
        b.test().linkForTest(c); // a real link stays
        b.links().add(a.getBlockPos());
        b.links().add(h.absolutePos(new BlockPos(6, 1, 6)));
        JsonObject o = b.screenState(WeaveGameTests.player(h));
        var lk = o.getAsJsonArray("lk");
        h.assertValueEqual(lk.size(), 3, "three links on the screen");
        h.assertTrue(lk.get(0).getAsJsonObject().get("ok").getAsBoolean(), "the two-way link shows as working");
        h.assertFalse(lk.get(1).getAsJsonObject().get("ok").getAsBoolean(), "a crystal that does not list B back shows as not working");
        h.assertFalse(lk.get(2).getAsJsonObject().get("ok").getAsBoolean(), "an empty spot shows as not working");
        h.assertValueEqual(b.links(), List.of(c.getBlockPos()), "B keeps only its real link");
        h.assertTrue(c.links().equals(List.of(b.getBlockPos())) && a.links().isEmpty(), "the others are untouched");
        // the same on a network pass, with no screen open
        b.links().add(a.getBlockPos());
        b.markDirty();
        h.succeedWhen(() -> h.assertValueEqual(b.links(), List.of(c.getBlockPos()), "the next pass drops it too"));
    }

    /**
     * A one-way link on B to A: linking from A makes it whole with each end listed once, linking from B does too (not
     * "unlinked"), and unlinking then leaves no link on either. An old save that lists a link twice loads it once.
     */
    static void neverTwice(GameTestHelper h) {
        WeaveTile a = WeaveGameTests.place(h, false, 0, new BlockPos(2, 1, 2));
        WeaveTile b = WeaveGameTests.place(h, false, 0, new BlockPos(6, 1, 2));
        WeaveTile d = WeaveGameTests.place(h, false, 0, new BlockPos(2, 1, 6));
        ServerPlayer p = WeaveGameTests.player(h);
        b.links().add(a.getBlockPos());
        a.toggleLink(b, p);
        h.assertValueEqual(b.links(), List.of(a.getBlockPos()), "B lists A once");
        h.assertValueEqual(a.links(), List.of(b.getBlockPos()), "A lists B");
        a.toggleLink(b, p);
        h.assertTrue(a.links().isEmpty() && b.links().isEmpty(), "unlinked: no link left on either end");

        b.links().add(d.getBlockPos());
        b.toggleLink(d, p);
        h.assertTrue(b.links().equals(List.of(d.getBlockPos())) && d.links().equals(List.of(b.getBlockPos())), "from the listing end: made whole, not unlinked");

        CompoundTag root = new CompoundTag(), w = new CompoundTag();
        long other = h.absolutePos(new BlockPos(8, 1, 8)).asLong();
        w.putLongArray("links", new long[]{other, other});
        root.put("weave", w);
        a.readExtraNBT(root);
        h.assertValueEqual(a.links().size(), 1, "a link saved twice loads once");
        h.succeed();
    }

    /** An I/O with an item thread on a chest and a redstone In thread on a lever: only the lever's change marks it. */
    static void notifyRedstoneOnly(GameTestHelper h) {
        WeaveTile io = WeaveGameTests.place(h, true, 1, new BlockPos(4, 1, 4));
        BlockPos chest = new BlockPos(1, 1, 1), lever = new BlockPos(7, 1, 7);
        h.setBlock(chest, Blocks.CHEST);
        h.setBlock(lever, Blocks.LEVER);
        io.test().moverForTest(false, h.absolutePos(chest), Direction.UP, RED, WeaveCard.Flow.DEFAULT);
        io.test().wirelessForTest(h.absolutePos(lever), DyeColor.BLUE.getId());
        h.startSequence()
                .thenWaitUntil(() -> h.assertFalse(io.test().dirtyForTest(), "settled"))
                .thenExecute(() -> {
                    h.getLevel().updateNeighborsAt(h.absolutePos(chest), Blocks.CHEST);
                    h.assertFalse(io.test().dirtyForTest(), "a change at the item thread's chest starts no pass");
                    h.getLevel().updateNeighborsAt(h.absolutePos(lever), Blocks.LEVER);
                    h.assertTrue(io.test().dirtyForTest(), "a change at the redstone thread's lever does");
                })
                .thenSucceed();
    }

    /** A foreign Ward Crystal's chunk holds a chest: an old item card on it is refused; one on a chest outside works. */
    static void oldCardProtected(GameTestHelper h) {
        BlockPos zero = h.absolutePos(BlockPos.ZERO);
        // rel (16, 1, 16) always lies in a chunk the 32 x 32 box holds whole; the I/O and chests stand one layer up
        BlockPos wardAbs = h.absolutePos(new BlockPos(16, 1, 16));
        int minX = (wardAbs.getX() >> 4) << 4;
        boolean west = minX - 1 >= zero.getX();
        BlockPos ioAbs = new BlockPos(west ? minX + 1 : minX + 14, wardAbs.getY() + 1, wardAbs.getZ());
        BlockPos inAbs = new BlockPos(west ? minX + 3 : minX + 12, ioAbs.getY(), ioAbs.getZ());
        BlockPos outAbs = new BlockPos(west ? minX - 1 : minX + 16, ioAbs.getY(), ioAbs.getZ());
        WeaveTile io = WeaveGameTests.place(h, true, 1, ioAbs.subtract(zero));
        h.setBlock(inAbs.subtract(zero), Blocks.CHEST);
        h.setBlock(outAbs.subtract(zero), Blocks.CHEST);
        h.setBlock(wardAbs.subtract(zero), dev.restjack.draconicascension.ward.WardCrystals.CREATIVE.get());
        var ward = h.getBlockEntity(wardAbs.subtract(zero), dev.restjack.draconicascension.ward.WardCrystalTile.class);
        CompoundTag wt = new CompoundTag();
        wt.putString("wc_owner", java.util.UUID.randomUUID().toString());
        ward.readExtraNBT(wt);
        ServerPlayer p = WeaveGameTests.player(h);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(ward.active(), "the ward is on"))
                .thenExecute(() -> {
                    ItemStack card = new ItemStack(Weave.ITEM_CARD.get());
                    WeaveCard.setRemote(card, new WeaveCard.Remote(GlobalPos.of(h.getLevel().dimension(), inAbs), RED, false, Direction.UP.ordinal(),
                            WeaveCard.Flow.DEFAULT));
                    h.assertTrue(io.threadOps.insert(card, p), "the card click is handled");
                    h.assertValueEqual(io.threadCount(), 0, "no thread onto the warded chest");
                    WeaveCard.setRemote(card, new WeaveCard.Remote(GlobalPos.of(h.getLevel().dimension(), outAbs), RED, false, Direction.UP.ordinal(),
                            WeaveCard.Flow.DEFAULT));
                    io.threadOps.insert(card, p);
                    h.assertValueEqual(io.threadCount(), 1, "a thread onto the chest outside the ward");
                })
                .thenSucceed();
    }
}
