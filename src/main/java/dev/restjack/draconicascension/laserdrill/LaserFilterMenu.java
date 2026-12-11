package dev.restjack.draconicascension.laserdrill;

import com.brandon3055.brandonscore.client.gui.modular.lib.container.ModularGuiContainerMenu;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The Laser Drill's filter screen menu (#375 part 4): the player inventory only. The filter boxes are ghost boxes (an
 * item put on one is never used up), drawn by the screen and changed through {@link #PKT_EDIT}, which the server applies
 * to the drill in the hand that opened it ({@link LaserFilters#edit}); the drill item syncs back, so the screen always
 * shows what the server kept. The drill itself can't be moved while the screen is open.
 */
public class LaserFilterMenu extends ModularGuiContainerMenu {
    /** Up: one filter edit (edit, box, value, item id). */
    public static final int PKT_EDIT = 1;

    public final SlotGroup main = createSlotGroup(0, 1);
    public final SlotGroup hotBar = createSlotGroup(1, 0);
    /** 0 main hand, 1 off hand. */
    public final int hand;
    private final Inventory inv;

    public LaserFilterMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, buf.readByte());
    }

    public LaserFilterMenu(int id, Inventory inv, int hand) {
        super(LaserDrills.FILTER_MENU.get(), id, inv);
        this.hand = hand == 1 ? 1 : 0;
        this.inv = inv;
        main.addPlayerMain(inv);
        hotBar.addPlayerBar(inv);
    }

    public InteractionHand interactionHand() {
        return hand == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    }

    /** The drill this screen edits (empty when it left the hand). */
    public ItemStack drill() {
        ItemStack s = inv.player.getItemInHand(interactionHand());
        return s.getItem() instanceof LaserDrillItem ? s : ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.getItemInHand(interactionHand()).getItem() instanceof LaserDrillItem;
    }

    /** The drill can't be picked up, swapped or moved while its filter is open. */
    @Override
    public void clicked(int slotId, int button, ContainerInput type, Player player) {
        if (slotId >= 0 && slotId < slots.size() && locked(slots.get(slotId))) return;
        if (type == ContainerInput.SWAP && (hand == 0 && button == inv.getSelectedSlot() || hand == 1 && button == Inventory.SLOT_OFFHAND)) return;
        super.clicked(slotId, button, type, player);
    }

    private boolean locked(Slot s) {
        return s.container == inv && (hand == 0 && s.getContainerSlot() == inv.getSelectedSlot() || hand == 1 && s.getContainerSlot() == Inventory.SLOT_OFFHAND);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index >= 0 && index < slots.size() && locked(slots.get(index))) return ItemStack.EMPTY;
        return super.quickMoveStack(player, index);
    }

    /** Client: sends one edit. */
    public void edit(int edit, int slot, int value, String id) {
        sendPacketToServer(PKT_EDIT, b -> b.writeByte(edit).writeByte(slot).writeByte(value).writeUtf(id == null ? "" : id, LaserFilter.MAX_ID));
    }

    @Override
    public void handlePacketFromClient(RegistryFriendlyByteBuf packet, IPayloadContext ctx, int packetId) {
        if (packetId != PKT_EDIT) {
            super.handlePacketFromClient(packet, ctx, packetId);
            return;
        }
        if (!(ctx.player() instanceof ServerPlayer p)) return;
        int edit = packet.readByte(), slot = packet.readByte(), value = packet.readByte();
        String id = packet.readUtf(LaserFilter.MAX_ID);
        MinecraftServer s = p.level().getServer();
        Runnable apply = () -> {
            if (p.containerMenu == this && stillValid(p)) LaserFilters.edit(drill(), edit, slot, value, id);
        };
        if (s.isSameThread()) apply.run();
        else s.execute(apply);
    }
}
