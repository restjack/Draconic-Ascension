package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.vault.VaultGameTests;
import dev.restjack.draconicascension.vault.VaultLogic;
import dev.restjack.draconicascension.vault.VaultTile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;
import java.util.UUID;

import static dev.restjack.draconicascension.quarry.QuarryFillGameTests.HOLE;
import static dev.restjack.draconicascension.quarry.QuarryFillGameTests.land;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #573: where Restore takes its dirt and stone. A Personal Rift Vault touching a casing holds stone, but a new
 * Personal or Team vault's sides are In: the quarry can put its drops in, Restore can't take any out, so it waits, and
 * the status line names the vault and its side. With that side set to Both the fill goes on. The Rift Output module's
 * vault (not touching the quarry) is a source too.
 */
public final class QuarryRestoreSourceGameTests {
    private QuarryRestoreSourceGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(new DAGameTests.Test("quarry_restore_vault_side_in", box, 600, QuarryRestoreSourceGameTests::vaultSideIn),
                new DAGameTests.Test("quarry_restore_from_rift_output", box, 600, QuarryRestoreSourceGameTests::fromRiftOutput));
    }

    static void putIn(GameTestHelper h, UUID channel, net.minecraft.world.item.Item item, int n) {
        var st = VaultGameTests.storage(h, channel);
        try (Transaction tx = Transaction.openRoot()) {
            h.assertValueEqual(st.insert(ItemResource.of(item), n, tx), n, "put in the vault");
            tx.commit();
        }
    }

    /** A quarry of {@code tier} owned by {@code p}, Restore in, Fill with Dirt and stone, over F's hand-dug hole. */
    static QuarryTile ready(GameTestHelper h, Site s, int tier, ServerPlayer p) {
        QuarryTile t = build(h, s, tier, true);
        t.testTuning = QuarryRestoreGameTests.cheap(400);
        t.testCosts = QuarryModules.Costs.DEFAULT;
        t.testSource = QuarryRestore.NO_SEED;
        t.owner.placed(p);
        QuarryGameTests.laneToF(h, t, s, 1);
        QuarryModuleGameTests.put(h, t, "item_wyvern_laser_restore");
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        return t;
    }

    static String statusKey(QuarryTile t) {
        return t.status.get().getContents() instanceof TranslatableContents tc ? tc.getKey() : "";
    }

    static void vaultSideIn(GameTestHelper h) {
        Site s = site(h);
        land(h, s);
        ServerPlayer p = VaultGameTests.player(h);
        BlockPos at = s.controller().offset(0, 0, 2); // touching the south casing
        h.setBlock(at, net.minecraft.world.level.block.Blocks.AIR);
        VaultTile v = VaultGameTests.placeFresh(h, p, at);
        putIn(h, v.channelId(), Items.STONE, 64);
        QuarryTile t = ready(h, s, QuarryMath.WYVERN, p);
        h.startSequence().thenIdle(2)
                .thenExecute(() -> {
                    h.assertValueEqual(v.sideMode(Direction.NORTH), VaultLogic.INSERT, "a new Personal vault's side is In");
                    ok(h, t.setRestore(null, t.restoreSettings().withFillWith(QuarryRestoreSettings.FILL_DIRT_STONE)), "Fill with Dirt and stone");
                    h.assertValueEqual(t.fillArea(null), "fill.ask", "the cost first");
                    ok(h, t.fillArea(null), "the second press starts it");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_BLOCKS, "it waits: the vault's side keeps the stone in"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.restored(), 0L, "nothing put down");
                    h.assertValueEqual(statusKey(t), "msg.draconicascension.quarry.restore.locked", "the status names the vault and its side: " + t.status.get());
                    String said = t.status.get().getString();
                    h.assertTrue(said.contains("North"), "the side touching the casing is named: " + said);
                    VaultGameTests.setSideMode(v, p, Direction.NORTH, VaultLogic.BOTH);
                })
                .thenWaitUntil(() -> h.assertTrue(!t.jobOn.get() && t.stateNow() == QuarryMath.State.FINISHED, "the fill: " + t.stateNow()))
                .thenExecute(() -> h.assertValueEqual(t.restored(), (long) HOLE, "all put down from the vault"))
                .thenSucceed();
    }

    static void fromRiftOutput(GameTestHelper h) {
        Site s = site(h);
        land(h, s);
        ServerPlayer p = VaultGameTests.player(h);
        BlockPos at = s.inF(8, 6, 8); // over the land, far from the casings
        VaultTile v = VaultGameTests.placeFresh(h, p, at);
        UUID channel = v.channelId();
        putIn(h, channel, Items.STONE, 64);
        QuarryTile t = ready(h, s, QuarryMath.DRACONIC, p);
        ItemStack mod = QuarryModuleGameTests.module(h, "quarry_module_" + QuarryModules.Kind.RIFT_OUTPUT.key);
        p.setItemInHand(InteractionHand.MAIN_HAND, mod);
        p.setShiftKeyDown(true);
        BlockPos abs = h.absolutePos(at);
        mod.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(abs.getCenter(), Direction.UP, abs, false)));
        CompoundTag link = QuarryModuleItem.link(mod);
        h.assertTrue(link != null && channel.toString().equals(link.getStringOr("id", "")), "linked to the vault's channel");
        ok(h, t.insertModule(null, mod), "Rift Output in");
        h.startSequence().thenIdle(2)
                .thenExecute(() -> {
                    ok(h, t.setRestore(null, t.restoreSettings().withFillWith(QuarryRestoreSettings.FILL_DIRT_STONE)), "Fill with Dirt and stone");
                    h.assertValueEqual(t.fillArea(null), "fill.ask", "the cost first");
                    h.assertValueEqual(t.fillAskNow().missing(), 0L, "the Rift Output's vault counts");
                    ok(h, t.fillArea(null), "the second press starts it");
                })
                .thenWaitUntil(() -> h.assertTrue(!t.jobOn.get() && t.stateNow() == QuarryMath.State.FINISHED, "the fill: " + t.stateNow()))
                .thenExecute(() -> h.assertValueEqual(t.restored(), (long) HOLE, "all put down from the Rift Output's vault"))
                .thenSucceed();
    }
}
