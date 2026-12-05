package dev.restjack.draconicascension.vault;

import com.brandon3055.brandonscore.client.gui.modular.lib.container.ModularGuiContainerMenu;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.MinecraftServer;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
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
 * Packets up ({@link #sendPacketToServer}): side mode, export, scope, name, colour, take over; run 2b adds sort, fill
 * existing, slot memory, no-sort and the whitelist. Down: the screen's state ({@link View}) when it changes, a status
 * message for the status line, the slot settings (memory and no-sort) and the whitelist.
 * <p>
 * Run 2b also adds a crafting 3x3 that belongs to this open screen only, like a crafting table: it is never stored in
 * the channel, and what is left in it goes back to the player when the screen closes.
 */
public class VaultMenu extends ModularGuiContainerMenu {
    public static final int PKT_SIDE = 1, PKT_EXPORT = 2, PKT_SCOPE = 3, PKT_NAME = 4, PKT_COLOUR = 5, PKT_TAKE_OVER = 6;
    public static final int PKT_SORT = 7, PKT_FILL = 8, PKT_MEMORY = 9, PKT_NO_SORT = 12, PKT_WHITELIST = 13;
    public static final int PKT_STATE = 10, PKT_MSG = 11, PKT_SLOTS = 20, PKT_WL = 21;
    public static final int NAME_MAX = 32;

    public final SlotGroup main = createSlotGroup(0, 1);
    public final SlotGroup hotBar = createSlotGroup(0, 1);
    public final SlotGroup vault = createSlotGroup(1, 0);
    public final SlotGroup craft = createSlotGroup(2, 0);
    public final SlotGroup craftResult = createSlotGroup(3, 0);
    /** The crafting 3x3 and its result: this screen's own, never the channel's. */
    public final TransientCraftingContainer craftSlots = new TransientCraftingContainer(this, 3, 3);
    public final ResultContainer resultSlots = new ResultContainer();
    private VaultCraftSlot resultSlot;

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
    private int sentSlotSettings = -1;
    private boolean closed;
    /** This screen was counted as a viewer (lid, inlay pulse): on the first sync, so a menu that never opened is never counted. */
    private boolean counted;
    private @Nullable List<ItemResource> sentWhitelist;

    // client
    private final @Nullable VaultModel<ItemResource> local;
    /** The screen's state, from the server. */
    public View view;
    /** Last status message from the server, and when it came. */
    public Component message;
    public long messageAt;
    /** First visible row (client scroll); slots outside the visible rows are inactive. */
    public int scroll;
    /** Client: the screen's grid (set by the screen from the channel's size and the window, run 2c). */
    public int columns = VaultLogic.COLUMNS, visibleRows = Integer.MAX_VALUE;
    /** Client: the settings tab hides the grid. */
    public boolean gridHidden;
    /** Client: the crafting panel is shown (its slots take clicks only then). */
    public boolean craftShown;
    /** Client: the vault's insert whitelist, from the server. */
    public List<ItemResource> whitelist = List.of();

    /** The screen's state: what the settings tab and the status line show. */
    public record View(int scope, int c1, int c2, int c3, String name, String keyOwner, int tier, int slots, int used, long items,
                       int[] sides, boolean export, boolean vaultOwner, String vaultOwnerName, boolean mayScope, boolean ownerLeft,
                       boolean mayTakeOver, boolean op) {
        public void write(RegistryFriendlyByteBuf b) {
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
        // the look (lid, pulse, shimmer) counts this screen on its first sync, not here (run 2d, audit finding 13): a
        // menu built but never opened (openMenu failed) would hold the lid open and the inlays pulsing for good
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

    /**
     * A client menu with no server and no world, for the screen export ({@code VaultShots}): the same bytes the open
     * packet carries, read back through the client constructor. Touches no registry.
     */
    public static VaultMenu sample(Inventory inv, UUID channel, int slots, int multiplier, int tier, boolean atBlock, View view) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), net.minecraft.core.RegistryAccess.EMPTY);
        buf.writeUUID(channel);
        buf.writeVarInt(slots);
        buf.writeVarInt(multiplier);
        buf.writeByte(tier);
        buf.writeBoolean(atBlock);
        buf.writeBoolean(atBlock);
        if (atBlock) buf.writeBlockPos(BlockPos.ZERO);
        view.write(buf);
        try {
            return new VaultMenu(0, inv, buf);
        } finally {
            buf.release();
        }
    }

    /** Client (screen export): sets a slot's memory and no-sort mark on the local copy. */
    public void sampleSlotSettings(int slot, @Nullable ItemResource memory, boolean noSort) {
        if (local == null) return;
        local.setMemory(slot, memory);
        local.setNoSort(slot, noSort);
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
            vault.addSlot(new VaultSlot(b, i, this::giveBack).setEnabled(() -> isVisible(slot)));
        }
        for (int i = 0; i < 9; i++) craft.addSlot(new codechicken.lib.inventory.container.modular.ModularSlot(craftSlots, i).setEnabled(this::craftActive));
        resultSlot = new VaultCraftSlot(inv.player, craftSlots, resultSlots);
        resultSlot.setEnabled(this::craftActive);
        craftResult.addSlot(resultSlot);
    }

    /**
     * Items a vault slot refused (its channel's capacity, slot memory or data budget, run 2d) go back to the player:
     * into the inventory, or dropped at their feet. The client does nothing: the server's sync puts it right.
     */
    private void giveBack(ItemStack rest) {
        if (storage == null || rest.isEmpty()) return;
        Player p = inventory.player;
        if (p instanceof ServerPlayer sp && !sp.hasDisconnected()) p.getInventory().placeItemBackInInventory(rest);
        else p.drop(rest, false);
    }

    private boolean craftActive() {
        return storage != null || craftShown && !gridHidden;
    }

    /** Client: only the rows on screen take clicks. The server never hides a slot. */
    private boolean isVisible(int slot) {
        if (storage != null) return true;
        if (gridHidden) return false;
        int row = slot / Math.max(1, columns);
        return row >= scroll && row - scroll < visibleRows;
    }

    /** Client: the item a channel slot is kept for (slot memory), or null. Server: from the storage. */
    public @Nullable ItemResource memory(int slot) {
        if (storage != null) return storage.memory(slot);
        return local == null ? null : local.memory(slot);
    }

    public boolean noSort(int slot) {
        if (storage != null) return storage.noSort(slot);
        return local != null && local.noSort(slot);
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
        if (storage != null && inventory.player instanceof ServerPlayer && !counted && !closed && usable(inventory.player)) {
            // the first sync of an opened screen: the lid opens at this vault, the channel's other vaults pulse; a remote
            // open makes them shimmer
            counted = true;
            if (atBlock && tile != null) tile.viewerOpened();
            else VaultNetwork.remoteOpened(channelId);
            VaultNetwork.viewerChange(channelId, 1);
        }
        // an in-place change no setChanged() followed (setSelectedBundleItemIndex, another mod): written back before it
        // is synced, so what the player sees is what the channel holds
        if (storage != null && storage.mayClick())
            for (Slot s : vaultSlots()) if (s instanceof VaultSlot vs && vs.pending()) vs.setChanged();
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
        if (storage != null && inventory.player instanceof ServerPlayer sp && usable(sp)) {
            if (storage.slotSettings() != sentSlotSettings) {
                sentSlotSettings = storage.slotSettings();
                sendPacketToClient(PKT_SLOTS, this::writeSlotSettings);
            }
            List<ItemResource> wl = tile != null ? tile.whitelist() : List.of();
            if (!wl.equals(sentWhitelist)) {
                sentWhitelist = wl;
                sendPacketToClient(PKT_WL, b -> {
                    b.writeVarInt(wl.size());
                    for (ItemResource r : wl) ItemResource.STREAM_CODEC.encode(b, r);
                });
            }
        }
    }

    /** Memory: count, then (slot, item) pairs; no-sort: count, then slots. */
    private void writeSlotSettings(RegistryFriendlyByteBuf b) {
        List<Integer> mem = new ArrayList<>(), ns = new ArrayList<>();
        for (int i = 0; i < storage.size(); i++) {
            if (storage.memory(i) != null) mem.add(i);
            if (storage.noSort(i)) ns.add(i);
        }
        b.writeVarInt(mem.size());
        for (int i : mem) {
            b.writeVarInt(i);
            ItemResource.STREAM_CODEC.encode(b, storage.memory(i));
        }
        b.writeVarInt(ns.size());
        for (int i : ns) b.writeVarInt(i);
    }

    private void readSlotSettings(RegistryFriendlyByteBuf b) {
        if (local == null) return;
        for (int i = 0; i < local.size(); i++) {
            local.setMemory(i, null);
            local.setNoSort(i, false);
        }
        int n = b.readVarInt();
        for (int j = 0; j < n; j++) {
            int slot = b.readVarInt();
            ItemResource r = ItemResource.STREAM_CODEC.decode(b);
            // the local copy may lag a tick behind the items: force the memory in
            if (!local.setMemory(slot, r)) {
                ItemResource have = local.key(slot);
                int c = local.count(slot);
                local.set(slot, null, 0);
                local.setMemory(slot, r);
                if (have != null) local.set(slot, have, c);
            }
        }
        int m = b.readVarInt();
        for (int j = 0; j < m; j++) local.setNoSort(b.readVarInt(), true);
    }

    void say(Component c) {
        sendPacketToClient(PKT_MSG, b -> ComponentSerialization.TRUSTED_STREAM_CODEC.encode(b, c));
    }

    @Override
    public void handlePacketFromServer(RegistryFriendlyByteBuf packet, IPayloadContext ctx, int packetId) {
        if (packetId == PKT_STATE) view = View.read(packet);
        else if (packetId == PKT_SLOTS) readSlotSettings(packet);
        else if (packetId == PKT_WL) {
            int n = Math.min(packet.readVarInt(), VaultLogic.WHITELIST_MAX);
            List<ItemResource> l = new ArrayList<>();
            for (int i = 0; i < n; i++) l.add(ItemResource.STREAM_CODEC.decode(packet));
            whitelist = List.copyOf(l);
        }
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
            case PKT_TAKE_OVER, PKT_SORT, PKT_FILL -> {}
            case PKT_MEMORY, PKT_NO_SORT -> a = packet.readVarInt();
            case PKT_WHITELIST -> {
                a = packet.readByte();
                b = packet.readBoolean() ? 1 : 0;
            }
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
        if (packetId == PKT_SORT || packetId == PKT_FILL || packetId == PKT_MEMORY || packetId == PKT_NO_SORT) {
            // the channel's own slots: anyone who may use the channel (stillValid checks access), at the vault or not
            if (!stillValid(p)) return;
            say(switch (packetId) {
                case PKT_SORT -> sort();
                case PKT_FILL -> fillExisting(p);
                case PKT_MEMORY -> toggleMemory(a);
                default -> toggleNoSort(a);
            });
            return;
        }
        VaultLogic.Change kind = switch (packetId) {
            case PKT_SIDE -> VaultLogic.Change.SIDE;
            case PKT_EXPORT -> VaultLogic.Change.EXPORT;
            case PKT_SCOPE -> VaultLogic.Change.SCOPE;
            case PKT_NAME -> VaultLogic.Change.NAME;
            case PKT_COLOUR -> VaultLogic.Change.COLOURS;
            case PKT_WHITELIST -> VaultLogic.Change.WHITELIST;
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
        Component done = kind == VaultLogic.Change.WHITELIST ? whitelist(a, b != 0) : tile.change(p, kind, a, b, name);
        if (done != null) say(done);
        lastSent = null;
    }

    // ------------------------------------------------------------------ run 2b: sort, fill, memory, no-sort, whitelist (server)

    private static final String MSG = "vault.draconicascension.msg.";

    /** Sort order: by item id, then by the components' text, so the same kinds always land in the same order. */
    static final java.util.Comparator<ItemResource> ORDER = java.util.Comparator
            .comparing((ItemResource r) -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(r.getItem()).toString())
            .thenComparing(r -> r.getComponentsPatch().toString());

    private Component sort() {
        if (storage.isInTransaction()) return Component.translatable(MSG + "busy");
        return Component.translatable(MSG + (storage.sort(ORDER) ? "sorted" : "already_sorted"));
    }

    /** Moves items from the player's main inventory (not the hotbar) into slots that already hold them. */
    private Component fillExisting(ServerPlayer p) {
        Inventory inv = p.getInventory();
        long moved = 0;
        for (int i = Inventory.getSelectionSize(); i < Inventory.INVENTORY_SIZE; i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty()) continue;
            int n;
            try (Transaction tx = Transaction.openRoot()) {
                n = storage.insertExisting(ItemResource.of(s), s.getCount(), tx);
                tx.commit();
            }
            if (n > 0) {
                s.shrink(n);
                inv.setItem(i, s.isEmpty() ? ItemStack.EMPTY : s);
                moved += n;
            }
        }
        return moved > 0 ? Component.translatable(MSG + "filled", VaultLogic.num(moved)) : Component.translatable(MSG + "filled_none");
    }

    private @Nullable ItemResource slotItem(int slot) {
        ItemResource r = storage.getResource(slot);
        return r.isEmpty() ? null : r;
    }

    /** Slot memory on or off. On: keeps the slot for its item, or for the item on the cursor when it is empty. */
    private Component toggleMemory(int slot) {
        if (slot < 0 || slot >= storage.size()) return Component.translatable(MSG + "busy");
        if (storage.memory(slot) != null) {
            return storage.setMemory(slot, null) ? Component.translatable(MSG + "memory_off", slot + 1) : Component.translatable(MSG + "busy");
        }
        ItemResource r = slotItem(slot);
        if (r == null && !getCarried().isEmpty()) r = ItemResource.of(getCarried());
        if (r == null) return Component.translatable(MSG + "memory_nothing");
        String why = storage.memoryRefusal(slot, r);
        if (why != null && !why.equals("busy")) return Component.translatable(MSG + "memory_" + why);
        return storage.setMemory(slot, r) ? Component.translatable(MSG + "memory_on", slot + 1, r.toStack(1).getHoverName())
                : Component.translatable(MSG + "busy");
    }

    private Component toggleNoSort(int slot) {
        if (slot < 0 || slot >= storage.size()) return Component.translatable(MSG + "busy");
        boolean on = !storage.noSort(slot);
        storage.setNoSort(slot, on);
        return Component.translatable(MSG + (on ? "no_sort_on" : "no_sort_off"), slot + 1);
    }

    /** Whitelist entry {@code index}: the item on the cursor (set), or cleared. Rule A was checked by the caller. */
    private Component whitelist(int index, boolean set) {
        if (tile == null || index < 0 || index >= VaultLogic.WHITELIST_MAX) return Component.translatable(MSG + "busy");
        // by item (run 2d, audit finding 12): the whitelist ignores components, so only the item is kept
        ItemResource r = set && !getCarried().isEmpty() ? ItemResource.of(getCarried().getItem()) : null;
        if (set && r == null) return Component.translatable(MSG + "whitelist_hold");
        return tile.setWhitelist(index, r);
    }

    // ------------------------------------------------------------------ crafting 3x3

    @Override
    public void slotsChanged(Container container) {
        if (storage == null && inventory.player == null) return; // the screen export's sample menu: no world, nothing to sync
        if (container == craftSlots && storage != null && inventory.player instanceof ServerPlayer sp && sp.level() instanceof ServerLevel sl) {
            CraftingInput input = craftSlots.asCraftInput();
            ItemStack out = ItemStack.EMPTY;
            var recipe = sl.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, sl);
            if (recipe.isPresent() && resultSlots.setRecipeUsed(sp, recipe.get())) {
                ItemStack made = recipe.get().value().assemble(input);
                if (made.isItemEnabled(sl.enabledFeatures())) out = made;
            }
            resultSlots.setItem(0, out);
            int idx = slots.indexOf(resultSlot);
            setRemoteSlot(idx, out);
            sp.connection.send(new ClientboundContainerSetSlotPacket(containerId, incrementStateId(), idx, out));
        }
        super.slotsChanged(container);
    }

    /** The crafting grid goes back to the player (or drops) when the screen closes, like a crafting table's. */
    @Override
    public void removed(Player player) {
        super.removed(player);
        if (storage != null && player instanceof ServerPlayer) {
            clearContainer(player, craftSlots);
            if (!closed) {
                closed = true;
                if (counted) {
                    if (atBlock && tile != null) tile.viewerClosed();
                    VaultNetwork.viewerChange(channelId, -1);
                }
            }
        }
    }

    /** A double-click never gathers from the result slot (it would craft). */
    @Override
    public boolean canTakeItemForPickAll(ItemStack carried, Slot target) {
        return target != resultSlot && super.canTakeItemForPickAll(carried, target);
    }

    /** Shift-click on the result: craft as many as fit into the player's inventory, as a crafting table does. */
    private ItemStack quickCraft(Player player) {
        ItemStack stack = resultSlot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack clicked = stack.copy();
        stack.getItem().onCraftedBy(stack, player);
        if (!moveItemStackTo(stack, zonedSlots.getOrDefault(0, List.of()), true)) return ItemStack.EMPTY;
        resultSlot.onQuickCraft(stack, clicked);
        if (stack.isEmpty()) resultSlot.setByPlayer(ItemStack.EMPTY);
        else resultSlot.setChanged();
        if (stack.getCount() == clicked.getCount()) return ItemStack.EMPTY;
        resultSlot.onTake(player, stack);
        player.drop(stack, false);
        return clicked;
    }

    // ------------------------------------------------------------------ clicks

    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        if (!usable(player)) return;
        // a click could move items out before the channel refuses the write back (a pipe's transaction open on it):
        // refuse the whole click instead; the next sync puts the screen right
        if (storage != null && !storage.mayClick()) return;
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
        } else if (tgt.isEmpty() || ItemStack.isSameItemSameComponents(src, tgt)) {
            // through the channel's rules (capacity, slot memory, data budget): only what it takes leaves the hotbar
            if (!vs.mayPlace(src)) return;
            int n = vs.add(src, src.getCount());
            if (n > 0) {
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
        if (slot == resultSlot) return quickCraft(player);
        if (zonedSlots.getOrDefault(2, List.of()).contains(slot)) {
            // crafting grid -> player's inventory
            ItemStack stack = slot.getItem();
            if (stack.isEmpty()) return ItemStack.EMPTY;
            ItemStack before = stack.copy();
            if (!moveItemStackTo(stack, zonedSlots.getOrDefault(0, List.of()), false)) return ItemStack.EMPTY;
            if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
            else slot.setChanged();
            slotsChanged(craftSlots);
            return stack.getCount() == before.getCount() ? ItemStack.EMPTY : before;
        }
        if (slot instanceof VaultSlot vs) {
            if (!vs.hasItem() || !vs.mayPickup(player)) return ItemStack.EMPTY;
            // one normal stack, only what the player's inventory really takes (simulated on a copy first); EMPTY comes
            // back, so vanilla's QUICK_MOVE loop stops after one stack (run 2d, audit finding 5)
            return vs.quickMoveOut(s -> s.getCount() - simulateIntoPlayer(s.copy()), took -> {
                moveItemStackTo(took, zonedSlots.getOrDefault(0, List.of()), true);
                // should not happen (it was simulated); never lose it
                if (!took.isEmpty() && !player.getInventory().add(took)) player.drop(took, false);
            });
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
        @Override public @Nullable ItemResource key(int i) { return st.key(i); }
        @Override public int count(int i) { return st.count(i); }
        @Override public int put(int i, @Nullable ItemResource k, int c) { return st.putDirect(i, k, c); }
        @Override public int capacity(int i, ItemStack s) { return (int) Math.min(Integer.MAX_VALUE, st.getCapacityAsLong(i, s.isEmpty() ? ItemResource.EMPTY : ItemResource.of(s))); }
        @Override public boolean mayPlace(int i, ItemStack s) { return !s.isEmpty() && st.isValid(i, ItemResource.of(s)); }
        @Override public boolean locked(int i) { return st.model().isLocked(i); }
    }

    /** Client: a local copy the server keeps in sync. */
    private record ClientBacking(VaultModel<ItemResource> m) implements VaultSlot.Backing {
        @Override public @Nullable ItemResource key(int i) { return m.key(i); }
        @Override public int count(int i) { return m.count(i); }
        /** The client mirrors the server (its slot packets carry the real counts, even over a lowered capacity): no rules. */
        @Override public int put(int i, @Nullable ItemResource k, int c) {
            if (m.isLocked(i)) return -1;
            m.set(i, k, c);
            return k == null ? 0 : c;
        }
        @Override public int capacity(int i, ItemStack s) { return s.isEmpty() ? 64 * m.multiplier() : m.capacity(i, ItemResource.of(s)); }
        @Override public boolean mayPlace(int i, ItemStack s) { return !s.isEmpty() && m.mayPlace(i, ItemResource.of(s)); }
        @Override public boolean locked(int i) { return m.isLocked(i); }
    }
}
