package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.ui.SideControl;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.Nullable;
import java.util.Arrays;
import static dev.restjack.draconicascension.quarry.QuarryMath.Part;
import static dev.restjack.draconicascension.quarry.QuarryMath.Plan;
import static dev.restjack.draconicascension.quarry.QuarryMath.Spec;
import static dev.restjack.draconicascension.quarry.QuarryMath.State;

/**
 * A Crystal Quarry's numbers for the open screen and the readout (#638: moved out of {@link QuarryTile}): the
 * screen's data tag, what the Restore tab needs and has, the job's progress for the Remote, the overlay, Jade and the
 * comparator, and the storage use.
 */
public final class QuarryScreenData {
    private final QuarryTile tile;

    QuarryScreenData(QuarryTile tile) {
        this.tile = tile;
    }

    /** The storage list and the Restore tab's numbers, for an open screen (see {@link QuarryTile#screenData}). */
    CompoundTag screenTag(ServerLevel sl) {
        CompoundTag t = new CompoundTag();
        ListTag n = new ListTag();
        if (tile.formed.get())
            for (var o : tile.outputs()) {
                if (!sl.isLoaded(o.getKey())) continue;
                int k = tile.storage(sl, o.getKey(), o.getValue());
                if (k == 0) continue;
                BlockPos p = o.getKey();
                CompoundTag e = new CompoundTag();
                e.putInt("p", QuarrySides.key(p.getX() - tile.getBlockPos().getX(), p.getY() - tile.getBlockPos().getY(), p.getZ() - tile.getBlockPos().getZ()));
                e.putString("b", BuiltInRegistries.BLOCK.getKey(sl.getBlockState(p).getBlock()).toString());
                e.putByte("k", (byte) k);
                e.putByte("m", (byte) tile.sideMode(sl, p).ordinal());
                n.add(e);
            }
        t.put("n", n);
        QuarryFill.Estimate rf = screenFill(sl); // #594: where the Restore button's ground comes from, before any press
        if (rf != null) t.putIntArray("rfrom", rf.from());
        if (tile.activeModules().restore()) { // #635: the Restore tab's needs and has only mean something with Restore fitted
            t.putLongArray("need", restoreNeed(sl));
            t.putLongArray("have", restoreHave(sl));
        }
        if (tile.mode.get() == QuarryMath.TUNNEL) t.putLongArray("tstock", tunnelStock(sl)); // #538: the Setup page's floor and lights line
        QuarryFlatten.Estimate fe = tile.mode.get() == QuarryMath.FLAT ? tile.pass.flatEstimate(sl, tile.setup()) : null; // #586 fix: the Setup estimate from the ground
        if (fe != null && tile.flatEstBounds != null) {
            t.putLongArray("flat", fe.save());
            t.putIntArray("flatAt", tile.flatEstBounds);
        }
        if (tile.fillAsk != null && sl.getGameTime() - tile.fillAsked <= QuarryFill.ASK_TICKS) { // #527: the cost the Restore press showed
            CompoundTag f = new CompoundTag();
            f.putLong("b", tile.fillAsk.blocks());
            f.putLong("op", tile.fillAsk.op());
            f.putLong("miss", tile.fillAsk.missing());
            f.putInt("unl", tile.fillAsk.unloaded());
            f.putIntArray("from", tile.fillAsk.from()); // #589
            if (tile.fillAsk.little()) f.putIntArray("little", new int[]{tile.fillAsk.filled(), tile.fillAsk.open()}); // #594
            f.putLong("until", tile.fillAsked + QuarryFill.ASK_TICKS);
            t.put("fill", f);
        }
        return t;
    }

    /**
     * The estimate of what the restore pass needs, by {@link QuarryRestoreSettings#NEED_KEYS} group, from the plain shape:
     * the ground kept for each piece mined and not yet filled, and the ground now (its heightmap) for each piece still to
     * mine (a chunk not loaded is left out). The job's pieces, or the setup's when no job is set. The last entry counts the
     * pieces left out.
     */
    long[] restoreNeed(ServerLevel sl) {
        long[] out = new long[QuarryRestoreSettings.NEEDS + 1];
        QuarryFill.Estimate rf = tile.finished.get() && tile.doneSpec != null && !tile.jobOn.get() ? screenFill(sl) : null;
        if (rf != null) { // #594: after a job, the needs are what the Restore button fills (the same ground as the fill)
            System.arraycopy(rf.need(), 0, out, 0, Math.min(rf.need().length, QuarryRestoreSettings.NEEDS));
            out[QuarryRestoreSettings.NEEDS] = rf.unloaded();
            return out;
        }
        Plan pl = tile.jobOn.get() ? tile.plan() : setupPlanHere();
        if (pl == null) return out;
        int minY = sl.getMinY();
        for (int i = 0; i < pl.total(); i++) {
            Part part = pl.part(i);
            int[] cols = tile.records.get(i);
            if (cols == null && tile.jobOn.get() && tile.mapSt != null && i < tile.mapSt.length && tile.mapSt[i] != QuarryTile.MAP_WAITING) continue; // mined and filled (or skipped)
            if (cols == null && !sl.hasChunk(part.cx(), part.cz())) {
                out[QuarryRestoreSettings.NEEDS]++;
                continue;
            }
            if (cols == null) { // #635: the ground now, kept for a while per piece (a column scan of each of its 256 columns)
                long[] g = groundNeed(sl, pl, i, part);
                for (int k = 0; k < QuarryRestoreSettings.NEEDS; k++) out[k] += g[k];
                continue;
            }
            for (int x = part.x0(); x <= part.x1(); x++) // the ground kept for a piece mined and not yet filled
                for (int z = part.z0(); z <= part.z1(); z++) {
                    int c = cols[QuarryRestore.index(x, z)], g = QuarryRestore.y(c, minY);
                    if (g == Integer.MIN_VALUE) continue;
                    String top = tile.restoreSettings().solid() ? "minecraft:grass_block" // Fill with Dirt and stone: grass on every column
                            : BuiltInRegistries.BLOCK.getKey(tile.records.block(QuarryRestore.palette(c)).getBlock()).toString();
                    QuarryRestoreSettings.column(out, top, g, part.bottom(), part.top());
                }
        }
        return out;
    }

    /** #635: ticks a piece's needs from the ground now are kept before they are read again. */
    static final int NEED_TICKS = 200;

    private long @Nullable [][] needCache;

    private long[] needCacheAt = new long[0];

    private int @Nullable [] needCacheKey;

    /**
     * #635: what a piece still to mine needs by group, from the ground now (its heightmap), as the restore pass would keep
     * it. Kept per piece for {@link #NEED_TICKS}; worked out again for a new plan or a new Fill with.
     */
    private long[] groundNeed(ServerLevel sl, Plan pl, int i, Part part) {
        int[] b = pl.bounds();
        int[] key = Arrays.copyOf(b, b.length + 2);
        key[b.length] = pl.total();
        key[b.length + 1] = tile.restoreSettings().solid() ? 1 : 0;
        if (needCache == null || !Arrays.equals(key, needCacheKey)) {
            needCache = new long[pl.total()][];
            needCacheAt = new long[pl.total()];
            needCacheKey = key;
        }
        long now = sl.getGameTime();
        long[] got = needCache[i];
        if (got != null && now >= needCacheAt[i] && now - needCacheAt[i] < NEED_TICKS) return got;
        tile.testNeedScans++;
        long[] out = new long[QuarryRestoreSettings.NEEDS + 1];
        boolean solid = tile.restoreSettings().solid();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int x = part.x0(); x <= part.x1(); x++)
            for (int z = part.z0(); z <= part.z1(); z++) {
                int g = QuarryRestore.groundNow(sl, x, z);
                if (g == Integer.MIN_VALUE) continue;
                String top = solid ? "minecraft:grass_block" // Fill with Dirt and stone: grass on every column
                        : BuiltInRegistries.BLOCK.getKey(sl.getBlockState(q.set(x, g, z)).getBlock()).toString();
                QuarryRestoreSettings.column(out, top, g, part.bottom(), part.top());
            }
        needCache[i] = out;
        needCacheAt[i] = now;
        return out;
    }

    /** #594: ticks between two of the screen's Restore estimates ({@link #screenFill}). */
    static final int SCREEN_FILL_TICKS = 100;

    /**
     * #594: the Restore button's estimate for an open screen while no job is set (the finished job's area, else the
     * Setup area), from the same ground as the fill ({@link QuarryTile#fillEstimate}), worked out at most every
     * {@link #SCREEN_FILL_TICKS}; null while a job is set or the area can't be filled.
     */
    private QuarryFill.@Nullable Estimate screenFill(ServerLevel sl) {
        if (tile.jobOn.get() || tile.running.get()) {
            tile.screenFill = null;
            return null;
        }
        long now = sl.getGameTime();
        if (tile.screenFill != null && now >= tile.screenFillAt && now - tile.screenFillAt < SCREEN_FILL_TICKS) return tile.screenFill;
        Spec s = tile.finished.get() && tile.doneSpec != null ? tile.doneSpec : setupPlanHere() == null ? null : tile.setup();
        Plan pl = s == null ? null : tile.planOf(s);
        tile.screenFill = pl == null || tile.onlyRefusal(s) != null ? null : tile.fillEstimate(sl, pl, false);
        tile.screenFillAt = now;
        return tile.screenFill;
    }

    /** The plan of the setup on the Setup page (for the estimate before a job is set). */
    private @Nullable Plan setupPlanHere() {
        try {
            return tile.planOf(tile.setup());
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * What the pass has to hand, by group (dirt, stone): the held items and the storage in any mode but Off, as
     * {@link QuarryRestorePass#takeOne} takes them.
     */
    /** #538: plain floor blocks and torches in the storage a Tunnel takes them from (Off sides left out): {blocks, torches}. */
    long[] tunnelStock(ServerLevel sl) {
        long[] out = new long[2];
        for (var o : tile.outputs()) {
            if (!sl.isLoaded(o.getKey()) || tile.sideMode(sl, o.getKey()) == SideControl.Mode.OFF) continue;
            ResourceHandler<ItemResource> h = sl.getCapability(Capabilities.Item.BLOCK, o.getKey(), o.getValue());
            if (h == null) continue;
            int size = Math.min(h.size(), QuarryTile.FILL_SLOTS);
            for (int i = 0; i < size; i++) {
                ItemResource r = h.getResource(i);
                if (r.isEmpty()) continue;
                if (r.is(Items.TORCH)) out[1] += h.getAmountAsLong(i);
                else if (QuarryPlacing.floorItem(r)) out[0] += h.getAmountAsLong(i);
            }
        }
        return out;
    }

    long[] restoreHave(ServerLevel sl) {
        long[] out = new long[QuarryRestoreSettings.NEEDS];
        java.util.function.ObjLongConsumer<net.minecraft.world.item.Item> add = (item, n) -> {
            int g = QuarryRestoreSettings.haveGroup(QuarryRestorePass.idOf(item));
            if (g >= 0) out[g] += n;
        };
        for (ItemStack s : tile.pending) add.accept(s.getItem(), s.getCount());
        ResourceHandler<ItemResource> rift = tile.riftTarget(sl); // #573: the Rift Output's channel counts too
        if (rift != null) {
            int size = Math.min(rift.size(), QuarryTile.FILL_SLOTS);
            for (int i = 0; i < size; i++) {
                ItemResource r = rift.getResource(i);
                if (!r.isEmpty()) add.accept(r.getItem(), rift.getAmountAsLong(i));
            }
        }
        for (var o : tile.outputs()) {
            if (!sl.isLoaded(o.getKey()) || tile.sideMode(sl, o.getKey()) == SideControl.Mode.OFF) continue;
            ResourceHandler<ItemResource> h = sl.getCapability(Capabilities.Item.BLOCK, o.getKey(), o.getValue());
            if (h == null) continue;
            int size = Math.min(h.size(), QuarryTile.FILL_SLOTS);
            for (int i = 0; i < size; i++) {
                ItemResource r = h.getResource(i);
                if (!r.isEmpty()) add.accept(r.getItem(), h.getAmountAsLong(i));
            }
        }
        return out;
    }

    /** The job's percent (0-99 until done): pieces done plus the share of the pieces being mined, as the Readout counts it. */
    int jobPercent(Plan pl) {
        return progress(pl, false).percent();
    }

    /** #638: the job's percent, and (with {@code withBlocks}) the blocks it has still to mine at most. */
    private record Progress(int percent, long blocks) {}

    /** #638: one count for the comparator and the Readout: pieces done plus each head's share of the piece it mines. */
    private Progress progress(Plan pl, boolean withBlocks) {
        int n = pl.total(), done = 0, py = tile.getBlockPos().getY();
        double partial = 0;
        long blocks = 0;
        boolean[] working = withBlocks ? new boolean[n] : null;
        for (int h = 0; h < tile.heads(); h++) {
            QuarryMath.Cursor c = tile.head(h);
            if (c.index < 0 || c.index >= n) continue;
            if (working != null) working[c.index] = true;
            Part piece = pl.part(c.index), p = tile.headPart(piece, h); // #520: each head's strip, its share of the piece
            if (p == null) continue;
            double share = (double) p.cells() / piece.cells();
            if ((tile.stripDone & 1 << h) != 0) partial += share;
            else if (c.started()) {
                long all = (long) Math.max(0, c.top - p.bottom() + 1) * p.cells();
                long gone = Math.min(all, (long) (c.top - c.y) * p.cells() + c.cell);
                if (all > 0) partial += (double) gone / all * share;
                blocks += Math.max(0, all - gone);
            } else if (withBlocks) blocks += pieceBlocks(pl, p, py);
        }
        for (int i = 0; i < n; i++) {
            boolean isDone = tile.mapSt != null && i < tile.mapSt.length ? tile.mapSt[i] == QuarryTile.MAP_DONE || tile.mapSt[i] == QuarryTile.MAP_SKIPPED : i < tile.pieceNow();
            if (isDone) done++;
            else if (working != null && !working[i]) blocks += pieceBlocks(pl, pl.part(i), py);
        }
        return new Progress(QuarryInfo.percent(done, partial, n), withBlocks ? blocks : 0);
    }

    /**
     * #633: blocks the restore pass (or a Restore fill) has still to put down at most: each kept column from the layer
     * its head is on (or the piece's bottom) up to the ground kept. Worked out at most once a second.
     */
    private long passLeft(Plan pl) {
        long now = tile.getLevel() == null ? 0 : tile.getLevel().getGameTime();
        if (passLeftAt != Long.MIN_VALUE && now - passLeftAt < 20 && now >= passLeftAt) return passLeftNow;
        int n = pl.total(), minY = tile.getLevel() == null ? 0 : tile.getLevel().getMinY();
        long left = 0;
        for (int i = Math.max(0, tile.restoreIndex); i < n; i++) {
            int[] cols = tile.records.get(i);
            if (cols == null) continue;
            Part part = pl.part(i);
            int from = part.bottom();
            for (int h = 0; h < Math.min(tile.heads(), tile.passPiece.length); h++)
                if (tile.passPiece[h] == i && tile.passY[h] != Integer.MIN_VALUE) from = Math.max(from, tile.passY[h]);
            for (int x = part.x0(); x <= part.x1(); x++)
                for (int z = part.z0(); z <= part.z1(); z++) {
                    int g = QuarryRestore.y(cols[QuarryRestore.index(x, z)], minY);
                    if (g != Integer.MIN_VALUE) left += Math.max(0, Math.min(g, part.top()) - from + 1);
                }
        }
        passLeftAt = now;
        passLeftNow = left;
        return left;
    }

    private long passLeftAt = Long.MIN_VALUE, passLeftNow;

    /** How the Readout looks at this quarry now; {@code full}: with the details (the reader may see them). Server. */
    public QuarryInfo.Readout readout(boolean full) {
        State st = tile.stateNow();
        if (!full) return QuarryInfo.Readout.NONE.limited().withState(st.ordinal());
        int pct = -1, cx = tile.chunkX.get(), cz = tile.chunkZ.get();
        long left = -1, opt = 0;
        Plan pl = tile.jobOn.get() ? tile.plan() : null;
        if (pl != null) {
            Progress pr = progress(pl, true);
            pct = pr.percent();
            long blocks = pr.blocks();
            if (tile.fillJob.get() || tile.allDone(pl)) { // #633: a Restore fill, or the restore pass after the job
                blocks = tile.fillJob.get() && tile.fillTotal.get() > 0 ? Math.max(0, tile.fillTotal.get() - tile.filled.get()) : passLeft(pl);
                if (tile.fillJob.get() && tile.fillTotal.get() > 0)
                    pct = QuarryInfo.percent(0, (double) Math.min(tile.filled.get(), tile.fillTotal.get()) / tile.fillTotal.get(), 1);
            }
            QuarryModules.Active m = tile.activeModules();
            double speed = QuarryMath.perHead(QuarryMath.speed(tile.tuning(), tile.tier) * QuarryModules.speedFactor(tile.effects(), m), tile.heads(), tile.extraHeadPercent()); // #572
            int chrono = dev.restjack.draconicascension.chrono.ChronoSpeed.at(tile.getLevel(), tile.getBlockPos()); // #587: a Chrono speed-up
            double slow = tile.slowPct.get() / 100.0; // #520 options 5 and 6: slowed or capped
            left = QuarryInfo.secondsLeft(blocks, speed * tile.heads() * chrono * slow);
            opt = QuarryInfo.opPerTick(tile.workCost(), speed * chrono * slow, tile.heads()); // #633: a fill's cost while it fills
        } else if (tile.finished.get()) {
            pct = 100;
            left = 0;
        }
        long[] use = tile.getLevel() instanceof ServerLevel sl ? storageUse(sl) : new long[]{0, 0};
        return new QuarryInfo.Readout(st.ordinal(), pct, left, opt, QuarryInfo.fill(use[0], use[1]), tile.held.get(), cx, cz, true, 0, powerStatus());
    }

    /** #520 option 4: the store now (draw, input, stored, size, the low flag); none for Creative. */
    public QuarryPower.Status powerStatus() {
        if (QuarryMath.creative(tile.tier)) return QuarryPower.Status.NONE;
        return new QuarryPower.Status(tile.drawNow(), tile.inputNow(), tile.energy.getOPStored(), tile.energy.getMaxOPStored(), tile.lowPower.get(), tile.slowPct.get(),
                tile.powerCap.get(), tile.slowByCap.get()); // #520 options 5 and 6
    }

    /** Blocks a piece holds at most (a lane: from the controller's level down; the ground is not known before). */
    private static long pieceBlocks(Plan pl, Part p, int py) {
        int top = pl instanceof QuarryMath.LanePlan ? Math.min(p.top(), py) : p.top();
        return (long) p.cells() * Math.max(0, top - p.bottom() + 1);
    }

    /** Slots in use and slots in all, of the storage touching the casings (at most {@value QuarryTile#FILL_SLOTS} slots a store looked at). */
    long[] storageUse(ServerLevel sl) {
        long used = 0, slots = 0;
        for (var o : tile.outputs()) {
            if (!sl.isLoaded(o.getKey()) || !tile.sideMode(sl, o.getKey()).out()) continue; // #517: the storage drops go to
            ResourceHandler<ItemResource> h = sl.getCapability(Capabilities.Item.BLOCK, o.getKey(), o.getValue());
            if (h == null) continue;
            int n = Math.min(h.size(), QuarryTile.FILL_SLOTS);
            slots += n;
            for (int i = 0; i < n; i++) if (!h.getResource(i).isEmpty() && h.getAmountAsLong(i) > 0) used++;
        }
        return new long[]{used, slots};
    }
}
