package dev.restjack.draconicascension.solar.client;

import codechicken.lib.data.MCDataOutput;
import com.brandon3055.draconicevolution.init.DEContent;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.solar.SolarCrystalTile;
import dev.restjack.draconicascension.solar.SolarCrystals;
import dev.restjack.draconicascension.solar.SolarLogic;
import dev.restjack.draconicascension.solar.SolarMenu;
import dev.restjack.draconicascension.ui.SidePanel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Dev screen export (see {@link ScreenExport}): the Draconic Solar Crystal at noon with a Draconic capacitor, two of its
 * three links bound, one shot per page. No world: the clock falls back to noon and block names to "Relay".
 */
public final class SolarShots {
    private SolarShots() {}

    private static final BlockPos POS = new BlockPos(100, 65, 200);

    public static List<Shot> shots() {
        return List.of(
                new Shot("solar_crystal_power", () -> screen(0), s -> {}),
                new Shot("solar_crystal_links", () -> screen(1), s -> {}),
                new Shot("solar_crystal_sides", () -> screen(2), s -> {}),
                new Shot("solar_crystal_settings", SidePanel.exportOpen("settings", () -> screen(0)), s -> {}),
                new Shot("solar_crystal_info", SidePanel.exportOpen("info", () -> screen(0)), s -> {}));
    }

    private static Screen screen(int page) {
        List<BlockPos> links = List.of(POS.offset(12, 0, -3), POS.offset(-15, 2, 9));
        SolarCrystalTile tile = new SolarCrystalTile(POS, SolarCrystals.BLOCK_LIST.get(2).get().defaultBlockState()) {
            @Override
            public void sendPacketToServer(Consumer<MCDataOutput> writer, int id) {}

            @Override
            public List<BlockPos> getLinks() {
                return links; // the real list rebuilds through the level, and there is none here
            }
        };
        tile.ownerName.set("Player");
        tile.owner.set(UUID.nameUUIDFromBytes("Player".getBytes()));
        tile.items.setStackInSlot(SolarCrystalTile.CAP_SLOT, new ItemStack(DEContent.CAPACITOR_DRACONIC.get()));
        tile.storage().modifyEnergyStored(Math.round(tile.capacity() * 0.27));
        tile.output.set(4096L);
        tile.outputShown.set(4096L);
        tile.status.set((byte) SolarLogic.RUN);
        tile.weather.set((byte) SolarLogic.CLEAR);
        tile.dim.set((byte) SolarLogic.DIM_OVERWORLD);
        tile.sky.set(true);
        tile.toLinks.set(3_400L);
        tile.toFaces.set(696L);
        tile.faces.set((byte) 0b000101);
        Inventory inv = ScreenExport.noPlayerInventory();
        SolarScreen.startPage = page;
        Screen s = new SolarScreen.Screen(new SolarMenu(0, inv, tile), inv, SolarCrystals.BLOCK_LIST.get(2).get().getName());
        SolarScreen.startPage = 0;
        return s;
    }
}
