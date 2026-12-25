package dev.restjack.draconicascension.fieldcrystal;

import dev.restjack.draconicascension.ui.RedstoneControl;
import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.api.power.IOPStorage;
import com.brandon3055.brandonscore.lib.Vec3D;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.api.energy.ICrystalLink;
import com.brandon3055.draconicevolution.blocks.energynet.EnergyCrystal;
import com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalBase;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCoreStabilizer;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyPylon;
import com.brandon3055.draconicevolution.client.render.effect.CrystalFXBase;
import com.brandon3055.draconicevolution.lib.LoadedLookup;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.LoadMigrations;
import dev.restjack.draconicascension.ward.WardCrystalTile;
import dev.restjack.draconicascension.ward.WardIndex;
import dev.restjack.draconicascension.ward.WardLife;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A Draconic energy crystal that is a pure sink on the network (relays fill it, it never gives back) and pushes its
 * buffer into every machine inside a box. Linking, range, HUD, beams and the buffer come from TileCrystalBase.
 */
public class FieldCrystalTile extends TileCrystalBase implements dev.restjack.draconicascension.team.Owned,
        dev.restjack.draconicascension.weave.WeaveBuiltIn {
    /** Most machines shown in the screen list (packet size); the powered count is capped separately per tier. */
    private static final int LIST_MAX = 160;
    /** Bound on stored per-position settings so a player cannot grow the save without limit. */
    private static final int STORED_MAX = 1024;

    // Settings (saved, synced to clients through the update tag)
    private final int[] radius = {2, 1, 2};
    private final int[] offset = {0, 0, 0};
    private int listMode = FieldLogic.MODE_ALL;
    private int defaultMax;
    private int redstoneMode = FieldLogic.RS_IGNORE;
    private boolean showArea = false; // off until the player turns it on; placed crystals keep their saved choice
    private boolean showArcs = true;
    private final Set<Long> ticked = new LinkedHashSet<>();
    private final Map<Long, Integer> caps = new LinkedHashMap<>();
    /** Placer (audit #3): only the owner, the owner's team or an op may change settings. Null = first editor claims it. */
    private java.util.UUID owner;
    private String ownerName = "";
    /** A screen change asks for a rescan; it runs once on the next tick however many packets came (audit #17). */
    private boolean rescanSoon;
    /**
     * #110: Oxygen and Food moved to the Ward Crystal. An old crystal's switches and stored food points (saved as fc_oxy,
     * fc_food, fc_foodp) are read here and handed on once, on the first second after load: see {@link #moveLifeSupport}.
     */
    private boolean oldOxygen, oldFood;
    private int oldFoodPoints;
    private boolean lifeMoved;

    // Runtime (server), rebuilt every second
    private final List<Machine> machines = new ArrayList<>();
    private final List<Machine> powered = new ArrayList<>();
    private final Map<Long, Long> lastSecond = new HashMap<>();
    private int scanTimer;
    private boolean signal;
    /** #669: the Weave Relay this crystal is linked to with the Crystal Binder (saved), or null. */
    private @org.jetbrains.annotations.Nullable BlockPos weaveRelay;
    /** #669: the Weave's power on the control port (not saved: the Relay gives it again when it loads). */
    private int weaveControl;

    /** Powered machine positions, synced so the client can draw arcs and the HUD can count them. */
    private long[] targets = new long[0];
    /**
     * M9: block entities found not to take OP, by position. Re-probed when the block entity there changes; the whole
     * cache is dropped every {@link #NON_RECEIVER_SECONDS} timed rescans (a machine that gains its storage later).
     */
    private final Map<Long, BlockEntity> nonReceivers = new HashMap<>();
    private int nonReceiverAge;
    private static final int NON_RECEIVER_SECONDS = 30;
    /** Synced: redstone stops it or the buffer is empty, so the HUD and arcs don't claim it powers anything (DA 1.1.1). */
    private boolean blocked, empty;
    /** Synced: redstone is what stops it (the core glow tells "off" from "no power", #97). */
    private boolean rsStopped;
    /**
     * #462: {@link #blocked} (bit 1) and {@link #rsStopped} (bit 2) for the client. On a redstone clock they change with
     * every pulse; this one byte goes instead of the whole block entity. Not saved (the save keeps its own keys).
     */
    private final com.brandon3055.brandonscore.lib.datamanager.ManagedByte stateSync = register(new com.brandon3055.brandonscore.lib.datamanager.ManagedByte(
            "fc_state", (byte) 0, com.brandon3055.brandonscore.lib.datamanager.DataFlags.SYNC_TILE, com.brandon3055.brandonscore.lib.datamanager.DataFlags.DONT_DIRTY));

    private static final class Machine {
        final BlockPos pos;
        final BlockEntity tile;
        final IOPStorage storage;
        int cap;
        long sent;

        Machine(BlockPos pos, BlockEntity tile, IOPStorage storage) {
            this.pos = pos;
            this.tile = tile;
            this.storage = storage;
        }
    }

    public FieldCrystalTile(BlockPos pos, BlockState state) {
        super(FieldCrystals.TILE.get(), state.getBlock() instanceof FieldCrystalBlock b ? b.techLevel : TechLevel.DRACONIUM, pos, state);
        // DE only sets the buffer on placement or load; set it here too so /setblock'd crystals work.
        long cap = FieldLogic.capacity(getTier());
        opStorage.setCapacity(cap).setMaxTransfer(cap);
        defaultMax = FieldLogic.perMachineMax(getTier());
        scanTimer = Math.floorMod(pos.hashCode(), 20);
        stateSync.addValueListener(b -> {
            if (level == null || !level.isClientSide()) return;
            blocked = (b & 1) != 0;
            rsStopped = (b & 2) != 0;
        });
    }

    // ------------------------------------------------------------------ Draconic network behaviour

    @Override
    public EnergyCrystal.CrystalType getCrystalType() {
        return EnergyCrystal.CrystalType.CRYSTAL_IO; // only used by DE for MAX_LINKS (overridden below) and a name key
    }

    @Override
    public int maxLinks() {
        return FieldLogic.links(getTier());
    }


    /** 0 = fill: relays push into us until full, and our balance step below never sends anything back. */
    @Override
    public int balanceMode() {
        return 0;
    }

    @Override
    public void balanceLinkedDevices() {
        if (level.isClientSide()) return;
        // Keep DE's dead-link cleanup, skip the balancing: a Field Crystal only takes.
        for (BlockPos linked : new ArrayList<>(getLinks())) {
            if (LoadedLookup.isLoaded(level, linked) && !(LoadedLookup.blockEntity(level, linked) instanceof ICrystalLink)) {
                breakLink(linked);
                return;
            }
        }
    }

    @Override
    public boolean hasStaticFX() {
        return false; // the renderer draws our own crystal and rings, not DE's relay ring particles
    }

    @Override
    public CrystalFXBase createStaticFX() {
        return null;
    }

    @Override
    public Vec3D getBeamLinkPos(BlockPos linkTo) {
        return new Vec3D(worldPosition.getX() + 0.5, worldPosition.getY() + 0.62, worldPosition.getZ() + 0.5);
    }

    @Override
    public boolean renderBeamTermination() {
        return true;
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide()) return;
        if (++scanTimer >= 20) {
            scanTimer = 0;
            rescanSoon = false;
            if (!lifeMoved) moveLifeSupport();
            rescan(true);
            if (weaveRelay != null) dev.restjack.draconicascension.weave.WeaveBuiltIns.check(level, worldPosition, this); // #669: a Relay that dropped it is forgotten
        } else if (rescanSoon) {
            rescanSoon = false;
            rescan(false);
        }
        // #669: the Weave's control port counts as a redstone signal on the crystal; the Control setting decides
        signal = dev.restjack.draconicascension.weave.WeaveBuiltIns.fieldSignal(level.hasNeighborSignal(worldPosition), weaveControl);
        boolean rsStop = !FieldLogic.redstoneAllows(redstoneMode, signal);
        topUp();
        // Energy is judged once a second (with the scan): the buffer can touch 0 between link inserts every tick.
        if (scanTimer == 0) empty = opStorage.getEnergyStored() <= 0;
        boolean nowBlocked = rsStop || empty;
        if (nowBlocked != blocked || rsStop != rsStopped) {
            blocked = nowBlocked;
            rsStopped = rsStop;
            stateSync.set((byte) ((blocked ? 1 : 0) | (rsStopped ? 2 : 0))); // #462: was updateBlock(), the whole block entity
        }
        if (rsStop) return;
        for (Machine m : powered) {
            topUp();
            long stored = opStorage.getEnergyStored();
            if (stored <= 0) break;
            if (m.cap <= 0 || m.tile.isRemoved() || !m.storage.canReceive()) continue;
            long sent = m.storage.receiveOP(Math.min(m.cap, stored), false);
            if (sent > 0) {
                opStorage.modifyEnergyStored(-sent);
                m.sent += sent;
            }
        }
        topUp(); // #310: refills after the last machine's share too, so no one sees it short until the next tick
    }

    // ------------------------------------------------------------------ #669: a built-in crystal on the Crystal Weave

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) dev.restjack.draconicascension.weave.WeaveBuiltIns.changed(level, worldPosition, this); // #669: its Relay gives it power again
    }

    /** Broken: its Weave link goes on both ends (#669). */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) dev.restjack.draconicascension.weave.WeaveBuiltIns.broken(level, worldPosition, this);
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    public dev.restjack.draconicascension.weave.WeaveBuiltIns.Kind weaveKind() {
        return dev.restjack.draconicascension.weave.WeaveBuiltIns.FIELD;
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
        if (relay == null) weaveControl = 0;
        setChanged();
    }

    @Override
    public boolean weaveMayEdit(ServerPlayer p) {
        return dev.restjack.draconicascension.team.TeamAccess.mayEdit(owner, p);
    }

    @Override
    public String weaveOwnerName() {
        return ownerName;
    }

    @Override
    public void weavePower(int port, int power) {
        if (port == dev.restjack.draconicascension.weave.WeaveBuiltIns.FIELD_CONTROL) weaveControl = power;
    }

    /** #669: the Weave's power on the control port now (0: none). */
    public int weaveControl() {
        return weaveControl;
    }

    /** Creative Field Crystal (#181). */
    public boolean creative() {
        return getBlockState().getBlock() instanceof FieldCrystalBlock b && b.creative;
    }

    /** Creative (#181): a full buffer at all times, so it powers its machines with nothing linked in. */
    private void topUp() {
        if (creative()) opStorage.modifyEnergyStored(opStorage.getMaxOPStored() - opStorage.getEnergyStored());
    }

    private int[] box() {
        return FieldLogic.box(radius, offset);
    }

    // ------------------------------------------------------------------ Oxygen and Food moved to the Ward Crystal (#110)

    /**
     * Once, on the first second after load: an old crystal's stored food goes to the same owner's Ward Crystal that wards
     * this chunk (cooked beef and dried kelp worth the same points; what does not fit, or all of it when there is no such
     * ward, drops on the block, as {@code LoadMigrations} does for a removed slot). Its Oxygen / Food switches turn the
     * same on in that ward.
     */
    private void moveLifeSupport() {
        lifeMoved = true;
        if (oldFoodPoints <= 0 && !oldOxygen && !oldFood) return;
        WardCrystalTile to = null; // only the same owner's ward: another player's ward is not ours to fill or switch on
        for (WardCrystalTile w : WardIndex.at(level, worldPosition.getX() >> 4, worldPosition.getZ() >> 4))
            if (owner != null && owner.equals(w.owner())) { to = w; break; }
        int flags = to == null ? 0 : WardLife.carryOver(oldOxygen, oldFood, true);
        if (flags != 0) to.addOpts(flags);
        if (oldFoodPoints > 0) {
            int[] n = WardLife.foodAsItems(oldFoodPoints);
            List<ItemStack> food = new ArrayList<>();
            if (n[0] > 0) food.add(new ItemStack(Items.COOKED_BEEF, n[0]));
            if (n[1] > 0) food.add(new ItemStack(Items.DRIED_KELP, n[1]));
            WardCrystalTile target = to;
            LoadMigrations.moveOrDrop(level, worldPosition, food, target == null ? st -> st : target::insertFood);
        }
        DraconicAscension.LOG.info("[migrations] Field Crystal at {}: Oxygen/Food moved to the Ward Crystal (food {} points {}, switches {})",
                worldPosition, oldFoodPoints, to == null ? "dropped on the block" : "sent to the ward at " + to.getBlockPos(),
                flags != 0 ? "turned on in that ward" : oldOxygen || oldFood ? "not carried (no ward of the same owner here)" : "none");
        oldFoodPoints = 0;
        oldOxygen = oldFood = false;
        setChanged();
    }

    private static boolean skip(BlockEntity be) {
        return be instanceof TileCrystalBase || be instanceof TileEnergyCore || be instanceof TileEnergyCoreStabilizer || be instanceof TileEnergyPylon;
    }

    /** Find every energy receiver in the box (loaded chunks only), nearest first, and pick the ones to power. */
    private void rescan(boolean timed) {
        // A settings change rescans mid-second: keep showing the last full second, and carry this second's count over
        // so the next snapshot is a whole second, not just the ticks since the click.
        Map<Long, Long> carry = new HashMap<>();
        if (timed) {
            lastSecond.clear();
            for (Machine m : machines) if (m.sent > 0) lastSecond.put(m.pos.asLong(), m.sent);
        } else {
            for (Machine m : machines) if (m.sent > 0) carry.put(m.pos.asLong(), m.sent);
        }
        machines.clear();
        powered.clear();
        if (timed && ++nonReceiverAge >= NON_RECEIVER_SECONDS) {
            nonReceiverAge = 0;
            nonReceivers.clear();
        }

        int[] b = box();
        BlockPos min = worldPosition.offset(b[0], b[1], b[2]), max = worldPosition.offset(b[3], b[4], b[5]);
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++) {
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue; // never load chunks for this
                LevelChunk chunk = level.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos p = be.getBlockPos();
                    if (be.isRemoved() || be == this || skip(be)) continue;
                    if (!FieldLogic.inBox(b, p.getX() - worldPosition.getX(), p.getY() - worldPosition.getY(), p.getZ() - worldPosition.getZ())) continue;
                    long key = p.asLong();
                    if (nonReceivers.get(key) == be) continue;
                    IOPStorage storage = receiver(be);
                    if (storage != null) {
                        machines.add(new Machine(p.immutable(), be, storage));
                        nonReceivers.remove(key);
                    } else nonReceivers.put(key, be);
                }
            }
        }
        machines.sort(Comparator.comparingDouble(m -> m.pos.distSqr(worldPosition)));

        int limit = FieldLogic.machineMax(getTier());
        for (Machine m : machines) {
            long key = m.pos.asLong();
            m.cap = FieldLogic.cap(caps.getOrDefault(key, -1), defaultMax, getTier());
            m.sent = carry.getOrDefault(key, 0L);
            if (powered.size() < limit && m.cap > 0 && FieldLogic.allowed(listMode, ticked.contains(key))) powered.add(m);
        }

        long[] now = powered.stream().mapToLong(m -> m.pos.asLong()).toArray();
        if (!Arrays.equals(now, targets)) {
            targets = now;
            updateBlock();
            setChanged(); // M9: only when the saved targets changed
        }
    }

    /**
     * The side to push into: the first one (null side last) that takes a simulated 1 OP, else the first that has a
     * receiving storage at all (a full machine; re-picked next second). canReceive() alone is not enough on NeoForge 26:
     * for FE machines it is NeoForge's "capacity > 0" guess, so an output-only side (down is tried first) passed it and
     * every push then went into a side that refuses input: "Last s 0" while the machine was counted as powered.
     */
    private static IOPStorage receiver(BlockEntity be) {
        IOPStorage fallback = null;
        for (int i = 0; i <= 6; i++) {
            Direction d = i < 6 ? Direction.values()[i] : null;
            IOPStorage s = EnergyUtils.getStorage(be, d);
            if (s == null || !s.canReceive()) continue;
            if (s.receiveOP(1, true) > 0) return s;
            if (fallback == null) fallback = s;
        }
        return fallback;
    }

    // ------------------------------------------------------------------ interaction + screen

    // issue #14: the shared owner model (dev.restjack.draconicascension.team)
    @Override public java.util.UUID accessOwner() { return owner; }
    @Override public String accessOwnerName() { return ownerName; }

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        // Crystal Binder clicks never get here: DE handles them in its right-click event and cancels it.
        if (level.isClientSide() && hand == InteractionHand.MAIN_HAND) FieldCrystals.openScreen.accept(worldPosition);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void addDisplayData(List<Component> displayList) {
        super.addDisplayData(displayList);
        displayList.add(blocked ? Component.translatable("hud.draconicascension.field_crystal.blocked").withStyle(ChatFormatting.RED)
                : Component.translatable("hud.draconicascension.field_crystal.powering", targets.length).withStyle(ChatFormatting.DARK_AQUA));
    }

    /** The screen's status line, for Jade (#138). */
    public dev.restjack.draconicascension.ui.StatusLine statusLine() {
        return FieldLogic.status(redstoneMode, signal, getEnergyStored(), getLinks().size(), machines.size(), powered.size(),
                FieldLogic.machineMax(getTier()));
    }

    /** The saved redstone control code ({@link RedstoneControl#STANDARD}). */
    public int redstoneMode() {
        return redstoneMode;
    }

    public JsonObject screenState() {
        return screenState(null);
    }

    public JsonObject screenState(ServerPlayer viewer) {
        JsonObject o = new JsonObject();
        o.addProperty("edit", viewer != null && dev.restjack.draconicascension.team.TeamAccess.mayEdit(owner, viewer));
        o.addProperty("owner", ownerName);
        o.addProperty("x", worldPosition.getX());
        o.addProperty("y", worldPosition.getY());
        o.addProperty("z", worldPosition.getZ());
        o.addProperty("t", getTier());
        o.addProperty("e", getEnergyStored());
        o.addProperty("m", getMaxEnergyStored());
        o.add("rad", ints(radius));
        o.add("off", ints(offset));
        o.addProperty("mode", listMode);
        o.addProperty("def", defaultMax);
        o.addProperty("red", redstoneMode);
        o.addProperty("sig", signal);
        o.addProperty("area", showArea);
        o.addProperty("arcs", showArcs);
        o.addProperty("tkn", ticked.size());
        o.addProperty("tkmax", STORED_MAX);
        o.addProperty("links", getLinks().size());
        o.addProperty("found", machines.size());
        o.addProperty("powered", powered.size());
        JsonArray list = new JsonArray();
        int listed = 0;
        for (Machine m : machines) {
            if (listed >= LIST_MAX) break;
            if (m.tile.isRemoved()) continue; // audit L32: broken since the last scan
            listed++;
            long key = m.pos.asLong();
            JsonObject r = new JsonObject();
            var block = m.tile.getBlockState().getBlock();
            r.addProperty("k", block.getDescriptionId());
            r.addProperty("b", BuiltInRegistries.BLOCK.getKey(block).toString());
            r.add("p", ints(new int[]{m.pos.getX(), m.pos.getY(), m.pos.getZ()}));
            r.addProperty("on", powered.contains(m));
            r.addProperty("s", lastSecond.getOrDefault(key, 0L));
            r.addProperty("tk", ticked.contains(key));
            r.addProperty("c", caps.getOrDefault(key, -1));
            // the machine's own buffer, read from the same handle we push into (OP, or FE 1:1)
            r.addProperty("st", m.storage.getOPStored());
            r.addProperty("sm", m.storage.getMaxOPStored());
            list.add(r);
        }
        o.add("list", list);
        return o;
    }

    private static JsonArray ints(int[] values) {
        JsonArray a = new JsonArray();
        for (int v : values) a.add(v);
        return a;
    }

    private static final java.util.Set<String> ACTIONS = java.util.Set.of("rad", "off", "mode", "def", "red", "area", "arcs", "tick", "cap");

    /** A screen action this crystal knows ("get" aside). */
    static boolean knows(String a) {
        return ACTIONS.contains(a);
    }

    /** The owner, their team or an op (an unowned crystal: anyone, who then claims it). */
    boolean mayChange(ServerPlayer p) {
        return dev.restjack.draconicascension.team.TeamAccess.mayEdit(owner, p);
    }

    /** A change from the screen. Values are validated here; the client is never trusted. */
    public void action(ServerPlayer player, JsonObject msg) {
        String a = msg.get("a").getAsString();
        int tier = getTier();
        if (!a.equals("get")) {
            if (!dev.restjack.draconicascension.team.TeamAccess.mayEdit(owner, player)) return; // the screen says who may
            if (owner == null) { // placed by a machine or before owners: the first editor claims it
                owner = player.getUUID();
                ownerName = player.getGameProfile().name();
            }
        }
        switch (a) {
            case "get" -> {
                return;
            }
            case "rad", "off" -> {
                int axis = FieldLogic.clamp(msg.get("i").getAsInt(), 0, 2);
                int[] arr = a.equals("rad") ? radius : offset;
                int lim = a.equals("rad") ? FieldLogic.radiusMax(tier) : FieldLogic.offsetMax(tier);
                arr[axis] = FieldLogic.clamp(arr[axis] + msg.get("d").getAsInt(), a.equals("rad") ? 0 : -lim, lim);
            }
            case "mode" -> listMode = FieldLogic.clamp(msg.get("v").getAsInt(), 0, 2);
            case "def" -> defaultMax = FieldLogic.clamp(msg.get("v").getAsInt(), 0, FieldLogic.perMachineMax(tier));
            case "red" -> redstoneMode = RedstoneControl.STANDARD.step(redstoneMode, msg.has("d") ? msg.get("d").getAsInt() : 1);
            case "area" -> showArea = !showArea;
            case "arcs" -> showArcs = !showArcs;
            case "tick" -> {
                boolean on = msg.get("v").getAsBoolean();
                List<Long> keys = new ArrayList<>();
                BlockPos clicked = BlockPos.of(msg.get("p").getAsLong());
                if (msg.has("same")) {
                    String id = msg.get("same").getAsString();
                    for (Machine m : machines) if (BuiltInRegistries.BLOCK.getKey(m.tile.getBlockState().getBlock()).toString().equals(id)) keys.add(m.pos.asLong());
                } else if (machines.stream().anyMatch(m -> m.pos.equals(clicked))) {
                    keys.add(clicked.asLong());
                }
                for (long k : keys) {
                    if (!on) ticked.remove(k);
                    else if (ticked.size() < STORED_MAX) ticked.add(k);
                }
            }
            case "cap" -> {
                long key = msg.get("p").getAsLong();
                if (machines.stream().noneMatch(m -> m.pos.asLong() == key)) return;
                int v = msg.get("v").getAsInt();
                if (v < 0) caps.remove(key);
                else if (caps.size() < STORED_MAX || caps.containsKey(key)) caps.put(key, FieldLogic.clamp(v, 0, FieldLogic.perMachineMax(tier)));
            }
            default -> {
                return;
            }
        }
        rescanSoon = true;
        updateBlock();
        setChanged();
    }

    @Override
    public void onTilePlaced(net.minecraft.world.item.context.BlockPlaceContext context, net.minecraft.world.level.block.state.BlockState state) {
        super.onTilePlaced(context, state);
        if (context.getPlayer() != null) {
            owner = context.getPlayer().getUUID();
            ownerName = context.getPlayer().getGameProfile().name();
        }
    }

    // ------------------------------------------------------------------ client render data

    public int[] radius() { return radius; }
    public int[] offset() { return offset; }
    public boolean showArea() { return showArea; }
    public boolean showArcs() { return showArcs; }
    public long[] targets() { return targets; }

    public boolean blocked() { return blocked; }
    public boolean redstoneStopped() { return rsStopped; }

    // ------------------------------------------------------------------ save / sync

    /**
     * Break: the item keeps the settings (#106, {@code ui.SavedSettings}) through our own component, copied by the loot
     * table, and only when they differ from a fresh crystal, so untouched crystals still stack. The buffer is lost as
     * before; the picked machines and their caps stay behind (they are positions near the old place).
     */
    @Override
    public boolean saveToItem() {
        return false;
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    /** The settings that travel on the item; empty for a fresh crystal. "def" only when it is not the tier's max. */
    public CompoundTag itemSettings() {
        CompoundTag t = new CompoundTag();
        if (radius[0] != 2 || radius[1] != 1 || radius[2] != 2) t.putIntArray("rad", radius.clone());
        if (offset[0] != 0 || offset[1] != 0 || offset[2] != 0) t.putIntArray("off", offset.clone());
        if (listMode != FieldLogic.MODE_ALL) t.putInt("mode", listMode);
        if (defaultMax != FieldLogic.perMachineMax(getTier())) t.putInt("def", defaultMax);
        if (redstoneMode != FieldLogic.RS_IGNORE) t.putInt("red", redstoneMode);
        if (showArea) t.putBoolean("area", true);
        if (!showArcs) t.putBoolean("arcs", false);
        return t;
    }

    /** Reads {@link #itemSettings()}, clamped to this crystal's tier (a fusion upgrade carries a lower tier's). */
    public void readItemSettings(CompoundTag t) {
        int tier = getTier();
        int[] r = t.getIntArray("rad").orElse(null), o = t.getIntArray("off").orElse(null);
        for (int i = 0; i < 3; i++) {
            if (r != null && r.length == 3) radius[i] = FieldLogic.clamp(r[i], 0, FieldLogic.radiusMax(tier));
            if (o != null && o.length == 3) offset[i] = FieldLogic.clamp(o[i], -FieldLogic.offsetMax(tier), FieldLogic.offsetMax(tier));
        }
        listMode = FieldLogic.clamp(t.getIntOr("mode", listMode), 0, 2);
        defaultMax = FieldLogic.clamp(t.getIntOr("def", defaultMax), 0, FieldLogic.perMachineMax(tier));
        redstoneMode = RedstoneControl.STANDARD.load(t.getIntOr("red", redstoneMode));
        showArea = t.getBooleanOr("area", showArea);
        showArcs = t.getBooleanOr("arcs", showArcs);
        // "oxy" / "food" on items from before #110 are ignored: Oxygen and Food are on the Ward Crystal now
    }

    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        CompoundTag t = itemSettings();
        if (!t.isEmpty()) components.set(FieldCrystals.SETTINGS.get(), net.minecraft.world.item.component.CustomData.of(t));
    }

    @Override
    protected void applyImplicitComponents(net.minecraft.core.component.DataComponentGetter components) {
        super.applyImplicitComponents(components);
        var d = components.get(FieldCrystals.SETTINGS.get());
        if (d != null) readItemSettings(d.copyTag());
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.putIntArray("fc_rad", radius.clone());
        tag.putIntArray("fc_off", offset.clone());
        tag.putInt("fc_mode", listMode);
        tag.putInt("fc_def", defaultMax);
        tag.putInt("fc_red", redstoneMode);
        tag.putBoolean("fc_area", showArea);
        tag.putBoolean("fc_arcs", showArcs);
        tag.putLongArray("fc_ticked", ticked.stream().mapToLong(Long::longValue).toArray());
        tag.putLongArray("fc_cap_pos", caps.keySet().stream().mapToLong(Long::longValue).toArray());
        tag.putIntArray("fc_cap_val", caps.values().stream().mapToInt(Integer::intValue).toArray());
        tag.putLongArray("fc_targets", targets);
        tag.putBoolean("fc_blocked", blocked);
        tag.putBoolean("fc_rs_stop", rsStopped);
        if (!lifeMoved) { // not handed on yet (#110): keep the old values for the next load
            if (oldOxygen) tag.putBoolean("fc_oxy", true);
            if (oldFood) tag.putBoolean("fc_food", true);
            if (oldFoodPoints > 0) tag.putInt("fc_foodp", oldFoodPoints);
        }
        if (owner != null) tag.putString("fc_owner", owner.toString());
        tag.putString("fc_owner_name", ownerName);
        if (weaveRelay != null) tag.putLong("fc_weave", weaveRelay.asLong()); // #669
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        int tier = getTier();
        int[] r = tag.getIntArray("fc_rad").orElse(null), o = tag.getIntArray("fc_off").orElse(null);
        for (int i = 0; i < 3; i++) {
            if (r != null && r.length == 3) radius[i] = FieldLogic.clamp(r[i], 0, FieldLogic.radiusMax(tier));
            if (o != null && o.length == 3) offset[i] = FieldLogic.clamp(o[i], -FieldLogic.offsetMax(tier), FieldLogic.offsetMax(tier));
        }
        listMode = FieldLogic.clamp(tag.getIntOr("fc_mode", listMode), 0, 2);
        defaultMax = FieldLogic.clamp(tag.getIntOr("fc_def", defaultMax), 0, FieldLogic.perMachineMax(tier));
        redstoneMode = RedstoneControl.STANDARD.load(tag.getIntOr("fc_red", redstoneMode));
        showArea = tag.getBooleanOr("fc_area", showArea);
        showArcs = tag.getBooleanOr("fc_arcs", showArcs);
        if (tag.contains("fc_ticked")) {
            ticked.clear();
            for (long k : tag.getLongArray("fc_ticked").orElse(new long[0])) ticked.add(k);
        }
        if (tag.contains("fc_cap_pos")) {
            caps.clear();
            long[] keys = tag.getLongArray("fc_cap_pos").orElse(new long[0]);
            int[] vals = tag.getIntArray("fc_cap_val").orElse(new int[0]);
            for (int i = 0; i < Math.min(keys.length, vals.length); i++) caps.put(keys[i], vals[i]);
        }
        targets = tag.getLongArray("fc_targets").orElse(targets);
        blocked = tag.getBooleanOr("fc_blocked", false);
        rsStopped = tag.getBooleanOr("fc_rs_stop", false);
        if (level == null || !level.isClientSide()) stateSync.set((byte) ((blocked ? 1 : 0) | (rsStopped ? 2 : 0))); // #462
        if (!lifeMoved) { // #110: read once; the client's update tag never carries them
            oldOxygen = tag.getBooleanOr("fc_oxy", oldOxygen);
            oldFood = tag.getBooleanOr("fc_food", oldFood);
            oldFoodPoints = Math.max(0, tag.getIntOr("fc_foodp", oldFoodPoints));
        }
        java.util.UUID ow = dev.restjack.draconicascension.rift.RiftChannel.uuid(tag.getStringOr("fc_owner", ""));
        if (ow != null) owner = ow;
        ownerName = tag.getStringOr("fc_owner_name", ownerName);
        weaveRelay = tag.getLong("fc_weave").map(BlockPos::of).orElse(null); // #669
    }
}
