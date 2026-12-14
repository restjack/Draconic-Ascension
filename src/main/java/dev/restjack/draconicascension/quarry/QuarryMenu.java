package dev.restjack.draconicascension.quarry;

import com.brandon3055.draconicevolution.inventory.DETileMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/** Quarry Controller screen (#511). No slots; the menu exists so the screen's packets reach the tile. */
public class QuarryMenu extends DETileMenu<QuarryTile> {

    public QuarryMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public QuarryMenu(int windowId, Inventory playerInv, QuarryTile tile) {
        super(Quarries.MENU.get(), windowId, playerInv, tile);
    }
}
