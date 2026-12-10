package dev.restjack.draconicascension.nexus;

import com.brandon3055.draconicevolution.inventory.DETileMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/** No slots (#12): the Nexus screen is a switch and numbers. */
public class NexusMenu extends DETileMenu<NexusTile> {
    public NexusMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public NexusMenu(int windowId, Inventory playerInv, NexusTile tile) {
        super(Nexus.MENU.get(), windowId, playerInv, tile);
    }
}
