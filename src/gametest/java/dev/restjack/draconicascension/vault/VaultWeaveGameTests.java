package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.weave.Weave;
import dev.restjack.draconicascension.weave.WeaveSides;
import dev.restjack.draconicascension.weave.WeaveTile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.transfer.item.ItemResource;

import java.util.List;
import java.util.UUID;

/**
 * A Weave I/O is its owner's hand on a Rift Vault: a Personal vault's sides start on Insert, yet an I/O whose owner
 * may use the channel takes items out through one. A stranger's I/O meets the side setting and takes nothing.
 */
public final class VaultWeaveGameTests {
    private VaultWeaveGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("vault_weave_owner_hand", DAGameTests.AIR_9x5x9, 200, VaultWeaveGameTests::ownerHand));
    }

    static void ownerHand(GameTestHelper h) {
        ServerPlayer p = VaultGameTests.player(h);
        BlockPos vaultAt = new BlockPos(2, 1, 4), chestAt = new BlockPos(6, 1, 4);
        VaultTile v = VaultGameTests.placeFresh(h, p, vaultAt);
        h.assertTrue(!VaultLogic.mayExtract(v.sideMode(Direction.WEST)), "a Personal vault side should start without Extract");
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        h.assertValueEqual(VaultGameTests.insert(VaultGameTests.storage(h, v.channelId()), cobble, 10), 10, "cobblestone put in the channel");
        h.setBlock(chestAt, Blocks.CHEST);
        WeaveTile a = io(h, new BlockPos(1, 1, 4)), b = io(h, new BlockPos(7, 1, 4));
        int red = DyeColor.RED.getId();
        a.test().sideModeForTest(WeaveSides.ITEMS, Direction.EAST, WeaveSides.MODE_IN, red, red);
        b.test().sideModeForTest(WeaveSides.ITEMS, Direction.WEST, WeaveSides.MODE_OUT, red, red);
        a.test().ownerForTest(UUID.randomUUID()); // a stranger first
        b.test().ownerForTest(p.getUUID());
        a.test().linkForTest(b);
        h.startSequence()
                .thenIdle(30)
                .thenExecute(() -> h.assertValueEqual(chest(h, chestAt), 0, "a stranger's I/O took from the vault"))
                .thenExecute(() -> a.test().ownerForTest(p.getUUID()))
                .thenWaitUntil(() -> h.assertValueEqual(chest(h, chestAt), 10, "cobblestone in the chest"))
                .thenSucceed();
    }

    private static WeaveTile io(GameTestHelper h, BlockPos at) {
        h.setBlock(at, Weave.IOS.get(0).get());
        return h.getBlockEntity(at, WeaveTile.class);
    }

    private static int chest(GameTestHelper h, BlockPos at) {
        return h.getBlockEntity(at, ChestBlockEntity.class).countItem(Items.COBBLESTONE);
    }
}
