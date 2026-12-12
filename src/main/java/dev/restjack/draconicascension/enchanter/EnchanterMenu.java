package dev.restjack.draconicascension.enchanter;

import codechicken.lib.inventory.container.modular.ModularSlot;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.inventory.DETileMenu;
import dev.restjack.draconicascension.team.TeamAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

/**
 * The Draconic Enchanter's menu (#422). Zones: 0 the player inventory, 1 the item, 2 the book (enchanted books only),
 * 3 the Battery slot, 4 (#435) the output slot (take only). Only the owner, their team or an op may put items in or
 * take them out (the Soul Spawner's rule). #434: a running job locks the slots it uses ({@link EnchanterTile#slotFree}).
 */
public class EnchanterMenu extends DETileMenu<EnchanterTile> {
    public final SlotGroup main = createSlotGroup(0, 1, 2, 3);
    public final SlotGroup hotBar = createSlotGroup(0, 1, 2, 3);
    public final SlotGroup target = createSlotGroup(1, 0);
    public final SlotGroup book = createSlotGroup(2, 0);
    public final SlotGroup battery = createSlotGroup(3, 0);
    public final SlotGroup output = createSlotGroup(4, 0);

    public EnchanterMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public EnchanterMenu(int windowId, Inventory playerInv, EnchanterTile tile) {
        super(Enchanters.MENU.get(), windowId, playerInv, tile);
        main.addPlayerMain(playerInv);
        hotBar.addPlayerBar(playerInv);
        Player player = playerInv.player;
        target.addSlot(new ModularSlot(tile.items, EnchanterTile.TARGET_SLOT)
                .setValidator(stack -> mayChange(tile, player) && tile.slotFree(EnchanterTile.TARGET_SLOT))
                .setCanRemove((p, stack) -> mayChange(tile, p) && tile.slotFree(EnchanterTile.TARGET_SLOT)));
        book.addSlot(new ModularSlot(tile.items, EnchanterTile.BOOK_SLOT)
                .setValidator(stack -> stack.is(Items.ENCHANTED_BOOK) && mayChange(tile, player) && tile.slotFree(EnchanterTile.BOOK_SLOT))
                .setCanRemove((p, stack) -> mayChange(tile, p) && tile.slotFree(EnchanterTile.BOOK_SLOT)));
        battery.addSlot(new ModularSlot(tile.items, EnchanterTile.BATTERY_SLOT)
                .setValidator(stack -> EnergyUtils.canExtractEnergy(stack) && mayChange(tile, player)).setCanRemove((p, stack) -> mayChange(tile, p)));
        output.addSlot(new ModularSlot(tile.items, EnchanterTile.OUTPUT_SLOT).setValidator(stack -> false)
                .setCanRemove((p, stack) -> mayChange(tile, p)));
    }

    /** #435: the redstone switch (Brandon's Core client control) needs the owner's rights; refused = re-synced. */
    @Override
    public void handleTileDataPacket(codechicken.lib.packet.PacketCustom packet, ServerPlayer player) {
        if (tile.mayEdit(player)) super.handleTileDataPacket(packet, player);
        else player.connection.send(tile.getUpdatePacket());
    }

    /** Owner rule (#14): the server asks without claiming or messaging; the client lets the server decide. */
    static boolean mayChange(EnchanterTile tile, Player p) {
        return !(p instanceof ServerPlayer sp) || TeamAccess.mayEdit(tile.owner.get(), sp);
    }
}
