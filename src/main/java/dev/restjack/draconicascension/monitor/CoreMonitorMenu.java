package dev.restjack.draconicascension.monitor;

import com.brandon3055.draconicevolution.inventory.*; // was in this fork package before the split

import com.brandon3055.draconicevolution.init.DEContent;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/** eli.8: Core Monitor settings. No slots; the menu exists so BC routes the screen's packets to the tile. */
public class CoreMonitorMenu extends DETileMenu<TileCoreMonitor> {

    public CoreMonitorMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public CoreMonitorMenu(int windowId, Inventory playerInv, TileCoreMonitor tile) {
        super(dev.restjack.draconicascension.DAContent.MENU_CORE_MONITOR.get(), windowId, playerInv, tile);
    }
}
