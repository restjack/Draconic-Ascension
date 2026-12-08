package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.blocks.BlockBCore;
import com.brandon3055.brandonscore.utils.ItemNBTHelper;
import dev.restjack.draconicascension.DAContent;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.catalyst.Catalyst;
import dev.restjack.draconicascension.catalyst.CatalystTile;
import dev.restjack.draconicascension.fieldcrystal.FieldCrystalTile;
import dev.restjack.draconicascension.fieldcrystal.FieldCrystals;
import dev.restjack.draconicascension.fusion.FusionConductor;
import dev.restjack.draconicascension.fusion.TileFusionConductor;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.solar.SolarCrystalTile;
import dev.restjack.draconicascension.solar.SolarCrystals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;
import java.util.function.Function;

/**
 * #106: settings travel with the item the same way on every block. Break a block (its real drops: the loot table, or
 * Brandon's Core's own stack for the Fusion Conductor), place the item again, and the settings are back. An untouched
 * block gives a plain item that stacks with new ones.
 */
public final class SavedSettingsGameTests {
    private SavedSettingsGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("saved_settings_field_crystal", DAGameTests.AIR_5x4x5, 40, SavedSettingsGameTests::fieldCrystal),
                new DAGameTests.Test("saved_settings_solar_crystal", DAGameTests.AIR_5x4x5, 40, SavedSettingsGameTests::solarCrystal),
                new DAGameTests.Test("saved_settings_catalyst", DAGameTests.AIR_5x4x5, 40, SavedSettingsGameTests::catalyst),
                new DAGameTests.Test("saved_settings_fusion_conductor", DAGameTests.AIR_5x4x5, 40, SavedSettingsGameTests::fusionConductor),
                new DAGameTests.Test("saved_settings_untouched_magnet_stacks", DAGameTests.AIR_5x4x5, 40, SavedSettingsGameTests::magnetStacks));
    }

    private static final BlockPos A = new BlockPos(1, 1, 1), B = new BlockPos(3, 1, 3);

    /** The block's drops from its loot table (what a pickaxe, the wrench and an explosion that drops it give). */
    private static ItemStack drop(GameTestHelper h, BlockPos at) {
        ServerLevel level = h.getLevel();
        BlockPos abs = h.absolutePos(at);
        List<ItemStack> drops = Block.getDrops(level.getBlockState(abs), level, abs, level.getBlockEntity(abs));
        h.assertTrue(drops.size() == 1, "one item drops, got " + drops.size());
        h.setBlock(at, net.minecraft.world.level.block.Blocks.AIR);
        return drops.get(0);
    }

    /** Places the item's block at {@code at} and applies the item's data the way a placed block item does. */
    private static <T extends BlockEntity> T place(GameTestHelper h, BlockPos at, ItemStack item, Class<T> type) {
        h.setBlock(at, Block.byItem(item.getItem()));
        T t = h.getBlockEntity(at, type);
        t.applyComponentsFromItemStack(item);
        return t;
    }

    /**
     * Set settings through the tile's item read, break it, check the item carries them, place it, check they are back;
     * then an untouched block of the same kind gives a plain item.
     */
    private static <T extends BlockEntity> void roundTrip(GameTestHelper h, Block block, Class<T> type, DataComponentType<CustomData> component,
                                                          CompoundTag set, Function<T, CompoundTag> read, java.util.function.BiConsumer<T, CompoundTag> write) {
        h.setBlock(A, block);
        T t = h.getBlockEntity(A, type);
        write.accept(t, set);
        h.assertTrue(read.apply(t).equals(set), "settings set: " + read.apply(t));
        ItemStack item = drop(h, A);
        h.assertTrue(item.has(component), "the dropped item has no saved settings");
        T placed = place(h, B, item, type);
        h.assertTrue(read.apply(placed).equals(set), "settings after placing: " + read.apply(placed) + ", expected " + set);

        h.setBlock(A, block);
        ItemStack plain = drop(h, A);
        h.assertTrue(!plain.has(component), "an untouched block's item carries settings");
        h.assertTrue(ItemStack.isSameItemSameComponents(plain, new ItemStack(block.asItem())), "an untouched block's item stacks with a new one");
    }

    static void fieldCrystal(GameTestHelper h) {
        CompoundTag set = new CompoundTag();
        set.putIntArray("rad", new int[]{3, 2, 1});
        set.putInt("mode", 2);
        set.putInt("red", 1);
        set.putBoolean("area", true);
        set.putBoolean("arcs", false);
        roundTrip(h, FieldCrystals.BLOCK_LIST.get(2).get(), FieldCrystalTile.class, FieldCrystals.SETTINGS.get(), set,
                FieldCrystalTile::itemSettings, FieldCrystalTile::readItemSettings);
        h.succeed();
    }

    static void solarCrystal(GameTestHelper h) {
        CompoundTag set = new CompoundTag();
        set.putByte("red", (byte) 2);
        set.putByte("faces", (byte) 0x15);
        set.putBoolean("beams", false);
        roundTrip(h, SolarCrystals.BLOCK_LIST.get(1).get(), SolarCrystalTile.class, SolarCrystals.SETTINGS.get(), set,
                SolarCrystalTile::itemSettings, SolarCrystalTile::readItemSettings);
        h.succeed();
    }

    static void catalyst(GameTestHelper h) {
        CompoundTag set = new CompoundTag();
        set.putInt("red", 1);
        roundTrip(h, Catalyst.BLOCK.get(), CatalystTile.class, Catalyst.SETTINGS.get(), set,
                CatalystTile::itemSettings, CatalystTile::readItemSettings);
        h.succeed();
    }

    /** Brandon's Core way: the stack BlockBCore.playerDestroy makes, placed back through setPlacedBy. */
    static void fusionConductor(GameTestHelper h) {
        h.setBlock(A, DAContent.FUSION_CONDUCTOR.get());
        TileFusionConductor t = h.getBlockEntity(A, TileFusionConductor.class);
        t.autoCraft.set(false);
        t.pushOutput.set(true);
        t.powerInjectors.set(false);
        t.redstoneMode.set((byte) TileFusionConductor.RS_LOW);
        CompoundTag data = new CompoundTag();
        t.writeToItemStack(data, true);
        ItemStack item = new ItemStack(DAContent.ITEM_FUSION_CONDUCTOR.get());
        ItemNBTHelper.updateCompound(item, tag -> tag.put(BlockBCore.BC_TILE_DATA_TAG, data));
        h.assertTrue(FusionConductor.hasSavedSettings(item), "the item shows no saved settings");
        h.setBlock(A, net.minecraft.world.level.block.Blocks.AIR);

        h.setBlock(B, DAContent.FUSION_CONDUCTOR.get());
        BlockPos abs = h.absolutePos(B);
        DAContent.FUSION_CONDUCTOR.get().setPlacedBy(h.getLevel(), abs, h.getLevel().getBlockState(abs), null, item);
        TileFusionConductor p = h.getBlockEntity(B, TileFusionConductor.class);
        h.assertTrue(!p.autoCraft.get(), "auto-craft back");
        h.assertTrue(p.pushOutput.get(), "push output back");
        h.assertTrue(!p.powerInjectors.get(), "power injectors back");
        h.assertTrue(p.redstoneMode.get() == TileFusionConductor.RS_LOW, "redstone mode back");
        h.succeed();
    }

    /** #106 made the magnet follow the rule: an untouched magnet (no XP, no energy) gives a plain item. */
    static void magnetStacks(GameTestHelper h) {
        Block magnet = Gadgets.MAGNETS.get(dev.restjack.draconicascension.riftmagnet.MagnetLogic.WYVERN).get();
        h.setBlock(A, magnet);
        ItemStack plain = drop(h, A);
        h.assertTrue(!plain.has(Gadgets.MAGNET_DATA.get()), "an untouched magnet's item carries settings");
        h.succeed();
    }
}
