package dev.restjack.draconicascension.riftcharge;

import codechicken.lib.inventory.container.modular.ModularSlot;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup;
import com.brandon3055.draconicevolution.inventory.DETileMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/** Zones: 0 player, 1 card slots, 2 charge + discharge slots. Shift-click from the player tries cards, then the item slots. */
public class ChargerMenu extends DETileMenu<ChargerTile> {
    public final SlotGroup main = createSlotGroup(0, 1, 2);
    public final SlotGroup hotBar = createSlotGroup(0, 1, 2);
    public final SlotGroup cards = createSlotGroup(1, 0);
    public final SlotGroup charge = createSlotGroup(2, 0);
    public final SlotGroup discharge = createSlotGroup(2, 0);

    public ChargerMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public ChargerMenu(int windowId, Inventory playerInv, ChargerTile tile) {
        super(RiftCharge.MENU.get(), windowId, playerInv, tile);
        main.addPlayerMain(playerInv);
        hotBar.addPlayerBar(playerInv);
        for (int i = 0; i < tile.cards; i++) cards.addSlot(new ModularSlot(tile.items, i).setStackLimit(s -> 1));
        charge.addSlot(new ModularSlot(tile.items, tile.chargeSlot));
        discharge.addSlot(new ModularSlot(tile.items, tile.dischargeSlot));
    }
}
