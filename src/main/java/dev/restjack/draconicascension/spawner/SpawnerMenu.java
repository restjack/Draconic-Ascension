package dev.restjack.draconicascension.spawner;

import codechicken.lib.inventory.container.modular.ModularSlot;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup;
import com.brandon3055.draconicevolution.inventory.DETileMenu;
import dev.restjack.draconicascension.team.TeamAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;

/**
 * The Soul Spawner screen's menu (#227). The soul goes in by hand. #313: the upgrade card slots (zone 1, the tile's
 * {@link SoulSpawnerTile#upgrades}) and the player inventory (zone 0); shift-click moves a card between them. A card
 * goes only into a working slot, one of each kind ({@link SoulSpawnerTile#cardFits}); only the owner, their team or an
 * op may put cards in or take them out (the Mob Cap's rule).
 */
public class SpawnerMenu extends DETileMenu<SoulSpawnerTile> {
    public final SlotGroup main = createSlotGroup(0, 1);
    public final SlotGroup hotBar = createSlotGroup(0, 1);
    public final SlotGroup upgrades = createSlotGroup(1, 0);

    public SpawnerMenu(int windowId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(windowId, playerInv, getClientTile(playerInv, extraData));
    }

    public SpawnerMenu(int windowId, Inventory playerInv, SoulSpawnerTile tile) {
        super(SoulSpawners.MENU.get(), windowId, playerInv, tile);
        main.addPlayerMain(playerInv);
        hotBar.addPlayerBar(playerInv);
        Player player = playerInv.player;
        upgrades.addSlots(SpawnerUpgrades.MAX_SLOTS, 0, i -> new ModularSlot(tile.upgrades, i)
                .setValidator(stack -> mayChange(tile, player) && tile.cardFits(i, stack))
                .setCanRemove((p, stack) -> mayChange(tile, p)));
    }

    /** Owner rule (#14): the server asks without claiming or messaging; the client lets the server decide. */
    static boolean mayChange(SoulSpawnerTile tile, Player p) {
        return !(p instanceof ServerPlayer sp) || TeamAccess.mayEdit(tile.owner.get(), sp);
    }

    /** The redstone switch (Brandon's Core client control) needs the owner's rights; refused = re-synced (audit L4). */
    @Override
    public void handleTileDataPacket(codechicken.lib.packet.PacketCustom packet, net.minecraft.server.level.ServerPlayer player) {
        if (tile.mayEdit(player)) super.handleTileDataPacket(packet, player);
        else player.connection.send(tile.getUpdatePacket());
    }
}
