package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.blocks.BlockBCore;
import com.brandon3055.brandonscore.lib.IRSSwitchable.RSMode;
import com.brandon3055.brandonscore.utils.ItemNBTHelper;
import dev.restjack.draconicascension.DAContent;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.compactcore.CompactCoreTile;
import dev.restjack.draconicascension.fieldcrystal.FieldCrystalTile;
import dev.restjack.draconicascension.fieldcrystal.FieldCrystals;
import dev.restjack.draconicascension.fusion.TileFusionConductor;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.generator.CompactGeneratorTile;
import dev.restjack.draconicascension.generator.CompactGenerators;
import dev.restjack.draconicascension.grinder.MobGrinderTile;
import dev.restjack.draconicascension.grinder.MobGrinders;
import dev.restjack.draconicascension.rift.RiftContent;
import dev.restjack.draconicascension.rift.RiftCrystalTile;
import dev.restjack.draconicascension.riftmagnet.MagnetTile;
import dev.restjack.draconicascension.solar.SolarCrystalTile;
import dev.restjack.draconicascension.solar.SolarCrystals;
import dev.restjack.draconicascension.ward.WardCrystalTile;
import dev.restjack.draconicascension.ward.WardCrystals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;
import java.util.function.ToIntFunction;

import static dev.restjack.draconicascension.ui.RedstoneControl.Mode.*;

/**
 * #98: a redstone mode saved before the shared control loads as the same mode on every block, through the real load
 * code (the item's saved settings, or Brandon's Core's item data for the Fusion Conductor). Nothing is lost: the int
 * read back is the int saved. Brandon's Core's own RSMode (Compact Generator, Mob Grinder) runs the same as the shared
 * table.
 */
public final class RedstoneControlGameTests {
    private RedstoneControlGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("redstone_old_modes_crystals", DAGameTests.AIR_5x4x5, 40, RedstoneControlGameTests::crystals),
                new DAGameTests.Test("redstone_old_modes_machines", DAGameTests.AIR_5x4x5, 40, RedstoneControlGameTests::machines),
                new DAGameTests.Test("redstone_old_modes_fusion_conductor", DAGameTests.AIR_5x4x5, 40, RedstoneControlGameTests::conductor),
                new DAGameTests.Test("redstone_brandons_core_modes_match", DAGameTests.AIR_5x4x5, 20, RedstoneControlGameTests::brandonsCore));
    }

    private static final BlockPos AT = new BlockPos(2, 1, 2);
    /** The meaning of each saved int before #98 (Ignore / Signal / No signal), the same on these blocks. */
    private static final RedstoneControl.Mode[] OLD_THREE = {ALWAYS_ON, WITH_SIGNAL, WITHOUT_SIGNAL};

    private static <T extends BlockEntity> T fresh(GameTestHelper h, Block block, Class<T> type) {
        h.setBlock(AT, Blocks.AIR);
        h.setBlock(AT, block);
        return h.getBlockEntity(AT, type);
    }

    private static CompoundTag red(String key, int v) {
        CompoundTag t = new CompoundTag();
        t.putInt(key, v);
        return t;
    }

    /** Places the block, loads an item carrying {@code tag} in {@code component}, and reads the saved int back. */
    private static <T extends BlockEntity> int viaItem(GameTestHelper h, Block block, Class<T> type, DataComponentType<CustomData> component,
                                                       CompoundTag tag, ToIntFunction<T> read) {
        T t = fresh(h, block, type);
        ItemStack item = new ItemStack(block.asItem());
        item.set(component, CustomData.of(tag));
        t.applyComponentsFromItemStack(item);
        return read.applyAsInt(t);
    }

    private static void check(GameTestHelper h, String block, int saved, int loaded, RedstoneControl table, RedstoneControl.Mode meant) {
        h.assertTrue(loaded == saved, block + ": saved " + saved + " loaded as " + loaded + " (nothing may change)");
        h.assertTrue(table.mode(loaded) == meant, block + ": saved " + saved + " should be " + meant + ", is " + table.mode(loaded));
    }

    /** Field, Solar, Ward and Rift Crystal: old 0 / 1 / 2 keep their meaning, the new Always off (3) loads too. */
    static void crystals(GameTestHelper h) {
        RedstoneControl s = RedstoneControl.STANDARD;
        for (int v = 0; v <= 3; v++) {
            RedstoneControl.Mode meant = v < 3 ? OLD_THREE[v] : ALWAYS_OFF;
            FieldCrystalTile f = fresh(h, FieldCrystals.BLOCK_LIST.get(0).get(), FieldCrystalTile.class);
            f.readItemSettings(red("red", v));
            check(h, "Field Crystal", v, f.itemSettings().getIntOr("red", 0), s, meant);

            SolarCrystalTile so = fresh(h, SolarCrystals.BLOCK_LIST.get(0).get(), SolarCrystalTile.class);
            CompoundTag st = new CompoundTag();
            st.putByte("red", (byte) v);
            so.readItemSettings(st);
            check(h, "Solar Crystal", v, so.redstone.get(), s, meant);

            WardCrystalTile w = fresh(h, WardCrystals.BLOCK_LIST.get(0).get(), WardCrystalTile.class);
            w.applySettings(red("red", v), false, false);
            check(h, "Ward Crystal", v, w.settingsTag().getIntOr("red", -1), s, meant);

            RiftCrystalTile r = fresh(h, RiftContent.CRYSTALS.get(0).get(), RiftCrystalTile.class);
            r.applySettings(red("red", v), false);
            check(h, "Rift Crystal", v, r.redstone(), s, meant);
        }
        // a broken saved value loads as Always on, as the old clamp-free reads did for most blocks
        FieldCrystalTile f = fresh(h, FieldCrystals.BLOCK_LIST.get(0).get(), FieldCrystalTile.class);
        f.readItemSettings(red("red", 9));
        h.assertTrue(s.mode(f.itemSettings().getIntOr("red", 0)) == ALWAYS_ON, "a broken value loads as Always on");
        h.succeed();
    }

    /** Compact Core, Rift Magnet (old 0-2), Compact Generator and Mob Grinder (Brandon's Core 0-3), through the item. */
    static void machines(GameTestHelper h) {
        RedstoneControl s = RedstoneControl.STANDARD;
        for (int v = 0; v <= 3; v++) {
            RedstoneControl.Mode meant = v < 3 ? OLD_THREE[v] : ALWAYS_OFF;
            check(h, "Compact Core", v, viaItem(h, Gadgets.CORES.get(0).get(), CompactCoreTile.class, Gadgets.CORE_DATA.get(), red("red", v),
                    CompactCoreTile::redstone), s, meant);
            check(h, "Rift Magnet", v, viaItem(h, Gadgets.MAGNETS.get(dev.restjack.draconicascension.riftmagnet.MagnetLogic.WYVERN).get(), MagnetTile.class, Gadgets.MAGNET_DATA.get(), red("red", v),
                    MagnetTile::redstone), s, meant);
            // Brandon's Core order: always active, active high, active low, never active
            check(h, "Compact Generator", v, viaItem(h, CompactGenerators.BLOCK_LIST.get(0).get(), CompactGeneratorTile.class,
                    CompactGenerators.GEN_DATA.get(), red("rs", v), g -> g.getRSMode().index), s, meant);
            check(h, "Mob Grinder", v, viaItem(h, MobGrinders.BLOCK_LIST.get(0).get(), MobGrinderTile.class,
                    MobGrinders.GRINDER_DATA.get(), red("rs", v), g -> g.getRSMode().index), s, meant);
        }
        h.succeed();
    }

    /** Fusion Conductor: its saved 3 was "One craft per pulse" and stays Pulse; Always off is the new 4. */
    static void conductor(GameTestHelper h) {
        RedstoneControl.Mode[] meant = {ALWAYS_ON, WITH_SIGNAL, WITHOUT_SIGNAL, PULSE, ALWAYS_OFF};
        for (int v = 0; v < meant.length; v++) {
            TileFusionConductor t = fresh(h, DAContent.FUSION_CONDUCTOR.get(), TileFusionConductor.class);
            t.redstoneMode.set((byte) v);
            CompoundTag data = new CompoundTag();
            t.writeToItemStack(data, true);
            ItemStack item = new ItemStack(DAContent.ITEM_FUSION_CONDUCTOR.get());
            ItemNBTHelper.updateCompound(item, tag -> tag.put(BlockBCore.BC_TILE_DATA_TAG, data));
            TileFusionConductor p = fresh(h, DAContent.FUSION_CONDUCTOR.get(), TileFusionConductor.class);
            BlockPos abs = h.absolutePos(AT);
            DAContent.FUSION_CONDUCTOR.get().setPlacedBy(h.getLevel(), abs, h.getLevel().getBlockState(abs), null, item);
            check(h, "Fusion Conductor", v, p.redstoneMode.get(), RedstoneControl.CONDUCTOR, meant[v]);
            h.assertTrue(p.rsMode() == meant[v], "Fusion Conductor reads " + p.rsMode() + " for " + v);
        }
        h.succeed();
    }

    /** The Compact Generator and Mob Grinder keep Brandon's Core's RSMode: each index runs as the shared code does. */
    static void brandonsCore(GameTestHelper h) {
        h.assertTrue(RSMode.values().length == RedstoneControl.STANDARD.size(), "Brandon's Core has " + RSMode.values().length + " modes");
        for (RSMode m : RSMode.values())
            for (boolean signal : new boolean[]{false, true})
                h.assertTrue(m.canRun(signal) == RedstoneControl.STANDARD.runs(m.index, signal), m + " with signal " + signal);
        h.succeed();
    }
}
