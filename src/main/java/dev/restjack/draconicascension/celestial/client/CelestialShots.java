package dev.restjack.draconicascension.celestial.client;

import dev.restjack.draconicascension.ui.SidePanel;
import codechicken.lib.data.MCDataOutput;
import dev.restjack.draconicascension.celestial.CelestialMenu;
import dev.restjack.draconicascension.celestial.CelestialTile;
import dev.restjack.draconicascension.celestial.Celestials;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.restjack.draconicascension.celestial.CelestialLogic.*;

/**
 * Dev screen export (see {@link ScreenExport}): the Celestial Manipulator screen, one shot per tier, on sample settings:
 * Wyvern on a redstone pulse; Draconic holding clear weather; Chaotic holding clear weather at double time speed.
 * No world: the clock reads 0 and the weather is set by hand.
 */
public final class CelestialShots {
    private CelestialShots() {}

    private static final BlockPos POS = new BlockPos(116, 64, -336);
    private static final double[] FULL = {0, 0.64, 0.83, 0.47};

    public static List<Shot> shots() {
        List<Shot> list = new ArrayList<>();
        for (int t = WYVERN; t <= CHAOTIC; t++) {
            int tier = t;
            list.add(new Shot("celestial_manipulator_" + TIER_NAMES[t], () -> screen(tier), s -> {}));
        }
        // #213: the flat Settings (switch rows) and Info windows
        list.add(new Shot("celestial_manipulator_settings", SidePanel.exportOpen("settings", () -> screen(CHAOTIC)), s -> {}));
        list.add(new Shot("celestial_manipulator_info", SidePanel.exportOpen("info", () -> screen(CHAOTIC)), s -> {}));
        return list;
    }

    private static Screen screen(int t) {
        var block = Celestials.BLOCK_LIST.get(t - WYVERN).get();
        CelestialTile tile = new CelestialTile(POS, block.defaultBlockState()) {
            @Override
            public void sendPacketToServer(Consumer<MCDataOutput> writer, int id) {}
        };
        tile.opStorage.modifyEnergyStored(Math.round(tile.opStorage.getMaxOPStored() * FULL[t]));
        tile.owner.set(UUID.nameUUIDFromBytes("Player".getBytes()));
        tile.ownerName.set("Player");
        tile.days.set((byte) Math.min(3, tile.tuning().maxDays()[t]));
        tile.raining.set(t == WYVERN);
        tile.notice.set(true);
        if (t == WYVERN) {
            tile.rsMode.set((byte) RS_PULSE);
            tile.rsAction.set((byte) SUNRISE);
        }
        if (hasLock(t)) {
            tile.lock.set((byte) LOCK_CLEAR);
            tile.lockState.set((byte) CelestialTile.ST_ON);
        }
        if (hasSpeed(t)) {
            tile.speed.set((byte) (NORMAL_RATE + 1));
            tile.speedState.set((byte) CelestialTile.ST_ON);
            tile.worldRate.set((byte) (NORMAL_RATE + 1));
            tile.ownerOnly.set(true);
        }
        tile.active.set(t != WYVERN);
        Inventory inv = ScreenExport.noPlayerInventory();
        return new CelestialScreen.Screen(new CelestialMenu(0, inv, tile), inv, block.getName());
    }
}
