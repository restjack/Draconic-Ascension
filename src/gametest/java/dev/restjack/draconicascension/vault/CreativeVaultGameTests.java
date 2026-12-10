package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.transfer.item.ItemResource;

import java.util.List;
import java.util.UUID;

/**
 * Creative Vault (#181): it joins the Chaotic channels; while it is loaded its channel's slots hold an endless count
 * ({@link VaultLogic#CREATIVE_MULT}); once it is gone the channel is back to its cards (counts stay, as with a card taken out).
 */
public final class CreativeVaultGameTests {
    private CreativeVaultGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("creative_vault_endless_while_loaded", DAGameTests.AIR_5x4x5, 40, CreativeVaultGameTests::endless));
    }

    static void endless(GameTestHelper h) {
        ServerPlayer p = VaultGameTests.player(h);
        BlockPos at = new BlockPos(2, 1, 2);
        ItemStack stack = new ItemStack(RiftVaults.CREATIVE.get());
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        h.placeAt(p, stack, at.below(), net.minecraft.core.Direction.UP);
        h.assertBlockPresent(RiftVaults.CREATIVE.get(), at);
        VaultTile t = h.getBlockEntity(at, VaultTile.class);
        h.assertTrue(t.creative() && t.tier() == VaultLogic.CHAOTIC, "creative, on the Chaotic channels");
        UUID channel = t.channelId();
        h.assertTrue(channel != null && t.key() != null && t.key().tier() == VaultLogic.CHAOTIC, "joined a Chaotic channel");
        VaultStorage st = VaultGameTests.storage(h, channel);
        h.assertTrue(st.multiplier() == VaultLogic.CREATIVE_MULT, "endless per slot, got x" + st.multiplier());
        int cap = st.model().capacity(ItemResource.of(new ItemStack(net.minecraft.world.item.Items.COBBLESTONE)));
        h.assertTrue(cap >= 1_000_000_000, "a slot holds about a billion cobblestone, got " + cap);
        h.assertTrue(st.size() == VaultConfig.tuning().slots(VaultLogic.CHAOTIC), "the Chaotic slot count, got " + st.size());
        h.setBlock(at, Blocks.AIR);
        h.runAfterDelay(2, () -> {
            h.assertTrue(st.multiplier() == 1, "back to its cards (none) once the Creative Vault is gone, got x" + st.multiplier());
            h.succeed();
        });
    }
}
