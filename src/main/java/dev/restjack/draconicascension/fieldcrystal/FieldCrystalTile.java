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
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import dev.restjack.draconicascension.gadget.GadgetConfig;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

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
public class FieldCrystalTile extends TileCrystalBase implements dev.restjack.draconicascension.team.Owned {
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
    /** DA 1.4.0 (#64): keep players' air full / feed hungry players in the box, paid from the buffer. */
    private boolean oxygen, food;
    /** Food put into the crystal, as hunger points and the saturation that came with them (saved; lost when broken). */
    private int foodPoints;
    private float foodSat;

    // Runtime (server), rebuilt every second
    private final List<Machine> machines = new ArrayList<>();
    private final List<Machine> powered = new ArrayList<>();
    private final Map<Long, Long> lastSecond = new HashMap<>();
    private int scanTimer;
    private boolean signal;
    /** Players helped: air refills and food points given, counted over the last second (screen only). */
    private int airCount, fedCount, lastAir, lastFed;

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
            rescan(true);
        } else if (rescanSoon) {
            rescanSoon = false;
            rescan(false);
        }
        signal = level.hasNeighborSignal(worldPosition);
        boolean rsStop = !FieldLogic.redstoneAllows(redstoneMode, signal);
        // Energy is judged once a second (with the scan): the buffer can touch 0 between link inserts every tick.
        if (scanTimer == 0) empty = opStorage.getEnergyStored() <= 0;
        boolean nowBlocked = rsStop || empty;
        if (nowBlocked != blocked) {
            blocked = nowBlocked;
            updateBlock();
        }
        if (rsStop) return;
        lifeSupport();
        for (Machine m : powered) {
            long stored = opStorage.getEnergyStored();
            if (stored <= 0) break;
            if (m.cap <= 0 || m.tile.isRemoved() || !m.storage.canReceive()) continue;
            long sent = m.storage.receiveOP(Math.min(m.cap, stored), false);
            if (sent > 0) {
                opStorage.modifyEnergyStored(-sent);
                m.sent += sent;
            }
        }
    }

    private int[] box() {
        return FieldLogic.box(radius, offset);
    }

    // ------------------------------------------------------------------ Oxygen and Food (DA 1.4.0)

    private static boolean oxygenAllowed() {
        return GadgetConfig.get(GadgetConfig.FIELD_OXYGEN);
    }

    private static boolean foodAllowed() {
        return GadgetConfig.get(GadgetConfig.FIELD_FOOD);
    }

    public int foodCapacity() {
        return FieldLogic.foodCapacity(getTier(), GadgetConfig.get(GadgetConfig.FIELD_FOOD_BUFFER));
    }

    /**
     * Players come before machines: air every tick (only while it is below max, e.g. under water or in a space
     * dimension), food once a second. Spectators and creative players are left alone.
     */
    private void lifeSupport() {
        if (scanTimer == 0) {
            lastAir = airCount;
            lastFed = fedCount;
            airCount = fedCount = 0;
        }
        boolean ox = oxygen && oxygenAllowed(), fd = food && foodAllowed() && scanTimer == 0 && foodPoints > 0;
        if (!ox && !fd) return;
        int[] b = box();
        long airCost = GadgetConfig.get(GadgetConfig.FIELD_OXYGEN_OP), foodCost = GadgetConfig.get(GadgetConfig.FIELD_FOOD_OP);
        for (ServerPlayer p : ((net.minecraft.server.level.ServerLevel) level).players()) {
            if (p.isSpectator() || p.isCreative() || !p.isAlive()) continue;
            BlockPos at = p.blockPosition();
            if (!FieldLogic.inBox(b, at.getX() - worldPosition.getX(), at.getY() - worldPosition.getY(), at.getZ() - worldPosition.getZ())) continue;
            if (ox && FieldLogic.refillAir(p.getAirSupply(), p.getMaxAirSupply(), opStorage.getOPStored(), airCost)) {
                p.setAirSupply(p.getMaxAirSupply());
                opStorage.modifyEnergyStored(-airCost);
                airCount++;
            }
            if (fd && foodPoints > 0) {
                var data = p.getFoodData();
                int n = FieldLogic.feed(data.getFoodLevel(), foodPoints, opStorage.getOPStored(), foodCost);
                if (n <= 0) continue;
                float sat = FieldLogic.saturationShare(foodSat, foodPoints, n);
                int lvl = data.getFoodLevel() + n;
                data.setFoodLevel(lvl);
                data.setSaturation(Math.min(lvl, data.getSaturationLevel() + sat));
                foodPoints -= n;
                foodSat = Math.max(0, foodSat - sat);
                opStorage.modifyEnergyStored(-foodCost * n);
                fedCount += n;
                setChanged();
            }
        }
    }

    /** Hunger points one item of this stack is worth, or 0 if the crystal does not take it (not food, or leaves a bowl / bottle). */
    public static int foodValue(ItemStack stack) {
        FoodProperties f = stack.get(DataComponents.FOOD);
        if (f == null || f.nutrition() <= 0 || stack.has(DataComponents.USE_REMAINDER)) return 0;
        return f.nutrition();
    }

    /** Put up to {@code count} of the stack into the food buffer; returns how many were (or would be) taken. */
    public int absorbFood(ItemStack stack, int count, boolean simulate) {
        int nut = foodValue(stack);
        int n = FieldLogic.foodItemsThatFit(foodPoints, foodCapacity(), nut, count);
        if (n > 0 && !simulate) {
            FoodProperties f = stack.get(DataComponents.FOOD);
            foodPoints = Math.min(foodCapacity(), foodPoints + n * nut);
            foodSat = Math.min(foodPoints, foodSat + n * f.saturation());
            setChanged();
        }
        return n;
    }

    /** Hoppers and pipes: insert-only, food only. Each item goes straight into the buffer. */
    public final ResourceHandler<ItemResource> foodInput = new FoodInput();

    private final class FoodInput extends SnapshotJournal<float[]> implements ResourceHandler<ItemResource> {
        @Override public int size() { return 1; }
        @Override public ItemResource getResource(int index) { return ItemResource.EMPTY; }
        @Override public long getAmountAsLong(int index) { return 0; }
        @Override public long getCapacityAsLong(int index, ItemResource resource) { return 64; }
        @Override public boolean isValid(int index, ItemResource resource) { return foodAllowed() && foodValue(resource.toStack()) > 0; }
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

        @Override protected float[] createSnapshot() { return new float[]{foodPoints, foodSat}; }
        @Override protected void revertToSnapshot(float[] snap) { foodPoints = (int) snap[0]; foodSat = snap[1]; }
        @Override protected void onRootCommit(float[] original) { setChanged(); }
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
        ItemStack held = player.getItemInHand(hand);
        if (foodAllowed() && foodValue(held) > 0) { // right-click with food: fill the food buffer instead of opening the screen
            if (player instanceof ServerPlayer sp) {
                int n = absorbFood(held, held.getCount(), false);
                if (n > 0 && !sp.getAbilities().instabuild) held.shrink(n);
                sp.sendOverlayMessage(Component.translatable(n > 0 ? "msg.draconicascension.field_crystal.food_added" : "msg.draconicascension.field_crystal.food_full",
                        foodPoints, foodCapacity()).withStyle(n > 0 ? ChatFormatting.GREEN : ChatFormatting.GOLD));
            }
            return InteractionResult.SUCCESS;
        }
        if (level.isClientSide() && hand == InteractionHand.MAIN_HAND) FieldCrystals.openScreen.accept(worldPosition);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void addDisplayData(List<Component> displayList) {
        super.addDisplayData(displayList);
        displayList.add(blocked ? Component.translatable("hud.draconicascension.field_crystal.blocked").withStyle(ChatFormatting.RED)
                : Component.translatable("hud.draconicascension.field_crystal.powering", targets.length).withStyle(ChatFormatting.DARK_AQUA));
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
        o.addProperty("oxy", oxygen);
        o.addProperty("food", food);
        o.addProperty("oxyok", oxygenAllowed());
        o.addProperty("foodok", foodAllowed());
        o.addProperty("foodp", foodPoints);
        o.addProperty("foodmax", foodCapacity());
        o.addProperty("oxyop", GadgetConfig.get(GadgetConfig.FIELD_OXYGEN_OP));
        o.addProperty("foodop", GadgetConfig.get(GadgetConfig.FIELD_FOOD_OP));
        o.addProperty("aired", lastAir);
        o.addProperty("fed", lastFed);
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
            case "oxy" -> oxygen = !oxygen && oxygenAllowed();
            case "food" -> food = !food && foodAllowed();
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

    // ------------------------------------------------------------------ save / sync

    /**
     * Break: the item keeps the settings (#106, {@code ui.SavedSettings}) through our own component, copied by the loot
     * table, and only when they differ from a fresh crystal, so untouched crystals still stack. The buffer and stored
     * food are lost as before; the picked machines and their caps stay behind (they are positions near the old place).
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
        if (oxygen) t.putBoolean("oxy", true);
        if (food) t.putBoolean("food", true);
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
        oxygen = t.getBooleanOr("oxy", oxygen);
        food = t.getBooleanOr("food", food);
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
        tag.putBoolean("fc_oxy", oxygen);
        tag.putBoolean("fc_food", food);
        tag.putInt("fc_foodp", foodPoints);
        tag.putFloat("fc_foodsat", foodSat);
        if (owner != null) tag.putString("fc_owner", owner.toString());
        tag.putString("fc_owner_name", ownerName);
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
        oxygen = tag.getBooleanOr("fc_oxy", oxygen);
        food = tag.getBooleanOr("fc_food", food);
        foodPoints = Math.max(0, tag.getIntOr("fc_foodp", foodPoints));
        foodSat = Math.max(0, tag.getFloatOr("fc_foodsat", foodSat));
        java.util.UUID ow = dev.restjack.draconicascension.rift.RiftChannel.uuid(tag.getStringOr("fc_owner", ""));
        if (ow != null) owner = ow;
        ownerName = tag.getStringOr("fc_owner_name", ownerName);
    }
}
