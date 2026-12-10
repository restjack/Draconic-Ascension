package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ui.NumberFormat;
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
 * checks it on the server; a screen opened remotely (the Vault Tablet, part 2) only views and moves items.
 * <p>
 * Packets up ({@link #sendPacketToServer}): side mode, scope, name, colour, take over; run 2b adds sort, fill existing,
 * slot memory and pins; run 2f adds the sort order, Deposit, Restock, Ctrl+Shift-click (every stack of one item), the
 * scroll wheel's one item, the filter, copy/paste/reset and Locate (the export switch is gone). The player's locked slots
 * (their own client setting) travel with every packet that could move them. Down: the screen's state ({@link View})
 * when it changes, a status message (a pop-up hint or the status line), the slot settings (memory and pins), the
 * filter, who else is viewing and the vaults on the channel.
 * <p>
 * Run 2b also adds a crafting 3x3 that belongs to this open screen only, like a crafting table: it is never stored in
 * the channel, and what is left in it goes back to the player when the screen closes.
 */
public class VaultMenu extends ModularGuiContainerMenu {
    public static final int PKT_SIDE = 1, PKT_SCOPE = 3, PKT_NAME = 4, PKT_COLOUR = 5, PKT_TAKE_OVER = 6;
    public static final int PKT_SORT = 7, PKT_FILL = 8, PKT_MEMORY = 9, PKT_PIN = 12, PKT_FILTER = 13, PKT_DEPOSIT = 14, PKT_RESTOCK = 15,
            PKT_MOVE_ALL = 16, PKT_WHEEL = 17, PKT_PASTE = 18, PKT_RESET = 19, PKT_LOCATE = 22, PKT_COLOURS = 27;
    public static final int PKT_STATE = 10, PKT_MSG = 11, PKT_SLOTS = 20, PKT_FILTER_STATE = 21, PKT_VIEWERS = 23, PKT_VAULTS = 24;
    /** Run 2g: a card change up ({@link #C_INSERT}...), and the cards' state down. */
    public static final int PKT_CARD = 25, PKT_CARDS = 26;
    /** #297: Shift + drag, a batch of menu slots to shift-click ({@link VaultDragMove}). */
    public static final int PKT_QUICK_MOVES = 28;
    /** Card changes (the first byte of {@link #PKT_CARD}). */
    public static final int C_INSERT = 0, C_TAKE = 1, C_VOID_MODE = 2, C_VOID_HELD = 3, C_VOID_ID = 4, C_VOID_REMOVE = 5, C_VOID_CHIP = 6,
            C_VOID_UNCHIP = 7, C_VOID_FLAG = 8, C_PP_EVERY = 9, C_PP_POWER = 10, C_PP_CHANNEL = 11, C_TRAY = 12;
    /** Filter changes (the first byte of {@link #PKT_FILTER}). */
    public static final int F_MODE = 0, F_HELD = 1, F_ID = 2, F_REMOVE = 3, F_CHIP = 4, F_UNCHIP = 5;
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
    /** Server, remote screens (part 2): the Vault Tablet still held or worn, the Vault Terminal near and powered. */
    @Nullable java.util.function.Predicate<Player> keepOpen;
    /** Server: the Vault Terminal that opened this screen (it pays for it while open), or null. */
    @Nullable Object via;
    public final @Nullable BlockPos pos;
    /** Client: the Vault Terminal that opened this screen, for its 8-block warning (#176); null at a vault or from a tablet. */
    public final @Nullable BlockPos terminalPos;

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
    private @Nullable VaultFilter sentFilter;
    private @Nullable List<VaultNetwork.Viewer> sentViewers;
    private @Nullable List<VaultNetwork.VaultEntry> sentVaults;
    private int vaultsAge, cardsAge;
    private @Nullable String cardsKey;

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
    /** Client: the vault's filter, from the server. */
    public VaultFilter filter = VaultFilter.EMPTY;
    /** Client: other players with the channel open (name and UUID, for the heads). */
    public List<VaultNetwork.Viewer> viewers = List.of();
    /** Client: the vaults on this channel (the settings page's list). */
    public List<VaultNetwork.VaultEntry> vaults = List.of();
    /** Client: the channel's cards and what their panels show (run 2g). */
    public Cards cards = Cards.EMPTY;

    /** A Rift channel the player may draw power from (the Push / Pull card's picker). */
    public record PowerChannel(UUID id, String name) {}

    /**
     * The cards' state for the screen (run 2g): the sockets (a locked flag for a card that could not be loaded), the
     * Void card's tray and day count, this vault's Push / Pull state and power, and the Rift channels to pick from.
     */
    public record Cards(int sockets, List<ItemStack> cards, boolean[] locked, List<ItemStack> tray, long destroyedToday, int pushState,
                        long energy, long energyMax, boolean hereIsThis, List<PowerChannel> power) {
        public static final Cards EMPTY = new Cards(0, List.of(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY),
                new boolean[VaultLogic.MAX_CARDS], List.of(), 0, 0, 0, 0, false, List.of());

        public ItemStack card(int i) {
            return i >= 0 && i < cards.size() ? cards.get(i) : ItemStack.EMPTY;
        }

        void write(RegistryFriendlyByteBuf b) {
            b.writeByte(sockets);
            for (int i = 0; i < VaultLogic.MAX_CARDS; i++) {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(b, card(i));
                b.writeBoolean(locked[i]);
            }
            b.writeVarInt(tray.size());
            for (ItemStack t : tray) ItemStack.OPTIONAL_STREAM_CODEC.encode(b, t);
            b.writeVarLong(destroyedToday).writeByte(pushState).writeVarLong(energy).writeVarLong(energyMax).writeBoolean(hereIsThis);
            b.writeVarInt(power.size());
            for (PowerChannel c : power) {
                b.writeUUID(c.id());
                b.writeUtf(c.name(), 128);
            }
        }

        static Cards read(RegistryFriendlyByteBuf b) {
            int sockets = b.readByte();
            List<ItemStack> cards = new ArrayList<>();
            boolean[] locked = new boolean[VaultLogic.MAX_CARDS];
            for (int i = 0; i < VaultLogic.MAX_CARDS; i++) {
                cards.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(b));
                locked[i] = b.readBoolean();
            }
            int n = Math.min(b.readVarInt(), VaultVoid.TRAY);
            List<ItemStack> tray = new ArrayList<>();
            for (int i = 0; i < n; i++) tray.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(b));
            long today = b.readVarLong();
            int push = b.readByte();
            long e = b.readVarLong(), em = b.readVarLong();
            boolean here = b.readBoolean();
            int m = Math.min(b.readVarInt(), 64);
            List<PowerChannel> power = new ArrayList<>();
            for (int i = 0; i < m; i++) power.add(new PowerChannel(b.readUUID(), b.readUtf(128)));
            return new Cards(sockets, List.copyOf(cards), locked, List.copyOf(tray), today, push, e, em, here, List.copyOf(power));
        }
    }

    /** The screen's state: what the settings tab and the status line show. */
    /**
     * @param sides  side modes by relative side ({@link VaultSides})
     * @param facing the latch's world side (3D value), for the compass names next to Front, Back...
     * @param doubled     the channel was once double, so it keeps twice the slots (stays on for good)
     * @param doubleBlock the opened block is one half of a double vault now (#186: the title's "double" reads this)
     * @param creative    #215: a Creative Vault (the opened block; opened remotely, a Creative Vault is on the channel),
     *                    so the screen names the tier "Creative"
     */
    public record View(int scope, int c1, int c2, int c3, String name, String keyOwner, int tier, int slots, int used, long items,
                       int[] sides, int facing, boolean vaultOwner, String vaultOwnerName, boolean mayScope, boolean ownerLeft,
                       boolean mayTakeOver, boolean op, int mult, int sockets, boolean doubled, boolean doubleBlock, boolean creative) {
        public void write(RegistryFriendlyByteBuf b) {
            b.writeByte(scope).writeByte(c1).writeByte(c2).writeByte(c3);
            b.writeUtf(name, 256).writeUtf(keyOwner, 256);
            b.writeByte(tier).writeVarInt(slots).writeVarInt(used).writeVarLong(items);
            for (int s : sides) b.writeByte(s);
            b.writeByte(facing);
            b.writeBoolean(vaultOwner).writeUtf(vaultOwnerName, 256).writeBoolean(mayScope).writeBoolean(ownerLeft)
                    .writeBoolean(mayTakeOver).writeBoolean(op);
            b.writeVarInt(mult).writeByte(sockets).writeBoolean(doubled).writeBoolean(doubleBlock).writeBoolean(creative);
        }

        static View read(RegistryFriendlyByteBuf b) {
            int scope = b.readByte(), c1 = b.readByte(), c2 = b.readByte(), c3 = b.readByte();
            String name = b.readUtf(256), keyOwner = b.readUtf(256);
            int tier = b.readByte(), slots = b.readVarInt(), used = b.readVarInt();
            long items = b.readVarLong();
            int[] sides = new int[VaultSides.COUNT];
            for (int i = 0; i < VaultSides.COUNT; i++) sides[i] = VaultLogic.mode(b.readByte());
            int facing = VaultSides.facing(b.readByte());
            boolean vaultOwner = b.readBoolean();
            String vaultOwnerName = b.readUtf(256);
            boolean mayScope = b.readBoolean(), ownerLeft = b.readBoolean(), takeOver = b.readBoolean(), op = b.readBoolean();
            int mult = Math.max(1, b.readVarInt()), sockets = b.readByte();
            return new View(scope, c1 & 15, c2 & 15, c3 & 15, name, keyOwner, VaultLogic.tier(tier), slots, used, items, sides, facing,
                    vaultOwner, vaultOwnerName, mayScope, ownerLeft, takeOver, op, mult, sockets, b.readBoolean(), b.readBoolean(), b.readBoolean());
        }

        public VaultKey.Scope scopeEnum() {
            return VaultKey.Scope.of(scope);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof View v && scope == v.scope && c1 == v.c1 && c2 == v.c2 && c3 == v.c3 && name.equals(v.name)
                    && keyOwner.equals(v.keyOwner) && tier == v.tier && slots == v.slots && used == v.used && items == v.items
                    && Arrays.equals(sides, v.sides) && facing == v.facing && vaultOwner == v.vaultOwner && vaultOwnerName.equals(v.vaultOwnerName)
                    && mayScope == v.mayScope && ownerLeft == v.ownerLeft && mayTakeOver == v.mayTakeOver && op == v.op && mult == v.mult
                    && sockets == v.sockets && doubled == v.doubled && doubleBlock == v.doubleBlock && creative == v.creative;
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
        this.terminalPos = null;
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
        this.terminalPos = buf.readBoolean() ? buf.readBlockPos() : null;
        this.view = View.read(buf);
        this.local = new VaultModel<>(new VaultModel.Items<>() {
            @Override public int maxStack(ItemResource k) { return k.getMaxStackSize(); }
            @Override public long bytes(ItemResource k) { return 0; }
        }, slotCount, view.mult(), Long.MAX_VALUE, Long.MAX_VALUE);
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
        buf.writeBoolean(false);
        view.write(buf);
        try {
            return new VaultMenu(0, inv, buf);
        } finally {
            buf.release();
        }
    }

    /** Client (screen export): sets a slot's memory and pin on the local copy. */
    public void sampleSlotSettings(int slot, @Nullable ItemResource memory, boolean pinned) {
        if (local == null) return;
        local.setMemory(slot, memory);
        local.setPinned(slot, pinned);
    }

    /** What the client constructor reads. {@code terminal}: the Vault Terminal that opens it, or null (#176). */
    public static void writeOpenData(RegistryFriendlyByteBuf buf, VaultStorage storage, @Nullable VaultTile tile, boolean atBlock, int tier, View view,
                                     @Nullable BlockPos terminal) {
        buf.writeUUID(storage.id);
        buf.writeVarInt(storage.size());
        buf.writeVarInt(storage.multiplier());
        buf.writeByte(tier);
        buf.writeBoolean(atBlock && tile != null);
        buf.writeBoolean(tile != null);
        if (tile != null) buf.writeBlockPos(tile.getBlockPos());
        buf.writeBoolean(terminal != null);
        if (terminal != null) buf.writeBlockPos(terminal);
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

    public boolean pinned(int slot) {
        if (storage != null) return storage.pinned(slot);
        return local != null && local.pinned(slot);
    }

    /** Client: the slot's item and count as the screen shows it (for the channel totals in item tooltips). */
    public @Nullable ItemResource slotKey(int slot) {
        if (storage != null) return storage.key(slot);
        return local == null ? null : local.key(slot);
    }

    public int slotCount(int slot) {
        if (storage != null) return storage.count(slot);
        return local == null ? 0 : local.count(slot);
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
        if (keepOpen != null && !keepOpen.test(player)) return false;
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
        int[] sides = tile != null ? tile.sides() : new int[VaultSides.COUNT];
        return new View(key.scope().ordinal(), key.c1(), key.c2(), key.c3(), ch != null ? ch.name : "", ch != null ? ch.ownerName : "",
                key.tier(), storage.size(), storage.usedSlots(), storage.totalItems(), sides,
                tile != null ? tile.facing() : VaultSides.NORTH, isOwner, tile != null ? tile.ownerName() : "", isOwner || op, ownerLeft, takeOver, op,
                storage.multiplier(), ch != null ? VaultNetwork.sockets(ch) : 0, ch != null && ch.doubled, tile != null && tile.isDoubleHalf(),
                tile != null ? tile.creative() : VaultNetwork.creativeOn(channelId));
    }

    @Override
    public void broadcastChanges() {
        if (storage != null && inventory.player instanceof ServerPlayer && !counted && !closed && usable(inventory.player)) {
            // the first sync of an opened screen: the lid opens at this vault, the channel's other vaults pulse; a remote
            // open makes them shimmer
            counted = true;
            if (atBlock && tile != null) tile.viewerOpened();
            else VaultNetwork.remoteOpened(channelId);
            VaultNetwork.viewerChange(channelId, inventory.player, true);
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
            VaultFilter f = tile != null ? tile.filter() : VaultFilter.EMPTY;
            if (!f.equals(sentFilter)) {
                sentFilter = f;
                sendPacketToClient(PKT_FILTER_STATE, b -> writeFilter(b, f));
            }
            List<VaultNetwork.Viewer> vs = VaultNetwork.viewerList(channelId, sp.getUUID());
            if (!vs.equals(sentViewers)) {
                sentViewers = vs;
                sendPacketToClient(PKT_VIEWERS, b -> {
                    b.writeVarInt(vs.size());
                    for (VaultNetwork.Viewer v : vs) {
                        b.writeUUID(v.id());
                        b.writeUtf(v.name(), 64);
                    }
                });
            }
            if (++cardsAge >= 10 || cardsKey == null) {
                cardsAge = 0;
                Cards c = cardsState(sp);
                String key = cardsKey(c);
                if (!key.equals(cardsKey)) {
                    cardsKey = key;
                    sendPacketToClient(PKT_CARDS, c::write);
                }
            }
            if (sentVaults == null || ++vaultsAge >= 40) {
                vaultsAge = 0;
                List<VaultNetwork.VaultEntry> list = VaultNetwork.vaultsOn(sp, channelId);
                if (!list.equals(sentVaults)) {
                    sentVaults = list;
                    sendPacketToClient(PKT_VAULTS, b -> {
                        b.writeVarInt(list.size());
                        for (VaultNetwork.VaultEntry e : list) e.write(b);
                    });
                }
            }
        }
    }

    /** The cards' state as this player sees it (server). */
    private Cards cardsState(ServerPlayer sp) {
        VaultData.Channel ch = VaultNetwork.index(sp.level().getServer()).channel(channelId);
        int sockets = ch == null ? 0 : VaultNetwork.sockets(ch);
        List<ItemStack> cs = new ArrayList<>();
        boolean[] locked = new boolean[VaultLogic.MAX_CARDS];
        for (int i = 0; i < VaultLogic.MAX_CARDS; i++) {
            cs.add(storage.card(i).copy());
            locked[i] = storage.cardLocked(i);
        }
        List<ItemStack> tray = new ArrayList<>();
        long keep = VaultConfig.tuning().traySeconds() * 1000L;
        for (VaultVoid.Entry<ItemResource> e : storage.tray.entries(System.currentTimeMillis(), keep))
            tray.add(e.item().toStack((int) Math.min(Integer.MAX_VALUE, e.count())));
        List<PowerChannel> power = new ArrayList<>();
        boolean hasPush = !storage.activeCard(VaultCards.Kind.PUSH_PULL, sockets).isEmpty();
        if (hasPush) {
            var api = dev.restjack.draconicascension.rift.api.RiftApi.channels();
            for (var v : api.visibleTo(sp)) if (api.canDraw(v.id(), sp.getUUID()) && power.size() < 64) power.add(new PowerChannel(v.id(), v.name()));
        }
        boolean here = false;
        ItemStack pp = storage.activeCard(VaultCards.Kind.PUSH_PULL, sockets);
        if (!pp.isEmpty() && tile != null) here = VaultPushPull.works(VaultCardItem.pushSetup(pp), tile.member());
        return new Cards(sockets, cs, locked, tray, storage.destroyedToday(), tile == null ? 0 : tile.pushState(),
                tile == null ? 0 : tile.energy.getOPStored(), tile == null ? 0 : tile.energy.getMaxOPStored(), here, power);
    }

    /** A cheap fingerprint of the cards' state, so it is sent only when it changed. */
    private String cardsKey(Cards c) {
        StringBuilder b = new StringBuilder();
        b.append(c.sockets()).append('|').append(storage.cardGeneration()).append('|').append(storage.trayGeneration()).append('|')
                .append(c.tray().size()).append('|').append(c.destroyedToday()).append('|').append(c.pushState()).append('|')
                .append(c.energy() / 1000).append('|').append(c.hereIsThis()).append('|').append(c.power());
        return b.toString();
    }

    /** Memory: count, then (slot, item) pairs; pins: count, then slots. */
    private void writeSlotSettings(RegistryFriendlyByteBuf b) {
        List<Integer> mem = new ArrayList<>(), ns = new ArrayList<>();
        for (int i = 0; i < storage.size(); i++) {
            if (storage.memory(i) != null) mem.add(i);
            if (storage.pinned(i)) ns.add(i);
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
            local.setPinned(i, false);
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
        for (int j = 0; j < m; j++) local.setPinned(b.readVarInt(), true);
    }

    void say(Component c) {
        sendPacketToClient(PKT_MSG, b -> ComponentSerialization.TRUSTED_STREAM_CODEC.encode(b, c));
    }

    @Override
    public void handlePacketFromServer(RegistryFriendlyByteBuf packet, IPayloadContext ctx, int packetId) {
        if (packetId == PKT_STATE) {
            view = View.read(packet);
            if (local != null) local.setLimits(view.mult(), Long.MAX_VALUE, Long.MAX_VALUE); // a stack card in or out (run 2g)
        } else if (packetId == PKT_CARDS) cards = Cards.read(packet);
        else if (packetId == PKT_SLOTS) readSlotSettings(packet);
        else if (packetId == PKT_FILTER_STATE) filter = readFilter(packet);
        else if (packetId == PKT_VIEWERS) {
            int n = Math.min(packet.readVarInt(), 64);
            List<VaultNetwork.Viewer> l = new ArrayList<>();
            for (int i = 0; i < n; i++) l.add(new VaultNetwork.Viewer(packet.readUUID(), packet.readUtf(64)));
            viewers = List.copyOf(l);
        } else if (packetId == PKT_VAULTS) {
            int n = Math.min(packet.readVarInt(), 4096);
            List<VaultNetwork.VaultEntry> l = new ArrayList<>();
            for (int i = 0; i < n; i++) l.add(VaultNetwork.VaultEntry.read(packet));
            vaults = List.copyOf(l);
        }
        else if (packetId == PKT_MSG) {
            message = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(packet);
            messageAt = System.currentTimeMillis();
        } else super.handlePacketFromServer(packet, ctx, packetId);
    }

    /** Filter as sent down to the screen (and up, for paste): mode, item ids, chips. */
    public static void writeFilter(RegistryFriendlyByteBuf b, VaultFilter f) {
        b.writeBoolean(f.block);
        b.writeVarInt(f.items.size());
        for (String id : f.items) b.writeUtf(id, 256);
        b.writeVarInt(f.chips.size());
        for (String c : f.chips) b.writeUtf(c, VaultFilter.CHIP_MAX);
    }

    public static VaultFilter readFilter(RegistryFriendlyByteBuf b) {
        boolean block = b.readBoolean();
        int n = Math.min(b.readVarInt(), VaultFilter.ITEMS);
        List<String> items = new ArrayList<>();
        for (int i = 0; i < n; i++) items.add(b.readUtf(256));
        int m = Math.min(b.readVarInt(), VaultFilter.CHIPS);
        List<String> chips = new ArrayList<>();
        for (int i = 0; i < m; i++) chips.add(b.readUtf(VaultFilter.CHIP_MAX));
        return new VaultFilter(block, items, chips);
    }

    /** One packet from the screen, read on the network thread. */
    private record Request(int id, int a, int b, long mask, String text, int[] sides, @Nullable VaultFilter filter) {}

    /** A change or a move from the screen. Rule A and every other check happen here, on the server. */
    @Override
    public void handlePacketFromClient(RegistryFriendlyByteBuf packet, IPayloadContext ctx, int packetId) {
        if (!(ctx.player() instanceof ServerPlayer p) || storage == null) return;
        int a = 0, b = 0;
        long mask = 0;
        String text = "";
        int[] sides = null;
        VaultFilter f = null;
        switch (packetId) {
            case PKT_SIDE, PKT_COLOUR -> {
                a = packet.readByte();
                b = packet.readByte();
            }
            case PKT_SCOPE, PKT_SORT -> a = packet.readByte();
            case PKT_NAME -> text = packet.readUtf(NAME_MAX * 4);
            case PKT_TAKE_OVER, PKT_RESTOCK, PKT_RESET -> {}
            case PKT_FILL, PKT_DEPOSIT -> mask = packet.readLong();
            case PKT_MEMORY, PKT_PIN -> a = packet.readVarInt();
            case PKT_MOVE_ALL -> {
                a = packet.readVarInt();
                mask = packet.readLong();
            }
            case PKT_WHEEL -> {
                a = packet.readVarInt();
                b = packet.readBoolean() ? 1 : 0;
            }
            case PKT_FILTER -> {
                a = packet.readByte();
                b = packet.readByte();
                if (a == F_ID || a == F_CHIP) text = packet.readUtf(256);
            }
            case PKT_PASTE -> {
                sides = new int[VaultSides.COUNT];
                for (int i = 0; i < VaultSides.COUNT; i++) sides[i] = packet.readByte();
                f = readFilter(packet);
            }
            case PKT_LOCATE -> text = packet.readUtf(512);
            case PKT_CARD -> {
                a = packet.readByte();
                b = packet.readByte();
                mask = packet.readByte() & 0xFF | (packet.readByte() & 0xFFL) << 8;
                text = packet.readUtf(256);
            }
            case PKT_COLOURS -> {
                sides = new int[3];
                for (int i = 0; i < 3; i++) sides[i] = packet.readByte();
            }
            case PKT_QUICK_MOVES -> { // the menu slots travel in `sides`
                sides = new int[Math.max(0, Math.min(packet.readVarInt(), VaultDragMove.MAX_BATCH))];
                for (int i = 0; i < sides.length; i++) sides[i] = packet.readVarInt();
            }
            default -> {
                super.handlePacketFromClient(packet, ctx, packetId);
                return;
            }
        }
        Request r = new Request(packetId, a, b, mask, text, sides, f);
        MinecraftServer s = p.level().getServer();
        if (s.isSameThread()) handle(p, r);
        else s.execute(() -> handle(p, r));
    }

    private void handle(ServerPlayer p, Request r) {
        if (p.containerMenu != this || !usable(p) || tile == null && atBlock) return;
        int id = r.id();
        if (id == PKT_QUICK_MOVES) {
            quickMoves(p, r.sides());
            return;
        }
        if (id == PKT_CARD) {
            if (!stillValid(p)) return;
            Component c = card(p, r);
            if (c != null) say(c);
            lastSent = null;
            return;
        }
        if (id == PKT_SORT || id == PKT_FILL || id == PKT_MEMORY || id == PKT_PIN || id == PKT_DEPOSIT || id == PKT_RESTOCK
                || id == PKT_MOVE_ALL || id == PKT_WHEEL || id == PKT_LOCATE) {
            // the channel's own slots: anyone who may use the channel (stillValid checks access), at the vault or not
            if (!stillValid(p)) return;
            if (id != PKT_WHEEL && id != PKT_LOCATE && !storage.mayClick()) {
                say(Component.translatable(MSG + "busy"));
                return;
            }
            Component c = switch (id) {
                case PKT_SORT -> sort(p, VaultSort.Order.of(r.a()));
                case PKT_FILL -> moved(VaultInventoryOps.fillExisting(player(p), store(), r.mask()), "filled", "filled_none");
                case PKT_DEPOSIT -> moved(VaultInventoryOps.deposit(player(p), store(), r.mask()), "deposited", "deposited_none");
                case PKT_RESTOCK -> moved(VaultInventoryOps.restock(player(p), store()), "restocked", "restocked_none");
                case PKT_MEMORY -> toggleMemory(r.a());
                case PKT_PIN -> togglePin(r.a());
                case PKT_MOVE_ALL -> moveAll(p, r.a(), r.mask());
                case PKT_WHEEL -> wheel(p, r.a(), r.b() != 0);
                default -> VaultNetwork.locate(p, channelId, r.text());
            };
            if (c != null) say(c);
            return;
        }
        VaultLogic.Change kind = switch (id) {
            case PKT_SIDE -> VaultLogic.Change.SIDE;
            case PKT_SCOPE -> VaultLogic.Change.SCOPE;
            case PKT_NAME -> VaultLogic.Change.NAME;
            case PKT_COLOUR, PKT_COLOURS -> VaultLogic.Change.COLOURS;
            case PKT_FILTER -> VaultLogic.Change.FILTER;
            case PKT_PASTE, PKT_RESET -> VaultLogic.Change.SETTINGS;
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
        Component done = switch (id) {
            case PKT_FILTER -> filter(r);
            case PKT_COLOURS -> tile.rekeyColours(p, r.sides());
            case PKT_PASTE -> {
                tile.paste(r.sides(), r.filter() == null ? VaultFilter.EMPTY : r.filter());
                yield Component.translatable(MSG + "pasted");
            }
            case PKT_RESET -> {
                tile.resetSettings();
                yield Component.translatable(MSG + "reset");
            }
            default -> tile.change(p, kind, r.a(), r.b(), r.text());
        };
        if (done != null) say(done);
        lastSent = null;
    }

    // ------------------------------------------------------------------ run 2b/2f: sort, moves, memory, pins, filter (server)

    private static final String MSG = "vault.draconicascension.msg.";

    /** Item id order, then the components' text (the GameTests' fixed order). */
    static final java.util.Comparator<ItemResource> ORDER = java.util.Comparator
            .comparing((ItemResource r) -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(r.getItem()).toString())
            .thenComparing(r -> r.getComponentsPatch().toString());

    /** The sort's view of an item: its (server, so English) name, its mod, and its id plus components for ties. */
    static final VaultSort.Info<ItemResource> SORT_INFO = new VaultSort.Info<>() {
        @Override public String name(ItemResource r) { return r.toStack(1).getHoverName().getString(); }
        @Override public String mod(ItemResource r) { return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(r.getItem()).getNamespace(); }
        @Override public String id(ItemResource r) {
            return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(r.getItem()) + "|" + r.getComponentsPatch();
        }
    };

    private Component sort(ServerPlayer p, VaultSort.Order order) {
        if (storage.isInTransaction()) return Component.translatable(MSG + "busy");
        var cmp = VaultSort.comparator(order, SORT_INFO, storage.model().totals());
        return Component.translatable(MSG + (storage.sort(cmp) ? "sorted" : "already_sorted"),
                Component.translatable("screen.draconicascension.rift_vault.sort." + order.id));
    }

    private static Component moved(long n, String done, String none) {
        return n > 0 ? Component.translatable(MSG + done, NumberFormat.full(n)) : Component.translatable(MSG + none);
    }

    /** The player's 36 inventory slots for {@link VaultInventoryOps}. */
    private static VaultInventoryOps.Player<ItemResource> player(ServerPlayer p) {
        Inventory inv = p.getInventory();
        return new VaultInventoryOps.Player<>() {
            @Override public @Nullable ItemResource key(int slot) {
                ItemStack s = inv.getItem(slot);
                return s.isEmpty() ? null : ItemResource.of(s);
            }
            @Override public int count(int slot) { return inv.getItem(slot).getCount(); }
            @Override public int maxStack(ItemResource k) { return k.getMaxStackSize(); }
            @Override public void set(int slot, @Nullable ItemResource k, int count) {
                inv.setItem(slot, k == null || count <= 0 ? ItemStack.EMPTY : k.toStack(count));
            }
        };
    }

    /** The channel for {@link VaultInventoryOps}: each call is its own committed transaction. */
    private VaultInventoryOps.Store<ItemResource> store() {
        return new VaultInventoryOps.Store<>() {
            @Override public int insert(ItemResource k, int amount, boolean existingOnly) {
                try (Transaction tx = Transaction.openRoot()) {
                    int n = existingOnly ? storage.insertExisting(k, amount, tx) : storage.insert(k, amount, tx);
                    tx.commit();
                    return n;
                }
            }
            @Override public int extract(ItemResource k, int amount) {
                try (Transaction tx = Transaction.openRoot()) {
                    int n = storage.extract(k, amount, tx);
                    tx.commit();
                    return n;
                }
            }
        };
    }

    /** The player inventory index (0-35) of a menu slot, or -1 (vault, crafting, armour, offhand). */
    private int playerIndex(int menuSlot) {
        return menuSlot < 0 || menuSlot >= slots.size() ? -1 : playerIndex(slots.get(menuSlot));
    }

    /**
     * The player inventory index (0-35) of a slot of the 3x9 or the hotbar, or -1. #297: by the slot groups, not by
     * {@code slot.container}: the groups' slots wrap the inventory (their container is an empty stand-in), so the old
     * {@code instanceof Inventory} check never matched.
     */
    public int playerIndex(Slot s) {
        if (!(main.slots().contains(s) || hotBar.slots().contains(s))) return -1;
        int i = s.getContainerSlot();
        return i >= 0 && i < VaultInventoryOps.SLOTS ? i : -1;
    }

    /**
     * #297, Shift + drag: each menu slot of the batch once, through the same shift-click a single click makes (the
     * checks vanilla makes first: not a spectator, the menu still valid; then {@link #clicked}: the channel not busy,
     * locks, slot memory, capacity). Vault slots and the player's 36 only: never the crafting grid or its result.
     */
    void quickMoves(ServerPlayer p, int[] menuSlots) {
        if (p.isSpectator() || !stillValid(p)) return;
        for (int i : VaultDragMove.distinct(menuSlots, slots.size())) {
            if (!(slots.get(i) instanceof VaultSlot) && playerIndex(i) < 0) continue;
            clicked(i, 0, ContainerInput.QUICK_MOVE, p);
        }
        broadcastChanges();
    }

    /** Ctrl+Shift-click: every stack of the clicked item moves across (vault to player or player to vault). */
    private Component moveAll(ServerPlayer p, int menuSlot, long mask) {
        if (menuSlot < 0 || menuSlot >= slots.size()) return Component.translatable(MSG + "busy");
        Slot s = slots.get(menuSlot);
        if (s instanceof VaultSlot vs) {
            ItemResource k = storage.key(vs.channelSlot);
            if (k == null) return Component.translatable(MSG + "move_all_nothing");
            long n = VaultInventoryOps.moveAllOut(player(p), store(), k);
            return n > 0 ? Component.translatable(MSG + "move_all_out", NumberFormat.full(n), k.toStack(1).getHoverName())
                    : Component.translatable(MSG + "move_all_no_room");
        }
        int pi = playerIndex(menuSlot);
        if (pi < 0) return Component.translatable(MSG + "move_all_nothing");
        ItemStack st = p.getInventory().getItem(pi);
        if (st.isEmpty()) return Component.translatable(MSG + "move_all_nothing");
        ItemResource k = ItemResource.of(st);
        long n = VaultInventoryOps.moveAllIn(player(p), store(), k, mask);
        return n > 0 ? Component.translatable(MSG + "move_all_in", NumberFormat.full(n), k.toStack(1).getHoverName())
                : Component.translatable(MSG + "move_all_full");
    }

    /**
     * The scroll wheel over a slot (run 2f): up sends one item across, down pulls one back. Over a vault slot: up = one
     * to the player, down = one of that item from the player into this slot. Over a player slot: up = one into the
     * vault, down = one more from the vault. Returns null (no message: a wheel gives many clicks a second) unless refused.
     */
    private @Nullable Component wheel(ServerPlayer p, int menuSlot, boolean up) {
        if (menuSlot < 0 || menuSlot >= slots.size() || !storage.mayClick()) return null;
        Slot s = slots.get(menuSlot);
        var pl = player(p);
        if (s instanceof VaultSlot vs) {
            int i = vs.channelSlot;
            ItemResource k = storage.key(i);
            if (up) {
                if (k == null || VaultInventoryOps.room(pl, k) <= 0) return null;
                int n;
                try (Transaction tx = Transaction.openRoot()) {
                    n = storage.extract(i, k, 1, tx);
                    tx.commit();
                }
                if (n > 0) VaultInventoryOps.give(pl, k, n);
                return null;
            }
            ItemResource want = k != null ? k : storage.memory(i);
            if (want == null) return null;
            for (int j = VaultInventoryOps.SLOTS - 1; j >= 0; j--) {
                if (!want.equals(pl.key(j))) continue;
                int n;
                try (Transaction tx = Transaction.openRoot()) {
                    n = storage.insert(i, want, 1, tx);
                    tx.commit();
                }
                if (n > 0) pl.set(j, pl.count(j) > 1 ? want : null, pl.count(j) - 1);
                return null;
            }
            return null;
        }
        int pi = playerIndex(menuSlot);
        if (pi < 0) return null;
        if (up) VaultInventoryOps.oneIn(pl, store(), pi);
        else VaultInventoryOps.oneOut(pl, store(), pi);
        return null;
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

    private Component togglePin(int slot) {
        if (slot < 0 || slot >= storage.size()) return Component.translatable(MSG + "busy");
        boolean on = !storage.pinned(slot);
        storage.setPinned(slot, on);
        return Component.translatable(MSG + (on ? "pin_on" : "pin_off"), slot + 1);
    }

    /** A filter change. Rule A was checked by the caller. Entries are markers: nothing held is used up. */
    private Component filter(Request r) {
        VaultFilter f = tile.filter();
        int idx = r.b();
        switch (r.a()) {
            case F_MODE -> {
                tile.setFilter(f.withBlock(idx != 0));
                return Component.translatable(MSG + (idx != 0 ? "filter_block" : "filter_allow"));
            }
            case F_HELD, F_ID -> {
                String id;
                if (r.a() == F_HELD) {
                    if (getCarried().isEmpty()) return Component.translatable(MSG + "filter_hold");
                    id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(getCarried().getItem()).toString();
                } else {
                    var parsed = net.minecraft.resources.Identifier.tryParse(r.text());
                    if (parsed == null || net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(parsed).isEmpty())
                        return Component.translatable(MSG + "busy");
                    id = parsed.toString();
                }
                Component name = itemName(id);
                if (f.items.contains(id)) return Component.translatable(MSG + "filter_have", name);
                if (idx >= f.items.size() && f.items.size() >= VaultFilter.ITEMS) return Component.translatable(MSG + "filter_full", VaultFilter.ITEMS);
                VaultFilter n = f.withItem(idx, id);
                tile.setFilter(n);
                return Component.translatable(MSG + "filter_added", name, n.items.size(), VaultFilter.ITEMS);
            }
            case F_REMOVE -> {
                if (idx < 0 || idx >= f.items.size()) return Component.translatable(MSG + "filter_empty");
                Component name = itemName(f.items.get(idx));
                tile.setFilter(f.withoutItem(idx));
                return Component.translatable(MSG + "filter_removed", name);
            }
            case F_CHIP -> {
                String c = VaultFilter.chip(r.text());
                if (c == null) return Component.translatable(MSG + "chip_bad", r.text());
                if (f.chips.contains(c)) return Component.translatable(MSG + "chip_have", c);
                if (f.chips.size() >= VaultFilter.CHIPS) return Component.translatable(MSG + "chip_full", VaultFilter.CHIPS);
                tile.setFilter(f.withChip(c));
                return Component.translatable(MSG + "chip_added", c);
            }
            default -> {
                if (idx < 0 || idx >= f.chips.size()) return Component.translatable(MSG + "filter_empty");
                String c = f.chips.get(idx);
                tile.setFilter(f.withoutChip(idx));
                return Component.translatable(MSG + "chip_removed", c);
            }
        }
    }

    // ------------------------------------------------------------------ run 2g: upgrade cards (server)

    /**
     * A card change from the Upgrade cards card. Moving cards and their setup is a settings change (rule A: at the vault,
     * by a player who may use the channel); taking an item back from the Void card's tray is an item move (anyone who
     * may use the channel).
     */
    private @Nullable Component card(ServerPlayer p, Request r) {
        int op = r.a(), socket = r.b(), x = (int) (r.mask() & 0xFF), y = (int) (r.mask() >> 8 & 0xFF);
        if (op == C_TRAY) return trayTake(p, x);
        boolean here = atBlock && tile != null && !tile.isRemoved() && p.distanceToSqr(tile.getBlockPos().getCenter()) <= 64;
        VaultKey key = tile != null ? tile.key() : null;
        String why = VaultLogic.refusal(VaultLogic.Change.CARDS, here, key != null && VaultNetwork.mayUse(p, key), false, VaultNetwork.op(p));
        if (why != null) return Component.translatable(MSG + why);
        if (!storage.mayClick()) return Component.translatable(MSG + "busy");
        VaultData.Channel ch = VaultNetwork.index(p.level().getServer()).channel(channelId);
        if (ch == null) return Component.translatable(MSG + "broken");
        int sockets = VaultNetwork.sockets(ch);
        boolean pub = ch.key.scope() == VaultKey.Scope.PUBLIC;
        if (socket < 0 || socket >= VaultLogic.MAX_CARDS) return Component.translatable(MSG + "busy");
        if (storage.cardLocked(socket)) return Component.translatable(MSG + "card_unreadable");
        int[] stackCard = VaultConfig.tuning().stackCard();
        VaultCards.Card[] kinds = storage.cardKinds();
        ItemStack have = storage.card(socket);
        switch (op) {
            case C_INSERT -> {
                ItemStack carried = getCarried();
                VaultCards.Card c = VaultCardItem.card(carried);
                if (c == null) return Component.translatable(MSG + (carried.isEmpty() ? "card_hold" : "card_not"));
                String no = VaultCards.insertRefusal(kinds, sockets, socket, c, ch.key.tier(), pub);
                if (no != null) return Component.translatable(MSG + "card_" + no, RiftVaults.tierName(c.isStack() ? c.tier() : 0));
                Component loss = lossCheck(VaultCards.multiplierWith(kinds, sockets, socket, c, stackCard));
                if (loss != null) return loss;
                ItemStack in = carried.copyWithCount(1);
                if (c.kind() == VaultCards.Kind.PUSH_PULL && VaultCardItem.pushSetup(in).here().isEmpty())
                    in = VaultCardItem.withPush(in, VaultCardItem.pushSetup(in).withHere(tile.member()));
                carried.shrink(1);
                setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
                storage.setCard(socket, in);
                if (!have.isEmpty()) giveCard(p, have);
                return Component.translatable(MSG + (have.isEmpty() ? "card_in" : "card_swapped"), in.getHoverName());
            }
            case C_TAKE -> {
                if (have.isEmpty()) return Component.translatable(MSG + "card_empty");
                Component loss = lossCheck(VaultCards.multiplierWith(kinds, sockets, socket, null, stackCard));
                if (loss != null) return loss;
                storage.setCard(socket, ItemStack.EMPTY);
                giveCard(p, have);
                return Component.translatable(MSG + "card_out", have.getHoverName());
            }
            default -> {
                VaultCards.Card c = VaultCardItem.card(have);
                if (c == null) return Component.translatable(MSG + "card_empty");
                if (c.kind() == VaultCards.Kind.VOID && op >= C_VOID_MODE && op <= C_VOID_FLAG) return voidChange(p, socket, have, op, x, y, r.text());
                if (c.kind() == VaultCards.Kind.PUSH_PULL && op >= C_PP_EVERY && op <= C_PP_CHANNEL) return pushChange(p, socket, have, op, x, r.text());
                return Component.translatable(MSG + "busy");
            }
        }
    }

    /** No item loss (run 2g): refused while a slot holds more than {@code newMult} stacks would allow. */
    private @Nullable Component lossCheck(int newMult) {
        if (newMult >= storage.multiplier() || VaultNetwork.creativeOn(storage.id)) return null; // #181: a Creative Vault keeps it endless
        int slot = storage.model().overCapacity(newMult);
        if (slot < 0) return null;
        ItemResource k = storage.key(slot);
        int ms = k.getMaxStackSize();
        long cap = ms <= 1 ? 1 : (long) ms * newMult;
        return Component.translatable(MSG + "card_loss", k.toStack(1).getHoverName(), NumberFormat.full(storage.count(slot)), NumberFormat.full(cap));
    }

    /** A card taken out or swapped goes onto the cursor, or into the inventory, or drops at the player's feet. */
    private void giveCard(ServerPlayer p, ItemStack card) {
        if (getCarried().isEmpty()) setCarried(card.copy());
        else if (!p.getInventory().add(card.copy())) p.drop(card.copy(), false);
    }

    private Component voidChange(ServerPlayer p, int socket, ItemStack card, int op, int x, int y, String text) {
        VaultVoid.Setup v = VaultCardItem.voidSetup(card), n = v;
        Component done;
        switch (op) {
            case C_VOID_MODE -> {
                n = v.withMode(x);
                done = Component.translatable(MSG + "void_mode", Component.translatable("screen.draconicascension.rift_vault.void." + VaultVoid.MODE_NAMES[n.mode()]));
            }
            case C_VOID_HELD, C_VOID_ID -> {
                String id;
                if (op == C_VOID_HELD) {
                    if (getCarried().isEmpty()) return Component.translatable(MSG + "filter_hold");
                    id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(getCarried().getItem()).toString();
                } else {
                    var parsed = net.minecraft.resources.Identifier.tryParse(text);
                    if (parsed == null || net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(parsed).isEmpty())
                        return Component.translatable(MSG + "busy");
                    id = parsed.toString();
                }
                if (v.items().contains(id)) return Component.translatable(MSG + "filter_have", itemName(id));
                if (x >= v.items().size() && v.items().size() >= VaultVoid.ITEMS) return Component.translatable(MSG + "filter_full", VaultVoid.ITEMS);
                n = v.withItem(x, id);
                done = Component.translatable(MSG + "void_added", itemName(id));
            }
            case C_VOID_REMOVE -> {
                if (x >= v.items().size()) return Component.translatable(MSG + "filter_empty");
                done = Component.translatable(MSG + "filter_removed", itemName(v.items().get(x)));
                n = v.withoutItem(x);
            }
            case C_VOID_CHIP -> {
                String c = VaultFilter.chip(text);
                if (c == null) return Component.translatable(MSG + "chip_bad", text);
                if (v.chips().contains(c)) return Component.translatable(MSG + "chip_have", c);
                if (v.chips().size() >= VaultFilter.CHIPS) return Component.translatable(MSG + "chip_full", VaultFilter.CHIPS);
                n = v.withChip(c);
                done = Component.translatable(MSG + "chip_added", c);
            }
            case C_VOID_UNCHIP -> {
                if (x >= v.chips().size()) return Component.translatable(MSG + "filter_empty");
                done = Component.translatable(MSG + "chip_removed", v.chips().get(x));
                n = v.withoutChip(x);
            }
            default -> {
                n = v.withFlag(x, y != 0);
                done = Component.translatable(MSG + "void_flag", Component.translatable("screen.draconicascension.rift_vault.void.flag." + x),
                        Component.translatable("screen.draconicascension.rift_vault." + (y != 0 ? "on" : "off")));
            }
        }
        storage.setCard(socket, VaultCardItem.withVoid(card, n));
        return done;
    }

    private Component pushChange(ServerPlayer p, int socket, ItemStack card, int op, int x, String text) {
        VaultPushPull.Setup v = VaultCardItem.pushSetup(card), n;
        Component done;
        switch (op) {
            case C_PP_EVERY -> {
                n = v.withEveryVault(x != 0, tile.member());
                done = Component.translatable(MSG + (x != 0 ? "push_every" : "push_here"));
            }
            case C_PP_POWER -> {
                n = v.withPower(x);
                done = Component.translatable(MSG + "push_power", Component.translatable("screen.draconicascension.rift_vault.push.power." + VaultPushPull.POWER_NAMES[n.power()]));
            }
            default -> {
                UUID id = VaultTile.uuid(text);
                if (id != null && !dev.restjack.draconicascension.rift.api.RiftApi.channels().canDraw(id, p.getUUID()))
                    return Component.translatable(MSG + "push_no_channel");
                n = v.withChannel(id);
                String name = id == null ? "" : dev.restjack.draconicascension.rift.api.RiftApi.channels().view(id).map(c -> c.name()).orElse("?");
                done = id == null ? Component.translatable(MSG + "push_channel_none") : Component.translatable(MSG + "push_channel", name);
            }
        }
        storage.setCard(socket, VaultCardItem.withPush(card, n));
        return done;
    }

    /** Takes one stack of a Recently destroyed entry back: onto the cursor, else into the inventory; the rest stays. */
    private @Nullable Component trayTake(ServerPlayer p, int index) {
        long keep = VaultConfig.tuning().traySeconds() * 1000L;
        ItemStack got = storage.takeFromTray(index, keep);
        if (got.isEmpty()) return Component.translatable(MSG + "tray_gone");
        Component name = got.getHoverName();
        int n = got.getCount();
        if (getCarried().isEmpty()) setCarried(got);
        else {
            ItemResource r = ItemResource.of(got);
            p.getInventory().add(got);
            if (!got.isEmpty()) storage.trayPutBack(index, r, got.getCount());
            n -= got.getCount();
            if (n <= 0) return Component.translatable(MSG + "tray_full");
        }
        return Component.translatable(MSG + "tray_taken", n, name);
    }

    /** An item's name from its id (the id itself when its mod is gone). */
    public static Component itemName(String id) {
        var parsed = net.minecraft.resources.Identifier.tryParse(id);
        var item = parsed == null ? java.util.Optional.<net.minecraft.core.Holder.Reference<net.minecraft.world.item.Item>>empty()
                : net.minecraft.core.registries.BuiltInRegistries.ITEM.get(parsed);
        return item.isPresent() ? new ItemStack(item.get()).getHoverName() : Component.literal(id);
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
                    VaultNetwork.viewerChange(channelId, player, false);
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
