package dev.restjack.draconicascension.generator.client;

import dev.restjack.draconicascension.ui.SidePanel;
import codechicken.lib.data.MCDataOutput;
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
 * fuel (coal in the slots on every tier, and lava in the tank for Draconic and Chaotic) with a different mode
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
        for (String w : new String[]{"settings", "info"})
            list.add(new Shot("compact_generator_" + w, SidePanel.exportOpen(w, () -> screen(CHAOTIC)), s -> {}));
        // #482: the Control panel open (With signal, no signal: waiting for redstone), and the red Control tab it closes to
        list.add(new Shot("compact_generator_control", dev.restjack.draconicascension.ui.ControlPanel.exportOpen(() -> waiting(screen(WYVERN))), s -> {}));
        list.add(new Shot("compact_generator_control_waiting", () -> waiting(screen(WYVERN)), s -> {}));
        return list;
    }

    /**
     * #482: the screen's generator set to With signal; the export has no world, so no signal: it waits for redstone.
     * #488: as a real waiting generator is: it makes nothing and is not lit (the fixture used to keep the running tier's
     * rate, so the stats card said it was making RF while the tab was red).
     */
    private static Screen waiting(Screen s) {
        if (s instanceof GeneratorScreen.Screen g) {
            CompactGeneratorTile tile = g.getMenu().tile;
            tile.setRSMode(com.brandon3055.brandonscore.lib.IRSSwitchable.RSMode.ACTIVE_HIGH);
            tile.rate.set(0L);
            tile.active.set(false);
        }
        return s;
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
        tile.items.setStackInSlot(0, new ItemStack(Items.COAL, 48));
        tile.items.setStackInSlot(1, new ItemStack(Items.CHARCOAL, 16));
        if (burnsFluid(t)) { // #117: the fluid tiers burn items too; an empty bucket waits in a fuel slot for pipes
            tile.tankFluid.set("minecraft:lava");
            tile.tankAmount.set(Math.max(1, u.tankMb()[t]) * 3 / 5);
            tile.items.setStackInSlot(2, new ItemStack(Items.BUCKET));
        }
        if (t == WYVERN) tile.faces.set((byte) 0b111100); // a few sides Off, for the Sides button's tooltip
        Inventory inv = ScreenExport.noPlayerInventory();
        return new GeneratorScreen.Screen(new GeneratorMenu(0, inv, tile), inv, block.getName());
    }
}
