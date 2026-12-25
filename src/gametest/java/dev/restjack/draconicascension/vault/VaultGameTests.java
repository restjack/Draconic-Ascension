package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.SharedConstants;
import com.mojang.authlib.GameProfile;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

/**
 * Rift Vault GameTests (job 22, part C, run 2). Each test places its own vault with a fresh mock player, so each has its
 * own Personal channel and tests share nothing. Same package as the vault code: the tests use its package-private
 * parts (storage, model, side changes, re-key, save codec) and change no main code.
 * <p>
 * Players are NeoForge fake players, not {@code makeMockServerPlayerInLevel}: that one joins the player list, and
 * Brandon's Core then sends its login packet to the mock connection, which has no channels, and the test errors.
 */
public final class VaultGameTests {
    private VaultGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String air = DAGameTests.AIR_5x4x5;
        return List.of(
                new DAGameTests.Test("vault_hopper_both", air, 600, h -> hopper(h, VaultLogic.BOTH, false)),
                new DAGameTests.Test("vault_hopper_insert", air, 600, h -> hopper(h, VaultLogic.INSERT, false)),
                new DAGameTests.Test("vault_hopper_extract", air, 600, h -> hopper(h, VaultLogic.EXTRACT, false)),
                new DAGameTests.Test("vault_hopper_off", air, 600, h -> hopper(h, VaultLogic.OFF, false)),
                // run 2f: the export switch is gone; an old save with Both sides and export off reads back as In (same protection)
                new DAGameTests.Test("vault_hopper_both_export_off", air, 600, h -> hopper(h, VaultLogic.BOTH, true)),
                new DAGameTests.Test("vault_comparator", air, 400, VaultGameTests::comparator),
                new DAGameTests.Test("vault_break_drop_replace", air, 100, VaultGameTests::breakDropReplace),
                new DAGameTests.Test("vault_set_by_command_opens", air, 100, VaultGameTests::setByCommandOpens),
                new DAGameTests.Test("vault_rekey_moves_no_items", air, 100, VaultGameTests::rekey),
                new DAGameTests.Test("vault_sort_keeps_items", air, 100, VaultGameTests::sort),
                new DAGameTests.Test("vault_random_insert_extract", air, 100, VaultGameTests::randomOps),
                new DAGameTests.Test("vault_save_and_reload", air, 100, VaultGameTests::saveAndReload),
                new DAGameTests.Test("vault_data_limit_refuses", air, 100, VaultGameTests::dataLimit),
                // run 2f
                new DAGameTests.Test("vault_pipe_skips_pins", air, 400, VaultGameTests::pipeSkipsPins),
                new DAGameTests.Test("vault_filter_tag", air, 600, VaultGameTests::filterTag),
                new DAGameTests.Test("vault_filter_saved_before_120", air, 100, VaultGameTests::filterSavedBefore120),
                // run 2g
                new DAGameTests.Test("vault_void_always", air, 1200, VaultGameTests::voidAlways),
                new DAGameTests.Test("vault_void_when_full", air, 1200, VaultGameTests::voidWhenFull),
                new DAGameTests.Test("vault_kit_upgrade_moves_items", air, 100, VaultGameTests::kitUpgrade),
                new DAGameTests.Test("vault_kit_upgrade_rechecks_room", air, 100, VaultGameTests::kitUpgradeRechecks), // #675
                new DAGameTests.Test("vault_push_pull_power", air, 400, VaultGameTests::pushPull),
                // #178: a Draconic wireless crystal fills the Cable port
                new DAGameTests.Test("vault_crystal_fills_cable_port", air, 600, VaultGameTests::crystalFillsCablePort),
                // #186: the screen title's "double" follows the block, not the channel
                new DAGameTests.Test("vault_title_single_fresh", air, 100, VaultGameTests::titleSingleFresh),
                new DAGameTests.Test("vault_title_single_once_double", air, 100, VaultGameTests::titleSingleOnceDouble),
                new DAGameTests.Test("vault_title_real_double", air, 100, VaultGameTests::titleRealDouble),
                // #297: Shift + drag, the server side of a batch of shift-clicks
                new DAGameTests.Test("vault_shift_drag_batch", air, 100, VaultGameTests::shiftDragBatch));
    }

    // ------------------------------------------------------------------ helpers

    /** A fresh fake player in the test's level (own UUID, so own Personal channel). It drops every packet. */
    public static ServerPlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(h.getLevel(), new GameProfile(id, "da-test-" + id.toString().substring(0, 8)));
    }

    /** Places a vault at {@code at} (relative) as {@code player}, through the item, so setPlacedBy and the join run as in play. */
    static VaultTile place(GameTestHelper h, ServerPlayer player, ItemStack stack, BlockPos at) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        h.placeAt(player, stack, at.below(), Direction.UP); // clicks the (air) block at `at`, which the vault replaces
        h.assertBlockPresent(RiftVaults.BLOCKS.get(VaultLogic.DRAKE).get(), at);
        VaultTile t = h.getBlockEntity(at, VaultTile.class);
        h.assertTrue(t.channelId() != null && t.key() != null, "vault did not join a channel");
        h.assertTrue(player.getUUID().equals(t.owner()), "vault owner is not the placer");
        return t;
    }

    public static VaultTile placeFresh(GameTestHelper h, ServerPlayer player, BlockPos at) {
        return place(h, player, new ItemStack(RiftVaults.ITEMS.get(VaultLogic.DRAKE).get()), at);
    }

    static MinecraftServer server(GameTestHelper h) {
        return h.getLevel().getServer();
    }

    public static VaultStorage storage(GameTestHelper h, UUID channel) {
        VaultStorage st = VaultNetwork.storage(server(h), channel);
        h.assertTrue(st != null, "no storage for channel " + channel);
        return st;
    }

    /** Readable items by kind (item + components), from the model. */
    public static Map<ItemResource, Long> contents(VaultStorage st) {
        return new HashMap<>(st.model().totals());
    }

    /** What a handler shows, by kind. */
    static Map<ItemResource, Long> contents(ResourceHandler<ItemResource> handler) {
        Map<ItemResource, Long> m = new HashMap<>();
        for (int i = 0; i < handler.size(); i++) {
            long n = handler.getAmountAsLong(i);
            if (n > 0) m.merge(handler.getResource(i), n, Long::sum);
        }
        return m;
    }

    static int insert(ResourceHandler<ItemResource> handler, ItemResource r, int amount) {
        try (Transaction tx = Transaction.openRoot()) {
            int n = handler.insert(r, amount, tx);
            tx.commit();
            return n;
        }
    }

    static int extract(ResourceHandler<ItemResource> handler, ItemResource r, int amount) {
        try (Transaction tx = Transaction.openRoot()) {
            int n = handler.extract(r, amount, tx);
            tx.commit();
            return n;
        }
    }

    static ItemResource named(Item item, String name) {
        ItemStack s = new ItemStack(item);
        s.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return ItemResource.of(s);
    }

    static ItemResource damaged(Item item, int damage) {
        ItemStack s = new ItemStack(item);
        s.set(DataComponents.DAMAGE, damage);
        return ItemResource.of(s);
    }

    /** assertValueEqual that allows null (an empty slot). */
    static void same(GameTestHelper h, Object actual, Object expected, String what) {
        if (!Objects.equals(actual, expected)) h.fail(what + ": expected " + expected + " but found " + actual);
    }

    static long count(Map<ItemResource, Long> m, ItemResource r) {
        return m.getOrDefault(r, 0L);
    }

    static void sameContents(GameTestHelper h, Map<ItemResource, Long> expected, Map<ItemResource, Long> actual, String what) {
        if (!expected.equals(actual)) h.fail(what + ": expected " + expected + " but found " + actual);
    }

    /** Sets a world side's mode through the screen's change path (which takes the side relative to the latch, run 2f). */
    static void sideMode(VaultTile t, ServerPlayer p, Direction side, int mode) {
        t.change(p, VaultLogic.Change.SIDE, VaultSides.relative(side.get3DDataValue(), t.facing()), mode, "");
    }

    /** #573: {@link #sideMode} for tests in other packages. */
    public static void setSideMode(VaultTile t, ServerPlayer p, Direction side, int mode) {
        sideMode(t, p, side, mode);
    }

    /**
     * Reads the vault's settings back from a save in the old format (before run 2f): world sides all {@code mode}, the
     * export switch off. Key, channel and owner stay.
     */
    static void oldSave(VaultTile t, int mode) {
        CompoundTag old = t.data(false);
        old.remove("rsides");
        old.putIntArray("sides", new int[]{mode, mode, mode, mode, mode, mode});
        old.putBoolean("export", false);
        t.readData(old, false);
    }

    // ------------------------------------------------------------------ 1. hoppers per side mode

    /**
     * A hopper above the vault (it inserts through the top) and one below (it pulls through the bottom). The top hopper
     * starts with 16 cobblestone, the channel with 8 stone. Both faces get {@code mode}; with {@code oldExportOff} the
     * vault instead reads an old save (every side {@code mode}, export off), which run 2f migrates.
     * Every tick: no cobble or stone is made or lost, and a flow the mode forbids never starts. Then each case waits
     * for its end state (or, when nothing may move, checks for 100 ticks that nothing does).
     */
    static void hopper(GameTestHelper h, int requested, boolean oldExportOff) {
        ServerPlayer p = player(h);
        BlockPos vaultPos = new BlockPos(2, 2, 2), topPos = vaultPos.above(), bottomPos = vaultPos.below();
        VaultTile t = placeFresh(h, p, vaultPos);
        h.assertValueEqual(t.sideMode(Direction.UP), VaultLogic.INSERT, "a new Personal vault's side mode");
        int mode = oldExportOff ? VaultLogic.migrateMode(requested, false) : requested;
        if (oldExportOff) oldSave(t, requested);
        else {
            sideMode(t, p, Direction.UP, mode);
            sideMode(t, p, Direction.DOWN, mode);
        }
        h.assertValueEqual(t.sideMode(Direction.UP), mode, "top side mode");
        h.assertValueEqual(t.sideMode(Direction.DOWN), mode, "bottom side mode");
        VaultStorage st = storage(h, t.channelId());
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE), stone = ItemResource.of(Items.STONE);
        h.assertValueEqual(insert(st, stone, 8), 8, "stone put in the channel");

        h.setBlock(bottomPos, Blocks.HOPPER);
        h.setBlock(topPos, Blocks.HOPPER);
        HopperBlockEntity top = h.getBlockEntity(topPos, HopperBlockEntity.class);
        HopperBlockEntity bottom = h.getBlockEntity(bottomPos, HopperBlockEntity.class);
        top.setItem(0, new ItemStack(Items.COBBLESTONE, 16));

        boolean mayIn = VaultLogic.mayInsert(mode, true), mayOut = VaultLogic.mayExtract(mode);
        h.onEachTick(() -> {
            Map<ItemResource, Long> c = contents(st);
            long cob = top.countItem(Items.COBBLESTONE) + bottom.countItem(Items.COBBLESTONE) + count(c, cobble);
            long stn = top.countItem(Items.STONE) + bottom.countItem(Items.STONE) + count(c, stone);
            h.assertTrue(cob == 16 && stn == 8, "items made or lost: cobble " + cob + "/16, stone " + stn + "/8");
            if (!mayIn) h.assertValueEqual(top.countItem(Items.COBBLESTONE), 16, "cobble left in the top hopper (insert not allowed)");
            if (!mayOut) h.assertTrue(bottom.isEmpty(), "the bottom hopper took items (extract not allowed)");
        });
        Runnable end = () -> {
            Map<ItemResource, Long> c = contents(st);
            h.assertValueEqual(top.countItem(Items.COBBLESTONE), mayIn ? 0 : 16, "cobble in the top hopper");
            long cobOut = mayOut ? (mayIn ? 16 : 0) : 0, stoneOut = mayOut ? 8 : 0;
            h.assertValueEqual((long) bottom.countItem(Items.COBBLESTONE), cobOut, "cobble in the bottom hopper");
            h.assertValueEqual((long) bottom.countItem(Items.STONE), stoneOut, "stone in the bottom hopper");
            h.assertValueEqual(count(c, cobble), (mayIn ? 16L : 0L) - cobOut, "cobble in the channel");
            h.assertValueEqual(count(c, stone), 8L - stoneOut, "stone in the channel");
        };
        if (!mayIn && !mayOut) h.startSequence().thenExecuteFor(100, end).thenExecute(end).thenSucceed();
        else h.startSequence().thenWaitUntil(end).thenExecuteFor(40, end).thenSucceed(); // and it stays so
    }

    // ------------------------------------------------------------------ 2. comparator

    /**
     * A comparator reading the vault. Empty: 0. Then 1 slot, half the slots and every slot in use (one sword per slot):
     * each time the comparator's output equals {@link VaultLogic#comparator} (1, the middle and 15). Emptied: 0 again.
     */
    static void comparator(GameTestHelper h) {
        ServerPlayer p = player(h);
        BlockPos vaultPos = new BlockPos(2, 1, 2), compPos = new BlockPos(2, 1, 3);
        h.setBlock(vaultPos.below(), Blocks.STONE);
        h.setBlock(compPos.below(), Blocks.STONE);
        VaultTile t = placeFresh(h, p, vaultPos);
        h.setBlock(compPos, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.NORTH)); // reads the vault (north)
        VaultStorage st = storage(h, t.channelId());
        int slots = st.size();
        ItemResource sword = ItemResource.of(Items.DIAMOND_SWORD);
        h.assertTrue(slots >= 4, "too few slots: " + slots);

        var seq = h.startSequence().thenWaitUntil(() -> signal(h, t, compPos, 0));
        int[] fills = {1, slots / 2, slots};
        int done = 0;
        for (int fill : fills) {
            int add = fill - done;
            done = fill;
            int expect = VaultLogic.comparator(fill, slots);
            seq = seq.thenExecute(() -> h.assertValueEqual(insert(st, sword, add), add, "swords put in"))
                    .thenWaitUntil(() -> signal(h, t, compPos, expect));
        }
        h.assertValueEqual(VaultLogic.comparator(1, slots), 1, "comparator for 1 slot");
        h.assertValueEqual(VaultLogic.comparator(slots, slots), 15, "comparator when full");
        seq.thenExecute(() -> h.assertValueEqual(extract(st, sword, slots), slots, "swords taken out"))
                .thenWaitUntil(() -> signal(h, t, compPos, 0))
                .thenSucceed();
    }

    private static void signal(GameTestHelper h, VaultTile t, BlockPos compPos, int expect) {
        h.assertValueEqual(t.comparator(), expect, "vault comparator value");
        ComparatorBlockEntity c = h.getBlockEntity(compPos, ComparatorBlockEntity.class);
        h.assertValueEqual(c.getOutputSignal(), expect, "comparator output");
        h.assertRedstoneSignal(compPos, Direction.NORTH, s -> s == expect, () -> Component.literal("redstone signal is not " + expect));
    }

    // ------------------------------------------------------------------ 3. break, drop, replace

    /**
     * Fill the channel (300 cobble over several slots, a named diamond, a worn sword). Break the vault with a mock
     * player holding a diamond pickaxe: the dropped vault carries {@code rift_vault_data}, the channel keeps every item
     * (an orphan while no vault is placed). Place the dropped vault elsewhere: same channel and key, same items, one
     * member again (not an orphan).
     */
    /** A vault set with /setblock (no player placed it) opens on the first click, on the Public white channel. */
    static void setByCommandOpens(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        h.setBlock(pos, RiftVaults.BLOCKS.get(VaultLogic.DRAKE).get());
        VaultTile t = h.getBlockEntity(pos, VaultTile.class);
        h.assertTrue(t.key() == null, "a vault set by command starts with no key");
        ServerPlayer p = player(h);
        t.open(p);
        h.assertTrue(t.key() != null && t.channelId() != null, "the first open gave the vault a channel");
        h.assertValueEqual(t.key().scope(), VaultKey.Scope.PUBLIC, "scope of a vault no player placed");
        h.succeed();
    }

    static void breakDropReplace(GameTestHelper h) {
        ServerPlayer p = player(h);
        MinecraftServer s = server(h);
        BlockPos first = new BlockPos(1, 1, 1), second = new BlockPos(3, 1, 3);
        VaultTile t = placeFresh(h, p, first);
        UUID channel = t.channelId();
        VaultKey key = t.key();
        VaultStorage st = storage(h, channel);
        ItemResource diamond = named(Items.DIAMOND, "Vault test diamond");
        ItemResource sword = damaged(Items.IRON_SWORD, 17);
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        h.assertValueEqual(insert(st, cobble, 300), 300, "cobble put in");
        h.assertValueEqual(insert(st, diamond, 5), 5, "named diamonds put in");
        h.assertValueEqual(insert(st, sword, 1), 1, "worn sword put in");
        Map<ItemResource, Long> before = contents(st);

        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        h.getLevel().destroyBlock(h.absolutePos(first), true, p);
        h.assertBlockNotPresent(RiftVaults.BLOCKS.get(VaultLogic.DRAKE).get(), first);

        Item vaultItem = RiftVaults.ITEMS.get(VaultLogic.DRAKE).get();
        List<ItemEntity> drops = h.getEntities(EntityType.ITEM, first, 2.0).stream().filter(e -> e.getItem().is(vaultItem)).toList();
        h.assertValueEqual(drops.size(), 1, "dropped vaults");
        ItemStack dropped = drops.get(0).getItem().copy();
        drops.get(0).discard();
        var data = dropped.get(RiftVaults.VAULT_DATA.get());
        h.assertTrue(data != null, "the dropped vault has no rift_vault_data");
        CompoundTag tag = data.copyTag();
        h.assertValueEqual(tag.getStringOr("channel", ""), channel.toString(), "channel on the dropped vault");
        h.assertValueEqual(tag.getStringOr("key", ""), key.asString(), "key on the dropped vault");

        VaultData.Channel ch = VaultNetwork.index(s).channel(channel);
        h.assertTrue(ch != null, "the channel was removed when its vault broke");
        h.assertTrue(ch.members.isEmpty(), "a broken vault is still a member: " + ch.members);
        sameContents(h, before, contents(storage(h, channel)), "channel after the break");

        VaultTile again = place(h, p, dropped, second);
        h.assertValueEqual(again.channelId(), channel, "channel of the placed-again vault");
        h.assertValueEqual(again.key(), key, "key of the placed-again vault");
        sameContents(h, before, contents(storage(h, channel)), "channel after placing again");
        h.assertValueEqual(ch.members.size(), 1, "members after placing again");
        h.assertTrue(ch.members.contains(again.member()), "the new vault is not a member");
        h.assertFalse(ch.orphan(), Component.literal("the channel is still an orphan"));
        h.succeed();
    }

    // ------------------------------------------------------------------ 4. re-key

    /**
     * A vault with items is re-keyed to a new colour (the confirm step is asked, because it leaves a channel with items;
     * the answer is "yes"). The vault is now on a new, empty channel; the old channel still holds exactly the same items
     * and is an orphan. No item was copied or lost.
     */
    static void rekey(GameTestHelper h) {
        ServerPlayer p = player(h);
        MinecraftServer s = server(h);
        BlockPos pos = new BlockPos(2, 1, 2);
        VaultTile t = placeFresh(h, p, pos);
        BlockPos abs = h.absolutePos(pos);
        p.snapTo(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 2.5); // in reach: the answer checks distance
        UUID oldChannel = t.channelId();
        VaultKey oldKey = t.key();
        VaultStorage oldSt = storage(h, oldChannel);
        h.assertValueEqual(insert(oldSt, ItemResource.of(Items.GOLD_INGOT), 200), 200, "gold put in");
        h.assertValueEqual(insert(oldSt, named(Items.EMERALD, "Re-key emerald"), 3), 3, "emeralds put in");
        Map<ItemResource, Long> before = contents(oldSt);

        VaultKey to = oldKey.withColour(0, (oldKey.c1() + 1) % VaultKey.COLOURS);
        h.assertTrue(VaultNetwork.index(s).byKey(to) == null, "the new key already has a channel");
        VaultNetwork.requestRekey(p, t, to, VaultNetwork.Via.SCREEN, -1);
        h.assertValueEqual(t.channelId(), oldChannel, "channel before the answer (the confirm step must wait)");
        VaultNetwork.Pending pending = pending(h, p);
        h.assertTrue(pending != null, "no confirm step was asked for a vault with items");
        VaultNetwork.answer(p, pending.nonce(), true);

        UUID newChannel = t.channelId();
        h.assertTrue(newChannel != null && !newChannel.equals(oldChannel), "the vault did not move to a new channel");
        h.assertValueEqual(t.key(), to, "key after the re-key");
        VaultData.Channel oldCh = VaultNetwork.index(s).channel(oldChannel);
        h.assertTrue(oldCh != null, "the old channel was removed");
        h.assertValueEqual(oldCh.key, oldKey, "old channel's key");
        h.assertTrue(!oldCh.members.contains(t.member()), "the vault is still a member of the old channel");
        sameContents(h, before, contents(storage(h, oldChannel)), "old channel after the re-key");
        h.assertTrue(contents(storage(h, newChannel)).isEmpty(), "items appeared on the new channel");
        h.assertTrue(VaultNetwork.index(s).channel(newChannel).members.contains(t.member()), "the vault is not a member of the new channel");
        h.succeed();
    }

    /** The re-key waiting for this player's answer (read by reflection: the map is private to VaultNetwork). */
    @SuppressWarnings("unchecked")
    private static VaultNetwork.Pending pending(GameTestHelper h, ServerPlayer p) {
        try {
            var f = VaultNetwork.class.getDeclaredField("PENDING");
            f.setAccessible(true);
            return ((Map<UUID, VaultNetwork.Pending>) f.get(null)).get(p.getUUID());
        } catch (ReflectiveOperationException e) {
            h.fail("cannot read VaultNetwork.PENDING: " + e);
            return null;
        }
    }

    // ------------------------------------------------------------------ 5. sort

    /**
     * 44 kinds (40 plain from the item registry, plus a named diamond, a named stick, a worn sword and a named shield),
     * eight of them split over two slots, laid out in shuffled slots; three filled slots are marked no-sort. After the
     * storage sort (the screen's order): the multiset of (item, components, count) is the same, the no-sort slots did
     * not change, and each kind sits in as few slots as before or fewer.
     */
    static void sort(GameTestHelper h) {
        ServerPlayer p = player(h);
        VaultTile t = placeFresh(h, p, new BlockPos(2, 1, 2));
        VaultStorage st = storage(h, t.channelId());
        List<ItemResource> kinds = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (kinds.size() >= 40) break;
            if (item == Items.AIR || item.getDefaultMaxStackSize() != 64 || item == RiftVaults.ITEMS.get(VaultLogic.DRAKE).get()) continue;
            kinds.add(ItemResource.of(item));
        }
        kinds.add(named(Items.DIAMOND, "Sort diamond"));
        kinds.add(named(Items.STICK, "Sort stick"));
        kinds.add(damaged(Items.DIAMOND_SWORD, 40));
        kinds.add(named(Items.SHIELD, "Sort shield"));
        int slots = st.size();
        h.assertTrue(slots >= kinds.size() + 8, "too few slots: " + slots);
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < slots; i++) order.add(i);
        Random rnd = new Random(0x50E7L);
        java.util.Collections.shuffle(order, rnd);
        int next = 0;
        for (int k = 0; k < kinds.size(); k++) {
            ItemResource r = kinds.get(k);
            int pieces = k < 8 ? 2 : 1;
            for (int piece = 0; piece < pieces; piece++) {
                int max = r.getMaxStackSize();
                int n = max <= 1 ? 1 : 1 + rnd.nextInt(max);
                int slot = order.get(next++);
                h.assertValueEqual(st.putDirect(slot, r, n), n, "items put in slot " + slot);
            }
        }
        int[] noSort = {order.get(3), order.get(20), order.get(45)};
        ItemResource[] noSortKey = new ItemResource[3];
        int[] noSortCount = new int[3];
        for (int i = 0; i < 3; i++) {
            h.assertTrue(st.setPinned(noSort[i], true), "no-sort refused");
            noSortKey[i] = st.key(noSort[i]);
            noSortCount[i] = st.count(noSort[i]);
            h.assertTrue(noSortKey[i] != null, "no-sort slot is empty");
        }
        Map<ItemResource, Long> before = contents(st);
        long total = st.totalItems();
        int used = st.usedSlots();
        h.assertValueEqual(before.size(), kinds.size(), "kinds before the sort");

        h.assertTrue(st.sort(VaultMenu.ORDER), "the sort moved nothing");
        sameContents(h, before, contents(st), "items after the sort");
        h.assertValueEqual(st.totalItems(), total, "item total after the sort");
        h.assertTrue(st.usedSlots() <= used, "the sort used more slots (" + st.usedSlots() + " > " + used + ")");
        for (int i = 0; i < 3; i++) {
            same(h, st.key(noSort[i]), noSortKey[i], "item in no-sort slot " + noSort[i]);
            h.assertValueEqual(st.count(noSort[i]), noSortCount[i], "count in no-sort slot " + noSort[i]);
        }
        h.assertTrue(!st.sort(VaultMenu.ORDER), "a second sort moved items again");
        h.succeed();
    }

    // ------------------------------------------------------------------ 6. random insert/extract against a model

    static final long RANDOM_SEED = 0x22_5EEDL;
    static final int RANDOM_STEPS = 2000;

    /**
     * 2,000 seeded random steps through the vault's top-side handler (the capability pipes get), the side on Both. Each step
     * is a root transaction with 1-3 operations (insert or extract, any slot or one slot), some inside a nested
     * transaction; about a quarter of the nested and root transactions are aborted. A plain map model runs beside it.
     * After every operation and every step: the handler shows exactly the model; inserts and extracts never report
     * more than asked or more than was there; an aborted transaction changes nothing. The seed is in every failure.
     */
    static void randomOps(GameTestHelper h) {
        ServerPlayer p = player(h);
        VaultTile t = placeFresh(h, p, new BlockPos(2, 1, 2));
        sideMode(t, p, Direction.UP, VaultLogic.BOTH); // run 2f: a new Personal vault's sides are In
        ResourceHandler<ItemResource> handler = t.handler(Direction.UP);
        h.assertTrue(handler != null, "no handler on the top side");
        h.assertTrue(handler == h.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                h.absolutePos(new BlockPos(2, 1, 2)), Direction.UP), "the capability is not the vault's side handler");
        List<ItemResource> kinds = List.of(ItemResource.of(Items.COBBLESTONE), ItemResource.of(Items.DIRT), ItemResource.of(Items.ENDER_PEARL),
                ItemResource.of(Items.DIAMOND_SWORD), damaged(Items.DIAMOND_SWORD, 3), named(Items.DIAMOND, "Random diamond"),
                ItemResource.of(Items.STONE));
        Random rnd = new Random(RANDOM_SEED);
        Map<ItemResource, Long> model = new HashMap<>();
        long inserted = 0, extracted = 0;
        for (int step = 0; step < RANDOM_STEPS; step++) {
            String where = " (seed " + Long.toHexString(RANDOM_SEED) + ", step " + step + ")";
            Map<ItemResource, Long> rootModel = new HashMap<>(model);
            long[] moved = new long[2];
            try (Transaction root = Transaction.openRoot()) {
                int ops = 1 + rnd.nextInt(3);
                for (int op = 0; op < ops; op++) {
                    if (rnd.nextInt(4) == 0) {
                        Map<ItemResource, Long> nestedModel = new HashMap<>(rootModel);
                        long[] nestedMoved = new long[2];
                        try (Transaction nested = Transaction.open(root)) {
                            randomOp(h, rnd, handler, kinds, nested, nestedModel, nestedMoved, where);
                            if (rnd.nextInt(4) != 0) {
                                nested.commit();
                                rootModel = nestedModel;
                                moved[0] += nestedMoved[0];
                                moved[1] += nestedMoved[1];
                            }
                        }
                        sameContents(h, rootModel, contents(handler), "after a nested transaction" + where);
                    } else {
                        randomOp(h, rnd, handler, kinds, root, rootModel, moved, where);
                    }
                }
                if (rnd.nextInt(4) != 0) {
                    root.commit();
                    model = rootModel;
                    inserted += moved[0];
                    extracted += moved[1];
                }
            }
            sameContents(h, model, contents(handler), "after the step" + where);
        }
        long total = model.values().stream().mapToLong(Long::longValue).sum();
        h.assertValueEqual(total, inserted - extracted, "items in = inserted - extracted");
        h.assertTrue(inserted > 1000 && extracted > 1000, "the sequence moved too little: in " + inserted + ", out " + extracted);
        h.succeed();
    }

    private static void randomOp(GameTestHelper h, Random rnd, ResourceHandler<ItemResource> handler, List<ItemResource> kinds,
                                 TransactionContext tx, Map<ItemResource, Long> model, long[] moved, String where) {
        boolean insert = rnd.nextBoolean();
        boolean oneSlot = rnd.nextInt(3) == 0;
        int slot = rnd.nextInt(handler.size());
        ItemResource r = oneSlot && !insert && rnd.nextBoolean() && !handler.getResource(slot).isEmpty()
                ? handler.getResource(slot) : kinds.get(rnd.nextInt(kinds.size()));
        int amount = r.getMaxStackSize() <= 1 ? 1 + rnd.nextInt(3) : 1 + rnd.nextInt(300);
        long had = count(model, r);
        long slotHad = handler.getResource(slot).equals(r) ? handler.getAmountAsLong(slot) : 0;
        int n;
        if (insert) n = oneSlot ? handler.insert(slot, r, amount, tx) : handler.insert(r, amount, tx);
        else n = oneSlot ? handler.extract(slot, r, amount, tx) : handler.extract(r, amount, tx);
        String what = (insert ? "insert " : "extract ") + amount + " " + r + (oneSlot ? " at slot " + slot : "") + " gave " + n + where;
        h.assertTrue(n >= 0 && n <= amount, "more than asked: " + what);
        if (!insert) h.assertTrue(n <= (oneSlot ? slotHad : had), "took more than was there: " + what);
        if (n > 0) model.put(r, had + (insert ? n : -n));
        if (model.getOrDefault(r, 0L) == 0) model.remove(r);
        moved[insert ? 0 : 1] += n;
        sameContents(h, model, contents(handler), what);
    }

    // ------------------------------------------------------------------ 7. save and reload

    /**
     * Fill a channel (cobble over several slots, a named diamond, a worn sword), keep an empty slot for ender pearls
     * (slot memory) and mark a filled slot no-sort. Force a save, read the channel's .dat file from disk and decode it
     * with the same SavedDataType codec: every slot (item, components, count, lock), memory and no-sort equal the live
     * ones. The index file on disk has the channel with its key and this vault as a member. (A real restart is not
     * possible inside one GameTest server.)
     */
    static void saveAndReload(GameTestHelper h) {
        ServerPlayer p = player(h);
        MinecraftServer s = server(h);
        VaultTile t = placeFresh(h, p, new BlockPos(2, 1, 2));
        UUID id = t.channelId();
        VaultStorage st = storage(h, id);
        h.assertValueEqual(insert(st, ItemResource.of(Items.COBBLESTONE), 300), 300, "cobble put in");
        h.assertValueEqual(insert(st, named(Items.DIAMOND, "Saved diamond"), 7), 7, "named diamonds put in");
        h.assertValueEqual(insert(st, damaged(Items.IRON_SWORD, 99), 1), 1, "worn sword put in");
        int memorySlot = st.size() - 1;
        h.assertTrue(st.setMemory(memorySlot, ItemResource.of(Items.ENDER_PEARL)), "slot memory refused");
        h.assertTrue(st.setPinned(0, true), "no-sort refused");
        st.changed();
        VaultNetwork.index(s).changed();

        s.getDataStorage().saveAndJoin();

        HolderLookup.Provider regs = s.registryAccess();
        var ops = regs.createSerializationContext(NbtOps.INSTANCE);
        int version = SharedConstants.getCurrentVersion().dataVersion().version();
        Path file = VaultItems.file(s, id);
        h.assertTrue(Files.exists(file), "no channel file at " + file);
        VaultModel<ItemResource> live = st.model();
        VaultModel<ItemResource> disk;
        try {
            Tag data = s.getDataStorage().readTagFromDisk(file, null, version).get("data");
            h.assertTrue(data != null, "the channel file has no data");
            var type = VaultItems.type(id, new VaultItems.Items(regs), regs, s.getFixerUpper());
            disk = type.codecFactory().create(null).parse(ops, data).getOrThrow().model;
        } catch (java.io.IOException e) {
            h.fail("cannot read " + file + ": " + e);
            return;
        }
        h.assertValueEqual(disk.size(), live.size(), "slots on disk");
        for (int i = 0; i < live.size(); i++) {
            same(h, disk.key(i), live.key(i), "item in slot " + i);
            h.assertValueEqual(disk.count(i), live.count(i), "count in slot " + i);
            h.assertValueEqual(disk.isLocked(i), live.isLocked(i), "lock of slot " + i);
            same(h, disk.memory(i), live.memory(i), "memory of slot " + i);
            h.assertValueEqual(disk.pinned(i), live.pinned(i), "no-sort of slot " + i);
        }
        h.assertValueEqual(disk.totals(), live.totals(), "items on disk");
        h.assertValueEqual(disk.memory(memorySlot), ItemResource.of(Items.ENDER_PEARL), "kept slot on disk");
        h.assertTrue(disk.pinned(0), "no-sort slot on disk");

        Path indexFile = VaultData.TYPE.id().withSuffix(".dat").resolveAgainst(s.getWorldPath(net.minecraft.world.level.storage.LevelResource.DATA));
        try {
            Tag data = s.getDataStorage().readTagFromDisk(indexFile, null, version).get("data");
            VaultData index = VaultData.TYPE.codecFactory().create(null).parse(ops, data).getOrThrow();
            VaultData.Channel ch = index.channel(id);
            h.assertTrue(ch != null, "the index file has no channel " + id);
            h.assertValueEqual(ch.key, t.key(), "channel key in the index file");
            h.assertTrue(ch.members.contains(t.member()), "the vault is not a member in the index file");
        } catch (java.io.IOException e) {
            h.fail("cannot read " + indexFile + ": " + e);
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ 8. data limit

    /**
     * Shrink the channel's data limits ({@link VaultStorage#resize}). Item limit just above a plain item's size: a
     * shulker box full of named stacks is refused (insert gives 0, nothing changes); cobble goes in. Channel limit set to
     * what is used now: a new kind (dirt) is refused, more cobble still fits its slot. The limits are put back after.
     */
    static void dataLimit(GameTestHelper h) {
        ServerPlayer p = player(h);
        MinecraftServer s = server(h);
        VaultTile t = placeFresh(h, p, new BlockPos(2, 1, 2));
        VaultStorage st = storage(h, t.channelId());
        ResourceHandler<ItemResource> handler = t.handler(Direction.UP);
        VaultModel<ItemResource> model = st.model();
        int size = st.size(), mult = model.multiplier();
        long channelLimit = model.channelLimit(), itemLimit = model.itemLimit();

        List<ItemStack> inside = new ArrayList<>();
        for (int i = 0; i < 27; i++) {
            ItemStack is = new ItemStack(Items.WRITABLE_BOOK);
            is.set(DataComponents.CUSTOM_NAME, Component.literal("Data limit test book number " + i + " with a long name"));
            inside.add(is);
        }
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(inside));
        ItemResource big = ItemResource.of(box);
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE), dirt = ItemResource.of(Items.DIRT);
        VaultItems.Items sizes = new VaultItems.Items(s.registryAccess());
        long plainBytes = Math.max(sizes.bytes(cobble), sizes.bytes(dirt)), bigBytes = sizes.bytes(big);
        h.assertTrue(bigBytes > plainBytes + 64, "the big item is not big: " + bigBytes + " vs " + plainBytes);
        try {
            // with the normal limits the big item would fit: the refusal below is the limit's doing
            h.assertTrue(model.budgetRefusal(big) == null, "the big item is refused even with the normal limits");
            st.resize(size, mult, channelLimit, plainBytes + 16);
            h.assertValueEqual(model.budgetRefusal(big), "item_too_big", "refusal of the big item");
            h.assertValueEqual(insert(handler, big, 1), 0, "big items put in");
            h.assertTrue(contents(st).isEmpty(), "the refused insert changed the channel");
            h.assertValueEqual(insert(handler, cobble, 10), 10, "cobble put in");

            st.resize(size, mult, model.bytesUsed(), itemLimit);
            h.assertValueEqual(model.budgetRefusal(dirt), "channel_full_data", "refusal of a new kind");
            h.assertValueEqual(insert(handler, dirt, 5), 0, "dirt put in with the channel's data full");
            h.assertValueEqual(insert(handler, cobble, 5), 5, "cobble added to its slot with the channel's data full");
            sameContents(h, Map.of(cobble, 15L), contents(st), "channel after the refusals");
        } finally {
            st.resize(size, mult, channelLimit, itemLimit);
        }
        h.assertValueEqual(model.channelLimit(), channelLimit, "channel limit put back");
        h.assertValueEqual(model.itemLimit(), itemLimit, "item limit put back");
        h.assertValueEqual(insert(handler, dirt, 5), 5, "dirt put in after the limits are back");
        h.succeed();
    }

    // ------------------------------------------------------------------ run 2f: pins and the filter

    /**
     * Pipe vs pin: the channel holds 32 cobblestone in a pinned slot and 16 in a plain one; a hopper under the vault
     * (bottom side Out) pulls. It gets the 16 and never one from the pinned slot (checked every tick, then for 60 more
     * ticks). A player's hand still takes from the pinned slot.
     */
    static void pipeSkipsPins(GameTestHelper h) {
        ServerPlayer p = player(h);
        BlockPos vaultPos = new BlockPos(2, 2, 2), bottomPos = vaultPos.below();
        VaultTile t = placeFresh(h, p, vaultPos);
        sideMode(t, p, Direction.DOWN, VaultLogic.EXTRACT);
        VaultStorage st = storage(h, t.channelId());
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        try (Transaction tx = Transaction.openRoot()) {
            h.assertValueEqual(st.insert(0, cobble, 32, tx), 32, "cobble in slot 1");
            h.assertValueEqual(st.insert(1, cobble, 16, tx), 16, "cobble in slot 2");
            tx.commit();
        }
        h.assertTrue(st.setPinned(0, true), "pin refused");
        h.setBlock(bottomPos, Blocks.HOPPER);
        HopperBlockEntity bottom = h.getBlockEntity(bottomPos, HopperBlockEntity.class);
        h.onEachTick(() -> {
            h.assertValueEqual(st.count(0), 32, "the pinned slot");
            h.assertValueEqual(bottom.countItem(Items.COBBLESTONE) + st.count(1), 16, "cobble made or lost");
        });
        Runnable end = () -> {
            h.assertValueEqual(bottom.countItem(Items.COBBLESTONE), 16, "cobble the hopper pulled");
            h.assertValueEqual(st.count(0), 32, "the pinned slot");
        };
        h.startSequence().thenWaitUntil(end).thenExecuteFor(60, end).thenExecute(() -> {
            // by hand (no side, no pipe rules): the pinned slot still gives
            try (Transaction tx = Transaction.openRoot()) {
                h.assertValueEqual(st.extract(0, cobble, 5, tx), 5, "a hand takes from a pinned slot");
                tx.commit();
            }
        }).thenSucceed();
    }

    /**
     * The filter with a tag: a hopper above the vault (top side In) holds 8 oak logs and 8 cobblestone. Allow list
     * {@code #minecraft:logs}: the logs go in, the cobble stays. Then a Block list of the same tag: the cobble goes in.
     */
    static void filterTag(GameTestHelper h) {
        ServerPlayer p = player(h);
        BlockPos vaultPos = new BlockPos(2, 1, 2), topPos = vaultPos.above();
        VaultTile t = placeFresh(h, p, vaultPos);
        sideMode(t, p, Direction.UP, VaultLogic.INSERT);
        VaultFilter allowLogs = new VaultFilter(false, List.of(), List.of("#minecraft:logs"));
        t.setFilter(allowLogs);
        h.assertTrue(t.filterAllows(ItemResource.of(Items.OAK_LOG)), "allow list: oak log");
        h.assertFalse(t.filterAllows(ItemResource.of(Items.COBBLESTONE)), Component.literal("allow list: cobble"));
        VaultStorage st = storage(h, t.channelId());
        ItemResource log = ItemResource.of(Items.OAK_LOG), cobble = ItemResource.of(Items.COBBLESTONE);
        h.setBlock(topPos, Blocks.HOPPER);
        HopperBlockEntity top = h.getBlockEntity(topPos, HopperBlockEntity.class);
        top.setItem(0, new ItemStack(Items.COBBLESTONE, 8));
        top.setItem(1, new ItemStack(Items.OAK_LOG, 8));
        h.onEachTick(() -> {
            Map<ItemResource, Long> c = contents(st);
            h.assertValueEqual(top.countItem(Items.COBBLESTONE) + count(c, cobble), 8L, "cobble made or lost");
            h.assertValueEqual(top.countItem(Items.OAK_LOG) + count(c, log), 8L, "logs made or lost");
        });
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(count(contents(st), log), 8L, "logs in the vault"))
                .thenExecuteFor(40, () -> h.assertValueEqual(top.countItem(Items.COBBLESTONE), 8, "cobble held back by the allow list"))
                .thenExecute(() -> t.setFilter(allowLogs.withBlock(true)))
                .thenWaitUntil(() -> h.assertValueEqual(count(contents(st), cobble), 8L, "cobble in the vault (block list)"))
                .thenSucceed();
    }

    /**
     * #120 moved the filter's chips and matching onto the shared {@code ui.FilterList} without changing the saved shape:
     * a filter saved before (Block list, items, a tag chip with a sub-path and a mod chip) reads back whole and filters
     * the same; the Block list is the shared Deny mode.
     */
    static void filterSavedBefore120(GameTestHelper h) {
        CompoundTag old = new CompoundTag();
        old.putBoolean("block", true);
        ListTag items = new ListTag();
        items.add(net.minecraft.nbt.StringTag.valueOf("minecraft:cobblestone"));
        items.add(net.minecraft.nbt.StringTag.valueOf("othermod:gone_item"));
        old.put("items", items);
        ListTag chips = new ListTag();
        for (String c : List.of("#minecraft:logs", "@create", "#c:ingots/iron")) chips.add(net.minecraft.nbt.StringTag.valueOf(c));
        old.put("chips", chips);
        VaultFilter f = VaultTile.readFilter(old);
        h.assertValueEqual(f.items, List.of("minecraft:cobblestone", "othermod:gone_item"), "items");
        h.assertValueEqual(f.chips, List.of("#minecraft:logs", "@create", "#c:ingots/iron"), "chips");
        h.assertValueEqual(VaultTile.filterTag(f), old, "saved again the same");
        h.assertValueEqual(f.mode(), dev.restjack.draconicascension.ui.FilterList.Mode.DENY, "block list is Deny");
        ServerPlayer p = player(h);
        VaultTile t = placeFresh(h, p, new BlockPos(2, 1, 2));
        t.setFilter(f);
        h.assertFalse(t.filterAllows(ItemResource.of(Items.OAK_LOG)), Component.literal("logs denied by tag"));
        h.assertFalse(t.filterAllows(ItemResource.of(Items.COBBLESTONE)), Component.literal("cobble denied by id"));
        h.assertFalse(t.filterAllows(ItemResource.of(Items.IRON_INGOT)), Component.literal("iron ingot denied by #c:ingots/iron"));
        h.assertTrue(t.filterAllows(ItemResource.of(Items.DIRT)), "dirt allowed");
        h.succeed();
    }

    // ------------------------------------------------------------------ run 2g: cards

    /** A card item with its setup, straight into the channel's socket (the screen's rules are unit-tested). */
    static void card(VaultStorage st, int socket, ItemStack card) {
        st.setCard(socket, card);
    }

    static ItemStack voidCard(VaultVoid.Setup s) {
        return VaultCardItem.withVoid(new ItemStack(RiftVaults.cardItem(VaultCards.Card.of(VaultCards.Kind.VOID))), s);
    }

    /**
     * Void card, Always, listing cobblestone: a hopper above brings 16 cobble and 4 stone. The stone goes in, the cobble
     * is destroyed as it comes (none is ever stored), lands in the Recently destroyed tray and counts as destroyed today.
     * A hand insert of cobble (through the menu's path, the storage itself) is never destroyed.
     */
    static void voidAlways(GameTestHelper h) {
        ServerPlayer p = player(h);
        BlockPos vaultPos = new BlockPos(2, 1, 2), topPos = vaultPos.above();
        VaultTile t = placeFresh(h, p, vaultPos);
        VaultStorage st = storage(h, t.channelId());
        card(st, 0, voidCard(VaultVoid.Setup.DEFAULT.withItem(0, "minecraft:cobblestone")));
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE), stone = ItemResource.of(Items.STONE);
        h.setBlock(topPos, Blocks.HOPPER);
        HopperBlockEntity top = h.getBlockEntity(topPos, HopperBlockEntity.class);
        top.setItem(0, new ItemStack(Items.COBBLESTONE, 16));
        top.setItem(1, new ItemStack(Items.STONE, 4));
        h.onEachTick(() -> h.assertValueEqual(count(contents(st), cobble), 0L, "cobble stored (Always never stores it)"));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(top.isEmpty(), "the hopper is not empty yet"))
                .thenExecute(() -> {
                    h.assertValueEqual(count(contents(st), stone), 4L, "stone in the vault");
                    h.assertValueEqual(st.destroyedToday(), 16L, "destroyed today");
                    var e = st.tray.get(0);
                    h.assertTrue(e != null && e.item().equals(cobble) && e.count() == 16, "the tray holds the 16 cobble: " + e);
                    h.assertValueEqual(insert(st, cobble, 5), 5, "a hand insert is never destroyed");
                    h.assertValueEqual(count(contents(st), cobble), 5L, "cobble put in by hand");
                })
                .thenSucceed();
    }

    /**
     * Void card, Only when full, listing cobblestone: the channel (Drake, no stack card: 60 slots of one stack) has 59
     * full slots of dirt and 32 cobble. A hopper brings 64 cobble: 32 fill the cobble slot, the other 32 are destroyed;
     * 4 stone (not listed) find no room and stay in the hopper.
     */
    static void voidWhenFull(GameTestHelper h) {
        ServerPlayer p = player(h);
        BlockPos vaultPos = new BlockPos(2, 1, 2), topPos = vaultPos.above();
        VaultTile t = placeFresh(h, p, vaultPos);
        VaultStorage st = storage(h, t.channelId());
        h.assertValueEqual(st.multiplier(), 1, "one stack a slot without a card");
        card(st, 0, voidCard(VaultVoid.Setup.DEFAULT.withMode(VaultVoid.WHEN_FULL).withItem(0, "minecraft:cobblestone")));
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE), dirt = ItemResource.of(Items.DIRT);
        int slots = st.size();
        h.assertValueEqual(insert(st, cobble, 32), 32, "cobble put in");
        h.assertValueEqual(insert(st, dirt, (slots - 1) * 64), (slots - 1) * 64, "dirt fills the rest");
        h.setBlock(topPos, Blocks.HOPPER);
        HopperBlockEntity top = h.getBlockEntity(topPos, HopperBlockEntity.class);
        top.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        top.setItem(1, new ItemStack(Items.STONE, 4));
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(top.countItem(Items.COBBLESTONE), 0, "cobble left in the hopper"))
                .thenExecuteFor(20, () -> h.assertValueEqual(top.countItem(Items.STONE), 4, "stone has no room and is not listed"))
                .thenExecute(() -> {
                    h.assertValueEqual(count(contents(st), cobble), 64L, "cobble in the vault: the slot filled first");
                    h.assertValueEqual(st.destroyedToday(), 32L, "only what didn't fit is destroyed");
                    h.assertValueEqual(count(contents(st), dirt), (long) (slots - 1) * 64, "dirt untouched");
                })
                .thenSucceed();
    }

    /**
     * An Upgrade Kit on a Drake vault with 300 cobble and a Drake Stack card: the block becomes Wyvern, the vault joins
     * the Wyvern channel of the same colours, the cobble and the card move up (nothing left behind), the kit is used.
     */
    static void kitUpgrade(GameTestHelper h) {
        ServerPlayer p = player(h);
        MinecraftServer s = server(h);
        BlockPos vaultPos = new BlockPos(2, 1, 2);
        VaultTile t = placeFresh(h, p, vaultPos);
        VaultKey drakeKey = t.key();
        UUID drake = t.channelId();
        VaultStorage low = storage(h, drake);
        card(low, 0, new ItemStack(RiftVaults.cardItem(VaultCards.Card.stack(VaultLogic.DRAKE))));
        h.assertValueEqual(low.multiplier(), 4, "Drake Stack card: 4 stacks a slot");
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        h.assertValueEqual(insert(low, cobble, 300), 300, "cobble put in");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RiftVaults.KITS.get(VaultLogic.WYVERN).get(), 1));
        VaultData.Channel lowCh = VaultNetwork.index(s).channel(drake);
        VaultNetwork.finishUpgrade(p, t, lowCh, drakeKey.withTier(VaultLogic.WYVERN), true, InteractionHand.MAIN_HAND, 1);
        h.assertBlockPresent(RiftVaults.BLOCKS.get(VaultLogic.WYVERN).get(), vaultPos);
        VaultTile up = h.getBlockEntity(vaultPos, VaultTile.class);
        h.assertValueEqual(up.key(), drakeKey.withTier(VaultLogic.WYVERN), "the same colours on Wyvern");
        h.assertFalse(drake.equals(up.channelId()), Component.literal("still on the Drake channel"));
        VaultStorage high = storage(h, up.channelId());
        h.assertValueEqual(count(contents(high), cobble), 300L, "cobble moved up");
        h.assertValueEqual(VaultCardItem.card(high.card(0)), VaultCards.Card.stack(VaultLogic.DRAKE), "the card moved up");
        h.assertValueEqual(high.size(), VaultLogic.DEFAULT_SLOTS[VaultLogic.WYVERN], "Wyvern slots");
        VaultData.Channel left = VaultNetwork.index(s).channel(drake);
        h.assertTrue(left == null || VaultNetwork.storage(s, drake).totalItems() == 0, "items left on the Drake channel");
        h.assertTrue(p.getMainHandItem().isEmpty(), "the kit was used");
        h.succeed();
    }

    /**
     * #675: the Wyvern channel of the same colours fills up while the upgrade question is open. Yes then refuses before
     * anything changes: the block stays Drake, the kit stays in hand, the cobble stays on the Drake channel.
     */
    static void kitUpgradeRechecks(GameTestHelper h) {
        ServerPlayer p = player(h);
        MinecraftServer s = server(h);
        BlockPos vaultPos = new BlockPos(2, 1, 2);
        VaultTile t = placeFresh(h, p, vaultPos);
        VaultKey drakeKey = t.key(), wyvernKey = drakeKey.withTier(VaultLogic.WYVERN);
        UUID drake = t.channelId();
        VaultStorage low = storage(h, drake);
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE), dirt = ItemResource.of(Items.DIRT);
        h.assertValueEqual(insert(low, cobble, 300), 300, "cobble put in");
        VaultData.Channel lowCh = VaultNetwork.index(s).channel(drake);
        h.assertTrue(VaultNetwork.upgradeRefusal(s, lowCh, wyvernKey) == null, "the move fits before the Wyvern channel fills");
        // meanwhile: the Wyvern channel fills with dirt
        VaultStorage high = storage(h, VaultNetwork.obtain(s, wyvernKey).id);
        h.assertTrue(insert(high, dirt, 1_000_000) > 0, "dirt put in the Wyvern channel");
        h.assertTrue(VaultNetwork.upgradeRefusal(s, lowCh, wyvernKey) != null, "the move no longer fits");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RiftVaults.KITS.get(VaultLogic.WYVERN).get(), 1));
        VaultNetwork.finishUpgrade(p, t, lowCh, wyvernKey, true, InteractionHand.MAIN_HAND, 1);
        h.assertBlockPresent(RiftVaults.BLOCKS.get(VaultLogic.DRAKE).get(), vaultPos);
        h.assertValueEqual(h.getBlockEntity(vaultPos, VaultTile.class).channelId(), drake, "the vault stays on the Drake channel");
        h.assertValueEqual(p.getMainHandItem().getCount(), 1, "the kit was not used");
        h.assertValueEqual(count(contents(low), cobble), 300L, "the cobble stays");
        h.succeed();
    }

    /**
     * Push / Pull card set to Cable at this vault: the bottom side is Out (a chest under it), the top In (a chest above
     * with dirt). With no power nothing moves and the card waits; with power the stone goes down, the dirt comes in, and
     * the store pays for it.
     */
    static void pushPull(GameTestHelper h) {
        ServerPlayer p = player(h);
        BlockPos vaultPos = new BlockPos(2, 1, 2), below = vaultPos.below(), above = vaultPos.above();
        h.setBlock(below.below(), Blocks.STONE);
        h.setBlock(below, Blocks.CHEST);
        VaultTile t = placeFresh(h, p, vaultPos);
        h.setBlock(above, Blocks.CHEST);
        sideMode(t, p, Direction.DOWN, VaultLogic.EXTRACT);
        sideMode(t, p, Direction.UP, VaultLogic.INSERT);
        VaultStorage st = storage(h, t.channelId());
        ItemStack pp = VaultCardItem.withPush(new ItemStack(RiftVaults.cardItem(VaultCards.Card.of(VaultCards.Kind.PUSH_PULL))),
                VaultPushPull.Setup.DEFAULT.withHere(t.member()).withPower(VaultPushPull.CABLE));
        card(st, 0, pp);
        ItemResource stone = ItemResource.of(Items.STONE), dirt = ItemResource.of(Items.DIRT);
        h.assertValueEqual(insert(st, stone, 32), 32, "stone put in");
        var down = h.getBlockEntity(below, net.minecraft.world.level.block.entity.ChestBlockEntity.class);
        var up = h.getBlockEntity(above, net.minecraft.world.level.block.entity.ChestBlockEntity.class);
        up.setItem(0, new ItemStack(Items.DIRT, 10));
        h.assertTrue(t.energyPort() != null, "the cable port is there with the card on Cable");
        long[] before = new long[1];
        h.startSequence()
                .thenExecuteFor(40, () -> {
                    h.assertTrue(down.isEmpty(), "pushed without power");
                    h.assertValueEqual(count(contents(st), dirt), 0L, "pulled without power");
                })
                .thenExecute(() -> {
                    h.assertValueEqual(t.pushState(), 2, "waiting for power");
                    t.energy.modifyEnergyStored(t.energy.getMaxOPStored());
                    before[0] = t.energy.getOPStored();
                })
                .thenWaitUntil(() -> {
                    h.assertValueEqual(down.countItem(Items.STONE), 32, "stone pushed down");
                    h.assertValueEqual(count(contents(st), dirt), 10L, "dirt pulled in");
                })
                .thenExecute(() -> {
                    h.assertTrue(up.isEmpty(), "the top chest is empty");
                    h.assertTrue(t.energy.getOPStored() < before[0], "the moves cost power");
                    h.assertValueEqual(t.pushState(), 1, "working");
                })
                .thenSucceed();
    }

    /**
     * #178: a Draconic wireless crystal linked to the vault fills the Push / Pull card's Cable port, the same port a cable
     * uses. With no card the binder's link is refused (no port); with the card on Cable it links and the vault's store
     * fills from the crystal. Set to Rift channel, the port goes and DE drops the link after about 5 seconds (the guide
     * says so: link after setting Cable).
     */
    static void crystalFillsCablePort(GameTestHelper h) {
        ServerPlayer p = player(h);
        BlockPos vaultPos = new BlockPos(2, 1, 2), crystalPos = new BlockPos(0, 1, 0);
        VaultTile t = placeFresh(h, p, vaultPos);
        ItemStack crystalItem = new ItemStack(com.brandon3055.draconicevolution.init.DEContent.ITEM_BASIC_WIRELESS_CRYSTAL.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, crystalItem);
        h.placeAt(p, crystalItem, crystalPos.below(), Direction.UP); // through the item, so the crystal gets its tier's store
        var crystal = h.getBlockEntity(crystalPos, com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalWirelessIO.class);
        BlockPos vaultAbs = h.absolutePos(vaultPos);
        h.assertTrue(t.energyPort() == null, "no port without a Push / Pull card");
        crystal.binderUsed(p, vaultAbs, Direction.UP);
        h.assertFalse(crystal.getReceivers().contains(vaultAbs), Component.literal("linked with no port"));

        VaultStorage st = storage(h, t.channelId());
        VaultPushPull.Setup cable = VaultPushPull.Setup.DEFAULT.withHere(t.member()).withPower(VaultPushPull.CABLE);
        ItemStack card = new ItemStack(RiftVaults.cardItem(VaultCards.Card.of(VaultCards.Kind.PUSH_PULL)));
        card(st, 0, VaultCardItem.withPush(card.copy(), cable));
        h.assertTrue(t.energyPort() != null, "the port is there with the card on Cable");
        com.brandon3055.brandonscore.api.power.IOPStorage crystalStore = crystalStore(crystal);
        h.assertTrue(crystalStore != null && crystalStore.getMaxOPStored() > 0, "the crystal has no store: " + crystalStore);
        crystalStore.modifyEnergyStored(crystalStore.getMaxOPStored());
        h.assertTrue(crystal.binderUsed(p, vaultAbs, Direction.UP), "the binder's link was refused with the card on Cable");
        h.assertTrue(crystal.getReceivers().contains(vaultAbs), "not linked with the card on Cable");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(t.energy.getOPStored() > 0, "the crystal has not filled the vault yet"))
                .thenExecute(() -> card(st, 0, VaultCardItem.withPush(card.copy(), cable.withPower(VaultPushPull.RIFT))))
                .thenExecute(() -> h.assertTrue(t.energyPort() == null, "the port stayed with the card on Rift channel"))
                .thenWaitUntil(() -> h.assertFalse(crystal.getReceivers().contains(vaultAbs), Component.literal("the crystal still holds the link")))
                .thenSucceed();
    }

    /** The crystal's own store: DE keeps it internal (no side shows it), so it is read from the field. */
    static com.brandon3055.brandonscore.api.power.IOPStorage crystalStore(Object crystal) {
        try {
            var f = com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalBase.class.getDeclaredField("opStorage");
            f.setAccessible(true);
            return (com.brandon3055.brandonscore.api.power.IOPStorage) f.get(crystal);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ #186: the title's "double"

    /** The title's end for {@code t} opened at the block by {@code p}, as the screen picks it from the view. */
    static String titleSuffix(ServerPlayer p, VaultTile t) {
        return String.valueOf(VaultLogic.titleSuffixKey(view(p, t).doubleBlock()));
    }

    /** The tooltips' note on doubled slots (#218) for {@code t} opened at the block by {@code p}, as the screen picks it. */
    static String slotsNote(ServerPlayer p, VaultTile t) {
        VaultMenu.View v = view(p, t);
        return String.valueOf(VaultLogic.slotsNoteKey(v.doubleBlock(), v.doubled()));
    }

    private static VaultMenu.View view(ServerPlayer p, VaultTile t) {
        return VaultMenu.view(p, VaultNetwork.storage(t.getLevel().getServer(), t.channelId()), t, t.key().tier());
    }

    /** Places a second vault beside {@code first}, on the side where it joins it into a double vault. */
    static VaultTile placeBeside(GameTestHelper h, ServerPlayer p, BlockPos first) {
        Direction facing = h.getBlockState(first).getValue(VaultBlock.FACING);
        VaultTile second = placeFresh(h, p, first.relative(facing.getClockWise()));
        h.assertTrue(second.isDoubleHalf() && h.getBlockEntity(first, VaultTile.class).isDoubleHalf(), "the two vaults did not join into a double");
        return second;
    }

    /** A single vault on a fresh channel: no "double" in the title, no doubled-slots note. */
    static void titleSingleFresh(GameTestHelper h) {
        ServerPlayer p = player(h);
        VaultTile t = placeFresh(h, p, new BlockPos(1, 1, 2));
        h.assertFalse(t.isDoubleHalf(), Component.literal("a lone vault is a double half"));
        h.assertValueEqual(titleSuffix(p, t), "null", "title end of a single vault on a fresh channel");
        h.assertValueEqual(slotsNote(p, t), "null", "doubled-slots note of a single vault on a fresh channel");
        h.succeed();
    }

    /**
     * A double vault, then one half broken: the other half is single again and its title drops "double"; the channel
     * keeps its doubled slots (nothing shrinks). #218: the title has no end then (it said "2x slots"); the tooltips say
     * in words that the channel keeps twice the slots.
     */
    static void titleSingleOnceDouble(GameTestHelper h) {
        ServerPlayer p = player(h);
        MinecraftServer s = server(h);
        BlockPos firstPos = new BlockPos(1, 1, 2);
        VaultTile first = placeFresh(h, p, firstPos);
        VaultTile second = placeBeside(h, p, firstPos);
        VaultData.Channel ch = VaultNetwork.index(s).channel(first.channelId());
        h.assertTrue(ch.doubled, "the channel is doubled after a double vault was placed");
        int slots = VaultLogic.effectiveSlots(ch.slots, ch.key.tier(), VaultConfig.tuning().slots(), ch.doubled);
        h.getLevel().destroyBlock(second.getBlockPos(), false, p);
        h.assertFalse(first.isDoubleHalf(), Component.literal("the half left behind is still a double half"));
        h.assertTrue(ch.doubled, "the channel lost its doubled slots");
        h.assertValueEqual(VaultLogic.effectiveSlots(ch.slots, ch.key.tier(), VaultConfig.tuning().slots(), ch.doubled), slots,
                "channel slots after a half broke");
        h.assertValueEqual(titleSuffix(p, first), "null", "title end of a single vault on a once-double channel");
        h.assertValueEqual(slotsNote(p, first), "slots.kept", "doubled-slots note of a single vault on a once-double channel");
        // a new single vault on the same channel (not beside the other, so it does not join) says the same
        VaultTile lone = placeFresh(h, p, new BlockPos(3, 1, 0));
        h.assertValueEqual(lone.channelId(), first.channelId(), "channel of the extra vault");
        h.assertFalse(lone.isDoubleHalf(), Component.literal("the extra vault joined a double"));
        h.assertValueEqual(titleSuffix(p, lone), "null", "title end of another single vault on that channel");
        h.assertValueEqual(slotsNote(p, lone), "slots.kept", "doubled-slots note of another single vault on that channel");
        h.succeed();
    }

    /** A real double vault: both halves say "double". */
    static void titleRealDouble(GameTestHelper h) {
        ServerPlayer p = player(h);
        BlockPos firstPos = new BlockPos(1, 1, 2);
        VaultTile first = placeFresh(h, p, firstPos);
        VaultTile second = placeBeside(h, p, firstPos);
        h.assertValueEqual(titleSuffix(p, first), "tier_title.double", "title end of the first half");
        h.assertValueEqual(titleSuffix(p, second), "tier_title.double", "title end of the second half");
        h.assertValueEqual(slotsNote(p, first), "slots.double", "doubled-slots note of the first half");
        h.succeed();
    }

    /**
     * #297: one Shift + drag batch, as the screen sends it. Every slot moves as a single shift-click would: two player
     * stacks and a hotbar stack go in, a vault slot of 200 dirt (Stack card) gives one normal stack even though the drag
     * sent it twice, a pinned slot still gives to the hand; the crafting grid, an unknown slot and a negative one are
     * skipped. Nothing is made or lost.
     */
    static void shiftDragBatch(GameTestHelper h) {
        ServerPlayer p = player(h);
        BlockPos vaultPos = new BlockPos(2, 1, 2);
        VaultTile t = placeFresh(h, p, vaultPos);
        p.setPos(h.absolutePos(vaultPos).getCenter().add(0, 1, 0));
        VaultStorage st = storage(h, t.channelId());
        card(st, 0, new ItemStack(RiftVaults.cardItem(VaultCards.Card.stack(VaultLogic.DRAKE))));
        ItemResource dirt = ItemResource.of(Items.DIRT), stone = ItemResource.of(Items.STONE), cobble = ItemResource.of(Items.COBBLESTONE),
                sand = ItemResource.of(Items.SAND);
        try (Transaction tx = Transaction.openRoot()) {
            h.assertValueEqual(st.insert(0, dirt, 200, tx), 200, "dirt in slot 1");
            h.assertValueEqual(st.insert(3, stone, 10, tx), 10, "stone in slot 4");
            tx.commit();
        }
        h.assertTrue(st.setPinned(3, true), "pin refused");
        var inv = p.getInventory();
        inv.clearContent();
        inv.setItem(9, new ItemStack(Items.COBBLESTONE, 32));
        inv.setItem(10, new ItemStack(Items.COBBLESTONE, 16));
        inv.setItem(0, new ItemStack(Items.SAND, 5));
        VaultMenu menu = new VaultMenu(1, inv, st, t, true, t.key().tier());
        p.containerMenu = menu;
        menu.craftSlots.setItem(0, new ItemStack(Items.STICK, 3));
        java.util.function.IntUnaryOperator playerSlot = i -> {
            for (var s : menu.slots) if (menu.playerIndex(s) == i) return menu.slots.indexOf(s);
            throw new IllegalStateException("no menu slot for inventory slot " + i);
        };
        java.util.function.IntUnaryOperator vaultSlot = i -> {
            for (var s : menu.slots) if (s instanceof VaultSlot vs && vs.channelSlot == i) return menu.slots.indexOf(s);
            throw new IllegalStateException("no menu slot for vault slot " + i);
        };
        int craft0 = menu.slots.indexOf(menu.craft.slots().get(0));
        menu.quickMoves(p, new int[]{playerSlot.applyAsInt(9), playerSlot.applyAsInt(9), playerSlot.applyAsInt(10), playerSlot.applyAsInt(0),
                vaultSlot.applyAsInt(0), vaultSlot.applyAsInt(0), vaultSlot.applyAsInt(3), craft0, 9999, -3});
        Map<ItemResource, Long> c = contents(st);
        h.assertValueEqual(count(c, cobble), 48L, "cobble in the vault");
        h.assertValueEqual(count(c, sand), 5L, "sand from the hotbar in the vault");
        h.assertValueEqual(st.count(0), 136, "vault slot 1 sent twice gives one stack");
        h.assertValueEqual(count(c, stone), 0L, "the pinned slot gives to the hand");
        h.assertValueEqual(inv.countItem(Items.DIRT), 64, "dirt in the player's inventory");
        h.assertValueEqual(inv.countItem(Items.STONE), 10, "stone in the player's inventory");
        h.assertValueEqual(inv.countItem(Items.COBBLESTONE) + inv.countItem(Items.SAND), 0, "player stacks left behind");
        h.assertValueEqual(menu.craftSlots.getItem(0).getCount(), 3, "the crafting grid is not part of a drag");
        menu.craftSlots.clearContent();
        h.succeed();
    }
}
