package dev.restjack.draconicascension.ward;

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
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SpawnEggItem;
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
public class WardCrystalTile extends TileCrystalBase {
    private static final int MOBS_MAX = 256;

    // Settings (saved; the ones the renderer needs are synced through the update tag)
    private final LongLinkedOpenHashSet warded = new LongLinkedOpenHashSet();
    private final LongLinkedOpenHashSet loaded = new LongLinkedOpenHashSet();
    private int opts = WardLogic.DEFAULT_OPTS;
    private int listMode = WardLogic.LIST_OFF;
    private final Set<String> mobs = new LinkedHashSet<>();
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
    private int warnTimer;
    /** Buffer right after last second's payment, and what the network put in since (OP per tick). */
    private long lastAfter = -1, netIn;
    private final Long2IntOpenHashMap chunkNow = new Long2IntOpenHashMap(), chunkLast = new Long2IntOpenHashMap();
    private final Object2IntOpenHashMap<String> mobNow = new Object2IntOpenHashMap<>(), mobLast = new Object2IntOpenHashMap<>();
    private final int[] spark = new int[30];
    private int minuteTicks, minutesRun;
    private long total;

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

    @Override
    public void onTilePlaced(BlockPlaceContext context, BlockState state) {
        super.onTilePlaced(context, state);
        if (context.getPlayer() != null) {
            owner = context.getPlayer().getUUID();
            ownerName = context.getPlayer().getGameProfile().name();
        }
        refreshPower();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) reindex();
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
        if (level instanceof ServerLevel sl) WardTickets.releaseAll(sl, worldPosition);
    }

    private int cx() {
        return worldPosition.getX() >> 4;
    }

    private int cz() {
        return worldPosition.getZ() >> 4;
    }

    private void reindex() {
        long[] abs = new long[warded.size()];
        int i = 0;
        for (long k : warded) abs[i++] = ChunkPos.pack(cx() + WardLogic.dx(k), cz() + WardLogic.dz(k));
        WardIndex.put(this, abs);
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl)) return;
        if (++minuteTicks >= 1200) rollMinute();
        if (++timer < 20) return;
        timer = 0;
        signal = level.hasNeighborSignal(worldPosition);
        second(sl);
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

    /** Keep the buffer at graceSeconds of the current draw. */
    private void refreshPower() {
        draw = currentCost();
        long cap = WardLogic.bufferFor(tuning(), draw);
        opStorage.setCapacity(cap).setMaxTransfer(cap);
        if (opStorage.getEnergyStored() > cap) opStorage.modifyEnergyStored(cap - opStorage.getEnergyStored());
    }

    private void second(ServerLevel sl) {
        refreshPower();
        long pay = draw * 20;
        int before = state;
        state = WardLogic.nextState(tuning(), state, WardLogic.redstoneAllows(redstone, signal), opStorage.getEnergyStored(), opStorage.getMaxEnergyStored(), pay);
        long before0 = opStorage.getEnergyStored();
        netIn = lastAfter < 0 ? 0 : Math.max(0, (before0 - lastAfter) / 20);
        if (WardLogic.pays(state)) opStorage.modifyEnergyStored(-pay);
        lastAfter = opStorage.getEnergyStored();
        if (!active()) clearDone = false;
        if (active() && !clearDone && WardLogic.has(opts, WardLogic.CLEAR)) clearHostiles(sl);
        if (state == WardLogic.LOW && WardLogic.has(opts, WardLogic.WARN) && (before != WardLogic.LOW || ++warnTimer >= 5)) {
            warnTimer = 0;
            warnTeam(sl);
        }
        syncTickets(sl);
        if (before != state) {
            updateBlock();
            setChanged();
        }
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
            w.add(ChunkPos.pack(cx(), cz()));
            if (active()) for (long k : loaded) w.add(ChunkPos.pack(cx() + WardLogic.dx(k), cz() + WardLogic.dz(k)));
            wanted = w.toLongArray();
        }
        capRefused = WardTickets.sync(sl, worldPosition, wanted);
    }

    private void warnTeam(ServerLevel sl) {
        Component msg = Component.translatable("msg.draconicascension.ward_crystal.low", worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                WardLogic.secondsLeft(opStorage.getEnergyStored(), draw)).withStyle(ChatFormatting.GOLD);
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(worldPosition.getCenter()) > 64 * 64) continue;
            if (p.getUUID().equals(owner) || WardFtb.sameTeam(owner, p.getUUID())) p.sendOverlayMessage(msg);
        }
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

    // ------------------------------------------------------------------ hooks (WardEvents)

    public boolean blocksSpawn(EntityType<?> type, int group, int reason, boolean boss) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        return WardLogic.blocksSpawn(opts, listMode, mobs.contains(id), group, reason, boss);
    }

    public void countBlocked(int chunkX, int chunkZ, EntityType<?> type) {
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

    @Override
    public InteractionResult onBlockUse(BlockState blockState, Player player, InteractionHand hand, BlockHitResult hit) {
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
        displayList.add(Component.translatable("hud.draconicascension.ward_crystal." + k, warded.size(), WardLogic.shortNumber(draw))
                .withStyle(state == WardLogic.RUN ? ChatFormatting.LIGHT_PURPLE : state == WardLogic.LOW ? ChatFormatting.GOLD : ChatFormatting.RED));
    }

    public int comparator() {
        return WardLogic.comparator(opStorage.getEnergyStored(), opStorage.getMaxEnergyStored());
    }

    // ------------------------------------------------------------------ screen

    public boolean canEdit(ServerPlayer p) {
        if (p.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) return true;
        boolean isOwner = owner == null || owner.equals(p.getUUID());
        return WardLogic.canEdit(isOwner, WardFtb.sameTeam(owner, p.getUUID()), share, ownerLock);
    }

    public JsonObject screenState(ServerPlayer viewer) {
        WardLogic.Tuning t = tuning();
        JsonObject o = new JsonObject();
        o.addProperty("x", worldPosition.getX());
        o.addProperty("y", worldPosition.getY());
        o.addProperty("z", worldPosition.getZ());
        o.addProperty("t", getTier());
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
        o.add("tu", tu);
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
        return o;
    }

    /** A change from the screen. Validated here; the client is never trusted. Returns an error key, or null. */
    public String action(ServerPlayer player, JsonObject msg) {
        String a = msg.get("a").getAsString();
        if (a.equals("get") || a.equals("map")) return null;
        if (!canEdit(player)) return "no_edit";
        WardLogic.Tuning t = tuning();
        int tier = getTier();
        boolean reindex = false;
        switch (a) {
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
                                if (WardLogic.canWard(t, tier, dx, dz, warded.size(), warded.contains(k), otherClaim(dx, dz)) == WardLogic.Paint.OK) warded.add(k);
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
                        if (!warded.contains(k) && !(t.respectClaims() && otherClaim(dx, dz))) cand.add(new long[]{(long) (dx * dx + dz * dz), k});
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
                if (Integer.bitCount(f) != 1 || f > WardLogic.OV_HEAT) return null;
                if (f == WardLogic.TP_PLAYER && !t.playerLockAllowed()) return "plock_off";
                if (f == WardLogic.LOADING && !t.loadingAllowed()) return "load_off_cfg";
                opts ^= f;
                if (f == WardLogic.LOADING && !WardLogic.has(opts, WardLogic.LOADING)) loaded.clear();
                if (f == WardLogic.CLEAR) clearDone = false;
            }
            case "preset" -> opts = WardLogic.applyPreset(opts, WardLogic.clamp(msg.get("v").getAsInt(), 0, 2));
            case "list" -> listMode = Math.floorMod(listMode + msg.get("d").getAsInt(), 3);
            case "red" -> redstone = Math.floorMod(redstone + msg.get("d").getAsInt(), 3);
            case "share" -> {
                if (owner != null && !owner.equals(player.getUUID())) return "owner_only";
                share = Math.floorMod(share + msg.get("d").getAsInt(), 3);
            }
            case "lock" -> {
                if (owner != null && !owner.equals(player.getUUID())) return "owner_only";
                ownerLock = !ownerLock;
            }
            case "mob" -> {
                String id = msg.get("id").getAsString();
                if (Identifier.tryParse(id) == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(Identifier.parse(id))) return null;
                if (msg.get("v").getAsBoolean()) {
                    if (mobs.size() < MOBS_MAX) mobs.add(id);
                } else mobs.remove(id);
                if (listMode == WardLogic.LIST_OFF) listMode = WardLogic.LIST_DENY;
            }
            case "egg" -> {
                EntityType<?> type = SpawnEggItem.getType(player.getMainHandItem());
                if (type == null) return "no_egg";
                if (mobs.size() < MOBS_MAX) mobs.add(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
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
        return null;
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
        tag.putInt("wc_opts", opts);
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
        long[] l = tag.getLongArray("wc_ld").orElse(null);
        if (l != null) {
            loaded.clear();
            for (long k : l) if (warded.contains(k) && loaded.size() < t.extraLoaded()[tier]) loaded.add(k);
        }
        opts = tag.getIntOr("wc_opts", opts);
        listMode = WardLogic.clamp(tag.getIntOr("wc_list", listMode), 0, 2);
        String m = tag.getStringOr("wc_mobs", null);
        if (m != null) {
            mobs.clear();
            for (String s : m.split(",")) if (!s.isBlank() && mobs.size() < MOBS_MAX) mobs.add(s);
        }
        redstone = WardLogic.clamp(tag.getIntOr("wc_red", redstone), 0, 2);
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
        if (level instanceof ServerLevel && !isRemoved()) reindex();
    }
}
