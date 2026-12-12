package dev.restjack.draconicascension.repair;

import codechicken.lib.inventory.container.modular.ModularSlot;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup;
import com.brandon3055.draconicevolution.inventory.DETileMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/** Zones: 0 player, 1 the item slot (#421). Shift-click from the player puts a tool straight into the slot. */
public class RepairMenu extends DETileMenu<RepairStationTile> {
    public final SlotGroup main = createSlotGroup(0, 1);
    public final SlotGroup hotBar = createSlotGroup(0, 1);
    public final SlotGroup input = createSlotGroup(1, 0);

    public RepairMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public RepairMenu(int windowId, Inventory playerInv, RepairStationTile tile) {
        super(RepairStations.MENU.get(), windowId, playerInv, tile);
        main.addPlayerMain(playerInv);
        hotBar.addPlayerBar(playerInv);
        input.addSlots(1, 0, i -> new ModularSlot(tile.items, i));
    }

    /** The redstone switch (Brandon's Core client control) needs the owner's rights; refused = re-synced. */
    @Override
    public void handleTileDataPacket(codechicken.lib.packet.PacketCustom packet, net.minecraft.server.level.ServerPlayer player) {
        if (tile.mayEdit(player)) super.handleTileDataPacket(packet, player);
        else player.connection.send(tile.getUpdatePacket());
    }
}
