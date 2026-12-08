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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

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
                new DAGameTests.Test("compact_core_drake_upgrade_keeps", DAGameTests.AIR_5x4x5, 40, CompactCoreGameTests::drakeUpgradeKeeps));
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
}
