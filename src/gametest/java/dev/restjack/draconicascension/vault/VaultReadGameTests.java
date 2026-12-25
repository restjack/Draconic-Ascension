package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;

/**
 * #677: a Personal vault's In side shows empty slots (their number stays) and an item put in there joins its own
 * slot; a side set to Extract shows the items. A computer reads the items only while a side gives items out.
 */
public final class VaultReadGameTests {
    private VaultReadGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("vault_closed_sides_show_empty", DAGameTests.AIR_9x5x9, 100, VaultReadGameTests::closedSides));
    }

    static void closedSides(GameTestHelper h) {
        ServerPlayer p = VaultGameTests.player(h);
        VaultTile v = VaultGameTests.placeFresh(h, p, new BlockPos(4, 1, 4));
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        VaultStorage st = VaultGameTests.storage(h, v.channelId());
        h.assertValueEqual(VaultGameTests.insert(st, cobble, 16), 16, "cobblestone put in the channel");
        var in = v.handler(Direction.UP);
        h.assertTrue(!VaultLogic.mayExtract(v.sideMode(Direction.UP)), "a Personal vault side should start without Extract");
        h.assertValueEqual(in.size(), st.size(), "the In side's slot count");
        for (int i = 0; i < st.size(); i++)
            h.assertTrue(in.getResource(i).isEmpty() && in.getAmountAsLong(i) == 0, "the In side shows slot " + i);
        h.assertFalse(v.computerReads(), "a computer reads a Personal vault with no Extract side");
        int last = st.size() - 1;
        try (Transaction tx = Transaction.openRoot()) {
            h.assertValueEqual(in.insert(last, cobble, 8, tx), 8, "cobblestone through the In side");
            tx.commit();
        }
        h.assertValueEqual(st.count(last), 0, "cobblestone in the last slot (it should join its own slot)");
        VaultGameTests.setSideMode(v, p, Direction.DOWN, VaultLogic.EXTRACT);
        var out = v.handler(Direction.DOWN);
        long seen = 0;
        for (int i = 0; i < out.size(); i++) if (cobble.equals(out.getResource(i))) seen += out.getAmountAsLong(i);
        h.assertValueEqual(seen, 24L, "cobblestone the Extract side shows");
        h.assertTrue(v.computerReads(), "a computer can't read with an Extract side");
        h.succeed();
    }
}
