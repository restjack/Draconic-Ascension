package dev.restjack.draconicascension.tank;

import codechicken.lib.inventory.container.modular.ModularSlot;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup;
import com.brandon3055.draconicevolution.inventory.DETileMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;

/** Zones: 0 player, 1 the bucket In slot (shift-click lands there), 2 the upgrade and card slots, 3 bucket Out. */
public class TankMenu extends DETileMenu<TankTile> {
    public final SlotGroup main = createSlotGroup(0, 1, 2);
    public final SlotGroup hotBar = createSlotGroup(0, 1, 2);
    public final SlotGroup bucketIn = createSlotGroup(1, 0);
    public final SlotGroup extra = createSlotGroup(2, 0);
    public final SlotGroup bucketOut = createSlotGroup(3, 0);

    public TankMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public TankMenu(int windowId, Inventory playerInv, TankTile tile) {
        super(Tanks.MENU.get(), windowId, playerInv, tile);
        main.addPlayerMain(playerInv);
        hotBar.addPlayerBar(playerInv);
        bucketIn.addSlots(1, TankTile.SLOT_IN, i -> new ModularSlot(tile.items, i));
        // #259: a slot the tier does not have is off (the screen draws it locked) unless it still holds an item
        extra.addSlots(5, TankTile.SLOT_UPGRADE, i -> new ModularSlot(tile.items, i).setEnabled(() -> tile.slotUsable(i)));
        bucketOut.addSlots(1, TankTile.SLOT_OUT, i -> new ModularSlot(tile.items, i));
        if (playerInv.player instanceof ServerPlayer sp) tile.opened(sp);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player instanceof ServerPlayer sp) tile.closed(sp);
    }
}
