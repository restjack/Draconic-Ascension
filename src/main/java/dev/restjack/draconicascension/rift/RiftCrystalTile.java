package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.ui.Feedback;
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
 * like a relay (#16, Crystal Binder), works its six faces (push / pull / off, #11), and the {@link RiftEngine} moves its
 * buffer to and from the channel once a tick. Settings travel with the item (#20). #95 removed its item slots (the Rift
 * Charger does that), its chat alerts and its Energy Core limits: a core next to it is just another block on a side.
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
    private UUID owner;
    private String ownerName = "";

    // run state
    private int surge, surgeCooldown;
    private boolean online, forbidden, signal, loadedChunk;
    /** Loaded from a save where this crystal gave out a channel signal (wireless redstone, removed in #90): tell the neighbours once that it stopped. */
    private boolean oldWirelessGave;
    private String status = "no_channel", engineNote = "", lastHud = "";
    private long tickSent, tickGot, secSent, secGot, lastSent, lastGot, faceIn, faceOut, secFaceIn, secFaceOut;
    private int dry;
    /** #426: the once-a-second work, phased by position so a channel full of crystals does not run it on one tick. */
    private final dev.restjack.draconicascension.SecondClock clock;
    /** #267: what {@link #second} last marked for saving, and the comparator value it last told the neighbours (not saved). */
    private long[] lastSaved;
    private int lastComparator = -1;
    /** M4: seconds since load (not saved, so the first second after a load always checks claims and wards). */
    private int claimCheck;
    /**
     * #95: the item slots (#53: charge, battery) are gone; Rift Chargers do that. Items an old save had in them, kept
     * as saved until the first server tick, then dropped on the block ({@link #retireOldSlots}). Never written again.
     */
    private net.minecraft.nbt.ListTag oldSlots;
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

    /**
     * #462: what the Draconic HUD and the status glow read on the client: the four flow numbers and the status
     * ("sent|got|faceIn|faceOut|status"). Sent alone (about 50 bytes) when only it changed; before, the whole block
     * entity went (about 600 bytes). Not saved.
     */
    private final com.brandon3055.brandonscore.lib.datamanager.ManagedString hudSync = register(new com.brandon3055.brandonscore.lib.datamanager.ManagedString(
            "hud", "", com.brandon3055.brandonscore.lib.datamanager.DataFlags.SYNC_TILE, com.brandon3055.brandonscore.lib.datamanager.DataFlags.DONT_DIRTY));

    /** Set by the client: the beams (RiftBeamFX) every client tick, and forgetting them when the tile goes. */
    public static java.util.function.Consumer<RiftCrystalTile> clientTick = t -> {}, clientGone = t -> {};

    public RiftCrystalTile(BlockPos pos, BlockState state) {
        super(RiftContent.CRYSTAL_TILE.get(), techOf(state), pos, state);
        clock = new dev.restjack.draconicascension.SecondClock(pos.hashCode());
        resize();
        hudSync.addValueListener(this::readHud);
    }

    /** #462: the client takes the HUD values from {@link #hudSync}. */
    private void readHud(String v) {
        if (level == null || !level.isClientSide()) return;
        String[] p = v.split("\\|", 5);
        if (p.length != 5) return;
        try {
            long ls = Long.parseLong(p[0]), lg = Long.parseLong(p[1]), fi = Long.parseLong(p[2]), fo = Long.parseLong(p[3]);
            lastSent = ls;
            lastGot = lg;
            faceIn = fi;
            faceOut = fo;
            status = p[4];
        } catch (NumberFormatException ignored) {
        }
    }

    /** #462: the HUD value as sent (tests). */
    public String hudSync() {
        return hudSync.get();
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
        // also runs at the end of readExtraNBT: a buffer saved above a lowered bufferTicks is clamped on load (#165, #167)
        dev.restjack.draconicascension.EnergyStores.clampToCapacity(opStorage);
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

    // ------------------------------------------------------------------ #302: voids share a relay

    /**
     * #302: what a void shows Draconic's balance loop. Its real buffer (Unlimited: Long.MAX_VALUE / 4, emptied every
     * tick) always looked empty, so the first void in a relay's link order took the relay's whole buffer each tick and
     * the others got nothing. Now it shows a buffer sized so that DE's pass sends it its share (see {@link #deIntake}):
     * 0 stored of {@link RiftLogic#deCapacityFor}, or 1 of 1 (full) when it takes nothing more. Server only; the real
     * buffer ({@link #bufferStored}) is unchanged and still what the void destroys.
     */
    @Override
    public long getEnergyStored() {
        if (!deView()) return super.getEnergyStored();
        return deIntake() > 0 ? 0 : 1;
    }

    @Override
    public long getMaxEnergyStored() {
        if (!deView()) return super.getMaxEnergyStored();
        return RiftLogic.deCapacityFor(deIntake());
    }

    private boolean deView() {
        return isVoid() && level instanceof ServerLevel;
    }

    /** The real buffer, for readers that are not DE's balance loop (Network Map). */
    public long bufferStored() { return stored(); }
    public long bufferCapacity() { return cap(); }

    /** #302: how much more this void takes this tick (its intake limit left; Unlimited: practically all). */
    public long voidRoom() {
        return isVoid() ? RiftLogic.voidAccept(voidCap, stored(), Long.MAX_VALUE) : 0;
    }

    /** A void that takes Draconic power right now (on, and room left under its limit). */
    private boolean voidOpen() {
        return isVoid() && balanceMode() == 0 && voidRoom() > 0;
    }

    private long deTick = Long.MIN_VALUE, deKey, deLast;

    /**
     * #302: the void's share this pass. For each crystal linked to it (the sender is one of them; DE does not say which),
     * what that crystal holds split over the open voids from this one to the end of its link order, the order DE's
     * pass walks; the largest of those, within the void's room. So 4 voids on a relay take 1/4, 1/3, 1/2 and all of
     * what is left: equal shares, the relay emptied as before. Kept for the rest of a pass (same tick, same numbers).
     */
    private long deIntake() {
        if (balanceMode() != 0) return 0;
        long room = voidRoom();
        if (room <= 0) return 0;
        List<ICrystalLink> from = new ArrayList<>();
        long key = room;
        for (BlockPos p : getLinks()) {
            if (!LoadedLookup.isLoaded(level, p) || !(LoadedLookup.blockEntity(level, p) instanceof ICrystalLink c)) continue;
            if (c instanceof RiftCrystalTile r && r.isVoid()) continue;
            long have = c.getEnergyStored();
            if (have <= 0) continue;
            from.add(c);
            key = key * 31 + have;
        }
        long now = level.getGameTime();
        if (now == deTick && key == deKey) return deLast;
        long best = 0;
        for (ICrystalLink c : from) best = Math.max(best, RiftLogic.voidShare(c.getEnergyStored(), openVoidsFrom(c.getLinks())));
        deTick = now;
        deKey = key;
        deLast = Math.min(room, best);
        return deLast;
    }

    /** Open voids in {@code links} from this one to the end (this one counts), at least 1. */
    private int openVoidsFrom(List<BlockPos> links) {
        int me = links.indexOf(worldPosition);
        if (me < 0) return 1;
        int n = 0;
        for (int i = me; i < links.size(); i++) {
            BlockPos p = links.get(i);
            if (LoadedLookup.isLoaded(level, p) && LoadedLookup.blockEntity(level, p) instanceof RiftCrystalTile r && r.voidOpen()) n++;
        }
        return Math.max(1, n);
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
        topUp();
        if (oldSlots != null) retireOldSlots();
        if (online || voidLocal()) faces(sl);
        if (clock.tick()) second(sl);
        topUp(); // #310: refills after its Push sides took their share too, so no one sees it short until the next tick
    }

    /** A Creative source (not an output) makes its power: the buffer is full. */
    private void topUp() {
        if (tier() == RiftLogic.CREATIVE && mode != RiftLogic.MODE_OUT) opStorage.modifyEnergyStored(cap() - stored());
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

    /** Push / pull on each face (#11), within the rate. An Energy Core next door is filled and drawn freely (#95). */
    private void faces(ServerLevel sl) {
        long budgetIn = rate(), budgetOut = rate();
        for (Direction d : Direction.values()) {
            int f = faces[d.ordinal()];
            if (f == RiftLogic.FACE_OFF) continue;
            BlockPos np = worldPosition.relative(d);
            if (!sl.isLoaded(np)) continue;
            BlockEntity be = sl.getBlockEntity(np);
            if (be == null || be instanceof RiftCrystalTile || be instanceof TileCrystalBase) continue;
            if (f == RiftLogic.FACE_PULL && (mode != RiftLogic.MODE_OUT || isVoid()) && budgetIn > 0) {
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
     * #95: items from the old charge / battery slots drop on the block (Migrations, #145): the crystal has no slots
     * left to move them into. Runs on the first server tick, when the level's registries can read the stacks.
     */
    public void retireOldSlots() {
        var items = oldSlots;
        if (items == null || !(level instanceof ServerLevel)) return;
        oldSlots = null;
        var ops = level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        List<net.minecraft.world.item.ItemStack> stacks = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            var e = items.getCompoundOrEmpty(i).get("s");
            if (e != null) net.minecraft.world.item.ItemStack.CODEC.parse(ops, e).result().ifPresent(stacks::add);
        }
        dev.restjack.draconicascension.LoadMigrations.moveOrDrop(level, worldPosition, stacks, st -> st);
        setChanged();
    }

    /** True while an old save's slot items wait to drop (tests). */
    public boolean hasOldSlots() {
        return oldSlots != null;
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
        // #462: alone, a HUD change sends only the small hudSync value, not the whole block entity
        if (!hud.equals(lastHud)) hudSync.set(lastSent + "|" + lastGot + "|" + faceIn + "|" + faceOut + "|" + status);
        lastHud = hud;
        if (col != colour || ic != icon || fl != flowLevel || !pe.equals(peers) || was != online) {
            colour = col;
            icon = ic;
            flowLevel = fl;
            peers.clear();
            peers.addAll(pe);
            updateBlock();
        }
        // #267: mark the chunk for saving only when a saved run value changed, and tell comparators only when the
        // comparator value changed (setChanged did both, plus a second comparator update, every second)
        long[] now = savedRunState();
        if (!java.util.Arrays.equals(now, lastSaved)) {
            lastSaved = now;
            level.blockEntityChanged(worldPosition);
        }
        int cmp = comparator();
        if (cmp != lastComparator) {
            lastComparator = cmp;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    /** #267: the run values {@link #writeExtraNBT} saves that {@link #second} (and the ticks before it) can change. */
    private long[] savedRunState() {
        return new long[] {stored(), online ? 1 : 0, status.hashCode(), lastSent, lastGot, faceIn, faceOut, loadedChunk ? 1 : 0,
                surge, surgeCooldown, voidTotal, voidPeak, voidLast, colour, icon, flowLevel, peers.hashCode(), peers.size()};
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
        retireOldSlots(); // broken before its first tick: the old slot items still drop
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
        clock.soon(); // #426: next tick, but the phase stays (timer = 19 put every crystal bound on one tick in step)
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
        t.putInt("tier", tier());
        if (tier() == RiftLogic.CREATIVE) t.putBoolean(RiftLogic.VOID_KEY, voidMode);
        if (voidCap > 0) t.putLong("vcap", voidCap);
        return t;
    }

    private boolean isDefault() {
        return channel == null && mode == RiftLogic.MODE_IN && java.util.Arrays.stream(faces).allMatch(f -> f == 0) && rateLimit == 0 && priority == 0
                && !overflow && redstone == 0 && cmpMode == 0 && !loadChunk && !upgrade && beam && !voidMode && voidCap == 0;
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
        // #95: an old item or clipboard may still carry Reserve / Emergency ("res", "emg"): not read, not saved again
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
            Feedback.chat(p, getBlockState().getBlock().getName(), Feedback.Kind.DONE, "msg.draconicascension.rift.restored", c.name);
        } else Feedback.chat(p, getBlockState().getBlock().getName(), Feedback.Kind.NOTICE, "msg.draconicascension.rift.restored_no_channel");
    }

    // ------------------------------------------------------------------ interaction, HUD, comparator

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
            if (player instanceof ServerPlayer sp && hand == InteractionHand.MAIN_HAND) {
                if (!RiftUi.canEdit(this, sp)) Feedback.bar(sp, dev.restjack.draconicascension.team.TeamAccess.blocked(ownerName)); // issue #14
                else {
                    resetSettings();
                    Feedback.bar(sp, Feedback.Kind.DONE, "msg.draconicascension.rift.reset");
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
        if (oldSlots != null) tag.put(OLD_SLOTS_KEY, oldSlots.copy()); // saved again until they drop: nothing lost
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
        // #95: an old save's slot items wait for the first server tick, then drop (empty slots saved as {}: skipped)
        if (tag.contains(OLD_SLOTS_KEY) && hasItems(tag.getListOrEmpty(OLD_SLOTS_KEY))) oldSlots = tag.getListOrEmpty(OLD_SLOTS_KEY).copy();
        colour = tag.getIntOr("rc_col", colour);
        icon = tag.getIntOr("rc_icon", icon);
        flowLevel = tag.getIntOr("rc_flow", flowLevel);
        peers.clear();
        for (long l : tag.getLongArray("rc_peers").orElse(new long[0])) peers.add(BlockPos.of(l));
        resize();
        if (level instanceof ServerLevel && !isRemoved() && channel != null && !channel.equals(oldChannel)) RiftEngine.INSTANCE.index(this, channel);
    }

    /** Where the item slots (#53, removed in #95) were saved: a list of {"s": stack} per slot. Read only. */
    public static final String OLD_SLOTS_KEY = "rc_slots";

    private static boolean hasItems(net.minecraft.nbt.ListTag l) {
        for (int i = 0; i < l.size(); i++) if (l.getCompoundOrEmpty(i).contains("s")) return true;
        return false;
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
        // #95: the Energy Core section is gone; old "res" / "emg" keys are not read and not written again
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
