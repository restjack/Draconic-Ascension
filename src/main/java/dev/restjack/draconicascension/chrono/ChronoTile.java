package dev.restjack.draconicascension.chrono;

import codechicken.lib.data.MCDataInput;
import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.IRSSwitchable;
import com.brandon3055.brandonscore.lib.datamanager.DataFlags;
import com.brandon3055.brandonscore.lib.datamanager.ManagedBool;
import com.brandon3055.brandonscore.lib.datamanager.ManagedByte;
import com.brandon3055.brandonscore.lib.datamanager.ManagedInt;
import com.brandon3055.brandonscore.lib.datamanager.ManagedLong;
import com.brandon3055.brandonscore.lib.datamanager.ManagedString;
import com.brandon3055.brandonscore.lib.datamanager.ManagedTextComponent;
import com.brandon3055.brandonscore.lib.datamanager.ManagedUUID;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.pedestal.PedestalTravel;
import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.StatusLine;
import dev.restjack.draconicascension.ward.WardCrystalTile;
import dev.restjack.draconicascension.ward.WardIndex;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static dev.restjack.draconicascension.chrono.ChronoLogic.*;

/**
 * Chrono Crystal block entity (#512). Every tick it pays for and runs the extra ticks of the blocks it speeds up:
 * {@code multiplier - 1} more block entity ticks for each machine (the block's own ticker), and extra random ticks
 * spread over the growing blocks at {@code multiplier - 1} times vanilla's rate.
 * <p>
 * Once a second (and when any crystal changes) it looks again at what is in its cube: block entities with a ticker,
 * and blocks that take random ticks. It leaves out its own kind, the blocked list and tag, blocks in a chunk guarded
 * by someone else's Ward Crystal (one that warded it before this crystal was placed) or FTB claim, unloaded and non-ticking chunks, and blocks a stronger crystal already
 * speeds up (no stacking, {@link ChronoLogic#beats}; only a crystal that runs, so has the power, claims: {@link #claims}). Saved: OP, the On switch, radius, mode, redstone mode and owner.
 */
public class ChronoTile extends TileBCore implements IRSSwitchable, MenuProvider, IInteractTile, dev.restjack.draconicascension.team.Owned {
    /** Client to server: the On switch (int 0 / 1), the radius (int), the mode (int). */
    public static final int PKT_ON = 70, PKT_RADIUS = 71, PKT_MODE = 72;
    /**
     * #559, client to server: a cube axis (byte 0 radius / 1 offset, byte axis, int change), the list mode (int), a row's
     * tick (byte kind, the row key, bool on, bool all of that block), a row's speed (byte kind, the row key, int setting),
     * Show range (int 0 / 1). A row key is a machine's packed position (long) or a growing block's id (string).
     */
    public static final int PKT_AXIS = 73, PKT_LIST = 74, PKT_TICK = 75, PKT_SPEED = 76, PKT_SHOW = 77;
    /** #559: row kinds. */
    public static final int ROW_MACHINE = 0, ROW_GROWTH = 1;
    /** #559: the most rows sent to the screen, and the most saved per-row choices (ticks and speeds) of each kind. */
    public static final int ROWS_MAX = 160, STORED_MAX = 1024, GROWTH_STORED_MAX = 256;
    /** Ticks between two looks at the cube when nothing changed. */
    static final int RESCAN = 20;
    /** The block tag of blocks never sped up. */
    public static final TagKey<Block> BLOCKED_TAG = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "chrono_blocked"));
    /** #590: the growing blocks Growth speeds up (an allowlist: grass, leaves, ice and the like are left alone). */
    public static final TagKey<Block> GROWTH_TAG = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "chrono_growth"));
    /** #590: blocks in {@link #BLOCKED_TAG} that gain nothing from a speed-up (storage, energy crystals): the reason a row shows. */
    public static final TagKey<Block> NO_GAIN_TAG = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "chrono_no_gain"));

    private final int tier;
    private final boolean creative;
    public final OPStorage opStorage;

    public final ManagedBool on = register(new ManagedBool("on", true, DataFlags.SAVE_NBT_SYNC_TILE));
    /** The radius set; 0 = the tier's limit. */
    public final ManagedByte radius = register(new ManagedByte("radius", (byte) 0, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte mode = register(new ManagedByte("mode", (byte) MODE_BOTH, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedUUID owner = register(new ManagedUUID("owner", (UUID) null, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedString ownerName = register(new ManagedString("owner_name", "", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte state = register(new ManagedByte("state", (byte) OFF, DataFlags.SYNC_TILE));
    /** The multiplier it runs at (the cap may lower it); the renderer spins its ring by it. */
    public final ManagedByte multiplierNow = register(new ManagedByte("mult", (byte) 1, DataFlags.SYNC_TILE));
    public final ManagedInt machines = register(new ManagedInt("n_machines", 0, DataFlags.SYNC_CONTAINER));
    public final ManagedInt growing = register(new ManagedInt("n_growth", 0, DataFlags.SYNC_CONTAINER));
    /** OP a tick the blocks in range cost (paid only while running). */
    public final ManagedLong costNow = register(new ManagedLong("cost", 0L, DataFlags.SYNC_CONTAINER));
    public final ManagedTextComponent status = register(new ManagedTextComponent("status", DataFlags.SYNC_CONTAINER));
    public final ManagedInt statusSeq = register(new ManagedInt("status_seq", 0, DataFlags.SYNC_CONTAINER));
    /** #559: the cube's radius per axis (-1 = unset: {@link #radiusNow()}, so old crystals keep their cube) and offset. */
    public final ManagedByte radX = register(new ManagedByte("rad_x", (byte) -1, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte radY = register(new ManagedByte("rad_y", (byte) -1, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte radZ = register(new ManagedByte("rad_z", (byte) -1, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte offX = register(new ManagedByte("off_x", (byte) 0, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte offY = register(new ManagedByte("off_y", (byte) 0, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte offZ = register(new ManagedByte("off_z", (byte) 0, DataFlags.SAVE_NBT_SYNC_TILE));
    /** #559: All / Allow / Deny for the ticks in the list. */
    public final ManagedByte listMode = register(new ManagedByte("list_mode", (byte) LIST_ALL, DataFlags.SAVE_NBT_SYNC_TILE));
    /** #559: the cube's outline in the world (the eye button). */
    public final ManagedBool showRange = register(new ManagedBool("show_range", false, DataFlags.SAVE_NBT_SYNC_TILE));
    /** #559: the list for the screen (only built while someone has it open): see {@link #rowsTag}. */
    public final com.brandon3055.brandonscore.lib.datamanager.ManagedNBT rows = register(new com.brandon3055.brandonscore.lib.datamanager.ManagedNBT("rows", DataFlags.SYNC_CONTAINER));

    /** GameTests only (#484: never the shared config): this crystal's own numbers, feature switch and random tick speed. */
    public @Nullable Tuning testTuning;
    public @Nullable Boolean testSwitch;
    public int testRandomTickSpeed = -1;
    /** #590 GameTests: build the list rows as if someone had the screen open. */
    public boolean testViewed;
    /** Client only: the dial hand's angle in whole turns and the frame time it was last moved (the renderer keeps them). */
    public float clientHandTurns, clientHandTime = -1;

    /** A machine it speeds up: its block entity, the state its ticker was taken for, that ticker and its speed (#559). */
    private record Machine(BlockEntity be, BlockPos pos, Block block, BlockEntityTicker<BlockEntity> ticker, int mult) {}

    /** #559: the growing blocks of one kind in the cube: how many there are, the ones it speeds up, and their speed. */
    private static final class Growth {
        final Block block;
        final int mult;
        int found;
        long[] list = new long[0];
        int n;
        double debt;

        Growth(Block block, int mult) {
            this.block = block;
            this.mult = mult;
        }

        void add(long p) {
            if (n == list.length) list = java.util.Arrays.copyOf(list, Math.max(16, n * 2));
            list[n++] = p;
        }
    }

    private final List<Machine> machineList = new ArrayList<>();
    private final Map<Block, Growth> growthGroups = new java.util.LinkedHashMap<>();
    /** #590: the random-ticking blocks in the cube it leaves alone, per kind: {how many, why} (a greyed row each). */
    private final Map<Block, int[]> greyGrowth = new java.util.LinkedHashMap<>();
    private int growthCount;
    /** #559: the machines found in the cube at the last look (position to block): the rows a packet may change. */
    private final Map<Long, Block> machinesFound = new HashMap<>();
    /** #559: per-row choices: ticks and speed settings ({@link ChronoLogic#speed}), machines by position, growth by block. */
    private final Set<Long> tickedMachines = new java.util.LinkedHashSet<>();
    private final Map<Long, Integer> machineSpeed = new HashMap<>();
    private final Set<Block> tickedGrowth = new java.util.LinkedHashSet<>();
    private final Map<Block, Integer> growthSpeed = new java.util.LinkedHashMap<>();
    /** #559: the screen's rows of the last look (null while nobody has the screen open). */
    private @Nullable List<CompoundTag> rowList;
    /** Positions whose ticker threw: left alone until the crystal is placed again. */
    private final Set<Long> broken = new HashSet<>();
    private boolean indexed, signalRead;
    /** It ran this tick (it paid for its blocks), so it claims them against weaker crystals (#512 follow-up). */
    private boolean claiming;
    /** #587: a fresh look at the cube: mark its machines with their speed (the Chrono tag) on the next running tick. */
    private boolean markDue;
    private long scannedVersion = -1;
    private int ticks;
    /** #559: the index version the list was last built for while it was not running. */
    private long listVersion = -1;
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

    public ChronoTile(BlockPos pos, BlockState state) {
        super(Chronos.TILE.get(), pos, state);
        tier = state.getBlock() instanceof ChronoCrystalBlock b ? b.tier : 0;
        creative = state.getBlock() instanceof ChronoCrystalBlock b && b.creative;
        long buf = ChronoLogic.buffer(tuning(), tier);
        opStorage = new OPStorage(this, buf, buf, 0);
        capManager.setManaged("energy", CapabilityOP.OP, opStorage).syncContainer();
    }

    public int tier() {
        return tier;
    }

    public boolean creative() {
        return creative;
    }

    public Tuning tuning() {
        return testTuning != null ? testTuning : ChronoConfig.tuning();
    }

    public boolean featureOn() {
        return testSwitch != null ? testSwitch : ChronoConfig.featureOn();
    }

    public int multiplier() {
        return ChronoLogic.multiplier(tuning(), tier, creative);
    }

    public int radiusMax() {
        return ChronoLogic.radiusMax(tuning(), tier, creative);
    }

    /** The radius it covers now: the one set, never above the limit; 0 (unset) = the limit. */
    public int radiusNow() {
        int r = radius.get(), max = radiusMax();
        return r <= 0 ? max : Math.min(r, max);
    }

    public int modeNow() {
        return ChronoLogic.mode(mode.get());
    }

    /** #559: the cube's radius on each axis: the one set (never above the limit), or {@link #radiusNow()} when unset. */
    public int[] radiusAxes() {
        int max = radiusMax(), now = radiusNow();
        int[] r = {radX.get(), radY.get(), radZ.get()};
        for (int i = 0; i < 3; i++) r[i] = r[i] < 0 ? now : Math.min(r[i], max);
        return r;
    }

    /** #559: the cube's offset from the crystal on each axis, within the limit. */
    public int[] offsetAxes() {
        int max = offsetMax();
        return new int[]{Math.clamp(offX.get(), -max, max), Math.clamp(offY.get(), -max, max), Math.clamp(offZ.get(), -max, max)};
    }

    public int offsetMax() {
        return ChronoLogic.offsetMax(tuning(), tier, creative);
    }

    /** #559: the cube relative to the crystal ({@link ChronoLogic#box}). */
    public int[] box() {
        return ChronoLogic.box(radiusAxes(), offsetAxes());
    }

    public int listModeNow() {
        return ChronoLogic.listMode(listMode.get());
    }

    /**
     * #559: the speed this crystal gives the block {@code block} at {@code p} (a machine or a growing block): 0 outside its
     * cube or not of its mode, 1 when the list or the row's Off leaves it out, else the row's speed (never above the
     * crystal's multiplier, so never above the server cap). Rivals ask it for no stacking.
     */
    public int speedFor(BlockPos p, Block block, boolean machine) {
        BlockPos c = worldPosition;
        if (!ChronoLogic.inBox(box(), p.getX() - c.getX(), p.getY() - c.getY(), p.getZ() - c.getZ())) return 0;
        return speedForInBox(p.asLong(), block, machine);
    }

    private int speedForInBox(long p, Block block, boolean machine) {
        int m = modeNow();
        if (machine ? !ChronoLogic.machines(m) : !ChronoLogic.growth(m)) return 0;
        boolean tk = machine ? tickedMachines.contains(p) : tickedGrowth.contains(block);
        if (!ChronoLogic.allowed(listModeNow(), tk)) return 1;
        Integer set = machine ? machineSpeed.get(p) : growthSpeed.get(block);
        return ChronoLogic.speed(set == null ? SPEED_TOP : set, multiplier());
    }

    public int state() {
        return state.get();
    }

    public int targets() {
        return machines.get() + growing.get();
    }

    /** The status line the screen and Jade show. */
    public StatusLine statusLine() {
        return ChronoLogic.status(state.get(), getRSMode().index, targets(), multiplierNow.get(), costNow.get());
    }

    /** True while it may run: the feature, the On switch and redstone let it (power does not count). */
    boolean active() {
        return !isRemoved() && featureOn() && on.get() && isTileEnabled();
    }

    /**
     * True while it claims its blocks against weaker crystals (no stacking): it may run and it ran on its last tick, so
     * it had the power for them. An unpowered, switched-off or redstone-stopped crystal claims nothing, and a weaker
     * powered one in range speeds the shared blocks up instead (#512 follow-up). The claim changes only when the running
     * state does, and a crystal that ran dry starts again only with {@link ChronoLogic#restartNeed} stored, so a
     * crystal at the edge of its power hands blocks back and forth at most about once a second, never every tick.
     */
    public boolean claims() {
        return claiming && active();
    }

    private void setClaiming(boolean v) {
        if (claiming == v) return;
        claiming = v;
        if (v) markDue = true;
        else unmarkAll();
        ChronoIndex.changed();
    }

    /** #587: it stopped speeding its machines up: their Chrono tag goes at once. */
    private void unmarkAll() {
        if (level == null || level.isClientSide()) return;
        for (Machine m : machineList) ChronoSpeed.unmark(level, m.pos().asLong(), m.mult());
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl)) return;
        signalRead = dev.restjack.draconicascension.ui.SignalRecheck.tick(this, signalRead);
        if (!indexed) {
            ChronoIndex.add(this);
            indexed = true;
        }
        long buf = ChronoLogic.buffer(tuning(), tier);
        if (opStorage.getMaxOPStored() != buf) opStorage.setCapacity(Math.max(buf, opStorage.getOPStored()));
        if (opStorage.maxReceive() != opStorage.getMaxOPStored()) opStorage.setMaxReceive(opStorage.getMaxOPStored());
        work(sl);
    }

    /** One tick's work: decide the state, pay, and run the extra ticks. */
    void work(ServerLevel sl) {
        ticks++;
        boolean feature = featureOn(), active = active();
        int mult = multiplier();
        if (multiplierNow.get() != mult) multiplierNow.set((byte) Math.min(127, mult));
        if (!active) {
            setClaiming(false);
            clearTargets();
            setState(decide(feature, on.get(), isTileEnabled(), 0, creative, 0, 0));
            // #559: the list still shows what is in the cube, so it can be set up before it runs
            if (feature && viewed(sl) && (listVersion != ChronoIndex.version() || ticks % RESCAN == 0)) {
                scan(sl);
                listVersion = ChronoIndex.version();
                clearTargets();
            }
            return;
        }
        if (scannedVersion != ChronoIndex.version() || ticks % RESCAN == 0) scan(sl);
        int n = machineList.size() + growthCount;
        long cost = creative ? 0 : costOf(tuning().baseCost());
        if (costNow.get() != cost) costNow.set(cost);
        // a crystal that ran dry waits for a second's worth before it starts (and claims) again
        long need = state.get() == NO_POWER ? ChronoLogic.restartNeed(cost) : cost;
        int s = decide(true, true, true, n, creative, opStorage.getOPStored(), need);
        setState(s);
        setClaiming(s == RUNNING);
        if (s != RUNNING) return;
        if (cost > 0) opStorage.modifyEnergyStored(-cost);
        if (mult > 1) {
            speedMachines(sl, mult);
            speedGrowth(sl, mult);
        }
        if (markDue) { // #587: the Chrono tag, renewed at each look at the cube
            markDue = false;
            for (Machine m : machineList) ChronoSpeed.mark(sl, m.pos().asLong(), m.mult());
        }
    }

    private void setState(int s) {
        if (state.get() == s) return;
        state.set((byte) s);
        if (level != null) level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
    }

    private void clearTargets() {
        if (!machineList.isEmpty() || growthCount > 0 || !growthGroups.isEmpty()) {
            machineList.clear();
            growthGroups.clear();
            growthCount = 0;
        }
        if (machines.get() != 0) machines.set(0);
        if (growing.get() != 0) growing.set(0);
        if (costNow.get() != 0) costNow.set(0L);
        scannedVersion = -1;
    }

    // ------------------------------------------------------------------ speeding up

    /** #559: OP a tick for what it speeds up now: each machine and each growing block at its own speed. */
    long costOf(long base) {
        long sum = 0;
        for (Machine m : machineList) sum = addSat(sum, ChronoLogic.cost(base, m.mult(), 1));
        for (Growth g : growthGroups.values()) if (g.n > 0) sum = addSat(sum, ChronoLogic.cost(base, g.mult, g.n));
        return sum;
    }

    private static long addSat(long a, long b) {
        long r = a + b;
        return r < 0 ? Long.MAX_VALUE : r;
    }

    private void speedMachines(ServerLevel sl, int mult) {
        boolean stale = false;
        for (Machine m : machineList) {
            BlockEntity be = m.be();
            for (int i = 1; i < m.mult(); i++) {
                if (be.isRemoved() || sl.getBlockEntity(m.pos()) != be || be.getBlockState().getBlock() != m.block()) {
                    stale = true;
                    break;
                }
                try {
                    m.ticker().tick(sl, m.pos(), be.getBlockState(), be);
                } catch (RuntimeException e) {
                    broken.add(m.pos().asLong());
                    stale = true;
                    DraconicAscension.LOG.warn("Chrono Crystal at {}: the block at {} failed an extra tick and is left alone: {}", worldPosition, m.pos(), e.toString());
                    break;
                }
            }
        }
        if (stale) scannedVersion = -1;
    }

    /** Extra random ticks for each kind of growing block at its own speed (#559). */
    private void speedGrowth(ServerLevel sl, int mult) {
        if (growthCount == 0) return;
        int speed = testRandomTickSpeed >= 0 ? testRandomTickSpeed : sl.getGameRules().get(GameRules.RANDOM_TICK_SPEED);
        for (Growth g : growthGroups.values()) {
            if (g.n == 0 || g.mult <= 1) continue;
            g.debt += ChronoLogic.extraRandomTicks(g.n, g.mult, speed);
            int limit = g.n * g.mult; // never more than a tick's worth for every block at once
            while (g.debt >= 1 && limit-- > 0) {
                g.debt -= 1;
                long p = g.list[g.n == 1 ? 0 : sl.getRandom().nextInt(g.n)];
                cursor.set(p);
                BlockState st = sl.getBlockState(cursor);
                if (st.isRandomlyTicking() && growthReason(st) == NOT_NONE) st.randomTick(sl, cursor.immutable(), sl.getRandom());
            }
            if (g.debt > g.n * (double) g.mult) g.debt = 0;
        }
    }

    // ------------------------------------------------------------------ what it reaches

    /**
     * Looks at the cube: the machines and growing blocks it speeds up from now on, each at its row's speed (#559). While
     * someone has the screen open it also builds the list rows ({@link #rowsTag}).
     */
    void scan(ServerLevel sl) {
        scannedVersion = ChronoIndex.version();
        markDue = true;
        machineList.clear();
        growthGroups.clear();
        greyGrowth.clear();
        machinesFound.clear();
        growthCount = 0;
        int mode = modeNow();
        int[] box = box();
        BlockPos c = worldPosition;
        rowList = viewed(sl) ? new ArrayList<>() : null;
        List<ChronoTile> rivals = new ArrayList<>();
        for (ChronoTile t : ChronoIndex.in(sl)) {
            if (t == this || !t.claims()) continue;
            BlockPos o = t.getBlockPos();
            if (ChronoLogic.boxesMeet(box, c.getX(), c.getY(), c.getZ(), t.box(), o.getX(), o.getY(), o.getZ())) rivals.add(t);
        }
        Map<Long, Boolean> guarded = new HashMap<>();
        int minY = Math.max(sl.getMinY(), c.getY() + box[1]), maxY = Math.min(sl.getMaxY(), c.getY() + box[4]);
        for (int cx = (c.getX() + box[0]) >> 4; cx <= (c.getX() + box[3]) >> 4; cx++)
            for (int cz = (c.getZ() + box[2]) >> 4; cz <= (c.getZ() + box[5]) >> 4; cz++) {
                LevelChunk chunk = sl.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                if (guarded.computeIfAbsent(net.minecraft.world.level.ChunkPos.pack(cx, cz), k -> chunkGuarded(sl, chunk))) continue;
                if (ChronoLogic.machines(mode)) scanMachines(sl, chunk, c, box, rivals);
                if (ChronoLogic.growth(mode)) scanGrowth(sl, chunk, c, box, minY, maxY, rivals);
            }
        for (Growth g : growthGroups.values()) growthCount += g.n;
        if (machines.get() != machineList.size()) machines.set(machineList.size());
        if (growing.get() != growthCount) growing.set(growthCount);
        if (rowList != null) rows.set(rowsTag());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void scanMachines(ServerLevel sl, LevelChunk chunk, BlockPos c, int[] box, List<ChronoTile> rivals) {
        for (BlockEntity be : chunk.getBlockEntities().values()) {
            BlockPos p = be.getBlockPos();
            if (be == this || be.isRemoved() || !ChronoLogic.inBox(box, p.getX() - c.getX(), p.getY() - c.getY(), p.getZ() - c.getZ())) continue;
            if (broken.contains(p.asLong())) continue;
            BlockState st = be.getBlockState();
            if (!sl.shouldTickBlocksAt(p)) continue;
            int why = notReason(st);
            if (why != NOT_NONE) {
                // #590: a machine it will not speed up shows greyed, with the reason (never counted or paid for)
                if (rowList != null && st.getTicker(sl, (BlockEntityType) be.getType()) != null) rowList.add(metered(greyRow(ROW_MACHINE, p.asLong(), st.getBlock(), 1, why), be));
                continue;
            }
            BlockEntityTicker ticker = st.getTicker(sl, (BlockEntityType) be.getType());
            if (ticker == null) continue;
            if (machinesFound.size() < STORED_MAX) machinesFound.put(p.asLong(), st.getBlock());
            int sp = speedForInBox(p.asLong(), st.getBlock(), true);
            boolean taken = sp > 1 && (taken(rivals, p, st.getBlock(), true, sp) || ChronoBurst.beatsCrystal(sl, p, sp));
            if (sp > 1 && !taken) machineList.add(new Machine(be, p, st.getBlock(), (BlockEntityTicker<BlockEntity>) ticker, sp));
            if (rowList != null) rowList.add(metered(row(ROW_MACHINE, p.asLong(), st.getBlock(), 1, sp > 1 && !taken ? 1 : 0, taken), be));
        }
    }

    private void scanGrowth(ServerLevel sl, LevelChunk chunk, BlockPos c, int[] box, int minY, int maxY, List<ChronoTile> rivals) {
        LevelChunkSection[] sections = chunk.getSections();
        int x0 = Math.max(c.getX() + box[0], chunk.getPos().getMinBlockX()), x1 = Math.min(c.getX() + box[3], chunk.getPos().getMaxBlockX());
        int z0 = Math.max(c.getZ() + box[2], chunk.getPos().getMinBlockZ()), z1 = Math.min(c.getZ() + box[5], chunk.getPos().getMaxBlockZ());
        for (int si = Math.max(0, sl.getSectionIndex(minY)); si <= sl.getSectionIndex(maxY) && si < sections.length; si++) {
            LevelChunkSection sec = sections[si];
            if (sec == null || !sec.isRandomlyTicking()) continue;
            int base = SectionPos.sectionToBlockCoord(sl.getSectionYFromSectionIndex(si));
            for (int y = Math.max(minY, base); y <= Math.min(maxY, base + 15); y++)
                for (int x = x0; x <= x1; x++)
                    for (int z = z0; z <= z1; z++) {
                        BlockState st = sec.getBlockState(x & 15, y & 15, z & 15);
                        if (!st.isRandomlyTicking()) continue;
                        Block b = st.getBlock();
                        Growth g = growthGroups.get(b);
                        if (g == null) {
                            // #590: only the growing plants of the allowlist; the rest is counted for a greyed row
                            int[] grey = greyGrowth.get(b);
                            if (grey != null) {
                                grey[0]++;
                                continue;
                            }
                            int why = growthReason(st);
                            if (why != NOT_NONE) {
                                greyGrowth.put(b, new int[]{1, why});
                                continue;
                            }
                            g = new Growth(b, speedForInBox(0, b, false));
                            growthGroups.put(b, g);
                        }
                        g.found++;
                        if (g.mult <= 1) continue;
                        cursor.set(x, y, z);
                        if (taken(rivals, cursor, b, false, g.mult)) continue;
                        g.add(cursor.asLong());
                    }
        }
    }

    /** A rival crystal gives this block a speed that beats {@code mine} (higher, or the same and placed first by position). */
    private boolean taken(List<ChronoTile> rivals, BlockPos p, Block block, boolean machine, int mine) {
        for (ChronoTile t : rivals) {
            int sp = t.speedFor(p, block, machine);
            if (sp > 1 && ChronoLogic.beats(sp, t.getBlockPos().asLong(), mine, worldPosition.asLong())) return true;
        }
        return false;
    }

    /** #559: someone has this crystal's screen open (only then are the list rows built). */
    boolean viewed(ServerLevel sl) {
        if (testViewed) return true;
        for (ServerPlayer p : sl.players()) if (p.containerMenu instanceof ChronoMenu m && m.tile == this) return true;
        return false;
    }

    /** One list row: kind, key (a machine's position; growth: 0), block id, the row's tick and setting, how many and how many run. */
    private CompoundTag row(int kind, long key, Block block, int found, int running, boolean taken) {
        CompoundTag t = new CompoundTag();
        t.putByte("k", (byte) kind);
        if (kind == ROW_MACHINE) t.putLong("p", key);
        t.putString("b", BuiltInRegistries.BLOCK.getKey(block).toString());
        Integer set = kind == ROW_MACHINE ? machineSpeed.get(key) : growthSpeed.get(block);
        t.putInt("s", set == null ? SPEED_TOP : set);
        t.putBoolean("t", kind == ROW_MACHINE ? tickedMachines.contains(key) : tickedGrowth.contains(block));
        t.putInt("n", found);
        t.putInt("r", running);
        t.putBoolean("w", taken);
        return t;
    }

    /** #587: the machine's own measured draw ({@code d}, OP a tick over the last second) where it can be read safely. */
    private static CompoundTag metered(CompoundTag row, BlockEntity be) {
        long d = ChronoSpeed.measuredDraw(be);
        if (d >= 0) row.putLong("d", d);
        return row;
    }

    /** #590: a greyed row: a block in the cube it will not speed up, and why ({@code x}, {@link ChronoLogic#NOT_KEYS}). */
    private CompoundTag greyRow(int kind, long key, Block block, int found, int why) {
        CompoundTag t = row(kind, key, block, found, 0, false);
        t.putByte("x", (byte) why);
        return t;
    }

    /**
     * #559: the screen's list: machines nearest first, then one row per kind of growing block, at most {@link #ROWS_MAX}
     * ("more" = how many did not fit). Each row: kind {@code k}, position {@code p} (machines), block id {@code b}, its
     * speed setting {@code s}, its tick {@code t}, how many {@code n}, how many it speeds up {@code r}, and {@code w} when
     * a faster crystal has them. #590: greyed rows ({@code x}: why it is left alone) come after the others of their kind.
     */
    private CompoundTag rowsTag() {
        List<CompoundTag> all = new ArrayList<>(rowList);
        BlockPos c = worldPosition;
        all.sort(java.util.Comparator.<CompoundTag>comparingInt(t -> t.contains("x") ? 1 : 0)
                .thenComparingDouble(t -> BlockPos.of(t.getLongOr("p", 0L)).distSqr(c)));
        for (Growth g : growthGroups.values()) all.add(row(ROW_GROWTH, 0, g.block, g.found, g.n, g.mult > 1 && g.n < g.found));
        for (Map.Entry<Block, int[]> e : greyGrowth.entrySet()) all.add(greyRow(ROW_GROWTH, 0, e.getKey(), e.getValue()[0], e.getValue()[1]));
        CompoundTag out = new CompoundTag();
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        for (int i = 0; i < Math.min(ROWS_MAX, all.size()); i++) list.add(all.get(i));
        out.put("l", list);
        out.putInt("more", Math.max(0, all.size() - ROWS_MAX));
        out.putInt("tk", tickedMachines.size() + tickedGrowth.size());
        return out;
    }

    /** Never sped up: the block tag, the config list (ids, tags, mods), and every Chrono Crystal. */
    public boolean blocked(BlockState st) {
        return blocked(st, tuning());
    }

    /** #590: why this crystal never speeds {@code st} up ({@link ChronoLogic#NOT_NONE}: it may). */
    public int notReason(BlockState st) {
        return notReason(st, tuning());
    }

    /** #590: why Growth leaves the random-ticking {@code st} alone: never sped up, or not in {@link #GROWTH_TAG}. */
    public int growthReason(BlockState st) {
        int why = notReason(st);
        return why != NOT_NONE ? why : st.is(GROWTH_TAG) ? NOT_NONE : NOT_GROWTH;
    }

    /** Never sped up under {@code t}: the block tag, its list (ids, tags, mods), and every Chrono Crystal (#513: the burst too). */
    public static boolean blocked(BlockState st, Tuning t) {
        return notReason(st, t) != NOT_NONE;
    }

    /**
     * #590: why {@code st} is never sped up under {@code t}: a Chrono Crystal, the server's list, the no-gain tag (storage,
     * energy), the blocked tag (unsafe or an exploit); {@link ChronoLogic#NOT_NONE} when it may be.
     */
    public static int notReason(BlockState st, Tuning t) {
        if (st.getBlock() instanceof ChronoCrystalBlock) return NOT_CRYSTAL;
        if (listed(st, t)) return NOT_SERVER;
        // #587: the server switch for Draconic Ascension blocks
        if (!t.daBlocks() && ChronoLogic.daStopped(false, BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString())) return NOT_SERVER;
        if (st.is(NO_GAIN_TAG)) return NOT_NO_GAIN;
        if (st.is(BLOCKED_TAG)) return NOT_UNSAFE;
        return NOT_NONE;
    }

    /** On the server's config list ({@code blocked}: ids, {@code #tags}, {@code @mod}). */
    private static boolean listed(BlockState st, Tuning t) {
        List<String> list = t.blocked();
        if (list.isEmpty()) return false;
        if (ChronoLogic.listedById(list, BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString())) return true;
        for (String s : list) {
            if (s == null || !s.trim().startsWith("#")) continue;
            Identifier id = Identifier.tryParse(s.trim().substring(1));
            if (id != null && st.is(TagKey.create(Registries.BLOCK, id))) return true;
        }
        return false;
    }

    /**
     * Someone else's ground: an active Ward Crystal over this chunk whose owner is not the crystal's owner, their team
     * or an ally, or another team's FTB Chunks claim. An unowned crystal counts as a stranger everywhere a ward stands.
     */
    private boolean chunkGuarded(ServerLevel sl, LevelChunk chunk) {
        return guarded(sl, chunk.getPos().x(), chunk.getPos().z(), worldPosition.getY(), owner.get(), placedSince());
    }

    /**
     * When the crystal was placed here (game time; -1: not known yet, set on the next look): a stranger's Ward Crystal
     * that warded a chunk after that does not keep it out of that chunk ({@link #guarded(ServerLevel, int, int, int, UUID, long)}).
     * Saved on the block, not in the item: a crystal placed again counts from then. One from an older save counts from
     * its first look after loading.
     */
    private long placedSince = -1;

    /** Placed by a player or a machine: counts as placed now. */
    void placedNow() {
        if (level != null) {
            placedSince = level.getGameTime();
            setChanged();
        }
    }

    private long placedSince() {
        if (placedSince < 0 && level != null) {
            placedSince = level.getGameTime();
            setChanged();
        }
        return placedSince < 0 ? Long.MAX_VALUE : placedSince;
    }

    /**
     * Chunk {@code cx, cz} is someone else's ground for {@code o} (null: a stranger everywhere a ward stands): an active
     * Ward Crystal whose owner is not {@code o}, their team or an ally, or another team's FTB Chunks claim. #513: the
     * Chrono burst asks it for the wearer.
     */
    public static boolean guarded(ServerLevel sl, int cx, int cz, int y, @Nullable UUID o) {
        return guarded(sl, cx, cz, y, o, Long.MAX_VALUE);
    }

    /**
     * {@link #guarded(ServerLevel, int, int, int, UUID)} for a placed crystal set up at game time {@code from}: a
     * stranger's Ward Crystal counts only where it warded the chunk first ({@link WardCrystalTile#guardsSince}); a claim
     * always counts. {@link Long#MAX_VALUE}: every ward counts (the burst a player carries).
     */
    public static boolean guarded(ServerLevel sl, int cx, int cz, int y, @Nullable UUID o, long from) {
        if (o != null && PedestalTravel.blocked(sl, new BlockPos(cx << 4, y, cz << 4), o, true, false)) return true;
        for (WardCrystalTile w : WardIndex.at(sl, cx, cz)) {
            if (!w.active() || !w.guardsSince(cx, cz, from)) continue;
            if (o == null || !TeamAccess.who(sl.getServer(), w.owner(), o).friend()) return true;
        }
        return false;
    }

    @Override
    public void setRemoved() {
        unmarkAll(); // #587
        super.setRemoved();
        if (level != null && !level.isClientSide()) ChronoIndex.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level != null && !level.isClientSide()) ChronoIndex.remove(this);
        indexed = false;
    }

    // ------------------------------------------------------------------ owner

    @Override public UUID accessOwner() { return owner.get(); }
    @Override public String accessOwnerName() { return ownerName.get(); }
    @Override public boolean allowsEdit(ServerPlayer p) { return TeamAccess.mayEdit(owner.get(), p); }

    public boolean mayEdit(ServerPlayer p) {
        return TeamAccess.mayEdit(owner.get(), p);
    }

    public void setOwner(@Nullable Player player) {
        owner.set(player == null ? null : player.getUUID());
        ownerName.set(player == null ? "" : player.getName().getString());
    }

    public void setStatus(Component c) {
        status.set(c);
        statusSeq.set(statusSeq.get() + 1);
    }

    @Override
    public void setRSMode(RSMode mode) {
        super.setRSMode(mode);
        ChronoIndex.changed();
    }

    // ------------------------------------------------------------------ packets, menu

    @Override
    public void receivePacketFromClient(MCDataInput data, ServerPlayer client, int id) {
        if (id >= PKT_AXIS && id <= PKT_SHOW) {
            receiveListPacket(data, client, id);
            return;
        }
        if (id != PKT_ON && id != PKT_RADIUS && id != PKT_MODE) {
            super.receivePacketFromClient(data, client, id);
            return;
        }
        int v = data.readInt();
        if (!(client.containerMenu instanceof ChronoMenu menu) || menu.tile != this) return; // #559: only from its open screen
        if (!mayEdit(client)) {
            setStatus(TeamAccess.blocked(ownerName.get()));
            return;
        }
        if (owner.isNull()) setOwner(client);
        String k = "screen.draconicascension.chrono_crystal.";
        switch (id) {
            case PKT_ON -> {
                on.set(v != 0);
                setStatus(Component.translatable(k + "switch").append(": ").append(Component.translatable(k + (v != 0 ? "on" : "off"))
                        .withStyle(v != 0 ? ChatFormatting.GREEN : ChatFormatting.RED)));
            }
            case PKT_RADIUS -> {
                int r = Math.clamp(v, 1, radiusMax());
                radius.set((byte) r);
                radX.set((byte) -1); // #559: a whole radius sets every axis
                radY.set((byte) -1);
                radZ.set((byte) -1);
                setStatus(Component.translatable(k + "radius.set", r, 2 * r + 1));
            }
            default -> {
                int m = ChronoLogic.mode(v);
                mode.set((byte) m);
                setStatus(Component.translatable(k + "mode.set", Component.translatable(k + "mode." + MODE_KEYS[m])));
            }
        }
        ChronoIndex.changed();
        setChanged();
    }

    /**
     * #559: the cube, the list mode, a row's tick or speed, Show range. Read first, then checked: only from a player who
     * has this crystal's screen open and may edit it (owner, team, op). A row must be one the last look found (machines)
     * or a growing block, and a speed is never above the crystal's multiplier (so never above the server cap).
     */
    private void receiveListPacket(MCDataInput data, ServerPlayer client, int id) {
        int which = 0, axis = 0, delta = 0, value = 0, kind = 0;
        long pos = 0;
        String blockId = "";
        boolean on = false, same = false;
        switch (id) {
            case PKT_AXIS -> {
                which = data.readByte();
                axis = data.readByte();
                delta = data.readInt();
            }
            case PKT_TICK, PKT_SPEED -> {
                kind = data.readByte();
                if (kind == ROW_MACHINE) pos = data.readLong();
                else blockId = data.readString();
                if (id == PKT_TICK) {
                    on = data.readBoolean();
                    same = data.readBoolean();
                } else value = data.readInt();
            }
            default -> value = data.readInt();
        }
        if (!(client.containerMenu instanceof ChronoMenu menu) || menu.tile != this) return;
        if (!mayEdit(client)) {
            setStatus(TeamAccess.blocked(ownerName.get()));
            return;
        }
        if (owner.isNull()) setOwner(client);
        String k = "screen.draconicascension.chrono_crystal.";
        Block block = null;
        if ((id == PKT_TICK || id == PKT_SPEED)) {
            if (kind == ROW_MACHINE) {
                block = machinesFound.get(pos);
                if (block == null) return; // not a machine in its cube
            } else {
                Identifier rid = blockId.length() > 200 ? null : Identifier.tryParse(blockId);
                block = rid == null ? null : BuiltInRegistries.BLOCK.getOptional(rid).orElse(null);
                if (block == null || !block.defaultBlockState().isRandomlyTicking() && !growthSpeed.containsKey(block) && !tickedGrowth.contains(block)) return;
            }
        }
        switch (id) {
            case PKT_AXIS -> {
                if (axis < 0 || axis > 2) return;
                int[] r = radiusAxes(), o = offsetAxes();
                if (which == 0) r[axis] = Math.clamp((long) r[axis] + delta, 0, radiusMax());
                else o[axis] = Math.clamp((long) o[axis] + delta, -offsetMax(), offsetMax());
                radX.set((byte) r[0]);
                radY.set((byte) r[1]);
                radZ.set((byte) r[2]);
                offX.set((byte) o[0]);
                offY.set((byte) o[1]);
                offZ.set((byte) o[2]);
                prune();
                int[] b = box();
                setStatus(Component.translatable(k + "area.set", b[3] - b[0] + 1, b[4] - b[1] + 1, b[5] - b[2] + 1));
            }
            case PKT_LIST -> {
                int m = ChronoLogic.listMode(value);
                listMode.set((byte) m);
                setStatus(Component.translatable(k + "list.set", Component.translatable(k + "list." + m)));
            }
            case PKT_TICK -> {
                int n = 0;
                if (kind == ROW_MACHINE) {
                    for (Map.Entry<Long, Block> e : machinesFound.entrySet()) {
                        if (e.getKey() != pos && !(same && e.getValue() == block)) continue;
                        if (!on) tickedMachines.remove(e.getKey());
                        else if (tickedMachines.size() < STORED_MAX) tickedMachines.add(e.getKey());
                        n++;
                    }
                } else {
                    if (!on) tickedGrowth.remove(block);
                    else if (tickedGrowth.size() < GROWTH_STORED_MAX) tickedGrowth.add(block);
                    n = 1;
                }
                setStatus(Component.translatable(k + (on ? "tick.on" : "tick.off"), n > 1 ? n + " × " : "", block.getName()));
            }
            case PKT_SPEED -> {
                int set = ChronoLogic.setting(ChronoLogic.speed(value, multiplier()), multiplier());
                if (kind == ROW_MACHINE) {
                    if (set == SPEED_TOP) machineSpeed.remove(pos);
                    else if (machineSpeed.size() < STORED_MAX || machineSpeed.containsKey(pos)) machineSpeed.put(pos, set);
                } else {
                    if (set == SPEED_TOP) growthSpeed.remove(block);
                    else if (growthSpeed.size() < GROWTH_STORED_MAX || growthSpeed.containsKey(block)) growthSpeed.put(block, set);
                }
                int sp = ChronoLogic.speed(set, multiplier());
                setStatus(Component.translatable(k + "speed.set", block.getName(),
                        sp <= 1 ? Component.translatable(k + "off") : Component.translatable(k + "stat.speed.value", sp)));
            }
            default -> {
                showRange.set(value != 0);
                setStatus(Component.translatable(k + "show_range").append(": ").append(Component.translatable(k + (value != 0 ? "on" : "off"))
                        .withStyle(value != 0 ? ChatFormatting.GREEN : ChatFormatting.RED)));
            }
        }
        ChronoIndex.changed();
        setChanged();
    }

    /** #559: forgets the machine ticks and speeds outside the cube (so they never pile up). */
    private void prune() {
        int[] b = box();
        BlockPos c = worldPosition;
        java.util.function.Predicate<Long> out = key -> {
            BlockPos p = BlockPos.of(key);
            return !ChronoLogic.inBox(b, p.getX() - c.getX(), p.getY() - c.getY(), p.getZ() - c.getZ());
        };
        tickedMachines.removeIf(out);
        machineSpeed.keySet().removeIf(out);
    }

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer) {
            player.openMenu(this, worldPosition);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        scannedVersion = -1; // #559: look again next tick, so the list rows come at once
        listVersion = -1;
        return new ChronoMenu(id, inv, this);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    public int comparator() {
        return ChronoLogic.comparator(state.get());
    }

    // ------------------------------------------------------------------ save + item

    private CompoundTag settings() {
        CompoundTag t = new CompoundTag();
        t.putLong("e", opStorage.getOPStored());
        t.putBoolean("on", on.get());
        t.putInt("r", radius.get());
        t.putInt("m", mode.get());
        t.putInt("rs", getRSMode().index);
        // #559: the cube, the list mode and Show range (the rows' own choices stay with the place)
        t.putIntArray("rad", new int[]{radX.get(), radY.get(), radZ.get()});
        t.putIntArray("off", new int[]{offX.get(), offY.get(), offZ.get()});
        t.putInt("lm", listMode.get());
        t.putBoolean("show", showRange.get());
        return t;
    }

    private void readSettings(CompoundTag t) {
        long e = Math.max(0, t.getLongOr("e", 0L));
        opStorage.setCapacity(Math.max(ChronoLogic.buffer(tuning(), tier), e));
        opStorage.modifyEnergyStored(e - opStorage.getOPStored());
        on.set(t.getBooleanOr("on", true));
        radius.set((byte) Math.clamp(t.getIntOr("r", 0), 0, 127));
        mode.set((byte) ChronoLogic.mode(t.getIntOr("m", MODE_BOTH)));
        setRSMode(RSMode.values()[RedstoneControl.STANDARD.load(t.getIntOr("rs", 0))]);
        int[] r = t.getIntArray("rad").orElse(null), o = t.getIntArray("off").orElse(null);
        if (r != null && r.length == 3) {
            radX.set((byte) Math.clamp(r[0], -1, 127));
            radY.set((byte) Math.clamp(r[1], -1, 127));
            radZ.set((byte) Math.clamp(r[2], -1, 127));
        }
        if (o != null && o.length == 3) {
            offX.set((byte) Math.clamp(o[0], -127, 127));
            offY.set((byte) Math.clamp(o[1], -127, 127));
            offZ.set((byte) Math.clamp(o[2], -127, 127));
        }
        listMode.set((byte) ChronoLogic.listMode(t.getIntOr("lm", LIST_ALL)));
        showRange.set(t.getBooleanOr("show", false));
    }

    private boolean isDefault() {
        return opStorage.getOPStored() <= 0 && on.get() && radius.get() == 0 && mode.get() == MODE_BOTH && getRSMode() == RSMode.ALWAYS_ACTIVE
                && radX.get() < 0 && radY.get() < 0 && radZ.get() < 0 && offX.get() == 0 && offY.get() == 0 && offZ.get() == 0
                && listMode.get() == LIST_ALL && !showRange.get();
    }

    @Override
    public boolean saveToItem() {
        return false; // the loot table copies our own component instead
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!isDefault()) components.set(Chronos.SETTINGS.get(), CustomData.of(settings()));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(Chronos.SETTINGS.get());
        if (d != null) readSettings(d.copyTag());
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.putLong("chrono_e", opStorage.getOPStored());
        if (placedSince >= 0) tag.putLong("chrono_since", placedSince);
        // #559: the rows' ticks and speeds (machines by position, growth by block id)
        if (!tickedMachines.isEmpty()) tag.putLongArray("chrono_tk", tickedMachines.stream().mapToLong(Long::longValue).toArray());
        if (!machineSpeed.isEmpty()) {
            long[] keys = new long[machineSpeed.size()];
            int[] vals = new int[keys.length];
            int i = 0;
            for (Map.Entry<Long, Integer> e : machineSpeed.entrySet()) {
                keys[i] = e.getKey();
                vals[i++] = e.getValue();
            }
            tag.putLongArray("chrono_sp_p", keys);
            tag.putIntArray("chrono_sp_v", vals);
        }
        if (!tickedGrowth.isEmpty() || !growthSpeed.isEmpty()) {
            CompoundTag g = new CompoundTag();
            Set<Block> all = new java.util.LinkedHashSet<>(tickedGrowth);
            all.addAll(growthSpeed.keySet());
            for (Block b : all) {
                CompoundTag e = new CompoundTag();
                e.putBoolean("t", tickedGrowth.contains(b));
                e.putInt("s", growthSpeed.getOrDefault(b, SPEED_TOP));
                g.put(BuiltInRegistries.BLOCK.getKey(b).toString(), e);
            }
            tag.put("chrono_growth", g);
        }
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        long e = Math.max(0, tag.getLongOr("chrono_e", 0L));
        placedSince = tag.getLongOr("chrono_since", -1L);
        opStorage.setCapacity(Math.max(ChronoLogic.buffer(tuning(), tier), e));
        opStorage.modifyEnergyStored(e - opStorage.getOPStored());
        tickedMachines.clear();
        machineSpeed.clear();
        tickedGrowth.clear();
        growthSpeed.clear();
        for (long k : tag.getLongArray("chrono_tk").orElse(new long[0])) if (tickedMachines.size() < STORED_MAX) tickedMachines.add(k);
        long[] keys = tag.getLongArray("chrono_sp_p").orElse(new long[0]);
        int[] vals = tag.getIntArray("chrono_sp_v").orElse(new int[0]);
        for (int i = 0; i < Math.min(Math.min(keys.length, vals.length), STORED_MAX); i++) if (vals[i] != SPEED_TOP) machineSpeed.put(keys[i], Math.max(SPEED_OFF, vals[i]));
        CompoundTag g = tag.getCompoundOrEmpty("chrono_growth");
        for (String id : g.keySet()) {
            Identifier rid = Identifier.tryParse(id);
            Block b = rid == null ? null : BuiltInRegistries.BLOCK.getOptional(rid).orElse(null);
            if (b == null || tickedGrowth.size() >= GROWTH_STORED_MAX) continue;
            CompoundTag en = g.getCompoundOrEmpty(id);
            if (en.getBooleanOr("t", false)) tickedGrowth.add(b);
            int v = en.getIntOr("s", SPEED_TOP);
            if (v != SPEED_TOP) growthSpeed.put(b, Math.max(SPEED_OFF, v));
        }
    }

    // ------------------------------------------------------------------ tests

    /** #559 GameTests: a machine row's speed setting and tick, as the screen sets them (no packet). */
    public void machineRowForTest(BlockPos p, int setting, Boolean ticked) {
        if (setting == SPEED_TOP) machineSpeed.remove(p.asLong());
        else machineSpeed.put(p.asLong(), setting);
        if (ticked != null) {
            if (ticked) tickedMachines.add(p.asLong());
            else tickedMachines.remove(p.asLong());
        }
        ChronoIndex.changed();
    }

    /** #559 GameTests: the speed each machine it speeds up runs at now (position to speed). */
    public Map<Long, Integer> machineSpeedsForTest() {
        Map<Long, Integer> m = new HashMap<>();
        for (Machine x : machineList) m.put(x.pos().asLong(), x.mult());
        return m;
    }

    /** #559 GameTests: what the crystal pays a tick for what it speeds up now. */
    public long costForTest() {
        return costOf(tuning().baseCost());
    }

    /** GameTests: look at the cube again now. */
    /** GameTests: the crystal counts as placed at game time {@code t}. */
    public void placedSinceForTest(long t) {
        placedSince = t;
    }

    public void scanForTest() {
        if (level instanceof ServerLevel sl) scan(sl);
    }

    /** GameTests: the owner without a player entity. */
    public void ownerForTest(@Nullable UUID id, String name) {
        owner.set(id);
        ownerName.set(name);
    }

    /** GameTests: how many machines and growing blocks it speeds up now. */
    public int machinesForTest() {
        return machineList.size();
    }

    public int growthForTest() {
        return growthCount;
    }
}
