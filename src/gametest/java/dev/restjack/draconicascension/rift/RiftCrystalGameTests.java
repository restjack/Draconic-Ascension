package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import com.mojang.authlib.GameProfile;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;

import java.util.List;
import java.util.UUID;

/**
 * Rift Crystal load migrations. #90: wireless redstone (Send / Give) was removed. A crystal or item saved with Send or
 * Give loads as Off (the setting is gone), every other setting is kept, and the crystal keeps working.
 * <p>
 * #128: the Creative Rift Void Crystal became the Creative Rift Crystal's Void mode. A placed old void (its block id is
 * now an alias, its tile data the same type) loads in Void mode with its limit, sides, totals and peak; an old void item
 * places a Creative Rift Crystal in Void mode; a Creative Rift Crystal saved before #128 stays a Source.
 * <p>
 * #95: the item slots, chat alerts and Energy Core section are gone. Items in an old crystal's slots drop on the block
 * (also when it is broken before its first tick); old Reserve / Emergency values load without errors and are not saved
 * again (checked with every old setting in {@link #checkKept}). Crystal items never held the slots' items.
 */
public final class RiftCrystalGameTests {
    private RiftCrystalGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("rift_old_wireless_block_loads_as_off", DAGameTests.AIR_5x4x5, 100, RiftCrystalGameTests::oldBlock),
                new DAGameTests.Test("rift_old_wireless_item_loads_as_off", DAGameTests.AIR_5x4x5, 40, RiftCrystalGameTests::oldItem),
                new DAGameTests.Test("rift_old_void_crystal_loads_as_creative_void", DAGameTests.AIR_5x4x5, 100, RiftCrystalGameTests::oldVoidBlock),
                new DAGameTests.Test("rift_old_creative_crystal_stays_source", DAGameTests.AIR_5x4x5, 40, RiftCrystalGameTests::oldCreativeSource),
                new DAGameTests.Test("rift_old_void_item_places_creative_void", DAGameTests.AIR_5x4x5, 40, RiftCrystalGameTests::oldVoidItem),
                new DAGameTests.Test("rift_creative_source_void_switch", DAGameTests.AIR_5x4x5, 40, RiftCrystalGameTests::sourceVoidSwitch),
                new DAGameTests.Test("rift_old_slot_items_drop", DAGameTests.AIR_5x4x5, 60, RiftCrystalGameTests::oldSlots),
                new DAGameTests.Test("rift_comparator_follows_buffer", DAGameTests.AIR_5x4x5, 120, RiftCrystalGameTests::comparatorFollows));
    }

    private static final BlockPos AT = new BlockPos(2, 1, 2);

    private static RiftCrystalTile fresh(GameTestHelper h) {
        return fresh(h, RiftLogic.DRAKE);
    }

    private static RiftCrystalTile fresh(GameTestHelper h, int tier) {
        h.setBlock(AT, Blocks.AIR);
        h.setBlock(AT, RiftContent.CRYSTALS.get(tier).get());
        return h.getBlockEntity(AT, RiftCrystalTile.class);
    }

    /**
     * #267: the crystal tells a comparator only when its reading changes (no longer every second): a comparator next to
     * it still goes up when the buffer fills and back to 0 when it empties.
     */
    static void comparatorFollows(GameTestHelper h) {
        RiftCrystalTile r = fresh(h);
        BlockPos cmp = AT.south();
        h.setBlock(cmp.below(), Blocks.STONE);
        h.setBlock(cmp, Blocks.COMPARATOR.defaultBlockState().setValue(net.minecraft.world.level.block.ComparatorBlock.FACING, Direction.NORTH));
        java.util.function.IntSupplier out = () -> h.getBlockEntity(cmp, net.minecraft.world.level.block.entity.ComparatorBlockEntity.class).getOutputSignal();
        h.startSequence()
                .thenExecuteAfter(25, () -> h.assertValueEqual(out.getAsInt(), 0, "comparator with an empty crystal"))
                .thenExecute(() -> ((com.brandon3055.brandonscore.api.power.OPStorage) r.cap(null)).modifyEnergyStored(r.cap(null).getMaxOPStored() / 2))
                .thenWaitUntil(() -> h.assertTrue(out.getAsInt() == r.comparator() && out.getAsInt() > 0, "comparator reads the half full crystal: " + out.getAsInt()))
                .thenExecute(() -> ((com.brandon3055.brandonscore.api.power.OPStorage) r.cap(null)).modifyEnergyStored(-r.storedOP()))
                .thenWaitUntil(() -> h.assertValueEqual(out.getAsInt(), 0, "comparator after the crystal emptied"))
                .thenSucceed();
    }

    private static final long OLD_CAP = 2_500_000L, OLD_TOTAL = 48_300_000_000L, OLD_PEAK = 9_870_000L;

    /**
     * The tile data an old Creative Rift Void Crystal saved (same tile type as the Creative Rift Crystal): its settings
     * with no Source / Void switch, and the totals only a void wrote. {@code r} must be a Creative Rift Crystal.
     */
    private static CompoundTag oldVoidSave(RiftCrystalTile r) {
        CompoundTag tag = new CompoundTag();
        r.writeExtraNBT(tag);
        CompoundTag s = tag.getCompoundOrEmpty("rc_set");
        s.remove(RiftLogic.VOID_KEY);
        oldVoidSettings(s);
        tag.put("rc_set", s);
        tag.putLong(RiftLogic.OLD_VOID_TOTAL, OLD_TOTAL);
        tag.putLong("rv_peak", OLD_PEAK);
        tag.putLong("rv_last", 0);
        return tag;
    }

    /** An old void's settings, away from its defaults: a limit, two pull sides, redstone control. */
    private static void oldVoidSettings(CompoundTag s) {
        s.putInt("mode", RiftLogic.MODE_OUT);
        s.putIntArray("faces", new int[]{RiftLogic.FACE_PULL, RiftLogic.FACE_PULL, 0, 0, 0, 0});
        s.putInt("red", 2);
        s.putLong("vcap", OLD_CAP);
    }

    private static void checkVoidKept(GameTestHelper h, RiftCrystalTile r, String what) {
        h.assertTrue(r.isVoid(), what + ": loads in Void mode");
        h.assertTrue(r.tier() == RiftLogic.CREATIVE, what + ": is a Creative Rift Crystal");
        h.assertTrue(r.mode() == RiftLogic.MODE_OUT, what + ": an output, as the void was");
        h.assertTrue(r.voidCap() == OLD_CAP, what + ": intake limit kept, got " + r.voidCap());
        h.assertTrue(r.face(0) == RiftLogic.FACE_PULL && r.face(1) == RiftLogic.FACE_PULL && r.face(2) == 0, what + ": sides kept");
        h.assertTrue(r.redstone() == 2, what + ": redstone control kept");
        h.assertTrue(r.settingsTag().getBooleanOr(RiftLogic.VOID_KEY, false), what + ": saves the switch on Void from now on");
    }

    /**
     * #128: an old placed Creative Rift Void Crystal. Its id is an alias of the Creative Rift Crystal; its tile data loads
     * in Void mode with limit, sides, totals and peak kept. It still destroys what it gets and the comparator reads intake.
     */
    static void oldVoidBlock(GameTestHelper h) {
        var oldId = net.minecraft.resources.Identifier.fromNamespaceAndPath(dev.restjack.draconicascension.DraconicAscension.MODID, "creative_rift_void_crystal");
        h.assertTrue(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(oldId) == RiftContent.CRYSTALS.get(RiftLogic.CREATIVE).get(),
                "the old block id loads as the Creative Rift Crystal");
        h.assertTrue(dev.restjack.draconicascension.Migrations.merge("creative_rift_void_crystal") != null, "listed in Migrations.merges");
        RiftCrystalTile r = fresh(h, RiftLogic.CREATIVE);
        h.assertTrue(!r.isVoid(), "a new Creative Rift Crystal is a Source");
        r.readExtraNBT(oldVoidSave(r));
        checkVoidKept(h, r, "old void crystal");
        h.assertTrue(r.voidTotal() == OLD_TOTAL && r.voidPeak() == OLD_PEAK, "total destroyed and peak kept");
        // it still eats power: OP put in is destroyed next tick, counted, and read by a comparator
        long put = r.cap(null).receiveOP(1_000_000L, false);
        h.assertTrue(put == 1_000_000L, "takes power up to its limit, took " + put);
        h.succeedWhen(() -> {
            h.assertTrue(r.voidTotal() == OLD_TOTAL + 1_000_000L, "total grows from the old one");
            h.assertTrue(r.storedOP() == 0, "nothing left in it");
            checkVoidKept(h, r, "after ticking");
        });
    }

    /** #128: a Creative Rift Crystal saved before the switch (no switch, no void totals) stays a Source, as it was. */
    static void oldCreativeSource(GameTestHelper h) {
        RiftCrystalTile r = fresh(h, RiftLogic.CREATIVE);
        CompoundTag tag = new CompoundTag();
        r.writeExtraNBT(tag);
        CompoundTag s = tag.getCompoundOrEmpty("rc_set");
        s.remove(RiftLogic.VOID_KEY);
        s.putInt("mode", RiftLogic.MODE_BOTH);
        s.putIntArray("faces", new int[]{RiftLogic.FACE_PUSH, 0, 0, 0, 0, 0});
        tag.put("rc_set", s);
        tag.remove(RiftLogic.OLD_VOID_TOTAL);
        r.readExtraNBT(tag);
        h.assertTrue(!r.isVoid(), "stays a Source");
        h.assertTrue(r.mode() == RiftLogic.MODE_BOTH && r.face(0) == RiftLogic.FACE_PUSH, "mode and sides kept");
        // an old Creative Rift Crystal item (no switch in its settings) stays a Source too
        RiftCrystalTile i = fresh(h, RiftLogic.CREATIVE);
        ItemStack item = new ItemStack(RiftContent.CRYSTALS.get(RiftLogic.CREATIVE).get().asItem());
        item.set(RiftContent.SETTINGS.get(), CustomData.of(s));
        i.applyComponentsFromItemStack(item);
        h.assertTrue(!i.isVoid() && i.mode() == RiftLogic.MODE_BOTH, "old creative item: Source, mode kept");
        h.succeedWhen(() -> h.assertTrue(i.storedOP() == i.capOP(), "a Source keeps itself full"));
    }

    /** #128: old void items (with and without saved settings) place a Creative Rift Crystal in Void mode. */
    static void oldVoidItem(GameTestHelper h) {
        Item oldItem = RiftContent.OLD_VOID_ITEM.get();
        h.assertTrue(dev.restjack.draconicascension.Migrations.hidden("creative_rift_void_crystal"), "the old item is hidden (no tab, no JEI)");
        h.assertTrue(RiftContent.CRYSTALS.get(RiftLogic.CREATIVE).get().asItem() != oldItem, "the Creative Rift Crystal keeps its own item");
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "da-void-placer"));
        BlockPos plain = new BlockPos(1, 1, 1), saved = new BlockPos(3, 1, 3);
        h.setBlock(plain.below(), Blocks.STONE);
        h.setBlock(saved.below(), Blocks.STONE);
        // a fresh old item: Void mode with the void's defaults (every side pulls, no limit)
        ItemStack fresh = new ItemStack(oldItem);
        p.setItemInHand(InteractionHand.MAIN_HAND, fresh);
        h.placeAt(p, fresh, plain.below(), Direction.UP);
        h.assertTrue(h.getBlockState(plain).is(RiftContent.CRYSTALS.get(RiftLogic.CREATIVE).get()), "places a Creative Rift Crystal");
        RiftCrystalTile a = h.getBlockEntity(plain, RiftCrystalTile.class);
        h.assertTrue(a.isVoid() && a.mode() == RiftLogic.MODE_OUT && a.voidCap() == 0, "fresh old item: Void, output, Unlimited");
        for (int f = 0; f < 6; f++) h.assertTrue(a.face(f) == RiftLogic.FACE_PULL, "fresh old item: side " + f + " pulls");
        // an old item that carries a broken void's settings: all kept
        CompoundTag s = new CompoundTag();
        oldVoidSettings(s);
        ItemStack withSettings = new ItemStack(oldItem);
        withSettings.set(RiftContent.SETTINGS.get(), CustomData.of(s));
        p.setItemInHand(InteractionHand.MAIN_HAND, withSettings);
        h.placeAt(p, withSettings, saved.below(), Direction.UP);
        RiftCrystalTile b = h.getBlockEntity(saved, RiftCrystalTile.class);
        checkVoidKept(h, b, "old item with settings");
        // broken now, it drops a Creative Rift Crystal whose settings keep Void mode
        RiftCrystalTile c = fresh(h, RiftLogic.CREATIVE);
        ItemStack dropped = new ItemStack(RiftContent.CRYSTALS.get(RiftLogic.CREATIVE).get().asItem());
        dropped.set(RiftContent.SETTINGS.get(), CustomData.of(b.settingsTag()));
        c.applyComponentsFromItemStack(dropped);
        checkVoidKept(h, c, "new item from a void");
        h.succeed();
    }

    /** #128: the switch: Void is an output with pull sides, Source an input; other tiers have no switch. */
    static void sourceVoidSwitch(GameTestHelper h) {
        RiftCrystalTile r = fresh(h, RiftLogic.CREATIVE);
        r.setFace(2, RiftLogic.FACE_PUSH);
        r.setVoidMode(true);
        h.assertTrue(r.isVoid() && r.mode() == RiftLogic.MODE_OUT, "Void: an output");
        for (int f = 0; f < 6; f++) h.assertTrue(r.face(f) == RiftLogic.FACE_PULL, "no pull side before: side " + f + " pulls");
        r.setVoidCap(10_000L);
        r.setVoidMode(false);
        h.assertTrue(!r.isVoid() && r.mode() == RiftLogic.MODE_IN, "Source: an input");
        h.assertTrue(r.voidCap() == 10_000L, "the limit stays for the next switch");
        h.assertTrue(!r.settingsTag().getBooleanOr(RiftLogic.VOID_KEY, true), "saves Source");
        RiftCrystalTile d = fresh(h, RiftLogic.DRACONIC);
        d.setVoidMode(true);
        h.assertTrue(!d.isVoid() && !d.settingsTag().contains(RiftLogic.VOID_KEY), "a Draconic crystal has no switch");
        h.succeed();
    }

    /** Settings a player may have changed, all away from the defaults, plus the old wireless key. */
    private static void oldSettings(CompoundTag s, int wireless) {
        s.putInt("mode", RiftLogic.MODE_OUT);
        s.putIntArray("faces", new int[]{RiftLogic.FACE_PUSH, RiftLogic.FACE_PULL, 0, 0, 0, 0});
        s.putInt("prio", 7);
        s.putBoolean("over", true);
        s.putInt("red", 2);
        s.putInt("cmp", RiftLogic.CMP_FLOW);
        s.putBoolean("beam", false);
        s.putInt("res", 20);
        s.putInt("emg", 80);
        s.putInt(RiftLogic.OLD_WIRELESS_KEY, wireless);
    }

    private static void checkKept(GameTestHelper h, RiftCrystalTile r, String what) {
        h.assertTrue(r.mode() == RiftLogic.MODE_OUT, what + ": mode kept");
        h.assertTrue(r.face(0) == RiftLogic.FACE_PUSH && r.face(1) == RiftLogic.FACE_PULL && r.face(2) == 0, what + ": sides kept");
        h.assertTrue(r.priorityValue() == 7, what + ": priority kept");
        h.assertTrue(r.overflowOn(), what + ": overflow kept");
        h.assertTrue(r.redstone() == 2, what + ": redstone control kept");
        h.assertTrue(r.cmpMode() == RiftLogic.CMP_FLOW, what + ": comparator mode kept");
        h.assertTrue(!r.beam(), what + ": sky beam kept");
        // #95: the Energy Core section is gone: the old values load without errors and are not saved again
        h.assertTrue(!r.settingsTag().contains("res") && !r.settingsTag().contains("emg"), what + ": reserve and emergency dropped");
        h.assertTrue(!r.settingsTag().contains(RiftLogic.OLD_WIRELESS_KEY), what + ": the wireless setting is gone (Off), not saved again");
    }

    /**
     * A placed crystal saved with Send and one saved with Give, through its real save shape: settings kept, the old key
     * gone. The Give one was powering a lamp; after load it gives no redstone, the lamp goes out, and the crystal ticks on.
     */
    static void oldBlock(GameTestHelper h) {
        for (int wr : new int[]{RiftLogic.OLD_WIRELESS_SEND, RiftLogic.OLD_WIRELESS_GIVE}) {
            RiftCrystalTile r = fresh(h);
            CompoundTag tag = new CompoundTag();
            r.writeExtraNBT(tag);
            CompoundTag s = tag.getCompoundOrEmpty("rc_set");
            oldSettings(s, wr);
            tag.put("rc_set", s);
            r.readExtraNBT(tag);
            checkKept(h, r, wr == RiftLogic.OLD_WIRELESS_SEND ? "old Send crystal" : "old Give crystal");
        }
        // the lamp was lit by the old Give crystal (placed lit, without block updates, as the world saved it)
        BlockPos lamp = AT.relative(Direction.EAST);
        h.getLevel().setBlock(h.absolutePos(lamp), Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true), 2);
        RiftCrystalTile r = h.getBlockEntity(AT, RiftCrystalTile.class);
        h.succeedWhen(() -> {
            h.assertTrue(h.getLevel().getBestNeighborSignal(h.absolutePos(lamp)) == 0, "the crystal gives no redstone");
            h.assertTrue(!h.getBlockState(lamp).getValue(RedstoneLampBlock.LIT), "the lamp it powered goes out");
            h.assertTrue(r.status().equals("no_channel"), "the crystal still ticks (status " + r.status() + ")");
            checkKept(h, r, "after ticking");
        });
    }

    /** The item slots as a crystal saved them before #95: one {"s": stack} per slot, {} for an empty slot. */
    private static ListTag oldSlotList(GameTestHelper h, ItemStack... stacks) {
        var ops = h.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        ListTag l = new ListTag();
        for (ItemStack st : stacks) {
            CompoundTag e = new CompoundTag();
            if (!st.isEmpty()) ItemStack.CODEC.encodeStart(ops, st).result().ifPresent(t -> e.put("s", t));
            l.add(e);
        }
        return l;
    }

    private static RiftCrystalTile placeAt(GameTestHelper h, BlockPos pos) {
        h.setBlock(pos, RiftContent.CRYSTALS.get(RiftLogic.WYVERN).get());
        return h.getBlockEntity(pos, RiftCrystalTile.class);
    }

    /** A crystal's save with these old slot items added. */
    private static CompoundTag withOldSlots(GameTestHelper h, RiftCrystalTile r, ItemStack... stacks) {
        CompoundTag tag = new CompoundTag();
        r.writeExtraNBT(tag);
        h.assertTrue(!tag.contains(RiftCrystalTile.OLD_SLOTS_KEY), "a crystal saves no slots now");
        tag.put(RiftCrystalTile.OLD_SLOTS_KEY, oldSlotList(h, stacks));
        return tag;
    }

    private static int dropped(GameTestHelper h, Item item) {
        return h.getEntities(EntityType.ITEM).stream().filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
    }

    /**
     * #95: old saves with items in the charge and battery slots. The items stay in the save until the first server
     * tick, then drop on the block; one broken before that tick drops them too. Empty old slots drop nothing. After
     * that the crystal saves no slots and keeps working.
     */
    static void oldSlots(GameTestHelper h) {
        RiftCrystalTile both = placeAt(h, new BlockPos(1, 1, 1));
        both.readExtraNBT(withOldSlots(h, both, new ItemStack(Items.DIAMOND, 3), new ItemStack(Items.REDSTONE, 5)));
        h.assertTrue(both.hasOldSlots(), "the old items wait for the first tick");
        CompoundTag before = new CompoundTag();
        both.writeExtraNBT(before);
        h.assertTrue(before.getListOrEmpty(RiftCrystalTile.OLD_SLOTS_KEY).size() == 2, "saved before the first tick: the items are still in the save");

        RiftCrystalTile empty = placeAt(h, new BlockPos(3, 1, 3));
        empty.readExtraNBT(withOldSlots(h, empty, ItemStack.EMPTY, ItemStack.EMPTY));
        h.assertTrue(!empty.hasOldSlots(), "empty old slots: nothing to drop");

        BlockPos brokenAt = new BlockPos(3, 1, 1);
        RiftCrystalTile broken = placeAt(h, brokenAt);
        broken.readExtraNBT(withOldSlots(h, broken, ItemStack.EMPTY, new ItemStack(Items.EMERALD, 2)));
        h.destroyBlock(brokenAt);

        h.succeedWhen(() -> {
            h.assertTrue(!both.hasOldSlots(), "the old items left the crystal");
            h.assertTrue(dropped(h, Items.DIAMOND) == 3, "the 3 diamonds from the charge slot dropped");
            h.assertTrue(dropped(h, Items.REDSTONE) == 5, "the 5 redstone from the battery slot dropped");
            h.assertTrue(dropped(h, Items.EMERALD) == 2, "a crystal broken before its first tick dropped its 2 emeralds");
            CompoundTag after = new CompoundTag();
            both.writeExtraNBT(after);
            h.assertTrue(!after.contains(RiftCrystalTile.OLD_SLOTS_KEY), "not saved again");
            h.assertTrue(both.status().equals("no_channel"), "the crystal still ticks (status " + both.status() + ")");
        });
    }

    /** An item carrying saved settings (#20, #106) with Send or Give: placed, it loads as Off with the rest kept. */
    static void oldItem(GameTestHelper h) {
        for (int wr : new int[]{RiftLogic.OLD_WIRELESS_SEND, RiftLogic.OLD_WIRELESS_GIVE}) {
            RiftCrystalTile r = fresh(h);
            CompoundTag s = new CompoundTag();
            oldSettings(s, wr);
            ItemStack item = new ItemStack(RiftContent.CRYSTALS.get(0).get().asItem());
            item.set(RiftContent.SETTINGS.get(), CustomData.of(s));
            r.applyComponentsFromItemStack(item);
            checkKept(h, r, wr == RiftLogic.OLD_WIRELESS_SEND ? "old Send item" : "old Give item");
        }
        h.succeed();
    }
}
