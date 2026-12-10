package dev.restjack.draconicascension.perf;

import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.datamanager.IManagedData;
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
        final Map<String, long[]> counts = new LinkedHashMap<>(); // group -> {sync packets, block updates, tick ns, timed ticks}
        final Map<Long, String> groupAt = new HashMap<>();
        int ticks;
        boolean timing;

        Window(String label, ServerLevel level, Map<String, List<BlockEntity>> groups, List<ChunkPos> chunks) {
            this.label = label;
            this.level = level;
            this.groups = groups;
            this.chunks = chunks;
            for (var e : groups.entrySet()) {
                counts.put(e.getKey(), new long[4]);
                for (BlockEntity be : e.getValue()) groupAt.put(be.getBlockPos().asLong(), e.getKey());
            }
        }

        public long syncPackets(String group) { return counts.get(group)[0]; }
        public long blockUpdates(String group) { return counts.get(group)[1]; }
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
                long n = 0;
                for (BlockEntity be : g.getValue()) n += dirtySynced(be);
                w.counts.get(g.getKey())[0] += n;
            }
        });
        NeoForge.EVENT_BUS.addListener(LevelTickEvent.Post.class, e -> {
            if (e.getLevel() != watchLevel) return;
            Window w = window;
            if (w == null) return;
            w.levelNs.add(System.nanoTime() - levelStart);
            w.ticks++;
            if (!w.timing) countUpdates(w);
        });
    }

    /** Tile-synced managed values that are dirty now: the packets this tile's next tick sends. */
    static int dirtySynced(BlockEntity be) {
        if (!(be instanceof TileBCore t) || t.isRemoved()) return 0;
        int n = 0;
        for (int i = 0; i < 256; i++) {
            IManagedData d = t.getDataManager().getDataByIndex(i);
            if (d == null) break;
            if (d.flags().syncTile && d.isDirty(false)) n++;
        }
        return n;
    }

    private static Field changedField;

    private static void countUpdates(Window w) {
        try {
            if (changedField == null) {
                changedField = ChunkHolder.class.getDeclaredField("changedBlocksPerSection");
                changedField.setAccessible(true);
            }
            for (ChunkPos cp : w.chunks) {
                ChunkHolder holder = w.level.getChunkSource().chunkMap.getVisibleChunkIfPresent(cp.pack());
                if (holder == null) continue;
                ShortSet[] sets = (ShortSet[]) changedField.get(holder);
                for (int si = 0; si < sets.length; si++) {
                    if (sets[si] == null) continue;
                    SectionPos sp = SectionPos.of(cp, w.level.getSectionYFromSectionIndex(si));
                    for (short rel : sets[si]) {
                        String g = w.groupAt.get(sp.relativeToBlockPos(rel).asLong());
                        if (g != null) w.counts.get(g)[1]++;
                    }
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
