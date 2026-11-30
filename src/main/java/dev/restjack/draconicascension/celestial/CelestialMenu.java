package dev.restjack.draconicascension.celestial;

import com.brandon3055.draconicevolution.inventory.DETileMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/** No slots: the screen is buttons only. */
public class CelestialMenu extends DETileMenu<CelestialTile> {
    public CelestialMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public CelestialMenu(int windowId, Inventory playerInv, CelestialTile tile) {
        super(Celestials.MENU.get(), windowId, playerInv, tile);
    }
}
