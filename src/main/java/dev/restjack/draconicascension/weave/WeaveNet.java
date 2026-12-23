package dev.restjack.draconicascension.weave;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The Weave's shared runtime (#80): a network is every Weave crystal reachable over links whose chunks are loaded (an
 * unloaded end, or a chain broken by an unloaded relay, reads 0). Nothing runs per tick: a crystal marks itself dirty
 * on a neighbour, remote target, card or link change and recomputes its whole network on its next tick. Remote In
 * targets are watched through NeoForge's neighbour-notify event instead of polling. Members marked dirty in the same
 * tick share one pass (#223).
 */
public final class WeaveNet {
    private WeaveNet() {}

    /** Every loaded Weave crystal linked (both ways) to {@code start}, start first. A one-way link to a loaded end is dropped (#658). */
    public static List<WeaveTile> collect(WeaveTile start) {
        Level level = start.getLevel();
        List<WeaveTile> out = new ArrayList<>();
        if (level == null) return out;
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<WeaveTile> queue = new ArrayDeque<>();
        queue.add(start);
        seen.add(start.getBlockPos());
        while (!queue.isEmpty()) {
            WeaveTile t = queue.poll();
            out.add(t);
            List<BlockPos> stale = new ArrayList<>();
            for (BlockPos p : t.links()) {
                if (!level.isLoaded(p)) continue;
                if (level.getBlockEntity(p) instanceof WeaveTile o && !o.isRemoved() && o.links().contains(t.getBlockPos())) {
                    if (seen.add(p)) queue.add(o);
                } else stale.add(p); // #658: the far end is loaded and does not link back
            }
            t.dropOneWay(stale);
        }
        return out;
    }

    /**
     * Works out every colour's strength once from the network's In cards (strongest wins), then hands it to every
     * crystal: Out cards update, Relays and I/Os keep it for the screen, Jade and the renderer.
     */
    /** #223: network passes run since the server started (the perf GameTest guards it). */
    private static long passes;

    public static long passes() {
        return passes;
    }

    public static void recompute(WeaveTile start) {
        passes++;
        List<WeaveTile> net = collect(start);
        // #223: this pass reads every member's inputs now, so a member already waiting to recompute needs no pass of
        // its own (64 I/Os whose lamps all changed made 64 full passes in one tick). A change after this point marks
        // the member again, as before.
        for (WeaveTile t : net) t.clearDirty();
        int[] ch = new int[WeaveLogic.COLOURS];
        for (WeaveTile t : net) t.offerIns(ch);
        long now = start.getLevel().getGameTime();
        // #670: the logic cards, once per pass in a fixed order; a loop settles on the next pass (next tick)
        if (WeaveLogicCards.pass(net, ch, now)) start.markDirty();
        for (WeaveTile t : net) t.apply(ch, now, net);
        WeaveStrands.update(net); // #188: the channels on each link, for the Binder strands and Jade
    }

    // ------------------------------------------------------------------ remote target watch

    /** level -> watched block -> the I/Os reading it. Weak on the level, so a closed world goes with it. */
    private static final Map<LevelAccessor, Map<Long, Set<BlockPos>>> WATCH = new WeakHashMap<>();

    static void watch(LevelAccessor level, BlockPos target, BlockPos io) {
        WATCH.computeIfAbsent(level, l -> new HashMap<>()).computeIfAbsent(target.asLong(), k -> new LinkedHashSet<>()).add(io.immutable());
    }

    /** #189: the I/Os watching {@code target} (its threads), a copy. */
    static List<BlockPos> watchers(LevelAccessor level, BlockPos target) {
        Map<Long, Set<BlockPos>> m = WATCH.get(level);
        Set<BlockPos> s = m == null ? null : m.get(target.asLong());
        return s == null ? List.of() : List.copyOf(s);
    }

    static void unwatch(LevelAccessor level, BlockPos target, BlockPos io) {
        Map<Long, Set<BlockPos>> m = WATCH.get(level);
        if (m == null) return;
        Set<BlockPos> s = m.get(target.asLong());
        if (s != null && s.remove(io) && s.isEmpty()) m.remove(target.asLong());
    }

    /** A block notified its neighbours: the I/Os reading its redstone, or a block next to it (power into it changed), recompute. */
    static void onNotify(BlockEvent.NeighborNotifyEvent e) {
        if (e.getLevel().isClientSide()) return;
        Map<Long, Set<BlockPos>> m = WATCH.get(e.getLevel());
        if (m == null || m.isEmpty()) return;
        BlockPos p = e.getPos();
        mark(e.getLevel(), p, m.get(p.asLong()));
        for (Direction d : Direction.values()) {
            BlockPos q = p.relative(d);
            mark(e.getLevel(), q, m.get(q.asLong()));
        }
    }

    /**
     * #661: only an I/O with a redstone In thread on {@code target} needs a pass when it changes; item, fluid and
     * energy threads look at their block on their own timer.
     */
    private static void mark(LevelAccessor level, BlockPos target, Set<BlockPos> ios) {
        if (ios == null) return;
        for (BlockPos io : ios)
            if (level.hasChunkAt(io) && level.getBlockEntity(io) instanceof WeaveTile t && t.readsRedstoneAt(target)) t.markDirty();
    }
}
