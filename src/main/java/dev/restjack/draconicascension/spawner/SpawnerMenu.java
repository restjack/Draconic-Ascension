package dev.restjack.draconicascension.spawner;

import com.brandon3055.draconicevolution.inventory.DETileMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/**
 * The Soul Spawner screen's menu (#227). No slots yet: the soul goes in by hand. #313 adds the upgrade slots here
 * (then the player inventory, owner rule 3).
 */
public class SpawnerMenu extends DETileMenu<SoulSpawnerTile> {
    public SpawnerMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public SpawnerMenu(int windowId, Inventory playerInv, SoulSpawnerTile tile) {
        super(SoulSpawners.MENU.get(), windowId, playerInv, tile);
    }

    /** The redstone switch (Brandon's Core client control) needs the owner's rights; refused = re-synced (audit L4). */
    @Override
    public void handleTileDataPacket(codechicken.lib.packet.PacketCustom packet, net.minecraft.server.level.ServerPlayer player) {
        if (tile.mayEdit(player)) super.handleTileDataPacket(packet, player);
        else player.connection.send(tile.getUpdatePacket());
    }
}
