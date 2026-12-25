package dev.restjack.draconicascension.riftmagnet;

import dev.restjack.draconicascension.ui.XpMath;
import dev.restjack.draconicascension.ui.XpTanks;
import dev.restjack.draconicascension.ui.RedstoneControl;
import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.ITilePlaceListener;
import com.brandon3055.draconicevolution.inventory.ManagedItemHandler;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.companion.CompanionRules;
import dev.restjack.draconicascension.companion.CompanionWork;
import dev.restjack.draconicascension.fieldcrystal.FieldLogic;
import dev.restjack.draconicascension.gadget.GadgetConfig;
import dev.restjack.draconicascension.gadget.GadgetNet;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.rift.api.RiftApi;
import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.ward.WardCrystalTile;
import dev.restjack.draconicascension.ward.WardFtb;
import dev.restjack.draconicascension.ward.WardIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Rift Magnet (#54): pulls item drops and XP orbs from a cube around it into an 18-slot buffer and an XP tank. Paid in OP
 * (upkeep while on, plus per item and per XP point) from a Rift channel through {@link RiftApi} or from a cable. Pushes
 * the buffer into inventories on the faces set to Push; pipes and hoppers may pull from it; pumps may pull liquid XP
 * when a fluid in the c:experience tag exists. Settings travel on the item and through the fusion upgrade.
 */
public class MagnetTile extends TileBCore implements IInteractTile, ITilePlaceListener, GadgetNet.Screen, com.brandon3055.draconicevolution.api.energy.ICrystalLink, dev.restjack.draconicascension.team.Owned,
        dev.restjack.draconicascension.chrono.ChronoSpeed.Metered {
    public static final int SLOTS = 18;

    /** DA scale: 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic ({@link MagnetLogic}); comes from the block id (#121). */
    private final int tier;
    public final OPStorage energy;
    private final dev.restjack.draconicascension.gadget.CrystalPort port;
    public final ManagedItemHandler buffer = new ManagedItemHandler(this, SLOTS);
    /** Pipes and hoppers: take out only. */
    public final ResourceHandler<ItemResource> automation = buffer.view((slot, stack) -> false, (slot, stack) -> true);
    private final XpTank tank = new XpTank();

    // settings (saved, travel on the item)
    private final int[] radius = new int[3], offset = new int[3];
    private boolean enabled = true, pullItems = true, pullXp = true, showArea;
    private int filterMode = MagnetLogic.FILTER_OFF, redstone = MagnetLogic.RS_IGNORE;

    /** The saved redstone control int (#98, {@code RedstoneControl.STANDARD}). */
    public int redstone() {
        return redstone;
    }
    private final List<String> filter = new ArrayList<>();
    private final boolean[] push = new boolean[6];
    private UUID channel;

    // owner (saved, not copied by Copy settings)
    private UUID owner;
    private String ownerName = "";

    // runtime
    private int xp;
    private boolean signal, full, starved;
    private long pulledItems, pulledXp;
    private int timer, lastComparator = -1;

    public MagnetTile(BlockPos pos, BlockState state) {
        super(Gadgets.TILE_MAGNET.get(), pos, state);
        tier = state.getBlock() instanceof MagnetBlock b ? b.tier : 0;
        long cap = GadgetConfig.get(GadgetConfig.MAGNET_BUFFER[tier]);
        energy = new OPStorage(this, cap, cap, 0); // cables fill it; nothing takes it back out
        dev.restjack.draconicascension.GameTickIO.install(energy); // #587: the measured upkeep (a Chrono speed-up shows)
        port = new dev.restjack.draconicascension.gadget.CrystalPort(this, energy, 0.85);
        resetBox();
        capManager.setInternalManaged("buffer", Capabilities.Item.BLOCK, buffer).saveTile();
        buffer.setContentsChangeListener(slot -> setChanged());
        timer = Math.floorMod(pos.hashCode(), 20);
    }

    /** #587: the store the Chrono Crystal's list reads the measured draw of. */
    @Override
    public OPStorage meteredStore() {
        return energy;
    }

    public static int maxRange(int tier) {
        return GadgetConfig.get(GadgetConfig.MAGNET_RANGE[tier]);
    }

    public static int tankSize(int tier) {
        return GadgetConfig.get(GadgetConfig.MAGNET_XP_TANK[tier]);
    }

    public int tier() { return tier; }
    /** Largest radius of the box (computers' getRange). */
    public int range() { return Math.max(radius[0], Math.max(radius[1], radius[2])); }
    public int[] radius() { return radius.clone(); }
    public int[] offset() { return offset.clone(); }
    /** The box relative to the magnet, inclusive: {minX, minY, minZ, maxX, maxY, maxZ}. */
    public int[] box() { return FieldLogic.box(radius, offset); }
    public long volume() { return MagnetLogic.volume(radius); }
    public long upkeep() { return MagnetLogic.upkeep(GadgetConfig.get(GadgetConfig.MAGNET_UPKEEP), tier, maxRange(tier), radius); }

    /** Back to the full cube the tier allows, centred on the magnet. */
    private void resetBox() {
        int r = maxRange(tier);
        for (int i = 0; i < 3; i++) {
            radius[i] = r;
            offset[i] = 0;
        }
    }
    public boolean showArea() { return showArea; }
    public int xp() { return xp; }
    public UUID channel() { return channel; }
    public boolean enabled() { return enabled; }
    public boolean pullItems() { return pullItems; }
    public boolean pullXp() { return pullXp; }
    public UUID owner() { return owner; }

    /** GameTests: the magnet's owner, as placing it sets. */
    public void ownerForTest(UUID id) { owner = id; }

    /** GameTests: the magnet counts as placed at game time {@code t}. */
    public void placedSinceForTest(long t) { placedSince = t; }

    /** GameTests: does the magnet leave {@code at} alone for claims and wards? */
    public boolean forbiddenForTest(BlockPos at) {
        return level instanceof ServerLevel sl && forbidden(sl, at, new HashMap<>());
    }

    /**
     * When the magnet was placed here (game time; -1: not known yet, set on the next look): a stranger's Ward Crystal
     * that warded a chunk after that does not stop it there ({@link WardCrystalTile#guardsSince}). Saved on the block,
     * not in the item: a magnet placed again counts from then. One from an older save counts from its first look after
     * loading.
     */
    private long placedSince = -1;

    private long placedSince() {
        if (placedSince < 0 && level != null) {
            placedSince = level.getGameTime();
            setChanged();
        }
        return placedSince < 0 ? Long.MAX_VALUE : placedSince;
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        buffer.loadPending();
    }

    @Override
    public void onTilePlaced(BlockPlaceContext context, BlockState state) {
        if (context.getPlayer() != null) {
            owner = context.getPlayer().getUUID();
            ownerName = context.getPlayer().getGameProfile().name();
        }
        if (level != null && !level.isClientSide()) {
            placedSince = level.getGameTime();
            setChanged();
        }
    }

    // ------------------------------------------------------------------ ticking

    /** What the magnet is doing, for the screen, Jade and computers. */
    public String state() {
        if (!enabled) return "off";
        if (!MagnetLogic.redstoneAllows(redstone, signal)) return "redstone";
        if (starved) return channel != null && energy.getOPStored() <= 0 ? "no_channel_power" : "no_power";
        if (full) return "full";
        return "running";
    }

    /** Ticks a magnet waits after a channel draw that brought nothing (audit L10); runtime only. */
    private static final int DRAW_BACKOFF = 20;
    private long nextDraw;

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide()) return;
        port.tick();
        signal = level.hasNeighborSignal(worldPosition);
        boolean on = enabled && MagnetLogic.redstoneAllows(redstone, signal);
        long upkeep = on ? upkeep() : 0;
        // top the buffer up from the channel, at most the free space: when below half, else every 10 ticks (each draw
        // plans the whole channel, audit #16)
        long stored = energy.getOPStored(), max = energy.getMaxOPStored();
        // an empty draw backs off 20 ticks, so a starved magnet does not plan the channel every tick (audit L10)
        long now = level.getGameTime();
        if (channel != null && owner != null && stored < max && now >= nextDraw && (stored < max / 2 || onInterval(10))) {
            long want = energy.getMaxOPStored() - energy.getOPStored();
            long got = RiftApi.channels().draw(channel, want, riftAccess(), false);
            if (got > 0) energy.modifyEnergyStored(got);
            else nextDraw = now + DRAW_BACKOFF;
        }
        if (on) {
            if (energy.getOPStored() < upkeep) {
                starved = true;
            } else {
                energy.modifyEnergyStored(-upkeep);
                starved = false;
                if (++timer >= GadgetConfig.get(GadgetConfig.MAGNET_INTERVAL)) {
                    timer = 0;
                    pull((ServerLevel) level);
                }
            }
        }
        if (onInterval(10)) {
            pushOut();
            int c = comparator();
            if (c != lastComparator) {
                lastComparator = c;
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
        }
    }

    /**
     * Who draws from the channel and as what: the owner, here, as a crystal of the magnet's own tier. Before #121 this
     * passed the old code (0 = Wyvern), which the Rift reads as Drake, so every magnet drew one tier low (#145). The
     * magnet now counts on the Rift scale, so its tier goes in as it is.
     */
    public RiftApi.Access riftAccess() {
        return new RiftApi.Access(owner, level.dimension(), worldPosition, RiftApi.Purpose.MAGNET, MagnetLogic.riftTier(tier), false);
    }

    private void pull(ServerLevel sl) {
        int[] b = box();
        AABB box = new AABB(worldPosition.getX() + b[0], worldPosition.getY() + b[1], worldPosition.getZ() + b[2],
                worldPosition.getX() + b[3] + 1, worldPosition.getY() + b[4] + 1, worldPosition.getZ() + b[5] + 1);
        Map<Long, Boolean> blocked = new HashMap<>();
        boolean bufferFull = false;
        long perItem = GadgetConfig.get(GadgetConfig.MAGNET_PER_ITEM), perXp = GadgetConfig.get(GadgetConfig.MAGNET_PER_XP);
        int delay = GadgetConfig.get(GadgetConfig.MAGNET_THROW_TICKS);
        if (pullItems) {
            for (ItemEntity e : sl.getEntitiesOfClass(ItemEntity.class, box, ItemEntity::isAlive)) {
                ItemStack stack = e.getItem();
                if (stack.isEmpty()) continue;
                if (MagnetLogic.thrownRecently(e.getOwner() instanceof Player, e.getAge(), delay)) continue;
                if (leaves(sl, e)) continue;
                if (!passes(stack)) continue;
                if (forbidden(sl, e.blockPosition(), blocked)) continue;
                int fits = insert(stack, stack.getCount(), true);
                if (fits < stack.getCount()) bufferFull = true;
                int n = MagnetLogic.affordable(energy.getOPStored(), perItem, fits);
                if (n <= 0) {
                    if (fits > 0) starved = true;
                    continue;
                }
                int moved = insert(stack, n, false);
                energy.modifyEnergyStored(-perItem * moved);
                pulledItems += moved;
                if (moved >= stack.getCount()) e.discard();
                else e.setItem(stack.copyWithCount(stack.getCount() - moved));
            }
        }
        if (pullXp) {
            int space = tankSize(tier) - xp;
            for (ExperienceOrb orb : sl.getEntitiesOfClass(ExperienceOrb.class, box, ExperienceOrb::isAlive)) {
                if (forbidden(sl, orb.blockPosition(), blocked)) continue;
                long points = (long) orb.getValue() * orbCount(orb);
                if (points > space) {
                    bufferFull = true; // whole orbs only: a merged orb can't be split
                    continue;
                }
                if (MagnetLogic.affordable(energy.getOPStored(), perXp, (int) points) < points) {
                    starved = true;
                    continue;
                }
                energy.modifyEnergyStored(-perXp * points);
                xp += (int) points;
                space -= (int) points;
                pulledXp += points;
                orb.discard();
            }
        }
        if (bufferFull != full) {
            full = bufferFull;
            updateBlock();
        }
        setChanged();
    }

    /**
     * Items the magnet leaves alone: any item whose pickup delay runs (just dropped, or set never to be picked up, as
     * display items are, whatever their age), an item flagged {@code PreventRemoteMovement} (the rule other mods'
     * magnets follow), and an item another player threw or dropped when they died, unless that player is the magnet
     * owner or on the owner's team (the Crystal Companion's Collector rule).
     */
    boolean leaves(ServerLevel sl, ItemEntity e) {
        if (e.hasPickUpDelay()) return true;
        if (e.getPersistentData().getBooleanOr(CompanionRules.PREVENT_REMOTE_MOVEMENT, false)) return true;
        UUID by = CompanionWork.droppedBy(e);
        return by != null && !TeamAccess.sameTeam(sl.getServer(), owner, by);
    }

    /** Insert up to {@code n} of the stack into the buffer; returns how many fit (simulated or done). */
    private int insert(ItemStack stack, int n, boolean simulate) {
        if (n <= 0) return 0;
        try (Transaction tx = Transaction.openRoot()) {
            int moved = ResourceHandlerUtil.insertStacking(buffer.automation, ItemResource.of(stack), n, tx);
            if (!simulate) tx.commit();
            return moved;
        }
    }

    /** The filter lets this item be pulled (public for the GameTests, #120). */
    public boolean passes(ItemStack stack) {
        if (filterMode == MagnetLogic.FILTER_OFF) return true;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        boolean m = MagnetLogic.matches(filter, id, tag -> {
            Identifier t = Identifier.tryParse(tag);
            return t != null && stack.is(TagKey.create(Registries.ITEM, t));
        });
        return MagnetLogic.allowed(filterMode, m);
    }

    /**
     * Claims and wards (M2: the server config decides, there is no per-magnet switch): skip anything in another team's
     * FTB claim or active Ward Crystal; a magnet with no owner skips every claimed or warded chunk. A ward counts only
     * where it warded the chunk before the magnet was placed ({@link #placedSince}). Cached per pull.
     */
    private boolean forbidden(ServerLevel sl, BlockPos at, Map<Long, Boolean> cache) {
        if (!GadgetConfig.get(GadgetConfig.MAGNET_CLAIMS)) return false;
        int cx = at.getX() >> 4, cz = at.getZ() >> 4;
        return cache.computeIfAbsent(((long) cx << 32) ^ (cz & 0xFFFFFFFFL), k -> {
            UUID team = WardFtb.teamOf(owner);
            Optional<WardFtb.Claim> claim = WardFtb.claim(sl, cx, cz);
            boolean ownClaim = claim.isPresent() && owner != null && (claim.get().team().equals(team) || claim.get().team().equals(owner));
            boolean anyWard = false, foreignWard = false;
            long from = placedSince();
            for (WardCrystalTile w : WardIndex.at(sl, cx, cz)) {
                if (!w.active() || !w.guardsSince(cx, cz, from)) continue;
                anyWard = true;
                if (owner == null || !dev.restjack.draconicascension.team.TeamAccess.who(sl.getServer(), w.owner(), owner).member()) foreignWard = true; // issue #14, #135: allies do not count
            }
            return MagnetLogic.forbidden(true, owner != null, claim.isPresent(), ownClaim, anyWard, foreignWard);
        });
    }

    private static Field orbCount;

    /** A merged orb counts several times (the field is private; MC 26 is not obfuscated). Falls back to 1. */
    private static int orbCount(ExperienceOrb orb) {
        try {
            if (orbCount == null) {
                orbCount = ExperienceOrb.class.getDeclaredField("count");
                orbCount.setAccessible(true);
            }
            return Math.max(1, orbCount.getInt(orb));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 1;
        }
    }

    /** Empty the buffer into inventories on the Push faces, up to a stack per face every half second. */
    private void pushOut() {
        for (Direction d : Direction.values()) {
            if (!push[d.ordinal()]) continue;
            ResourceHandler<ItemResource> target = level.getCapability(Capabilities.Item.BLOCK, worldPosition.relative(d), d.getOpposite());
            if (target == null) continue;
            int budget = 64;
            for (int i = 0; i < SLOTS && budget > 0; i++) {
                ItemStack s = buffer.getStackInSlot(i);
                if (s.isEmpty()) continue;
                int moved = ResourceHandlerUtil.insertStacking(target, ItemResource.of(s), Math.min(budget, s.getCount()), null);
                if (moved > 0) {
                    buffer.setStackInSlot(i, s.copyWithCount(s.getCount() - moved));
                    budget -= moved;
                }
            }
        }
    }

    public int usedSlots() {
        int n = 0;
        for (int i = 0; i < SLOTS; i++) if (!buffer.getStackInSlot(i).isEmpty()) n++;
        return n;
    }

    /** Comparator: how full the item buffer is (0 empty .. 15 every slot taken). */
    public int comparator() {
        int used = usedSlots();
        return used == 0 ? 0 : Math.max(1, used * 15 / SLOTS);
    }

    // ------------------------------------------------------------------ liquid XP

    /** Drain-only tank of liquid XP for pumps and pipes. */
    public ResourceHandler<FluidResource> fluid() {
        return XpTanks.liquid() ? tank : null;
    }

    private final class XpTank extends SnapshotJournal<Integer> implements ResourceHandler<FluidResource> {
        @Override public int size() { return 1; }
        @Override public FluidResource getResource(int i) { return xp > 0 && XpTanks.liquid() ? FluidResource.of(XpTanks.fluid()) : FluidResource.EMPTY; }
        @Override public long getAmountAsLong(int i) { return XpMath.mb(xp); }
        @Override public long getCapacityAsLong(int i, FluidResource r) { return XpMath.mb(tankSize(tier)); }
        @Override public boolean isValid(int i, FluidResource r) { return false; }
        @Override public int insert(int i, FluidResource r, int amount, TransactionContext tx) { return 0; }

        @Override
        public int extract(int i, FluidResource r, int amount, TransactionContext tx) {
            int points = i == 0 ? XpTanks.drainPoints(xp, r, amount) : 0; // any c:experience fluid, as the Mob Grinder (#125)
            if (points <= 0) return 0;
            updateSnapshots(tx);
            xp -= points;
            return points * XpMath.MB_PER_POINT;
        }

        @Override protected Integer createSnapshot() { return xp; }
        @Override protected void revertToSnapshot(Integer snapshot) { xp = snapshot; }
        @Override protected void onRootCommit(Integer original) { setChanged(); }
    }

    // ------------------------------------------------------------------ screen

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level.isClientSide()) Gadgets.openScreen.accept(worldPosition);
        return InteractionResult.SUCCESS;
    }

    /** The shared edit rule (owner, owner's team or an op; unowned = first editor claims it, see action). */
    public boolean canEdit(Player p) {
        return p instanceof ServerPlayer sp && dev.restjack.draconicascension.team.TeamAccess.mayEdit(owner, sp);
    }

    // issue #14: the shared owner model (dev.restjack.draconicascension.team)
    @Override public java.util.UUID accessOwner() { return owner; }
    @Override public String accessOwnerName() { return ownerName; }


    @Override
    public JsonObject screenState(ServerPlayer viewer) {
        JsonObject o = new JsonObject();
        o.addProperty("x", worldPosition.getX());
        o.addProperty("y", worldPosition.getY());
        o.addProperty("z", worldPosition.getZ());
        o.addProperty("t", tier);
        o.addProperty("e", energy.getOPStored());
        o.addProperty("m", energy.getMaxOPStored());
        o.add("rad", ints(radius));
        o.add("off", ints(offset));
        o.addProperty("vol", volume());
        o.addProperty("rmax", maxRange(tier));
        o.addProperty("on", enabled);
        o.addProperty("items", pullItems);
        o.addProperty("xpon", pullXp);
        o.addProperty("claimsok", GadgetConfig.get(GadgetConfig.MAGNET_CLAIMS));
        o.addProperty("area", showArea);
        o.addProperty("red", redstone);
        o.addProperty("sig", signal);
        o.addProperty("fmode", filterMode);
        JsonArray f = new JsonArray();
        filter.forEach(f::add);
        o.add("filter", f);
        JsonArray p = new JsonArray(), near = new JsonArray();
        for (Direction d : Direction.values()) {
            p.add(push[d.ordinal()]);
            BlockPos at = worldPosition.relative(d);
            near.add(level.getCapability(Capabilities.Item.BLOCK, at, d.getOpposite()) != null ? level.getBlockState(at).getBlock().getDescriptionId() : "");
        }
        o.add("push", p);
        o.add("near", near);
        o.addProperty("xp", xp);
        o.addProperty("xpmax", tankSize(tier));
        o.addProperty("used", usedSlots());
        o.addProperty("slots", SLOTS);
        int count = 0;
        for (int i = 0; i < SLOTS; i++) count += buffer.getStackInSlot(i).getCount();
        o.addProperty("count", count);
        o.addProperty("state", state());
        o.addProperty("upkeep", upkeep());
        o.addProperty("upfull", MagnetLogic.upkeep(GadgetConfig.get(GadgetConfig.MAGNET_UPKEEP), tier, maxRange(tier)));
        o.addProperty("pitem", GadgetConfig.get(GadgetConfig.MAGNET_PER_ITEM));
        o.addProperty("pxp", GadgetConfig.get(GadgetConfig.MAGNET_PER_XP));
        o.addProperty("pulled", pulledItems);
        o.addProperty("pulledxp", pulledXp);
        o.addProperty("edit", canEdit(viewer));
        o.addProperty("owner", ownerName);
        o.addProperty("chan", channel == null ? "" : channel.toString());
        RiftApi.channels().view(channel == null ? new UUID(0, 0) : channel).ifPresent(v -> o.add("cview", channelJson(v)));
        JsonArray list = new JsonArray();
        for (RiftApi.ChannelView v : RiftApi.channels().visibleTo(viewer))
            if (RiftApi.channels().canDraw(v.id(), viewer.getUUID())) list.add(channelJson(v));
        o.add("chans", list);
        return o;
    }

    private static JsonArray ints(int[] values) {
        JsonArray a = new JsonArray();
        for (int v : values) a.add(v);
        return a;
    }

    static JsonObject channelJson(RiftApi.ChannelView v) {
        JsonObject c = dev.restjack.draconicascension.ui.ChannelRows.row(v); // the shared channel list's rows (#93, #156)
        c.addProperty("st", v.stored());
        c.addProperty("cap", v.capacity());
        c.addProperty("in", v.flowIn());
        c.addProperty("on", v.online());
        return c;
    }

    @Override
    public boolean knows(String a) {
        return ACTIONS.contains(a);
    }

    private static final java.util.Set<String> ACTIONS = java.util.Set.of("rad", "off", "box", "boxreset", "on", "items", "xpon", "area", "red",
            "fmode", "fadd", "fdel", "fclear", "push", "chan", "xp", "eject");

    @Override
    public boolean mayChangeScreen(ServerPlayer p) {
        return canEdit(p);
    }

    @Override
    public void action(ServerPlayer player, JsonObject msg) {
        String a = msg.get("a").getAsString();
        if (a.equals("get")) return;
        if (!canEdit(player)) return; // the screen shows "owner's team only"
        if (owner == null) { // placed by a machine or an old save: the first editor claims it
            owner = player.getUUID();
            ownerName = player.getGameProfile().name();
        }
        switch (a) {
            case "rad", "off" -> {
                int axis = MagnetLogic.clamp(msg.get("i").getAsInt(), 0, 2);
                // a step or a typed value (#88); the box is then kept in reach
                int reach = maxRange(tier);
                (a.equals("rad") ? radius : offset)[axis] += MagnetLogic.clamp(msg.get("d").getAsInt(), -2 * reach, 2 * reach);
                MagnetLogic.clampBox(radius, offset, reach);
            }
            case "box" -> { // paste
                JsonArray r = msg.getAsJsonArray("rad"), f = msg.getAsJsonArray("off");
                for (int i = 0; i < 3; i++) {
                    radius[i] = r.get(i).getAsInt();
                    offset[i] = f.get(i).getAsInt();
                }
                MagnetLogic.clampBox(radius, offset, maxRange(tier));
            }
            case "boxreset" -> resetBox();
            case "on" -> enabled = !enabled;
            case "items" -> pullItems = !pullItems;
            case "xpon" -> pullXp = !pullXp;
            case "area" -> showArea = !showArea;
            case "red" -> redstone = RedstoneControl.STANDARD.step(redstone, msg.get("d").getAsInt()); // #482: a Control panel pick is several steps
            case "fmode" -> filterMode = MagnetLogic.clamp(msg.get("v").getAsInt(), 0, 2);
            case "fadd" -> {
                String e = MagnetLogic.entry(msg.get("v").getAsString());
                if (e != null && filter.size() < MagnetLogic.FILTER_MAX && !filter.contains(e)) filter.add(e);
            }
            case "fdel" -> {
                int i = msg.get("i").getAsInt();
                if (i >= 0 && i < filter.size()) filter.remove(i);
            }
            case "fclear" -> filter.clear();
            case "push" -> {
                int i = MagnetLogic.clamp(msg.get("i").getAsInt(), 0, 5);
                push[i] = !push[i];
            }
            case "chan" -> {
                String v = msg.get("v").getAsString();
                if (v.isEmpty()) channel = null;
                else {
                    UUID id = UUID.fromString(v);
                    if (RiftApi.channels().canDraw(id, player.getUUID())) channel = id;
                }
            }
            case "xp" -> { // Take / Store from the shared XP panel (#125); the count is clamped in XpTanks
                if (!xpRequest(player, msg.get("op").getAsInt(), msg.get("n").getAsInt())) return;
            }
            case "eject" -> {
                for (int i = 0; i < SLOTS; i++) {
                    ItemStack s = buffer.getStackInSlot(i).copy();
                    if (s.isEmpty()) continue;
                    player.getInventory().add(s);
                    buffer.setStackInSlot(i, s);
                }
            }
            default -> {
                return;
            }
        }
        setChanged();
        updateBlock();
    }

    /**
     * Take / Store {@code levels} levels (0 = all) for the shared XP panel (#125). The caller checked who may edit.
     * True when any XP moved.
     */
    public boolean xpRequest(ServerPlayer player, int op, int levels) {
        int now = XpTanks.request(player, op, levels, xp, tankSize(tier));
        if (now == xp) return false;
        xp = now;
        return true;
    }

    // ------------------------------------------------------------------ computers (PeripheralMagnet); same checks as the screen

    public void setEnabled(boolean on) { enabled = on; changedByComputer(); }
    /** A cube of radius r around the magnet (the old single range). */
    public void setRange(int r) {
        System.arraycopy(MagnetLogic.radiusFromRange(r, maxRange(tier)), 0, radius, 0, 3);
        Arrays.fill(offset, 0);
        changedByComputer();
    }

    /** Any box; clamped to the tier's reach. */
    public void setBox(int[] rad, int[] off) {
        System.arraycopy(rad, 0, radius, 0, 3);
        System.arraycopy(off, 0, offset, 0, 3);
        MagnetLogic.clampBox(radius, offset, maxRange(tier));
        changedByComputer();
    }
    public int filterMode() { return filterMode; }
    public void setFilterMode(int mode) { filterMode = MagnetLogic.clamp(mode, 0, 2); changedByComputer(); }
    public List<String> filter() { return List.copyOf(filter); }

    /** Adds a filter entry; returns the stored form, or null when it is not a valid entry, already there, or the list is full. */
    public String addFilter(String raw) {
        String e = MagnetLogic.entry(raw);
        if (e == null || filter.contains(e) || filter.size() >= MagnetLogic.FILTER_MAX) return null;
        filter.add(e);
        changedByComputer();
        return e;
    }

    public boolean removeFilter(String raw) {
        String e = MagnetLogic.entry(raw), old = MagnetLogic.normalize(raw); // "#logs" was "#minecraft:logs" before #120
        boolean removed = e != null && filter.remove(e) || old != null && filter.remove(old);
        if (removed) changedByComputer();
        return removed;
    }

    /** Channel by id (null = cable only); refused unless the magnet's owner may draw from it. */
    public boolean setChannel(UUID id) {
        if (id != null && (owner == null || !RiftApi.channels().canDraw(id, owner))) return false;
        channel = id;
        changedByComputer();
        return true;
    }

    public long pulledItems() { return pulledItems; }
    public long pulledXp() { return pulledXp; }

    private void changedByComputer() {
        setChanged();
        updateBlock();
    }

    // ------------------------------------------------------------------ settings, save, item

    /** Box, toggles, filter, faces and channel: what the item, the wrench and the fusion upgrade carry. */
    public CompoundTag settings() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("rad", radius.clone());
        t.putIntArray("off", offset.clone());
        t.putBoolean("on", enabled);
        t.putBoolean("items", pullItems);
        t.putBoolean("xpon", pullXp);
        t.putBoolean("area", showArea);
        t.putInt("red", redstone);
        t.putInt("fmode", filterMode);
        ListTag f = new ListTag();
        filter.forEach(s -> f.add(StringTag.valueOf(s)));
        t.put("filter", f);
        int mask = 0;
        for (int i = 0; i < 6; i++) if (push[i]) mask |= 1 << i;
        t.putInt("push", mask);
        if (channel != null) t.putString("chan", channel.toString());
        return t;
    }

    public void readSettings(CompoundTag t) {
        int reach = maxRange(tier);
        var rad = t.getIntArray("rad").filter(a -> a.length == 3);
        if (rad.isPresent()) {
            System.arraycopy(rad.get(), 0, radius, 0, 3);
            System.arraycopy(t.getIntArray("off").filter(a -> a.length == 3).orElse(new int[3]), 0, offset, 0, 3);
        } else if (t.contains("range")) { // saved before the box (DA 1.4.0): one range = a cube around the magnet
            System.arraycopy(MagnetLogic.radiusFromRange(t.getIntOr("range", reach), reach), 0, radius, 0, 3);
            Arrays.fill(offset, 0);
        }
        MagnetLogic.clampBox(radius, offset, reach);
        enabled = t.getBooleanOr("on", enabled);
        pullItems = t.getBooleanOr("items", pullItems);
        pullXp = t.getBooleanOr("xpon", pullXp);
        // "claims" (the per-magnet switch before 1.8.0) may still be in old saves and items: ignored (M2)
        showArea = t.getBooleanOr("area", showArea);
        redstone = RedstoneControl.STANDARD.load(t.getIntOr("red", redstone));
        filterMode = MagnetLogic.clamp(t.getIntOr("fmode", filterMode), 0, 2);
        t.getList("filter").ifPresent(list -> {
            filter.clear();
            for (int i = 0; i < list.size() && filter.size() < MagnetLogic.FILTER_MAX; i++) {
                String e = MagnetLogic.normalize(list.getStringOr(i, ""));
                if (e != null && !filter.contains(e)) filter.add(e);
            }
        });
        int mask = t.getIntOr("push", -1);
        if (mask >= 0) for (int i = 0; i < 6; i++) push[i] = (mask & (1 << i)) != 0;
        String c = t.getStringOr("chan", "");
        try {
            channel = c.isEmpty() ? null : UUID.fromString(c);
        } catch (IllegalArgumentException e) {
            channel = null;
        }
    }

    @Override
    public boolean saveToItem() {
        return false;
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    /** A fresh magnet: full box, all switches as placed, no filter, push or channel, no XP or energy. */
    boolean isDefault() {
        int r = maxRange(tier);
        for (int i = 0; i < 3; i++) if (radius[i] != r || offset[i] != 0) return false;
        for (boolean p : push) if (p) return false;
        return enabled && pullItems && pullXp && !showArea && filterMode == MagnetLogic.FILTER_OFF && redstone == MagnetLogic.RS_IGNORE
                && filter.isEmpty() && channel == null && xp == 0 && energy.getOPStored() == 0;
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (isDefault()) return; // #106: an untouched magnet gives a plain item that stacks
        CompoundTag t = settings();
        t.putInt("xp", xp);
        t.putLong("e", energy.getOPStored());
        components.set(Gadgets.MAGNET_DATA.get(), CustomData.of(t));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(Gadgets.MAGNET_DATA.get());
        if (d == null) return;
        CompoundTag t = d.copyTag();
        readSettings(t);
        xp = MagnetLogic.clamp(t.getIntOr("xp", 0), 0, tankSize(tier));
        energy.modifyEnergyStored(Math.min(t.getLongOr("e", 0L), energy.getMaxOPStored()) - energy.getOPStored());
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.put("mg", settings());
        tag.putInt("mg_xp", xp);
        tag.put("mg_e", energy.serializeNBT());
        port.save(tag);
        tag.putBoolean("mg_full", full);
        tag.putLong("mg_pi", pulledItems);
        tag.putLong("mg_px", pulledXp);
        if (owner != null) tag.putString("mg_owner", owner.toString());
        tag.putString("mg_owner_name", ownerName);
        if (placedSince >= 0) tag.putLong("mg_since", placedSince);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("mg").ifPresent(this::readSettings);
        xp = Math.max(0, tag.getIntOr("mg_xp", xp));
        tag.getCompound("mg_e").ifPresent(energy::deserializeNBT);
        dev.restjack.draconicascension.EnergyStores.clampToCapacity(energy); // energyBuffer lowered (#165)
        port.load(tag);
        full = tag.getBooleanOr("mg_full", full);
        pulledItems = tag.getLongOr("mg_pi", pulledItems);
        pulledXp = tag.getLongOr("mg_px", pulledXp);
        String o = tag.getStringOr("mg_owner", "");
        try {
            if (!o.isEmpty()) owner = UUID.fromString(o);
        } catch (IllegalArgumentException e) {
            DraconicAscension.LOG.warn("Rift Magnet at {}: bad owner id {}", worldPosition, o);
        }
        ownerName = tag.getStringOr("mg_owner_name", ownerName);
        placedSince = tag.getLongOr("mg_since", -1L);
    }

    /** The buffer drops when the block goes (it is never packed into the item); XP and energy travel on the item. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) dropContents();
        super.preRemoveSideEffects(pos, state);
    }

    private void dropContents() {
        for (int i = 0; i < SLOTS; i++) {
            ItemStack s = buffer.getStackInSlot(i);
            if (!s.isEmpty()) net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, s.copy());
            buffer.setStackInSlot(i, ItemStack.EMPTY);
        }
    }


    // ------------------------------------------------------------------ Crystal Binder links (owner 2026-11-28)

    @Override public java.util.List<BlockPos> getLinks() { return port.links(); }
    @Override public boolean binderUsed(net.minecraft.world.entity.player.Player player, BlockPos linkTarget, Direction sideClicked) { return port.binderUsed(player, linkTarget, sideClicked); }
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
