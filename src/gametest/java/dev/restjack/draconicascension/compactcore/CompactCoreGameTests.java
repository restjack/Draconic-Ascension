package dev.restjack.draconicascension.compactcore;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.gadget.GadgetConfig;
import dev.restjack.draconicascension.gadget.Gadgets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.UUID;

import static dev.restjack.draconicascension.compactcore.CompactCoreLogic.*;

/**
 * Compact Energy Core Drake tier (#116): the code moved to the DA tier scale (0 Drake .. 3 Chaotic), so these check
 * that the old Wyvern / Draconic / Chaotic ids still are their tier, placed from an old save or from an item with
 * saved data, keep their settings, and that the Drake core's data carries up to Wyvern.
 */
public final class CompactCoreGameTests {
    private CompactCoreGameTests() {}

    private static final BlockPos AT = new BlockPos(2, 1, 2);

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("compact_core_old_ids_keep_tier", DAGameTests.AIR_5x4x5, 40, CompactCoreGameTests::oldIdsKeepTier),
                new DAGameTests.Test("compact_core_old_saves_keep_settings", DAGameTests.AIR_5x4x5, 40, CompactCoreGameTests::oldSavesKeepSettings),
                new DAGameTests.Test("compact_core_drake_upgrade_keeps", DAGameTests.AIR_5x4x5, 40, CompactCoreGameTests::drakeUpgradeKeeps),
                new DAGameTests.Test("compact_core_item_placer_owns", DAGameTests.AIR_9x5x9, 200, CompactCoreGameTests::itemPlacerOwns),
                new DAGameTests.Test("compact_core_screen_edits_limited", DAGameTests.AIR_5x4x5, 100, CompactCoreGameTests::screenEditsLimited));
    }

    private static Block byId(GameTestHelper h, String path) {
        Identifier id = Identifier.fromNamespaceAndPath("draconicascension", path);
        h.assertTrue(BuiltInRegistries.BLOCK.containsKey(id), "block not registered: " + path);
        return BuiltInRegistries.BLOCK.getValue(id);
    }

    private static CompactCoreTile fresh(GameTestHelper h, Block block) {
        h.setBlock(AT, Blocks.AIR);
        h.setBlock(AT, block);
        return h.getBlockEntity(AT, CompactCoreTile.class);
    }

    /** Settings as an old core saved them ("cc" in the world, the same tag in the item's compact_core_data). */
    private static CompoundTag oldSettings(long energy) {
        CompoundTag t = new CompoundTag();
        t.putLong("e", energy);
        t.putIntArray("sides", new int[]{SIDE_OUT, SIDE_IN, SIDE_OFF, SIDE_IN, SIDE_OUT, SIDE_OFF});
        t.putInt("red", RS_HIGH);
        t.putBoolean("store", false);
        return t;
    }

    private static void assertSettings(GameTestHelper h, String what, CompactCoreTile t, long energy) {
        h.assertTrue(t.storeStored() == energy, what + ": energy kept, got " + t.storeStored());
        h.assertTrue(t.side(Direction.DOWN) == SIDE_OUT && t.side(Direction.NORTH) == SIDE_OFF && t.side(Direction.EAST) == SIDE_OFF
                && t.side(Direction.SOUTH) == SIDE_IN, what + ": sides kept");
        h.assertTrue(t.redstone() == RS_HIGH, what + ": redstone kept, got " + t.redstone());
    }

    /** Every core id is its tier by name: the old ids did not move when Drake came in below Wyvern. */
    static void oldIdsKeepTier(GameTestHelper h) {
        h.assertTrue(Gadgets.CORES.size() == 4, "four core tiers");
        for (int tier = DRAKE; tier <= CHAOTIC; tier++) {
            String path = TIER_NAMES.get(tier) + "_compact_energy_core";
            Block block = byId(h, path);
            h.assertTrue(block == Gadgets.CORES.get(tier).get(), path + " is CORES.get(" + tier + ")");
            CompactCoreTile t = fresh(h, block);
            h.assertTrue(t.tier() == tier, path + ": tier " + tier + ", got " + t.tier());
            h.assertTrue(t.energy.getMaxOPStored() == CompactCoreTile.capacity(tier), path + ": capacity of its own tier");
            h.assertTrue(t.riftTier() == tier, path + ": channel storage counts as a tier " + tier + " crystal, got " + t.riftTier());
            h.assertTrue(t.storeEnd().tier() == tier, path + ": the channel end has its tier");
        }
        h.assertTrue(GadgetConfig.CORE_CAPACITY[DRAKE].getDefault() == 4_000_000L, "Drake default 4M OP");
        h.assertTrue(GadgetConfig.CORE_RATE[DRAKE].getDefault() == 64_000L, "Drake default 64k OP/t");
        h.assertTrue(GadgetConfig.CORE_CAPACITY[WYVERN].getDefault() == 64_000_000L, "Wyvern default still 64M OP");
        h.assertTrue(CompactCoreTile.capacity(DRAKE) < CompactCoreTile.capacity(WYVERN), "Drake holds less than Wyvern");
        h.succeed();
    }

    /** An old placed core (world save) and an old core item with saved data: tier and settings as before. */
    static void oldSavesKeepSettings(GameTestHelper h) {
        for (int tier = WYVERN; tier <= CHAOTIC; tier++) {
            String path = TIER_NAMES.get(tier) + "_compact_energy_core";
            Block block = byId(h, path);

            CompactCoreTile placed = fresh(h, block);
            CompoundTag save = new CompoundTag();
            save.put("cc", oldSettings(1_234_567L));
            placed.readExtraNBT(save);
            h.assertTrue(placed.tier() == tier, path + " (placed): tier kept");
            assertSettings(h, path + " (placed)", placed, 1_234_567L);

            CompactCoreTile fromItem = fresh(h, block);
            ItemStack item = new ItemStack(block.asItem());
            item.set(Gadgets.CORE_DATA.get(), CustomData.of(oldSettings(7_654_321L)));
            fromItem.applyComponentsFromItemStack(item);
            h.assertTrue(fromItem.tier() == tier, path + " (item): tier kept");
            assertSettings(h, path + " (item)", fromItem, 7_654_321L);
        }
        h.succeed();
    }

    /** The Wyvern Fusion takes the Drake core as its catalyst: its energy and settings land on the Wyvern core. */
    static void drakeUpgradeKeeps(GameTestHelper h) {
        CompactCoreTile drake = fresh(h, Gadgets.CORES.get(DRAKE).get());
        ItemStack drakeItem = new ItemStack(Gadgets.CORES.get(DRAKE).get().asItem());
        drakeItem.set(Gadgets.CORE_DATA.get(), CustomData.of(oldSettings(3_000_000L)));
        drake.applyComponentsFromItemStack(drakeItem);
        var data = drake.collectComponents().get(Gadgets.CORE_DATA.get());
        h.assertTrue(data != null, "a changed Drake core carries its data on the item");

        ItemStack result = new ItemStack(Gadgets.CORES.get(WYVERN).get().asItem());
        result.set(Gadgets.CORE_DATA.get(), data); // what GadgetItem.transferIngredientData does
        CompactCoreTile wyvern = fresh(h, Gadgets.CORES.get(WYVERN).get());
        wyvern.applyComponentsFromItemStack(result);
        h.assertTrue(wyvern.tier() == WYVERN, "the result is a Wyvern core");
        assertSettings(h, "Drake to Wyvern", wyvern, 3_000_000L);
        h.succeed();
    }

    private static net.neoforged.neoforge.common.util.FakePlayer player(GameTestHelper h, String name) {
        UUID id = UUID.randomUUID();
        return new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(), new com.mojang.authlib.GameProfile(id, name + "-" + id.toString().substring(0, 6)));
    }

    private static boolean member(GameTestHelper h, dev.restjack.draconicascension.rift.RiftChannel ch, BlockPos rel) {
        return ch.members.containsKey(dev.restjack.draconicascension.rift.RiftChannel.key(h.getLevel().dimension().identifier().toString(), h.absolutePos(rel).asLong()));
    }

    /**
     * A core item saved by player A with Channel storage on A's private channel (and A as owner, as older items carry):
     * placed by player B, B owns it and it is off the channel (never online, not a member, so never filled from it).
     * Placed by A, it joins again. A core saved in the world keeps its owner and channel.
     */
    static void itemPlacerOwns(GameTestHelper h) {
        var a = player(h, "da-core-a");
        var b = player(h, "da-core-b");
        var eng = dev.restjack.draconicascension.rift.RiftEngine.INSTANCE;
        String[] why = new String[1];
        var ch = eng.create(a, "da-test-core-item", false, why);
        if (ch == null) {
            h.fail("could not make a channel: " + why[0]);
            return;
        }
        CompoundTag saved = new CompoundTag();
        saved.putLong("e", 0L);
        saved.putIntArray("sides", new int[]{SIDE_IN, SIDE_IN, SIDE_IN, SIDE_IN, SIDE_IN, SIDE_IN});
        saved.putBoolean("store", true);
        saved.putString("chan", ch.id.toString());
        saved.putString("own", a.getUUID().toString());
        saved.putString("ownn", a.getGameProfile().name());
        Block block = Gadgets.CORES.get(WYVERN).get();
        BlockPos byB = new BlockPos(2, 2, 4), byA = new BlockPos(6, 2, 4), loaded = new BlockPos(4, 2, 7);

        ItemStack item = new ItemStack(block.asItem());
        item.set(Gadgets.CORE_DATA.get(), CustomData.of(saved.copy()));
        ItemStack forA = item.copy();
        b.setItemInHand(InteractionHand.MAIN_HAND, item);
        h.placeAt(b, item, byB.below(), Direction.UP);
        a.setItemInHand(InteractionHand.MAIN_HAND, forA);
        h.placeAt(a, forA, byA.below(), Direction.UP);
        CompactCoreTile tb = h.getBlockEntity(byB, CompactCoreTile.class), ta = h.getBlockEntity(byA, CompactCoreTile.class);
        h.assertTrue(b.getUUID().equals(tb.accessOwner()), "B's core is not owned by B: " + tb.accessOwnerName());
        h.assertTrue(tb.riftChannel() == null, "B's core kept A's channel");
        h.assertTrue(a.getUUID().equals(ta.accessOwner()), "A's core is not owned by A");
        h.assertTrue(ch.id.equals(ta.riftChannel()), "A's own core lost its channel");
        var newer = tb.collectComponents().get(Gadgets.CORE_DATA.get());
        h.assertTrue(newer == null || !newer.copyTag().contains("own"), "the item's data carries an owner");

        CompactCoreTile old = fresh(h, block, loaded);
        CompoundTag save = new CompoundTag();
        save.put("cc", saved.copy());
        old.readExtraNBT(save); // a core saved in the world
        h.assertTrue(a.getUUID().equals(old.accessOwner()), "a saved core lost its owner");
        h.assertTrue(ch.id.equals(old.riftChannel()), "a saved core lost its channel");

        h.succeedWhen(() -> {
            h.assertTrue(ta.riftOnline() && member(h, ch, byA), "A's core is not on A's channel yet");
            h.assertTrue(!tb.riftOnline() && !member(h, ch, byB), "B's core joined A's channel");
            eng.delete(ch, "gametest");
        });
    }

    private static CompactCoreTile fresh(GameTestHelper h, Block block, BlockPos at) {
        h.setBlock(at, Blocks.AIR);
        h.setBlock(at, block);
        return h.getBlockEntity(at, CompactCoreTile.class);
    }

    private static com.google.gson.JsonObject all(int v) {
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        o.addProperty("a", "all");
        o.addProperty("v", v);
        return o;
    }

    private static void allSides(GameTestHelper h, CompactCoreTile t, int v, String what) {
        for (Direction d : Direction.values()) h.assertTrue(t.side(d) == v, what + ": side " + d + " is " + t.side(d));
    }

    /**
     * The screen handler: the owner's edits are handled up to 20 a second for the block, then dropped until the next
     * second; another player's edit and an unknown action change nothing.
     */
    static void screenEditsLimited(GameTestHelper h) {
        var a = player(h, "da-core-edit-a");
        var b = player(h, "da-core-edit-b");
        CompactCoreTile t = fresh(h, Gadgets.CORES.get(WYVERN).get());
        BlockPos pos = h.absolutePos(AT);
        dev.restjack.draconicascension.gadget.GadgetNet.handle(a, all(SIDE_IN), pos, "all"); // the first editor claims it
        h.assertTrue(a.getUUID().equals(t.accessOwner()), "the first editor does not own the core");
        for (int i = 1; i < dev.restjack.draconicascension.NetRate.EDITS; i++)
            dev.restjack.draconicascension.gadget.GadgetNet.handle(a, all(i % 2 == 0 ? SIDE_IN : SIDE_OFF), pos, "all");
        allSides(h, t, SIDE_OFF, "20 edits in a second"); // the 20th (i = 19) set Off
        dev.restjack.draconicascension.gadget.GadgetNet.handle(a, all(SIDE_OUT), pos, "all");
        allSides(h, t, SIDE_OFF, "a 21st edit in the same second was handled");
        dev.restjack.draconicascension.gadget.GadgetNet.handle(b, all(SIDE_OUT), pos, "all");
        allSides(h, t, SIDE_OFF, "another player's edit was handled");
        com.google.gson.JsonObject odd = new com.google.gson.JsonObject();
        odd.addProperty("a", "x");
        dev.restjack.draconicascension.gadget.GadgetNet.handle(b, odd, pos, "x");
        dev.restjack.draconicascension.gadget.GadgetNet.handle(a, odd, pos, "x");
        allSides(h, t, SIDE_OFF, "an unknown action");
        h.runAfterDelay(dev.restjack.draconicascension.NetRate.EDIT_WINDOW + 1, () -> {
            dev.restjack.draconicascension.gadget.GadgetNet.handle(a, all(SIDE_OUT), pos, "all");
            allSides(h, t, SIDE_OUT, "an edit in the next second");
            h.succeed();
        });
    }
}
