package dev.restjack.draconicascension.riftcharge;

import dev.restjack.draconicascension.ui.Feedback;
import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.inventory.ManagedItemHandler;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.fieldcrystal.FieldLogic;
import dev.restjack.draconicascension.rift.api.RiftApi;
import dev.restjack.draconicascension.riftmagnet.MagnetLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Rift Charger, 4 tiers, each keeping the lower ones' abilities: Drake charges a player standing on it, Wyvern also
 * everyone allowed in its box area, Draconic also players carrying a Link Card paired here (its dimension), Chaotic
 * those in any dimension. Built on DE's Energy Transfuser (#108): four item slots, each set to charge or discharge, an OP
 * buffer fed by cables, crystal links and discharge slots, and optionally a Rift channel it draws from live. It never picks players itself: {@link ChargeService} asks it for {@link #supply} once a tick per
 * player and makes the chosen ones {@link #pay}. Paired cards cost an upkeep while their owner is online; pad and area
 * charging only cost the power delivered plus the fee.
 */
public class ChargerTile extends TileBCore implements MenuProvider, IInteractTile, com.brandon3055.draconicevolution.api.energy.ICrystalLink, dev.restjack.draconicascension.team.Owned {
    public final int tier;
    /** Creative Rift Charger (#181): pays nothing for what it sends. */
    public final boolean creative;
    public final ManagedItemHandler items;
    /** Per item slot: {@link ChargeLogic#MODE_CHARGE} or {@link ChargeLogic#MODE_DISCHARGE} (#108, like the Transfuser). */
    final int[] modes = ChargeLogic.defaultModes();
    /** Loaded from a save made before #108 (old charge + battery slot): its items are moved on the first tick. */
    private boolean oldSlots;
    public final OPStorage opStorage;
    private final dev.restjack.draconicascension.gadget.CrystalPort port;

    /** One paired Link Card: its owner and the code of the card that is paired here (one entry per player). */
    static final class Paired {
        final UUID owner;
        String name;
        long code;
        boolean primary = true;
        int priority;

        Paired(UUID owner, String name, long code) {
            this.owner = owner;
            this.name = name;
            this.code = code;
        }
    }

    // owner settings (saved, also kept on the item when broken, #20 style)
    UUID owner;
    String ownerName = "";
    String name = "";
    @Nullable UUID channel;
    int accept = ChargeLogic.ACCEPT_TEAM;
    boolean showLocation, showArea;
    private final int[] radius = new int[3], offset = new int[3];
    /**
     * #487: the shared Control (redstone control, {@link dev.restjack.draconicascension.ui.RedstoneControl#STANDARD}).
     * While it stops the charger, nobody and no charge slot is charged and no card upkeep is paid; discharge slots and
     * cables still fill the buffer. Saved with the settings as "red"; a charger saved before has none: Always on (0).
     */
    int redstone;
    /** Paired cards (Draconic up). Saved with the block only: a moved charger has a new "at", so cards re-pair. */
    final List<Paired> cards = new ArrayList<>();

    // runtime (server)
    private long sentThisTick;
    private boolean upkeepPaid = true;
    private long upkeepNow;
    private final Map<UUID, Long> sentTo = new HashMap<>(), secondAcc = new HashMap<>();
    private Map<UUID, Long> lastSecond = new HashMap<>();
    private int second;
    private long sentSecond, lastSecondTotal;
    /** #487: a redstone signal reaches the block (read each tick). */
    private boolean signal;

    public ChargerTile(BlockPos pos, BlockState state) {
        super(RiftCharge.TILE.get(), pos, state);
        second = dev.restjack.draconicascension.SecondClock.phase(pos.hashCode()); // #426: not every charger's second on one tick
        tier = state.getBlock() instanceof ChargerBlock b ? b.tier : 0;
        creative = state.getBlock() instanceof ChargerBlock b && b.creative;
        // four slots, as DE's Energy Transfuser (#108). The old two (charge 0, battery 1) are the first two: an old save's
        // items load in place and are sorted out by migrateOldSlots
        items = new ManagedItemHandler(this, ChargeLogic.SLOTS);
        items.setSlotLimit(1); // one item per slot, like the Rift Crystal's slots: a charged stack would multiply the power (audit L23)
        items.setStackValidator((slot, stack) -> EnergyUtils.isEnergyItem(stack)); // any slot takes any energy item, as the Transfuser
        items.setContentsChangeListener(slot -> setChanged());
        long buffer = ChargeConfig.get(ChargeConfig.BUFFER[tier]);
        opStorage = new OPStorage(this, buffer, buffer, 0);
        capManager.setManaged("energy", CapabilityOP.OP, opStorage).saveTile().syncContainer();
        port = new dev.restjack.draconicascension.gadget.CrystalPort(this, opStorage, 0.25);
        // "slots", not the old "inventory": test-build chargers had card slots before these (their contents are dropped)
        capManager.setInternalManaged("slots", net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, items).saveTile();
        // pipes and hoppers, as the Transfuser: any energy item goes in; a charge slot's item comes out once full, a
        // discharge slot's once empty (one handler on every side)
        capManager.set(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, items.view((slot, stack) -> true, this::canAutomateExtract),
                net.minecraft.core.Direction.DOWN, net.minecraft.core.Direction.UP, net.minecraft.core.Direction.NORTH,
                net.minecraft.core.Direction.SOUTH, net.minecraft.core.Direction.WEST, net.minecraft.core.Direction.EAST, null);
        resetBox();
    }

    public static void register(RegisterCapabilitiesEvent event) {
        CapabilityOP.registerBlockEntity(event, RiftCharge.TILE.get());
        event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, RiftCharge.TILE.get(),
                (tile, side) -> tile.capManager.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, side).orElse(null));
    }

    /** Automation may take an item out of a slot only when it is done: full in a charge slot, empty in a discharge slot. */
    private boolean canAutomateExtract(int slot, ItemStack stack) {
        if (slot < 0 || slot >= modes.length || !EnergyUtils.isEnergyItem(stack)) return false;
        return modes[slot] == ChargeLogic.MODE_DISCHARGE ? EnergyUtils.getEnergyStored(stack) <= 0
                : EnergyUtils.getEnergyStored(stack) >= EnergyUtils.getMaxEnergyStored(stack);
    }

    /** Mode of item slot {@code slot} (screen). */
    public int mode(int slot) {
        return slot >= 0 && slot < modes.length ? modes[slot] : ChargeLogic.MODE_CHARGE;
    }

    @Override
    public void setLevel(net.minecraft.world.level.Level level) {
        super.setLevel(level);
        items.loadPending();
    }

    // ------------------------------------------------------------------ area (Wyvern up)

    public int areaReach() {
        return ChargeConfig.areaReach(tier);
    }

    /** Back to the full cube the tier allows, centred on the charger. */
    /** A new charger's area: 4 blocks out on every side (9 wide), never past the tier's reach. */
    static final int DEFAULT_RADIUS = 4;

    private int defaultRadius() {
        return tier >= ChargeLogic.WYVERN ? Math.min(DEFAULT_RADIUS, areaReach()) : 0;
    }

    private void resetBox() {
        int r = defaultRadius();
        Arrays.fill(radius, r);
        Arrays.fill(offset, 0);
    }

    /**
     * Where this charger charges without a card, relative to it, inclusive: {minX, minY, minZ, maxX, maxY, maxZ}. Wyvern
     * up: the box area (the pad is always included too). Drake: just the pad space above it.
     */
    public int[] box() {
        return tier >= ChargeLogic.WYVERN ? FieldLogic.box(radius, offset) : new int[]{0, 1, 0, 0, 1, 0};
    }

    /** {@link #box()} kept for {@link #covers} (every player, every tick): rebuilt when the radius or offset changed (audit L11). */
    private int[] boxCache;
    private final int[] boxRadius = new int[3], boxOffset = new int[3];

    private int[] cachedBox() {
        if (boxCache == null || !Arrays.equals(radius, boxRadius) || !Arrays.equals(offset, boxOffset)) {
            System.arraycopy(radius, 0, boxRadius, 0, 3);
            System.arraycopy(offset, 0, boxOffset, 0, 3);
            boxCache = box();
        }
        return boxCache;
    }

    /** Owner turned "show area" on: the renderer outlines {@link #box()}. */
    public boolean showArea() {
        return showArea;
    }

    /** May this player be charged here (accept mode: owner / team / anyone)? */
    boolean allows(UUID player) {
        if (owner == null) return true;
        // issue #14: the shared Personal / Team / Public rule and team source; ops are not charged by others' pads
        return ChargeLogic.accepts(accept, owner.equals(player), dev.restjack.draconicascension.team.TeamAccess.sameTeam(level == null ? null : level.getServer(), owner, player));
    }

    /** On the pad or inside the area (no card needed). */
    boolean covers(ServerPlayer p) {
        if (p.level() != level) return false;
        BlockPos f = p.blockPosition();
        return ChargeLogic.local(tier, cachedBox(), f.getX() - worldPosition.getX(), f.getY() - worldPosition.getY(), f.getZ() - worldPosition.getZ());
    }

    // ------------------------------------------------------------------ cards (Draconic up)

    @Nullable Paired card(UUID player) {
        for (Paired c : cards) if (c.owner.equals(player)) return c;
        return null;
    }

    int cardCap() {
        return ChargeConfig.cardCap(tier);
    }

    private void cardsChanged() {
        setChanged();
        updateBlock();
        if (level instanceof ServerLevel) {
            ChargeService.index(this);
            register();
        }
    }

    /** Rewrites this charger's entries in the world registry (offline listing, #47). */
    void register() {
        if (!(level instanceof ServerLevel sl)) return;
        Map<UUID, ChargerRegistry.Entry> map = new HashMap<>();
        for (Paired c : cards)
            map.put(c.owner, new ChargerRegistry.Entry(at(), owner == null ? c.owner : owner, ownerName, name, tier, showLocation, c.primary, c.priority, creative));
        ChargerRegistry.get(sl.getServer()).put(at(), map);
    }

    String at() {
        return ChargerRegistry.at(level.dimension().identifier().toString(), worldPosition.asLong());
    }

    /** Right-click with a Link Card: a blank one binds to you first, then it pairs here (replacing your old entry). */
    private void pair(ServerPlayer sp, InteractionHand hand) {
        String k = "msg.draconicascension.rift_charger.";
        LinkCard.Data d = LinkCard.data(sp.getItemInHand(hand));
        if (d != null && !d.owner().equals(sp.getUUID())) {
            Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.rift_card.not_yours", d.name());
            return;
        }
        if (!ChargeLogic.canPair(tier)) {
            Feedback.bar(sp, Feedback.Kind.FAIL, k + "cant_pair", getBlockState().getBlock().getName());
            return;
        }
        if (!allows(sp.getUUID())) {
            Feedback.bar(sp, Feedback.Kind.FAIL, k + "refused", ownerName);
            return;
        }
        Paired mine = card(sp.getUUID());
        ChargeLogic.Pair r = ChargeLogic.pair(tier, cards.size(), mine != null, cardCap());
        if (r == ChargeLogic.Pair.FULL) {
            Feedback.bar(sp, Feedback.Kind.FAIL, k + "full", cardCap());
            return;
        }
        if (d == null || !ChargeLogic.cardValid(d.generation(), ChargeData.get(sp).generation())) d = LinkCard.fresh(sp);
        LinkCard.setOne(sp, hand, d.pairedAt(at(), tier, creative));
        if (mine == null) cards.add(new Paired(sp.getUUID(), sp.getGameProfile().name(), d.code()));
        else {
            mine.code = d.code();
            mine.name = sp.getGameProfile().name();
        }
        ChargeService.cardsChanged(sp);
        cardsChanged();
        Feedback.bar(sp, Feedback.Kind.DONE, k + (r == ChargeLogic.Pair.REPAIRED ? "repaired" : "paired"), displayName(), cards.size(), cardCap());
    }

    // ------------------------------------------------------------------ power

    RiftApi.Access access() {
        return new RiftApi.Access(owner == null ? new UUID(0, 0) : owner, level.dimension(), worldPosition, RiftApi.Purpose.PLAYER_CHARGE, tier, false);
    }

    private double riftHop(boolean crossDim) {
        return ChargeLogic.riftHopFee(dev.restjack.draconicascension.rift.RiftConfig.get(), tier, crossDim, RiftApi.Purpose.PLAYER_CHARGE.ordinal());
    }

    /** Fee (percent) on power from the own buffer (#108: one model with the Rift channels, see {@link ChargeLogic#FEE_RIFT}). */
    double fee(boolean crossDim) {
        int model = ChargeConfig.feeModel();
        return ChargeLogic.bufferFee(model, ChargeConfig.get(ChargeConfig.FEE), ChargeConfig.get(ChargeConfig.DIM_FEE),
                model == ChargeLogic.FEE_RIFT ? riftHop(false) : 0, model == ChargeLogic.FEE_RIFT ? riftHop(true) : 0, crossDim);
    }

    /** Extra fee (percent) on power drawn live from the channel, on top of the channel's own fee: across dimensions only. */
    double channelExtra(boolean crossDim) {
        if (!crossDim) return 0;
        int model = ChargeConfig.feeModel();
        return ChargeLogic.channelExtra(model, ChargeConfig.get(ChargeConfig.DIM_FEE), model == ChargeLogic.FEE_RIFT ? riftHop(true) : 0, true);
    }

    long channelSupply(long amount) {
        if (channel == null || amount <= 0) return 0;
        return Math.max(0, RiftApi.channels().draw(channel, amount, access(), true));
    }

    /**
     * What this charger could deliver to {@code player} this tick (rate limits, throughput left, buffer + channel).
     * {@code card}: charged through a paired card (needs the upkeep paid), null = pad / area.
     */
    long supply(UUID player, @Nullable Paired card, boolean crossDim) {
        if (!running()) return 0; // #487: the Control stops it
        if (card != null && !upkeepPaid) return 0;
        long tierRate = ChargeConfig.get(ChargeConfig.PLAYER_RATE[tier]);
        long cap = Math.min(tierRate - sentTo.getOrDefault(player, 0L),
                ChargeConfig.get(ChargeConfig.THROUGHPUT[tier]) - sentThisTick);
        if (cap <= 0) return 0;
        if (creative) return cap; // #181: free, only the rate limits apply
        long have = ChargeLogic.affordable(opStorage.getOPStored(), fee(crossDim));
        if (have < cap) have += ChargeLogic.affordable(channelSupply(ChargeLogic.cost(cap - have, channelExtra(crossDim))), channelExtra(crossDim));
        return Math.min(cap, have);
    }

    /**
     * Pays for {@code amount} OP to a player and returns what was paid for (may be less). Buffer first with the charger
     * fee, then live from the channel, where the Rift engine applies its own fee (plus the cross-dimension hop across
     * dimensions). Each hop pays one fee. {@code player} null = a charge slot.
     */
    long pay(@Nullable UUID player, long amount, boolean crossDim) {
        long done = 0;
        long fromBuffer = creative ? 0 : Math.min(amount, ChargeLogic.affordable(opStorage.getOPStored(), fee(crossDim)));
        if (creative) done = Math.max(0, amount); // #181: nothing taken from the buffer or the channel
        if (fromBuffer > 0) {
            opStorage.modifyEnergyStored(-ChargeLogic.cost(fromBuffer, fee(crossDim)));
            done += fromBuffer;
        }
        if (done < amount && channel != null) {
            double dim = channelExtra(crossDim);
            long got = Math.max(0, RiftApi.channels().draw(channel, ChargeLogic.cost(amount - done, dim), access(), false));
            long d = Math.min(amount - done, ChargeLogic.affordable(got, dim));
            long spare = got - ChargeLogic.cost(d, dim);
            if (spare > 0) opStorage.modifyEnergyStored(Math.min(spare, opStorage.getMaxOPStored() - opStorage.getOPStored()));
            done += d;
        }
        if (player != null) sentTo.merge(player, done, Long::sum);
        sentThisTick += done;
        sentSecond += done;
        return done;
    }

    /** Power that did not fit the player's items goes back into the buffer (never lost, rule 25). */
    void refund(long amount) {
        if (amount > 0 && !creative) opStorage.modifyEnergyStored(Math.min(amount, opStorage.getMaxOPStored() - opStorage.getOPStored()));
    }

    /** Delivered to a player this second (ChargeService). */
    void note(UUID player, long delivered) {
        if (delivered > 0) secondAcc.merge(player, delivered, Long::sum);
    }

    boolean upkeepPaid() {
        return upkeepPaid;
    }

    long upkeepNow() {
        return upkeepNow;
    }

    /** Paired cards whose owner is online (and still allowed): what the upkeep counts. */
    private int activeCards() {
        int n = 0;
        var list = level.getServer().getPlayerList();
        for (Paired c : cards) if (list.getPlayer(c.owner) != null && allows(c.owner)) n++;
        return n;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel)) return;
        port.tick();
        sentThisTick = 0;
        sentTo.clear();
        signal = level.hasNeighborSignal(worldPosition);
        // #487: stopped by the Control, it charges nobody, so it pays no card upkeep either
        upkeepNow = creative || !running() ? 0 : ChargeLogic.upkeep(cards.isEmpty() ? 0 : activeCards(), ChargeConfig.cardUpkeep(tier)); // #181: Creative pays no upkeep
        if (upkeepNow > 0) {
            long fromBuffer = Math.min(upkeepNow, opStorage.getOPStored());
            long rest = upkeepNow - fromBuffer;
            long fromChannel = rest > 0 ? channelSupply(rest) : 0;
            upkeepPaid = fromChannel >= rest;
            if (upkeepPaid) {
                opStorage.modifyEnergyStored(-fromBuffer);
                if (rest > 0) RiftApi.channels().draw(channel, rest, access(), false);
            }
        } else {
            upkeepPaid = true;
        }
        if (oldSlots) migrateOldSlots();
        itemSlots();
        if (++second >= 20) {
            second = 0;
            lastSecondTotal = sentSecond;
            sentSecond = 0;
            lastSecond = new HashMap<>(secondAcc);
            secondAcc.clear();
        }
    }

    /**
     * The four item slots (#108), as DE's Energy Transfuser: a discharge slot empties its item into the buffer (DE tools
     * and armour too, which do not give power out otherwise), a charge slot charges its item from the buffer or the
     * channel with the charger fee, like a player on the pad. Each slot moves up to the tier's item slot rate.
     */
    private void itemSlots() {
        long r = ChargeConfig.get(ChargeConfig.SLOT_RATE[tier]);
        for (int i = 0; i < ChargeLogic.SLOTS; i++) {
            ItemStack it = items.getStackInSlot(i);
            if (it.isEmpty() || it.getCount() != 1) continue; // a stack is never charged: each item would get the power
            if (modes[i] == ChargeLogic.MODE_DISCHARGE) {
                long room = Math.min(r, opStorage.getMaxOPStored() - opStorage.getOPStored());
                if (room <= 0) continue;
                long got = discharge(it, room);
                if (got > 0) {
                    opStorage.modifyEnergyStored(got);
                    items.setStackInSlot(i, it); // components changed in place: mark the slot dirty
                }
            } else if (running()) { // #487: the Control stops the charge slots too
                long want = Math.min(r, EnergyUtils.insertEnergy(it, r, true));
                if (want <= 0) continue;
                long paid = pay(null, want, false);
                long put = EnergyUtils.insertEnergy(it, paid, false);
                refund(paid - put);
                if (put > 0) items.setStackInSlot(i, it);
            }
        }
    }

    /** Up to {@code max} OP out of an item. Like the Transfuser's discharge mode, items that give no power out (DE tools) are drained too. */
    private static long discharge(ItemStack stack, long max) {
        var storage = EnergyUtils.getStorage(stack);
        if (storage == null) return 0;
        if (storage.canExtract()) return EnergyUtils.extractEnergy(stack, max, false);
        long take = Math.min(Math.min(max, storage.maxExtract()), storage.getOPStored());
        if (take <= 0) return 0;
        storage.modifyEnergyStored(-take);
        return take;
    }

    /**
     * A save from before #108 had a charge slot (0) and a battery slot (1). Slot 0 keeps its item (a charge slot now); the
     * battery moves to a discharge slot. Extra items of an old stack (slots once held more than one) go to a free slot of
     * the same mode. What does not fit drops on the block: nothing is lost (#145).
     */
    private void migrateOldSlots() {
        oldSlots = false;
        java.util.Map<Integer, List<ItemStack>> byMode = new HashMap<>();
        for (int old : new int[]{ChargeLogic.OLD_CHARGE_SLOT, ChargeLogic.OLD_BATTERY_SLOT}) {
            ItemStack st = items.getStackInSlot(old);
            if (st.isEmpty()) continue;
            int mode = ChargeLogic.oldSlotMode(old);
            List<ItemStack> moving = byMode.computeIfAbsent(mode, k -> new ArrayList<>());
            if (modes[old] != mode) { // the whole item leaves this slot
                items.setStackInSlot(old, ItemStack.EMPTY);
                for (int n = 0; n < st.getCount(); n++) moving.add(st.copyWithCount(1));
            } else if (st.getCount() > 1) { // keep one here, the rest moves
                for (int n = 1; n < st.getCount(); n++) moving.add(st.copyWithCount(1));
                items.setStackInSlot(old, st.copyWithCount(1));
            }
        }
        if (byMode.isEmpty()) return;
        for (var e : byMode.entrySet()) {
            List<Integer> targets = ChargeLogic.slotsIn(modes, e.getKey());
            dev.restjack.draconicascension.LoadMigrations.moveOrDrop(level, worldPosition, e.getValue(), st -> {
                ItemStack rest = st;
                for (int slot : targets) if (!rest.isEmpty()) rest = items.insertItem(slot, rest, false);
                return rest;
            });
        }
        dev.restjack.draconicascension.DraconicAscension.LOG.info("[migrations] Rift Charger at {}: old charge / battery slots moved to the four item slots (#108)", worldPosition);
        setChanged();
    }

    /** #487: the saved Control (redstone control) int, {@link dev.restjack.draconicascension.ui.RedstoneControl#STANDARD}. */
    public int redstone() {
        return redstone;
    }

    /** #487: true while the Control lets it charge (players, cards and charge slots). */
    public boolean running() {
        return dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.runs(redstone, signal);
    }

    /** #487 GameTests: set the Control as the screen does. */
    public void redstoneForTest(int code) {
        redstone = dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.load(code);
        setChanged();
    }

    /** #487 GameTests: the settings kept on the item when broken, and reading them back. */
    public CompoundTag settingsForTest() {
        return settingsTag();
    }

    public void loadSettingsForTest(CompoundTag t) {
        readSettings(t);
    }

    /** #487: a computer sets the Control (refused on a charger no player owns). */
    public @Nullable String computerRedstone(String mode) {
        return dev.restjack.draconicascension.compat.ComputerAccess.setRedstone(owner, mode, c -> {
            redstone = c;
            setChanged();
        });
    }

    public long lastSecondTotal() {
        return lastSecondTotal;
    }

    // ------------------------------------------------------------------ lifecycle

    /** Placer becomes the owner (ChargerBlock.setPlacedBy, after the item's saved settings were applied). */
    void setOwner(Player player, boolean restored) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().name();
        setChanged();
        register();
        if (restored && player instanceof ServerPlayer sp)
            Feedback.chat(sp, getBlockState().getBlock().getName(), Feedback.Kind.DONE, "msg.draconicascension.rift_charger.restored");
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) {
            ChargeService.index(this);
            register();
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        ChargeService.unindex(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        ChargeService.unindex(this);
    }

    /** Broken: drop the slot items, forget the registry entries (paired cards must pair again where it is placed). */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel sl) {
            for (int i = 0; i < items.getSlots(); i++) {
                ItemStack s = items.getStackInSlot(i);
                if (!s.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s.copy());
                items.setStackInSlot(i, ItemStack.EMPTY);
            }
            ChargerRegistry.get(sl.getServer()).remove(at());
            ChargeService.unindex(this);
        }
        super.preRemoveSideEffects(pos, state);
    }

    // ------------------------------------------------------------------ interaction

    /** The shared edit rule (owner, owner's team or an op; unowned = first editor claims it, see action). */
    public boolean canEdit(Player p) {
        return p instanceof ServerPlayer sp && dev.restjack.draconicascension.team.TeamAccess.mayEdit(owner, sp);
    }

    @Override
    public UUID accessOwner() {
        return owner;
    }

    @Override
    public String accessOwnerName() {
        return ownerName;
    }

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (player.getItemInHand(hand).getItem() instanceof LinkCard) {
            pair(sp, hand);
            return InteractionResult.CONSUME;
        }
        if (!canEdit(player)) {
            String k = "msg.draconicascension.rift_charger.not_owner" + (ChargeLogic.canPair(tier) ? "" : ".local");
            Feedback.bar(sp, Feedback.Kind.FAIL, k, ownerName);
            return InteractionResult.CONSUME;
        }
        player.openMenu(this, worldPosition);
        return InteractionResult.CONSUME;
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new ChargerMenu(id, inv, this);
    }

    @Override
    public Component getDisplayName() {
        return name.isEmpty() ? getBlockState().getBlock().getName() : Component.literal(name);
    }

    public String displayName() {
        return getDisplayName().getString();
    }

    // ------------------------------------------------------------------ screen

    private static JsonArray ints(int[] values) {
        JsonArray a = new JsonArray();
        for (int v : values) a.add(v);
        return a;
    }

    /** Screen state (ChargeNet): everything the charger screen shows; {@code viewer} for the channel picker. */
    JsonObject screenState(ServerPlayer viewer) {
        JsonObject o = new JsonObject();
        o.addProperty("x", worldPosition.getX());
        o.addProperty("y", worldPosition.getY());
        o.addProperty("z", worldPosition.getZ());
        o.addProperty("t", tier);
        o.addProperty("e", opStorage.getOPStored());
        o.addProperty("m", opStorage.getMaxOPStored());
        o.addProperty("name", name);
        o.addProperty("owner", ownerName);
        o.addProperty("edit", canEdit(viewer));
        o.addProperty("accept", accept);
        o.addProperty("show", showLocation);
        o.addProperty("area", showArea);
        o.add("rad", ints(radius));
        o.add("off", ints(offset));
        o.addProperty("rmax", areaReach());
        o.addProperty("rdef", defaultRadius());
        o.addProperty("upk", upkeepNow);
        o.addProperty("paid", upkeepPaid);
        o.addProperty("sec", lastSecondTotal);
        o.addProperty("fee", fee(false));
        o.addProperty("dfee", fee(true)); // the whole fee for a player in another dimension (#108)
        o.add("modes", ints(modes));
        o.addProperty("red", redstone); // #487: the Control
        o.addProperty("run", running());
        o.addProperty("cap", ChargeConfig.get(ChargeConfig.PLAYER_RATE[tier]));
        o.addProperty("thr", ChargeConfig.get(ChargeConfig.THROUGHPUT[tier]));
        o.addProperty("ccap", cardCap());
        o.addProperty("cupk", ChargeConfig.cardUpkeep(tier));
        JsonArray chans = new JsonArray();
        String chName = "";
        int chColor = 0;
        for (RiftApi.ChannelView v : RiftApi.channels().visibleTo(viewer)) {
            if (!RiftApi.channels().canDraw(v.id(), owner == null ? viewer.getUUID() : owner)) continue;
            chans.add(dev.restjack.draconicascension.ui.ChannelRows.row(v)); // the shared channel list's rows (#93)
            if (v.id().equals(channel)) {
                chName = v.name();
                chColor = v.color();
            }
        }
        if (channel != null && chName.isEmpty()) chName = RiftApi.channels().view(channel).map(RiftApi.ChannelView::name).orElse("?");
        o.add("chans", chans);
        o.addProperty("ch", channel == null ? "" : channel.toString());
        o.addProperty("chn", chName);
        o.addProperty("chc", chColor);
        o.addProperty("api", !RiftApi.channels().equals(RiftApi.RiftChannels.NONE));
        JsonArray list = new JsonArray();
        var server = viewer.level().getServer();
        o.addProperty("ncards", cards.size());
        // who paired and their codes: the owner, their team or an op only (audit L6); others see the count
        if (dev.restjack.draconicascension.team.TeamAccess.seesAll(owner, viewer)) for (Paired c : cards) {
            JsonObject s = new JsonObject();
            ServerPlayer p = server.getPlayerList().getPlayer(c.owner);
            s.addProperty("u", c.owner.toString());
            s.addProperty("who", c.name);
            s.addProperty("code", ChargeLogic.codeText(c.code));
            s.addProperty("pri", c.primary);
            s.addProperty("p", c.priority);
            s.addProperty("on", p != null);
            s.addProperty("carried", p != null && ChargeService.carries(p, at(), c.code));
            s.addProperty("ok", allows(c.owner));
            s.addProperty("last", lastSecond.getOrDefault(c.owner, 0L));
            list.add(s);
        }
        o.add("cards", list);
        return o;
    }

    /** A change from the screen (validated here). Returns an error key for the status box, or null. */
    String action(ServerPlayer player, JsonObject msg) {
        String a = msg.get("a").getAsString();
        if (a.equals("get")) return null;
        if (!canEdit(player)) return "no_edit";
        if (owner == null) setOwner(player, false); // placed by a machine or an old save: the first editor claims it
        boolean area = tier >= ChargeLogic.WYVERN;
        switch (a) {
            case "name" -> {
                name = dev.restjack.draconicascension.rift.RiftLogic.cleanName(msg.get("v").getAsString(), ""); // no section signs or control characters (audit L24)
            }
            case "accept" -> accept = Math.floorMod(msg.get("v").getAsInt(), 3);
            case "show" -> showLocation = !showLocation;
            case "area" -> showArea = !showArea;
            case "rad", "off" -> {
                if (!area) return "no_area";
                int axis = MagnetLogic.clamp(msg.get("i").getAsInt(), 0, 2);
                // a step or a typed value (#88); the box is then kept in reach
                int reach = areaReach();
                (a.equals("rad") ? radius : offset)[axis] += MagnetLogic.clamp(msg.get("d").getAsInt(), -2 * reach, 2 * reach);
                MagnetLogic.clampBox(radius, offset, reach);
            }
            case "box" -> {
                if (!area) return "no_area";
                JsonArray r = msg.getAsJsonArray("rad"), f = msg.getAsJsonArray("off");
                for (int i = 0; i < 3; i++) {
                    radius[i] = r.get(i).getAsInt();
                    offset[i] = f.get(i).getAsInt();
                }
                MagnetLogic.clampBox(radius, offset, areaReach());
            }
            case "boxreset" -> resetBox();
            case "red" -> redstone = dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.step(redstone, msg.get("d").getAsInt()); // #487: a Control panel pick is several steps
            case "mode" -> { // an item slot to charge or discharge (#108)
                int i = msg.get("i").getAsInt();
                if (i < 0 || i >= ChargeLogic.SLOTS) return null;
                modes[i] = msg.get("v").getAsInt() == ChargeLogic.MODE_DISCHARGE ? ChargeLogic.MODE_DISCHARGE : ChargeLogic.MODE_CHARGE;
            }
            case "ch" -> {
                String v = msg.get("v").getAsString();
                if (v.isEmpty()) channel = null;
                else {
                    UUID id;
                    try {
                        id = UUID.fromString(v);
                    } catch (IllegalArgumentException e) {
                        return "bad_channel";
                    }
                    if (!RiftApi.channels().canDraw(id, owner == null ? player.getUUID() : owner)) return "channel_denied";
                    channel = id;
                }
            }
            case "pri", "p", "revoke" -> {
                Paired c;
                try {
                    c = card(UUID.fromString(msg.get("u").getAsString()));
                } catch (IllegalArgumentException e) {
                    c = null;
                }
                if (c == null) return "no_card";
                if (a.equals("pri")) c.primary = !c.primary;
                else if (a.equals("p")) c.priority = ChargeLogic.clampPriority(c.priority + msg.get("d").getAsInt());
                else cards.remove(c);
                cardsChanged();
            }
            case "reset" -> {
                name = "";
                channel = null;
                accept = ChargeLogic.ACCEPT_TEAM;
                showLocation = false;
                showArea = false;
                resetBox();
                for (Paired c : cards) {
                    c.primary = true;
                    c.priority = 0;
                }
            }
            default -> {
                return null;
            }
        }
        setChanged();
        register();
        ChargeService.index(this);
        updateBlock(); // the area outline follows box / show area on the client
        return null;
    }

    /** Primary / Backup + priority from the card owner's own charging page (#44). */
    boolean setFromPage(ServerPlayer player, Boolean prim, int delta) {
        Paired c = card(player.getUUID());
        if (c == null) return false;
        if (prim != null) c.primary = prim;
        c.priority = ChargeLogic.clampPriority(c.priority + delta);
        setChanged();
        register();
        return true;
    }

    // ------------------------------------------------------------------ save

    private boolean isDefault() {
        if (!name.isEmpty() || channel != null || accept != ChargeLogic.ACCEPT_TEAM || showLocation || showArea) return false;
        if (!Arrays.equals(modes, ChargeLogic.DEFAULT_MODES) || redstone != 0) return false;
        int r = defaultRadius();
        for (int i = 0; i < 3; i++) if (radius[i] != r || offset[i] != 0) return false;
        return true;
    }

    CompoundTag settingsTag() {
        CompoundTag t = new CompoundTag();
        t.putString("name", name);
        if (channel != null) t.putString("channel", channel.toString());
        t.putInt("accept", accept);
        t.putBoolean("show", showLocation);
        t.putBoolean("area", showArea);
        t.putIntArray("modes", modes.clone()); // item slot modes (#108)
        if (redstone != 0) t.putInt("red", redstone); // #487: the Control; none = Always on, as every charger saved before
        if (tier >= ChargeLogic.WYVERN) { // a Drake has no area: upgrading it must give the Wyvern its full default area
            t.putIntArray("rad", radius.clone());
            t.putIntArray("off", offset.clone());
        }
        return t;
    }

    void readSettings(CompoundTag t) {
        name = dev.restjack.draconicascension.rift.RiftLogic.cleanName(t.getStringOr("name", name), "");
        String c = t.getStringOr("channel", "");
        try {
            channel = c.isEmpty() ? null : UUID.fromString(c);
        } catch (IllegalArgumentException e) {
            channel = null;
        }
        accept = Math.floorMod(t.getIntOr("accept", accept), 3);
        showLocation = t.getBooleanOr("show", showLocation);
        showArea = t.getBooleanOr("area", showArea);
        redstone = dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.load(t.getIntOr("red", 0)); // #487
        t.getIntArray("modes").ifPresent(m -> System.arraycopy(ChargeLogic.readModes(m), 0, modes, 0, ChargeLogic.SLOTS));
        var rad = t.getIntArray("rad").filter(v -> v.length == 3);
        if (rad.isPresent()) {
            System.arraycopy(rad.get(), 0, radius, 0, 3);
            System.arraycopy(t.getIntArray("off").filter(v -> v.length == 3).orElse(new int[3]), 0, offset, 0, 3);
        }
        // a lower reach (config change, or Drake) clamps; the client has no config, so it keeps what the server sent
        if (level == null || !level.isClientSide()) MagnetLogic.clampBox(radius, offset, tier >= ChargeLogic.WYVERN ? areaReach() : 0);
    }

    private ListTag cardsTag() {
        ListTag l = new ListTag();
        for (Paired c : cards) {
            CompoundTag t = new CompoundTag();
            t.putString("u", c.owner.toString());
            t.putString("n", c.name);
            t.putLong("code", c.code);
            t.putBoolean("pri", c.primary);
            t.putInt("p", c.priority);
            l.add(t);
        }
        return l;
    }

    private void readCards(ListTag l) {
        cards.clear();
        for (int i = 0; i < l.size(); i++) {
            CompoundTag t = l.getCompoundOrEmpty(i);
            UUID u;
            try {
                u = UUID.fromString(t.getStringOr("u", ""));
            } catch (IllegalArgumentException e) {
                continue;
            }
            if (card(u) != null) continue;
            Paired c = new Paired(u, t.getStringOr("n", "?"), t.getLongOr("code", 0L));
            c.primary = t.getBooleanOr("pri", true);
            c.priority = ChargeLogic.clampPriority(t.getIntOr("p", 0));
            cards.add(c);
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!isDefault()) components.set(RiftCharge.SETTINGS.get(), CustomData.of(settingsTag()));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(RiftCharge.SETTINGS.get()); // read always, so the component is not kept on the block
        if (d != null) readSettings(d.copyTag());
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.put("rc_settings", settingsTag());
        tag.put("rc_cards", cardsTag());
        tag.putInt("rc_slots", ChargeLogic.SLOTS); // four Transfuser-style slots (#108); a save without it has the old two
        port.save(tag);
        if (owner != null) tag.putString("rc_owner", owner.toString());
        tag.putString("rc_owner_name", ownerName);
    }

    /** The block sync carries no cards, codes or owner (audit L6): the client never needs them, the screen asks the server. */
    @Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider provider) {
        CompoundTag t = super.getUpdateTag(provider);
        t.remove("rc_cards");
        t.remove("rc_owner");
        t.remove("rc_owner_name");
        return t;
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag); // loads the saved OP ("energy" in bc_caps)
        dev.restjack.draconicascension.EnergyStores.clampToCapacity(opStorage); // buffer lowered (#165)
        tag.getCompound("rc_settings").ifPresent(this::readSettings);
        tag.getList("rc_cards").ifPresent(this::readCards);
        // a save from before #108: the old charge / battery slots are sorted out on the first tick (server only)
        if ((level == null || !level.isClientSide()) && tag.getInt("rc_slots").isEmpty()) oldSlots = true;
        port.load(tag);
        String o = tag.getStringOr("rc_owner", "");
        try {
            if (!o.isEmpty()) owner = UUID.fromString(o);
        } catch (IllegalArgumentException ignored) {}
        ownerName = tag.getStringOr("rc_owner_name", ownerName);
    }

    // ------------------------------------------------------------------ Jade / HUD

    JsonObject jade() {
        JsonObject o = new JsonObject();
        o.addProperty("t", tier);
        o.addProperty("cards", cards.size());
        o.addProperty("ccap", cardCap());
        o.addProperty("sec", lastSecondTotal);
        o.addProperty("paid", upkeepPaid);
        o.addProperty("upk", upkeepNow);
        o.addProperty("rs", redstone); // #487: the Control
        o.addProperty("run", running());
        o.addProperty("ch", channel == null ? "" : RiftApi.channels().view(channel).map(RiftApi.ChannelView::name).orElse("?"));
        if (channel != null) RiftApi.channels().view(channel).ifPresent(v -> o.addProperty("col", v.color())); // #162: Jade shows the channel in its colour
        o.addProperty("owner", ownerName);
        o.addProperty("name", name);
        return o;
    }

    // ------------------------------------------------------------------ Crystal Binder links (owner 2026-11-28)

    @Override public java.util.List<BlockPos> getLinks() { return port.links(); }
    @Override public boolean binderUsed(net.minecraft.world.entity.player.Player player, BlockPos linkTarget, net.minecraft.core.Direction sideClicked) { return port.binderUsed(player, linkTarget, sideClicked); }
    @Override public boolean createLink(com.brandon3055.draconicevolution.api.energy.ICrystalLink otherCrystal) { return port.createLink(otherCrystal); }
    @Override public void breakLink(BlockPos otherCrystal) { port.breakLink(otherCrystal); }
    @Override public int balanceMode() { return 0; }
    @Override public int maxLinks() { return dev.restjack.draconicascension.gadget.CrystalPort.MAX_LINKS; }
    @Override public int maxLinkRange() { return dev.restjack.draconicascension.gadget.CrystalPort.RANGE; }
    @Override public long getEnergyStored() { return port.stored(); }
    @Override public long getMaxEnergyStored() { return port.capacity(); }
    @Override public void modifyEnergyStored(long energy) { port.receive(energy); }
    @Override public com.brandon3055.brandonscore.lib.Vec3D getBeamLinkPos(BlockPos linkTo) { return port.beamPos(); }
    @Override public boolean renderBeamTermination() { return true; }
}
