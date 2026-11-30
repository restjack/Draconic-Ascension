package dev.restjack.draconicascension.grinder;

import codechicken.lib.inventory.container.modular.ModularSlot;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.inventory.DETileMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/** Zones: 0 player, 1 weapon slot, 2 charge slot (a capacitor that powers the grinder). */
public class GrinderMenu extends DETileMenu<MobGrinderTile> {
    public final SlotGroup main = createSlotGroup(0, 1, 2);
    public final SlotGroup hotBar = createSlotGroup(0, 1, 2);
    public final SlotGroup weapon = createSlotGroup(1, 0);
    public final SlotGroup charge = createSlotGroup(2, 0);

    public GrinderMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public GrinderMenu(int windowId, Inventory playerInv, MobGrinderTile tile) {
        super(MobGrinders.MENU.get(), windowId, playerInv, tile);
        main.addPlayerMain(playerInv);
        hotBar.addPlayerBar(playerInv);
        weapon.addSlot(new ModularSlot(tile.items, MobGrinderTile.WEAPON_SLOT));
        charge.addSlot(new ModularSlot(tile.items, MobGrinderTile.CHARGE_SLOT).setValidator(EnergyUtils::canExtractEnergy));
    }
}
