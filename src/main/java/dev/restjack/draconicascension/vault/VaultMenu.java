package dev.restjack.draconicascension.vault;

import com.brandon3055.brandonscore.client.gui.modular.lib.container.ModularGuiContainerMenu;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * The Rift Vault screen's menu (job 19): the channel's slots (straight onto its one {@link VaultStorage}, like the
 * ender chest: no copy of any item is held here) and the player's inventory.
 * <p>
 * Rule A: {@link #atBlock} is set by the server when the screen was opened at the vault itself. Every settings change
 * checks it on the server; a screen opened remotely (the Rift Tablet, part 2) only views and moves items.
 * <p>
 * Packets up ({@link #sendPacketToServer}): side mode, export, scope, name, colour, take over. Down: the screen's
 * state ({@link View}) when it changes, and a status message for the status line.
 */
public class VaultMenu extends ModularGuiContainerMenu {
    public static final int PKT_SIDE = 1, PKT_EXPORT = 2, PKT_SCOPE = 3, PKT_NAME = 4, PKT_COLOUR = 5, PKT_TAKE_OVER = 6;
    public static final int PKT_STATE = 10, PKT_MSG = 11;
    public static final int NAME_MAX = 32;

    public final SlotGroup main = createSlotGroup(0, 1);
    public final SlotGroup hotBar = createSlotGroup(0, 1);
    public final SlotGroup vault = createSlotGroup(1, 0);

    public final UUID channelId;
    public final int slotCount, multiplier, tier;
    /** Opened at the vault itself (rule A). The server's own value is the one that counts. */
    public final boolean atBlock;
    public final @Nullable BlockPos pos;

    // server
    private final @Nullable VaultStorage storage;
    private final @Nullable VaultTile tile;
    private final int generation;
    private View lastSent;
    private int viewAge;
    private long accessCheckedTick = -1;
    private boolean accessOk = true;

    // client
    private final @Nullable VaultModel<ItemResource> local;
    /** The screen's state, from the server. */
    public View view;
    /** Last status message from the server, and when it came. */
    public Component message;
    public long messageAt;
    /** First visible row (client scroll); slots outside the visible rows are inactive. */
    public int scroll;
    public int visibleRows = 6;
    /** Client: the settings tab hides the grid. */
    public boolean gridHidden;

    /** The screen's state: what the settings tab and the status line show. */
    public record View(int scope, int c1, int c2, int c3, String name, String keyOwner, int tier, int slots, int used, long items,
                       int[] sides, boolean export, boolean vaultOwner, String vaultOwnerName, boolean mayScope, boolean ownerLeft,
                       boolean mayTakeOver, boolean op) {
        void write(RegistryFriendlyByteBuf b) {
            b.writeByte(scope).writeByte(c1).writeByte(c2).writeByte(c3);
            b.writeUtf(name, 256).writeUtf(keyOwner, 256);
            b.writeByte(tier).writeVarInt(slots).writeVarInt(used).writeVarLong(items);
            for (int s : sides) b.writeByte(s);
            b.writeBoolean(export).writeBoolean(vaultOwner).writeUtf(vaultOwnerName, 256).writeBoolean(mayScope).writeBoolean(ownerLeft)
                    .writeBoolean(mayTakeOver).writeBoolean(op);
        }

        static View read(RegistryFriendlyByteBuf b) {
            int scope = b.readByte(), c1 = b.readByte(), c2 = b.readByte(), c3 = b.readByte();
            String name = b.readUtf(256), keyOwner = b.readUtf(256);
            int tier = b.readByte(), slots = b.readVarInt(), used = b.readVarInt();
            long items = b.readVarLong();
            int[] sides = new int[6];
            for (int i = 0; i < 6; i++) sides[i] = VaultLogic.mode(b.readByte());
            return new View(scope, c1 & 15, c2 & 15, c3 & 15, name, keyOwner, VaultLogic.tier(tier), slots, used, items, sides, b.readBoolean(),
                    b.readBoolean(), b.readUtf(256), b.readBoolean(), b.readBoolean(), b.readBoolean(), b.readBoolean());
        }

        public VaultKey.Scope scopeEnum() {
            return VaultKey.Scope.of(scope);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof View v && scope == v.scope && c1 == v.c1 && c2 == v.c2 && c3 == v.c3 && name.equals(v.name)
                    && keyOwner.equals(v.keyOwner) && tier == v.tier && slots == v.slots && used == v.used && items == v.items
                    && Arrays.equals(sides, v.sides) && export == v.export && vaultOwner == v.vaultOwner && vaultOwnerName.equals(v.vaultOwnerName)
                    && mayScope == v.mayScope && ownerLeft == v.ownerLeft && mayTakeOver == v.mayTakeOver && op == v.op;
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(sides) * 31 + name.hashCode() + (int) items;
        }
    }

    /** Server: opened at {@code tile} (atBlock) or, later, remotely. */
    public VaultMenu(int id, Inventory inv, VaultStorage storage, @Nullable VaultTile tile, boolean atBlock, int tier) {
        super(RiftVaults.MENU.get(), id, inv);
        this.storage = storage;
        this.tile = tile;
        this.channelId = storage.id;
        this.slotCount = storage.size();
        this.multiplier = storage.multiplier();
        this.tier = tier;
        this.atBlock = atBlock && tile != null;
        this.pos = tile == null ? null : tile.getBlockPos();
        this.generation = storage.generation();
        this.local = null;
        VaultSlot.Backing b = new ServerBacking(storage);
        build(inv, b);
    }

    /** Client: from the open packet ({@link #writeOpenData}). */
    public VaultMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        super(RiftVaults.MENU.get(), id, inv);
        this.storage = null;
        this.tile = null;
        this.generation = 0;
        this.channelId = buf.readUUID();
        this.slotCount = Math.min(buf.readVarInt(), 15 * 64);
        this.multiplier = Math.max(1, buf.readVarInt());
        this.tier = VaultLogic.tier(buf.readByte());
        this.atBlock = buf.readBoolean();
        this.pos = buf.readBoolean() ? buf.readBlockPos() : null;
        this.view = View.read(buf);
        this.local = new VaultModel<>(new VaultModel.Items<>() {
            @Override public int maxStack(ItemResource k) { return k.getMaxStackSize(); }
            @Override public long bytes(ItemResource k) { return 0; }
        }, slotCount, multiplier, Long.MAX_VALUE, Long.MAX_VALUE);
        build(inv, new ClientBacking(local));
    }

    /** What the client constructor reads. */
    public static void writeOpenData(RegistryFriendlyByteBuf buf, VaultStorage storage, @Nullable VaultTile tile, boolean atBlock, int tier, View view) {
        buf.writeUUID(storage.id);
        buf.writeVarInt(storage.size());
        buf.writeVarInt(storage.multiplier());
        buf.writeByte(tier);
        buf.writeBoolean(atBlock && tile != null);
        buf.writeBoolean(tile != null);
        if (tile != null) buf.writeBlockPos(tile.getBlockPos());
        view.write(buf);
    }

    private void build(Inventory inv, VaultSlot.Backing b) {
        main.addPlayerMain(inv);
        hotBar.addPlayerBar(inv);
        for (int i = 0; i < slotCount; i++) {
            int slot = i;
            vault.addSlot(new VaultSlot(b, i).setEnabled(() -> isVisible(slot)));
        }
    }

    /** Client: only the rows on screen take clicks. The server never hides a slot. */
    private boolean isVisible(int slot) {
        if (storage != null) return true;
        if (gridHidden) return false;
        int row = slot / VaultLogic.COLUMNS;
        return row >= scroll && row < scroll + visibleRows;
    }

    public List<Slot> vaultSlots() {
        return zonedSlots.getOrDefault(1, List.of());
    }

    public @Nullable VaultTile tile() {
        return tile;
    }

    // ------------------------------------------------------------------ server state

    private boolean usable(Player player) {
        if (storage == null) return true; // client
        if (storage.dead() || storage.generation() != generation) return false;
        if (tile != null && (tile.isRemoved() || !channelId.equals(tile.channelId()))) return false;
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        if (storage == null) return true;
        if (!usable(player)) return false;
        if (tile != null && player.distanceToSqr(tile.getBlockPos().getCenter()) > 64) return false;
        if (player instanceof ServerPlayer sp) {
            long now = sp.level().getGameTime();
            if (now - accessCheckedTick >= 20 || now < accessCheckedTick) {
                accessCheckedTick = now;
                VaultData.Channel ch = VaultNetwork.index(sp.level().getServer()).channel(channelId);
                accessOk = ch != null && VaultNetwork.mayUse(sp, ch.key);
            }
            return accessOk;
        }
        return true;
    }

    /** The state for the screen as this player sees it. */
    static View view(ServerPlayer p, VaultStorage storage, @Nullable VaultTile tile, int tier) {
        UUID channelId = storage.id;
        MinecraftServer s = p.level().getServer();
        VaultData.Channel ch = VaultNetwork.index(s).channel(channelId);
        VaultKey key = ch != null ? ch.key : tile != null ? tile.key() : VaultKey.ofPublic(0, 0, 0);
        boolean op = VaultNetwork.op(p);
        boolean isOwner = tile != null && p.getUUID().equals(tile.owner());
        boolean ownerLeft = tile != null && key.scope() == VaultKey.Scope.TEAM && !VaultNetwork.ownerMayUse(s, tile.owner(), key);
        boolean inTeam = key.scope() == VaultKey.Scope.TEAM && dev.restjack.draconicascension.rift.RiftTeams.inTeam(s, p.getUUID(), key.owner());
        boolean takeOver = tile != null && VaultLogic.mayTakeOver(key.scope(), inTeam, !ownerLeft, isOwner);
        int[] sides = tile != null ? tile.sides() : new int[6];
        return new View(key.scope().ordinal(), key.c1(), key.c2(), key.c3(), ch != null ? ch.name : "", ch != null ? ch.ownerName : "",
                ch != null ? ch.tier : tier, storage.size(), storage.usedSlots(), storage.totalItems(), sides, tile == null || tile.export(),
                isOwner, tile != null ? tile.ownerName() : "", isOwner || op, ownerLeft, takeOver, op);
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        // the screen's numbers: rebuilt every 5 ticks (team checks are not free), at once after this player's own change
        if (storage != null && inventory.player instanceof ServerPlayer sp && usable(sp) && (lastSent == null || ++viewAge >= 5)) {
            viewAge = 0;
            View v = view(sp, storage, tile, tier);
            if (!v.equals(lastSent)) {
                lastSent = v;
                sendPacketToClient(PKT_STATE, b -> v.write(b));
            }
        }
    }

    void say(Component c) {
        sendPacketToClient(PKT_MSG, b -> ComponentSerialization.TRUSTED_STREAM_CODEC.encode(b, c));
    }

    @Override
    public void handlePacketFromServer(RegistryFriendlyByteBuf packet, IPayloadContext ctx, int packetId) {
        if (packetId == PKT_STATE) view = View.read(packet);
        else if (packetId == PKT_MSG) {
            message = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(packet);
            messageAt = System.currentTimeMillis();
        } else super.handlePacketFromServer(packet, ctx, packetId);
    }

    /** A settings change from the screen. Rule A and every other check happen here, on the server. */
    @Override
    public void handlePacketFromClient(RegistryFriendlyByteBuf packet, IPayloadContext ctx, int packetId) {
        if (!(ctx.player() instanceof ServerPlayer p) || storage == null) return;
        int a = 0, b = 0;
        String name = "";
        switch (packetId) {
            case PKT_SIDE, PKT_COLOUR -> {
                a = packet.readByte();
                b = packet.readByte();
            }
            case PKT_EXPORT -> a = packet.readBoolean() ? 1 : 0;
            case PKT_SCOPE -> a = packet.readByte();
            case PKT_NAME -> name = packet.readUtf(NAME_MAX * 4);
            case PKT_TAKE_OVER -> {}
            default -> {
                super.handlePacketFromClient(packet, ctx, packetId);
                return;
            }
        }
        int fa = a, fb = b;
        String fname = name;
        MinecraftServer s = p.level().getServer();
        if (s.isSameThread()) change(p, packetId, fa, fb, fname);
        else s.execute(() -> change(p, packetId, fa, fb, fname));
    }

    private void change(ServerPlayer p, int packetId, int a, int b, String name) {
        if (p.containerMenu != this || !usable(p) || tile == null && atBlock) return;
        VaultLogic.Change kind = switch (packetId) {
            case PKT_SIDE -> VaultLogic.Change.SIDE;
            case PKT_EXPORT -> VaultLogic.Change.EXPORT;
            case PKT_SCOPE -> VaultLogic.Change.SCOPE;
            case PKT_NAME -> VaultLogic.Change.NAME;
            case PKT_COLOUR -> VaultLogic.Change.COLOURS;
            default -> VaultLogic.Change.TAKE_OVER;
        };
        // Rule A: the server's own flag, and the vault must still be there and in reach
        boolean here = atBlock && tile != null && !tile.isRemoved() && p.distanceToSqr(tile.getBlockPos().getCenter()) <= 64;
        VaultKey key = tile != null ? tile.key() : null;
        String why = VaultLogic.refusal(kind, here, key != null && VaultNetwork.mayUse(p, key), tile != null && p.getUUID().equals(tile.owner()), VaultNetwork.op(p));
        if (why != null) {
            say(Component.translatable("vault.draconicascension.msg." + why));
            return;
        }
        Component done = tile.change(p, kind, a, b, name);
        if (done != null) say(done);
        lastSent = null;
    }

    // ------------------------------------------------------------------ clicks

    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        if (!usable(player)) return;
        if (input == ContainerInput.SWAP && slotIndex >= 0 && slotIndex < slots.size() && slots.get(slotIndex) instanceof VaultSlot vs) {
            swap(vs, button, player);
            return;
        }
        super.clicked(slotIndex, button, input, player);
    }

    /**
     * Number-key swap with a vault slot. Vanilla's would put a whole 512 slot into the hotbar, so: take at most one
     * normal stack and put in what fits; two different items never swap.
     */
    private void swap(VaultSlot vs, int button, Player player) {
        if (!(button >= 0 && button < 9 || button == 40)) return;
        Inventory inv = player.getInventory();
        ItemStack src = inv.getItem(button);
        ItemStack tgt = vs.getItem();
        if (src.isEmpty()) {
            if (tgt.isEmpty() || !vs.mayPickup(player)) return;
            ItemStack took = vs.take(tgt.getMaxStackSize());
            if (!took.isEmpty()) inv.setItem(button, took);
        } else if (tgt.isEmpty()) {
            if (!vs.mayPlace(src)) return;
            int n = Math.min(src.getCount(), vs.capacity(src));
            if (n <= 0) return;
            ItemStack put = src.copyWithCount(n);
            if (vs.backing().set(vs.channelSlot, put)) {
                src.shrink(n);
                inv.setItem(button, src.isEmpty() ? ItemStack.EMPTY : src);
            }
        } else if (ItemStack.isSameItemSameComponents(src, tgt)) {
            int n = Math.min(src.getCount(), vs.capacity(src) - tgt.getCount());
            if (n <= 0) return;
            if (vs.backing().set(vs.channelSlot, tgt.copyWithCount(tgt.getCount() + n))) {
                src.shrink(n);
                inv.setItem(button, src.isEmpty() ? ItemStack.EMPTY : src);
            }
        }
        // two different items: no swap (the slot may hold far more than one stack)
    }

    /** Dragging spreads at most a normal stack a slot (vanilla's drag would trim a bigger slot down to one stack). */
    @Override
    public boolean canDragTo(Slot slot) {
        if (slot instanceof VaultSlot vs) {
            ItemStack s = vs.getItem();
            return s.isEmpty() || s.getCount() < s.getMaxStackSize();
        }
        return super.canDragTo(slot);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (slot instanceof VaultSlot vs) {
            ItemStack in = vs.getItem();
            if (in.isEmpty() || !vs.mayPickup(player)) return ItemStack.EMPTY;
            int take = Math.min(in.getCount(), in.getMaxStackSize());
            ItemStack moving = in.copyWithCount(take);
            // simulate on copies first, so the vault only gives what the player's inventory really takes
            int fits = take - simulateIntoPlayer(moving.copy());
            if (fits <= 0) return ItemStack.EMPTY;
            ItemStack took = vs.take(fits);
            if (took.isEmpty()) return ItemStack.EMPTY;
            moveItemStackTo(took, zonedSlots.getOrDefault(0, List.of()), true);
            if (!took.isEmpty()) {
                // should not happen (it was simulated); never lose it
                if (!player.getInventory().add(took)) player.drop(took, false);
            }
            return in.copyWithCount(fits);
        }
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        int n = insertAnywhere(stack);
        if (n > 0) {
            stack.shrink(n);
            slot.setChanged();
        }
        return ItemStack.EMPTY;
    }

    /** How many of {@code stack} would be left over after filling the player's inventory (nothing changes). */
    private int simulateIntoPlayer(ItemStack stack) {
        int left = stack.getCount();
        List<Slot> targets = zonedSlots.getOrDefault(0, List.of());
        for (Slot t : targets) {
            ItemStack have = t.getItem();
            if (!have.isEmpty() && ItemStack.isSameItemSameComponents(have, stack))
                left -= Math.max(0, Math.min(left, Math.min(stack.getMaxStackSize(), t.getMaxStackSize(stack)) - have.getCount()));
            if (left <= 0) return 0;
        }
        for (Slot t : targets) {
            if (t.getItem().isEmpty() && t.mayPlace(stack)) left -= Math.min(left, t.getMaxStackSize(stack));
            if (left <= 0) return 0;
        }
        return left;
    }

    /** Shift-click from the player into the channel: fills slots that hold the item, then empty ones. */
    private int insertAnywhere(ItemStack stack) {
        ItemResource r = ItemResource.of(stack);
        if (storage != null) {
            try (Transaction tx = Transaction.openRoot()) {
                int n = storage.insert(r, stack.getCount(), tx);
                tx.commit();
                return n;
            }
        }
        return local == null ? 0 : local.insert(r, stack.getCount(), false);
    }

    // ------------------------------------------------------------------ backings

    /** Server: the channel's storage. */
    private record ServerBacking(VaultStorage st) implements VaultSlot.Backing {
        @Override public ItemStack get(int i) { return st.stack(i); }
        @Override public boolean set(int i, ItemStack s) { return st.setDirect(i, s); }
        @Override public int capacity(int i, ItemStack s) { return (int) Math.min(Integer.MAX_VALUE, st.getCapacityAsLong(i, s.isEmpty() ? ItemResource.EMPTY : ItemResource.of(s))); }
        @Override public boolean mayPlace(int i, ItemStack s) { return !s.isEmpty() && st.isValid(i, ItemResource.of(s)); }
        @Override public boolean locked(int i) { return st.model().isLocked(i); }
    }

    /** Client: a local copy the server keeps in sync. */
    private record ClientBacking(VaultModel<ItemResource> m) implements VaultSlot.Backing {
        @Override public ItemStack get(int i) { ItemResource r = m.key(i); return r == null ? ItemStack.EMPTY : r.toStack(m.count(i)); }
        @Override public boolean set(int i, ItemStack s) { m.set(i, s.isEmpty() ? null : ItemResource.of(s), s.getCount()); return true; }
        @Override public int capacity(int i, ItemStack s) { return s.isEmpty() ? 64 * m.multiplier() : m.capacity(i, ItemResource.of(s)); }
        @Override public boolean mayPlace(int i, ItemStack s) { return !s.isEmpty() && m.mayPlace(i, ItemResource.of(s)); }
        @Override public boolean locked(int i) { return m.isLocked(i); }
    }
}
