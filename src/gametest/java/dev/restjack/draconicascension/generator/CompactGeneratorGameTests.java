package dev.restjack.draconicascension.generator;

import com.brandon3055.brandonscore.lib.IRSSwitchable;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.compactcore.CompactCoreTile;
import dev.restjack.draconicascension.gadget.Gadgets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;

import java.util.List;

import static dev.restjack.draconicascension.generator.GeneratorLogic.*;

/**
 * Compact Generator (#117): the charge slot is gone without losing items, Draconic and Chaotic burn items as well as
 * fluids, fuel buckets in a fuel slot go into the tank, Out sides (old saves: all on) and the fusion upgrade keeps them.
 */
public final class CompactGeneratorGameTests {
    private CompactGeneratorGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("generator_old_charge_slot_items_kept", DAGameTests.AIR_5x4x5, 60, CompactGeneratorGameTests::chargeSlot),
                new DAGameTests.Test("generator_fluid_tier_burns_items", DAGameTests.AIR_5x4x5, 100, CompactGeneratorGameTests::fluidTierBurnsItems),
                new DAGameTests.Test("generator_fuel_bucket_poured_into_tank", DAGameTests.AIR_5x4x5, 60, CompactGeneratorGameTests::bucketPoured),
                new DAGameTests.Test("generator_out_sides_saved_old_all_on", DAGameTests.AIR_5x4x5, 20, CompactGeneratorGameTests::sidesSaved),
                new DAGameTests.Test("generator_pushes_only_out_sides", DAGameTests.AIR_5x4x5, 60, CompactGeneratorGameTests::pushesOutSides),
                new DAGameTests.Test("generator_upgrade_keeps_settings", DAGameTests.AIR_5x4x5, 20, CompactGeneratorGameTests::upgradeKeeps));
    }

    private static Block block(int tier) {
        return CompactGenerators.BLOCK_LIST.get(tier).get();
    }

    private static CompactGeneratorTile place(GameTestHelper h, BlockPos pos, int tier) {
        h.setBlock(pos, block(tier));
        return h.getBlockEntity(pos, CompactGeneratorTile.class);
    }

    /**
     * An old save with items in the charge slot (4): fuel that fits moves into the fuel slots, the rest drops on the
     * block. Nothing is lost, and the old slot is empty after the first tick. Redstone Always off so nothing burns.
     */
    static void chargeSlot(GameTestHelper h) {
        CompactGeneratorTile fits = place(h, new BlockPos(1, 1, 1), DRACONIC);
        fits.setRSMode(IRSSwitchable.RSMode.NEVER_ACTIVE);
        fits.items.setStackInSlot(0, new ItemStack(Items.COAL, 60));
        fits.items.setStackInSlot(CompactGeneratorTile.OLD_CHARGE_SLOT, new ItemStack(Items.COAL, 10));

        CompactGeneratorTile notFuel = place(h, new BlockPos(3, 1, 3), DRAKE);
        notFuel.setRSMode(IRSSwitchable.RSMode.NEVER_ACTIVE);
        notFuel.items.setStackInSlot(CompactGeneratorTile.OLD_CHARGE_SLOT, new ItemStack(Items.DIAMOND, 3));
        for (int i = 0; i < FUEL_SLOTS; i++) notFuel.items.setStackInSlot(i, ItemStack.EMPTY);

        CompactGeneratorTile full = place(h, new BlockPos(3, 1, 1), WYVERN);
        full.setRSMode(IRSSwitchable.RSMode.NEVER_ACTIVE);
        for (int i = 0; i < FUEL_SLOTS; i++) full.items.setStackInSlot(i, new ItemStack(Items.BLAZE_ROD, 64));
        full.items.setStackInSlot(CompactGeneratorTile.OLD_CHARGE_SLOT, new ItemStack(Items.COAL, 5));

        h.succeedWhen(() -> {
            for (CompactGeneratorTile t : List.of(fits, notFuel, full))
                h.assertTrue(t.items.getStackInSlot(CompactGeneratorTile.OLD_CHARGE_SLOT).isEmpty(), "old charge slot emptied");
            h.assertTrue(fits.items.getStackInSlot(0).is(Items.COAL) && fits.items.getStackInSlot(0).getCount() == 64, "slot 0 topped up to 64");
            h.assertTrue(fits.items.getStackInSlot(1).is(Items.COAL) && fits.items.getStackInSlot(1).getCount() == 6, "the other 6 coal in slot 1");
            for (int i = 0; i < FUEL_SLOTS; i++) h.assertTrue(notFuel.items.getStackInSlot(i).isEmpty(), "a non-fuel item never goes in a fuel slot");
            var drops = h.getEntities(EntityType.ITEM);
            h.assertTrue(drops.stream().filter(e -> e.getItem().is(Items.DIAMOND)).mapToInt(e -> e.getItem().getCount()).sum() == 3,
                    "the 3 diamonds dropped on the block");
            h.assertTrue(drops.stream().filter(e -> e.getItem().is(Items.COAL)).mapToInt(e -> e.getItem().getCount()).sum() == 5,
                    "the 5 coal that did not fit dropped (fuel slots full)");
        });
    }

    /** A Draconic generator with an empty tank burns coal from its fuel slots (before #117 it could not). */
    static void fluidTierBurnsItems(GameTestHelper h) {
        CompactGeneratorTile g = place(h, new BlockPos(2, 1, 2), DRACONIC);
        h.assertTrue(g.items.isItemValid(0, new ItemStack(Items.COAL)), "Draconic fuel slots take coal");
        h.assertTrue(g.fluidHandler() != null && g.tankCapacity() > 0, "Draconic keeps its tank");
        g.items.setStackInSlot(0, new ItemStack(Items.COAL, 8));
        h.succeedWhen(() -> {
            h.assertTrue(g.opStorage.getOPStored() > 0, "made OP from coal");
            h.assertTrue(g.items.getStackInSlot(0).getCount() < 8, "coal was burnt");
        });
    }

    /** A lava bucket in a fuel slot of a fluid tier goes into the tank; the empty bucket stays in that slot. */
    static void bucketPoured(GameTestHelper h) {
        CompactGeneratorTile g = place(h, new BlockPos(2, 1, 2), CHAOTIC);
        g.setRSMode(IRSSwitchable.RSMode.NEVER_ACTIVE); // nothing burns, so the tank keeps all 1000 mB
        g.items.setStackInSlot(2, new ItemStack(Items.LAVA_BUCKET));
        h.succeedWhen(() -> {
            h.assertTrue(g.items.getStackInSlot(2).is(Items.BUCKET), "the empty bucket stays in the slot");
            h.assertTrue(g.tankFluid() == Fluids.LAVA && g.tankAmountNow() == 1000, "1000 mB of lava in the tank, got " + g.tankAmountNow());
        });
    }

    /** Out sides save with the block; a generator saved before #117 (no "faces") loads with every side Out. */
    static void sidesSaved(GameTestHelper h) {
        CompactGeneratorTile from = place(h, new BlockPos(1, 1, 1), WYVERN), to = place(h, new BlockPos(3, 1, 3), WYVERN);
        h.assertTrue(from.faces.get() == ALL_FACES, "a new generator starts with all six sides Out");
        from.faces.set((byte) 0x05);
        CompoundTag tag = new CompoundTag();
        from.writeExtraNBT(tag);
        to.readExtraNBT(tag);
        h.assertTrue(to.faces.get() == 0x05, "Out sides after save and load, got " + to.faces.get());

        tag.getCompound("cg").orElseThrow().remove("faces"); // as saved before #117
        to.faces.set((byte) 0);
        to.readExtraNBT(tag);
        h.assertTrue(to.faces.get() == ALL_FACES, "an old generator loads with every side Out, got " + to.faces.get());
        h.succeed();
    }

    /** OP goes only into the block on an Out side: a core East (Out) fills, a core West (Off) gets nothing. */
    static void pushesOutSides(GameTestHelper h) {
        BlockPos gen = new BlockPos(2, 1, 2);
        CompactGeneratorTile g = place(h, gen, DRAKE);
        g.setRSMode(IRSSwitchable.RSMode.NEVER_ACTIVE);
        BlockPos abs = h.absolutePos(gen);
        h.getLevel().setBlockAndUpdate(abs.east(), Gadgets.CORES.get(0).get().defaultBlockState());
        h.getLevel().setBlockAndUpdate(abs.west(), Gadgets.CORES.get(0).get().defaultBlockState());
        CompactCoreTile east = (CompactCoreTile) h.getLevel().getBlockEntity(abs.east());
        CompactCoreTile west = (CompactCoreTile) h.getLevel().getBlockEntity(abs.west());
        g.faces.set((byte) (1 << Direction.EAST.get3DDataValue()));
        g.opStorage.modifyEnergyStored(100_000);
        h.succeedWhen(() -> {
            h.assertTrue(east.storeStored() > 0, "the core on the Out side (East) got OP");
            h.assertTrue(west.storeStored() == 0, "the core on the Off side (West) got none, got " + west.storeStored());
        });
    }

    /**
     * The fusion upgrade copies the item data of the lower tier (CompactGenerators.GeneratorItem): a Wyvern's mode,
     * redstone, OP and Out sides land on the Draconic, which has the 4 fuel slots and the tank.
     */
    static void upgradeKeeps(GameTestHelper h) {
        CompactGeneratorTile wyvern = place(h, new BlockPos(1, 1, 1), WYVERN);
        wyvern.mode.set((byte) PERFORMANCE);
        wyvern.setRSMode(IRSSwitchable.RSMode.ACTIVE_HIGH);
        wyvern.faces.set((byte) 0x30);
        wyvern.opStorage.modifyEnergyStored(12_345);
        var data = wyvern.collectComponents().get(CompactGenerators.GEN_DATA.get());
        h.assertTrue(data != null, "a changed generator carries its data on the item");

        ItemStack result = new ItemStack(block(DRACONIC).asItem());
        result.set(CompactGenerators.GEN_DATA.get(), data); // what transferIngredientData does
        CompactGeneratorTile draconic = place(h, new BlockPos(3, 1, 3), DRACONIC);
        draconic.applyComponentsFromItemStack(result);
        h.assertTrue(draconic.modeIndex() == PERFORMANCE, "mode kept");
        h.assertTrue(draconic.getRSMode() == IRSSwitchable.RSMode.ACTIVE_HIGH, "redstone kept");
        h.assertTrue(draconic.faces.get() == 0x30, "Out sides kept, got " + draconic.faces.get());
        h.assertTrue(draconic.opStorage.getOPStored() == 12_345, "OP kept");
        h.assertTrue(draconic.items.isItemValid(0, new ItemStack(Items.COAL)), "the Draconic still has item fuel slots");
        h.assertTrue(draconic.tankCapacity() > 0, "and a tank");
        h.succeed();
    }
}
