package dev.restjack.draconicascension.perf;

import codechicken.lib.data.MCDataByteBuf;
import codechicken.lib.data.MCDataOutput;
import com.brandon3055.brandonscore.blocks.SerializationFlags;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.blocks.TileCapabilityManager;
import com.brandon3055.brandonscore.lib.IMCDataSerializable;
import com.brandon3055.brandonscore.lib.datamanager.IManagedData;
import com.brandon3055.brandonscore.network.BCoreNetwork;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import it.unimi.dsi.fastutil.shorts.ShortSet;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Server-side benchmark for the performance pass (#223). No profiler needed: it watches the real server ticks.
 * <ul>
 *   <li>Server and level tick time: {@link ServerTickEvent} / {@link LevelTickEvent} Pre to Post, median over the window.</li>
 *   <li>Sync packets: Brandon's Core sends one packet per tile-synced managed value that is dirty when the tile ticks;
 *       counted at the level tick's start for every watched tile.</li>
 *   <li>Block updates to clients ({@code sendBlockUpdated}, block state changes): the positions the chunk holders
 *       collect during a tick, read at the level tick's end (the gametest server has no players, so they are dropped
 *       at the next tick).</li>
 *   <li>Tick cost per block type: each watched tile's own {@code tick()} called once more per server tick and timed
 *       (a separate window, so it never skews the counts).</li>
 *   <li>#448: the bytes of those packets (wire size before compression, a byte or two either way), and the screen
 *       syncs: container-synced managed values and capabilities (energy) that changed, which go to each player with
 *       the block's screen open (no screen is open here, so they are found by comparing each tick's bytes).</li>
 * </ul>
 * Lives in src/gametest only. Timing on a shared build server is noisy: the GameTests guard the counts, the times
 * are printed for the before / after table.
 */
public final class PerfBench {
    private PerfBench() {}

    private static boolean hooked;
    private static long serverStart, levelStart;
    private static ServerLevel watchLevel;
    /** Filled while a window runs; null otherwise. */
    private static Window window;

    /** One measured window: per tick times, and per group counts. */
    public static final class Window {
        final String label;
        final Map<String, List<BlockEntity>> groups;
        final ServerLevel level;
        final List<ChunkPos> chunks;
        final List<Long> serverNs = new ArrayList<>(), levelNs = new ArrayList<>();
        // group -> {sync packets, block updates, tick ns, timed ticks, sync bytes, update bytes, screen packets, screen bytes}
        final Map<String, long[]> counts = new LinkedHashMap<>();
        /** #448: last tick's bytes of each container-synced value, per tile and index. */
        final Map<Object, byte[]> screenLast = new HashMap<>();
        /** #448: screen packets per group and value name, to name the busiest one. */
        final Map<String, Map<String, Long>> screenByName = new HashMap<>();
        /**
         * #448: last tick's block state at each watched position. Scheduled block ticks (a statue's jaw) run before the
         * level broadcasts its changed blocks, so the chunk holders never hold them at the tick's end; a state that
         * differs from last tick's (and was not counted from the holders) is one more block update.
         */
        final Map<Long, net.minecraft.world.level.block.state.BlockState> lastState = new HashMap<>();
        final Map<Long, String> groupAt = new HashMap<>();
        int ticks;
        boolean timing;

        Window(String label, ServerLevel level, Map<String, List<BlockEntity>> groups, List<ChunkPos> chunks) {
            this.label = label;
            this.level = level;
            this.groups = groups;
            this.chunks = chunks;
            for (var e : groups.entrySet()) {
                counts.put(e.getKey(), new long[8]);
                for (BlockEntity be : e.getValue()) groupAt.put(be.getBlockPos().asLong(), e.getKey());
            }
        }

        public long syncPackets(String group) { return counts.get(group)[0]; }
        public long blockUpdates(String group) { return counts.get(group)[1]; }
        /** #448: bytes of the sync packets and block updates (with block entity data) of a group. */
        public long syncBytes(String group) { return counts.get(group)[4]; }
        public long updateBytes(String group) { return counts.get(group)[5]; }
        /** #448: packets and bytes one player with the screen of every tile in the group open would get. */
        public long screenPackets(String group) { return counts.get(group)[6]; }
        public long screenBytes(String group) { return counts.get(group)[7]; }
        /** #448: the container-synced value of the group that changed most often, or "" when none changed. */
        public String busiestScreenValue(String group) {
            return screenByName.getOrDefault(group, Map.of()).entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("");
        }
        /** #448: also count block updates at a block of a unit that has no block entity (a lamp, a statue). */
        public void watch(String group, BlockPos pos) { groupAt.putIfAbsent(pos.asLong(), group); }
        public int ticks() { return ticks; }
        public int tiles(String group) { return groups.get(group).size(); }
        public long totalSync() { return counts.values().stream().mapToLong(c -> c[0]).sum(); }
        public long totalUpdates() { return counts.values().stream().mapToLong(c -> c[1]).sum(); }
        public double medianLevelMs() { return median(levelNs) / 1e6; }
        public double medianServerMs() { return median(serverNs) / 1e6; }
        public double meanLevelMs() { return levelNs.stream().mapToLong(Long::longValue).average().orElse(0) / 1e6; }
        public double maxLevelMs() { return levelNs.stream().mapToLong(Long::longValue).max().orElse(0) / 1e6; }
        public double meanServerMs() { return serverNs.stream().mapToLong(Long::longValue).average().orElse(0) / 1e6; }
        /** Average ns of one tile's tick() in this group (timing windows only). */
        public double tickNs(String group) {
            long[] c = counts.get(group);
            return c[3] == 0 ? 0 : (double) c[2] / c[3];
        }
    }

    private static double median(List<Long> l) {
        if (l.isEmpty()) return 0;
        long[] a = l.stream().mapToLong(Long::longValue).toArray();
        Arrays.sort(a);
        return a[a.length / 2];
    }

    private static void hook() {
        if (hooked) return;
        hooked = true;
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Pre.class, e -> serverStart = System.nanoTime());
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> {
            if (window != null && serverStart != 0) window.serverNs.add(System.nanoTime() - serverStart); // 0: hooked mid-tick
        });
        NeoForge.EVENT_BUS.addListener(LevelTickEvent.Pre.class, e -> {
            if (e.getLevel() != watchLevel) return;
            levelStart = System.nanoTime();
            Window w = window;
            if (w == null || w.timing) return;
            for (var g : w.groups.entrySet()) {
                long[] c = w.counts.get(g.getKey());
                for (BlockEntity be : g.getValue()) dirtySynced(be, c);
            }
        });
        NeoForge.EVENT_BUS.addListener(LevelTickEvent.Post.class, e -> {
            if (e.getLevel() != watchLevel) return;
            Window w = window;
            if (w == null) return;
            w.levelNs.add(System.nanoTime() - levelStart);
            w.ticks++;
            if (!w.timing) {
                countUpdates(w);
                countScreen(w);
            }
        });
    }

    /**
     * Tile-synced managed values that are dirty now: the packets this tile's next tick sends (one each, to every
     * player who has the chunk). Adds them to {@code c[0]} and their bytes to {@code c[4]}.
     */
    static void dirtySynced(BlockEntity be, long[] c) {
        if (!(be instanceof TileBCore t) || t.isRemoved()) return;
        for (int i = 0; i < 256; i++) {
            IManagedData d = t.getDataManager().getDataByIndex(i);
            if (d == null) break;
            if (d.flags().syncTile && d.isDirty(false)) {
                c[0]++;
                c[4] += SYNC_HEADER + bytes(t, d::toBytes).length;
            }
        }
    }

    /**
     * #448: the bytes a Brandon's Core sync packet adds round its value: frame length, compression flag, packet id,
     * the channel name, the packet type, the block position and the value's index.
     */
    static final int SYNC_HEADER = 1 + 1 + 1 + 1 + BCoreNetwork.CHANNEL.toString().length() + 1 + 8 + 1;
    /** #448: a block update packet (frame, compression flag, id, position, block state id). */
    static final int BLOCK_UPDATE = 1 + 1 + 1 + 8 + 3;
    /** #448: a block entity data packet round its tag (frame, compression flag, id, position, type id). */
    static final int BE_DATA_HEADER = 2 + 1 + 1 + 8 + 2;

    /** The bytes {@code write} puts in a packet buffer. */
    static byte[] bytes(BlockEntity be, java.util.function.Consumer<MCDataOutput> write) {
        MCDataByteBuf buf = new MCDataByteBuf(be.getLevel().registryAccess());
        write.accept(buf);
        FriendlyByteBuf f = buf.toFriendlyByteBuf();
        byte[] out = new byte[f.readableBytes()];
        f.getBytes(f.readerIndex(), out);
        return out;
    }

    /** #448: the block entity data packet a block update sends with it (0 when the block entity sends none). */
    static int blockEntityBytes(BlockEntity be) {
        if (be == null || !(be.getUpdatePacket() instanceof ClientboundBlockEntityDataPacket p)) return 0;
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream d = new java.io.DataOutputStream(out)) {
            NbtIo.writeAnyTag(p.getTag(), d);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return BE_DATA_HEADER + out.size();
    }

    private static Field capList, capSyncContainer;

    /**
     * #448: container-synced managed values and capabilities whose bytes differ from last tick: what a player with
     * this screen open gets (one packet each). Counted into {@code c[6]} and {@code c[7]}.
     */
    private static void countScreen(Window w) {
        try {
            if (capList == null) {
                capList = TileCapabilityManager.class.getDeclaredField("indexedDataList");
                capList.setAccessible(true);
                capSyncContainer = SerializationFlags.class.getDeclaredField("syncContainer");
                capSyncContainer.setAccessible(true);
            }
            for (var g : w.groups.entrySet()) {
                long[] c = w.counts.get(g.getKey());
                for (BlockEntity be : g.getValue()) {
                    if (!(be instanceof TileBCore t) || t.isRemoved()) continue;
                    for (int i = 0; i < 256; i++) {
                        IManagedData d = t.getDataManager().getDataByIndex(i);
                        if (d == null) break;
                        if (d.flags().syncContainer) screenValue(w, c, g.getKey(), d.getName(), List.of(t, "d", i), bytes(t, d::toBytes));
                    }
                    // #462: a ScreenCapRate block sends its capabilities to the screen only every few ticks
                    if (t instanceof dev.restjack.draconicascension.ScreenCapRate && !dev.restjack.draconicascension.ScreenCapRate.due(t)) continue;
                    List<?> caps = (List<?>) capList.get(t.getCapManager());
                    for (int i = 0; i < caps.size(); i++) {
                        SerializationFlags<?> f = (SerializationFlags<?>) caps.get(i);
                        if (!capSyncContainer.getBoolean(f)) continue;
                        Object data = f.getData();
                        byte[] b = data instanceof IMCDataSerializable m ? bytes(t, m::serializeMCD)
                                : bytes(t, o -> o.writeCompoundNBT((net.minecraft.nbt.CompoundTag) f.getData().serializeNBT()));
                        screenValue(w, c, g.getKey(), "capability " + i, List.of(t, "c", i), b);
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ex) {
            throw new IllegalStateException("perf bench cannot read screen syncs", ex);
        }
    }

    private static void screenValue(Window w, long[] c, String group, String name, Object key, byte[] now) {
        byte[] last = w.screenLast.put(key, now);
        if (last != null && !Arrays.equals(last, now)) {
            w.screenByName.computeIfAbsent(group, x -> new HashMap<>()).merge(name, 1L, Long::sum);
            c[6]++;
            c[7] += SYNC_HEADER + 3 + now.length; // a cap packet writes an int index (4) where a value writes a byte
        }
    }

    private static Field changedField;

    private static void countUpdates(Window w) {
        try {
            if (changedField == null) {
                changedField = ChunkHolder.class.getDeclaredField("changedBlocksPerSection");
                changedField.setAccessible(true);
            }
            java.util.Set<Long> seen = new java.util.HashSet<>();
            for (ChunkPos cp : w.chunks) {
                ChunkHolder holder = w.level.getChunkSource().chunkMap.getVisibleChunkIfPresent(cp.pack());
                if (holder == null) continue;
                ShortSet[] sets = (ShortSet[]) changedField.get(holder);
                for (int si = 0; si < sets.length; si++) {
                    if (sets[si] == null) continue;
                    SectionPos sp = SectionPos.of(cp, w.level.getSectionYFromSectionIndex(si));
                    for (short rel : sets[si]) {
                        BlockPos at = sp.relativeToBlockPos(rel);
                        String g = w.groupAt.get(at.asLong());
                        if (g == null) continue;
                        seen.add(at.asLong());
                        long[] c = w.counts.get(g);
                        c[1]++;
                        c[5] += BLOCK_UPDATE + blockEntityBytes(w.level.getBlockEntity(at));
                    }
                }
            }
            for (var e : w.groupAt.entrySet()) {
                var now = w.level.getBlockState(BlockPos.of(e.getKey()));
                var last = w.lastState.put(e.getKey(), now);
                if (last != null && last != now && !seen.contains(e.getKey())) {
                    long[] c = w.counts.get(e.getValue());
                    c[1]++;
                    c[5] += BLOCK_UPDATE + blockEntityBytes(w.level.getBlockEntity(BlockPos.of(e.getKey())));
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ex) {
            throw new IllegalStateException("perf bench cannot read block updates", ex);
        }
    }

    /** Starts a counting window (no extra ticks). */
    public static Window start(String label, ServerLevel level, Map<String, List<BlockEntity>> groups, BlockPos min, BlockPos max) {
        hook();
        watchLevel = level;
        List<ChunkPos> chunks = new ArrayList<>();
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++)
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++) chunks.add(new ChunkPos(cx, cz));
        window = new Window(label, level, groups, chunks);
        return window;
    }

    /** Starts a timing window: call {@link #timeTicks} once per server tick while it runs. */
    public static Window startTiming(String label, ServerLevel level, Map<String, List<BlockEntity>> groups, BlockPos min, BlockPos max) {
        Window w = start(label, level, groups, min, max);
        w.timing = true;
        return w;
    }

    /** Times each watched tile's tick() once (timing windows). */
    public static void timeTicks() {
        Window w = window;
        if (w == null || !w.timing) return;
        for (var g : w.groups.entrySet()) {
            long[] c = w.counts.get(g.getKey());
            for (BlockEntity be : g.getValue()) {
                if (be.isRemoved() || !(be instanceof TileBCore t)) continue;
                long t0 = System.nanoTime();
                t.tick();
                c[2] += System.nanoTime() - t0;
                c[3]++;
            }
        }
    }

    public static Window stop() {
        Window w = window;
        window = null;
        return w;
    }
}
