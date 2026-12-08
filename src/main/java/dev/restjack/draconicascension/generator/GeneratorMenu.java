package dev.restjack.draconicascension.generator;

import codechicken.lib.inventory.container.modular.ModularSlot;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup;
import com.brandon3055.draconicevolution.inventory.DETileMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/**
 * Zones: 0 player, 1 fuel (4 item slots on every tier; on Draconic / Chaotic a fuel bucket there is poured into the
 * tank). Shift-click from the player puts fuel straight into the fuel slots. The charge slot is gone (#117).
 */
public class GeneratorMenu extends DETileMenu<CompactGeneratorTile> {
    public final SlotGroup main = createSlotGroup(0, 1);
    public final SlotGroup hotBar = createSlotGroup(0, 1);
    public final SlotGroup fuel = createSlotGroup(1, 0);

    public GeneratorMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public GeneratorMenu(int windowId, Inventory playerInv, CompactGeneratorTile tile) {
        super(CompactGenerators.MENU.get(), windowId, playerInv, tile);
        main.addPlayerMain(playerInv);
        hotBar.addPlayerBar(playerInv);
        fuel.addSlots(GeneratorLogic.FUEL_SLOTS, 0, i -> new ModularSlot(tile.items, i));
    }

    /** Audit L4: the redstone switch (Brandon's Core client control) needs the owner's rights; refused = re-synced. */
    @Override
    public void handleTileDataPacket(codechicken.lib.packet.PacketCustom packet, net.minecraft.server.level.ServerPlayer player) {
        if (tile.mayEdit(player)) super.handleTileDataPacket(packet, player);
        else player.connection.send(tile.getUpdatePacket());
    }
}
