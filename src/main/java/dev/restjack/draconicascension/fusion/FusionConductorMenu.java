package dev.restjack.draconicascension.fusion;

import codechicken.lib.inventory.container.modular.ModularSlot;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup;
import com.brandon3055.draconicevolution.inventory.DETileMenu;
import dev.restjack.draconicascension.DAContent;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/**
 * Zones: 0 player, 1 input, 2 output, 3 capacitor. Shift-click from the player tries the capacitor slot first. #647: the
 * capacitor comes out for the owner, their team or an operator only.
 */
public class FusionConductorMenu extends DETileMenu<TileFusionConductor> {

    public final SlotGroup main = createSlotGroup(0, 3, 1);
    public final SlotGroup hotBar = createSlotGroup(0, 3, 1);
    public final SlotGroup input = createSlotGroup(1, 0);
    public final SlotGroup output = createSlotGroup(2, 0);
    public final SlotGroup capacitor = createSlotGroup(3, 0);

    public FusionConductorMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public FusionConductorMenu(int windowId, Inventory playerInv, TileFusionConductor tile) {
        super(DAContent.MENU_FUSION_CONDUCTOR.get(), windowId, playerInv, tile);
        main.addPlayerMain(playerInv);
        hotBar.addPlayerBar(playerInv);
        for (int i = 0; i < TileFusionConductor.INPUT; i++) input.addSlot(new ModularSlot(tile.itemHandler, i));
        for (int i = TileFusionConductor.OUT_START; i < TileFusionConductor.OUT_END; i++) output.addSlot(new ModularSlot(tile.itemHandler, i).output());
        // #647: only the owner, their team or an operator take the capacitor out (or swap it); anyone may put one in
        capacitor.addSlot(new ModularSlot(tile.itemHandler, TileFusionConductor.CAP_SLOT).setCanRemove((p, stack) -> tile.mayTakeCapacitor(p)));
    }
}
