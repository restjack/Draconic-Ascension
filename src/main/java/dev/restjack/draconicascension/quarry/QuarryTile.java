package dev.restjack.draconicascension.quarry;

import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.ITilePlaceListener;
import com.brandon3055.brandonscore.lib.datamanager.DataFlags;
import com.brandon3055.brandonscore.lib.datamanager.ManagedBool;
import com.brandon3055.brandonscore.lib.datamanager.ManagedByte;
import com.brandon3055.brandonscore.lib.datamanager.ManagedInt;
import com.brandon3055.brandonscore.lib.datamanager.ManagedLong;
import com.brandon3055.brandonscore.lib.datamanager.ManagedTextComponent;
import dev.restjack.draconicascension.MachineOwner;
import dev.restjack.draconicascension.team.Owned;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.restjack.draconicascension.quarry.QuarryMath.State;

/**
 * Quarry Controller (#511 part 1): the heart of the Crystal Quarry. It checks its 3x3 multiblock every tick (eight
 * Quarry Casings round it, the Quarry Crystal on top) and works only while it stands; a part broken pauses the job, which
 * is kept (also on the dropped controller, with the items it holds and its OP).
 * <p>
 * Lane mode: the owner picks a direction, how many chunks along it ("stop after"), Turn (come back one lane width over)
 * and the floor Y (default: down to bedrock, which is never mined), then presses Start. The job's lane and floor are
 * fixed when it starts ({@link QuarryMath.Lane}); it mines one chunk at a time from its highest block down, layer by
 * layer ({@link QuarryMath.Cursor}), at the tier's speed. Each block costs the tier's OP plus the distance fee
 * ({@link QuarryMath#cost}). The world rules (where it waits, what it steps over) are {@link QuarryWorld}.
 * <p>
 * Output: what a block drops goes into inventories touching any casing (item handler capability, so other mods'
 * storage and Rift Vaults too). What doesn't fit is held here ({@link #pending}) and the quarry waits until there is
 * room: it never drops items in the world. Power goes into any casing ({@link Quarries#controllerOf}) or the controller.
 * <p>
 * Chunk loading ({@link QuarryTickets}, server config): its own chunk and the chunk it mines; finished chunks let go at
 * once; out of power only its own chunk stays. A finished job stops, lets its chunks go and tells the owner in chat.
 * The {@code crystalQuarry} feature switch off stops placed quarries too.
 */
public class QuarryTile extends TileBCore implements MenuProvider, IInteractTile, ITilePlaceListener, Owned,
        dev.restjack.draconicascension.ScreenCapRate {
    /** Client to server: Start / resume (no data), Stop, Clear the job, the lane settings (byte dir, int length, bool turn, int floor). */
    public static final int PKT_START = 1, PKT_STOP = 2, PKT_CLEAR = 3, PKT_SETTINGS = 4;
    /** Positions it looks at in one tick at most (air and stepped-over blocks), so a tall empty chunk is cheap. */
    static final int SCAN_PER_TICK = 1024;
    /** Lane length a new controller starts with. */
    public static final int DEFAULT_LENGTH = 4;

    private final int tier;
    public final OPStorage energy;
    public final MachineOwner owner = new MachineOwner();

    // ------------------------------------------------------------------ synced for the screen and Jade (saved in writeExtraNBT)
    public final ManagedBool formed = register(new ManagedBool("formed", false, DataFlags.SYNC_TILE));
    public final ManagedByte state = register(new ManagedByte("state", (byte) 0, DataFlags.SYNC_TILE));
    public final ManagedByte dir = register(new ManagedByte("dir", (byte) QuarryMath.NORTH, DataFlags.SYNC_TILE));
    public final ManagedInt length = register(new ManagedInt("length", DEFAULT_LENGTH, DataFlags.SYNC_TILE));
    public final ManagedBool turn = register(new ManagedBool("turn", false, DataFlags.SYNC_TILE));
    public final ManagedInt floor = register(new ManagedInt("floor", QuarryMath.FLOOR_BEDROCK, DataFlags.SYNC_TILE));
    /** A job is set (running or stopped). */
    public final ManagedBool jobOn = register(new ManagedBool("job", false, DataFlags.SYNC_TILE));
    public final ManagedBool running = register(new ManagedBool("running", false, DataFlags.SYNC_TILE));
    /** The last job ran to its end (until a new one starts or it is cleared). */
    public final ManagedBool finished = register(new ManagedBool("finished", false, DataFlags.SYNC_TILE));
    public final ManagedInt index = register(new ManagedInt("index", 0, DataFlags.SYNC_TILE));
    public final ManagedInt total = register(new ManagedInt("total", 0, DataFlags.SYNC_TILE));
    public final ManagedInt layer = register(new ManagedInt("layer", 0, DataFlags.SYNC_CONTAINER));
    public final ManagedInt chunkX = register(new ManagedInt("cx", 0, DataFlags.SYNC_CONTAINER));
    public final ManagedInt chunkZ = register(new ManagedInt("cz", 0, DataFlags.SYNC_CONTAINER));
    public final ManagedLong mined = register(new ManagedLong("mined", 0L, DataFlags.SYNC_CONTAINER));
    public final ManagedLong costNow = register(new ManagedLong("cost", 0L, DataFlags.SYNC_CONTAINER));
    public final ManagedInt held = register(new ManagedInt("held", 0, DataFlags.SYNC_TILE));
    /** The last reply to a button, for the screen's status box; {@link #statusSeq} changes with every reply. */
    public final ManagedTextComponent status = register(new ManagedTextComponent("status", DataFlags.SYNC_CONTAINER));
    public final ManagedInt statusSeq = register(new ManagedInt("status_seq", 0, DataFlags.SYNC_CONTAINER));
    public final ManagedBool statusOk = register(new ManagedBool("status_ok", false, DataFlags.SYNC_CONTAINER));

    // ------------------------------------------------------------------ the job (saved, server side)
    private @Nullable QuarryMath.Lane lane;
    private int originX, originZ, floorY;
    private final QuarryMath.Cursor cursor = new QuarryMath.Cursor();
    /** Items mined that found no room yet: they wait here, never dropped. */
    private final List<ItemStack> pending = new ArrayList<>();
    /** Mining budget: blocks per second added each tick, a block costs 20. */
    private double budget;
    private long[] ticketsNow = new long[0];
    private @Nullable List<Map.Entry<BlockPos, Direction>> outputs;

    /** GameTests only: this block's own numbers, never saved, so no test changes the shared config (#484). */
    public @Nullable QuarryMath.Tuning testTuning;
    /** GameTests only: the feature switch for this block (null: the config's). */
    public @Nullable Boolean testFeature;
    /** GameTests only: every block mined, in order (null: not kept). */
    public @Nullable List<BlockPos> testLog;

    public QuarryTile(BlockPos pos, BlockState state) {
        super(Quarries.TILE.get(), pos, state);
        tier = state.getBlock() instanceof QuarryControllerBlock b ? b.tier : QuarryMath.DRAKE;
        QuarryMath.Tuning u = tuning();
        energy = new OPStorage(this, QuarryMath.buffer(u, tier), QuarryMath.input(u, tier), 0);
        capManager.setManaged("energy", CapabilityOP.OP, energy).saveTile().syncContainer();
        setServerSidePacketHandler(PKT_START, (in, p) -> start(p));
        setServerSidePacketHandler(PKT_STOP, (in, p) -> stop(p));
        setServerSidePacketHandler(PKT_CLEAR, (in, p) -> clear(p));
        setServerSidePacketHandler(PKT_SETTINGS, (in, p) -> settings(p, in.readByte(), in.readInt(), in.readBoolean(), in.readInt()));
        installIOTracker(energy);
    }

    public int tier() {
        return tier;
    }

    public QuarryMath.Tuning tuning() {
        return testTuning != null ? testTuning : QuarryConfig.tuning();
    }

    public boolean featureOn() {
        return testFeature != null ? testFeature : QuarryConfig.featureOn();
    }

    public State stateNow() {
        return State.of(state.get());
    }

    public boolean isFormed() {
        return formed.get();
    }

    /** The items it holds for want of room (a copy). */
    public List<ItemStack> pending() {
        return pending.stream().map(ItemStack::copy).toList();
    }

    /** The lane the settings make now (the tier's width). */
    public QuarryMath.Lane settingsLane() {
        return new QuarryMath.Lane(dir.get(), QuarryMath.width(tuning(), tier), length.get(), turn.get());
    }

    /** The running job's lane, or null. */
    public @Nullable QuarryMath.Lane lane() {
        return lane;
    }

    /** OP of one block in the chunk being mined (0 for Creative or when no job). */
    public long costPerBlock() {
        if (lane == null || cursor.index >= lane.total()) return 0;
        int[] off = lane.offset(cursor.index);
        return QuarryMath.cost(tuning(), tier, QuarryMath.distance(off[0], off[1]));
    }

    // ------------------------------------------------------------------ the multiblock

    /** True when the eight casings and the crystal are in place. Null when a part's chunk is not loaded (no change). */
    private @Nullable Boolean structure() {
        if (level == null) return null;
        BlockPos up = worldPosition.above();
        if (!level.isLoaded(up)) return null;
        boolean ok = level.getBlockState(up).is(Quarries.CRYSTAL.get());
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos p = worldPosition.offset(dx, 0, dz);
                if (!level.isLoaded(p)) return null;
                ok &= level.getBlockState(p).is(Quarries.CASING.get());
            }
        return ok;
    }

    /** Looks at the multiblock: forms (particles and a sound) or unforms (the job pauses, nothing is lost). */
    public void checkFormed() {
        if (!(level instanceof ServerLevel sl)) return;
        Boolean now = structure();
        if (now == null || now == formed.get()) return;
        formed.set(now);
        outputs = null;
        setChanged();
        BlockState s = getBlockState();
        if (s.hasProperty(QuarryControllerBlock.FORMED) && s.getValue(QuarryControllerBlock.FORMED) != now)
            sl.setBlockAndUpdate(worldPosition, s.setValue(QuarryControllerBlock.FORMED, now));
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 1.5, z = worldPosition.getZ() + 0.5;
        if (now) {
            sl.sendParticles(ParticleTypes.END_ROD, x, y, z, 40, 1.2, 0.6, 1.2, 0.02);
            sl.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8F, 1.2F);
        } else {
            sl.sendParticles(ParticleTypes.SMOKE, x, y, z, 20, 1.0, 0.4, 1.0, 0.01);
            sl.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.8F, 1.0F);
        }
    }

    /** One of the multiblock's own blocks (the 3x3 base and the crystal): never mined. */
    boolean ownBlock(BlockPos p) {
        int dx = p.getX() - worldPosition.getX(), dy = p.getY() - worldPosition.getY(), dz = p.getZ() - worldPosition.getZ();
        if (dy == 1) return dx == 0 && dz == 0;
        return dy == 0 && Math.abs(dx) <= 1 && Math.abs(dz) <= 1;
    }

    /** Every block touching a casing (not part of the quarry), with the face that touches it. */
    private List<Map.Entry<BlockPos, Direction>> outputs() {
        if (outputs != null) return outputs;
        Map<BlockPos, Direction> out = new LinkedHashMap<>();
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos c = worldPosition.offset(dx, 0, dz);
                for (Direction d : Direction.values()) {
                    BlockPos n = c.relative(d);
                    if (!ownBlock(n)) out.putIfAbsent(n.immutable(), d.getOpposite());
                }
            }
        outputs = List.copyOf(out.entrySet());
        return outputs;
    }

    /** Puts held items into the inventories touching the casings; returns true when none are left. */
    boolean flush(ServerLevel sl) {
        if (pending.isEmpty()) return true;
        for (var o : outputs()) {
            if (pending.isEmpty()) break;
            if (!sl.isLoaded(o.getKey())) continue;
            ResourceHandler<ItemResource> h = sl.getCapability(Capabilities.Item.BLOCK, o.getKey(), o.getValue());
            if (h == null) continue;
            for (int i = 0; i < pending.size(); i++) {
                ItemStack s = pending.get(i);
                int moved = ResourceHandlerUtil.insertStacking(h, ItemResource.of(s), s.getCount(), null);
                if (moved > 0) pending.set(i, s.copyWithCount(s.getCount() - moved));
            }
            pending.removeIf(ItemStack::isEmpty);
        }
        held.set(pending.stream().mapToInt(ItemStack::getCount).sum());
        setChanged();
        return pending.isEmpty();
    }

    // ------------------------------------------------------------------ requests (client to server)

    public void requestStart() {
        sendPacketToServer(out -> {}, PKT_START);
    }

    public void requestStop() {
        sendPacketToServer(out -> {}, PKT_STOP);
    }

    public void requestClear() {
        sendPacketToServer(out -> {}, PKT_CLEAR);
    }

    public void requestSettings(int d, int len, boolean t, int fl) {
        sendPacketToServer(out -> out.writeByte(d).writeInt(len).writeBoolean(t).writeInt(fl), PKT_SETTINGS);
    }

    /** May this player change it? The owner, their team or an op; claims an unowned block. */
    public boolean mayEdit(ServerPlayer player) {
        return owner.edit(player, this::setChanged);
    }

    /** Server: the lane settings. Only while no job is set. Null when set, else the refusal's key. */
    public @Nullable String settings(@Nullable ServerPlayer p, int d, int len, boolean t, int fl) {
        if (p != null && !mayEdit(p)) return reply("locked");
        if (jobOn.get()) return reply("job_set");
        int max = Math.max(1, QuarryMath.maxLength(tuning(), tier, t));
        dir.set((byte) Math.floorMod(d, 4));
        length.set(Math.max(1, Math.min(max, len)));
        turn.set(t);
        floor.set(level == null || fl == QuarryMath.FLOOR_BEDROCK || fl <= level.getMinY() ? QuarryMath.FLOOR_BEDROCK
                : Math.min(level.getMaxY(), fl));
        setChanged();
        return null;
    }

    /** Server: Start a new job from the settings, or carry on with a stopped one. Null when started, else the refusal's key. */
    public @Nullable String start(@Nullable ServerPlayer p) {
        if (p != null && !mayEdit(p)) return reply("locked");
        if (!formed.get()) return reply("not_formed");
        if (!featureOn()) return reply("feature_off");
        if (jobOn.get()) {
            if (running.get()) return reply("running");
            running.set(true);
            setChanged();
            return ok("resumed");
        }
        QuarryMath.Lane l = settingsLane();
        QuarryMath.Tuning u = tuning();
        if (!QuarryMath.fits(u, l)) return reply("too_big", l.total(), u.maxChunks());
        lane = l;
        originX = worldPosition.getX() >> 4;
        originZ = worldPosition.getZ() >> 4;
        floorY = QuarryMath.floor(floor.get(), level.getMinY(), level.getMaxY());
        cursor.index = 0;
        cursor.top = QuarryMath.Cursor.UNSET;
        mined.set(0);
        total.set(l.total());
        index.set(0);
        jobOn.set(true);
        running.set(true);
        finished.set(false);
        budget = 0;
        setChanged();
        return ok("started", l.total());
    }

    /** Server: Stop (the job is kept; Start carries on). */
    public @Nullable String stop(@Nullable ServerPlayer p) {
        if (p != null && !mayEdit(p)) return reply("locked");
        if (!running.get()) return reply("not_running");
        running.set(false);
        setChanged();
        return ok("stopped");
    }

    /** Server: Clear a stopped or finished job, so the settings can change. Held items stay held. */
    public @Nullable String clear(@Nullable ServerPlayer p) {
        if (p != null && !mayEdit(p)) return reply("locked");
        if (running.get()) return reply("stop_first");
        lane = null;
        jobOn.set(false);
        finished.set(false);
        cursor.index = 0;
        cursor.top = QuarryMath.Cursor.UNSET;
        index.set(0);
        total.set(0);
        setChanged();
        return ok("cleared");
    }

    private String reply(String key, Object... args) {
        setStatus(Component.translatable("msg.draconicascension.quarry." + key, args), false);
        return key;
    }

    private @Nullable String ok(String key, Object... args) {
        setStatus(Component.translatable("msg.draconicascension.quarry." + key, args), true);
        return null;
    }

    private void setStatus(Component c, boolean good) {
        status.set(c);
        statusOk.set(good);
        statusSeq.set(statusSeq.get() + 1);
    }

    // ------------------------------------------------------------------ tick

    /** The open screen gets the energy store every few ticks (#462). */
    @Override
    public void detectAndSendChanges(boolean containerListeners) {
        if (!dev.restjack.draconicascension.ScreenCapRate.holdCaps(this, containerListeners)) super.detectAndSendChanges(containerListeners);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl)) return;
        QuarryMath.Tuning u = tuning();
        long cap = QuarryMath.buffer(u, tier);
        if (energy.getMaxOPStored() != cap) energy.setCapacity(Math.max(cap, energy.getOPStored()));
        long in = QuarryMath.input(u, tier);
        if (energy.maxReceive() != in) energy.setMaxReceive(in);
        checkFormed();
        if (sl.getGameTime() % 40 == Math.floorMod(worldPosition.asLong(), 40)) outputs = null; // a new chest next to it
        State st = work(sl, u);
        dev.restjack.draconicascension.ManagedBytes.set(state, st.ordinal());
        index.set(cursor.index);
        layer.set(cursor.started() ? cursor.y : 0);
        costNow.set(costPerBlock());
        tickets(sl, u, st);
    }

    private State work(ServerLevel sl, QuarryMath.Tuning u) {
        if (!formed.get()) return State.NOT_FORMED;
        if (!pending.isEmpty() && sl.getGameTime() % 10 == 0) flush(sl);
        if (!featureOn()) return State.FEATURE_OFF;
        if (!jobOn.get() || lane == null) return finished.get() ? State.FINISHED : State.IDLE;
        if (!running.get()) return State.STOPPED;
        if (u.onlyOwnerOnline() && !ownerOnline(sl)) {
            QuarryTickets.sleep(sl, worldPosition, owner.get());
            return State.OWNER_AWAY;
        }
        QuarryTickets.awake(worldPosition, owner.get());
        if (!pending.isEmpty() && !flush(sl)) {
            budget = 0;
            return State.OUTPUT_FULL;
        }
        if (cursor.index >= lane.total()) return finish(sl);
        int[] off = lane.offset(cursor.index);
        int cx = originX + off[0], cz = originZ + off[1];
        chunkX.set(cx);
        chunkZ.set(cz);
        if (!sl.hasChunk(cx, cz)) return State.LOADING;
        if (!cursor.started()) {
            if (!cursor.begin(top(sl, cx, cz), floorY)) return State.RUNNING; // nothing above the floor: on to the next chunk
        }
        double speed = QuarryMath.speed(u, tier);
        budget = Math.min(budget + speed, Math.max(20, speed + 20));
        if (budget < 20) return State.RUNNING;
        FakePlayer as = QuarryWorld.as(sl, owner.get(), owner.name());
        BlockPos at = new BlockPos(cx << 4, 0, cz << 4);
        if (QuarryWorld.chunkGuarded(sl, at, owner.get())) return State.PROTECTED;
        long cost = QuarryMath.cost(u, tier, QuarryMath.distance(off[0], off[1]));
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int scanned = 0; scanned < SCAN_PER_TICK && budget >= 20; scanned++) {
            pos.set((cx << 4) + cursor.localX(), cursor.y, (cz << 4) + cursor.localZ());
            if (!sl.getWorldBorder().isWithinBounds(pos)) return State.BORDER;
            BlockState bs = sl.getBlockState(pos);
            if (ownBlock(pos) || QuarryWorld.skipped(sl, pos, bs)) {
                if (cursor.advance(floorY)) return State.RUNNING; // chunk done: the next one loads, this one lets go
                continue;
            }
            if (sl.getServer().isUnderSpawnProtection(sl, pos, as) || QuarryWorld.cancelled(sl, pos, bs, as)) return State.PROTECTED;
            if (cost > 0 && energy.getOPStored() < cost) {
                budget = 0;
                return State.NO_POWER;
            }
            BlockPos p = pos.immutable();
            List<ItemStack> drops = QuarryWorld.drops(sl, p, bs, as);
            sl.removeBlock(p, false);
            if (cost > 0) energy.modifyEnergyStored(-cost);
            mined.set(mined.get() + 1);
            budget -= 20;
            if (testLog != null) testLog.add(p);
            for (ItemStack d : drops) if (!d.isEmpty()) pending.add(d.copy());
            boolean room = flush(sl);
            boolean done = cursor.advance(floorY);
            setChanged();
            if (!room) return State.OUTPUT_FULL;
            if (done) return State.RUNNING;
        }
        return State.RUNNING;
    }

    /** The highest block of a chunk (the world's lowest Y less one when it is empty). */
    static int top(ServerLevel sl, int cx, int cz) {
        LevelChunk c = sl.getChunk(cx, cz);
        int top = sl.getMinY() - 1;
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) top = Math.max(top, c.getHeight(Heightmap.Types.WORLD_SURFACE, x, z));
        return Math.min(top, sl.getMaxY());
    }

    private boolean ownerOnline(ServerLevel sl) {
        UUID o = owner.get();
        return o != null && sl.getServer().getPlayerList().getPlayer(o) != null;
    }

    /** The job ran to its end: it stops, lets its chunks go and tells the owner. */
    private State finish(ServerLevel sl) {
        jobOn.set(false);
        running.set(false);
        finished.set(true);
        lane = null;
        setChanged();
        UUID o = owner.get();
        ServerPlayer p = o == null ? null : sl.getServer().getPlayerList().getPlayer(o);
        if (p != null) Feedback.chat(p, getBlockState().getBlock().getName(), Feedback.Kind.DONE, "msg.draconicascension.quarry.finished",
                total.get(), NumberFormat.full(mined.get()), worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
        sl.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.6F, 1.4F);
        return State.FINISHED;
    }

    /** Holds the chunks this state needs ({@link QuarryMath#loadedChunks}); nothing when chunk loading is off. */
    private void tickets(ServerLevel sl, QuarryMath.Tuning u, State st) {
        int n = u.chunkLoading() ? QuarryMath.loadedChunks(st) : 0;
        long[] want;
        if (n == 0) want = new long[0];
        else if (n == 1 || lane == null || cursor.index >= lane.total()) want = new long[]{ChunkPos.pack(worldPosition)};
        else {
            int[] off = lane.offset(cursor.index);
            want = new long[]{ChunkPos.pack(worldPosition), ChunkPos.pack(originX + off[0], originZ + off[1])};
        }
        if (Arrays.equals(want, ticketsNow)) return;
        ticketsNow = want;
        QuarryTickets.sync(sl, worldPosition, want);
    }

    /** Chunks it holds now (GameTests). */
    public int heldChunks() {
        return level instanceof ServerLevel sl ? QuarryTickets.heldBy(sl, worldPosition) : 0;
    }

    // ------------------------------------------------------------------ interaction

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer)) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        player.openMenu(this, worldPosition);
        return InteractionResult.CONSUME;
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new QuarryMenu(id, inv, this);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public void onTilePlaced(net.minecraft.world.item.context.BlockPlaceContext context, BlockState state) {
        owner.placed(context.getPlayer());
    }

    @Override public UUID accessOwner() { return owner.get(); }
    @Override public String accessOwnerName() { return owner.name(); }

    /** Broken: its chunks let go. The job, the held items and the OP go onto the dropped item (never into the world). */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel sl) {
            QuarryTickets.releaseAll(sl, pos);
            QuarryTickets.awake(pos, owner.get());
            ticketsNow = new long[0];
        }
        super.preRemoveSideEffects(pos, state);
    }

    // ------------------------------------------------------------------ save + item

    private HolderLookup.Provider registries() {
        return level != null ? level.registryAccess() : RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    /** Settings, job, cursor and held items ({@code item}: the dropped item's copy, with the OP). */
    CompoundTag data(boolean item) {
        CompoundTag t = new CompoundTag();
        t.putInt("dir", dir.get());
        t.putInt("length", length.get());
        t.putBoolean("turn", turn.get());
        t.putInt("floor", floor.get());
        t.putBoolean("finished", finished.get());
        t.putLong("mined", mined.get());
        if (jobOn.get() && lane != null) {
            t.putBoolean("job", true);
            t.putBoolean("running", running.get());
            t.putInt("jdir", lane.dir());
            t.putInt("jwidth", lane.width());
            t.putInt("jlength", lane.length());
            t.putBoolean("jturn", lane.turn());
            t.putInt("ox", originX);
            t.putInt("oz", originZ);
            t.putInt("fy", floorY);
            t.putInt("index", cursor.index);
            t.putInt("total", lane.total());
            if (cursor.started()) {
                t.putInt("top", cursor.top);
                t.putInt("y", cursor.y);
                t.putInt("cell", cursor.cell);
            }
        }
        if (!pending.isEmpty()) {
            ListTag list = new ListTag();
            var ops = RegistryOps.create(NbtOps.INSTANCE, registries());
            for (ItemStack s : pending) {
                CompoundTag e = new CompoundTag();
                e.store("item", ItemStack.CODEC, ops, s);
                list.add(e);
            }
            t.put("pending", list);
        }
        if (item && energy.getOPStored() > 0) t.putLong("e", energy.getOPStored());
        return t;
    }

    void load(CompoundTag t, boolean item) {
        dir.set((byte) Math.floorMod(t.getIntOr("dir", QuarryMath.NORTH), 4));
        length.set(Math.max(1, t.getIntOr("length", DEFAULT_LENGTH)));
        turn.set(t.getBooleanOr("turn", false));
        floor.set(t.getIntOr("floor", QuarryMath.FLOOR_BEDROCK));
        finished.set(t.getBooleanOr("finished", false));
        mined.set(Math.max(0, t.getLongOr("mined", 0L)));
        if (t.getBooleanOr("job", false)) {
            lane = new QuarryMath.Lane(t.getIntOr("jdir", 0), t.getIntOr("jwidth", 1), t.getIntOr("jlength", 1), t.getBooleanOr("jturn", false));
            originX = t.getIntOr("ox", worldPosition.getX() >> 4);
            originZ = t.getIntOr("oz", worldPosition.getZ() >> 4);
            if (item) { // placed again somewhere else: the lane starts from where the controller is now
                originX = worldPosition.getX() >> 4;
                originZ = worldPosition.getZ() >> 4;
            }
            floorY = t.getIntOr("fy", 0);
            cursor.index = Math.max(0, t.getIntOr("index", 0));
            cursor.top = t.getIntOr("top", QuarryMath.Cursor.UNSET);
            cursor.y = t.getIntOr("y", 0);
            cursor.cell = Math.max(0, Math.min(QuarryMath.CELLS - 1, t.getIntOr("cell", 0)));
            if (item) cursor.top = QuarryMath.Cursor.UNSET; // a new spot: the chunk is read again from its top
            jobOn.set(true);
            running.set(t.getBooleanOr("running", false));
            total.set(lane.total());
            index.set(cursor.index);
        } else {
            lane = null;
            jobOn.set(false);
            running.set(false);
            total.set(0);
            index.set(0);
        }
        pending.clear();
        var ops = RegistryOps.create(NbtOps.INSTANCE, registries());
        for (Tag e : t.getList("pending").orElseGet(ListTag::new)) {
            if (!(e instanceof CompoundTag c)) continue;
            ItemStack s = c.read("item", ItemStack.CODEC, ops).orElse(ItemStack.EMPTY);
            if (!s.isEmpty()) pending.add(s);
        }
        held.set(pending.stream().mapToInt(ItemStack::getCount).sum());
        if (item && t.contains("e")) {
            long e = Math.max(0, t.getLongOr("e", 0L));
            energy.setCapacity(Math.max(QuarryMath.buffer(tuning(), tier), e));
            energy.modifyEnergyStored(e - energy.getOPStored());
        }
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        CompoundTag t = data(false);
        t.putBoolean("formed", formed.get());
        owner.save(t);
        tag.put("quarry", t);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("quarry").ifPresent(t -> {
            load(t, false);
            formed.set(t.getBooleanOr("formed", false));
            owner.load(t);
        });
        dev.restjack.draconicascension.EnergyStores.clampToCapacity(energy);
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
        CompoundTag t = data(true);
        if (t.getBooleanOr("job", false) || t.contains("pending") || t.contains("e") || t.getLongOr("mined", 0L) > 0
                || t.getIntOr("dir", 0) != QuarryMath.NORTH || t.getIntOr("length", DEFAULT_LENGTH) != DEFAULT_LENGTH || t.getBooleanOr("turn", false)
                || t.getIntOr("floor", QuarryMath.FLOOR_BEDROCK) != QuarryMath.FLOOR_BEDROCK)
            components.set(Quarries.DATA.get(), CustomData.of(t));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(Quarries.DATA.get());
        if (d != null) load(d.copyTag(), true);
    }
}
