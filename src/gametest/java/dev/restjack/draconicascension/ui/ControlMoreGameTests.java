package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.init.DEContent;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.riftcharge.ChargeLogic;
import dev.restjack.draconicascension.riftcharge.ChargerTile;
import dev.restjack.draconicascension.riftcharge.RiftCharge;
import dev.restjack.draconicascension.weave.Weave;
import dev.restjack.draconicascension.weave.WeaveCard;
import dev.restjack.draconicascension.weave.WeaveLogic;
import dev.restjack.draconicascension.weave.WeaveTile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * #487: the shared Control on more machines, one test per mode. A Rift Charger and a Weave I/O with no signal and one
 * with a redstone block beside it: each works exactly when the shared table says ({@link RedstoneControl#runs}). The
 * charger charges the item in its charge slot only then; the I/O moves cobblestone from one chest to the other only
 * then. The block's status line says what the Control panel says while it is stopped. No config is changed (GameTests
 * run side by side).
 */
public final class ControlMoreGameTests {
    private ControlMoreGameTests() {}

    public static List<DAGameTests.Test> tests() {
        List<DAGameTests.Test> out = new ArrayList<>();
        for (RedstoneControl.Mode m : RedstoneControl.STANDARD.modes()) {
            out.add(new DAGameTests.Test("control_rift_charger_" + m.id, DAGameTests.AIR_5x4x5, 60, h -> charger(h, m)));
            out.add(new DAGameTests.Test("control_weave_io_" + m.id, DAGameTests.AIR_9x5x9, 100, h -> weave(h, m)));
        }
        return out;
    }

    private static final RedstoneControl C = RedstoneControl.STANDARD;

    // ------------------------------------------------------------------ Rift Charger

    private static final BlockPos QUIET = new BlockPos(0, 1, 2), POWERED = new BlockPos(3, 1, 2), RS_BLOCK = new BlockPos(4, 1, 2);

    private static ChargerTile charger(GameTestHelper h, BlockPos pos, int code) {
        h.setBlock(pos, RiftCharge.BLOCK_LIST.get(0).get());
        ChargerTile t = h.getBlockEntity(pos, ChargerTile.class);
        t.opStorage.modifyEnergyStored(t.opStorage.getMaxOPStored());
        h.assertTrue(t.mode(0) == ChargeLogic.MODE_CHARGE, "slot 1 charges");
        t.items.setStackInSlot(0, emptySword());
        t.redstoneForTest(code);
        return t;
    }

    /** An empty Draconic sword with an energy module (a fresh capacitor has no storage until it is used). */
    private static ItemStack emptySword() {
        ItemStack sword = new ItemStack(DEContent.SWORD_DRACONIC.get());
        try (com.brandon3055.draconicevolution.api.capability.ModuleHost host = com.brandon3055.draconicevolution.api.capability.DECapabilities.getHost(sword)) {
            var e = com.brandon3055.draconicevolution.init.DEModules.DRACONIC_ENERGY.get().createEntity();
            e.setPos(0, 0);
            host.addModule(e, new com.brandon3055.draconicevolution.api.modules.lib.StackModuleContext(sword, null, net.minecraft.world.entity.EquipmentSlot.MAINHAND));
        }
        return sword;
    }

    static void charger(GameTestHelper h, RedstoneControl.Mode m) {
        int code = C.code(m);
        h.setBlock(RS_BLOCK, Blocks.REDSTONE_BLOCK);
        ChargerTile quiet = charger(h, QUIET, code), powered = charger(h, POWERED, code);
        h.runAfterDelay(30, () -> {
            for (ChargerTile t : new ChargerTile[]{quiet, powered}) {
                boolean sig = t == powered;
                boolean runs = C.runs(code, sig);
                long got = EnergyUtils.getEnergyStored(t.items.getStackInSlot(0));
                h.assertTrue(t.running() == runs, m.id + (sig ? " with" : " without") + " a signal: running " + t.running());
                h.assertTrue((got > 0) == runs, m.id + (sig ? " with" : " without") + " a signal: the capacitor got " + got + " (buffer " + t.opStorage.getOPStored()
                        + ", item max " + EnergyUtils.getMaxEnergyStored(t.items.getStackInSlot(0)) + ", " + t.items.getStackInSlot(0) + ")");
                h.assertTrue(t.redstone() == code, m.id + ": the mode stays");
            }
            // the mode is kept in the settings (break / place) and an old save without it reads Always on
            ChargerTile copy = charger(h, new BlockPos(2, 1, 4), 0);
            copy.loadSettingsForTest(quiet.settingsForTest());
            h.assertTrue(copy.redstone() == code, m.id + ": the settings carry the mode");
            copy.loadSettingsForTest(new net.minecraft.nbt.CompoundTag());
            h.assertTrue(copy.redstone() == 0, "settings saved before #487 read as Always on");
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ Weave I/O

    private static final int BLUE = DyeColor.BLUE.getId();

    private static int count(GameTestHelper h, BlockPos chest) {
        Container c = h.getBlockEntity(chest, ChestBlockEntity.class);
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(Items.COBBLESTONE)) n += c.getItem(i).getCount();
        return n;
    }

    /** An I/O at {@code z} with an In chest west of it and an Out chest east of it (one crystal: no link needed). */
    private static WeaveTile weave(GameTestHelper h, int z, int code) {
        BlockPos io = new BlockPos(4, 1, z), in = new BlockPos(3, 1, z), out = new BlockPos(5, 1, z);
        h.setBlock(in, Blocks.CHEST);
        h.setBlock(out, Blocks.CHEST);
        h.getBlockEntity(in, ChestBlockEntity.class).setItem(0, new ItemStack(Items.COBBLESTONE, 8));
        h.setBlock(io, Weave.IOS.get(0).get());
        WeaveTile t = h.getBlockEntity(io, WeaveTile.class);
        t.test().moverForTest(false, h.absolutePos(in), Direction.EAST, BLUE, WeaveCard.Flow.DEFAULT);
        t.test().moverForTest(false, h.absolutePos(out), Direction.WEST, BLUE, WeaveCard.Flow.DEFAULT.withMode(WeaveLogic.OUT));
        t.test().redstoneForTest(code);
        return t;
    }

    static void weave(GameTestHelper h, RedstoneControl.Mode m) {
        int code = C.code(m);
        h.setBlock(new BlockPos(4, 2, 6), Blocks.REDSTONE_BLOCK); // on top of the powered I/O only
        WeaveTile quiet = weave(h, 2, code), powered = weave(h, 6, code);
        h.runAfterDelay(60, () -> {
            for (WeaveTile t : new WeaveTile[]{quiet, powered}) {
                boolean sig = t == powered;
                int z = sig ? 6 : 2;
                boolean runs = C.runs(code, sig);
                int moved = count(h, new BlockPos(5, 1, z));
                String what = m.id + (sig ? " with" : " without") + " a signal";
                h.assertTrue(t.running() == runs, what + ": running " + t.running());
                h.assertTrue((moved > 0) == runs, what + ": moved " + moved);
                if (!runs) h.assertTrue(t.statusLine().key().equals(C.stopKey(code)), what + ": status " + t.statusLine().key());
            }
            h.succeed();
        });
    }
}
