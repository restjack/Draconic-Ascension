package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.api.power.IOPStorage;
import com.brandon3055.brandonscore.lib.Vec3D;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.api.energy.ICrystalLink;
import com.brandon3055.draconicevolution.blocks.energynet.EnergyCrystal;
import com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalBase;
import com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalDirectIO;
import com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalWirelessIO;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyPylon;
import com.brandon3055.draconicevolution.client.render.effect.CrystalFXBase;
import com.brandon3055.draconicevolution.lib.LoadedLookup;
import dev.restjack.draconicascension.ward.WardFtb;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Rift Crystal (#7; Drake is the former Rift Gate, #34): a channel member with a small buffer. It links into a Draconic crystal network
 * like a relay (#16, Crystal Binder), works its six faces (push / pull / off, #11) and an adjacent Energy Core (#55), and
 * the {@link RiftEngine} moves its buffer to and from the channel once a tick. Settings travel with the item (#20).
 */
public class RiftCrystalTile extends TileCrystalBase implements RiftNode, dev.restjack.draconicascension.team.Owned {
    // settings (saved, travel with the item)
    private UUID channel;
    private int mode = RiftLogic.MODE_IN;
    private final int[] faces = new int[6];
    private long rateLimit;
    private int priority;
    private boolean overflow;
    private int redstone = RiftLogic.RS_IGNORE, cmpMode = RiftLogic.CMP_BUFFER;
    private boolean loadChunk, upgrade, beam = true;
    private int reservePct, emergencyPct = 100;
    private UUID owner;
    private String ownerName = "";

    // run state
    private int surge, surgeCooldown;
    private boolean online, forbidden, signal, loadedChunk;
    /** Loaded from a save where this crystal gave out a channel signal (wireless redstone, removed in #90): tell the neighbours once that it stopped. */
    private boolean oldWirelessGave;
    private String status = "no_channel", engineNote = "", lastHud = "";
    private long tickSent, tickGot, secSent, secGot, lastSent, lastGot, faceIn, faceOut, secFaceIn, secFaceOut;
    private int timer, dry;
    /** M4: seconds since load (not saved, so the first second after a load always checks claims and wards). */
    private int claimCheck;
    /**
     * #53 charge / discharge slots: 0 = charge (an item filled from the channel), 1 = discharge (a battery feeding the
     * channel). Saved and dropped with the block. Power moves in {@link #itemSlots()} (riftcharge/RiftItemSlots); the
     * Extras page shows them and opens the slot screen; hoppers / pipes use them through RiftSlotContainer's face rules.
     */
    private final dev.restjack.draconicascension.riftcharge.RiftSlotContainer slots = new dev.restjack.draconicascension.riftcharge.RiftSlotContainer(this::setChanged);
    /** OP moved through the charge / discharge slots: this second so far, and the last full second. */
    private long slotIn, slotOut, lastSlotIn, lastSlotOut;
    private int slotTimer;
    // client copy (synced)
    private int colour = RiftLogic.COLOURS[0], icon, flowLevel;
    private final List<BlockPos> peers = new ArrayList<>();
    /** Creative Rift Crystal only: Void (destroys power) instead of Source (#128; was the Creative Rift Void Crystal). Saved with the settings. */
    private boolean voidMode;
    // Void mode: intake cap (0 = unlimited, saved with the settings) and its numbers (total / peak saved)
    private long voidCap;
    private long voidLast, voidPeak, voidTotal, voidSum;
    private final long[] voidHist = new long[200];
    private int voidIdx;

    /** Set by the client: the beams (RiftBeamFX) every client tick, and forgetting them when the tile goes. */
    public static java.util.function.Consumer<RiftCrystalTile> clientTick = t -> {}, clientGone = t -> {};

    public RiftCrystalTile(BlockPos pos, BlockState state) {
        super(RiftContent.CRYSTAL_TILE.get(), techOf(state), pos, state);
        timer = Math.floorMod(pos.hashCode(), 20);
        resize();
    }

    /** A Creative Rift Crystal in Void mode: destroys every OP it receives (#128; was the Creative Rift Void Crystal). */
    public boolean isVoid() {
        return voidMode && tier() == RiftLogic.CREATIVE;
    }

    /**
     * The Creative Rift Crystal's Source / Void switch (#128). Void: always an output ({@link RiftLogic#voidMode}), and
     * all sides pull when none did. Source: an input again. Other tiers have no switch.
     */
    public void setVoidMode(boolean v) {
        if (tier() != RiftLogic.CREATIVE || v == voidMode) return;
        voidMode = v;
        mode = RiftLogic.switchMode(v);
        if (v) RiftLogic.voidSides(faces);
        else voidLast = 0;
        resize();
        changed();
    }

    /** A void with no channel still eats from its sides and its Draconic links (redstone permitting). */
    private boolean voidLocal() {
        return isVoid() && channel == null && RiftLogic.redstoneAllows(redstone, signal);
    }

    private static TechLevel techOf(BlockState s) {
        return TechLevel.byIndex(Math.min(3, s.getBlock() instanceof RiftCrystalBlock b ? b.tier : 1));
    }

    /** Rift tier: 0 drake .. 4 creative (the Draconic tech level stops at 3). */
    public int tier() {
        return getBlockState().getBlock() instanceof RiftCrystalBlock b ? b.tier : RiftLogic.WYVERN;
    }

    private RiftLogic.Tuning tu() {
        return RiftConfig.get();
    }

    private void resize() {
        boolean v = isVoid();
        long cap = v ? RiftLogic.voidBuffer(voidCap) : tu().buffer(tier());
        opStorage.setCapacity(cap).setMaxTransfer(v ? cap : rate());
        if (opStorage.getOPStored() > cap) opStorage.modifyEnergyStored(cap - opStorage.getOPStored());
        if (v) opStorage.setIOMode(false, true);
        else opStorage.setIOMode(mode != RiftLogic.MODE_IN, mode != RiftLogic.MODE_OUT);
    }

    public long rate() {
        return RiftLogic.effectiveRate(tu(), tier(), rateLimit, surge > 0);
    }

    // ------------------------------------------------------------------ RiftNode

    @Override public UUID riftChannel() { return channel; }
    @Override public UUID riftOwner() { return owner; }

    // issue #14: the shared owner model (settings: RiftUi.canEdit, which adds channel managers)
    @Override public UUID accessOwner() { return owner; }
    @Override public String accessOwnerName() { return ownerName; }
    @Override public boolean allowsEdit(ServerPlayer p) { return RiftUi.canEdit(this, p); }
    @Override public int riftKind() { return RiftLogic.KIND_CRYSTAL; }
    @Override public int riftTier() { return tier(); }
    @Override public int riftMode() { return mode; }
    @Override public boolean riftOnline() { return online; }

    // ------------------------------------------------------------------ engine side

    public boolean isSource() {
        return online && mode != RiftLogic.MODE_OUT;
    }

    public boolean isSink() {
        return online && mode != RiftLogic.MODE_IN;
    }

    private long stored() {
        return opStorage.getOPStored();
    }

    private long cap() {
        return opStorage.getMaxOPStored();
    }

    public long available() {
        if (tier() == RiftLogic.CREATIVE && mode != RiftLogic.MODE_OUT) return rate();
        long a = mode == RiftLogic.MODE_BOTH ? RiftLogic.bothAvailable(stored(), cap()) : stored();
        rollTick();
        return Math.max(0, Math.min(a, rate() - tickSent));
    }

    public long want() {
        long w = mode == RiftLogic.MODE_BOTH ? RiftLogic.bothWant(stored(), cap()) : cap() - stored();
        rollTick();
        return Math.max(0, Math.min(w, rate() - tickGot));
    }

    /**
     * The per-tick budget belongs to a game tick, not to this tile's tick (audit L24): the engine and RiftApi draws
     * share one rate per game tick, whichever runs first.
     */
    private long tickStamp = Long.MIN_VALUE;

    private void rollTick() {
        long now = level == null ? 0 : level.getGameTime();
        if (now == tickStamp) return;
        tickStamp = now;
        tickSent = tickGot = 0;
    }

    /** The level's id as text, kept: end() runs for every member every tick (audit L12). */
    private String dimId;
    private net.minecraft.world.level.Level dimFor;

    public RiftLogic.End end() {
        BlockPos p = worldPosition;
        if (dimFor != level) {
            dimFor = level;
            dimId = level.dimension().identifier().toString();
        }
        return new RiftLogic.End(dimId, p.getX(), p.getY(), p.getZ(), tier(), upgrade, surge > 0);
    }

    public int priority() { return priority; }
    public boolean overflow() { return overflow; }
    public double fill() { return cap() <= 0 ? 1 : (double) stored() / cap(); }
    public int drySeconds() { return dry; }

    public boolean atRate(long moved) {
        return moved >= rate() * 98 / 100;
    }

    /** Exact amount taken from the buffer (a creative source makes it). */
    public long riftExtract(long x) {
        if (x <= 0) return 0;
        if (tier() == RiftLogic.CREATIVE && mode != RiftLogic.MODE_OUT) return x;
        long before = stored();
        opStorage.modifyEnergyStored(-Math.min(x, before));
        return before - stored();
    }

    public long riftInsert(long x) {
        if (x <= 0) return 0;
        long before = stored();
        opStorage.modifyEnergyStored(Math.min(x, cap() - before));
        return stored() - before;
    }

    public void riftRefund(long x) {
        if (x > 0 && !(tier() == RiftLogic.CREATIVE && mode != RiftLogic.MODE_OUT)) opStorage.modifyEnergyStored(x);
    }

    void engineSent(long x) {
        rollTick();
        tickSent += x;
        secSent += x;
    }

    void engineGot(long x) {
        rollTick();
        tickGot += x;
        secGot += x;
    }

    String engineNote() {
        return engineNote;
    }

    void engineNote(String why, long sent, long got) {
        engineNote = why;
    }

    // ------------------------------------------------------------------ Draconic network (#16, #18)

    @Override
    public EnergyCrystal.CrystalType getCrystalType() {
        return EnergyCrystal.CrystalType.CRYSTAL_IO;
    }

    /** Relay-sized link count (8 / 16 / 32 / 64 by tier, owner 2026-11-28) so a Rift Crystal can be a network hub. */
    @Override
    public int maxLinks() {
        return new int[]{8, 16, 32, 64}[Math.min(3, getTier())];
    }

    @Override
    public int balanceMode() {
        if (isVoid()) return online || voidLocal() ? 0 : 2;
        if (!online) return 2;
        return switch (mode) {
            case RiftLogic.MODE_IN -> forbidden ? 2 : 0;
            case RiftLogic.MODE_OUT -> 2;
            default -> forbidden ? 2 : 1;
        };
    }

    @Override
    public void balanceLinkedDevices() {
        if (level.isClientSide()) return;
        if (!online || mode == RiftLogic.MODE_IN || isVoid()) {
            for (BlockPos linked : new ArrayList<>(getLinks()))
                if (LoadedLookup.isLoaded(level, linked) && !(LoadedLookup.blockEntity(level, linked) instanceof ICrystalLink)) {
                    breakLink(linked);
                    return;
                }
            return;
        }
        super.balanceLinkedDevices();
    }

    /**
     * #18: an input crystal refuses a Draconic network that draws from blocks in another team's FTB claim. Walks the
     * network (loaded crystals only, never loads a chunk), finds every block a Wireless or Direct I/O crystal takes from.
     */
    private boolean networkForbidden() {
        if (getLinks().isEmpty() || mode == RiftLogic.MODE_OUT) return false;
        UUID myTeam = WardFtb.teamOf(owner);
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>(getLinks());
        seen.add(worldPosition);
        while (!queue.isEmpty() && seen.size() < 256) {
            BlockPos p = queue.poll();
            if (!seen.add(p) || !LoadedLookup.isLoaded(level, p)) continue;
            BlockEntity be = LoadedLookup.blockEntity(level, p);
            List<BlockPos> from = new ArrayList<>();
            if (be instanceof TileCrystalWirelessIO w && w.inputMode.get()) from.addAll(w.getReceivers());
            if (be instanceof TileCrystalDirectIO d && !d.outputMode.get()) from.add(p.relative(d.facing.get()));
            for (BlockPos b : from) {
                var claim = WardFtb.claim(level, b.getX() >> 4, b.getZ() >> 4);
                if (claim.isPresent() && myTeam != null && !claim.get().team().equals(myTeam)) return true;
            }
            if (be instanceof ICrystalLink link) queue.addAll(link.getLinks());
        }
        return false;
    }

    @Override
    public boolean hasStaticFX() {
        return false;
    }

    @Override
    public CrystalFXBase createStaticFX() {
        return null;
    }

    @Override
    public Vec3D getBeamLinkPos(BlockPos linkTo) {
        return new Vec3D(worldPosition.getX() + 0.5, worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5);
    }

    @Override
    public boolean renderBeamTermination() {
        return true;
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        if (level instanceof ServerLevel && isVoid()) voidTick();
        super.tick();
        if (level != null && level.isClientSide()) clientTick.accept(this);
        if (!(level instanceof ServerLevel sl)) return;
        if (surge > 0 || surgeCooldown > 0) {
            int[] s = RiftLogic.surgeTick(surge, surgeCooldown);
            boolean ended = surge > 0 && s[0] == 0;
            surge = s[0];
            surgeCooldown = s[1];
            if (ended) resize();
        }
        if (tier() == RiftLogic.CREATIVE && mode != RiftLogic.MODE_OUT) opStorage.modifyEnergyStored(cap() - stored());
        if (online || voidLocal()) faces(sl);
        if (online) itemSlots();
        if (++timer >= 20) {
            timer = 0;
            second(sl);
        }
    }

    /** Void: everything that came in since last tick is destroyed now; the buffer (= the cap) is empty again. */
    private void voidTick() {
        long in = stored();
        if (in > 0) opStorage.modifyEnergyStored(-in);
        voidLast = in;
        voidPeak = Math.max(voidPeak, in);
        voidTotal = RiftLogic.addCapped(voidTotal, in);
        voidSum += in - voidHist[voidIdx];
        voidHist[voidIdx] = in;
        voidIdx = (voidIdx + 1) % voidHist.length;
    }

    public long voidCap() { return voidCap; }
    public long voidLast() { return voidLast; }
    public long voidAvg() { return voidSum / voidHist.length; }
    public long voidPeak() { return voidPeak; }
    public long voidTotal() { return voidTotal; }

    public void setVoidCap(long cap) {
        voidCap = cap <= 0 || cap >= RiftLogic.VOID_UNLIMITED ? 0 : cap;
        resize();
        changed();
    }

    public void resetVoidPeak() {
        voidPeak = 0;
        setChanged();
    }

    public void resetVoidTotal() {
        voidTotal = 0;
        setChanged();
    }

    /** Push / pull on each face (#11), within the rate; an Energy Core next door follows reserve / emergency (#55). */
    private void faces(ServerLevel sl) {
        long budgetIn = rate(), budgetOut = rate();
        for (Direction d : Direction.values()) {
            int f = faces[d.ordinal()];
            if (f == RiftLogic.FACE_OFF) continue;
            BlockPos np = worldPosition.relative(d);
            if (!sl.isLoaded(np)) continue;
            BlockEntity be = sl.getBlockEntity(np);
            if (be == null || be instanceof RiftCrystalTile || be instanceof TileCrystalBase) continue;
            long[] core = coreOf(be);
            if (f == RiftLogic.FACE_PULL && (mode != RiftLogic.MODE_OUT || isVoid()) && budgetIn > 0) {
                if (core != null && !RiftLogic.coreMayGive(reservePct, core[0], core[1])) continue;
                long room = mode == RiftLogic.MODE_BOTH ? cap() - stored() : cap() - stored();
                long want = Math.min(budgetIn, room);
                if (want <= 0) continue;
                long got = EnergyUtils.extractEnergy(be, want, d.getOpposite(), false);
                if (got > 0) {
                    opStorage.modifyEnergyStored(got);
                    budgetIn -= got;
                    secFaceIn += got;
                }
            } else if (f == RiftLogic.FACE_PUSH && mode != RiftLogic.MODE_IN && !isVoid() && budgetOut > 0) {
                if (core != null && !RiftLogic.coreMayTake(emergencyPct, core[0], core[1])) continue;
                long give = Math.min(budgetOut, stored());
                if (give <= 0) continue;
                long sent = EnergyUtils.insertEnergy(be, give, d.getOpposite(), false);
                if (sent > 0) {
                    opStorage.modifyEnergyStored(-sent);
                    budgetOut -= sent;
                    secFaceOut += sent;
                }
            }
        }
    }

    /**
     * #53: slot 0 charges an item from the channel (not on an Input-only crystal), slot 1 feeds a battery into it (not on
     * an Output-only crystal), each up to this crystal's rate per tick. Called every tick while online.
     */
    void itemSlots() {
        if (++slotTimer >= 20) {
            slotTimer = 0;
            lastSlotIn = slotIn;
            lastSlotOut = slotOut;
            slotIn = slotOut = 0;
        }
        if (channel == null || level == null) return;
        var access = new dev.restjack.draconicascension.rift.api.RiftApi.Access(owner == null ? new UUID(0, 0) : owner, level.dimension(),
                worldPosition, dev.restjack.draconicascension.rift.api.RiftApi.Purpose.BLOCK, tier(), upgrade());
        long got = mode == RiftLogic.MODE_IN ? 0
                : dev.restjack.draconicascension.riftcharge.RiftItemSlots.charge(slots.getItem(0), channel, access, rate());
        long fed;
        if (mode == RiftLogic.MODE_OUT) fed = 0;
        else if (RiftConfig.slotDirect()) fed = dev.restjack.draconicascension.riftcharge.RiftItemSlots.discharge(slots.getItem(1), channel, access, rate());
        else // audit #9: into this crystal's own buffer, so the engine sends it like the Input (tier reach, fees)
            fed = riftInsert(dev.restjack.draconicascension.riftcharge.RiftItemSlots.dischargeLocal(slots.getItem(1), Math.min(rate(), cap() - stored())));
        slotOut += got;
        slotIn += fed;
        if (got > 0 || fed > 0) slots.setChanged(); // components changed in place: save + resync
    }

    /** Screen state of the #53 slots: items, last second's flow, and why a slot is idle. */
    public com.google.gson.JsonObject slotState() {
        var o = new com.google.gson.JsonObject();
        o.add("items", slots.json());
        o.addProperty("in", lastSlotIn);
        o.addProperty("out", lastSlotOut);
        o.addProperty("mode", mode);
        o.addProperty("ch", channel != null);
        o.addProperty("on", online);
        o.addProperty("rate", rate());
        return o;
    }

    /** Slot items read before the level (and its registries) were there; parsed in onLoad. */
    private net.minecraft.nbt.ListTag pendingSlots;

    private void loadSlots() {
        var items = pendingSlots;
        pendingSlots = null;
        if (items == null || level == null) return;
        var ops = level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        for (int i = 0; i < 2 && i < items.size(); i++) {
            var e = items.getCompoundOrEmpty(i).get("s");
            slots.setItem(i, e == null ? net.minecraft.world.item.ItemStack.EMPTY
                    : net.minecraft.world.item.ItemStack.CODEC.parse(ops, e).result().orElse(net.minecraft.world.item.ItemStack.EMPTY));
        }
    }

    public dev.restjack.draconicascension.riftcharge.RiftSlotContainer slots() {
        return slots;
    }

    /** {stored, max} of the Draconic Energy Core behind this block (the core or one of its pylons), or null. */
    static long[] coreOf(BlockEntity be) {
        TileEnergyCore core = be instanceof TileEnergyCore c ? c : be instanceof TileEnergyPylon p && p.coreOffset.notNull() ? p.getCore() : null;
        if (core == null) return null;
        return new long[]{core.energy.getOPStored(), core.energy.getMaxOPStored()};
    }

    /** The core next to this crystal, for the screen: {stored, max} or null. */
    public long[] nearCore() {
        if (level == null) return null;
        for (Direction d : Direction.values()) {
            BlockPos np = worldPosition.relative(d);
            if (!level.isLoaded(np)) continue;
            long[] c = coreOf(level.getBlockEntity(np));
            if (c != null) return c;
        }
        return null;
    }

    private void second(ServerLevel sl) {
        RiftEngine eng = RiftEngine.INSTANCE;
        RiftChannel ch = eng.channel(channel);
        signal = sl.hasNeighborSignal(worldPosition);
        if (oldWirelessGave) {
            oldWirelessGave = false;
            sl.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
        boolean was = online;
        String why;
        RiftChannel.Member m = ch == null ? null : ch.members.get(RiftChannel.key(sl.dimension().identifier().toString(), worldPosition.asLong()));
        if (channel == null) why = "no_channel";
        else if (ch == null) why = "channel_gone";
        else if (!access(ch)) why = "no_access";
        else if (m != null && !m.enabled) why = "disabled";
        else if (!RiftLogic.redstoneAllows(redstone, signal)) why = "redstone";
        else why = null;
        online = why == null;
        if (RiftLogic.claimCheckDue(claimCheck++) && online) forbidden = networkForbidden();
        if (online && forbidden) why = "forbidden";
        status = why != null ? why : engineNote.isEmpty() ? "running" : engineNote;
        if (isVoid()) status = why == null || why.equals("no_channel") && voidLocal() ? "void" : why;
        if (ch != null && m == null && channel != null) RiftMembers.join(this, sl, null); // the member list lost it (data reset): add it back
        if (ch != null && m != null) {
            m.lastSeen = sl.getGameTime();
            m.mode = mode;
        }
        if (was != online && ch != null) {
            if (online) eng.cameOnline(ch, sl, worldPosition);
            else eng.wentOffline(ch, sl, worldPosition);
        }
        boolean wanted = isSink() && want() > 0 && cap() - stored() > cap() / 2;
        dry = wanted && secGot == 0 && secFaceIn == 0 ? dry + 1 : 0;
        lastSent = secSent / 20;
        lastGot = secGot / 20;
        faceIn = secFaceIn / 20;
        faceOut = secFaceOut / 20;
        secSent = secGot = secFaceIn = secFaceOut = 0;
        chunkLoad(sl);
        // client look: colour, icon, flow level (eight steps), peers for link beams
        int col = ch == null ? 0x707080 : ch.colour, ic = ch == null ? 0 : ch.icon;
        // Trickles (a Draconic network rebalancing a few OP, a full buffer topping up) don't count as flow: below 1% of
        // the rate (min 1k OP/t) the sky beam stays off, so it really goes away when the crystal is idle.
        long flow = Math.max(lastSent, lastGot);
        int fl = online && flow >= Math.max(1_000, rate() / 100) ? (int) Math.min(8, Math.ceil(8.0 * flow / Math.max(1, rate()))) : 0;
        if (isVoid()) fl = (online || voidLocal()) && voidAvg() >= 1_000 ? RiftLogic.clamp((int) Math.ceil(8 * Math.log10(voidAvg()) / 12), 1, 8) : 0;
        List<BlockPos> pe = peers(sl, ch);
        // the Draconic HUD reads the client copy: send status + flow when what it shows changed
        String hud = status + "|" + NumberFormat.shortNum(lastSent + faceIn) + "|" + NumberFormat.shortNum(lastGot + faceOut);
        boolean hudChanged = !hud.equals(lastHud);
        lastHud = hud;
        if (col != colour || ic != icon || fl != flowLevel || !pe.equals(peers) || was != online || hudChanged) {
            colour = col;
            icon = ic;
            flowLevel = fl;
            peers.clear();
            peers.addAll(pe);
            updateBlock();
        }
        level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        setChanged();
    }

    /** Same-channel members within 48 blocks: the link beams (#61) run to them. Only the lower position draws a pair. */
    private List<BlockPos> peers(ServerLevel sl, RiftChannel ch) {
        List<BlockPos> out = new ArrayList<>();
        if (ch == null || !online) return out;
        for (RiftNode n : RiftEngine.INSTANCE.loaded(ch.id)) {
            var t = n.riftTile();
            if (t == this || t.getLevel() != sl || !n.riftOnline()) continue;
            if (t.getBlockPos().distSqr(worldPosition) > 48 * 48 || t.getBlockPos().asLong() < worldPosition.asLong()) continue;
            out.add(t.getBlockPos().subtract(worldPosition));
            if (out.size() >= 8) break;
        }
        return out;
    }

    private boolean access(RiftChannel ch) {
        RiftLogic.Role r = RiftEngine.INSTANCE.role(ch, owner);
        return switch (mode) {
            case RiftLogic.MODE_IN -> r.send;
            case RiftLogic.MODE_OUT -> r.receive;
            default -> r.send && r.receive;
        };
    }

    /** #56: keep this chunk loaded for OP (free when a Ward Crystal already holds it). */
    private void chunkLoad(ServerLevel sl) {
        boolean want = loadChunk && tu().chunkLoading() && channel != null;
        if (want && !RiftTickets.wardHolds(sl, worldPosition)) {
            long pay = tu().chunkLoadCost() * 20;
            if (!RiftTickets.claim(owner, sl, worldPosition)) want = false; // over the owner's chunk cap (audit #10)
            else if (tier() != RiftLogic.CREATIVE && stored() < pay) want = false;
            else if (tier() != RiftLogic.CREATIVE) opStorage.modifyEnergyStored(-pay);
        }
        if (!want || RiftTickets.wardHolds(sl, worldPosition)) RiftTickets.release(sl, worldPosition);
        if (want != loadedChunk) {
            loadedChunk = want;
            RiftTickets.set(sl, worldPosition, want);
        }
    }

    /** The buffer holds a second of the chunk-loading cost (audit L20). */
    public boolean canChunkLoad() {
        return RiftLogic.canChunkLoad(tier(), cap(), tu().chunkLoadCost());
    }

    public long chunkLoadSecond() {
        return tu().chunkLoadCost() * 20;
    }

    public long bufferOP() {
        return cap();
    }

    public boolean chunkLoaded() {
        return loadedChunk;
    }

    public void surge(ServerPlayer p) {
        surge = tu().surgeSeconds() * 20;
        surgeCooldown = tu().surgeCooldown() * 20;
        resize();
    }

    public boolean canSurge() {
        return RiftLogic.canSurge(surge, surgeCooldown);
    }

    public int surgeLeft() { return RiftLogic.secondsLeft(surge); }
    public int surgeCooldown() { return RiftLogic.secondsLeft(surgeCooldown); }

    // ------------------------------------------------------------------ lifecycle

    private ServerPlayer placer;

    @Override
    public void onTilePlaced(BlockPlaceContext context, BlockState state) {
        super.onTilePlaced(context, state);
        if (context.getPlayer() != null) {
            owner = context.getPlayer().getUUID();
            ownerName = context.getPlayer().getGameProfile().name();
            if (context.getPlayer() instanceof ServerPlayer sp) placer = sp;
        }
        resize();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        loadSlots();
        resize();
        if (level instanceof ServerLevel && channel != null) RiftEngine.INSTANCE.index(this, channel);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        unloaded();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        unloaded();
    }

    private void unloaded() {
        if (level != null && level.isClientSide()) clientGone.accept(this);
        if (!(level instanceof ServerLevel sl)) return;
        RiftTickets.release(sl, worldPosition); // no longer counts toward the owner's chunk cap
        RiftChannel ch = RiftEngine.INSTANCE.channel(channel);
        RiftEngine.INSTANCE.unindex(this);
        if (online && ch != null && !broken) RiftEngine.INSTANCE.wentOffline(ch, sl, worldPosition); // a break is not "offline" (audit L24)
        online = false;
    }

    /** Set by {@link #onBroken}, which runs before the removal's {@link #unloaded}. */
    private boolean broken;

    /** Removed by anything (player, explosion, /setblock, machines; not chunk unload): see {@link #onBroken} (audit #8). */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        onBroken();
        super.preRemoveSideEffects(pos, state);
    }

    /** Broken (not unloaded): leave the channel's member list, give back the chunk ticket. */
    void onBroken() {
        if (!(level instanceof ServerLevel sl)) return;
        broken = true;
        net.minecraft.world.Containers.dropContents(sl, worldPosition, slots);
        RiftMembers.leave(this, sl, null);
        RiftTickets.set(sl, worldPosition, false);
    }

    // ------------------------------------------------------------------ channel membership

    /** Join a channel (null = leave). Permission was checked by the caller. */
    public void setChannel(UUID id, ServerPlayer actor) {
        if (!(level instanceof ServerLevel sl)) return;
        if (channel != null && !channel.equals(id)) RiftMembers.leave(this, sl, actor);
        channel = id;
        if (id != null) RiftMembers.join(this, sl, actor);
        online = false;
        timer = 19;
        claimCheck = 0; // check claims on the next second
        changed();
    }

    public UUID channel() { return channel; }
    public String status() { return status; }
    public boolean online() { return online; }
    public String ownerName() { return ownerName; }
    public UUID owner() { return owner; }

    @Override
    public void riftClaim(net.minecraft.server.level.ServerPlayer p) {
        owner = p.getUUID();
        ownerName = p.getGameProfile().name();
        setChanged();
    }
    public int mode() { return mode; }
    public int face(int i) { return faces[i]; }
    public long rateLimit() { return rateLimit; }
    public int redstone() { return redstone; }
    public int cmpMode() { return cmpMode; }
    public boolean loadChunkOn() { return loadChunk; }
    public boolean upgrade() { return upgrade; }
    public boolean beam() { return beam; }
    public int reservePct() { return reservePct; }
    public int emergencyPct() { return emergencyPct; }
    public long lastSent() { return lastSent; }
    public long lastGot() { return lastGot; }
    public long faceIn() { return faceIn; }
    public long faceOut() { return faceOut; }
    public boolean signal() { return signal; }
    public boolean forbidden() { return forbidden; }
    public long storedOP() { return stored(); }
    public long capOP() { return cap(); }
    public int colour() { return colour; }
    public int icon() { return icon; }
    public int flowLevel() { return flowLevel; }
    public List<BlockPos> peers() { return peers; }

    public void setMode(int v) { if (isVoid()) return; mode = RiftLogic.clamp(v, 0, 2); resize(); changed(); }
    public void setFace(int i, int v) { faces[RiftLogic.clamp(i, 0, 5)] = RiftLogic.clamp(v, 0, 2); changed(); }
    public void setRateLimit(long v) { rateLimit = RiftLogic.clamp(v, 0, tu().rate(tier())); resize(); changed(); }
    public void setPriority(int v) { priority = RiftLogic.clamp(v, -99, 99); changed(); }
    public void setOverflow(boolean v) { overflow = v; changed(); }
    public void setRedstone(int v) { redstone = RedstoneControl.STANDARD.load(v); changed(); }
    public void setCmpMode(int v) { cmpMode = Math.floorMod(v, 2); changed(); }
    public void setLoadChunk(boolean v) { loadChunk = v; changed(); }
    public void setBeam(boolean v) { beam = v; changed(); }
    public void setReserve(int v) { reservePct = RiftLogic.clamp(v, 0, 100); changed(); }
    public void setEmergency(int v) { emergencyPct = RiftLogic.clamp(v, 0, 100); changed(); }
    public void setUpgrade(boolean v) { upgrade = v; changed(); }
    public int priorityValue() { return priority; }
    public boolean overflowOn() { return overflow; }

    private void changed() {
        updateBlock();
        setChanged();
    }

    // ------------------------------------------------------------------ settings that travel (#20)

    public CompoundTag settingsTag() {
        CompoundTag t = new CompoundTag();
        if (channel != null) t.putString("ch", channel.toString());
        t.putInt("mode", mode);
        t.putIntArray("faces", faces.clone());
        t.putLong("rate", rateLimit);
        t.putInt("prio", priority);
        t.putBoolean("over", overflow);
        t.putInt("red", redstone);
        t.putInt("cmp", cmpMode);
        t.putBoolean("load", loadChunk);
        t.putBoolean("up", upgrade);
        t.putBoolean("beam", beam);
        t.putInt("res", reservePct);
        t.putInt("emg", emergencyPct);
        t.putInt("tier", tier());
        if (tier() == RiftLogic.CREATIVE) t.putBoolean(RiftLogic.VOID_KEY, voidMode);
        if (voidCap > 0) t.putLong("vcap", voidCap);
        return t;
    }

    private boolean isDefault() {
        return channel == null && mode == RiftLogic.MODE_IN && java.util.Arrays.stream(faces).allMatch(f -> f == 0) && rateLimit == 0 && priority == 0
                && !overflow && redstone == 0 && cmpMode == 0 && !loadChunk && !upgrade && beam && reservePct == 0 && emergencyPct == 100 && !voidMode && voidCap == 0;
    }

    /** Apply saved settings; the channel (and the installed upgrade) only when {@code withChannel}. */
    public void applySettings(CompoundTag t, boolean withChannel) {
        mode = RiftLogic.clamp(t.getIntOr("mode", mode), 0, 2);
        int[] f = t.getIntArray("faces").orElse(new int[6]);
        for (int i = 0; i < 6 && i < f.length; i++) faces[i] = RiftLogic.clamp(f[i], 0, 2);
        rateLimit = RiftLogic.clamp(t.getLongOr("rate", 0), 0, tu().rate(tier()));
        priority = RiftLogic.clamp(t.getIntOr("prio", 0), -99, 99);
        overflow = t.getBooleanOr("over", false);
        redstone = RedstoneControl.STANDARD.load(t.getIntOr("red", 0));
        cmpMode = RiftLogic.clamp(t.getIntOr("cmp", 0), 0, 1);
        loadChunk = t.getBooleanOr("load", false);
        beam = t.getBooleanOr("beam", true);
        reservePct = RiftLogic.clamp(t.getIntOr("res", 0), 0, 100);
        emergencyPct = RiftLogic.clamp(t.getIntOr("emg", 100), 0, 100);
        if (withChannel) upgrade = t.getBooleanOr("up", false);
        voidCap = Math.max(0, t.getLongOr("vcap", 0));
        // Source / Void (#128) travels with the settings; an item or clipboard from before #128 has no switch: keep the mode
        if (tier() == RiftLogic.CREATIVE && t.contains(RiftLogic.VOID_KEY)) voidMode = t.getBooleanOr(RiftLogic.VOID_KEY, false);
        if (isVoid()) mode = RiftLogic.MODE_OUT;
        resize();
        changed();
    }

    public void resetSettings() {
        mode = RiftLogic.MODE_IN;
        java.util.Arrays.fill(faces, 0);
        rateLimit = 0;
        priority = 0;
        overflow = false;
        redstone = 0;
        cmpMode = 0;
        loadChunk = false;
        beam = true;
        reservePct = 0;
        emergencyPct = 100;
        voidCap = 0;
        if (isVoid()) {
            mode = RiftLogic.MODE_OUT;
            java.util.Arrays.fill(faces, RiftLogic.FACE_PULL);
        }
        resize();
        changed();
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!isDefault()) components.set(RiftContent.SETTINGS.get(), CustomData.of(settingsTag()));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(RiftContent.SETTINGS.get());
        ServerPlayer p = placer;
        placer = null;
        if (d == null || !(level instanceof ServerLevel)) return;
        CompoundTag t = d.copyTag();
        applySettings(t, true);
        UUID ch = RiftChannel.uuid(t.getStringOr("ch", ""));
        RiftChannel c = RiftEngine.INSTANCE.channel(ch);
        if (c != null && p != null && RiftMembers.mayJoin(p, c, mode)) {
            setChannel(ch, p);
            p.sendSystemMessage(Component.translatable("msg.draconicascension.rift.restored", c.name).withStyle(ChatFormatting.LIGHT_PURPLE));
        } else if (p != null) p.sendSystemMessage(Component.translatable("msg.draconicascension.rift.restored_no_channel").withStyle(ChatFormatting.GOLD));
    }

    // ------------------------------------------------------------------ interaction, HUD, comparator

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
            if (player instanceof ServerPlayer sp && hand == InteractionHand.MAIN_HAND) {
                if (!RiftUi.canEdit(this, sp)) sp.sendOverlayMessage(dev.restjack.draconicascension.team.TeamAccess.blocked(ownerName)); // issue #14
                else {
                    resetSettings();
                    sp.sendOverlayMessage(Component.translatable("msg.draconicascension.rift.reset").withStyle(ChatFormatting.LIGHT_PURPLE));
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (player.getMainHandItem().getItem() instanceof RiftItems.Upgrade) return InteractionResult.PASS;
        if (level.isClientSide() && hand == InteractionHand.MAIN_HAND) RiftContent.openScreen.accept(worldPosition);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void addDisplayData(List<Component> displayList) {
        displayList.add(Component.translatable("hud.draconicascension.rift.status." + status).withStyle(online ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.RED));
        displayList.add(Component.translatable("ui.draconicascension.flow", NumberFormat.shortNum(lastSent + faceIn), NumberFormat.shortNum(lastGot + faceOut))
                .withStyle(ChatFormatting.GRAY));
    }

    public int comparator() {
        if (isVoid()) return RiftLogic.voidComparator(voidLast, voidCap);
        return cmpMode == RiftLogic.CMP_FLOW ? RiftLogic.comparator(Math.max(lastSent, lastGot), rate()) : RiftLogic.comparator(stored(), cap());
    }

    // ------------------------------------------------------------------ save / sync

    @Override
    public boolean saveToItem() {
        return false;
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.put("rc_set", settingsTag());
        if (owner != null) tag.putString("rc_owner", owner.toString());
        tag.putString("rc_owner_name", ownerName);
        tag.putInt("rc_surge", surge);
        tag.putInt("rc_cd", surgeCooldown);
        tag.putBoolean("rc_on", online);
        tag.putString("rc_st", status);
        tag.putLong("rc_ls", lastSent);
        tag.putLong("rc_lg", lastGot);
        tag.putLong("rc_fi", faceIn);
        tag.putLong("rc_fo", faceOut);
        tag.putBoolean("rc_lc", loadedChunk);
        if (isVoid()) {
            tag.putLong(RiftLogic.OLD_VOID_TOTAL, voidTotal);
            tag.putLong("rv_peak", voidPeak);
            tag.putLong("rv_last", voidLast);
        }
        net.minecraft.nbt.ListTag items = new net.minecraft.nbt.ListTag();
        var ops = level == null ? null : level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        for (int i = 0; i < 2 && ops != null; i++) {
            var st = slots.getItem(i);
            CompoundTag e = new CompoundTag();
            if (!st.isEmpty()) net.minecraft.world.item.ItemStack.CODEC.encodeStart(ops, st).result().ifPresent(t -> e.put("s", t));
            items.add(e);
        }
        if (pendingSlots != null) tag.put("rc_slots", pendingSlots);
        else if (ops != null) tag.put("rc_slots", items);
        tag.putInt("rc_col", colour);
        tag.putInt("rc_icon", icon);
        tag.putInt("rc_flow", flowLevel);
        long[] pe = new long[peers.size()];
        for (int i = 0; i < pe.length; i++) pe[i] = peers.get(i).asLong();
        tag.putLongArray("rc_peers", pe);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        CompoundTag s = tag.getCompoundOrEmpty("rc_set");
        UUID oldChannel = channel;
        if (!s.isEmpty()) {
            channel = RiftChannel.uuid(s.getStringOr("ch", ""));
            applyFields(s, tag.contains(RiftLogic.OLD_VOID_TOTAL));
            // #90: wireless redstone is gone; an old Send / Give loads as Off (its key is read only here, never written)
            if (RiftLogic.oldWirelessGave(s.getIntOr(RiftLogic.OLD_WIRELESS_KEY, RiftLogic.OLD_WIRELESS_OFF))) oldWirelessGave = true;
        }
        UUID o = RiftChannel.uuid(tag.getStringOr("rc_owner", ""));
        if (o != null) owner = o;
        ownerName = tag.getStringOr("rc_owner_name", ownerName);
        surge = tag.getIntOr("rc_surge", 0);
        surgeCooldown = tag.getIntOr("rc_cd", 0);
        online = tag.getBooleanOr("rc_on", online);
        if (level != null && level.isClientSide()) {
            status = tag.getStringOr("rc_st", status);
            lastSent = tag.getLongOr("rc_ls", lastSent);
            lastGot = tag.getLongOr("rc_lg", lastGot);
            faceIn = tag.getLongOr("rc_fi", faceIn);
            faceOut = tag.getLongOr("rc_fo", faceOut);
        }
        loadedChunk = tag.getBooleanOr("rc_lc", loadedChunk);
        voidTotal = tag.getLongOr(RiftLogic.OLD_VOID_TOTAL, voidTotal);
        voidPeak = tag.getLongOr("rv_peak", voidPeak);
        voidLast = tag.getLongOr("rv_last", voidLast);
        if (tag.contains("rc_slots")) {
            pendingSlots = tag.getListOrEmpty("rc_slots");
            if (level != null) loadSlots();
        }
        colour = tag.getIntOr("rc_col", colour);
        icon = tag.getIntOr("rc_icon", icon);
        flowLevel = tag.getIntOr("rc_flow", flowLevel);
        peers.clear();
        for (long l : tag.getLongArray("rc_peers").orElse(new long[0])) peers.add(BlockPos.of(l));
        resize();
        if (level instanceof ServerLevel && !isRemoved() && channel != null && !channel.equals(oldChannel)) RiftEngine.INSTANCE.index(this, channel);
    }

    /** {@code voidTotals}: the save has the void's totals, which only a Creative Rift Void Crystal wrote before #128. */
    private void applyFields(CompoundTag t, boolean voidTotals) {
        mode = RiftLogic.clamp(t.getIntOr("mode", mode), 0, 2);
        int[] f = t.getIntArray("faces").orElse(new int[6]);
        for (int i = 0; i < 6 && i < f.length; i++) faces[i] = RiftLogic.clamp(f[i], 0, 2);
        rateLimit = Math.max(0, t.getLongOr("rate", 0));
        priority = t.getIntOr("prio", 0);
        overflow = t.getBooleanOr("over", false);
        redstone = RedstoneControl.STANDARD.load(t.getIntOr("red", 0));
        cmpMode = RiftLogic.clamp(t.getIntOr("cmp", 0), 0, 1);
        loadChunk = t.getBooleanOr("load", false);
        upgrade = t.getBooleanOr("up", false);
        beam = t.getBooleanOr("beam", true);
        reservePct = RiftLogic.clamp(t.getIntOr("res", 0), 0, 100);
        emergencyPct = RiftLogic.clamp(t.getIntOr("emg", 100), 0, 100);
        voidCap = Math.max(0, t.getLongOr("vcap", 0));
        // #128: an old Creative Rift Void Crystal loads (its block id is now an alias) as a Creative Rift Crystal in Void mode
        voidMode = tier() == RiftLogic.CREATIVE && RiftLogic.loadsAsVoid(t.contains(RiftLogic.VOID_KEY), t.getBooleanOr(RiftLogic.VOID_KEY, false), voidTotals);
        if (isVoid()) mode = RiftLogic.MODE_OUT;
    }

    /** Capability for cables (#11): only on push / pull faces; null side (internal) always. */
    public IOPStorage cap(Direction side) {
        if (side == null) return opStorage;
        return faces[side.ordinal()] == RiftLogic.FACE_OFF ? null : opStorage;
    }
}
