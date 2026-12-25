package dev.restjack.draconicascension.compactcore;

import dev.restjack.draconicascension.ui.RedstoneControl;
import com.brandon3055.brandonscore.api.power.IOInfo;
import com.brandon3055.brandonscore.api.power.IOPStorage;
import com.brandon3055.brandonscore.api.power.IOTrackerSelfTimed;
import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.gadget.GadgetConfig;
import dev.restjack.draconicascension.gadget.GadgetNet;
import dev.restjack.draconicascension.gadget.Gadgets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import dev.restjack.draconicascension.rift.RiftChannel;
import dev.restjack.draconicascension.rift.RiftEngine;
import dev.restjack.draconicascension.rift.RiftLogic;
import dev.restjack.draconicascension.rift.RiftMembers;
import dev.restjack.draconicascension.rift.RiftStore;
import dev.restjack.draconicascension.rift.api.RiftApi;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

/**
 * Compact Energy Core (#65): a one-block energy store. Every face is Input, Output (pushes into the block there) or Off;
 * output can follow redstone. Breaking it keeps the energy and settings on the item (like a shulker box), and the fusion
 * upgrade to the next tier carries both over. "Channel storage" (it replaced the Rift Cell) puts it on a Rift channel as
 * that channel's battery: the channel fills it with what is left over and drains it when the crystals run dry.
 */
public class CompactCoreTile extends TileBCore implements IInteractTile, com.brandon3055.brandonscore.lib.ITilePlaceListener, GadgetNet.Screen, RiftStore, dev.restjack.draconicascension.team.Owned {
    private final int tier;
    /** Creative Compact Energy Core (#181): held at half full every tick, so it always gives and always takes. */
    private final boolean creative;
    public final OPStorage energy;
    private final IOTrackerSelfTimed tracker = new IOTrackerSelfTimed(20);
    private final int[] sides = new int[6];
    private final SideHandler[] handlers = new SideHandler[6];
    private int redstone = CompactCoreLogic.RS_IGNORE;
    private boolean signal;
    private int lastComparator = -1;
    // channel storage
    private boolean storage;
    private UUID channel, owner;
    private String ownerName = "";
    private boolean online;
    private int riftTimer;

    public CompactCoreTile(BlockPos pos, BlockState state) {
        super(Gadgets.TILE_CORE.get(), pos, state);
        tier = state.getBlock() instanceof CompactCoreBlock b ? b.tier : 0;
        creative = state.getBlock() instanceof CompactCoreBlock b && b.creative;
        long rate = rate(tier);
        energy = new OPStorage(this, capacity(tier), rate, rate);
        energy.setIOTracker(tracker);
        for (int i = 0; i < 6; i++) {
            int face = i;
            handlers[i] = new SideHandler(energy, () -> sides[face]);
        }
    }

    public static long capacity(int tier) {
        return GadgetConfig.get(GadgetConfig.CORE_CAPACITY[tier]);
    }

    public static long rate(int tier) {
        return GadgetConfig.get(GadgetConfig.CORE_RATE[tier]);
    }

    public int tier() {
        return tier;
    }

    /** Creative Compact Energy Core (#181): endless storage. */
    public boolean creative() {
        return creative;
    }

    /** Creative (#181): back to half full, so the next tick can give and take a whole buffer's worth again. */
    private void refill() {
        if (creative) energy.modifyEnergyStored(energy.getMaxOPStored() / 2 - energy.getOPStored());
    }

    /** What cables see on a face; null side (Jade, The One Probe, wrenches) reads the store but moves nothing. */
    public SideHandler handler(Direction side) {
        return side == null ? new SideHandler(energy, () -> CompactCoreLogic.SIDE_OFF) : handlers[side.ordinal()];
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide()) return;
        // the config may change while running: follow it (energy above a lowered cap is kept until spent)
        long cap = capacity(tier), rate = rate(tier);
        if (energy.getMaxOPStored() != cap) energy.setCapacity(Math.max(cap, energy.getOPStored()));
        if (energy.maxReceive() != rate) energy.setMaxTransfer(rate);
        signal = level.hasNeighborSignal(worldPosition);
        refill();
        if (CompactCoreLogic.outputAllowed(redstone, signal)) push(rate);
        refill();
        if (++riftTimer >= 20) {
            riftTimer = 0;
            riftSecond();
        }
        if (onInterval(10)) {
            int c = comparator();
            if (c != lastComparator) {
                lastComparator = c;
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
                updateBlock(); // the client draws the orb from the synced energy (one of 16 steps, at most every 10 ticks)
            }
        }
    }

    private void push(long rate) {
        int outs = 0;
        for (int s : sides) if (s == CompactCoreLogic.SIDE_OUT) outs++;
        if (outs == 0) return;
        long sent = 0;
        for (Direction d : Direction.values()) {
            if (sides[d.ordinal()] != CompactCoreLogic.SIDE_OUT) continue;
            long budget = CompactCoreLogic.outBudget(rate, sent, energy.getOPStored());
            if (budget <= 0) return;
            BlockEntity be = level.getBlockEntity(worldPosition.relative(d));
            long offer = CompactCoreLogic.share(budget, outs--);
            if (be == null) continue;
            IOPStorage target = EnergyUtils.getStorage(be, d.getOpposite());
            if (target == null || !target.canReceive()) continue;
            long took = target.receiveOP(offer, false);
            if (took > 0) {
                energy.modifyEnergyStored(-took);
                sent += took;
            }
        }
    }

    public int comparator() {
        return CompactCoreLogic.comparator(energy.getOPStored(), energy.getMaxOPStored());
    }

    // ------------------------------------------------------------------ channel storage (RiftStore)

    @Override public UUID riftChannel() { return storage ? channel : null; }
    @Override public UUID riftOwner() { return owner; }
    @Override public int riftKind() { return RiftLogic.KIND_STORE; }
    @Override public int riftTier() { return tier; } // the core's tier is on the Rift scale already (#116)
    @Override public int riftMode() { return RiftLogic.MODE_BOTH; }
    @Override public boolean riftOnline() { return online; }

    @Override public long storeStored() { return energy.getOPStored(); }
    @Override public long storeRoom() { return Math.max(0, energy.getMaxOPStored() - energy.getOPStored()); }

    /** The core counts as a Rift crystal of its tier: a Drake core reaches 500 blocks and a Wyvern core 2,000, both in their dimension. */
    @Override
    public RiftLogic.End storeEnd() {
        return new RiftLogic.End(level.dimension().identifier().toString(), worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), riftTier(), false);
    }

    @Override
    public long storeExtract(long amount) {
        long t = Math.max(0, Math.min(amount, energy.getOPStored()));
        if (t > 0) energy.modifyEnergyStored(-t);
        refill();
        return t;
    }

    @Override
    public long storeInsert(long amount) {
        long t = Math.max(0, Math.min(amount, storeRoom()));
        if (t > 0) energy.modifyEnergyStored(t);
        refill();
        return t;
    }

    /** Once a second: on the channel while storage is on, the channel exists and the owner may use it. */
    private void riftSecond() {
        if (!(level instanceof ServerLevel sl)) return;
        RiftEngine eng = RiftEngine.INSTANCE;
        RiftChannel ch = eng.channel(riftChannel());
        boolean was = online;
        online = ch != null && eng.role(ch, owner).send;
        if (ch == null) return;
        RiftChannel.Member m = ch.members.get(RiftChannel.key(sl.dimension().identifier().toString(), worldPosition.asLong()));
        if (m == null) {
            if (online) RiftMembers.join(this, sl, null); // joins only while the owner's role lets it send
        } else {
            m.lastSeen = sl.getGameTime();
            if (!m.enabled) online = false;
        }
        if (was != online) {
            if (online) eng.cameOnline(ch, sl, worldPosition);
            else eng.wentOffline(ch, sl, worldPosition);
        }
    }

    /** Storage on / off and the channel: leaves the old channel, joins the new one. */
    private void setRift(boolean on, UUID ch, ServerPlayer actor) {
        if (!(level instanceof ServerLevel sl)) return;
        UUID before = riftChannel(), after = on ? ch : null;
        if (before != null && !before.equals(after)) RiftMembers.leave(this, sl, actor); // reads riftChannel() == before
        storage = on;
        channel = ch;
        if (after != null && !after.equals(before)) {
            if (actor != null && dev.restjack.draconicascension.team.TeamAccess.mayEdit(owner, actor)) { // never hands the core to someone who may not edit it
                owner = actor.getUUID();
                ownerName = actor.getGameProfile().name();
            }
            RiftMembers.join(this, sl, actor);
        } else if (after == null) RiftEngine.INSTANCE.unindex(this);
        online = false;
        riftTimer = 19;
    }

    public long inPerTick() {
        IOInfo io = energy.getIOInfo();
        return io == null ? 0 : io.currentInput();
    }

    public long outPerTick() {
        IOInfo io = energy.getIOInfo();
        return io == null ? 0 : io.currentOutput();
    }

    // ------------------------------------------------------------------ screen

    /** The placer owns the core (audit #1); a core carried as an item keeps its settings, but the new placer owns it. */
    @Override
    public void onTilePlaced(net.minecraft.world.item.context.BlockPlaceContext context, BlockState state) {
        if (context.getPlayer() != null) {
            owner = context.getPlayer().getUUID();
            ownerName = context.getPlayer().getGameProfile().name();
        }
    }

    /**
     * After the item's saved settings are on the core (CompactCoreBlock.setPlacedBy): the placer owns it, and its saved
     * channel stays only if the placer may join it. With no placing player (a machine) storage and channel are cleared.
     */
    void placedBy(@org.jetbrains.annotations.Nullable ServerPlayer p) {
        if (!(level instanceof ServerLevel)) return;
        if (p != null) {
            owner = p.getUUID();
            ownerName = p.getGameProfile().name();
        }
        if (channel == null && !storage) return;
        RiftChannel ch = channel == null ? null : RiftEngine.INSTANCE.channel(channel);
        if (p != null && (channel == null || (ch != null && RiftMembers.mayJoin(p, ch, riftMode())))) return;
        storage = false;
        channel = null;
        online = false;
        RiftEngine.INSTANCE.unindex(this);
        setChanged();
    }

    // issue #14: the shared owner model (dev.restjack.draconicascension.team)
    @Override public java.util.UUID accessOwner() { return owner; }
    @Override public String accessOwnerName() { return ownerName; }

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level.isClientSide()) Gadgets.openScreen.accept(worldPosition);
        return InteractionResult.SUCCESS;
    }

    @Override
    public JsonObject screenState(ServerPlayer viewer) {
        JsonObject o = new JsonObject();
        o.addProperty("x", worldPosition.getX());
        o.addProperty("y", worldPosition.getY());
        o.addProperty("z", worldPosition.getZ());
        o.addProperty("t", tier);
        o.addProperty("e", energy.getOPStored());
        o.addProperty("m", energy.getMaxOPStored());
        o.addProperty("rate", rate(tier));
        o.addProperty("in", inPerTick());
        o.addProperty("out", outPerTick());
        o.addProperty("red", redstone);
        o.addProperty("sig", signal);
        JsonArray s = new JsonArray(), n = new JsonArray();
        for (Direction d : Direction.values()) {
            s.add(sides[d.ordinal()]);
            BlockPos p = worldPosition.relative(d);
            BlockEntity be = level.getBlockEntity(p);
            // what is on that face: its name key, "" for nothing that holds energy
            n.add(be != null && EnergyUtils.getStorage(be, d.getOpposite()) != null ? level.getBlockState(p).getBlock().getDescriptionId() : "");
        }
        o.add("sides", s);
        o.add("near", n);
        o.addProperty("edit", dev.restjack.draconicascension.team.TeamAccess.mayEdit(owner, viewer));
        o.addProperty("store", storage);
        o.addProperty("son", online);
        o.addProperty("sowner", ownerName);
        o.addProperty("chan", channel == null ? "" : channel.toString());
        RiftApi.channels().view(channel == null ? new UUID(0, 0) : channel).ifPresent(v -> o.addProperty("chn", v.name()));
        RiftApi.channels().view(channel == null ? new UUID(0, 0) : channel).ifPresent(v -> o.addProperty("chc", v.color()));
        JsonArray list = new JsonArray();
        for (RiftApi.ChannelView v : RiftApi.channels().visibleTo(viewer)) {
            if (!RiftApi.channels().canFeed(v.id(), viewer.getUUID())) continue;
            list.add(dev.restjack.draconicascension.ui.ChannelRows.row(v)); // the shared channel list's rows (#93)
        }
        o.add("chans", list);
        return o;
    }

    private static final java.util.Set<String> ACTIONS = java.util.Set.of("side", "all", "red", "store", "chan");

    @Override public boolean knows(String a) { return ACTIONS.contains(a); }

    @Override public boolean mayChangeScreen(ServerPlayer p) { return dev.restjack.draconicascension.team.TeamAccess.mayEdit(owner, p); }

    @Override
    public void action(ServerPlayer player, JsonObject msg) {
        String a = msg.get("a").getAsString();
        if (!ACTIONS.contains(a)) return; // "get" and unknown: state only
        if (!dev.restjack.draconicascension.team.TeamAccess.mayEdit(owner, player)) return; // owner, owner's team or an op (audit #1); the screen says so
        if (owner == null) { // no owner yet (placed by a machine or an old save): the first editor claims it
            owner = player.getUUID();
            ownerName = player.getGameProfile().name();
        }
        switch (a) {
            case "side" -> {
                int i = CompactCoreLogic.clamp(msg.get("i").getAsInt(), 0, 5);
                sides[i] = CompactCoreLogic.nextSide(sides[i], msg.get("d").getAsInt() < 0 ? -1 : 1);
            }
            case "all" -> {
                int v = CompactCoreLogic.clamp(msg.get("v").getAsInt(), 0, 2);
                java.util.Arrays.fill(sides, v);
            }
            case "red" -> redstone = RedstoneControl.STANDARD.step(redstone, msg.get("d").getAsInt()); // #482: a Control panel pick is several steps
            case "store" -> setRift(!storage, channel, player);
            case "chan" -> {
                String v = msg.get("v").getAsString();
                UUID id = RiftChannel.uuid(v);
                if (id != null && !RiftApi.channels().canFeed(id, player.getUUID())) return;
                setRift(storage, id, player);
            }
            default -> {
                return;
            }
        }
        changed();
    }

    public int side(Direction d) {
        return sides[d.ordinal()];
    }

    /** For computers (PeripheralCompactCore). */
    public void setSide(Direction d, int mode) {
        sides[d.ordinal()] = CompactCoreLogic.clamp(mode, 0, 2);
        changed();
    }

    public int redstone() {
        return redstone;
    }

    private void changed() {
        setChanged();
        level.invalidateCapabilities(worldPosition);
        level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
    }

    // ------------------------------------------------------------------ save + item

    /** The settings; the owner only for the block's own save (an item's data never carries it: the placer owns the core). */
    private CompoundTag settings(boolean withOwner) {
        CompoundTag t = new CompoundTag();
        t.putLong("e", energy.getOPStored());
        t.putIntArray("sides", sides.clone());
        t.putInt("red", redstone);
        t.putBoolean("store", storage);
        if (channel != null) t.putString("chan", channel.toString());
        if (withOwner) {
            if (owner != null) t.putString("own", owner.toString());
            t.putString("ownn", ownerName);
        }
        return t;
    }

    private void readSettings(CompoundTag t, boolean withOwner) {
        // a lowered config cap never deletes energy: the cap stays above it until it is spent (tick() follows the config)
        long e = Math.max(0, t.getLongOr("e", 0L));
        energy.setCapacity(Math.max(capacity(tier), e));
        energy.modifyEnergyStored(CompactCoreLogic.carry(e, energy.getMaxOPStored()) - energy.getOPStored());
        int[] s = t.getIntArray("sides").orElse(null);
        if (s != null && s.length == 6) for (int i = 0; i < 6; i++) sides[i] = CompactCoreLogic.clamp(s[i], 0, 2);
        redstone = RedstoneControl.STANDARD.load(t.getIntOr("red", redstone));
        UUID old = riftChannel();
        storage = t.getBooleanOr("store", storage);
        UUID c = RiftChannel.uuid(t.getStringOr("chan", ""));
        if (c != null || t.contains("store")) channel = c;
        if (withOwner) { // an item's data (older items still carry an owner) never sets it
            UUID o = RiftChannel.uuid(t.getStringOr("own", ""));
            if (o != null) owner = o;
            ownerName = t.getStringOr("ownn", ownerName);
        }
        if (level instanceof ServerLevel && !isRemoved() && riftChannel() != null && !riftChannel().equals(old)) RiftEngine.INSTANCE.index(this, riftChannel());
    }

    /** A pre-rework Rift Cell turned into this core: its energy, channel (as Channel storage) and owner (audit #12). */
    public void adoptLegacy(CompoundTag t) {
        readSettings(t, true);
        riftTimer = 19;
        setChanged();
        updateBlock();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel && riftChannel() != null) RiftEngine.INSTANCE.index(this, riftChannel());
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        RiftEngine.INSTANCE.unindex(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel) RiftEngine.INSTANCE.unindex(this);
    }

    /** Broken or replaced: off the channel's member list (the item keeps the setting; placing it joins again). */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel sl && riftChannel() != null) RiftMembers.leave(this, sl, null);
        super.preRemoveSideEffects(pos, state);
    }

    private boolean isDefault() {
        if (energy.getOPStored() > 0 || redstone != CompactCoreLogic.RS_IGNORE || storage || channel != null) return false;
        for (int s : sides) if (s != CompactCoreLogic.SIDE_IN) return false;
        return true;
    }

    @Override
    public boolean saveToItem() {
        return false; // the loot table copies our own component instead (see collectImplicitComponents)
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!isDefault()) components.set(Gadgets.CORE_DATA.get(), CustomData.of(settings(false)));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(Gadgets.CORE_DATA.get());
        if (d != null) readSettings(d.copyTag(), false);
        else {
            // a carried pre-rework Rift Cell item (aliased to this core) kept its energy in the Rift settings (audit #12)
            CustomData cell = components.get(dev.restjack.draconicascension.rift.RiftContent.SETTINGS.get());
            long e = cell == null ? 0 : cell.copyTag().getLongOr("energy", 0L);
            if (e > 0) {
                CompoundTag t = new CompoundTag();
                t.putLong("e", e);
                readSettings(t, false);
            }
        }
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.put("cc", settings(true));
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("cc").ifPresent(t -> readSettings(t, true));
    }
}
