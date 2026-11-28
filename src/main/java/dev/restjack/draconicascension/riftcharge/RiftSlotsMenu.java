package dev.restjack.draconicascension.riftcharge;

import codechicken.lib.inventory.container.modular.ModularSlot;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup;
import com.brandon3055.draconicevolution.inventory.DETileMenu;
import dev.restjack.draconicascension.rift.RiftCrystalTile;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/**
 * The Rift Crystal's charge / discharge slots (#53), opened from its Extras page. Zones: 0 player, 1 charge, 2
 * discharge; shift-click from the player puts batteries in discharge and other chargeable items in charge.
 */
public class RiftSlotsMenu extends DETileMenu<RiftCrystalTile> {
    public final SlotGroup main = createSlotGroup(0, 2, 1);
    public final SlotGroup hotBar = createSlotGroup(0, 2, 1);
    public final SlotGroup charge = createSlotGroup(1, 0);
    public final SlotGroup discharge = createSlotGroup(2, 0);

    public RiftSlotsMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public RiftSlotsMenu(int windowId, Inventory playerInv, RiftCrystalTile tile) {
        super(RiftCharge.SLOTS_MENU.get(), windowId, playerInv, tile);
        main.addPlayerMain(playerInv);
        hotBar.addPlayerBar(playerInv);
        charge.addSlot(new ModularSlot(tile.slots(), RiftSlotContainer.CHARGE).setValidator(RiftSlotContainer::chargeable));
        discharge.addSlot(new ModularSlot(tile.slots(), RiftSlotContainer.DISCHARGE).setValidator(RiftSlotContainer::battery));
    }
}
