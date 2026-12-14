package dev.restjack.draconicascension.chrono;

import com.brandon3055.draconicevolution.inventory.DETileMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/** No slots (#512): the Chrono Crystal screen is switches and numbers. */
public class ChronoMenu extends DETileMenu<ChronoTile> {
    public ChronoMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public ChronoMenu(int windowId, Inventory playerInv, ChronoTile tile) {
        super(Chronos.MENU.get(), windowId, playerInv, tile);
    }

    /** The redstone switch (Brandon's Core client control) needs the owner's rights; refused = re-synced. */
    @Override
    public void handleTileDataPacket(codechicken.lib.packet.PacketCustom packet, net.minecraft.server.level.ServerPlayer player) {
        if (tile.mayEdit(player)) super.handleTileDataPacket(packet, player);
        else player.connection.send(tile.getUpdatePacket());
    }
}
