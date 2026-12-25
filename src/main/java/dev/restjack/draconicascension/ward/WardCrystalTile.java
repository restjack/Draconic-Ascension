package dev.restjack.draconicascension.ward;

import dev.restjack.draconicascension.ui.AlertSender;
import dev.restjack.draconicascension.ui.Alerts;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.lib.Vec3D;
import com.brandon3055.draconicevolution.api.energy.ICrystalLink;
import com.brandon3055.draconicevolution.blocks.energynet.EnergyCrystal;
import com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalBase;
import com.brandon3055.draconicevolution.client.render.effect.CrystalFXBase;
import com.brandon3055.draconicevolution.lib.LoadedLookup;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.Config;
import dev.restjack.draconicascension.fieldcrystal.FieldLogic;
import dev.restjack.draconicascension.team.TeamAccess;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Ward Crystal: a pure sink on the Draconic crystal network (linked with the Crystal Binder, like the Field Crystal).
 * Its buffer IS the grace buffer (graceSeconds of the current draw). Once a second it pays the draw, updates the run
 * state and its WardIndex entry, and keeps its chunk tickets in line. The hooks in WardEvents ask {@link #active()},
 * {@link #opts()} and the filters below.
 */
public class WardCrystalTile extends TileCrystalBase implements dev.restjack.draconicascension.team.Owned,
        dev.restjack.draconicascension.weave.WeaveBuiltIn {
    private static final int MOBS_MAX = 256;

    /** #669: the Weave Relay this crystal is linked to with the Crystal Binder (saved), or null. */
    private @org.jetbrains.annotations.Nullable BlockPos weaveRelay;
    /** #669: when it last turned a mob away (game time, -1 never; not saved) and what its Weave ports last gave. */
    private long lastBlocked = -1;
    private int weaveSent = -1;

    // Settings (saved; the ones the renderer needs are synced through the update tag)
    private final LongLinkedOpenHashSet warded = new LongLinkedOpenHashSet();
    private final LongLinkedOpenHashSet loaded = new LongLinkedOpenHashSet();
    /**
     * When each warded chunk was painted (game time; the crystal's place time for the chunks it came with). A machine or
     * link that was already there keeps working for its owner ({@link #guardsSince}). Not in the item or a pattern: a
     * moved or copied crystal starts again from where it is put. Saved; a save from before has none, and its chunks
     * count as warded from the start.
     */
    private final Long2LongOpenHashMap since = new Long2LongOpenHashMap();
    private int opts = WardLogic.DEFAULT_OPTS;
    private int listMode = WardLogic.LIST_OFF;
    private final Set<String> mobs = new LinkedHashSet<>();
    /** {@link #mobs} as entity types, for the spawn hook (audit L13); rebuilt whenever the list changes or loads. */
    private final Set<EntityType<?>> mobTypes = new java.util.HashSet<>();
    private int redstone = WardLogic.RS_IGNORE;
    private int share = WardLogic.SHARE_TEAM_EDIT;
    private boolean ownerLock;
    private UUID owner;
    private String ownerName = "";

    // Run state (synced)
    private int state = WardLogic.RUN;
    private long draw;
    private boolean clearDone;

    // Runtime (server)
    private int timer;
    private boolean signal;
    private int capRefused;
    /** Seconds to the next "drop other teams' claimed chunks" pass; 0 = on the first second after load (audit L2). */
    private int claimCheck;
    /** Seconds in a row the ward has been DOWN or OFF (saved): the own-chunk ticket goes after 10 minutes (audit L22). */
    private int stoppedSeconds;
    /** #167: the low-power alert rings once when the ward turns low (the shared {@link Alerts.Edge}), not every 5 s. */
    private final Alerts.Edge lowEdge = new Alerts.Edge();
    /** Buffer right after last second's payment, and what the network put in since (OP per tick). */
    private long lastAfter = -1, netIn;
    private final Long2IntOpenHashMap chunkNow = new Long2IntOpenHashMap(), chunkLast = new Long2IntOpenHashMap();
    private final Object2IntOpenHashMap<String> mobNow = new Object2IntOpenHashMap<>(), mobLast = new Object2IntOpenHashMap<>();
    private final int[] spark = new int[30];
    private int minuteTicks, minutesRun;
    private long total;
    /**
     * #110 Food, #662: the food put into the crystal, as the stacks that went in (saved; dropped as they are when broken),
     * at most {@link WardLife#FOOD_STACKS} stacks and {@link #foodCapacity} points. {@link #foodPoints} is their worth.
     */
    private final List<ItemStack> food = new ArrayList<>();
    private int foodPoints;
    /** Players helped: air refills and food points given, counted over the last second (screen only). */
    private int airCount, fedCount, lastAir, lastFed;

    public WardCrystalTile(BlockPos pos, BlockState blockState) {
        super(WardCrystals.TILE.get(), blockState.getBlock() instanceof WardCrystalBlock b ? b.techLevel : TechLevel.DRACONIUM, pos, blockState);
        warded.add(WardLogic.key(0, 0));
        long cap = WardLogic.bufferFor(Config.ward(), currentCost());
        opStorage.setCapacity(cap).setMaxTransfer(cap);
        timer = Math.floorMod(pos.hashCode(), 20);
    }

    private WardLogic.Tuning tuning() {
        return Config.ward();
    }

    // ------------------------------------------------------------------ Draconic network behaviour (same as the Field Crystal)

    @Override
    public EnergyCrystal.CrystalType getCrystalType() {
        return EnergyCrystal.CrystalType.CRYSTAL_IO;
    }

    @Override
    public int maxLinks() {
        return FieldLogic.links(getTier());
    }

    @Override
    public int balanceMode() {
        return 0;
    }

    @Override
    public void balanceLinkedDevices() {
        if (level.isClientSide()) return;
        for (BlockPos linked : new ArrayList<>(getLinks())) {
            if (LoadedLookup.isLoaded(level, linked) && !(LoadedLookup.blockEntity(level, linked) instanceof ICrystalLink)) {
                breakLink(linked);
                return;
            }
        }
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
        return new Vec3D(worldPosition.getX() + 0.5, worldPosition.getY() + 0.54, worldPosition.getZ() + 0.5);
    }

    @Override
    public boolean renderBeamTermination() {
        return true;
    }

    // ------------------------------------------------------------------ lifecycle

    /** Who just placed this crystal: set in onTilePlaced, used once by applyImplicitComponents (which runs right after). */
    private ServerPlayer placer;

    @Override
    public void onTilePlaced(BlockPlaceContext context, BlockState state) {
        super.onTilePlaced(context, state);
        if (context.getPlayer() != null) {
            owner = context.getPlayer().getUUID();
            ownerName = context.getPlayer().getGameProfile().name();
        }
        refreshPower();
        if (context.getPlayer() instanceof ServerPlayer sp) {
            placer = sp;
            for (WardCrystalTile w : WardIndex.at(level, cx(), cz()))
                if (w != this) {
                    Feedback.chat(sp, getBlockState().getBlock().getName(), sameTeam(w, sp.getUUID())
                            ? Feedback.line(Feedback.Kind.NOTICE, "msg.draconicascension.ward_crystal.placed_overlap", w.getBlockState().getBlock().getName(),
                            w.worldPosition.getX(), w.worldPosition.getY(), w.worldPosition.getZ())
                            : Feedback.line(Feedback.Kind.NOTICE, "msg.draconicascension.ward_crystal.placed_overlap_other"));
                    break;
                }
        }
    }

    /** Is {@code w} owned by the viewer's team (privacy rule: other teams' wards show no position, owner or locate)? */
    private static boolean sameTeam(WardCrystalTile w, UUID viewer) {
        // issue #14: the shared team rule (FTB Teams, scoreboard team or /rift party), not FTB Teams alone
        return w.owner != null && TeamAccess.sameTeam(w.level == null ? null : w.level.getServer(), w.owner, viewer);
    }

    // ------------------------------------------------------------------ settings that travel (item component, copy / paste)

    /** Filters, toggles and the chunk pattern (offsets from the crystal's chunk, so it can move). */
    public CompoundTag settingsTag() {
        CompoundTag t = new CompoundTag();
        t.putLongArray("w", warded.toLongArray());
        t.putLongArray("ld", loaded.toLongArray());
        t.putInt("opts", opts);
        t.putInt("ov", WardLogic.OPTS_VERSION);
        t.putInt("list", listMode);
        t.putString("mobs", String.join(",", mobs));
        t.putInt("red", redstone);
        t.putInt("share", share);
        t.putBoolean("lock", ownerLock);
        t.putInt("tier", getTier());
        if (creative()) t.putBoolean("creative", true); // #193: the clipboard line names it Creative
        return t;
    }

    private boolean isDefault() {
        return warded.size() == 1 && loaded.isEmpty() && opts == WardLogic.DEFAULT_OPTS && listMode == WardLogic.LIST_OFF && mobs.isEmpty()
                && redstone == WardLogic.RS_IGNORE && share == WardLogic.SHARE_TEAM_EDIT && !ownerLock;
    }

    /**
     * Apply saved settings. Filters and toggles always; the pattern only when {@code pattern} (shifted to this crystal, trimmed
     * to reach / budget, skipping other crystals' chunks and other teams' claims); sharing + lock only when {@code sharing}.
     * Returns what happened to the pattern, or null when it was not applied.
     */
    public WardLogic.Applied applySettings(CompoundTag tag, boolean pattern, boolean sharing) {
        WardLogic.Tuning t = tuning();
        if (tag.contains("opts")) opts = WardLogic.loadOpts(tag.getIntOr("opts", opts), tag.getIntOr("ov", 0));
        if (!t.playerLockAllowed()) opts &= ~WardLogic.TP_PLAYER;
        if (!t.loadingAllowed()) opts &= ~WardLogic.LOADING;
        listMode = WardLogic.clamp(tag.getIntOr("list", listMode), 0, 2);
        mobs.clear();
        for (String s : tag.getStringOr("mobs", "").split(",")) if (!s.isBlank() && mobs.size() < MOBS_MAX) mobs.add(s);
        rebuildMobTypes();
        redstone = RedstoneControl.STANDARD.load(tag.getIntOr("red", redstone));
        if (sharing) {
            share = WardLogic.clamp(tag.getIntOr("share", share), 0, 2);
            ownerLock = tag.getBooleanOr("lock", ownerLock);
        }
        WardLogic.Applied a = null;
        if (pattern) {
            a = WardLogic.applyPattern(t, getTier(), tag.getLongArray("w").orElse(new long[0]),
                    k -> otherClaim(WardLogic.dx(k), WardLogic.dz(k)), k -> otherWard(WardLogic.dx(k), WardLogic.dz(k)));
            warded.clear();
            for (long k : a.kept()) warded.add(k);
            loaded.clear();
            if (loading()) for (long k : tag.getLongArray("ld").orElse(new long[0]))
                if (k != WardLogic.key(0, 0) && warded.contains(k) && loaded.size() < t.extraLoaded()[getTier()]) loaded.add(k);
        } else if (!loading()) loaded.clear();
        clearDone = false;
        changed();
        return a;
    }

    /** Back to a fresh crystal (owner kept): shift + right-click with an empty hand, or the screen's Reset button. */
    public void resetSettings() {
        warded.clear();
        warded.add(WardLogic.key(0, 0));
        loaded.clear();
        opts = WardLogic.DEFAULT_OPTS;
        listMode = WardLogic.LIST_OFF;
        mobs.clear();
        rebuildMobTypes();
        redstone = WardLogic.RS_IGNORE;
        share = WardLogic.SHARE_TEAM_EDIT;
        ownerLock = false;
        clearDone = false;
        changed();
    }

    private void changed() {
        if (!(level instanceof ServerLevel sl)) return;
        reindex();
        refreshPower();
        syncTickets(sl);
        updateBlock();
        setChanged();
    }

    /** Chat line for a re-applied pattern: "20 / 25 chunks (3 outside reach, 2 warded by another crystal)". */
    static MutableComponent appliedText(String key, WardLogic.Applied a) {
        List<String> why = new ArrayList<>();
        String p = "msg.draconicascension.ward_crystal.skip.";
        if (a.outOfReach() > 0) why.add(Component.translatable(p + "reach", a.outOfReach()).getString());
        if (a.noBudget() > 0) why.add(Component.translatable(p + "budget", a.noBudget()).getString());
        if (a.otherWard() > 0) why.add(Component.translatable(p + "ward", a.otherWard()).getString());
        if (a.otherClaim() > 0) why.add(Component.translatable(p + "claim", a.otherClaim()).getString());
        return Component.translatable(key, a.kept().length, a.total(), why.isEmpty() ? "" : " (" + String.join(", ", why) + ")");
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!isDefault()) components.set(WardCrystals.SETTINGS.get(), CustomData.of(settingsTag()));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(WardCrystals.SETTINGS.get()); // read always, so the component is not kept on the block
        ServerPlayer p = placer;
        placer = null;
        if (d == null || !(level instanceof ServerLevel)) return;
        WardLogic.Applied a = applySettings(d.copyTag(), true, true);
        if (p == null) return;
        boolean all = a.kept().length == a.total();
        Feedback.chat(p, getBlockState().getBlock().getName(), Feedback.line(all ? Feedback.Kind.DONE : Feedback.Kind.NOTICE, appliedText("msg.draconicascension.ward_crystal.restored", a)));
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) {
            reindex();
            dev.restjack.draconicascension.weave.WeaveBuiltIns.changed(level, worldPosition, this); // #669: its Relay reads it again
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        WardIndex.remove(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        WardIndex.remove(this);
    }

    /** Called by the block when it is broken (not on unload): give back every ticket. */
    void onBroken() {
        WardIndex.remove(this);
        WardRegistry.gone(this); // #547
        if (level instanceof ServerLevel sl) WardTickets.releaseAll(sl, worldPosition);
    }

    private int cx() {
        return worldPosition.getX() >> 4;
    }

    private int cz() {
        return worldPosition.getZ() >> 4;
    }

    private void reindex() {
        stampSince();
        long[] abs = new long[warded.size()];
        int i = 0;
        for (long k : warded) abs[i++] = ChunkPos.pack(cx() + WardLogic.dx(k), cz() + WardLogic.dz(k));
        WardIndex.put(this, abs);
        WardRegistry.seen(this); // #547: /da ward list also finds it while its chunk is not loaded
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl)) return;
        topUp();
        if (++minuteTicks >= 1200) rollMinute();
        lifeSupport(sl, timer + 1 >= 20);
        if (++timer >= 20) {
            timer = 0;
            signal = level.hasNeighborSignal(worldPosition);
            second(sl);
        }
        topUp(); // #308: Creative refills after this tick's payments too, so no one sees it a second short
    }

    private long currentCost() {
        return WardLogic.cost(tuning(), warded.size(), costUnits(), opts, loading() ? loaded.size() : 0);
    }

    /** Warded chunks counted for cost: a chunk N wards cover counts 1/N here (overlapping wards split the cost). */
    public double costUnits() {
        if (!(level instanceof ServerLevel)) return warded.size();
        double u = 0;
        for (long k : warded) u += 1.0 / Math.max(1, WardIndex.at(level, cx() + WardLogic.dx(k), cz() + WardLogic.dz(k)).length);
        return u;
    }

    private boolean loading() {
        return WardLogic.has(opts, WardLogic.LOADING) && tuning().loadingAllowed();
    }

    /** Creative Ward Crystal (#181). */
    public boolean creative() {
        return getBlockState().getBlock() instanceof WardCrystalBlock b && b.creative;
    }

    /** Creative (#181): a full buffer at all times, so the ward never pays from its own power. */
    private void topUp() {
        if (creative()) opStorage.modifyEnergyStored(opStorage.getMaxEnergyStored() - opStorage.getEnergyStored());
    }

    /** Keep the buffer at graceSeconds of the current draw. */
    private void refreshPower() {
        draw = currentCost();
        long cap = WardLogic.bufferFor(tuning(), draw) + WardLife.reserve(life(), WardLogic.has(opts, WardLogic.OXYGEN), WardLogic.has(opts, WardLogic.FOOD));
        opStorage.setCapacity(cap).setMaxTransfer(cap);
        if (opStorage.getEnergyStored() > cap) opStorage.modifyEnergyStored(cap - opStorage.getEnergyStored());
    }

    private void second(ServerLevel sl) {
        if (claimCheck-- <= 0) {
            claimCheck = CLAIM_CHECK_SECONDS - 1;
            if (tuning().respectClaims() && dropClaimed()) {
                reindex();
                updateBlock();
                setChanged();
            }
        }
        refreshPower();
        topUp();
        long pay = draw * 20;
        int before = state;
        state = WardLogic.nextState(tuning(), state, WardLogic.redstoneAllows(redstone, signal), opStorage.getEnergyStored(), opStorage.getMaxEnergyStored(), pay);
        long before0 = opStorage.getEnergyStored();
        netIn = lastAfter < 0 ? 0 : Math.max(0, (before0 - lastAfter) / 20);
        if (WardLogic.pays(state)) opStorage.modifyEnergyStored(-pay);
        lastAfter = opStorage.getEnergyStored();
        if (WardLogic.pays(before) != active()) WardIndex.changed(); // #192: Weave Threads check again
        if (!active()) clearDone = false;
        int stoppedBefore = stoppedSeconds;
        stoppedSeconds = active() ? 0 : (int) Math.min(Integer.MAX_VALUE - 1L, stoppedSeconds + 1L);
        if (stoppedBefore != stoppedSeconds && (stoppedSeconds == 0 || stoppedSeconds == WardLogic.OWN_TICKET_GRACE)) setChanged();
        if (active() && !clearDone && WardLogic.has(opts, WardLogic.CLEAR)) clearHostiles(sl);
        if (lowEdge.check(state == WardLogic.LOW, sl.getGameTime())) alertLow(sl);
        weaveSecond(sl);
        syncTickets(sl);
        if (before != state) {
            updateBlock();
            setChanged();
        }
    }

    private static final int CLAIM_CHECK_SECONDS = 30;

    /**
     * respectClaims: drop warded (and loaded) chunks another team has claimed since they were painted. The own chunk stays.
     * Returns true when something was dropped.
     */
    private boolean dropClaimed() {
        long own = WardLogic.key(0, 0);
        LongArrayList gone = new LongArrayList();
        for (long k : warded) if (k != own && otherClaim(WardLogic.dx(k), WardLogic.dz(k))) gone.add(k);
        for (long k : gone) {
            warded.remove(k);
            loaded.remove(k);
        }
        if (!gone.isEmpty())
            dev.restjack.draconicascension.DraconicAscension.LOG.info("Ward Crystal at {}: dropped {} chunk(s) another team claimed", worldPosition, gone.size());
        return !gone.isEmpty();
    }

    /** The ward acts (filters, locks, guard) only while it is paying. */
    public boolean active() {
        return WardLogic.pays(state);
    }

    public int opts() {
        return opts;
    }

    public int state() {
        return state;
    }

    private void syncTickets(ServerLevel sl) {
        long[] wanted;
        if (!loading()) wanted = new long[0];
        else {
            LongArrayList w = new LongArrayList();
            if (WardLogic.keepOwnTicket(state, stoppedSeconds)) w.add(ChunkPos.pack(cx(), cz()));
            if (active()) for (long k : loaded) w.add(ChunkPos.pack(cx() + WardLogic.dx(k), cz() + WardLogic.dz(k)));
            wanted = w.toLongArray();
        }
        capRefused = WardTickets.sync(sl, worldPosition, wanted);
    }

    /**
     * The low-power warning (#133), on the shared alerts since #167 ({@link AlertSender}): chat and toast to the owner,
     * and to the online team with "Also to my team" on ({@link WardLogic#alertBits}), wherever they are.
     */
    private void alertLow(ServerLevel sl) {
        int bits = WardLogic.alertBits(opts);
        if (bits == 0 || owner == null) return;
        AlertSender.send(sl.getServer(), owner, bits, getBlockState().getBlock().getName(),
                Component.translatable("msg.draconicascension.ward_crystal.alert_at", worldPosition.getX(), worldPosition.getY(), worldPosition.getZ()),
                Component.translatable("msg.draconicascension.ward_crystal.alert_low", NumberFormat.duration(WardLogic.secondsLeft(opStorage.getEnergyStored(), draw))),
                ChatFormatting.GOLD);
    }

    /** One-time: remove natural hostiles (never tamed, named, bosses or persistent ones) in loaded warded chunks. */
    private void clearHostiles(ServerLevel sl) {
        long price = WardLogic.clearCost(tuning(), warded.size());
        if (opStorage.getEnergyStored() < price) return; // try again next second
        opStorage.modifyEnergyStored(-price);
        clearDone = true;
        int removed = 0;
        for (long k : warded) {
            int x = cx() + WardLogic.dx(k), z = cz() + WardLogic.dz(k);
            if (!sl.hasChunk(x, z)) continue;
            AABB box = new AABB(x << 4, sl.getMinY(), z << 4, (x << 4) + 16, sl.getMaxY() + 1, (z << 4) + 16);
            for (var mob : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, box, WardEvents::clearable)) {
                mob.discard();
                removed++;
            }
        }
        if (removed > 0) dev.restjack.draconicascension.DraconicAscension.LOG.debug("Ward Crystal at {} cleared {} hostiles", worldPosition, removed);
    }

    // ------------------------------------------------------------------ Oxygen and Food (#110, moved from the Field Crystal)

    private static WardLife.Tuning life() {
        return dev.restjack.draconicascension.gadget.GadgetConfig.wardLife();
    }

    public int foodCapacity() {
        return WardLife.foodCapacity(getTier(), life().foodPerTier());
    }

    public int foodPoints() {
        return foodPoints;
    }

    /** Gives each newly warded chunk the time now and forgets the times of chunks no longer warded. */
    private void stampSince() {
        if (level == null) return;
        long now = level.getGameTime();
        for (long k : warded) if (!since.containsKey(k)) since.put(k, now);
        if (since.size() > warded.size()) since.keySet().removeIf(k -> !warded.contains(k));
    }

    /** When the chunk {@code (chunkX, chunkZ)} was warded by this crystal (game time), or {@link Long#MAX_VALUE} when it is not. */
    public long wardedSince(int chunkX, int chunkZ) {
        long k = WardLogic.key(chunkX - cx(), chunkZ - cz());
        if (!warded.contains(k)) return Long.MAX_VALUE;
        return since.getOrDefault(k, level == null ? 0 : level.getGameTime());
    }

    /**
     * Does this crystal guard the chunk {@code (chunkX, chunkZ)} against a machine or link set up at game time
     * {@code from}? Only when the chunk was warded first (at the same tick or before): what stood there before the
     * ward keeps working. {@link Long#MAX_VALUE} asks about something new (a link being made now).
     */
    public boolean guardsSince(int chunkX, int chunkZ, long from) {
        return wardedSince(chunkX, chunkZ) <= from;
    }

    /** Is this block inside one of this crystal's warded chunks? */
    public boolean wards(BlockPos at) {
        return warded.contains(WardLogic.key((at.getX() >> 4) - cx(), (at.getZ() >> 4) - cz()));
    }

    /**
     * Players in warded chunks, while the ward runs: air every tick (only while it is below max), food once a second.
     * Paid from the buffer above one second of the ward's own draw. Spectators and creative players are left alone.
     */
    private void lifeSupport(ServerLevel sl, boolean second) {
        if (second) {
            lastAir = airCount;
            lastFed = fedCount;
            airCount = fedCount = 0;
        }
        WardLife.Tuning t = life();
        boolean ox = WardLogic.has(opts, WardLogic.OXYGEN) && t.oxygenAllowed();
        boolean fd = second && WardLogic.has(opts, WardLogic.FOOD) && t.foodAllowed() && foodPoints > 0;
        if ((!ox && !fd) || !active()) return;
        for (ServerPlayer p : sl.players()) {
            if (p.isSpectator() || p.isCreative() || !p.isAlive() || !wards(p.blockPosition())) continue;
            if (ox && WardLife.refillAir(p.getAirSupply(), p.getMaxAirSupply(), WardLife.spendable(opStorage.getOPStored(), draw), t.oxygenOp())) {
                p.setAirSupply(p.getMaxAirSupply());
                opStorage.modifyEnergyStored(-t.oxygenOp());
                airCount++;
            }
            if (fd && foodPoints > 0) feed(p, t);
        }
    }

    /** #662: feed one hungry player whole stored food items, each paid at its points ({@link WardLife#eatPick}). */
    void feed(ServerPlayer p, WardLife.Tuning t) {
        var data = p.getFoodData();
        for (int guard = 0; guard < WardLife.FULL_BAR && !food.isEmpty(); guard++) {
            int[] nut = new int[food.size()];
            for (int i = 0; i < nut.length; i++) nut[i] = foodValue(food.get(i));
            int i = WardLife.eatPick(data.getFoodLevel(), nut, WardLife.spendable(opStorage.getOPStored(), draw), t.foodOp());
            if (i < 0) return;
            ItemStack st = food.get(i);
            FoodProperties f = st.get(DataComponents.FOOD);
            int lvl = Math.min(WardLife.FULL_BAR, data.getFoodLevel() + nut[i]);
            data.setFoodLevel(lvl);
            data.setSaturation(Math.min(lvl, data.getSaturationLevel() + (f == null ? 0 : f.saturation())));
            st.shrink(1);
            if (st.isEmpty()) food.remove(i);
            foodPoints -= nut[i];
            opStorage.modifyEnergyStored(-t.foodOp() * nut[i]);
            fedCount += nut[i];
            setChanged();
        }
    }

    /**
     * Hunger points one item of this stack is worth, or 0 if the crystal does not take it: not food, leaves a bowl /
     * bottle, or (#662) has more effects than hunger and saturation ({@link #hasEatEffects}). Stored stacks worth 0 (old
     * saves) are never fed and count for no points; they stay in the store and drop when the crystal is broken.
     */
    public static int foodValue(ItemStack stack) {
        FoodProperties f = stack.get(DataComponents.FOOD);
        if (f == null || f.nutrition() <= 0 || stack.has(DataComponents.USE_REMAINDER) || hasEatEffects(stack)) return 0;
        return f.nutrition();
    }

    /**
     * #662: true when eating this item does more than give hunger and saturation (feeding gives only those, so the effect
     * would be lost): an on-eat effect of its consumable (status effects, even by chance like rotten flesh or raw
     * chicken; clearing or removing effects; chorus fruit's teleport; anything but a sound), or another eat listener
     * than the food itself (suspicious stew's effects, potion contents, an ominous bottle's amplifier).
     */
    public static boolean hasEatEffects(ItemStack stack) {
        net.minecraft.world.item.component.Consumable c = stack.get(DataComponents.CONSUMABLE);
        if (c != null) for (var e : c.onConsumeEffects())
            if (!(e instanceof net.minecraft.world.item.consume_effects.PlaySoundConsumeEffect)) return true;
        for (var t : stack.getComponents())
            if (t.value() instanceof net.minecraft.world.item.component.ConsumableListener && !(t.value() instanceof FoodProperties)) return true;
        return false;
    }

    /** #662: food the crystal refuses only for its effects (a golden apple, chorus fruit, a spider eye): says so on a click. */
    public static boolean refusedForEffects(ItemStack stack) {
        FoodProperties f = stack.get(DataComponents.FOOD);
        return f != null && f.nutrition() > 0 && !stack.has(DataComponents.USE_REMAINDER) && hasEatEffects(stack);
    }

    /** #662: the stored food, as the stacks that went in (a copy). */
    public List<ItemStack> foodStacks() {
        return food.stream().map(ItemStack::copy).toList();
    }

    /** #662: how many more of this item the stack room holds (same item and components on top, then new stacks). */
    private int stackRoom(ItemStack stack) {
        int max = stack.getMaxStackSize(), room = (WardLife.FOOD_STACKS - food.size()) * max;
        for (ItemStack s : food) if (ItemStack.isSameItemSameComponents(s, stack)) room += Math.max(0, max - s.getCount());
        return room;
    }

    /** #662: put {@code n} of the stack in, on top of the same food first; {@code force} ignores the stack cap (old data only). */
    private void addFood(ItemStack stack, int n, boolean force) {
        int max = stack.getMaxStackSize();
        for (ItemStack s : food) {
            if (n <= 0) break;
            if (!ItemStack.isSameItemSameComponents(s, stack) || s.getCount() >= max) continue;
            int k = Math.min(n, max - s.getCount());
            s.grow(k);
            n -= k;
        }
        while (n > 0 && (force || food.size() < WardLife.FOOD_STACKS)) {
            int k = Math.min(n, max);
            food.add(stack.copyWithCount(k));
            n -= k;
        }
        recountFood();
    }

    private void recountFood() {
        int p = 0;
        for (ItemStack s : food) p += foodValue(s) * s.getCount();
        foodPoints = p;
    }

    /** Put up to {@code count} of the stack into the food store; returns how many were (or would be) taken. Whole items only (#662). */
    public int absorbFood(ItemStack stack, int count, boolean simulate) {
        if (!life().foodAllowed()) return 0;
        int nut = foodValue(stack);
        int n = Math.min(WardLife.foodItemsThatFit(foodPoints, foodCapacity(), nut, count), stackRoom(stack));
        if (n > 0 && !simulate) {
            addFood(stack, n, false);
            setChanged();
        }
        return n;
    }

    /** Insert for {@code LoadMigrations.moveOrDrop}: takes what fits, returns the rest. */
    public ItemStack insertFood(ItemStack stack) {
        int n = absorbFood(stack, stack.getCount(), false);
        ItemStack rest = stack.copy();
        rest.shrink(n);
        return rest;
    }

    /** Turn options on (never off), e.g. an old Field Crystal's Oxygen / Food (#110). Returns the flags that were newly set. */
    public int addOpts(int flags) {
        int add = flags & ~opts & ((WardLogic.LAST_OPT << 1) - 1);
        if (add != 0) {
            opts |= add;
            changed();
        }
        return add;
    }

    /** Hoppers and pipes: insert-only, food only. Each item goes straight into the store. */
    public final ResourceHandler<ItemResource> foodInput = new FoodInput();

    private final class FoodInput extends SnapshotJournal<List<ItemStack>> implements ResourceHandler<ItemResource> {
        @Override public int size() { return 1; }
        @Override public ItemResource getResource(int index) { return ItemResource.EMPTY; }
        @Override public long getAmountAsLong(int index) { return 0; }
        @Override public long getCapacityAsLong(int index, ItemResource resource) { return 64; }
        @Override public boolean isValid(int index, ItemResource resource) { return life().foodAllowed() && foodValue(resource.toStack()) > 0; }
        @Override public int extract(int index, ItemResource resource, int amount, TransactionContext tx) { return 0; }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext tx) {
            if (resource.isEmpty() || amount <= 0 || !isValid(index, resource)) return 0;
            ItemStack stack = resource.toStack();
            int n = absorbFood(stack, amount, true);
            if (n <= 0) return 0;
            updateSnapshots(tx);
            absorbFood(stack, n, false);
            return n;
        }

        @Override protected List<ItemStack> createSnapshot() { return foodStacks(); }

        @Override
        protected void revertToSnapshot(List<ItemStack> snap) {
            food.clear();
            for (ItemStack s : snap) food.add(s.copy());
            recountFood();
        }

        @Override protected void onRootCommit(List<ItemStack> original) { setChanged(); }
    }

    /** Broken (by a player, an explosion, /setblock): the stored food drops as the stacks that went in (#662). */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel) {
            dropFood();
            dev.restjack.draconicascension.weave.WeaveBuiltIns.broken(level, worldPosition, this); // #669: its Weave link goes on both ends
        }
        super.preRemoveSideEffects(pos, state);
    }

    private void dropFood() {
        if (food.isEmpty() || level == null) return;
        List<ItemStack> out = new ArrayList<>(food);
        food.clear();
        foodPoints = 0;
        for (ItemStack s : out)
            net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, s);
    }

    // ------------------------------------------------------------------ #669: a built-in crystal on the Crystal Weave

    /** Once a second: its Relay hears when the threat or low-power port changes; a Relay that dropped it is forgotten. */
    private void weaveSecond(ServerLevel sl) {
        if (weaveRelay == null) return;
        dev.restjack.draconicascension.weave.WeaveBuiltIns.check(sl, worldPosition, this);
        int now = weaveSignal(dev.restjack.draconicascension.weave.WeaveBuiltIns.WARD_THREAT) | weaveSignal(dev.restjack.draconicascension.weave.WeaveBuiltIns.WARD_LOW) << 4;
        if (now == weaveSent) return;
        weaveSent = now;
        dev.restjack.draconicascension.weave.WeaveBuiltIns.changed(sl, worldPosition, this);
    }

    @Override
    public dev.restjack.draconicascension.weave.WeaveBuiltIns.Kind weaveKind() {
        return dev.restjack.draconicascension.weave.WeaveBuiltIns.WARD;
    }

    @Override
    public int weaveTier() {
        return getTier();
    }

    @Override
    public @org.jetbrains.annotations.Nullable BlockPos weaveRelay() {
        return weaveRelay;
    }

    @Override
    public void setWeaveRelay(@org.jetbrains.annotations.Nullable BlockPos relay) {
        weaveRelay = relay == null ? null : relay.immutable();
        weaveSent = -1;
        setChanged();
    }

    @Override
    public boolean weaveMayEdit(ServerPlayer p) {
        return canEdit(p);
    }

    @Override
    public String weaveOwnerName() {
        return ownerName;
    }

    @Override
    public int weaveSignal(int port) {
        return switch (port) {
            case dev.restjack.draconicascension.weave.WeaveBuiltIns.WARD_THREAT ->
                    dev.restjack.draconicascension.weave.WeaveBuiltIns.wardThreat(active(), lastBlocked, level == null ? 0 : level.getGameTime());
            case dev.restjack.draconicascension.weave.WeaveBuiltIns.WARD_LOW -> dev.restjack.draconicascension.weave.WeaveBuiltIns.wardLow(state);
            default -> 0;
        };
    }

    @Override
    public @org.jetbrains.annotations.Nullable ResourceHandler<ItemResource> weaveItems(int port) {
        return port == dev.restjack.draconicascension.weave.WeaveBuiltIns.WARD_FOOD ? foodInput : null;
    }

    /** GameTests (#669): as if the ward had just turned a mob away. */
    public void testBlocked() {
        if (level != null) lastBlocked = level.getGameTime();
    }

    // ------------------------------------------------------------------ hooks (WardEvents)

    public boolean blocksSpawn(EntityType<?> type, int group, int reason, boolean boss) {
        boolean inList = listMode != WardLogic.LIST_OFF && mobTypes.contains(type);
        return WardLogic.blocksSpawn(opts, listMode, inList, group, reason, boss);
    }

    /** The mob list as types; ids not (or no longer) registered are kept in {@link #mobs} but match nothing. */
    private void rebuildMobTypes() {
        mobTypes.clear();
        for (String id : mobs) {
            Identifier rl = Identifier.tryParse(id);
            if (rl != null) BuiltInRegistries.ENTITY_TYPE.getOptional(rl).ifPresent(mobTypes::add);
        }
    }

    public void countBlocked(int chunkX, int chunkZ, EntityType<?> type) {
        if (level != null) lastBlocked = level.getGameTime(); // #669: the Weave threat port
        chunkNow.addTo(WardLogic.key(chunkX - cx(), chunkZ - cz()), 1);
        mobNow.addTo(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString(), 1);
        total++;
    }

    private void rollMinute() {
        minuteTicks = 0;
        int sum = 0;
        for (int v : chunkNow.values()) sum += v;
        System.arraycopy(spark, 1, spark, 0, spark.length - 1);
        spark[spark.length - 1] = sum;
        chunkLast.clear();
        chunkLast.putAll(chunkNow);
        chunkNow.clear();
        mobLast.clear();
        mobLast.putAll(mobNow);
        mobNow.clear();
        minutesRun++;
    }

    /** Blocked per minute: the last full minute, or the running count during the first minute. */
    private Long2IntOpenHashMap chunkRates() {
        return minutesRun > 0 ? chunkLast : chunkNow;
    }

    private Object2IntOpenHashMap<String> mobRates() {
        return minutesRun > 0 ? mobLast : mobNow;
    }

    // ------------------------------------------------------------------ interaction + HUD

    /** #665: a second sneak-click within this many ticks of the first resets the crystal. */
    static final int RESET_CONFIRM_TICKS = 60;
    /** #665: who sneak-clicked last and until when (game time) a second click resets; not saved. */
    private UUID resetAsker;
    private long resetUntil;

    /**
     * #665: a sneak-click with an empty hand: true when it is this player's second one within {@link #RESET_CONFIRM_TICKS}
     * (the reset goes ahead); otherwise it starts the wait and returns false.
     */
    boolean resetArmed(ServerPlayer sp) {
        long now = sp.level().getGameTime();
        if (sp.getUUID().equals(resetAsker) && now <= resetUntil) {
            resetAsker = null;
            return true;
        }
        resetAsker = sp.getUUID();
        resetUntil = now + RESET_CONFIRM_TICKS;
        return false;
    }

    @Override
    public InteractionResult onBlockUse(BlockState blockState, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (life().foodAllowed() && foodValue(held) > 0) { // right-click with food: fill the food store instead of opening the screen
            if (player instanceof ServerPlayer sp) {
                int n = absorbFood(held, held.getCount(), false);
                if (n > 0 && !sp.getAbilities().instabuild) held.shrink(n);
                Feedback.bar(sp, n > 0 ? Feedback.Kind.DONE : Feedback.Kind.NOTICE, n > 0 ? "msg.draconicascension.ward_crystal.food_added" : "msg.draconicascension.ward_crystal.food_full",
                        foodPoints, foodCapacity());
            }
            return InteractionResult.SUCCESS;
        }
        if (life().foodAllowed() && refusedForEffects(held)) { // #662: feeding gives only hunger and saturation
            if (player instanceof ServerPlayer sp) Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.ward_crystal.food_effects");
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
            if (player instanceof ServerPlayer sp && hand == InteractionHand.MAIN_HAND) {
                if (!canEdit(sp)) Feedback.bar(sp, refusal());
                else if (!resetArmed(sp)) { // #665: the first sneak-click only asks
                    Feedback.bar(sp, Feedback.Kind.NOTICE, "msg.draconicascension.ward_crystal.reset_confirm", NumberFormat.duration(RESET_CONFIRM_TICKS / 20));
                } else {
                    resetSettings();
                    Feedback.bar(sp, Feedback.Kind.DONE, "msg.draconicascension.ward_crystal.reset");
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (level.isClientSide() && hand == InteractionHand.MAIN_HAND) WardCrystals.openScreen.accept(worldPosition);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void addDisplayData(List<Component> displayList) {
        super.addDisplayData(displayList);
        String k = switch (state) {
            case WardLogic.LOW -> "low";
            case WardLogic.DOWN -> "down";
            case WardLogic.OFF -> "off";
            default -> "run";
        };
        displayList.add(Component.translatable("hud.draconicascension.ward_crystal." + k, warded.size(), NumberFormat.shortNum(draw))
                .withStyle(state == WardLogic.RUN ? ChatFormatting.LIGHT_PURPLE : state == WardLogic.LOW ? ChatFormatting.GOLD : ChatFormatting.RED));
        // #110: Oxygen / Food line, only when one of them is on or food is stored
        boolean ox = WardLogic.has(opts, WardLogic.OXYGEN), fd = WardLogic.has(opts, WardLogic.FOOD);
        if (ox || fd || foodPoints > 0)
            displayList.add(Component.translatable("hud.draconicascension.ward_crystal.life",
                    Component.translatable(ox ? "hud.draconicascension.ward_crystal.life.on" : "hud.draconicascension.ward_crystal.life.off"),
                    Component.translatable(fd ? "hud.draconicascension.ward_crystal.life.on" : "hud.draconicascension.ward_crystal.life.off"),
                    NumberFormat.full(foodPoints), NumberFormat.full(foodCapacity())).withStyle(ChatFormatting.DARK_AQUA));
    }

    /** The screen's status line, for Jade (#138): the same inputs the screen reads from {@link #screenState}. */
    public dev.restjack.draconicascension.ui.StatusLine statusLine() {
        long blocked = chunkRates().values().intStream().boxed().sorted(Comparator.reverseOrder()).limit(64).mapToLong(Integer::longValue).sum();
        var tu = tuning();
        return WardLogic.status(state, capRefused, tu.serverLoadedCap(), WardLogic.secondsLeft(getEnergyStored(), Math.max(1, draw)),
                RedstoneControl.STANDARD.mode(redstone), warded.size(), tu.budget()[getTier()], blocked);
    }

    /**
     * #547 {@code /da ward on|off}: an op switches the ward on (redstone Always on) or off (Always off); it stays
     * placed, and the owner sees the new redstone mode on the screen. Off takes effect at once. False: already so.
     */
    public boolean adminSwitch(boolean on) {
        int want = on ? WardLogic.RS_IGNORE : WardLogic.RS_ALWAYS_OFF;
        if (redstone == want) return false;
        redstone = want;
        if (!on && state != WardLogic.OFF) {
            state = WardLogic.OFF;
            WardIndex.changed();
        }
        updateBlock();
        setChanged();
        return true;
    }

    /** #547 {@code /da ward show}: who may change it ({@link WardLogic#SHARE_PRIVATE} and so on), the owner lock, the mob list mode, loaded chunks. */
    public int share() {
        return share;
    }

    public boolean ownerLocked() {
        return ownerLock;
    }

    public int listMode() {
        return listMode;
    }

    public int loadedCount() {
        return loaded.size();
    }

    /** The saved redstone control code ({@link RedstoneControl#STANDARD}). */
    public int redstoneMode() {
        return redstone;
    }

    public int comparator() {
        return WardLogic.comparator(opStorage.getEnergyStored(), opStorage.getMaxEnergyStored());
    }

    // ------------------------------------------------------------------ screen

    /** Who placed it (null for /setblock'd crystals). Read by the Rift Magnet's "respect wards" option (DA 1.4.0). */
    public UUID owner() {
        return owner;
    }

    /** Issue #14: ops, the owner, and the owner's team when the scope is Team and the owner lock is off. */
    public boolean canEdit(ServerPlayer p) {
        var who = TeamAccess.who(owner, p); // #135: the shared check
        if (who.op()) return true;
        return WardLogic.canEdit(who.unowned() || who.owner(), who.team(), share, ownerLock);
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
    public boolean allowsEdit(ServerPlayer p) {
        return canEdit(p);
    }

    /** The refusal line: the owner's team when the scope lets the team edit, else the owner alone (issue #14; #161 also on a break). */
    @Override
    public Component refusal() {
        return share == WardLogic.SHARE_TEAM_EDIT && !ownerLock ? TeamAccess.blocked(ownerName) : TeamAccess.blockedPersonal(ownerName);
    }

    public JsonObject screenState(ServerPlayer viewer) {
        WardLogic.Tuning t = tuning();
        JsonObject o = new JsonObject();
        o.addProperty("x", worldPosition.getX());
        o.addProperty("y", worldPosition.getY());
        o.addProperty("z", worldPosition.getZ());
        o.addProperty("t", getTier());
        if (creative()) o.addProperty("cr", true); // #181: the screen says Creative
        o.addProperty("cx", cx());
        o.addProperty("cz", cz());
        o.addProperty("bx", worldPosition.getX() & 15);
        o.addProperty("bz", worldPosition.getZ() & 15);
        o.addProperty("e", getEnergyStored());
        o.addProperty("m", getMaxEnergyStored());
        o.addProperty("st", state);
        o.addProperty("draw", draw);
        o.addProperty("units", costUnits());
        o.addProperty("in", netIn);
        o.addProperty("opts", opts);
        o.addProperty("list", listMode);
        o.addProperty("red", redstone);
        o.addProperty("sig", signal);
        o.addProperty("share", share);
        o.addProperty("lock", ownerLock);
        o.addProperty("edit", canEdit(viewer));
        o.addProperty("owner", ownerName);
        o.addProperty("links", getLinks().size());
        o.addProperty("srv", WardTickets.serverUsed());
        o.addProperty("refused", capRefused);
        o.add("w", keys(warded));
        o.add("ld", keys(loaded));
        JsonArray m = new JsonArray();
        mobs.forEach(m::add);
        o.add("mobs", m);
        JsonObject tu = new JsonObject();
        tu.add("range", ints(t.range()));
        tu.add("budget", ints(t.budget()));
        tu.add("loaded", ints(t.extraLoaded()));
        tu.add("pct", ints(new int[]{t.passivePct(), t.tpLeavePct(), t.tpEnterPct(), t.tpPlayerPct(), t.griefPickPct(), t.griefBlastPct()}));
        tu.addProperty("per", t.perChunk());
        tu.addProperty("own", t.ownChunkLoad());
        tu.addProperty("extra", t.extraChunkLoad());
        tu.addProperty("clear", t.clearPerChunk());
        tu.addProperty("grace", t.graceSeconds());
        tu.addProperty("restart", t.restartPercent());
        tu.addProperty("cap", t.serverLoadedCap());
        tu.addProperty("allowLoad", t.loadingAllowed());
        tu.addProperty("claims", t.respectClaims());
        tu.addProperty("plock", t.playerLockAllowed());
        tu.addProperty("mult", t.costMultiplier());
        tu.addProperty("overlap", t.allowOverlap());
        o.add("tu", tu);
        WardLife.Tuning lt = life();
        JsonObject lf = new JsonObject();
        lf.addProperty("oxyok", lt.oxygenAllowed());
        lf.addProperty("foodok", lt.foodAllowed());
        lf.addProperty("oxyop", lt.oxygenOp());
        lf.addProperty("foodop", lt.foodOp());
        lf.addProperty("foodp", foodPoints);
        lf.addProperty("foodmax", foodCapacity());
        lf.addProperty("aired", lastAir);
        lf.addProperty("fed", lastFed);
        o.add("life", lf);
        CompoundTag clip = clipboard(viewer);
        if (clip != null) {
            JsonObject c = new JsonObject();
            c.addProperty("n", clip.getLongArray("w").map(v -> v.length).orElse(1));
            c.addProperty("t", clip.getIntOr("tier", 0));
            if (clip.getBooleanOr("creative", false)) c.addProperty("cr", true); // #193
            c.addProperty("x", clip.getIntOr("x", 0));
            c.addProperty("y", clip.getIntOr("y", 0));
            c.addProperty("z", clip.getIntOr("z", 0));
            o.add("clip", c);
        }
        // stats
        JsonArray cr = new JsonArray();
        chunkRates().long2IntEntrySet().stream().sorted(Comparator.comparingInt((Map.Entry<Long, Integer> e) -> -e.getValue())).limit(64).forEach(e -> {
            JsonArray a = new JsonArray();
            a.add(WardLogic.dx(e.getKey()));
            a.add(WardLogic.dz(e.getKey()));
            a.add(e.getValue());
            cr.add(a);
        });
        o.add("cr", cr);
        JsonArray mr = new JsonArray();
        mobRates().object2IntEntrySet().stream().sorted(Comparator.comparingInt((Map.Entry<String, Integer> e) -> -e.getValue())).limit(32).forEach(e -> {
            JsonArray a = new JsonArray();
            a.add(e.getKey());
            a.add(e.getValue());
            mr.add(a);
        });
        o.add("mr", mr);
        o.add("spark", ints(spark));
        o.addProperty("total", total);
        return o;
    }

    private static JsonArray keys(LongLinkedOpenHashSet set) {
        JsonArray a = new JsonArray();
        for (long k : set) {
            a.add(WardLogic.dx(k));
            a.add(WardLogic.dz(k));
        }
        return a;
    }

    private static JsonArray ints(int[] v) {
        JsonArray a = new JsonArray();
        for (int i : v) a.add(i);
        return a;
    }

    /** Map colours, claims and other wards for the chunks around the crystal; only chunks that are already loaded. */
    public JsonObject mapState(ServerPlayer viewer) {
        JsonObject o = screenState(viewer);
        int vr = WardLogic.viewRadius(tuning().range()[getTier()]);
        o.addProperty("vr", vr);
        o.addProperty("map", WardMap.colours((ServerLevel) level, cx(), cz(), vr));
        WardMap.Claims c = WardMap.claims((ServerLevel) level, this, cx(), cz(), vr, owner);
        o.addProperty("cl", c.packed());
        JsonArray names = new JsonArray();
        c.names().forEach(names::add);
        o.add("cn", names);
        o.addProperty("ot", c.ownIndex());
        WardMap.Biomes b = WardMap.biomes((ServerLevel) level, cx(), cz(), vr);
        o.addProperty("bi", b.packed());
        JsonArray bp = new JsonArray();
        b.palette().forEach(bp::add);
        o.add("bp", bp);
        o.add("oc", otherCrystals(viewer, vr));
        return o;
    }

    /**
     * Other crystals warding chunks in view, each with those chunks (offsets from this crystal's chunk). Same-team crystals
     * carry position, tier, owner, state and draw; other teams' only "mine": false (privacy).
     */
    private JsonArray otherCrystals(ServerPlayer viewer, int vr) {
        Map<WardCrystalTile, JsonArray> seen = new java.util.IdentityHashMap<>();
        List<WardCrystalTile> order = new ArrayList<>();
        for (int dz = -vr; dz <= vr; dz++)
            for (int dx = -vr; dx <= vr; dx++)
                for (WardCrystalTile w : WardIndex.at(level, cx() + dx, cz() + dz)) {
                    if (w == this) continue;
                    JsonArray c = seen.get(w);
                    if (c == null) {
                        seen.put(w, c = new JsonArray());
                        order.add(w);
                    }
                    c.add(dx);
                    c.add(dz);
                }
        JsonArray out = new JsonArray();
        for (WardCrystalTile w : order) {
            JsonObject e = new JsonObject();
            boolean mine = sameTeam(w, viewer.getUUID());
            e.addProperty("mine", mine);
            e.add("c", seen.get(w));
            if (mine) describe(w, e);
            out.add(e);
        }
        return out;
    }

    private static void describe(WardCrystalTile w, JsonObject e) {
        e.addProperty("x", w.worldPosition.getX());
        e.addProperty("y", w.worldPosition.getY());
        e.addProperty("z", w.worldPosition.getZ());
        e.addProperty("t", w.getTier());
        if (w.creative()) e.addProperty("cr", true); // #193: lists name it Creative
        e.addProperty("o", w.ownerName);
        e.addProperty("st", w.state);
        e.addProperty("d", w.draw);
        e.addProperty("n", w.warded.size());
        e.addProperty("b", w.tuning().budget()[w.getTier()]);
    }

    /** The Wards page: the viewer's team's crystals in this dimension (loaded ones; the index only holds those), nearest first. */
    public JsonObject wardList(ServerPlayer viewer) {
        JsonArray l = new JsonArray();
        it.unimi.dsi.fastutil.longs.LongOpenHashSet overlap = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        List<WardCrystalTile> mine = new ArrayList<>();
        for (WardCrystalTile w : WardIndex.all(level)) if (w == this || sameTeam(w, viewer.getUUID())) mine.add(w);
        mine.sort(Comparator.comparingDouble(w -> w.worldPosition.distSqr(worldPosition)));
        for (WardCrystalTile w : mine) {
            if (l.size() < 64) {
                JsonObject e = new JsonObject();
                describe(w, e);
                e.addProperty("self", w == this);
                l.add(e);
            }
            for (long k : w.warded) {
                int x = w.cx() + WardLogic.dx(k), z = w.cz() + WardLogic.dz(k);
                if (WardIndex.at(level, x, z).length > 1) overlap.add(ChunkPos.pack(x, z));
            }
        }
        JsonObject o = new JsonObject();
        o.add("l", l);
        o.addProperty("all", mine.size());
        o.addProperty("ov", overlap.size());
        return o;
    }

    // ------------------------------------------------------------------ copy / paste (kept on the player, survives death)

    private static final String CLIP = "draconicascension_ward_clipboard";

    private static CompoundTag clipboard(ServerPlayer p) {
        return p.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG).getCompound(CLIP).orElse(null);
    }

    private void copyTo(ServerPlayer p) {
        CompoundTag c = settingsTag();
        c.putInt("x", worldPosition.getX());
        c.putInt("y", worldPosition.getY());
        c.putInt("z", worldPosition.getZ());
        CompoundTag data = p.getPersistentData(), keep = data.getCompoundOrEmpty(Player.PERSISTED_NBT_TAG);
        keep.put(CLIP, c);
        data.put(Player.PERSISTED_NBT_TAG, keep);
    }

    private boolean otherWard(int dx, int dz) {
        for (WardCrystalTile w : WardIndex.at(level, cx() + dx, cz() + dz)) if (w != this) return true;
        return false;
    }

    /** A short reply for the screen's status box: key under msg. plus number args. Taken by WardNet with the state. */
    private JsonObject reply;

    public JsonObject takeReply() {
        JsonObject r = reply;
        reply = null;
        return r;
    }

    private void reply(String key, int... n) {
        reply = new JsonObject();
        reply.addProperty("k", key);
        reply.add("n", ints(n));
    }

    /** A change from the screen. Validated here; the client is never trusted. Returns an error key, or null. */
    public String action(ServerPlayer player, JsonObject msg) {
        String a = msg.get("a").getAsString();
        if (a.equals("get") || a.equals("map") || a.equals("wards")) return null;
        var who = TeamAccess.who(owner, player); // #135: the shared check
        boolean gm = who.op();
        boolean team = who.unowned() || who.member();
        if (a.equals("copy")) {
            if (!team && !gm) return "copy_other_team";
            copyTo(player);
            reply("copied", warded.size());
            return null;
        }
        if (!canEdit(player)) return "no_edit";
        WardLogic.Tuning t = tuning();
        int tier = getTier();
        boolean reindex = false;
        String err = null;
        switch (a) {
            case "paste" -> {
                if (!team && !gm) return "paste_other_team";
                CompoundTag clip = clipboard(player);
                if (clip == null) return "clip_empty";
                boolean pattern = msg.has("pattern") && msg.get("pattern").getAsBoolean();
                WardLogic.Applied r = applySettings(clip, pattern, false);
                if (r == null) reply("pasted_filters");
                else reply("pasted", r.kept().length, r.total(), r.outOfReach(), r.noBudget(), r.otherWard(), r.otherClaim());
                return null;
            }
            case "reset" -> {
                resetSettings();
                reply("reset");
                return null;
            }
            case "paint" -> {
                String tool = msg.get("tool").getAsString();
                boolean add = msg.get("add").getAsBoolean();
                JsonArray c = msg.getAsJsonArray("c");
                for (int i = 0; i + 1 < c.size() && i < 2 * 1024; i += 2) {
                    int dx = c.get(i).getAsInt(), dz = c.get(i + 1).getAsInt();
                    long k = WardLogic.key(dx, dz);
                    switch (tool) {
                        case "ward" -> {
                            if (add) {
                                var p = WardLogic.canWard(t, tier, dx, dz, warded.size(), warded.contains(k), otherClaim(dx, dz), otherWard(dx, dz));
                                if (p == WardLogic.Paint.OK) warded.add(k);
                                else if (p == WardLogic.Paint.OTHER_WARD) err = "other_ward_srv";
                            } else if (WardLogic.canUnward(dx, dz, warded.contains(k)) == WardLogic.Paint.OK) {
                                warded.remove(k);
                                loaded.remove(k);
                            }
                        }
                        case "load" -> {
                            if (add) {
                                if (WardLogic.canLoad(t, tier, dx, dz, WardLogic.has(opts, WardLogic.LOADING), warded.contains(k), loaded.contains(k),
                                        loaded.size(), WardTickets.serverUsed()) == WardLogic.Paint.OK) loaded.add(k);
                            } else loaded.remove(k);
                        }
                        default -> {
                            if (WardLogic.canUnward(dx, dz, warded.contains(k)) == WardLogic.Paint.OK) warded.remove(k);
                            loaded.remove(k);
                        }
                    }
                }
                reindex = true;
            }
            case "fill" -> {
                int r = t.range()[tier];
                List<long[]> cand = new ArrayList<>();
                for (int dx = -r; dx <= r; dx++)
                    for (int dz = -r; dz <= r; dz++) {
                        long k = WardLogic.key(dx, dz);
                        if (!warded.contains(k) && !(t.respectClaims() && otherClaim(dx, dz)) && !(!t.allowOverlap() && otherWard(dx, dz))) cand.add(new long[]{(long) (dx * dx + dz * dz), k});
                    }
                cand.sort(Comparator.comparingLong(v -> v[0]));
                for (long[] v : cand) {
                    if (warded.size() >= t.budget()[tier]) break;
                    warded.add(v[1]);
                }
                reindex = true;
            }
            case "clear" -> {
                warded.clear();
                warded.add(WardLogic.key(0, 0));
                loaded.clear();
                reindex = true;
            }
            case "opt" -> {
                int f = msg.get("f").getAsInt();
                if (!WardLogic.validOpt(f)) return null;
                if (f == WardLogic.TP_PLAYER && !t.playerLockAllowed()) return "plock_off";
                if (f == WardLogic.LOADING && !t.loadingAllowed()) return "load_off_cfg";
                if (f == WardLogic.OXYGEN && !life().oxygenAllowed() && !WardLogic.has(opts, f)) return "oxy_off_cfg";
                if (f == WardLogic.FOOD && !life().foodAllowed() && !WardLogic.has(opts, f)) return "food_off_cfg";
                opts ^= f;
                if (f == WardLogic.LOADING && !WardLogic.has(opts, WardLogic.LOADING)) loaded.clear();
                if (f == WardLogic.CLEAR) clearDone = false;
            }
            case "preset" -> opts = WardLogic.applyPreset(opts, WardLogic.clamp(msg.get("v").getAsInt(), 0, 2));
            case "list" -> listMode = Math.floorMod(listMode + msg.get("d").getAsInt(), 3);
            case "red" -> redstone = RedstoneControl.STANDARD.step(redstone, msg.get("d").getAsInt());
            case "share" -> {
                if (owner != null && !owner.equals(player.getUUID()) && !gm) return "owner_only"; // issue #14: ops too
                // #252: the picked Scope (Personal or Team; Public is never offered and saves as Personal)
                share = WardLogic.share(dev.restjack.draconicascension.team.TeamRules.Scope.of(msg.get("v").getAsInt()));
            }
            case "lock" -> {
                if (owner != null && !owner.equals(player.getUUID()) && !gm) return "owner_only"; // issue #14: ops too
                ownerLock = !ownerLock;
            }
            case "mob" -> {
                String id = msg.get("id").getAsString();
                if (Identifier.tryParse(id) == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(Identifier.parse(id))) return null;
                if (msg.get("v").getAsBoolean()) {
                    if (mobs.size() < MOBS_MAX) mobs.add(id);
                } else mobs.remove(id);
                rebuildMobTypes();
                if (listMode == WardLogic.LIST_OFF) listMode = WardLogic.LIST_DENY;
            }
            case "egg" -> {
                EntityType<?> type = SpawnEggItem.getType(player.getMainHandItem());
                if (type == null) return "no_egg";
                if (mobs.size() < MOBS_MAX) mobs.add(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
                rebuildMobTypes();
                if (listMode == WardLogic.LIST_OFF) listMode = WardLogic.LIST_DENY;
            }
            default -> {
                return null;
            }
        }
        if (reindex) reindex();
        refreshPower();
        if (level instanceof ServerLevel sl) syncTickets(sl);
        updateBlock();
        setChanged();
        return err;
    }

    private boolean otherClaim(int dx, int dz) {
        var c = WardFtb.claim(level, cx() + dx, cz() + dz);
        return c.isPresent() && !c.get().team().equals(WardFtb.teamOf(owner));
    }

    // ------------------------------------------------------------------ client render data

    public LongLinkedOpenHashSet warded() {
        return warded;
    }

    public long draw() {
        return draw;
    }

    /** #460: the buffer in OP, for computers (the store itself is Draconic Evolution's protected field). */
    public long stored() {
        return opStorage.getOPStored();
    }

    public long capacity() {
        return opStorage.getMaxOPStored();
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
        tag.putLong("wc_cap", opStorage.getMaxEnergyStored());
        tag.putLongArray("wc_w", warded.toLongArray());
        tag.putLongArray("wc_ld", loaded.toLongArray());
        long[] ws = new long[since.size() * 2];
        int wi = 0;
        for (var e : since.long2LongEntrySet()) {
            ws[wi++] = e.getLongKey();
            ws[wi++] = e.getLongValue();
        }
        tag.putLongArray("wc_since", ws);
        tag.putInt("wc_opts", opts);
        tag.putInt("wc_ov", WardLogic.OPTS_VERSION);
        tag.putInt("wc_list", listMode);
        tag.putString("wc_mobs", String.join(",", mobs));
        tag.putInt("wc_red", redstone);
        tag.putInt("wc_share", share);
        tag.putBoolean("wc_lock", ownerLock);
        if (owner != null) tag.putString("wc_owner", owner.toString());
        tag.putString("wc_owner_name", ownerName);
        tag.putInt("wc_state", state);
        tag.putLong("wc_draw", draw);
        tag.putBoolean("wc_cleared", clearDone);
        tag.putInt("wc_stopped", stoppedSeconds);
        if (weaveRelay != null) tag.putLong("wc_weave", weaveRelay.asLong()); // #669
        { // #662: the stacks that went in (always written, so an empty store also reaches the client)
            var ops = net.minecraft.resources.RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE, registries());
            net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
            for (ItemStack s : food) {
                CompoundTag e = new CompoundTag();
                e.store("item", ItemStack.CODEC, ops, s);
                list.add(e);
            }
            tag.put("wc_food", list);
        }
    }

    /** #662: the registries for the food stacks; while loading the world (no level yet) the ones it loads with. */
    private net.minecraft.core.HolderLookup.Provider registries() {
        if (level != null) return level.registryAccess();
        return loadLookup != null ? loadLookup : net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    private net.minecraft.core.HolderLookup.@org.jetbrains.annotations.Nullable Provider loadLookup;

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput input) {
        loadLookup = input.lookup();
        try {
            super.loadAdditional(input);
        } finally {
            loadLookup = null;
        }
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        long cap = tag.getLongOr("wc_cap", 0);
        if (cap > 0) opStorage.setCapacity(cap).setMaxTransfer(cap); // before the buffer is read, so it is not cut to DE's tier size
        super.readExtraNBT(tag);
        WardLogic.Tuning t = tuning();
        int tier = getTier();
        long[] w = tag.getLongArray("wc_w").orElse(null);
        if (w != null) {
            warded.clear();
            warded.add(WardLogic.key(0, 0));
            for (long k : w) if (WardLogic.inRange(WardLogic.dx(k), WardLogic.dz(k), t.range()[tier]) && warded.size() < t.budget()[tier]) warded.add(k);
        }
        long[] ws = tag.getLongArray("wc_since").orElse(null);
        if (ws != null) {
            since.clear();
            for (int k = 0; k + 1 < ws.length; k += 2) since.put(ws[k], ws[k + 1]);
        }
        // a save from before the paint times: its chunks count as warded from the start (they guard as they did)
        if (w != null && ws == null) {
            since.clear();
            for (long k : warded) since.put(k, 0L);
        }
        long[] l = tag.getLongArray("wc_ld").orElse(null);
        if (l != null) {
            loaded.clear();
            for (long k : l) if (warded.contains(k) && loaded.size() < t.extraLoaded()[tier]) loaded.add(k);
        }
        if (tag.contains("wc_opts")) opts = WardLogic.loadOpts(tag.getIntOr("wc_opts", opts), tag.getIntOr("wc_ov", 0));
        listMode = WardLogic.clamp(tag.getIntOr("wc_list", listMode), 0, 2);
        String m = tag.getStringOr("wc_mobs", null);
        if (m != null) {
            mobs.clear();
            for (String s : m.split(",")) if (!s.isBlank() && mobs.size() < MOBS_MAX) mobs.add(s);
            rebuildMobTypes();
        }
        redstone = RedstoneControl.STANDARD.load(tag.getIntOr("wc_red", redstone));
        share = WardLogic.clamp(tag.getIntOr("wc_share", share), 0, 2);
        ownerLock = tag.getBooleanOr("wc_lock", ownerLock);
        String o = tag.getStringOr("wc_owner", "");
        try {
            owner = o.isEmpty() ? owner : UUID.fromString(o);
        } catch (IllegalArgumentException ignored) {}
        ownerName = tag.getStringOr("wc_owner_name", ownerName);
        state = WardLogic.clamp(tag.getIntOr("wc_state", state), 0, 3);
        draw = tag.getLongOr("wc_draw", draw);
        clearDone = tag.getBooleanOr("wc_cleared", clearDone);
        stoppedSeconds = Math.max(0, tag.getIntOr("wc_stopped", stoppedSeconds));
        if (tag.contains("wc_food")) { // #662: the stacks that went in
            var ops = net.minecraft.resources.RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE, registries());
            food.clear();
            for (net.minecraft.nbt.Tag e : tag.getList("wc_food").orElseGet(net.minecraft.nbt.ListTag::new))
                if (e instanceof CompoundTag c) {
                    ItemStack s = c.read("item", ItemStack.CODEC, ops).orElse(ItemStack.EMPTY);
                    if (!s.isEmpty()) food.add(s);
                }
            recountFood();
        } else if (tag.getIntOr("wc_foodp", 0) > 0) { // saved before #662 as points: once into cooked beef and dried kelp, same points
            int[] n = WardLife.foodAsItems(tag.getIntOr("wc_foodp", 0));
            food.clear();
            if (n[0] > 0) addFood(new ItemStack(Items.COOKED_BEEF), n[0], true);
            if (n[1] > 0) addFood(new ItemStack(Items.DRIED_KELP), n[1], true);
            recountFood();
        }
        weaveRelay = tag.getLong("wc_weave").map(BlockPos::of).orElse(null); // #669
        if (level instanceof ServerLevel && !isRemoved()) reindex();
    }
}
