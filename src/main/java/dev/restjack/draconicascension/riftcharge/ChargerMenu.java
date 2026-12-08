package dev.restjack.draconicascension.riftcharge;

import codechicken.lib.inventory.container.modular.ModularSlot;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup;
import com.brandon3055.draconicevolution.inventory.DETileMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/**
 * Zones: 0 player, 1 the four item slots (#108, one group per slot like DE's TransfuserMenu). Shift-click moves between
 * the player and the slots.
 */
public class ChargerMenu extends DETileMenu<ChargerTile> {
    public final SlotGroup main = createSlotGroup(0, 1);
    public final SlotGroup hotBar = createSlotGroup(0, 1);
    public final SlotGroup[] slotGroups = new SlotGroup[ChargeLogic.SLOTS];

    public ChargerMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public ChargerMenu(int windowId, Inventory playerInv, ChargerTile tile) {
        super(RiftCharge.MENU.get(), windowId, playerInv, tile);
        main.addPlayerMain(playerInv);
        hotBar.addPlayerBar(playerInv);
        for (int i = 0; i < ChargeLogic.SLOTS; i++) {
            slotGroups[i] = createSlotGroup(1, 0);
            slotGroups[i].addSlot(new ModularSlot(tile.items, i));
        }
    }
}
