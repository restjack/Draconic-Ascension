package dev.restjack.draconicascension.tank.client;

import codechicken.lib.data.MCDataOutput;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.tank.TankMenu;
import dev.restjack.draconicascension.tank.TankTile;
import dev.restjack.draconicascension.tank.Tanks;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.SidesPopup;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Screen export shots (dev only, see {@link ScreenExport}) for the Rift Tank (#210): its three pages, a tank on no
 * channel, the Settings and Info windows and the Sides pop-up. Each is fed {@link TankShotData#view}, a Draconic tank built from the tier's
 * default numbers (#258).
 */
public final class TankShots {
    private TankShots() {}

    private static final BlockPos POS = new BlockPos(-148, 66, 302);

    public static List<Shot> shots() {
        return List.of(
                shot("fluids", 0, true),
                shot("channel", 1, true),
                shot("filter", 2, true),
                shot("not_linked", 0, false),
                shot("settings", 0, true),
                shot("info", 0, true),
                shot("sides", 0, true)); // #258: the Sides pop-up
    }

    private static Shot shot(String name, int page, boolean linked) {
        TankTile[] made = new TankTile[1];
        Supplier<Screen> make = () -> {
            TankTile tile = new TankTile(POS, Tanks.block(TankShotData.TIER).defaultBlockState()) {
                @Override
                public void sendPacketToServer(Consumer<MCDataOutput> writer, int id) {}
            };
            tile.view.set(TankShotData.view(TankShotData.TIER, linked).toString());
            made[0] = tile;
            Inventory inv = ScreenExport.noPlayerInventory();
            return new TankScreen.Screen(new TankMenu(0, inv, tile), inv, tile.getBlockState().getBlock().getName());
        };
        if (name.equals("settings") || name.equals("info")) make = SidePanel.exportOpen(name, make);
        if (name.equals("sides")) make = SidesPopup.exportOpen(make);
        return new Shot("rift_tank_" + name, make, s -> ((TankScreen.Screen) s).exportPage(page));
    }
}
