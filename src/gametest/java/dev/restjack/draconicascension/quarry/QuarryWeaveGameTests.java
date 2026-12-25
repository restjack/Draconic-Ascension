package dev.restjack.draconicascension.quarry;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.weave.Weave;
import dev.restjack.draconicascension.weave.WeaveBuiltIns;
import dev.restjack.draconicascension.weave.WeaveCard;
import dev.restjack.draconicascension.weave.WeaveTile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/**
 * #669: the Crystal Quarry's crystal on the Crystal Weave. Linked to a Weave Relay with the Binder, its Mined items
 * port gives the drops the quarry holds to a chest at a Weave I/O on the same colour (no storage next to the casings);
 * a signal on the Pause port's colour pauses it; breaking the crystal drops the link on both ends. The switch is held
 * on for this test only ({@link WeaveBuiltIns#holdOnForTest}).
 */
public final class QuarryWeaveGameTests {
    private QuarryWeaveGameTests() {}

    private static final int RED = DyeColor.RED.getId(), BLUE = DyeColor.BLUE.getId();

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("weave_builtin_quarry_items", DAGameTests.AIR_9x5x9, 200, QuarryWeaveGameTests::items),
                new DAGameTests.Test("weave_builtin_quarry_pause_kept", DAGameTests.AIR_9x5x9, 200, QuarryWeaveGameTests::pauseKept));
    }

    private static int count(GameTestHelper h, BlockPos chest) {
        ChestBlockEntity c = h.getBlockEntity(chest, ChestBlockEntity.class);
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(Items.COBBLESTONE)) n += c.getItem(i).getCount();
        return n;
    }

    static void items(GameTestHelper h) {
        WeaveBuiltIns.holdOnForTest();
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "da-test-quarry-weave"));
        QuarryTile q = QuarryGameTests.build(h, new QuarryGameTests.Site(BlockPos.ZERO, new BlockPos(2, 1, 2), QuarryMath.EAST), 0, true);
        BlockPos crystal = h.absolutePos(new BlockPos(2, 2, 2));
        h.setBlock(new BlockPos(6, 1, 2), Weave.RELAYS.get(0).get());
        h.setBlock(new BlockPos(6, 1, 6), Weave.IOS.get(0).get());
        WeaveTile relay = h.getBlockEntity(new BlockPos(6, 1, 2), WeaveTile.class), io = h.getBlockEntity(new BlockPos(6, 1, 6), WeaveTile.class);
        BlockPos chest = new BlockPos(7, 1, 6);
        h.setBlock(chest, Blocks.CHEST);
        io.test().sidePartForTest(Direction.EAST, false, RED, WeaveCard.Flow.DEFAULT.withMode(dev.restjack.draconicascension.weave.WeaveLogic.OUT));
        io.test().sideForTest(Direction.WEST, false, BLUE); // redstone In on blue: a redstone block there pauses the quarry
        relay.test().linkForTest(io);
        relay.test().builtInForTest(p, crystal);
        h.assertValueEqual(relay.builtInLinks(), List.of(crystal), "the Relay lists the crystal");
        h.assertValueEqual(q.weaveRelay(), relay.getBlockPos(), "the controller keeps the crystal's link");
        relay.test().portForTest(p, 0, WeaveBuiltIns.QUARRY_ITEMS, RED);
        relay.test().portForTest(p, 0, WeaveBuiltIns.QUARRY_PAUSE, BLUE);
        q.testHold(new ItemStack(Items.COBBLESTONE, 40));
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(count(h, chest), 40, "cobblestone in the chest"))
                .thenExecute(() -> h.assertTrue(q.pending().isEmpty(), "the quarry holds nothing more"))
                .thenExecute(() -> h.setBlock(new BlockPos(5, 1, 6), Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> h.assertValueEqual(q.weavePause(), 15, "the Weave pauses the quarry"))
                .thenExecute(() -> h.setBlock(new BlockPos(5, 1, 6), Blocks.AIR))
                .thenWaitUntil(() -> h.assertValueEqual(q.weavePause(), 0, "the pause lets go"))
                .thenExecute(() -> {
                    h.destroyBlock(new BlockPos(2, 2, 2));
                    h.assertTrue(relay.builtInLinks().isEmpty(), "the broken crystal left the Relay");
                    h.assertTrue(q.weaveRelay() == null, "the controller forgot the Relay");
                })
                .thenExecute(WeaveBuiltIns::releaseForTest)
                .thenSucceed();
    }

    /**
     * #683: the Weave's pause is saved on the controller and stays while the Relay unloads; it ends when the Relay is
     * broken (and likewise when it is unlinked, {@code WeaveTile.cutBuiltIn}).
     */
    static void pauseKept(GameTestHelper h) {
        WeaveBuiltIns.holdOnForTest();
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "da-test-quarry-pause"));
        QuarryTile q = QuarryGameTests.build(h, new QuarryGameTests.Site(BlockPos.ZERO, new BlockPos(2, 1, 2), QuarryMath.EAST), 0, true);
        BlockPos crystal = h.absolutePos(new BlockPos(2, 2, 2));
        h.setBlock(new BlockPos(6, 1, 2), Weave.RELAYS.get(0).get());
        h.setBlock(new BlockPos(6, 1, 6), Weave.IOS.get(0).get());
        WeaveTile relay = h.getBlockEntity(new BlockPos(6, 1, 2), WeaveTile.class), io = h.getBlockEntity(new BlockPos(6, 1, 6), WeaveTile.class);
        io.test().sideForTest(Direction.WEST, false, BLUE);
        relay.test().linkForTest(io);
        relay.test().builtInForTest(p, crystal);
        relay.test().portForTest(p, 0, WeaveBuiltIns.QUARRY_PAUSE, BLUE);
        h.setBlock(new BlockPos(5, 1, 6), Blocks.REDSTONE_BLOCK);
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(q.weavePause(), 15, "the Weave pauses the quarry"))
                .thenExecute(() -> {
                    relay.onChunkUnloaded(); // what the Relay does when its chunk unloads
                    h.assertValueEqual(q.weavePause(), 15, "the pause stays while the Relay is unloaded");
                    net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                    q.writeExtraNBT(tag);
                    q.weavePause = 0;
                    q.readExtraNBT(tag);
                    h.assertValueEqual(q.weavePause(), 15, "the pause is saved with the controller");
                })
                .thenExecute(() -> {
                    h.destroyBlock(new BlockPos(6, 1, 2));
                    h.assertValueEqual(q.weavePause(), 0, "a broken Relay ends the pause");
                    h.assertTrue(q.weaveRelay() == null, "the controller forgot the broken Relay");
                })
                .thenExecute(WeaveBuiltIns::releaseForTest)
                .thenSucceed();
    }
}
