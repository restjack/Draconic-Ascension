package dev.restjack.draconicascension.laserdrill;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.vault.RiftVaults;
import dev.restjack.draconicascension.vault.VaultLogic;
import dev.restjack.draconicascension.vault.VaultNetwork;
import dev.restjack.draconicascension.vault.VaultStorage;
import dev.restjack.draconicascension.vault.VaultTile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;
import java.util.UUID;

import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.aim;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.drill;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.install;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.player;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.u;

/**
 * #476: Laser Restore takes filler from the drill's linked Rift Vault (Rift Link module on, Chest on), after the drill's
 * store and the inventory; Undo gives those blocks back to the Vault. Each test places its own Vault as its own fake
 * player (a Personal channel of its own), so tests running side by side share nothing.
 */
public final class LaserRestoreVaultGameTests {
    private LaserRestoreVaultGameTests() {}

    /** Where each test's Vault stands (relative), away from the holes and the drill player's floor. */
    private static final BlockPos VAULT = new BlockPos(0, 1, 0);

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("laser_restore_vault_order", DAGameTests.AIR_9x5x9, 20, LaserRestoreVaultGameTests::order),
                new DAGameTests.Test("laser_restore_vault_fill_and_undo", DAGameTests.AIR_9x5x9, 40, LaserRestoreVaultGameTests::fillAndUndo),
                new DAGameTests.Test("laser_restore_vault_refused", DAGameTests.AIR_9x5x9, 20, LaserRestoreVaultGameTests::refused),
                new DAGameTests.Test("laser_restore_vault_empty", DAGameTests.AIR_9x5x9, 20, LaserRestoreVaultGameTests::empty),
                new DAGameTests.Test("laser_restore_vault_area", DAGameTests.AIR_9x5x9, 120, LaserRestoreVaultGameTests::area));
    }

    // ------------------------------------------------------------------ helpers

    /** A Wyvern drill (Chaotic with {@code area}) with Restore and Rift Link modules, full of energy. */
    static ItemStack drillWithLink(boolean area) {
        int tier = area ? 3 : 1;
        ItemStack st = drill(tier, LaserDrillMath.capacity(u(), tier), false);
        install(st, LaserModuleGameTests.module("wyvern_laser_restore"));
        install(st, LaserModuleGameTests.module("drake_laser_rift_link"));
        if (area) LaserDrillRestore.setSettings(st, LaserRestore.Settings.DEFAULT.withArea(true));
        return st;
    }

    /** {@code p} places a Drake Vault at {@link #VAULT} (its own Personal channel) and links the drill in its hand to it. */
    static VaultStorage vault(GameTestHelper h, FakePlayer p) {
        ItemStack drill = p.getMainHandItem();
        ItemStack v = new ItemStack(RiftVaults.ITEMS.get(VaultLogic.DRAKE).get());
        p.setItemInHand(InteractionHand.MAIN_HAND, v);
        h.placeAt(p, v, VAULT.below(), Direction.UP);
        p.setItemInHand(InteractionHand.MAIN_HAND, drill);
        VaultTile t = h.getBlockEntity(VAULT, VaultTile.class);
        h.assertTrue(t.channelId() != null && t.key() != null, "the Vault joined a channel");
        h.assertTrue(LaserDrillLink.use(p, drill, h.absolutePos(VAULT), Direction.UP), "the drill links the Vault");
        LaserDrillLink.Link l = LaserDrillLink.link(drill);
        h.assertTrue(l != null && l.isVault(), "the link is the Vault's channel");
        VaultStorage st = VaultNetwork.storage(h.getLevel().getServer(), t.channelId());
        h.assertTrue(st != null, "the channel has storage");
        return st;
    }

    static void put(VaultStorage st, Item item, int n) {
        try (Transaction tx = Transaction.openRoot()) {
            st.insert(ItemResource.of(new ItemStack(item)), n, tx);
            tx.commit();
        }
    }

    static long count(VaultStorage st, Item item) {
        ItemResource r = ItemResource.of(new ItemStack(item));
        long n = 0;
        for (int i = 0; i < st.size(); i++) if (r.equals(st.getResource(i))) n += st.getAmountAsLong(i);
        return n;
    }

    /** The drill's wheel settings with Chest {@code on}. */
    static void chest(ItemStack stack, boolean on) {
        LaserDrillMath.Settings c = LaserDrills.settings(stack);
        LaserDrills.setSettings(stack, new LaserDrillMath.Settings(c.mode(), c.depth(), c.length(), c.range(), c.keepFloor(), c.volume(), c.magnet(),
                on, c.light(), c.fill(), c.tank(), c.hum(), c.muted()));
    }

    static boolean is(GameTestHelper h, int x, int y, int z, net.minecraft.world.level.block.Block b) {
        return h.getBlockState(new BlockPos(x, y, z)).is(b);
    }

    // ------------------------------------------------------------------ the tests

    /**
     * The order: the drill's store, the inventory, then the Vault; an item given back goes where it came from. With
     * Chest off, or the Rift Link module switched off, the Vault is not used. A Vault item's Undo goes back to the
     * Vault; when its channel is gone, to the inventory (never lost, never twice).
     */
    static void order(GameTestHelper h) {
        ItemStack stack = drillWithLink(false);
        FakePlayer p = player(h, stack);
        VaultStorage st = vault(h, p);
        put(st, Items.DIRT, 2);
        p.getInventory().add(new ItemStack(Items.DIRT, 1));
        LaserDrillRestore.setStore(stack, LaserRestore.Store.EMPTY.plus("minecraft:dirt", 1));
        String channel = LaserDrillLink.link(stack).vault();

        LaserDrillRestore.Filler f = LaserDrillRestore.supply(p, stack, 1);
        h.assertValueEqual(f.take(List.of(Items.DIRT)), Items.DIRT, "one");
        h.assertTrue(LaserDrillRestore.store(stack).total() == 0 && f.lastVault() == null, "from the store first");
        h.assertValueEqual(f.take(List.of(Items.DIRT)), Items.DIRT, "two");
        h.assertTrue(p.getInventory().countItem(Items.DIRT) == 0 && f.lastVault() == null, "then the inventory");
        h.assertTrue(f.vaultStatus() == null, "the Vault not asked yet");
        h.assertValueEqual(f.take(List.of(Items.DIRT)), Items.DIRT, "three");
        h.assertValueEqual(count(st, Items.DIRT), 1L, "then the Vault");
        h.assertValueEqual(f.lastVault(), channel, "it says the Vault");
        h.assertValueEqual(f.vaultStatus(), LaserDrillLink.Status.SENT, "the Vault was usable");
        f.giveBack(Items.DIRT);
        h.assertTrue(count(st, Items.DIRT) == 2 && p.getInventory().countItem(Items.DIRT) == 0, "given back to the Vault it came from");
        h.assertValueEqual(f.take(List.of(Items.STONE, Items.DIRT)), Items.DIRT, "a list of choices: what the Vault has");
        h.assertValueEqual(f.take(List.of(Items.DIRT)), Items.DIRT, "the last dirt");
        h.assertTrue(f.take(List.of(Items.DIRT)) == null, "nothing is free");
        put(st, Items.DIRT, 2);

        // Chest off: the Vault is not used
        chest(stack, false);
        LaserDrillRestore.Filler off = LaserDrillRestore.supply(p, stack, 1);
        h.assertTrue(off.take(List.of(Items.DIRT)) == null && off.vaultStatus() == null, "Chest off: no Vault");
        chest(stack, true);
        // the Rift Link module switched off: no Vault
        h.assertTrue(LaserModules.setOn(stack, LaserModules.RIFT_LINK, false), "Rift Link off");
        h.assertTrue(LaserDrillRestore.supply(p, stack, 1).take(List.of(Items.DIRT)) == null, "Rift Link off: no Vault");
        h.assertValueEqual(count(st, Items.DIRT), 2L, "the Vault untouched");

        // Undo's give back: to the Vault; a channel that is gone: the inventory
        LaserDrillRestore.giveBack(p, new LaserDrillRestore.Placed(Blocks.DIRT.defaultBlockState(), Items.DIRT, channel));
        h.assertTrue(count(st, Items.DIRT) == 3 && p.getInventory().countItem(Items.DIRT) == 0, "back to its Vault");
        LaserDrillRestore.giveBack(p, new LaserDrillRestore.Placed(Blocks.DIRT.defaultBlockState(), Items.DIRT, UUID.randomUUID().toString()));
        h.assertTrue(count(st, Items.DIRT) == 3 && p.getInventory().countItem(Items.DIRT) == 1, "a gone Vault: to the inventory");
        h.assertValueEqual(LaserDrillRestore.missingKey(null), "missing", "no Vault link: the old line");
        h.succeed();
    }

    /**
     * Hand use with an empty inventory: the hole is filled from the Vault, and the line says so; Undo takes the blocks
     * back and puts their dirt back in the Vault, not the inventory.
     */
    static void fillAndUndo(GameTestHelper h) {
        ItemStack stack = drillWithLink(false);
        FakePlayer p = player(h, stack);
        VaultStorage st = vault(h, p);
        put(st, Items.DIRT, 16);
        LaserDrills.State s = LaserDrills.of(p);
        for (int x = 3; x <= 5; x++) for (int z = 4; z <= 6; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        h.setBlock(new BlockPos(4, 0, 4), Blocks.AIR);
        h.setBlock(new BlockPos(4, 1, 5), Blocks.STONE);
        s.restoreSource = new LaserRestoreGameTests.FakeSource(new LaserRestoreGameTests.FakeCopy(h, 1, Blocks.DIRT, null, null, Blocks.IRON_ORE),
                LaserRestore.Verdict.OK, false);
        aim(h, p, new BlockPos(4, 1, 5));
        LaserDrillItem.drillTick(p, stack);
        LaserDrillItem.drillTick(p, stack);
        h.assertTrue(is(h, 4, 0, 4, Blocks.DIRT) && is(h, 4, 1, 4, Blocks.DIRT), "the hole is filled");
        h.assertValueEqual(count(st, Items.DIRT), 14L, "two dirt from the Vault");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), 0, "none in the inventory");
        LaserDrillUndo.endDig(p);
        LaserDrillUndo.Result r = LaserDrillUndo.undo(p, 0);
        h.assertTrue(r.restore() && r.restored() == 2, "the restore is undone");
        h.assertTrue(is(h, 4, 0, 4, Blocks.AIR) && is(h, 4, 1, 4, Blocks.AIR), "the hole is open again");
        h.assertValueEqual(count(st, Items.DIRT), 16L, "the dirt is back in the Vault");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), 0, "not in the inventory (never twice)");
        h.succeed();
    }

    /**
     * Access: another player holding a drill linked to the owner's Personal Vault takes nothing from it; the line says
     * the Vault can't be used.
     */
    static void refused(GameTestHelper h) {
        ItemStack stack = drillWithLink(false);
        FakePlayer owner = player(h, stack);
        VaultStorage st = vault(h, owner);
        put(st, Items.DIRT, 8);
        ItemStack copy = stack.copy();
        FakePlayer other = player(h, copy);
        h.assertTrue(!owner.getUUID().equals(other.getUUID()), "two players");
        LaserDrillRestore.Filler f = LaserDrillRestore.supply(other, copy, 1);
        h.assertTrue(f.take(List.of(Items.DIRT)) == null, "nothing from someone else's Personal Vault");
        h.assertValueEqual(f.vaultStatus(), LaserDrillLink.Status.NOT_ALLOWED, "refused");
        h.assertValueEqual(LaserDrillRestore.missingKey(f.vaultStatus()), "missing_vault_refused", "the line says the Vault can't be used");
        h.assertValueEqual(count(st, Items.DIRT), 8L, "the Vault untouched");
        h.assertValueEqual(LaserDrillRestore.supply(owner, stack, 1).take(List.of(Items.DIRT)), Items.DIRT, "its owner may");
        h.succeed();
    }

    /** An empty Vault: nothing taken, nothing placed, and the line names the Vault too. */
    static void empty(GameTestHelper h) {
        ItemStack stack = drillWithLink(false);
        FakePlayer p = player(h, stack);
        VaultStorage st = vault(h, p);
        put(st, Items.STONE, 4);
        LaserDrillRestore.Filler f = LaserDrillRestore.supply(p, stack, 1);
        h.assertTrue(f.take(List.of(Items.DIRT)) == null, "no dirt anywhere");
        h.assertValueEqual(f.vaultStatus(), LaserDrillLink.Status.SENT, "the Vault was asked");
        h.assertValueEqual(LaserDrillRestore.missingKey(f.vaultStatus()), "missing_vault", "the line names the Vault");
        h.assertValueEqual(count(st, Items.STONE), 4L, "other items stay");
        h.succeed();
    }

    /**
     * The area job uses the Vault: with 5 dirt in it, the job fills 5 and waits for items; more dirt in the Vault and it
     * goes on by itself and finishes. The job's Undo puts every dirt back in the Vault.
     */
    static void area(GameTestHelper h) {
        ItemStack stack = drillWithLink(true);
        FakePlayer p = LaserRestoreAreaGameTests.setup(h, stack, 0);
        VaultStorage st = vault(h, p);
        put(st, Items.DIRT, 5);
        LaserDrills.State s = LaserDrills.of(p);
        h.assertValueEqual(LaserRestoreAreaGameTests.start(h, p, stack), LaserRestoreArea.Mark.STARTED, "the job starts");
        LaserRestore.Area a = LaserRestoreAreaGameTests.run(h, p, stack, x -> x.state() != LaserRestore.AreaStatus.RUNNING);
        h.assertTrue(a != null && a.state() == LaserRestore.AreaStatus.NO_ITEMS, "it stops for items, " + a);
        h.assertValueEqual(LaserRestoreAreaGameTests.filled(h), 5, "the Vault's 5 dirt went down");
        h.assertValueEqual(count(st, Items.DIRT), 0L, "the Vault is empty");
        h.assertValueEqual(s.areaFromVault, 5, "the progress line counts them");
        put(st, Items.DIRT, 64);
        int spots = 15 * 2 - 1;
        h.startSequence()
                .thenExecuteAfter(LaserRestore.AREA_RETRY + 1, () -> {
                    h.assertTrue(LaserRestoreAreaGameTests.run(h, p, stack, x -> false) == null, "with dirt in the Vault it finishes");
                    h.assertValueEqual(LaserRestoreAreaGameTests.filled(h), spots, "every spot");
                    h.assertValueEqual(count(st, Items.DIRT), 69L - spots, "one dirt a block, all from the Vault");
                    LaserDrillUndo.Result r = LaserDrillUndo.undo(p, 0);
                    h.assertValueEqual(r.status(), LaserDrillUndo.Status.AREA, "Undo takes the area job");
                    for (int i = 0; i < 20 && s.areaTakeBack != null; i++) LaserRestoreArea.playerTick(p);
                    h.assertValueEqual(LaserRestoreAreaGameTests.filled(h), 0, "all taken back");
                    h.assertValueEqual(count(st, Items.DIRT), 69L, "every dirt back in the Vault");
                    h.assertValueEqual(p.getInventory().countItem(Items.DIRT), 0, "none in the inventory");
                })
                .thenSucceed();
    }
}
