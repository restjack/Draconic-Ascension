package dev.restjack.draconicascension.pedestal;

import dev.restjack.draconicascension.ui.Feedback;
import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.ITilePlaceListener;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.brandonscore.utils.TargetPos;
import com.brandon3055.draconicevolution.inventory.ManagedItemHandler;
import com.brandon3055.draconicevolution.items.tools.BoundDislocator;
import com.brandon3055.draconicevolution.items.tools.Dislocator;
import com.brandon3055.draconicevolution.items.tools.DislocatorAdvanced;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.gadget.CrystalPort;
import dev.restjack.draconicascension.gadget.GadgetNet;
import dev.restjack.draconicascension.picture.PictureNet;
import dev.restjack.draconicascension.rift.RiftEngine;
import dev.restjack.draconicascension.rift.RiftTeams;
import dev.restjack.draconicascension.rift.api.RiftApi;
import dev.restjack.draconicascension.tablet.TabletItem;
import dev.restjack.draconicascension.tablet.TabletService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Portal Pedestal (shown name since #124). Its points and settings live in {@link PedestalData} under its UUID (the item keeps
 * the UUID); this tile holds the power (10M OP buffer fed by cables, Crystal Binder links, a Rift channel and the
 * capacitor slot) and the portals that are open right now (not saved: they close on a restart).
 * <p>
 * Opening a portal: the OP is paid up front, the destination's chunks get a ticket, the portal rises from the floor
 * as a dark "loading" pane that nobody can enter; once the far side is loaded, allowed (claims, wards) and has a safe
 * landing it opens. A failed check or a load timeout refunds everything. Points made from another pedestal open a free
 * return portal there while this one is open.
 */
public class PedestalTile extends TileBCore implements IInteractTile, ITilePlaceListener, GadgetNet.Screen,
        com.brandon3055.draconicevolution.api.energy.ICrystalLink, dev.restjack.draconicascension.team.Owned {
    public static final int LOADING = 0, OPEN = 1, CLOSING = 2;
    private static final int RISE_TICKS = 4, SINK_TICKS = 3, AVG_TICKS = 100, RETURN_TIMEOUT = 40;

    public final int tier;
    /** Creative Portal Pedestal (#181): portals cost no power to open or hold. */
    public final boolean creative;
    public final OPStorage opStorage;
    public final ManagedItemHandler items = new ManagedItemHandler(this, 1);
    public final ResourceHandler<ItemResource> automation;
    private final CrystalPort port;

    private UUID id;
    @Nullable private UUID channel;
    private long energyLoaded = -1;

    // runtime (server)
    private final List<Open> open = new ArrayList<>();
    private final List<Entity[]> queue = new ArrayList<>();
    private final List<Integer> queueIds = new ArrayList<>();
    private final Map<UUID, String> errors = new HashMap<>();
    private final Map<UUID, Long> refusedAt = new HashMap<>();
    private final long[] inRing = new long[AVG_TICKS], riftRing = new long[AVG_TICKS], capRing = new long[AVG_TICKS];
    private int ringAt, nextId;
    private long lastStored = -1, tickIn, tickRift, tickCap;
    /** #124: game time cables last fed the buffer (-1 never since it loaded), and refunds since the last tick (not cable OP). */
    private long lastCableAt = -1, refundedSinceTick;
    /** The Power page's last 60 s (job 06). */
    private final PedestalHistory history = new PedestalHistory();
    /** What each viewer's screen is showing ({tab, pg, sort, q, inv}), sent with every screen message. */
    private final Map<UUID, JsonObject> views = new HashMap<>();
    private int lastSignal = -1;
    /** Client copy (synced): loading / open, for the renderer. */
    private boolean clientLoading, clientOpen;
    /** #429, client: the idle-look fade's start ({@link PedestalLook#start}) and whether a sync has come in yet. */
    private double clientLookStart = PedestalLook.SETTLED;
    private boolean clientSynced;
    /** Job 14: the orb's power state (synced, see {@link PedestalLogic#powerState}) and the last one sent. */
    private int powerState = PedestalLogic.NOT_LINKED, sentPower = -1, sentFill = -1;
    /** Job 14, client copy (synced): {spots, width, ring radius, one portal 0/1} for the floor ring and markers. */
    private int[] clientLay = {1, 3, 3, 0}, sentLay;
    @Nullable private List<PedestalLogic.Spot> clientSpots;

    /** One portal this pedestal is showing now. */
    static final class Open {
        final int id, spot;
        final boolean ret;
        UUID point, opener;
        /** A Back portal's destination (the opener's Back point): not a library point, so {@code point} stays null. */
        @Nullable PedestalPoint transientPoint;
        ServerLevel dest;
        double x, y, z;
        float yaw, pitch;
        BlockPos landing;
        int state = LOADING, age, left, unpaid, risen, sinkTimer;
        long paid;
        /** The destination's chunk tickets, with the radius they were taken with (#165). */
        PedestalTickets.Hold ticket;
        final List<BlockPos> cells = new ArrayList<>();
        final Set<BlockPos> placed = new HashSet<>();
        /** Job 14: the pane (world coordinates) and the lead cell that draws it. */
        PortalPane pane;
        BlockPos lead;
        int width;
        // two-way: the return portal we asked for, or (ret) when our origin last said it is still open
        ServerLevel remoteLevel;
        BlockPos remotePos;
        int remoteId;
        long keepAlive;
        /** M1 (ret only): the pedestal that asked for this return portal, and who opened its portal (for mobs' checks). */
        @Nullable ServerLevel originLevel;
        @Nullable BlockPos originPos;
        @Nullable UUID originOpener;

        Open(int id, int spot, boolean ret) {
            this.id = id;
            this.spot = spot;
            this.ret = ret;
        }
    }

    public PedestalTile(BlockPos pos, BlockState state) {
        super(Pedestals.TILE.get(), pos, state);
        tier = state.getBlock() instanceof PedestalBlock b ? b.tier : 0;
        creative = state.getBlock() instanceof PedestalBlock b && b.creative;
        long buffer = tuning().buffer();
        opStorage = new OPStorage(this, buffer, buffer, 0);
        port = new CrystalPort(this, opStorage, 1.36); // job 14: DE's relay beam lands on the orb
        capManager.setInternalManaged("slots", net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, items).saveTile();
        items.setStackValidator((slot, stack) -> EnergyUtils.canExtractEnergy(stack));
        items.setContentsChangeListener(slot -> setChanged());
        automation = items.view((slot, stack) -> EnergyUtils.canExtractEnergy(stack), (slot, stack) -> EnergyUtils.isEmptyOrInvalid(stack));
    }

    @Override
    public void setLevel(net.minecraft.world.level.Level level) {
        super.setLevel(level);
        items.loadPending();
    }

    static PedestalLogic.Tuning tuning() {
        return PedestalConfig.tuning();
    }

    public UUID id() {
        return id;
    }

    public Direction facing() {
        BlockState s = getBlockState();
        return s.hasProperty(PedestalBlock.FACING) ? s.getValue(PedestalBlock.FACING) : Direction.NORTH;
    }

    private ServerLevel server() {
        return level instanceof ServerLevel sl ? sl : null;
    }

    private String dim() {
        return level.dimension().identifier().toString();
    }

    /** This pedestal's saved entry (server). Made on first use, so a pedestal placed by a machine works too. */
    @Nullable
    public PedestalData.Entry entry() {
        ServerLevel sl = server();
        if (sl == null) return null;
        PedestalData data = PedestalData.get(sl.getServer());
        PedestalData.Entry e = data.get(id);
        if (e == null || !e.placed || !e.dim.equals(dim()) || e.pos != worldPosition.asLong()) {
            boolean fresh = e == null;
            e = data.place(id, dim(), worldPosition.asLong());
            if (fresh) e.access = tuning().defaultAccess();
            id = e.id;
            setChanged();
        }
        if (placer != null) claim(e);
        if (e.tier != tier || e.facing != facing().get2DDataValue()) {
            e.tier = tier;
            e.facing = facing().get2DDataValue();
            data.changed();
        }
        return e;
    }

    private void dataChanged() {
        ServerLevel sl = server();
        if (sl != null) PedestalData.get(sl.getServer()).changed();
    }

    // ------------------------------------------------------------------ access

    public UUID owner() {
        PedestalData.Entry e = entry();
        return e == null ? null : e.owner;
    }

    public boolean mayUse(UUID player) {
        PedestalData.Entry e = entry();
        if (e == null || player == null) return false;
        if (e.owner == null) return true;
        // issue #14: an operator who is online may use any pedestal (they may change its access anyway); #135: the shared check
        ServerPlayer online = level.getServer() == null ? null : level.getServer().getPlayerList().getPlayer(player);
        var who = online != null ? dev.restjack.draconicascension.team.TeamAccess.who(e.owner, online) : dev.restjack.draconicascension.team.TeamAccess.who(level.getServer(), e.owner, player);
        return who.op() || PedestalLogic.mayUse(e.access, who.owner(), who.team());
    }

    public boolean mayEdit(ServerPlayer p) {
        return dev.restjack.draconicascension.team.TeamAccess.mayEdit(owner(), p);
    }

    /** The shared refusal line for this pedestal's access (issue #14). */
    Component useRefusal() {
        PedestalData.Entry e = entry();
        return dev.restjack.draconicascension.team.TeamAccess.blocked(dev.restjack.draconicascension.team.TeamRules.Scope.of(e == null ? PedestalLogic.TEAM : e.access), ownerName());
    }

    @Override public UUID accessOwner() { return owner(); }
    @Override public String accessOwnerName() { return ownerName(); }
    @Override public boolean allowsEdit(ServerPlayer p) { return mayEdit(p); }

    // ------------------------------------------------------------------ spots

    List<PedestalLogic.Spot> layout() {
        PedestalData.Entry e = entry();
        return PedestalLogic.spots(tuning(), tier, e != null && e.one);
    }

    public int spotCount() {
        return layout().size();
    }

    /** World cells of a spot, bottom row first. */
    private List<BlockPos> cells(PedestalLogic.Spot spot) {
        Direction f = facing();
        List<BlockPos> out = new ArrayList<>();
        int h = tuning().height();
        for (int y = 0; y < h; y++)
            for (int[] c : spot.cells()) {
                int[] w = PedestalLogic.toWorld(c[0], c[1], f.getStepX(), f.getStepZ());
                out.add(worldPosition.offset(w[0], y, w[1]));
            }
        return out;
    }

    /** Job 14: a spot's pane in the world (the facing turns the pedestal's frame; yaw = facing yaw + the spot's angle). */
    private PortalPane pane(PedestalLogic.Spot spot) {
        Direction f = facing();
        double[] c = PedestalLogic.toWorld(spot.centreR(), spot.centreF(), f.getStepX(), f.getStepZ());
        double yaw = ((f.toYRot() + spot.yaw()) % 360 + 360) % 360;
        return new PortalPane(worldPosition.getX() + 0.5 + c[0], worldPosition.getZ() + 0.5 + c[1], yaw, spot.paneWidthPx(), tuning().height());
    }

    /** The spot's lead cell (bottom row). */
    private BlockPos lead(PedestalLogic.Spot spot) {
        Direction f = facing();
        int[] w = PedestalLogic.toWorld(spot.lead()[0], spot.lead()[1], f.getStepX(), f.getStepZ());
        return worldPosition.offset(w[0], 0, w[1]);
    }

    @Nullable
    private Open atSpot(int spot) {
        for (Open o : open) if (o.spot == spot) return o;
        return null;
    }

    @Nullable
    private Open byId(int id) {
        for (Open o : open) if (o.id == id) return o;
        return null;
    }

    /** A portal cell asks whether it still belongs to an open portal here. */
    boolean holds(int portal, BlockPos pos) {
        Open o = byId(portal);
        return o != null && o.placed.contains(pos);
    }

    private boolean spotFree(List<BlockPos> cells) {
        return blockedCell(cells) == null;
    }

    /** The first cell that is not loaded air, or null when the spot is free. */
    @Nullable
    private BlockPos blockedCell(List<BlockPos> cells) {
        for (BlockPos p : cells) if (!level.isLoaded(p) || !level.getBlockState(p).isAir()) return p;
        return null;
    }

    // ------------------------------------------------------------------ opening

    /** Opens the point on spot {@code spot} (in One portal mode: spot 0 shows the picked point). Returns an error key or null. */
    public String openSpot(int spot, UUID opener) {
        PedestalData.Entry e = entry();
        if (e == null) return "error";
        PedestalPoint p = e.one ? e.point(e.onePoint) : e.onSpot(spot);
        if (e.one && spot != 0) return "no_spot";
        if (p == null) return "empty_spot";
        return open(spot, p, opener, false);
    }

    /**
     * Opens every spot that has a point and isn't open yet (One portal mode: the single portal). Each follows the normal
     * rules and costs; stops at the first that can't be paid. Returns "info:opened_all:N", or the first error when none opened.
     */
    public String openAll(UUID opener) {
        PedestalData.Entry e = entry();
        if (e == null) return "error";
        if (!mayUse(opener)) return "no_use";
        if (e.one) return openSpot(0, opener);
        int opened = 0;
        String first = null;
        for (int i = 0; i < spotCount(); i++) {
            if (atSpot(i) != null || e.onSpot(i) == null) continue;
            String err = openSpot(i, opener);
            if (err == null) opened++;
            else if (first == null) first = err;
            if (err != null && (err.equals("no_power") || err.equals("disabled") || err.equals("no_use") || err.equals("chunk_cap"))) break;
        }
        if (opened > 0) return "info:opened_all:" + opened;
        return first != null ? first : "nothing_to_open";
    }

    /** Opens a point by id: on its spot, or the single portal in One portal mode. */
    public String openPoint(UUID point, UUID opener) {
        PedestalData.Entry e = entry();
        if (e == null) return "error";
        PedestalPoint p = e.point(point);
        if (p == null) return "no_point";
        if (e.one) {
            if (atSpot(0) == null) {
                e.onePoint = p.id;
                dataChanged();
            }
            return open(0, p, opener, false);
        }
        int spot = e.spotOf(p.id);
        if (spot < 0 || spot >= spotCount()) return "not_on_spot";
        return open(spot, p, opener, false);
    }

    /**
     * Opens a portal to the player's Back point (where they last left through a pedestal portal): on the first free
     * spot, or the single portal in One portal mode. Normal cost and dimension rules. Returns an error key or null.
     */
    public String openBack(UUID opener) {
        PedestalData.Entry e = entry();
        ServerLevel sl = server();
        if (e == null || sl == null) return "error";
        PedestalPoint b = PedestalData.get(sl.getServer()).back(opener);
        if (b == null) return "no_back";
        ServerPlayer who = sl.getServer().getPlayerList().getPlayer(opener);
        if (who != null && !PedestalLogic.backUseful(true, b.dim, b.bx(), b.by(), b.bz(), who.level().dimension().identifier().toString(),
                who.getBlockX(), who.getBlockY(), who.getBlockZ())) return "back_here";
        List<PedestalLogic.Spot> spots = layout();
        boolean[] busy = new boolean[spots.size()];
        for (int i = 0; i < busy.length; i++) busy[i] = atSpot(i) != null || !spotFree(cells(spots.get(i)));
        int spot = PedestalLogic.backSpot(e.one, busy);
        if (spot < 0) return e.one ? "busy" : "no_free_spot";
        return open(spot, b, opener, true);
    }

    private String open(int spotIndex, PedestalPoint p, UUID opener, boolean back) {
        PedestalLogic.Tuning t = tuning();
        ServerLevel sl = server();
        if (sl == null) return "error";
        if (!PedestalConfig.enabled()) return "disabled";
        if (!mayUse(opener)) return "no_use";
        List<PedestalLogic.Spot> spots = layout();
        if (spotIndex < 0 || spotIndex >= spots.size()) return "no_spot";
        if (atSpot(spotIndex) != null) return "busy";
        ServerLevel dest = PedestalTravel.level(sl.getServer(), p.dim);
        if (dest == null) return "no_dim";
        boolean cross = dest != sl;
        if (cross && !PedestalLogic.crossDimAllowed(t, tier)) return "no_cross_dim";
        PedestalLogic.Spot spot = spots.get(spotIndex);
        List<BlockPos> cells = cells(spot);
        BlockPos in = blockedCell(cells);
        if (in != null) return "spot_blocked:" + (spotIndex + 1) + ":" + in.getX() + " " + in.getY() + " " + in.getZ();
        BlockPos target = PedestalTravel.block(p);
        if (dest.isOutsideBuildHeight(target)) return "no_landing";
        // claims are known while unloaded; wards are checked once the far side is loaded
        if (PedestalTravel.blocked(dest, target, PedestalLogic.rightsHolder(true, owner(), opener), t.respectFtbClaims(), false)) return "blocked";
        long cost = cost(p);
        if (opStorage.getOPStored() < cost) return "no_power";
        // audit M7: the opener's (else the owner's) chunks and the server's, lingering tickets included; computers too
        PedestalData.Entry entry = entry();
        UUID holder = opener != null ? opener : entry == null ? null : entry.owner;
        String cap = PedestalTickets.capWhy(holder, t.ticketRadius());
        if (cap != null) return cap;
        opStorage.modifyEnergyStored(-cost);
        Open o = new Open(++nextId == 0 ? ++nextId : nextId, spotIndex, false);
        o.point = back ? null : p.id;
        o.transientPoint = back ? p : null;
        o.opener = opener;
        o.paid = cost;
        o.dest = dest;
        o.x = p.x;
        o.y = p.y;
        o.z = p.z;
        o.yaw = p.yaw;
        o.pitch = p.pitch;
        o.cells.addAll(cells);
        o.width = spot.cells().length;
        o.pane = pane(spot);
        o.lead = lead(spot);
        o.ticket = PedestalTickets.hold(dest, holder, target.getX() >> 4, target.getZ() >> 4, t.ticketRadius());
        open.add(o);
        signalChanged();
        return null;
    }

    /** OP to open a portal to this point from here. */
    public long cost(PedestalPoint p) {
        if (creative) return 0; // #181
        boolean cross = !p.dim.equals(dim());
        long d = PedestalLogic.distance(worldPosition.getX() + 0.5, worldPosition.getY(), worldPosition.getZ() + 0.5, p.x, p.y, p.z);
        return PedestalLogic.openCost(tuning(), d, cross);
    }

    /** Average OP coming in per tick over the last 5 s. */
    public double avgIn() {
        return avg(inRing);
    }

    private static double avg(long[] ring) {
        long s = 0;
        for (long v : ring) s += v;
        return s / (double) AVG_TICKS;
    }

    /** Seconds until this point can be opened (0 now, -1 not at the current input). */
    public long secondsUntil(PedestalPoint p) {
        return PedestalLogic.secondsUntil(cost(p), opStorage.getOPStored(), avgIn(), opStorage.getMaxOPStored());
    }

    public void closeSpot(int spot) {
        Open o = atSpot(spot);
        if (o != null && !o.ret) close(o, null);
    }

    public void closeAll() {
        for (Open o : new ArrayList<>(open)) if (!o.ret) close(o, null);
    }

    private void fail(Open o, String key) {
        if (o.paid > 0) refund(o.paid);
        o.paid = 0;
        tell(o.opener, key, true);
        close(o, null);
    }

    private void refund(long op) {
        // a full refund, even into a full buffer (the cap follows the config again once it is spent)
        long room = opStorage.getMaxOPStored() - opStorage.getOPStored();
        if (op > room) opStorage.setCapacity(opStorage.getOPStored() + op);
        opStorage.modifyEnergyStored(op);
        refundedSinceTick += op; // not cable OP (#124)
    }

    /** Starts sinking the portal and lets go of its tickets and its return portal. */
    private void close(Open o, @Nullable String why) {
        if (o.state == CLOSING) return;
        // audit L17: a portal closed before the far side was ready (by hand, a lost lead cell) gives its OP back
        long back = PedestalLogic.closeRefund(o.state == LOADING, o.paid);
        if (back > 0) refund(back);
        o.paid = 0;
        o.state = CLOSING;
        o.sinkTimer = 0;
        if (o.lead != null && level.isLoaded(o.lead) && level.getBlockEntity(o.lead) instanceof PedestalPortalTile pt) pt.closing(level.getGameTime());
        if (o.ticket != null) PedestalTickets.release(o.ticket, tuning().ticketLinger());
        o.ticket = null;
        PedestalTile r = remote(o);
        if (r != null) r.closeReturn(o.remoteId);
        if (why != null) tell(o.opener, why, true);
        signalChanged();
    }

    private void tell(@Nullable UUID player, String key, boolean bad) {
        if (player == null || level == null) return;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(player);
        Feedback.bar(p, bad ? Feedback.Kind.FAIL : Feedback.Kind.DONE, "msg.draconicascension.dislocator_pedestal." + key);
    }

    // ------------------------------------------------------------------ two-way

    @Nullable
    private PedestalTile remote(Open o) {
        if (o.remoteLevel == null || o.remotePos == null || !o.remoteLevel.isLoaded(o.remotePos)) return null;
        return o.remoteLevel.getBlockEntity(o.remotePos) instanceof PedestalTile r ? r : null;
    }

    /** Where someone coming back to this pedestal arrives: 2 blocks in front, facing it. */
    BlockPos front() {
        Direction f = facing();
        return worldPosition.relative(f, PedestalLogic.PEDESTAL_POINT_DISTANCE);
    }

    /**
     * A pedestal somewhere opened a portal to us: open a free return portal on our first free spot. 0 = none.
     * {@code originPos} is that pedestal: walking back needs its access too (M1).
     */
    int openReturn(ServerLevel originLevel, BlockPos originPos, BlockPos originFront, float yaw, @Nullable UUID originOpener) {
        ServerLevel sl = server();
        if (sl == null || !PedestalConfig.enabled()) return 0;
        List<PedestalLogic.Spot> spots = layout();
        for (PedestalLogic.Spot spot : spots) {
            if (atSpot(spot.index()) != null) continue;
            List<BlockPos> cells = cells(spot);
            if (!spotFree(cells)) continue;
            Open o = new Open(++nextId == 0 ? ++nextId : nextId, spot.index(), true);
            o.dest = originLevel;
            o.originLevel = originLevel;
            o.originPos = originPos.immutable();
            o.originOpener = originOpener;
            o.x = originFront.getX() + 0.5;
            o.y = originFront.getY();
            o.z = originFront.getZ() + 0.5;
            o.yaw = yaw;
            o.cells.addAll(cells);
            o.width = spot.cells().length;
            o.pane = pane(spot);
            o.lead = lead(spot);
            o.keepAlive = sl.getGameTime();
            open.add(o);
            signalChanged();
            return o.id;
        }
        return 0;
    }

    boolean keepReturn(int id) {
        Open o = byId(id);
        if (o == null || !o.ret) return false;
        o.keepAlive = level.getGameTime();
        return true;
    }

    void closeReturn(int id) {
        Open o = byId(id);
        if (o != null && o.ret) close(o, null);
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl)) return;
        if (id == null || onInterval(20)) entry(); // not in onLoad: a placed item's UUID arrives after that
        PedestalLogic.Tuning t = tuning();
        if (opStorage.getMaxOPStored() != t.buffer()) opStorage.setCapacity(Math.max(t.buffer(), opStorage.getOPStored()));
        long start = opStorage.getOPStored();
        tickIn = lastStored < 0 ? 0 : Math.max(0, start - lastStored);
        if (tickIn - refundedSinceTick > 0) lastCableAt = sl.getGameTime(); // OP in between ticks: cables (#124)
        refundedSinceTick = 0;
        tickRift = 0;
        tickCap = 0;
        port.tick();
        feed(t);
        travel(t);
        for (Open o : new ArrayList<>(open)) step(sl, o, t);
        inRing[ringAt] = tickIn;
        riftRing[ringAt] = tickRift;
        capRing[ringAt] = tickCap;
        ringAt = (ringAt + 1) % AVG_TICKS;
        history.tick(tickIn, opStorage.getOPStored(), opStorage.getMaxOPStored());
        lastStored = opStorage.getOPStored();
        int sig = signalKey();
        if (sig != lastSignal) {
            lastSignal = sig;
            signalChanged();
        }
        if (onInterval(20)) refusedAt.values().removeIf(v -> sl.getGameTime() - v > 200);
        if (onInterval(10)) syncPower(t);
    }

    /**
     * Job 14: the orb's power state and the gauge's fill for the renderer. At most every 10 ticks, and only sent when
     * the state or the fill (in 1/64 steps) changed.
     */
    private void syncPower(PedestalLogic.Tuning t) {
        boolean cable = PedestalLogic.cableFed(lastCableAt < 0 ? -1 : level.getGameTime() - lastCableAt,
                opStorage.getOPStored() >= opStorage.getMaxOPStored());
        powerState = PedestalLogic.powerState(!port.links().isEmpty(), channel != null, !items.getStackInSlot(0).isEmpty(), cable,
                opStorage.getOPStored(), t.openingCost());
        int fill = (int) Math.round(64.0 * opStorage.getOPStored() / Math.max(1, opStorage.getMaxOPStored()));
        int[] lay = layoutNumbers();
        if (powerState == sentPower && fill == sentFill && java.util.Arrays.equals(lay, sentLay)) return;
        sentPower = powerState;
        sentFill = fill;
        sentLay = lay;
        updateBlock();
    }

    /** {spots, width, ring radius, one portal 0/1}: what the client needs to draw the floor ring and markers. */
    private int[] layoutNumbers() {
        PedestalData.Entry e = entry();
        PedestalLogic.Tuning t = tuning();
        int ti = PedestalLogic.tier(tier);
        return new int[]{t.spots()[ti], t.width()[ti], t.ringRadius(), e != null && e.one ? 1 : 0};
    }

    /** The orb's power state: {@link PedestalLogic#FILLING}, {@link PedestalLogic#LOW} or {@link PedestalLogic#NOT_LINKED}. */
    public int powerState() {
        return powerState;
    }

    /** Stored OP as 0-1 of the buffer (the gauge). */
    public float storedFraction() {
        return (float) Math.clamp(opStorage.getOPStored() / (double) Math.max(1, opStorage.getMaxOPStored()), 0, 1);
    }

    public boolean riftLinked() {
        return channel != null;
    }

    public boolean crystalLinked() {
        return !port.links().isEmpty();
    }

    private int signalKey() {
        return PedestalLogic.comparator(anyState(LOADING), anyState(OPEN));
    }

    private boolean anyState(int state) {
        for (Open o : open) if (o.state == state) return true;
        return false;
    }

    public int redstone() {
        if (level != null && level.isClientSide()) return PedestalLogic.redstone(clientLoading, clientOpen);
        return PedestalLogic.redstone(anyState(LOADING), anyState(OPEN));
    }

    public int comparator() {
        if (level != null && level.isClientSide()) return PedestalLogic.comparator(clientLoading, clientOpen);
        return PedestalLogic.comparator(anyState(LOADING), anyState(OPEN));
    }

    public boolean anyLoading() {
        return level != null && level.isClientSide() ? clientLoading : anyState(LOADING);
    }

    public boolean anyOpen() {
        return level != null && level.isClientSide() ? clientOpen : anyState(OPEN);
    }

    private void signalChanged() {
        if (level == null) return;
        level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        updateBlock();
    }

    /** Capacitor slot and Rift channel top the buffer up, each up to its feed rate. */
    private void feed(PedestalLogic.Tuning t) {
        long room = opStorage.getMaxOPStored() - opStorage.getOPStored();
        ItemStack cap = items.getStackInSlot(0);
        if (room > 0 && !cap.isEmpty() && t.capacitorFeed() > 0) {
            long got = EnergyUtils.extractEnergy(cap, Math.min(room, t.capacitorFeed()), false);
            if (got > 0) {
                opStorage.modifyEnergyStored(got);
                items.setStackInSlot(0, cap); // components changed in place: mark the slot dirty
                tickIn += got;
                tickCap += got;
                room -= got;
            }
        }
        if (room > 0 && channel != null && t.riftFeed() > 0) {
            long got = Math.max(0, RiftApi.channels().draw(channel, Math.min(room, t.riftFeed()), access(), false));
            if (got > 0) {
                opStorage.modifyEnergyStored(Math.min(got, opStorage.getMaxOPStored() - opStorage.getOPStored()));
                tickIn += got;
                tickRift += got;
            }
        }
    }

    RiftApi.Access access() {
        UUID o = owner();
        return new RiftApi.Access(o == null ? new UUID(0, 0) : o, level.dimension(), worldPosition, RiftApi.Purpose.BLOCK, tier + 1, false);
    }

    private void step(ServerLevel sl, Open o, PedestalLogic.Tuning t) {
        o.age++;
        if (o.state == CLOSING) {
            if (++o.sinkTimer < SINK_TICKS && !o.placed.isEmpty()) return;
            o.sinkTimer = 0;
            if (!sinkRow(o)) {
                open.remove(o);
                signalChanged();
            }
            return;
        }
        rise(o);
        if (leadLost(o)) {
            close(o, null);
            return;
        }
        if (o.ret) {
            if (sl.getGameTime() - o.keepAlive > RETURN_TIMEOUT) {
                close(o, null);
                return;
            }
            if (o.state == LOADING) {
                BlockPos target = BlockPos.containing(o.x, o.y, o.z);
                if (!PedestalTravel.loaded(o.dest, target)) return;
                o.landing = PedestalTravel.landing(o.dest, point(o), t);
                if (o.landing == null) {
                    close(o, null);
                    return;
                }
                setOpen(o);
            }
            return;
        }
        if (o.state == LOADING) {
            if (o.age > t.loadTimeout()) {
                fail(o, "timeout");
                return;
            }
            BlockPos target = BlockPos.containing(o.x, o.y + 1e-6, o.z);
            if (!PedestalTravel.loaded(o.dest, target)) return;
            // M1 / L19: the opener passed this pedestal's access, so the owner's rights apply
            UUID rights = PedestalLogic.rightsHolder(true, owner(), o.opener);
            if (PedestalTravel.blocked(o.dest, target, rights, t.respectFtbClaims(), t.respectWards())) {
                fail(o, "blocked");
                return;
            }
            o.landing = PedestalTravel.landing(o.dest, point(o), t);
            if (o.landing == null) {
                fail(o, "no_landing");
                return;
            }
            // L19: the search may land in a neighbouring chunk; check the spot itself too
            if (PedestalTravel.blocked(o.dest, o.landing, rights, t.respectFtbClaims(), t.respectWards())) {
                fail(o, "blocked");
                return;
            }
            o.paid = 0; // spent: no refund from here on
            o.left = t.openTicks()[PedestalLogic.tier(tier)];
            setOpen(o);
            twoWay(o);
            tell(o.opener, "opened", false);
            return;
        }
        // OPEN
        PedestalData.Entry e = entry();
        PedestalTile r = remote(o);
        if (r != null) r.keepReturn(o.remoteId);
        if (e != null && e.hold) {
            long fee = creative ? 0 : t.holdOpenPerTick(); // #181: Creative holds for free
            boolean paid = opStorage.getOPStored() >= fee;
            if (paid) opStorage.modifyEnergyStored(-fee);
            int before = o.unpaid;
            o.unpaid = PedestalLogic.holdStep(o.unpaid, paid);
            if (before == 0 && o.unpaid == 1) tell(o.opener, "hold_low", true);
            if (PedestalLogic.holdExpired(o.unpaid)) close(o, "hold_dry");
        } else if (--o.left <= 0) close(o, null);
    }

    private PedestalPoint point(Open o) {
        PedestalPoint p = new PedestalPoint(new UUID(0, 0), "", o.x, o.y, o.z, o.dest.dimension().identifier().toString(), o.yaw, o.pitch);
        return p;
    }

    /** Points made from another pedestal: open a return portal there, pointing back to our front. */
    private void twoWay(Open o) {
        PedestalData.Entry e = entry();
        PedestalPoint p = e == null ? null : e.point(o.point);
        if (p == null || p.pedestal == null || p.pedestal.equals(id)) return;
        PedestalData.Entry other = PedestalData.get(level.getServer()).get(p.pedestal);
        if (other == null || !other.placed || !other.dim.equals(o.dest.dimension().identifier().toString())) return;
        BlockPos at = BlockPos.of(other.pos);
        if (!o.dest.isLoaded(at) || !(o.dest.getBlockEntity(at) instanceof PedestalTile r)) return;
        int rid = r.openReturn((ServerLevel) level, worldPosition, front(), facing().getOpposite().toYRot(), o.opener);
        if (rid == 0) return;
        o.remoteLevel = o.dest;
        o.remotePos = at;
        o.remoteId = rid;
    }

    private void setOpen(Open o) {
        o.state = OPEN;
        for (BlockPos p : o.placed) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof PedestalPortalBlock) level.setBlock(p, s.setValue(PedestalPortalBlock.OPEN, true), 3);
        }
        if (level.getBlockEntity(o.lead) instanceof PedestalPortalTile pt) pt.opened(level.getGameTime());
        signalChanged();
    }

    /** Job 14: only the lead draws, so a portal whose lead cell went (/setblock, an explosion) closes. */
    private boolean leadLost(Open o) {
        if (o.risen == 0 || o.lead == null || !level.isLoaded(o.lead)) return false;
        return !(level.getBlockState(o.lead).getBlock() instanceof PedestalPortalBlock);
    }

    /** Places the next row of portal cells (bottom first) every few ticks. Never replaces anything that is not air. */
    private void rise(Open o) {
        int rows = o.cells.size() / Math.max(1, o.width);
        if (o.risen >= rows || o.age < o.risen * RISE_TICKS) return;
        int row = o.risen++;
        for (int i = 0; i < o.width; i++) {
            BlockPos p = o.cells.get(row * o.width + i);
            if (!level.isLoaded(p) || !level.getBlockState(p).isAir()) continue;
            level.setBlock(p, PedestalPortalBlock.state(o.state == OPEN), 3);
            if (level.getBlockEntity(p) instanceof PedestalPortalTile pt) {
                pt.link(worldPosition, o.id);
                if (p.equals(o.lead)) pt.makeLead(o.pane, dev.restjack.draconicascension.ui.CreativeLook.look(creative, tier), id, o.point, level.getGameTime()); // #503: colour look
            }
            o.placed.add(p);
        }
    }

    /** Removes the top row that is still there. False when nothing is left. */
    private boolean sinkRow(Open o) {
        if (o.placed.isEmpty()) return false;
        int top = Integer.MIN_VALUE;
        for (BlockPos p : o.placed) top = Math.max(top, p.getY());
        for (BlockPos p : new ArrayList<>(o.placed)) {
            if (p.getY() != top) continue;
            removeCell(p);
            o.placed.remove(p);
        }
        return !o.placed.isEmpty();
    }

    private void removeCell(BlockPos p) {
        if (level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof PedestalPortalBlock) level.removeBlock(p, false);
    }

    /** Everything goes at once (broken, unloaded): cells, tickets, return portals. */
    private void dropAll(boolean editBlocks) {
        for (Open o : open) {
            if (o.ticket != null) PedestalTickets.release(o.ticket, 0);
            o.ticket = null;
            if (o.paid > 0) refund(o.paid);
            o.paid = 0;
            PedestalTile r = remote(o);
            if (r != null) r.closeReturn(o.remoteId);
            if (editBlocks) for (BlockPos p : o.placed) removeCell(p);
        }
        open.clear();
        queue.clear();
        queueIds.clear();
    }

    // ------------------------------------------------------------------ going through

    /** An entity is inside one of our open portal cells (server). Queued; sent on our next tick (DE's portal does the same). */
    void entered(Entity entity, int portal) {
        Open o = byId(portal);
        if (o == null || o.state != OPEN || o.landing == null || !entity.isAlive()) return;
        // job 14: the cells reach past a turned pane at the corners; only touching the pane itself counts
        if (!o.pane.gate(entity.getX(), entity.getZ(), entity.xo, entity.zo, entity.getBbWidth() / 2)) return;
        for (Entity[] q : queue) if (q[0] == entity) return;
        if (entity instanceof ServerPlayer p) {
            if (p.isSpectator()) return;
            if (!mayUse(p.getUUID())) {
                long now = level.getGameTime();
                if (now - refusedAt.getOrDefault(p.getUUID(), -100L) > 40) {
                    refusedAt.put(p.getUUID(), now);
                    Feedback.bar(p, useRefusal());
                }
                return;
            }
            if (PedestalTravel.coolingDown(p) || p.isOnPortalCooldown()) {
                p.setPortalCooldown();
                return;
            }
        } else {
            if (!tuning().allowMobs() || !(entity instanceof Mob m) || m.isPassenger() || m.isVehicle() || m.isLeashed()) return;
            if (entity.isOnPortalCooldown()) {
                entity.setPortalCooldown();
                return;
            }
        }
        queue.add(new Entity[]{entity});
        queueIds.add(portal);
    }

    private void travel(PedestalLogic.Tuning t) {
        if (queue.isEmpty()) return;
        List<Entity[]> q = new ArrayList<>(queue);
        List<Integer> ids = new ArrayList<>(queueIds);
        queue.clear();
        queueIds.clear();
        for (int i = 0; i < q.size(); i++) {
            Entity en = q.get(i)[0];
            Open o = byId(ids.get(i));
            if (o == null || o.state != OPEN || !en.isAlive() || en.level() != level) continue;
            if (!PedestalTravel.loaded(o.dest, o.landing)) continue;
            if (!landingStillOk(o, t)) continue;
            if (!mayWalk(o, en, t)) continue;
            PedestalData.Entry e = entry();
            if (en instanceof ServerPlayer sp) PedestalTravel.saveBack(sp);
            Entity moved = PedestalTravel.send(en, o.dest, o.landing, o.yaw, o.pitch, t, e == null || e.pets);
            PedestalPoint p = e == null ? null : e.point(o.point);
            if (p != null) {
                p.lastUsed = System.currentTimeMillis();
                dataChanged();
                if (moved instanceof ServerPlayer arrived) PictureNet.arrived(arrived, id, p.id, p.dim, p.x, p.y, p.z);
            }
        }
    }

    /**
     * Audit L19: a portal held open for a long time may find its landing built over or dug out. Checked when someone
     * goes through: still safe, or the nearest safe place again, else the portal closes ("landing_lost").
     */
    private boolean landingStillOk(Open o, PedestalLogic.Tuning t) {
        if (PedestalTravel.landingOk(o.dest, o.landing)) return true;
        BlockPos again = PedestalTravel.landing(o.dest, point(o), t);
        if (again != null) {
            o.landing = again;
            return true;
        }
        close(o, "landing_lost"); // "no_landing" says "refunded": an open portal has spent its OP
        return false;
    }

    /**
     * M1: checked per walker when they go through. A return portal also needs the origin pedestal's access (it must be
     * loaded), and nobody may land in another team's claim or a foreign ward's teleport lock. A player the pedestal(s)
     * let in is checked with the owner's rights (the origin pedestal's owner for a return portal, where they land);
     * mobs use the opener.
     */
    private boolean mayWalk(Open o, Entity en, PedestalLogic.Tuning t) {
        ServerPlayer sp = en instanceof ServerPlayer p ? p : null;
        UUID who = sp != null ? sp.getUUID() : o.ret ? o.originOpener : o.opener;
        PedestalTile origin = null;
        if (o.ret && o.originLevel != null && o.originPos != null && o.originLevel.isLoaded(o.originPos)
                && o.originLevel.getBlockEntity(o.originPos) instanceof PedestalTile pt) origin = pt;
        boolean farMayUse = sp == null || mayUse(who);
        boolean originMayUse = origin != null && (sp == null || origin.mayUse(who));
        UUID rights = who;
        if (sp != null) {
            boolean allowed = farMayUse && (!o.ret || originMayUse);
            rights = PedestalLogic.rightsHolder(allowed, o.ret ? origin == null ? null : origin.owner() : owner(), who);
        }
        boolean blocked = PedestalTravel.blocked(o.dest, o.landing, rights, t.respectFtbClaims(), t.respectWards());
        if (PedestalLogic.mayWalk(o.ret, farMayUse, origin != null, originMayUse, blocked)) return true;
        if (sp != null) {
            long now = level.getGameTime();
            if (now - refusedAt.getOrDefault(who, -100L) > 40) {
                refusedAt.put(who, now);
                String key = blocked && farMayUse && (!o.ret || originMayUse) ? "walk_blocked" : "no_use";
                Feedback.bar(sp, key.equals("no_use") ? useRefusal() : Feedback.line(Feedback.Kind.FAIL, "msg.draconicascension.dislocator_pedestal." + key));
            }
        }
        en.setPortalCooldown();
        return false;
    }

    // ------------------------------------------------------------------ points

    /** Placed by a machine: the first editor claims it. */
    private void claimIfUnowned(PedestalData.Entry e, ServerPlayer player) {
        if (e.owner != null) return;
        e.owner = player.getUUID();
        e.ownerName = player.getGameProfile().name();
        dataChanged();
    }

    /** Imports a Dislocator's location(s). Returns how many points were added, or -1 (refused, message sent). */
    int importDislocator(ServerPlayer sp, ItemStack held) {
        PedestalData.Entry e = entry();
        if (e == null) return -1;
        String k = "msg.draconicascension.dislocator_pedestal.";
        if (held.getItem() instanceof BoundDislocator) {
            Feedback.bar(sp, Feedback.Kind.FAIL, k + "bound");
            return -1;
        }
        List<PedestalPoint> add = targets(held);
        if (add.isEmpty()) {
            Feedback.bar(sp, Feedback.Kind.FAIL, k + "nothing_to_add");
            return -1;
        }
        int n = addPoints(e, add);
        Feedback.bar(sp, Feedback.Kind.DONE, dev.restjack.draconicascension.ui.Plural.key(k + "added", n), n, add.size() - n);
        return n;
    }

    /** A Dislocator's saved location(s) as new points, in the Dislocator's order (bound ones have none here). */
    List<PedestalPoint> targets(ItemStack held) {
        List<PedestalPoint> add = new ArrayList<>();
        long now = System.currentTimeMillis();
        if (held.getItem() instanceof BoundDislocator) return add;
        if (held.getItem() instanceof DislocatorAdvanced adv) {
            for (DislocatorAdvanced.DislocatorTarget target : adv.getTargetList(held)) {
                PedestalPoint p = fromTarget(target.getPos(), target.getName(), now);
                if (p != null) add.add(p);
            }
        } else if (held.getItem() instanceof Dislocator d) {
            PedestalPoint p = fromTarget(d.getTargetPos(held, level), held.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)
                    ? held.getHoverName().getString() : Component.translatable("msg.draconicascension.dislocator_pedestal.dislocator_point").getString(), now);
            if (p != null) add.add(p);
        }
        return add;
    }

    /** A short fingerprint of a Dislocator's list, so an import of ticked rows refuses a list that changed meanwhile. */
    static String listHash(List<PedestalPoint> list) {
        StringBuilder b = new StringBuilder();
        for (PedestalPoint p : list) b.append(p.name).append('|').append(p.dim).append('|').append(p.bx()).append(',').append(p.by()).append(',').append(p.bz()).append(';');
        return Integer.toHexString(b.toString().hashCode());
    }

    private static PedestalPoint fromTarget(@Nullable TargetPos tp, String name, long now) {
        if (tp == null || tp.getDimension() == null || tp.getPos() == null) return null;
        PedestalPoint p = new PedestalPoint(UUID.randomUUID(), name, tp.getX(), tp.getY(), tp.getZ(), tp.getDimension().identifier().toString(),
                tp.getYaw(), tp.getPitch());
        p.created = now;
        return p;
    }

    /** Adds points (same place skipped, names made unique, the config's cap), fills empty spots. Returns how many. */
    private int addPoints(PedestalData.Entry e, List<PedestalPoint> add) {
        List<PedestalPoint> fresh = new ArrayList<>();
        for (PedestalPoint p : add) {
            if (PedestalPoint.contains(e.points, p) || PedestalPoint.contains(fresh, p)) continue;
            p.name = PedestalPoint.uniqueName(concat(e.points, fresh), p.name);
            fresh.add(p);
        }
        int n = PedestalPoint.addAll(e.points, fresh, tuning().maxPoints());
        // new points go onto empty spots, so a fresh pedestal works at once
        int spots = PedestalLogic.spots(tuning(), tier, false).size();
        for (PedestalPoint p : fresh) {
            if (e.point(p.id) == null || e.spotOf(p.id) >= 0) continue;
            for (int i = 0; i < spots; i++)
                if (e.onSpot(i) == null) {
                    e.spots[i] = p.id;
                    break;
                }
            if (e.onePoint == null) e.onePoint = p.id;
        }
        dataChanged();
        return n;
    }

    private static List<PedestalPoint> concat(List<PedestalPoint> a, List<PedestalPoint> b) {
        List<PedestalPoint> out = new ArrayList<>(a);
        out.addAll(b);
        return out;
    }

    /** "Add from team pedestals": every listed pedestal of the player's team (not this one) as a point in front of it. */
    int addTeamPedestals(ServerPlayer sp) {
        PedestalData.Entry e = entry();
        if (e == null) return 0;
        List<PedestalPoint> add = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (PedestalData.Entry o : PedestalData.get(level.getServer()).all()) {
            if (o.id.equals(e.id) || !o.placed || !o.listed || o.owner == null) continue;
            if (!RiftTeams.same(level.getServer(), o.owner, sp.getUUID())) continue;
            Direction f = Direction.from2DDataValue(o.facing);
            BlockPos at = BlockPos.of(o.pos).relative(f, PedestalLogic.PEDESTAL_POINT_DISTANCE);
            String name = o.name.isEmpty() ? Component.translatable("msg.draconicascension.dislocator_pedestal.pedestal_point",
                    o.ownerName).getString() : o.name;
            PedestalPoint p = new PedestalPoint(UUID.randomUUID(), name, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, o.dim,
                    f.getOpposite().toYRot(), 0);
            p.pedestal = o.id;
            p.created = now;
            add.add(p);
        }
        return addPoints(e, add);
    }

    // ------------------------------------------------------------------ interaction

    /** Placer, applied once the item's UUID has arrived (BlockItem applies components after this call). */
    @Nullable private Player placer;

    @Override
    public void onTilePlaced(BlockPlaceContext context, BlockState state) {
        if (level instanceof ServerLevel) placer = context.getPlayer();
    }

    /** The placer becomes the owner (also of a pedestal carried as an item); a restored one says so. */
    private void claim(PedestalData.Entry e) {
        Player p = placer;
        placer = null;
        if (p == null) return;
        if (e.owner == null || !e.owner.equals(p.getUUID()) || !e.ownerName.equals(p.getGameProfile().name())) {
            e.owner = p.getUUID();
            e.ownerName = p.getGameProfile().name();
            dataChanged();
        }
        if (!e.points.isEmpty() && p instanceof ServerPlayer sp)
            Feedback.chat(sp, getBlockState().getBlock().getName(), Feedback.Kind.DONE, dev.restjack.draconicascension.ui.Plural.key("msg.draconicascension.dislocator_pedestal.restored", e.points.size()), e.points.size());
    }

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        // job 07: the tablet first, before the capacitor path (it holds OP too, though it never gives any out)
        boolean tablet = held.getItem() instanceof TabletItem;
        if (tablet) {
            if (!(player instanceof ServerPlayer sp)) {
                // sneak + right-click: the server links and syncs; a plain right-click opens the pedestal's wheel as before
                if (hand == InteractionHand.MAIN_HAND && !player.isShiftKeyDown()) Pedestals.openWheel.accept(worldPosition);
                return InteractionResult.SUCCESS;
            }
            PedestalData.Entry e = entry();
            if (player.isShiftKeyDown() && e != null) {
                if (!mayEdit(sp)) {
                    Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.dislocator_tablet.sync_no_edit", ownerName());
                    return InteractionResult.CONSUME;
                }
                claimIfUnowned(e, sp);
                TabletService.SyncResult r = TabletService.linkAndSync(sp, held, e);
                Feedback.bar(sp, Feedback.line(r.ok() ? Feedback.Kind.DONE : Feedback.Kind.FAIL, r.message()));
            }
            return InteractionResult.CONSUME;
        }
        boolean dislocator = held.getItem() instanceof Dislocator;
        boolean capacitor = !dislocator && capacitorOk(held); // L18: the same rule as the Power page's button
        if (!(player instanceof ServerPlayer sp)) {
            // right-click: the wheel; sneak + right-click with an empty hand: the full screen (the capacitor comes out on the Power page)
            if (hand == InteractionHand.MAIN_HAND && !dislocator && !capacitor) {
                if (held.isEmpty() && player.isShiftKeyDown()) Pedestals.openScreen.accept(worldPosition);
                else Pedestals.openWheel.accept(worldPosition);
            }
            return InteractionResult.SUCCESS;
        }
        String k = "msg.draconicascension.dislocator_pedestal.";
        if (dislocator || capacitor) {
            if (!mayEdit(sp)) {
                Feedback.bar(sp, dev.restjack.draconicascension.team.TeamAccess.blocked(ownerName())); // issue #14
                return InteractionResult.CONSUME;
            }
            if (dislocator) importDislocator(sp, held); // the Dislocator stays in the hand ("handed back")
            else if (!items.getStackInSlot(0).isEmpty()) Feedback.bar(sp, Feedback.Kind.FAIL, k + "slot_full");
            else {
                items.setStackInSlot(0, held.split(1));
                Feedback.bar(sp, Feedback.Kind.DONE, k + "capacitor_in");
            }
            return InteractionResult.CONSUME;
        }
        if (hand == InteractionHand.MAIN_HAND) entry(); // make sure the entry exists before the screen asks
        return InteractionResult.CONSUME;
    }

    public String ownerName() {
        PedestalData.Entry e = entry();
        return e == null ? "" : e.ownerName;
    }

    // ------------------------------------------------------------------ screen (GadgetNet, JSON both ways)

    /** Screen tabs (the client sends its tab in {@code v}); only some parts of the state are sent for some tabs. */
    public static final int TAB_PORTALS = 0, TAB_POINTS = 1, TAB_ADD = 2, TAB_POWER = 3, TAB_SETTINGS = 4, TAB_WHEEL = 5;
    /** Longest point and pedestal name. */
    public static final int NAME_MAX = 32;

    private JsonObject view(ServerPlayer viewer) {
        JsonObject v = views.get(viewer.getUUID());
        return v == null ? new JsonObject() : v;
    }

    private static int vi(JsonObject v, String k, int def) {
        try {
            return v.has(k) ? v.get(k).getAsInt() : def;
        } catch (RuntimeException e) {
            return def;
        }
    }

    private static String vs(JsonObject v, String k) {
        try {
            return v.has(k) ? v.get(k).getAsString() : "";
        } catch (RuntimeException e) {
            return "";
        }
    }

    /** Blocks from here, or -1 in another dimension. */
    private long distanceTo(PedestalPoint p) {
        if (!p.dim.equals(dim())) return -1;
        return PedestalLogic.distance(worldPosition.getX() + 0.5, worldPosition.getY(), worldPosition.getZ() + 0.5, p.x, p.y, p.z);
    }

    /** The tier of the pedestal a point was made from (-1 = not a pedestal point, or that pedestal is gone). */
    private int linkedTier(PedestalPoint p) {
        if (p.pedestal == null || level == null || level.getServer() == null) return -1;
        PedestalData.Entry o = PedestalData.get(level.getServer()).get(p.pedestal);
        return o == null ? -1 : o.tier;
    }

    /** One point for the screen: everything the rows, the wheel and the details box show. */
    private JsonObject pointJson(PedestalData.Entry e, PedestalPoint p, long now) {
        JsonObject j = new JsonObject();
        j.addProperty("id", p.id.toString());
        j.addProperty("n", p.name);
        j.addProperty("d", p.dim);
        j.addProperty("px", p.bx());
        j.addProperty("py", p.by());
        j.addProperty("pz", p.bz());
        j.addProperty("c", cost(p));
        j.addProperty("eta", secondsUntil(p));
        j.addProperty("ped", p.pedestal != null);
        j.addProperty("fav", p.fav);
        int lt = linkedTier(p);
        j.addProperty("ic", PedestalList.icon(p, lt));
        j.addProperty("ica", p.icon.isEmpty());
        j.addProperty("u", PedestalList.since(p.lastUsed, now));
        long dist = distanceTo(p);
        j.addProperty("dist", dist);
        j.addProperty("far", PedestalList.far(dim(), worldPosition.getX(), worldPosition.getZ(), p.dim, p.x, p.z, Math.max(0, dist)));
        j.addProperty("s", e.spotOf(p.id));
        boolean cross = !p.dim.equals(dim());
        if (cross && !PedestalLogic.crossDimAllowed(tuning(), tier)) j.addProperty("why", "no_cross_dim");
        return j;
    }

    @Override
    public JsonObject screenState(ServerPlayer viewer) {
        JsonObject o = new JsonObject();
        o.addProperty("x", worldPosition.getX());
        o.addProperty("y", worldPosition.getY());
        o.addProperty("z", worldPosition.getZ());
        o.addProperty("t", tier);
        o.addProperty("e", opStorage.getOPStored());
        o.addProperty("m", opStorage.getMaxOPStored());
        o.addProperty("in", Math.round(avgIn()));
        o.addProperty("inr", Math.round(avg(riftRing)));
        o.addProperty("inc", Math.round(avg(capRing)));
        PedestalData.Entry e = entry();
        if (e == null) return o;
        PedestalLogic.Tuning t = tuning();
        JsonObject v = view(viewer);
        int tab = vi(v, "tab", TAB_PORTALS);
        o.addProperty("ack", vi(v, "n", 0)); // the last action this viewer sent, so its screen knows this is the answer
        long now = System.currentTimeMillis();
        o.addProperty("pid", e.id.toString());
        o.addProperty("name", e.name);
        o.addProperty("owner", e.ownerName);
        o.addProperty("edit", mayEdit(viewer));
        o.addProperty("use", mayUse(viewer.getUUID()));
        o.addProperty("access", e.access);
        o.addProperty("listed", e.listed);
        o.addProperty("hold", e.hold);
        o.addProperty("one", e.one);
        o.addProperty("pets", e.pets);
        o.addProperty("petsok", t.bringPets());
        o.addProperty("onep", e.onePoint == null ? "" : e.onePoint.toString());
        o.addProperty("holdcost", t.holdOpenPerTick());
        o.addProperty("base", t.openingCost());
        o.addProperty("pb", t.perBlock());
        o.addProperty("xm", t.crossDimMultiplier());
        o.addProperty("secs", t.openTicks()[PedestalLogic.tier(tier)] / 20);
        o.addProperty("cross", PedestalLogic.crossDimAllowed(t, tier));
        o.addProperty("np", e.points.size());
        o.addProperty("dim", dim());
        // the capacitor slot
        ItemStack capStack = items.getStackInSlot(0);
        o.addProperty("cap", !capStack.isEmpty());
        if (!capStack.isEmpty()) {
            JsonObject c = new JsonObject();
            c.addProperty("id", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(capStack.getItem()).toString());
            c.addProperty("n", capStack.getHoverName().getString());
            c.addProperty("e", EnergyUtils.getEnergyStored(capStack));
            c.addProperty("m", EnergyUtils.getMaxEnergyStored(capStack));
            o.add("capi", c);
        }
        // the tier's spots and the point on each (also in One portal mode: the wheel picks from these)
        JsonArray slots = new JsonArray();
        int tierSpots = PedestalLogic.spots(t, tier, false).size();
        for (int i = 0; i < tierSpots; i++) {
            PedestalPoint p = e.onSpot(i);
            slots.add(p == null ? new JsonObject() : pointJson(e, p, now));
        }
        o.add("slots", slots);
        // the physical spots (1 in One portal mode) and what each shows now
        JsonArray spots = new JsonArray();
        int n = spotCount();
        for (int i = 0; i < n; i++) {
            JsonObject s = new JsonObject();
            Open op = atSpot(i);
            PedestalPoint p = op != null && op.point != null ? e.point(op.point) : e.one ? e.point(e.onePoint) : e.onSpot(i);
            s.addProperty("p", op != null && op.transientPoint != null ? "" : p == null ? "" : p.id.toString());
            s.addProperty("st", op == null ? -1 : op.state);
            s.addProperty("ret", op != null && op.ret);
            s.addProperty("bk", op != null && op.transientPoint != null);
            s.addProperty("left", op == null ? 0 : (e.hold && !op.ret ? -1 : Math.max(0, op.left) / 20));
            s.addProperty("warn", op != null && op.unpaid > 0);
            spots.add(s);
        }
        o.add("spots", spots);
        // the viewer's Back point
        PedestalPoint back = PedestalData.get(level.getServer()).back(viewer.getUUID());
        if (back != null) {
            JsonObject b = new JsonObject();
            b.addProperty("d", back.dim);
            b.addProperty("px", back.bx());
            b.addProperty("py", back.by());
            b.addProperty("pz", back.bz());
            b.addProperty("c", cost(back));
            b.addProperty("eta", secondsUntil(back));
            long dist = distanceTo(back);
            b.addProperty("far", PedestalList.far(dim(), worldPosition.getX(), worldPosition.getZ(), back.dim, back.x, back.z, Math.max(0, dist)));
            if (!back.dim.equals(dim()) && !PedestalLogic.crossDimAllowed(t, tier)) b.addProperty("why", "no_cross_dim");
            o.add("back", b);
        }
        // the library: one page, sorted and searched here
        if (tab == TAB_POINTS) {
            List<PedestalPoint> rows = PedestalList.sorted(e.points, vi(v, "sort", PedestalList.NAME), vs(v, "q"), p -> e.spotOf(p.id),
                    this::distanceTo, this::cost);
            int pg = PedestalList.clampPage(vi(v, "pg", 0), rows.size(), PedestalList.PAGE);
            JsonArray lib = new JsonArray();
            for (PedestalPoint p : PedestalList.page(rows, pg, PedestalList.PAGE)) lib.add(pointJson(e, p, now));
            o.add("lib", lib);
            o.addProperty("nf", rows.size());
            o.addProperty("pg", pg);
        }
        // the Dislocators the viewer carries, and the picked one's list
        if (tab == TAB_ADD) {
            JsonArray dis = new JsonArray();
            var inv = viewer.getInventory();
            int pick = vi(v, "inv", -1);
            for (int k = 0; k < inv.getContainerSize(); k++) {
                ItemStack st = inv.getItem(k);
                if (!(st.getItem() instanceof Dislocator) || st.getItem() instanceof BoundDislocator) continue;
                JsonObject d = new JsonObject();
                d.addProperty("inv", k);
                d.addProperty("id", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).toString());
                d.addProperty("n", st.getHoverName().getString());
                d.addProperty("adv", st.getItem() instanceof DislocatorAdvanced);
                dis.add(d);
                if (k == pick) {
                    List<PedestalPoint> list = targets(st);
                    JsonArray dl = new JsonArray();
                    for (PedestalPoint p : list) {
                        JsonObject j = new JsonObject();
                        j.addProperty("n", p.name);
                        j.addProperty("d", p.dim);
                        j.addProperty("px", p.bx());
                        j.addProperty("py", p.by());
                        j.addProperty("pz", p.bz());
                        j.addProperty("c", cost(p));
                        j.addProperty("dup", PedestalPoint.contains(e.points, p));
                        dl.add(j);
                    }
                    o.add("dl", dl);
                    o.addProperty("dh", listHash(list));
                    o.addProperty("dinv", k);
                }
            }
            o.add("dis", dis);
            // job 07: does the viewer carry a tablet, and is it linked to this pedestal
            ItemStack carried = TabletService.firstCarried(viewer);
            JsonObject tb = new JsonObject();
            tb.addProperty("has", !carried.isEmpty());
            tb.addProperty("linked", !carried.isEmpty() && TabletService.linkedTo(viewer, carried, e.id));
            if (!carried.isEmpty()) tb.addProperty("n", carried.getHoverName().getString());
            o.add("tablet", tb);
        }
        // the Power page's graph
        if (tab == TAB_POWER) {
            JsonArray hi = new JsonArray(), hp = new JsonArray();
            for (long x : history.inputs()) hi.add(x);
            for (int x : history.percents()) hp.add(x);
            o.add("hi", hi);
            o.add("hp", hp);
            o.addProperty("hn", history.filled());
        }
        // Rift channel picker (like the Rift Charger): channels the owner may draw from
        JsonArray chans = new JsonArray();
        UUID drawer = e.owner == null ? viewer.getUUID() : e.owner;
        for (RiftApi.ChannelView cv : RiftApi.channels().visibleTo(viewer)) {
            if (!RiftApi.channels().canDraw(cv.id(), drawer)) continue;
            chans.add(dev.restjack.draconicascension.ui.ChannelRows.row(cv)); // the shared channel list's rows (#93, #156)
        }
        o.add("chans", chans);
        o.addProperty("ch", channel == null ? "" : channel.toString());
        o.addProperty("chn", channel == null ? "" : RiftApi.channels().view(channel).map(RiftApi.ChannelView::name).orElse("?"));
        o.addProperty("links", port.links().size());
        String err = errors.remove(viewer.getUUID());
        if (err != null) o.addProperty("err", err);
        return o;
    }

    /** The screen's actions (each checks its own rights in {@link #act}: some are open to visitors). */
    private static final java.util.Set<String> ACTIONS = java.util.Set.of("open", "openp", "back", "close", "closeall", "openall", "spot", "onep",
            "hold", "one", "pets", "access", "listed", "addteam", "name", "rename", "delete", "fav", "icon", "import", "capin", "tsync", "capout", "ch");

    @Override
    public boolean knows(String a) {
        return ACTIONS.contains(a);
    }

    @Override
    public void action(ServerPlayer player, JsonObject msg) {
        if (msg.has("v") && msg.get("v").isJsonObject()) views.put(player.getUUID(), msg.getAsJsonObject("v"));
        String a = msg.get("a").getAsString();
        if (a.equals("get")) return;
        String err = act(player, a, msg);
        if (err != null) errors.put(player.getUUID(), err);
    }

    /** One screen action, validated here. Returns an error (or "info:" message) key, or null. */
    String act(ServerPlayer player, String a, JsonObject msg) {
        PedestalData.Entry e = entry();
        if (e == null) return "error";
        switch (a) {
            case "open" -> {
                return openSpot(msg.get("s").getAsInt(), player.getUUID());
            }
            case "openp" -> {
                UUID p = PedestalData.uuid(msg.get("p").getAsString());
                return p == null ? "no_point" : openPoint(p, player.getUUID());
            }
            case "back" -> {
                return openBack(player.getUUID());
            }
            case "close" -> {
                if (!mayUse(player.getUUID())) return "no_use";
                closeSpot(msg.get("s").getAsInt());
                return null;
            }
            case "closeall" -> {
                if (!mayUse(player.getUUID())) return "no_use";
                closeAll();
                return null;
            }
            case "openall" -> {
                return openAll(player.getUUID());
            }
            default -> {}
        }
        if (!mayEdit(player)) return "no_edit";
        claimIfUnowned(e, player);
        switch (a) {
            case "spot" -> {
                int s = msg.get("s").getAsInt();
                if (s < 0 || s >= PedestalLogic.spots(tuning(), tier, false).size()) return "no_spot";
                UUID p = PedestalData.uuid(msg.get("p").getAsString());
                if (p != null && e.point(p) == null) return "no_point";
                if (p != null) {
                    int was = e.spotOf(p);
                    if (was >= 0) e.spots[was] = e.spots[s]; // swap
                }
                e.spots[s] = p;
            }
            case "onep" -> {
                UUID p = PedestalData.uuid(msg.get("p").getAsString());
                if (p != null && e.point(p) == null) return "no_point";
                e.onePoint = p;
            }
            case "hold" -> e.hold = !e.hold;
            case "one" -> {
                closeAll();
                e.one = !e.one;
            }
            case "pets" -> e.pets = !e.pets;
            case "access" -> e.access = Math.floorMod(e.access + (msg.has("d") && msg.get("d").getAsInt() < 0 ? -1 : 1), 3);
            case "listed" -> e.listed = !e.listed;
            case "addteam" -> {
                int n = addTeamPedestals(player);
                errors.put(player.getUUID(), "added_team:" + n);
            }
            case "name" -> {
                String v = msg.get("v").getAsString().strip();
                e.name = v.substring(0, Math.min(NAME_MAX, v.length()));
            }
            case "rename" -> {
                PedestalPoint p = e.point(PedestalData.uuid(msg.get("p").getAsString()));
                if (p == null) return "no_point";
                List<PedestalPoint> others = new ArrayList<>(e.points);
                others.remove(p);
                p.name = PedestalPoint.uniqueName(others, msg.get("v").getAsString());
                p.edited = System.currentTimeMillis();
            }
            case "delete" -> {
                UUID p = PedestalData.uuid(msg.get("p").getAsString());
                if (p == null || e.point(p) == null) return "no_point";
                for (Open o : new ArrayList<>(open)) if (p.equals(o.point)) close(o, null);
                e.removePoint(p);
            }
            case "fav" -> {
                PedestalPoint p = e.point(PedestalData.uuid(msg.get("p").getAsString()));
                if (p == null) return "no_point";
                p.fav = !p.fav;
                p.edited = System.currentTimeMillis();
            }
            case "icon" -> {
                // the server reads the main hand itself: a client can't set any string it likes
                PedestalPoint p = e.point(PedestalData.uuid(msg.get("p").getAsString()));
                if (p == null) return "no_point";
                if (msg.has("clear") && msg.get("clear").getAsBoolean()) p.icon = "";
                else {
                    ItemStack hand = player.getMainHandItem();
                    if (hand.isEmpty()) return "icon_empty";
                    var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(hand.getItem());
                    if (!net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(key)) return "error";
                    p.icon = key.toString();
                }
                p.edited = System.currentTimeMillis();
            }
            case "import" -> {
                return importPicked(player, msg);
            }
            case "capin" -> {
                return capacitorIn(player);
            }
            case "tsync" -> {
                // job 07: the Add page's Tablet sync button: the first tablet the viewer carries
                ItemStack t = TabletService.firstCarried(player);
                if (t.isEmpty()) return "no_tablet";
                TabletService.SyncResult r = TabletService.linkAndSync(player, t, e);
                return r.ok() ? "info:tsync:" + r.toPedestal() + ":" + r.toTablet() + ":" + r.removed() : r.error();
            }
            case "capout" -> {
                ItemStack out = items.getStackInSlot(0);
                if (out.isEmpty()) return "cap_empty";
                items.setStackInSlot(0, ItemStack.EMPTY);
                if (!player.getInventory().add(out)) player.drop(out, false);
                return "info:cap_out";
            }
            case "ch" -> {
                String v = msg.get("v").getAsString();
                if (v.isEmpty()) channel = null;
                else {
                    UUID c = PedestalData.uuid(v);
                    if (c == null) return "bad_channel";
                    if (!RiftApi.channels().canDraw(c, e.owner == null ? player.getUUID() : e.owner)) return "channel_denied";
                    channel = c;
                }
                setChanged();
            }
            default -> {
                return null;
            }
        }
        dataChanged();
        return null;
    }

    /** The Add page's import: re-reads the Dislocator in that inventory slot, checks the list is unchanged, adds the ticked rows. */
    private String importPicked(ServerPlayer player, JsonObject msg) {
        PedestalData.Entry e = entry();
        if (e == null) return "error";
        int slot = msg.get("inv").getAsInt();
        var inv = player.getInventory();
        if (slot < 0 || slot >= inv.getContainerSize()) return "no_dislocator";
        ItemStack st = inv.getItem(slot);
        if (!(st.getItem() instanceof Dislocator) || st.getItem() instanceof BoundDislocator) return "no_dislocator";
        List<PedestalPoint> list = targets(st);
        if (!listHash(list).equals(msg.get("h").getAsString())) return "list_changed";
        List<PedestalPoint> add = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        for (var pick : msg.getAsJsonArray("picks")) {
            int k = pick.getAsInt();
            if (k >= 0 && k < list.size() && seen.add(k)) add.add(list.get(k));
        }
        if (add.isEmpty()) return "nothing_ticked";
        int n = addPoints(e, add);
        return "info:imported:" + n + ":" + (add.size() - n);
    }

    /**
     * Audit L18: may this stack go in the capacitor slot? An OP item that gives power out, and not a Dislocator, a tablet
     * or anything worn or wielded (tools, weapons, armour), so a right-click never swallows the player's gear.
     */
    static boolean capacitorOk(ItemStack st) {
        if (st.isEmpty() || st.getItem() instanceof Dislocator || st.getItem() instanceof TabletItem || !EnergyUtils.canExtractEnergy(st)) return false;
        return !st.has(net.minecraft.core.component.DataComponents.TOOL) && !st.has(net.minecraft.core.component.DataComponents.WEAPON)
                && !st.has(net.minecraft.core.component.DataComponents.EQUIPPABLE);
    }

    /** Power page: the player's fullest OP item (not a Dislocator) goes into the empty capacitor slot. */
    private String capacitorIn(ServerPlayer player) {
        if (!items.getStackInSlot(0).isEmpty()) return "cap_full";
        var inv = player.getInventory();
        int best = -1;
        long most = 0;
        // the main inventory only (not armour or the off hand), and nothing worn or wielded: no tools, weapons or armour
        for (int k = 0; k < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE; k++) {
            ItemStack st = inv.getItem(k);
            if (!capacitorOk(st)) continue;
            long op = EnergyUtils.getEnergyStored(st);
            if (op > most) {
                most = op;
                best = k;
            }
        }
        if (best < 0) return "no_capacitor";
        ItemStack in = inv.getItem(best).split(1);
        items.setStackInSlot(0, in);
        inv.setChanged();
        return "info:cap_in:" + in.getHoverName().getString();
    }

    // ------------------------------------------------------------------ computers (acts as the owner)

    public String computerOpen(String pointName) {
        PedestalData.Entry e = entry();
        if (e == null) return "error";
        PedestalPoint p = PedestalPoint.byName(e.points, pointName);
        if (p == null) return "no_point";
        return plain(openPoint(p.id, e.owner));
    }

    public String computerOpenSpot(int spot) {
        PedestalData.Entry e = entry();
        return plain(e == null ? "error" : openSpot(spot, e.owner));
    }

    /** A computer gets the bare error key ("spot_blocked" without the spot and cell). */
    private static String plain(String err) {
        return err == null ? null : err.split(":", 2)[0];
    }

    /** "open" when any portal is open, else "loading" when one is loading, else "idle". */
    public String status() {
        if (anyState(OPEN)) return "open";
        if (anyState(LOADING)) return "loading";
        return "idle";
    }

    /** For computers: each spot's point name ("" = empty) and state ("idle", "loading", "open", "closing"). */
    public List<Map<String, Object>> spotInfo() {
        List<Map<String, Object>> out = new ArrayList<>();
        PedestalData.Entry e = entry();
        if (e == null) return out;
        String[] st = {"loading", "open", "closing"};
        for (int i = 0; i < spotCount(); i++) {
            PedestalPoint p = e.one ? e.point(e.onePoint) : e.onSpot(i);
            Open o = atSpot(i);
            Map<String, Object> m = new HashMap<>();
            m.put("spot", i + 1);
            m.put("point", p == null ? "" : p.name);
            m.put("state", o == null ? "idle" : st[o.state]);
            m.put("returnPortal", o != null && o.ret);
            out.add(m);
        }
        return out;
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level instanceof ServerLevel) dropAll(false); // the cells remove themselves once they can't find us
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        views.clear();
        if (level instanceof ServerLevel) dropAll(false);
    }

    /** Broken: portals go, the capacitor drops, the saved entry waits for the item to be placed again. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel sl) {
            dropAll(true);
            ItemStack s = items.getStackInSlot(0);
            if (!s.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s.copy());
            items.setStackInSlot(0, ItemStack.EMPTY);
            if (id != null) PedestalData.get(sl.getServer()).broken(id, dim(), pos.asLong());
        }
        super.preRemoveSideEffects(pos, state);
    }

    // ------------------------------------------------------------------ save + item

    private CompoundTag itemTag() {
        CompoundTag t = new CompoundTag();
        if (id != null) t.putString("id", id.toString());
        // audit L17: loading portals die with the chunk and their refund (onChunkUnloaded) comes after this save
        long[] pending = new long[open.size()];
        for (int i = 0; i < pending.length; i++) pending[i] = open.get(i).state == LOADING ? open.get(i).paid : 0;
        t.putLong("e", PedestalLogic.savedEnergy(opStorage.getOPStored(), pending));
        if (channel != null) t.putString("ch", channel.toString());
        return t;
    }

    private void readItemTag(CompoundTag t) {
        UUID u = PedestalData.uuid(t.getStringOr("id", ""));
        if (u != null) id = u;
        long e = Math.max(0, t.getLongOr("e", 0L));
        opStorage.setCapacity(Math.max(tuning().buffer(), e));
        opStorage.modifyEnergyStored(e - opStorage.getOPStored());
        UUID c = PedestalData.uuid(t.getStringOr("ch", ""));
        if (c != null || t.contains("e")) channel = c;
    }

    @Override
    public boolean saveToItem() {
        return false; // the loot table copies our own component instead (collectImplicitComponents)
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (id != null) components.set(Pedestals.DATA.get(), CustomData.of(itemTag()));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(Pedestals.DATA.get());
        if (d != null) readItemTag(d.copyTag());
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.put("ped", itemTag());
        port.save(tag);
        tag.putBoolean("c_load", anyState(LOADING));
        tag.putBoolean("c_open", anyState(OPEN));
        tag.putByte("c_pow", (byte) powerState);
        if (level instanceof ServerLevel && id != null) tag.putIntArray("c_lay", layoutNumbers());
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("ped").ifPresent(this::readItemTag);
        port.load(tag);
        boolean was = clientLoading || clientOpen;
        clientLoading = tag.getBooleanOr("c_load", false);
        clientOpen = tag.getBooleanOr("c_open", false);
        if (level != null && level.isClientSide()) {
            clientLookStart = PedestalLook.start(!clientSynced, was, clientLoading || clientOpen, clientLookStart, level.getGameTime());
            clientSynced = true;
        }
        powerState = tag.getByteOr("c_pow", (byte) PedestalLogic.NOT_LINKED);
        tag.getIntArray("c_lay").ifPresent(a -> {
            if (a.length == 4 && !java.util.Arrays.equals(a, clientLay)) {
                clientLay = a;
                clientSpots = null;
            }
        });
    }

    /** Client: the spots the floor markers show (from the synced numbers, worked out once). */
    public List<PedestalLogic.Spot> clientSpots() {
        if (clientSpots == null) clientSpots = clientLay[3] == 1 ? List.of(PedestalLogic.onePortal())
                : PedestalLogic.ringLayout(clientLay[0], clientLay[1], clientLay[2]);
        return clientSpots;
    }

    public int clientRadius() {
        return Math.max(1, clientLay[2]);
    }

    public boolean clientOne() {
        return clientLay[3] == 1;
    }

    /** #429, client: how much of the full look shows (0 idle, 1 a portal open or loading; between while it fades). */
    public float clientLook(float partialTicks) {
        if (level == null) return anyOpen() || anyLoading() ? 1 : 0;
        return PedestalLook.amount(anyOpen() || anyLoading(), clientLookStart, level.getGameTime() + partialTicks);
    }

    // ------------------------------------------------------------------ Jade

    public CompoundTag jade() {
        CompoundTag t = new CompoundTag();
        t.putInt("t", tier);
        t.putLong("e", opStorage.getOPStored());
        t.putLong("m", opStorage.getMaxOPStored());
        PedestalData.Entry e = entry();
        if (e != null) {
            t.putString("owner", e.ownerName);
            t.putString("name", e.name);
            t.putInt("points", e.points.size());
            t.putInt("access", e.access);
            t.putBoolean("hold", e.hold);
            t.putBoolean("one", e.one);
        }
        t.putInt("spots", spotCount());
        int loading = 0, opened = 0;
        for (Open o : open) {
            if (o.state == LOADING) loading++;
            if (o.state == OPEN) opened++;
        }
        t.putInt("loading", loading);
        t.putInt("open", opened);
        t.putString("ch", channel == null ? "" : RiftApi.channels().view(channel).map(RiftApi.ChannelView::name).orElse("?"));
        return t;
    }

    // ------------------------------------------------------------------ Crystal Binder links

    @Override public List<BlockPos> getLinks() { return port.links(); }
    @Override public boolean binderUsed(Player player, BlockPos linkTarget, Direction sideClicked) { return port.binderUsed(player, linkTarget, sideClicked); }
    @Override public boolean createLink(com.brandon3055.draconicevolution.api.energy.ICrystalLink otherCrystal) { return port.createLink(otherCrystal); }
    @Override public void breakLink(BlockPos otherCrystal) { port.breakLink(otherCrystal); }
    @Override public int balanceMode() { return 0; }
    @Override public int maxLinks() { return CrystalPort.MAX_LINKS; }
    @Override public int maxLinkRange() { return CrystalPort.RANGE; }
    @Override public long getEnergyStored() { return port.stored(); }
    @Override public long getMaxEnergyStored() { return port.capacity(); }
    @Override public void modifyEnergyStored(long energy) { port.receive(energy); }
    @Override public com.brandon3055.brandonscore.lib.Vec3D getBeamLinkPos(BlockPos linkTo) { return port.beamPos(); }
    @Override public boolean renderBeamTermination() { return true; }
}
