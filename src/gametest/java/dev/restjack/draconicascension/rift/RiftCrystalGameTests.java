package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;

import java.util.List;

/**
 * Rift Crystal load migrations. #90: wireless redstone (Send / Give) was removed. A crystal or item saved with Send or
 * Give loads as Off (the setting is gone), every other setting is kept, and the crystal keeps working.
 */
public final class RiftCrystalGameTests {
    private RiftCrystalGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("rift_old_wireless_block_loads_as_off", DAGameTests.AIR_5x4x5, 100, RiftCrystalGameTests::oldBlock),
                new DAGameTests.Test("rift_old_wireless_item_loads_as_off", DAGameTests.AIR_5x4x5, 40, RiftCrystalGameTests::oldItem));
    }

    private static final BlockPos AT = new BlockPos(2, 1, 2);

    private static RiftCrystalTile fresh(GameTestHelper h) {
        h.setBlock(AT, Blocks.AIR);
        h.setBlock(AT, RiftContent.CRYSTALS.get(0).get());
        return h.getBlockEntity(AT, RiftCrystalTile.class);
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
        h.assertTrue(r.reservePct() == 20 && r.emergencyPct() == 80, what + ": reserve and emergency kept");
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
