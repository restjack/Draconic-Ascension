package dev.restjack.draconicascension.generator;

import codechicken.lib.inventory.container.modular.ModularSlot;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.inventory.DETileMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/**
 * Zones: 0 player, 1 fuel (4 item slots on Drake / Wyvern; bucket in + bucket out on Draconic / Chaotic), 2 charge slot.
 * Shift-click from the player puts fuel or a chargeable item straight into its slot.
 */
public class GeneratorMenu extends DETileMenu<CompactGeneratorTile> {
    public final SlotGroup main = createSlotGroup(0, 1, 2);
    public final SlotGroup hotBar = createSlotGroup(0, 1, 2);
    public final SlotGroup fuel = createSlotGroup(1, 0);
    public final SlotGroup charge = createSlotGroup(2, 0);

    public GeneratorMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public GeneratorMenu(int windowId, Inventory playerInv, CompactGeneratorTile tile) {
        super(CompactGenerators.MENU.get(), windowId, playerInv, tile);
        main.addPlayerMain(playerInv);
        hotBar.addPlayerBar(playerInv);
        if (GeneratorLogic.burnsFluid(tile.tier())) {
            fuel.addSlot(new ModularSlot(tile.items, CompactGeneratorTile.BUCKET_IN));
            fuel.addSlot(new ModularSlot(tile.items, CompactGeneratorTile.BUCKET_OUT).setValidator(s -> false));
        } else {
            fuel.addSlots(GeneratorLogic.FUEL_SLOTS, 0, i -> new ModularSlot(tile.items, i));
        }
        charge.addSlot(new ModularSlot(tile.items, CompactGeneratorTile.CHARGE_SLOT).setValidator(EnergyUtils::canReceiveEnergy));
    }
}
