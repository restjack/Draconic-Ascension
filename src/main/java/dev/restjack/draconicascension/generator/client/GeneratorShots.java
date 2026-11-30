package dev.restjack.draconicascension.generator.client;

import codechicken.lib.data.MCDataOutput;
import com.brandon3055.draconicevolution.init.DEContent;
import dev.restjack.draconicascension.generator.CompactGeneratorTile;
import dev.restjack.draconicascension.generator.CompactGenerators;
import dev.restjack.draconicascension.generator.GeneratorLogic;
import dev.restjack.draconicascension.generator.GeneratorMenu;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static dev.restjack.draconicascension.generator.GeneratorLogic.*;

/**
 * Dev screen export (see {@link ScreenExport}): the Compact Generator screen, one shot per tier, running on sample
 * fuel (coal in the slots for Drake and Wyvern, lava in the tank for Draconic and Chaotic) with a different mode
 * picked on each. Default config numbers (no world, so no server config).
 */
public final class GeneratorShots {
    private GeneratorShots() {}

    private static final BlockPos POS = new BlockPos(120, 64, -336);
    /** Mode, how full the buffer is, and burn ticks left of the fuel burning now, per tier. */
    private static final int[] MODE = {NORMAL, PERFORMANCE, ECO, PERFORMANCE_PLUS};
    private static final double[] FULL = {0.42, 0.67, 0.18, 0.81};
    private static final long[] BURN_LEFT = {1_120, 960, 4_200, 7_600};

    public static List<Shot> shots() {
        List<Shot> list = new ArrayList<>();
        for (int t = DRAKE; t <= CHAOTIC; t++) {
            int tier = t;
            list.add(new Shot("compact_generator_" + TIER_NAMES[t], () -> screen(tier), s -> {}));
        }
        return list;
    }

    private static Screen screen(int t) {
        var block = CompactGenerators.BLOCK_LIST.get(t).get();
        CompactGeneratorTile tile = new CompactGeneratorTile(POS, block.defaultBlockState()) {
            @Override
            public void sendPacketToServer(Consumer<MCDataOutput> writer, int id) {}
        };
        Tuning u = tile.tuning();
        tile.mode.set((byte) MODE[t]);
        tile.active.set(true);
        tile.rate.set(modeOutput(u, t, MODE[t]));
        tile.opStorage.modifyEnergyStored(Math.round(tile.opStorage.getMaxOPStored() * FULL[t]));
        tile.fuelLeft.set(BURN_LEFT[t]);
        tile.fuelSize.set(1_600L);
        if (burnsFluid(t)) {
            tile.tankFluid.set("minecraft:lava");
            tile.tankAmount.set(Math.max(1, u.tankMb()[t]) * 3 / 5);
            tile.items.setStackInSlot(CompactGeneratorTile.BUCKET_OUT, new ItemStack(Items.BUCKET, 3));
        } else {
            tile.items.setStackInSlot(0, new ItemStack(Items.COAL, 48));
            tile.items.setStackInSlot(1, new ItemStack(Items.CHARCOAL, 16));
        }
        tile.items.setStackInSlot(CompactGeneratorTile.CHARGE_SLOT, new ItemStack(t >= DRACONIC ? DEContent.CAPACITOR_DRACONIC.get() : DEContent.CAPACITOR_WYVERN.get()));
        Inventory inv = ScreenExport.noPlayerInventory();
        return new GeneratorScreen.Screen(new GeneratorMenu(0, inv, tile), inv, block.getName());
    }
}
