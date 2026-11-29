package dev.restjack.draconicascension.solar;

import codechicken.lib.inventory.container.modular.ModularSlot;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup;
import com.brandon3055.draconicevolution.inventory.DETileMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/** Zones: 0 player, 1 capacitor. Shift-click from the player puts a capacitor straight into the slot. */
public class SolarMenu extends DETileMenu<SolarCrystalTile> {
    public final SlotGroup main = createSlotGroup(0, 1);
    public final SlotGroup hotBar = createSlotGroup(0, 1);
    public final SlotGroup capacitor = createSlotGroup(1, 0);

    public SolarMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public SolarMenu(int windowId, Inventory playerInv, SolarCrystalTile tile) {
        super(SolarCrystals.MENU.get(), windowId, playerInv, tile);
        main.addPlayerMain(playerInv);
        hotBar.addPlayerBar(playerInv);
        capacitor.addSlot(new ModularSlot(tile.items, SolarCrystalTile.CAP_SLOT));
    }
}
