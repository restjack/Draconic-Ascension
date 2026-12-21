package dev.restjack.draconicascension.laserdrill;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.vault.VaultStorage;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;

import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.player;
import static dev.restjack.draconicascension.laserdrill.LaserModuleGameTests.CHEST;
import static dev.restjack.draconicascension.laserdrill.LaserModuleGameTests.chest;
import static dev.restjack.draconicascension.laserdrill.LaserModuleGameTests.drillWith;
import static dev.restjack.draconicascension.laserdrill.LaserModuleGameTests.mineOne;

/**
 * #608: when drops fall back from the Rift Link, the drill says why (each reason at most once every
 * {@link LaserLinkInfo#REASON_GAP} ticks); a Drake drill reaches a linked Rift Vault from anywhere.
 */
public final class LaserLinkReasonGameTests {
    private LaserLinkReasonGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("laser_link_fallback_reasons", DAGameTests.AIR_9x5x9, 40, LaserLinkReasonGameTests::reasons),
                new DAGameTests.Test("laser_link_drake_vault_anywhere", DAGameTests.AIR_9x5x9, 40, LaserLinkReasonGameTests::drakeVault));
    }

    /** The note gate between two notes (one a second) is not what this test looks at: open it. */
    private static void openBar(LaserDrills.State s) {
        s.lastNote = Long.MIN_VALUE;
        s.lastLinkReason = null;
    }

    static void reasons(GameTestHelper h) {
        ItemStack stack = drillWith(0, "drake_laser_rift_link");
        FakePlayer p = player(h, stack);
        ChestBlockEntity chest = chest(h);
        LaserDrillLink.use(p, stack, h.absolutePos(CHEST), Direction.UP);
        LaserDrills.State s = LaserDrills.of(p);
        for (int i = 0; i < chest.getContainerSize(); i++) chest.setItem(i, new ItemStack(Items.DIRT, 64));
        openBar(s);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(s.lastLinkReason, LaserDrillLink.Status.FULL, "full chest: the reason is said");
        openBar(s);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertTrue(s.lastLinkReason == null, "full again at once: not said twice");
        chest.clearContent();
        LaserDrillMath.Extras d = LaserDrillMath.Extras.DEFAULT;
        // #484: this player's own link range (1 block), not the shared config
        s.testExtras = new LaserDrillMath.Extras(new int[]{1, 256, 0, -1}, d.crossDimensionFee(), false);
        openBar(s);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(s.lastLinkReason, LaserDrillLink.Status.TOO_FAR, "out of range: another reason is said");
        h.assertValueEqual(p.getInventory().countItem(Items.COBBLESTONE), 3, "all three fell back to the inventory");
        s.testExtras = null;
        openBar(s);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(chest.countItem(Items.COBBLESTONE), 1, "in range: into the chest");
        h.assertTrue(s.lastLinkReason == null, "nothing fell back: nothing said");
        h.succeed();
    }

    /** #608: a Drake drill with a link range of 1 still sends drops to its linked Rift Vault; off in the config, it doesn't. */
    static void drakeVault(GameTestHelper h) {
        ItemStack stack = drillWith(0, "drake_laser_rift_link");
        FakePlayer p = player(h, stack);
        VaultStorage st = LaserRestoreVaultGameTests.vault(h, p);
        LaserDrills.State s = LaserDrills.of(p);
        LaserDrillMath.Extras d = LaserDrillMath.Extras.DEFAULT;
        s.testExtras = new LaserDrillMath.Extras(new int[]{1, 256, 0, -1}, d.crossDimensionFee(), false, d.pingRange(), d.pingCost(),
                new boolean[]{true, true, true, true});
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(LaserRestoreVaultGameTests.count(st, Items.COBBLESTONE), 1L, "Drake: into the far Vault");
        s.testExtras = new LaserDrillMath.Extras(new int[]{1, 256, 0, -1}, d.crossDimensionFee(), false, d.pingRange(), d.pingCost(),
                new boolean[]{false, true, true, true});
        openBar(s);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(LaserRestoreVaultGameTests.count(st, Items.COBBLESTONE), 1L, "linkVaultAnywhere off: not into the Vault");
        h.assertValueEqual(s.lastLinkReason, LaserDrillLink.Status.TOO_FAR, "and the drill says why");
        h.succeed();
    }
}
