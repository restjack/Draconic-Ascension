package dev.restjack.draconicascension.disenchanter;

import codechicken.lib.inventory.container.modular.ModularSlot;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup;
import com.brandon3055.draconicevolution.inventory.DETileMenu;
import dev.restjack.draconicascension.team.TeamAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;

/**
 * Zones (#499): 0 player, 1 the item to pull from, 2 plain books, 3 the item output, 4 the book outputs. Shift-click
 * from the player puts plain books into the book slot and an item into the item slot; the outputs go back to the
 * player. Players can't put anything into the outputs. #541: only the owner, their team or an op may put items in or
 * take them out (the Enchanter's rule).
 */
public class DisenchanterMenu extends DETileMenu<DisenchanterTile> {
    public final SlotGroup main = createSlotGroup(0, 2, 1);
    public final SlotGroup hotBar = createSlotGroup(0, 2, 1);
    public final SlotGroup input = createSlotGroup(1, 0);
    public final SlotGroup books = createSlotGroup(2, 0);
    public final SlotGroup output = createSlotGroup(3, 0);
    public final SlotGroup bookOut = createSlotGroup(4, 0);

    public DisenchanterMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public DisenchanterMenu(int windowId, Inventory playerInv, DisenchanterTile tile) {
        super(Disenchanters.MENU.get(), windowId, playerInv, tile);
        main.addPlayerMain(playerInv);
        hotBar.addPlayerBar(playerInv);
        Player player = playerInv.player;
        input.addSlots(1, DisenchanterTile.SLOT_IN, i -> new ModularSlot(tile.items, i)
                .setValidator(stack -> mayChange(tile, player)).setCanRemove((p, stack) -> mayChange(tile, p)));
        books.addSlots(1, DisenchanterTile.SLOT_BOOKS, i -> new ModularSlot(tile.items, i)
                .setValidator(stack -> mayChange(tile, player)).setCanRemove((p, stack) -> mayChange(tile, p)));
        output.addSlots(1, DisenchanterTile.SLOT_OUT, i -> new ModularSlot(tile.items, i).setValidator(stack -> false)
                .setCanRemove((p, stack) -> mayChange(tile, p)));
        bookOut.addSlots(DisenchanterTile.BOOK_OUTS, DisenchanterTile.SLOT_BOOK_OUT, i -> new ModularSlot(tile.items, i).setValidator(stack -> false)
                .setCanRemove((p, stack) -> mayChange(tile, p)));
    }

    /** #541: the owner rule; the server asks without claiming or messaging; the client lets the server decide. */
    static boolean mayChange(DisenchanterTile tile, Player p) {
        return !(p instanceof ServerPlayer sp) || TeamAccess.mayEdit(tile.owner.get(), sp);
    }

    /** The redstone switch (Brandon's Core client control) and the sides need the owner's rights; refused = re-synced. */
    @Override
    public void handleTileDataPacket(codechicken.lib.packet.PacketCustom packet, net.minecraft.server.level.ServerPlayer player) {
        if (tile.mayEdit(player)) super.handleTileDataPacket(packet, player);
        else player.connection.send(tile.getUpdatePacket());
    }
}
