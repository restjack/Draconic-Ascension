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
 * by someone else's Ward Crystal or FTB claim, unloaded and non-ticking chunks, and blocks a stronger crystal already
 * speeds up (no stacking, {@link ChronoLogic#beats}; only a crystal that runs, so has the power, claims: {@link #claims}). Saved: OP, the On switch, radius, mode, redstone mode and owner.
 */
public class ChronoTile extends TileBCore implements IRSSwitchable, MenuProvider, IInteractTile, dev.restjack.draconicascension.team.Owned {
    /** Client to server: the On switch (int 0 / 1), the radius (int), the mode (int). */
    public static final int PKT_ON = 70, PKT_RADIUS = 71, PKT_MODE = 72;
    /** Ticks between two looks at the cube when nothing changed. */
    static final int RESCAN = 20;
    /** The block tag of blocks never sped up. */
    public static final TagKey<Block> BLOCKED_TAG = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "chrono_blocked"));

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

    /** GameTests only (#484: never the shared config): this crystal's own numbers, feature switch and random tick speed. */
    public @Nullable Tuning testTuning;
    public @Nullable Boolean testSwitch;
    public int testRandomTickSpeed = -1;
    /** Client only: the dial hand's angle in whole turns and the frame time it was last moved (the renderer keeps them). */
    public float clientHandTurns, clientHandTime = -1;

    /** A machine it speeds up: its block entity, the state its ticker was taken for, and that ticker. */
    private record Machine(BlockEntity be, BlockPos pos, Block block, BlockEntityTicker<BlockEntity> ticker) {}

    private final List<Machine> machineList = new ArrayList<>();
    private long[] growthList = new long[0];
    private int growthCount;
    /** Positions whose ticker threw: left alone until the crystal is placed again. */
    private final Set<Long> broken = new HashSet<>();
    private boolean indexed, signalRead;
    /** It ran this tick (it paid for its blocks), so it claims them against weaker crystals (#512 follow-up). */
    private boolean claiming;
    private long scannedVersion = -1;
    private int ticks;
    private double randomDebt;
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
        ChronoIndex.changed();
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
            return;
        }
        if (scannedVersion != ChronoIndex.version() || ticks % RESCAN == 0) scan(sl);
        int n = machineList.size() + growthCount;
        long cost = creative ? 0 : ChronoLogic.cost(tuning().baseCost(), mult, n);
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
    }

    private void setState(int s) {
        if (state.get() == s) return;
        state.set((byte) s);
        if (level != null) level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
    }

    private void clearTargets() {
        if (!machineList.isEmpty() || growthCount > 0) {
            machineList.clear();
            growthCount = 0;
        }
        if (machines.get() != 0) machines.set(0);
        if (growing.get() != 0) growing.set(0);
        if (costNow.get() != 0) costNow.set(0L);
        scannedVersion = -1;
    }

    // ------------------------------------------------------------------ speeding up

    private void speedMachines(ServerLevel sl, int mult) {
        boolean stale = false;
        for (Machine m : machineList) {
            BlockEntity be = m.be();
            for (int i = 1; i < mult; i++) {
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

    private void speedGrowth(ServerLevel sl, int mult) {
        if (growthCount == 0) return;
        int speed = testRandomTickSpeed >= 0 ? testRandomTickSpeed : sl.getGameRules().get(GameRules.RANDOM_TICK_SPEED);
        randomDebt += ChronoLogic.extraRandomTicks(growthCount, mult, speed);
        int limit = growthCount * mult; // never more than a tick's worth for every block at once
        while (randomDebt >= 1 && limit-- > 0) {
            randomDebt -= 1;
            long p = growthList[growthCount == 1 ? 0 : sl.getRandom().nextInt(growthCount)];
            cursor.set(p);
            BlockState st = sl.getBlockState(cursor);
            if (st.isRandomlyTicking() && !blocked(st)) st.randomTick(sl, cursor.immutable(), sl.getRandom());
        }
        if (randomDebt > growthCount * (double) mult) randomDebt = 0;
    }

    // ------------------------------------------------------------------ what it reaches

    /** Looks at the cube: the machines and growing blocks it speeds up from now on. */
    void scan(ServerLevel sl) {
        scannedVersion = ChronoIndex.version();
        machineList.clear();
        growthCount = 0;
        int r = radiusNow(), mode = modeNow(), mult = multiplier();
        BlockPos c = worldPosition;
        List<ChronoTile> rivals = new ArrayList<>();
        for (ChronoTile t : ChronoIndex.in(sl)) {
            if (t == this || !t.claims()) continue;
            int tr = t.radiusNow();
            BlockPos o = t.getBlockPos();
            if (Math.abs(o.getX() - c.getX()) > r + tr || Math.abs(o.getY() - c.getY()) > r + tr || Math.abs(o.getZ() - c.getZ()) > r + tr) continue;
            if (ChronoLogic.beats(t.multiplier(), o.asLong(), mult, c.asLong())) rivals.add(t);
        }
        Map<Long, Boolean> guarded = new HashMap<>();
        int minY = Math.max(sl.getMinY(), c.getY() - r), maxY = Math.min(sl.getMaxY(), c.getY() + r);
        for (int cx = (c.getX() - r) >> 4; cx <= (c.getX() + r) >> 4; cx++)
            for (int cz = (c.getZ() - r) >> 4; cz <= (c.getZ() + r) >> 4; cz++) {
                LevelChunk chunk = sl.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                if (guarded.computeIfAbsent(net.minecraft.world.level.ChunkPos.pack(cx, cz), k -> chunkGuarded(sl, chunk))) continue;
                if (ChronoLogic.machines(mode)) scanMachines(sl, chunk, c, r, rivals);
                if (ChronoLogic.growth(mode)) scanGrowth(sl, chunk, c, r, minY, maxY, rivals);
            }
        if (machines.get() != machineList.size()) machines.set(machineList.size());
        if (growing.get() != growthCount) growing.set(growthCount);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void scanMachines(ServerLevel sl, LevelChunk chunk, BlockPos c, int r, List<ChronoTile> rivals) {
        for (BlockEntity be : chunk.getBlockEntities().values()) {
            BlockPos p = be.getBlockPos();
            if (be == this || be.isRemoved() || !ChronoLogic.inRange(r, p.getX() - c.getX(), p.getY() - c.getY(), p.getZ() - c.getZ())) continue;
            if (be instanceof ChronoTile || broken.contains(p.asLong())) continue;
            BlockState st = be.getBlockState();
            if (blocked(st) || !sl.shouldTickBlocksAt(p)) continue;
            BlockEntityTicker ticker = st.getTicker(sl, (BlockEntityType) be.getType());
            if (ticker == null || taken(rivals, p, true) || ChronoBurst.beatsCrystal(sl, p, multiplier())) continue;
            machineList.add(new Machine(be, p, st.getBlock(), (BlockEntityTicker<BlockEntity>) ticker));
        }
    }

    private void scanGrowth(ServerLevel sl, LevelChunk chunk, BlockPos c, int r, int minY, int maxY, List<ChronoTile> rivals) {
        LevelChunkSection[] sections = chunk.getSections();
        int x0 = Math.max(c.getX() - r, chunk.getPos().getMinBlockX()), x1 = Math.min(c.getX() + r, chunk.getPos().getMaxBlockX());
        int z0 = Math.max(c.getZ() - r, chunk.getPos().getMinBlockZ()), z1 = Math.min(c.getZ() + r, chunk.getPos().getMaxBlockZ());
        for (int si = Math.max(0, sl.getSectionIndex(minY)); si <= sl.getSectionIndex(maxY) && si < sections.length; si++) {
            LevelChunkSection sec = sections[si];
            if (sec == null || !sec.isRandomlyTicking()) continue;
            int base = SectionPos.sectionToBlockCoord(sl.getSectionYFromSectionIndex(si));
            for (int y = Math.max(minY, base); y <= Math.min(maxY, base + 15); y++)
                for (int x = x0; x <= x1; x++)
                    for (int z = z0; z <= z1; z++) {
                        BlockState st = sec.getBlockState(x & 15, y & 15, z & 15);
                        if (!st.isRandomlyTicking() || st.getBlock() instanceof ChronoCrystalBlock || blocked(st)) continue;
                        cursor.set(x, y, z);
                        if (taken(rivals, cursor, false)) continue;
                        if (growthCount == growthList.length) growthList = java.util.Arrays.copyOf(growthList, Math.max(16, growthCount * 2));
                        growthList[growthCount++] = cursor.asLong();
                    }
        }
    }

    /** A stronger powered crystal (or an equal one placed first by position) already speeds this block up. */
    private static boolean taken(List<ChronoTile> rivals, BlockPos p, boolean machine) {
        for (ChronoTile t : rivals) {
            int m = t.modeNow();
            if (machine ? !ChronoLogic.machines(m) : !ChronoLogic.growth(m)) continue;
            BlockPos o = t.getBlockPos();
            if (ChronoLogic.inRange(t.radiusNow(), p.getX() - o.getX(), p.getY() - o.getY(), p.getZ() - o.getZ())) return true;
        }
        return false;
    }

    /** Never sped up: the block tag, the config list (ids, tags, mods), and every Chrono Crystal. */
    public boolean blocked(BlockState st) {
        return blocked(st, tuning());
    }

    /** Never sped up under {@code t}: the block tag, its list (ids, tags, mods), and every Chrono Crystal (#513: the burst too). */
    public static boolean blocked(BlockState st, Tuning t) {
        if (st.getBlock() instanceof ChronoCrystalBlock || st.is(BLOCKED_TAG)) return true;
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
        return guarded(sl, chunk.getPos().x(), chunk.getPos().z(), worldPosition.getY(), owner.get());
    }

    /**
     * Chunk {@code cx, cz} is someone else's ground for {@code o} (null: a stranger everywhere a ward stands): an active
     * Ward Crystal whose owner is not {@code o}, their team or an ally, or another team's FTB Chunks claim. #513: the
     * Chrono burst asks it for the wearer.
     */
    public static boolean guarded(ServerLevel sl, int cx, int cz, int y, @Nullable UUID o) {
        if (o != null && PedestalTravel.blocked(sl, new BlockPos(cx << 4, y, cz << 4), o, true, false)) return true;
        for (WardCrystalTile w : WardIndex.at(sl, cx, cz)) {
            if (!w.active()) continue;
            if (o == null || !TeamAccess.who(sl.getServer(), w.owner(), o).friend()) return true;
        }
        return false;
    }

    @Override
    public void setRemoved() {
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
        if (id != PKT_ON && id != PKT_RADIUS && id != PKT_MODE) {
            super.receivePacketFromClient(data, client, id);
            return;
        }
        int v = data.readInt();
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
    }

    private boolean isDefault() {
        return opStorage.getOPStored() <= 0 && on.get() && radius.get() == 0 && mode.get() == MODE_BOTH && getRSMode() == RSMode.ALWAYS_ACTIVE;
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
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        long e = Math.max(0, tag.getLongOr("chrono_e", 0L));
        opStorage.setCapacity(Math.max(ChronoLogic.buffer(tuning(), tier), e));
        opStorage.modifyEnergyStored(e - opStorage.getOPStored());
    }

    // ------------------------------------------------------------------ tests

    /** GameTests: look at the cube again now. */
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
