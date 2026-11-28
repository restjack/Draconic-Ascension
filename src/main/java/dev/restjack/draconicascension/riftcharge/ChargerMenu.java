package dev.restjack.draconicascension.riftcharge;

import codechicken.lib.inventory.container.modular.ModularSlot;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup;
import com.brandon3055.draconicevolution.inventory.DETileMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/** Zones: 0 player, 1 charge + discharge slots. Shift-click moves between the two. */
public class ChargerMenu extends DETileMenu<ChargerTile> {
    public final SlotGroup main = createSlotGroup(0, 1);
    public final SlotGroup hotBar = createSlotGroup(0, 1);
    public final SlotGroup charge = createSlotGroup(1, 0);
    public final SlotGroup discharge = createSlotGroup(1, 0);

    public ChargerMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public ChargerMenu(int windowId, Inventory playerInv, ChargerTile tile) {
        super(RiftCharge.MENU.get(), windowId, playerInv, tile);
        main.addPlayerMain(playerInv);
        hotBar.addPlayerBar(playerInv);
        charge.addSlot(new ModularSlot(tile.items, tile.chargeSlot));
        discharge.addSlot(new ModularSlot(tile.items, tile.dischargeSlot));
    }
}
