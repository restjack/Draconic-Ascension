package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.ui.SideControl;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.ResourceStack;
import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import static dev.restjack.draconicascension.quarry.QuarryMath.Part;
import static dev.restjack.draconicascension.quarry.QuarryMath.Plan;
import static dev.restjack.draconicascension.quarry.QuarryMath.Spec;
import static dev.restjack.draconicascension.quarry.QuarryMath.State;

/**
 * A Crystal Quarry's restore pass and fills (#638: moved out of {@link QuarryTile}): the sweep and the plugs, each
 * head filling its mined pieces back, the Restore only and Flatten levels, the saved ground, and the blocks the fill
 * takes from the storage.
 */
final class QuarryRestorePass {
    private final QuarryTile tile;

    QuarryRestorePass(QuarryTile tile) {
        this.tile = tile;
    }

    /**
     * #570: piece {@code i} is mined: one more look over it, top to bottom, and every block still standing that the dig
     * would have taken is mined (sand or gravel that fell in from above the area or off a kept structure, and strays).
     * What the dig leaves on purpose stays: kept structures and geodes, skipped blocks (block entities, unbreakable,
     * liquid), the quarry's own blocks and seals, a block with sand or gravel on it (the area's top layer, or Clean
     * Cut's stone) and an edge block holding back liquid. Each costs as a mined block, drops go to Output with the filter, with the break
     * effect. Stops when the store can't pay (what is left stays). Not for Drain only or a Restore only job.
     */
    private void sweep(ServerLevel sl, Part part, int i, Plan pl, QuarryModules.Active m) {
        if (tile.jobDrain() || tile.onlyJob || !sl.hasChunk(part.cx(), part.cz())) return;
        tile.testSweeps++;
        FakePlayer as = tile.asOwner(sl);
        long cost = QuarryModules.withPercent(QuarryMath.cost(tile.tuning(), tile.tier, tile.distance(part)), QuarryModules.percent(tile.moduleCosts(), m));
        boolean keep = tile.keepFinds.get();
        List<net.minecraft.world.level.levelgen.structure.BoundingBox> kept = tile.notes.keepBoxes(sl, 0, i, part);
        int[] box = tile.liquids.areaBox(pl);
        var chunk = sl.getChunk(part.cx(), part.cz());
        var rules = m.filter() ? tile.filterRules() : null;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int top = Math.min(part.top(), sl.getMaxY()), bottom = Math.max(part.bottom(), sl.getMinY());
        for (int y = top; y >= bottom; y--) {
            var section = chunk.getSection(chunk.getSectionIndex(y));
            if (section.hasOnlyAir()) { // an empty section: on to the one under it
                y = Math.max(bottom, net.minecraft.core.SectionPos.sectionToBlockCoord(net.minecraft.core.SectionPos.blockToSectionCoord(y)));
                continue;
            }
            for (int z = part.z0(); z <= part.z1(); z++)
                for (int x = part.x0(); x <= part.x1(); x++) {
                    pos.set(x, y, z);
                    BlockState bs = sl.getBlockState(pos);
                    if (bs.isAir() || tile.ownBlock(pos) || tile.made.contains(pos.asLong()) || QuarryWorld.skipped(sl, pos, bs)) continue;
                    if (keep && QuarryWorld.kept(sl, pos, bs, kept, tile.keepCache)) continue;
                    // under sand or gravel (the area's top layer, or what Clean Cut put back): it stays, so nothing falls; a
                    // stack that fell in goes from the top, so each one has air over it by the time the sweep gets to it
                    if (sl.getBlockState(pos.above()).getBlock() instanceof net.minecraft.world.level.block.FallingBlock) continue;
                    if (QuarryWorld.sealFor(sl, pos, box) != null) continue;
                    if (sl.getServer().isUnderSpawnProtection(sl, pos, as) || QuarryWorld.cancelled(sl, pos, bs, as)) continue;
                    if (cost > 0 && tile.energy.getOPStored() < cost) {
                        tile.flush(sl);
                        return;
                    }
                    BlockPos p = pos.immutable();
                    ItemStack tool = QuarryWorld.tool(sl, m.fortune(), m.silk(), m.shears() && dev.restjack.draconicascension.laserdrill.LaserShears.shearable(bs));
                    List<ItemStack> drops = new ArrayList<>(QuarryWorld.drops(sl, p, bs, as, tool));
                    tile.mining.breakFx(sl, 0, p, bs);
                    sl.removeBlock(p, false);
                    if (cost > 0) tile.energy.modifyEnergyStored(-cost);
                    tile.mined.set(tile.mined.get() + 1);
                    if (tile.mapMined != null && i >= 0 && i < tile.mapMined.length) {
                        tile.mapMined[i]++;
                        tile.minedDirty = true;
                    }
                    tile.swept++;
                    if (tile.testLog != null) tile.testLog.add(p);
                    if (bs.is(Tags.Blocks.ORES)) tile.notes.tallyOre(bs); // #582
                    for (ItemStack d : drops) {
                        if (d.isEmpty()) continue;
                        if (tile.filterVoids(rules, m, d)) { // #580: Void boxes and Trash
                            tile.tally.voided(d.getCount()); // #582
                            tile.tallyDirty = true;
                            continue;
                        }
                        tile.dropped(m, d);
                    }
                }
        }
        tile.flush(sl);
        tile.setChanged();
    }

    /**
     * #519: mines each plug this job made ({@link QuarryTile#made}) that no water or lava feeds any more (beside or above it,
     * {@link QuarryWorld#fed}): ice frozen inside the pit, or a seal whose liquid went away. A plug still holding back
     * liquid stays: that is the edge seal. Each costs {@code cost} like a mined block; drops go to Output. Only the plugs
     * in {@code only} when given. Returns NO_POWER when the store can't pay (the rest waits), else null.
     */
    @Nullable State clearPlugs(ServerLevel sl, QuarryModules.Active m, FakePlayer as, long cost, @Nullable Part only) {
        if (tile.made.isEmpty()) return null;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        var it = tile.made.iterator();
        while (it.hasNext()) {
            long k = it.nextLong();
            q.set(BlockPos.getX(k), BlockPos.getY(k), BlockPos.getZ(k));
            if (only != null && (q.getX() >> 4 != only.cx() || q.getZ() >> 4 != only.cz())) continue;
            if (!sl.isLoaded(q)) continue;
            BlockState bs = sl.getBlockState(q);
            if (!QuarryWorld.sealBlock(bs) || sl.getServer().isUnderSpawnProtection(sl, q, as) || QuarryWorld.cancelled(sl, q, bs, as)) {
                it.remove(); // gone, or no longer ours to mine
                continue;
            }
            if (QuarryWorld.fed(sl, q)) continue; // the edge seal
            if (cost > 0 && tile.energy.getOPStored() < cost) return State.NO_POWER;
            BlockPos p = q.immutable();
            for (ItemStack d : QuarryWorld.drops(sl, p, bs, as, QuarryWorld.tool(sl, m.fortune(), m.silk(), false))) tile.dropped(m, d);
            tile.mining.breakFx(sl, 0, p, bs); // #526
            sl.removeBlock(p, false);
            if (cost > 0) tile.energy.modifyEnergyStored(-cost);
            it.remove();
            tile.plugsMined++;
            tile.testPlugsMined++;
        }
        tile.testPlugsKept = tile.made.size();
        tile.setChanged();
        return null;
    }

    /**
     * #588 (built in, the owner's pick): the loose items lying in each piece a head works on, inside the frame from the
     * piece's top down, go to Output like mined drops (the Filter's Void rules apply), about once a second. An item
     * still under its pickup delay, or only just dropped ({@link QuarryMath#pickable}), is left, so a player can still
     * throw things in on purpose.
     */
    void pickUp(ServerLevel sl, Plan pl, QuarryModules.Active m) {
        var rules = m.filter() ? tile.filterRules() : null;
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int h = 0; h < tile.heads(); h++) {
            int i = tile.head(h).index;
            if (i < 0 || i >= pl.total() || !seen.add(i)) continue;
            Part part = pl.part(i);
            if (!sl.hasChunk(part.cx(), part.cz())) continue;
            var box = new net.minecraft.world.phys.AABB(part.x0(), Math.max(part.bottom(), sl.getMinY()), part.z0(),
                    part.x1() + 1, Math.min(part.top(), sl.getMaxY()) + 2, part.z1() + 1);
            for (var e : sl.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box,
                    it -> it.isAlive() && QuarryMath.pickable(it.hasPickUpDelay(), it.getAge()))) {
                ItemStack d = e.getItem().copy();
                e.discard();
                if (d.isEmpty()) continue;
                tile.testPickedUp += d.getCount();
                if (tile.filterVoids(rules, m, d)) continue; // #580
                tile.dropped(m, d);
            }
        }
        if (!tile.pending.isEmpty()) tile.flush(sl);
    }

    /** No restore pass: the kept ground and the pass's place go (the last pass's counts stay for the status until a new job). */
    void endRestore() {
        tile.records.clear();
        tile.made.clear(); // #519: the plugs of the job go with it
        tile.restoreIndex = -1;
        Arrays.fill(tile.passPiece, -1);
        Arrays.fill(tile.passY, Integer.MIN_VALUE);
        tile.restoreCopy = null;
        tile.restoreCopyPiece = -1;
        Arrays.fill(tile.headRestore, -1);
        Arrays.fill(tile.headCopy, null);
        Arrays.fill(tile.headCopyPiece, -1);
    }

    /**
     * #517: a head mined the last block of piece {@code i}. Chunk by chunk (with its ground kept), the head now fills the
     * piece back before it takes the next ({@link #restoreHead}); else on as before ({@link QuarryTile#pieceDone}).
     */
    void pieceMined(ServerLevel sl, Part part, QuarryMath.Cursor c, int i, Plan pl, QuarryModules.Active m, int h) {
        if (!tile.extraHeads.isEmpty()) { // #520: a head's strip is done; the piece is done once every head's is
            c.index = i;
            c.top = QuarryMath.Cursor.UNSET;
            tile.stripDone |= 1 << h;
            tile.setChanged();
            if (tile.stripDone != (1 << tile.heads()) - 1) return;
            tile.stripDone = 0;
            c = tile.cursor; // the built-in head carries the piece on (fills it back, or takes the next for them all)
            h = 0;
            c.index = i;
            c.top = QuarryMath.Cursor.UNSET;
        }
        sweep(sl, part, i, pl, m); // #570: what fell in or was left, before the piece is filled back or done
        if (tile.chunkRestore(m) && tile.records.has(i)) {
            // #519: the piece's plugs go before it is filled back (what the store can't pay for stays in the ground)
            clearPlugs(sl, m, tile.asOwner(sl), QuarryMath.cost(tile.tuning(), tile.tier, tile.distance(part)), part);
            // #577: the edge seals left stay known until the piece is filled back (where the water was, they go then)
            c.index = i; // the cursor stepped on (Cursor.nextChunk): it stays on the piece, so its chunk stays held
            c.top = QuarryMath.Cursor.UNSET;
            if (!tile.extraHeads.isEmpty()) tile.mining.stripFillStart(part, i); // #595: each head fills back the strip it mined
            else {
                tile.headRestore[h] = i;
                tile.headRestoreY[h] = Integer.MIN_VALUE;
            }
            tile.setChanged();
            return;
        }
        tile.pieceDone(sl, part, c, i, pl, m);
    }

    /**
     * #517 chunk by chunk: head {@code h} fills back the piece it just mined, layer by layer from the bottom, at its own
     * mining speed and with its own budget, then the piece is done (Mob Guard's torches go on the filled ground) and the
     * head takes the next one. The piece's chunk ticket stays held all the while (the head still points at it).
     */
    State restoreHead(ServerLevel sl, QuarryMath.Tuning u, Plan pl, QuarryModules.Active m, QuarryMath.Cursor c, int h, FakePlayer as, double speed) {
        int i = tile.headRestore[h];
        Part part = pl.part(i);
        int[] cols = tile.records.get(i);
        boolean shared = tile.mining.stripFill();
        if (cols == null) { // nothing kept (the controller moved): on
            if (shared) { // #595: for every head of the piece, once
                for (int g = 0; g < tile.headRestore.length; g++) if (tile.headRestore[g] == i) tile.headRestore[g] = -1;
                c = tile.cursor;
            }
            tile.headRestore[h] = -1;
            tile.pieceDone(sl, part, c, i, pl, m);
            return State.RUNNING;
        }
        Part mine = shared ? tile.headPart(part, h) : part; // #595: its own strip of the piece the heads share
        if (mine == null) mine = part;
        int[] y = {tile.headRestoreY[h]};
        State s = fillStep(sl, u, as, speed, mine, i, cols, h, y);
        tile.headRestoreY[h] = y[0];
        if (s != null) return s;
        if (shared) { // #595: its strip is filled; the piece is done once every head's is
            tile.headRestore[h] = -1;
            tile.headCopy[h] = null;
            tile.headCopyPiece[h] = -1;
            tile.setChanged();
            for (int g = 0; g < tile.heads() && g < tile.headRestore.length; g++)
                if (tile.headRestore[g] == i) {
                    tile.testPiecesRestored[h]++;
                    return State.RESTORING;
                }
            c = tile.cursor; // the last strip: the built-in head carries the piece on
        }
        putWater(sl, part, i, cols); // #577
        tile.made.removeIf(k -> part.cx() == BlockPos.getX(k) >> 4 && part.cz() == BlockPos.getZ(k) >> 4); // the seals that stay
        tile.records.remove(i);
        tile.testPiecesRestored[h]++;
        tile.headRestore[h] = -1;
        tile.headCopy[h] = null;
        tile.headCopyPiece[h] = -1;
        tile.pieceDone(sl, part, c, i, pl, m);
        return State.RUNNING;
    }

    /**
     * The restore pass after the job: the pieces whose ground is still kept (all of them after the job; chunk by chunk,
     * only a piece a removed Extra Head left). #593: each head at work takes its own piece (the lowest one no other head
     * has) and fills it at its own speed with its own budget, so all of them show their swarm and the total is the speed
     * the quarry digs; a head with no piece left waits for the others. A head keeps its piece (and the piece's chunk
     * ticket) until it is filled; a head taken away gives its piece back (only air is filled, so it carries on from the
     * bottom). Out of power: the whole quarry waits; out of blocks, a chunk not loaded or protected: that head waits, the
     * others go on. Null when the pass is done.
     */
    @Nullable State restorePass(ServerLevel sl, QuarryMath.Tuning u, Plan pl, FakePlayer as, double perHead) {
        if (tile.restoreIndex < 0) {
            tile.restoreIndex = 0;
            Arrays.fill(tile.passPiece, -1);
            Arrays.fill(tile.passY, Integer.MIN_VALUE);
            Arrays.fill(tile.budgets, 0);
            tile.setChanged();
        }
        while (tile.restoreIndex < pl.total() && !tile.records.has(tile.restoreIndex)) tile.restoreIndex++;
        int n = Math.min(tile.heads(), tile.passPiece.length);
        for (int h = n; h < tile.passPiece.length; h++) passGive(h); // #554: heads taken away give their piece back
        State out = null;
        long missing = 0;
        for (int h = 0; h < n; h++) {
            if (tile.passPiece[h] >= pl.total() || tile.passPiece[h] >= 0 && !tile.records.has(tile.passPiece[h])) passGive(h);
            if (tile.passPiece[h] < 0 && !passTake(pl, h)) continue; // nothing left for this head: it waits for the others
            int i = tile.passPiece[h];
            Part part = pl.part(i);
            if (tile.onlyJob) tile.setMapState(i, QuarryTile.MAP_WORKING); // #527: the map shows the fill
            int[] y = {tile.passY[h]};
            State s = fillStep(sl, u, as, perHead, part, i, tile.records.get(i), h, y);
            tile.passY[h] = y[0];
            if (s == State.NO_POWER) return s; // the whole quarry waits
            if (s == State.NO_BLOCKS) missing += tile.fillMissing[h]; // #595: what this head waits on
            if (s == null) { // the piece is filled
                putWater(sl, part, i, tile.records.get(i)); // #577
                tile.records.remove(i);
                if (tile.onlyJob) tile.setMapState(i, QuarryTile.MAP_DONE);
                tile.testPiecesRestored[h]++;
                passGive(h);
                s = State.RESTORING;
            }
            if (out == null || s == State.RESTORING) out = s;
        }
        tile.restoreMissing = (int) Math.min(Integer.MAX_VALUE, missing); // #593: the spots all heads wait on
        while (tile.restoreIndex < pl.total() && !tile.records.has(tile.restoreIndex)) tile.restoreIndex++;
        if (out == null && tile.restoreIndex >= pl.total()) return null;
        return out == null ? State.RESTORING : out;
    }

    /** #593: head {@code h} takes the lowest piece whose ground is still kept that no other head fills; false: none left. */
    private boolean passTake(Plan pl, int h) {
        for (int i = Math.max(0, tile.restoreIndex); i < pl.total(); i++) {
            if (!tile.records.has(i)) continue;
            boolean taken = false;
            for (int k = 0; k < tile.passPiece.length && !taken; k++) taken = k != h && tile.passPiece[k] == i;
            if (taken) continue;
            tile.passPiece[h] = i;
            tile.passY[h] = Integer.MIN_VALUE;
            tile.headCopy[h] = null;
            tile.headCopyPiece[h] = -1;
            tile.budgets[h] = 0;
            tile.fillWait[h] = false; // #595
            tile.setChanged();
            return true;
        }
        return false;
    }

    /** #593: head {@code h} has no piece in the pass now (filled, or given back). */
    private void passGive(int h) {
        if (tile.passPiece[h] < 0) return;
        tile.passPiece[h] = -1;
        tile.passY[h] = Integer.MIN_VALUE;
        tile.headCopy[h] = null;
        tile.headCopyPiece[h] = -1;
        tile.setChanged();
    }

    /**
     * One tick of filling a piece back: its air filled by {@link dev.restjack.draconicascension.laserdrill.LaserDrillRestore#fill}
     * (#437) up to the ground kept before mining, from the bottom up, block by block at the speed the quarry digs. #527
     * redesign: the blocks come from the held items and the storage, dirt and stone as fed ({@link #storeFiller}; Creative:
     * none needed); each costs {@code moduleCost.restore} percent of a mined block. When a layer is short of blocks it
     * waits ({@link State#NO_BLOCKS}) and carries on when more arrive. Each block put down shows the head's beam on it
     * and plays its place sound ({@link #fillFx}). It also waits for power, a protected chunk and a chunk that is not
     * loaded. {@code h}: the head (-1: the pass after the job, which uses the built-in head's budget); {@code y}: the
     * layer, kept by the caller. Null when the piece is done.
     */
    private @Nullable State fillStep(ServerLevel sl, QuarryMath.Tuning u, FakePlayer as, double speed, Part part, int piece, int[] cols, int h, int[] y) {
        int b = Math.max(0, h);
        if (h <= 0) { // #593: the Jobs tab names the first head's piece (showChunk, the pass's heads)
            tile.chunkX.set(part.cx());
            tile.chunkZ.set(part.cz());
        }
        if (!sl.hasChunk(part.cx(), part.cz())) return State.LOADING;
        if (QuarryWorld.chunkGuarded(sl, new BlockPos(part.cx() << 4, 0, part.cz() << 4), tile.owner.get(), tile.jobSince())) return State.PROTECTED;
        int minY = sl.getMinY(), maxTop = Integer.MIN_VALUE;
        for (int x = part.x0(); x <= part.x1(); x++)
            for (int z = part.z0(); z <= part.z1(); z++) maxTop = Math.max(maxTop, QuarryRestore.y(cols[QuarryRestore.index(x, z)], minY));
        maxTop = Math.min(maxTop, part.top());
        dev.restjack.draconicascension.laserdrill.SeedTerrain.Copy copy = null;
        if (y[0] == Integer.MIN_VALUE && tile.flatJob()) { // #586: a Flatten's piece lies under the dig: from the lowest floor up
            copy = restoreCopy(sl, part, piece, cols, h);
            y[0] = copy instanceof QuarryFlatten.Level lv ? lv.lowest() + 1 : part.bottom();
        }
        if (y[0] == Integer.MIN_VALUE) y[0] = part.bottom();
        if (y[0] > maxTop) {
            tile.fillWait[b] = false; // #595
            return null;
        }
        if (copy == null) copy = restoreCopy(sl, part, piece, cols, h);
        if (copy == null) return State.LOADING; // the seed copy is being made
        tile.budgets[b] = Math.min(tile.budgets[b] + speed, Math.max(20, speed + 20));
        if (tile.budgets[b] < 20) return tile.fillWait[b] ? State.NO_BLOCKS : State.RESTORING; // #595: still waiting for blocks
        long each = tile.fillCost(u, part);
        if (each > 0 && tile.energy.getOPStored() < each) {
            Arrays.fill(tile.budgets, 0);
            return State.NO_POWER;
        }
        var filler = QuarryMath.creative(tile.tier) ? FREE_FILL : storeFiller(sl);
        var power = new dev.restjack.draconicascension.laserdrill.LaserDrillRestore.Power() {
            @Override
            public boolean can() {
                return each <= 0 || tile.energy.getOPStored() >= each;
            }

            @Override
            public void pay() {
                if (each > 0) tile.energy.modifyEnergyStored(-each);
            }
        };
        var fill = new dev.restjack.draconicascension.laserdrill.LaserRestore.Settings(dev.restjack.draconicascension.laserdrill.LaserRestore.DIRT_STONE);
        var src = new QuarryRestore.Fixed(copy);
        var drillState = dev.restjack.draconicascension.laserdrill.LaserDrills.of(as);
        List<BlockPos> at = new ArrayList<>();
        List<dev.restjack.draconicascension.laserdrill.LaserDrillRestore.Placed> put = new ArrayList<>();
        try {
            for (int layers = 0; layers < QuarryRestore.LAYERS_PER_TICK && y[0] <= maxTop; layers++) {
                int blocks = (int) (tile.budgets[b] / 20);
                if (blocks <= 0) break;
                List<int[]> here = new ArrayList<>();
                for (int x = part.x0(); x <= part.x1(); x++)
                    for (int z = part.z0(); z <= part.z1(); z++)
                        if (QuarryRestore.y(cols[QuarryRestore.index(x, z)], minY) >= y[0]) here.add(new int[]{x, z});
                var d = here.isEmpty() ? dev.restjack.draconicascension.laserdrill.LaserDrillRestore.Done.NONE
                        : dev.restjack.draconicascension.laserdrill.LaserDrillRestore.fill(sl, as, drillState, src, here, y[0], y[0], fill, filler, power,
                        blocks, null, 0, at, put);
                tile.restorePlaced += d.placed();
                if (d.placed() > 0) { // #595: blocks came: no longer waiting
                    tile.fillWait[b] = false;
                    tile.fillMissing[b] = 0;
                }
                tile.budgets[b] = Math.max(0, tile.budgets[b] - d.placed() * 20.0);
                if (d.noPower()) {
                    Arrays.fill(tile.budgets, 0);
                    return State.NO_POWER;
                }
                if (d.placed() >= blocks) break; // the budget ran out in this layer: the rest of it next tick
                if (d.missing() > 0) { // #527 redesign: out of dirt and stone: it waits on this layer for more
                    tile.restoreMissing = d.missing();
                    tile.fillWait[b] = true; // #595
                    tile.fillMissing[b] = d.missing();
                    tile.budgets[b] = 0;
                    sayWhyNoBlocks(sl); // #573: where it looked, or the storage whose side keeps them in
                    return State.NO_BLOCKS;
                }
                tile.restoreMissing = 0;
                whySaid = ""; // #573: a new wait is said again
                y[0]++;
            }
        } finally {
            if (!at.isEmpty()) fillFx(sl, b, at.getLast(), put.getLast().state());
            tile.filled.set(tile.restorePlaced);
            tile.held.set(tile.pending.stream().mapToInt(ItemStack::getCount).sum());
            tile.setChanged();
        }
        if (y[0] <= maxTop) return State.RESTORING;
        tile.fillWait[b] = false; // #595
        return null;
    }

    /**
     * #577: piece {@code piece} is filled back: water sources go back where the world had water when the piece was started
     * ({@link QuarryRestore#waterAt}), from the bottom of each column up, free (no tank or bucket needed). Only into air,
     * or into one of this job's edge seals ({@link QuarryTile#made}), which goes then, so the lake joins up again. Lava is never
     * put back. Skips spawn protection and a seal a claim keeps (the fill already waits on a guarded chunk).
     */
    private void putWater(ServerLevel sl, Part part, int piece, int @Nullable [] cols) {
        int[] wet = tile.records.water(piece);
        if (cols == null || wet == null) return;
        int minY = sl.getMinY();
        FakePlayer as = tile.asOwner(sl);
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int x = part.x0(); x <= part.x1(); x++)
            for (int z = part.z0(); z <= part.z1(); z++) {
                int i = QuarryRestore.index(x, z), g = cols[i], w = wet[i];
                if (w == QuarryRestore.NONE || g == QuarryRestore.NONE) continue;
                int top = Math.min(QuarryRestore.y(w, minY), Math.min(part.top(), sl.getMaxY()));
                for (int y = QuarryRestore.y(g, minY) + 1; y <= top; y++) {
                    if (!QuarryRestore.waterAt(g, w, y, minY)) continue;
                    q.set(x, y, z);
                    BlockState bs = sl.getBlockState(q);
                    boolean seal = tile.made.contains(q.asLong()) && QuarryWorld.sealBlock(bs) && !bs.is(Blocks.OBSIDIAN);
                    if (!bs.isAir() && !seal) continue;
                    if (sl.getServer().isUnderSpawnProtection(sl, q, as) || seal && QuarryWorld.cancelled(sl, q, bs, as)) continue;
                    sl.setBlock(q, water, Block.UPDATE_ALL);
                    tile.testWaterPut++;
                    if (seal) {
                        tile.made.remove(q.asLong());
                        tile.testSealsJoined++;
                    }
                }
            }
        tile.setChanged();
    }

    /**
     * #527 redesign: a block was put back at {@code at}: the head's beam on it for the players near it, and the block's
     * place sound (at the Sound volume); at most once every {@link QuarryFill#FX_GAP} ticks for head {@code h}.
     */
    private void fillFx(ServerLevel sl, int h, BlockPos at, BlockState state) {
        long now = sl.getGameTime();
        int k = Math.min(h, tile.fillFxSent.length - 1);
        if (k < tile.headAt.length) { // #574: the head's swarm works over the block it puts back, as when it mines (headsFx)
            tile.headAt[k] = at.asLong();
            tile.headAtTick[k] = now;
            tile.headState[k] = 0;
            tile.headRestoring[k] = true;
        }
        if (!QuarryFrame.due(now, tile.fillFxSent[k], QuarryFill.FX_GAP)) return;
        tile.fillFxSent[k] = now;
        tile.testFillFx++;
        var sound = state.getSoundType();
        sl.playSound(null, at, sound.getPlaceSound(), SoundSource.BLOCKS, tile.volume((sound.getVolume() + 1.0F) / 4.0F), sound.getPitch() * 0.8F);
        var c = at.getCenter();
        double r = QuarryFrame.FX_RANGE * QuarryFrame.FX_RANGE;
        codechicken.lib.packet.PacketCustom packet = null;
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(c) > r) continue;
            if (packet == null) packet = tile.sendPacketToClient(out -> out.writeLong(at.asLong()), QuarryTile.PKT_FX_PLACE);
            packet.sendToPlayer(p);
        }
    }

    /**
     * #519 Restore only: gives each piece of the job the ground to fill up to, in this order: this quarry's saved ground
     * (the last finished job's, by chunk), else the seed's copy when its #437 check agrees, else level ground (the usual
     * height and top block just outside the area). The restore pass then fills them as after a job. Null when all are
     * done; LOADING while a seed copy is made.
     */
    @Nullable State prepOnly(ServerLevel sl, Plan pl) {
        if (tile.onlyPrep >= pl.total()) return null;
        var src = tile.testSource != null ? tile.testSource : dev.restjack.draconicascension.laserdrill.SeedTerrain.of(sl);
        it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<int[]> saved = savedLast(sl);
        for (; tile.onlyPrep < pl.total(); tile.onlyPrep++) {
            int[] cols = new int[256];
            int from = onlyCols(sl, src, saved, tile.lastGround, pl, pl.part(tile.onlyPrep), cols, tile.records, tile.onlyFrom);
            if (from < 0) return State.LOADING;
            if (from == ONLY_SAVED) tile.testOnlySaved++;
            else if (from == ONLY_SEED) tile.testOnlySeed++;
            else tile.testOnlyLevel++;
            tile.records.put(tile.onlyPrep, cols);
            tile.setChanged();
        }
        // #594: one line a Restore only job, so a short restore can be checked from the server log
        dev.restjack.draconicascension.DraconicAscension.LOG.info("Crystal Quarry at {} {}: Restore only of {} pieces, ground columns: {} saved, {} from the world seed, {} level, {} none; seed check of the ring round the area: {}",
                sl.dimension().identifier(), tile.getBlockPos().toShortString(), pl.total(), tile.onlyFrom[0], tile.onlyFrom[1], tile.onlyFrom[2], tile.onlyFrom[3],
                tile.ringSeed == null ? "not needed" : tile.ringSeed);
        tile.testOnlyFrom = tile.onlyFrom.clone();
        return null;
    }

    /** #594: {@link QuarryTile#lastGround} saved here and now ({@link QuarryTile#lastDim}, {@link QuarryTile#lastAt}). */
    void stampLast() {
        tile.lastDim = tile.getLevel() == null ? null : tile.getLevel().dimension().identifier().toString();
        tile.lastAt = tile.getBlockPos().asLong();
    }

    /**
     * #594: the last job's saved ground by chunk ({@link #savedByChunk}), only when it was saved in this dimension by this
     * controller where it stands now; else none (the seed copy, then level ground, take over).
     */
    it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<int[]> savedLast(ServerLevel sl) {
        if (tile.lastDim != null && (!tile.lastDim.equals(sl.dimension().identifier().toString()) || tile.lastAt != tile.getBlockPos().asLong()))
            return new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
        return savedByChunk(tile.lastSpec, tile.lastGround);
    }

    /** #519: where {@link #onlyCols} took a piece's ground from (-1: the seed copy is still being made). */
    private static final int ONLY_SAVED = 0, ONLY_SEED = 1, ONLY_LEVEL = 2;

    /**
     * #519 Restore only, one piece's ground into {@code cols} (packed with {@code into}'s palette). #594: column by
     * column: from {@code saved} (the saved ground by chunk, its top blocks in {@code savedPal}'s palette) where it has the
     * column and lies above the ground there now (saved ground at or under it puts nothing back: a job that dug a pit
     * that was already there saved the pit's floor), else the seed's copy when its #437 check (#589: or the ring's)
     * agrees, else level ground. #527: also the Jobs tab's cost estimate, so the estimate and the fill agree. Adds the
     * columns to {@code n} (saved, seed, level, none) once the piece is done. Returns the piece's main source
     * ({@link #ONLY_SAVED} when any column is saved, then {@link #ONLY_SEED}, else {@link #ONLY_LEVEL}), or -1 while the
     * seed copy is made.
     */
    int onlyCols(ServerLevel sl, dev.restjack.draconicascension.laserdrill.SeedTerrain.Source src,
                         it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<int[]> saved, QuarryRestore.Records savedPal, Plan pl, Part part, int[] cols,
                         QuarryRestore.Records into, int @Nullable [] n) {
        int minY = sl.getMinY();
        int[] have = saved.get(chunkKey(part.cx(), part.cz()));
        boolean[] open = new boolean[256];
        int fromSaved = 0, fromSeed = 0, fromLevel = 0, none = 0, left = 0;
        for (int x = part.x0(); x <= part.x1(); x++)
            for (int z = part.z0(); z <= part.z1(); z++) {
                int i = QuarryRestore.index(x, z), c = have == null ? QuarryRestore.NONE : have[i];
                if (c != QuarryRestore.NONE) {
                    int g = QuarryRestore.y(c, minY), now = QuarryRestore.groundNow(sl, x, z);
                    if (now == Integer.MIN_VALUE || g > now) {
                        cols[i] = QuarryRestore.pack(g, minY, into.paletteOf(savedPal.id(QuarryRestore.palette(c))));
                        fromSaved++;
                        continue;
                    }
                }
                cols[i] = QuarryRestore.NONE;
                open[i] = true;
                left++;
            }
        if (left > 0 && src.supported() && !src.failed(part.cx(), part.cz())) {
            var v = src.verdict(sl, part.cx(), part.cz());
            var seed = v == null ? null : src.copy(part.cx(), part.cz());
            if (seed == null && !src.failed(part.cx(), part.cz())) return -1;
            if (seed != null && v == dev.restjack.draconicascension.laserdrill.LaserRestore.Verdict.UNSURE) {
                // #589: a dug pit tells the chunk's own check nothing: ask the undug ground round the area instead
                var r = ringVerdict(sl, src, pl);
                if (r == null) return -1;
                v = r;
            }
            if (seed != null && v == dev.restjack.draconicascension.laserdrill.LaserRestore.Verdict.OK)
                for (int x = part.x0(); x <= part.x1(); x++)
                    for (int z = part.z0(); z <= part.z1(); z++) {
                        int i = QuarryRestore.index(x, z), top;
                        if (!open[i] || (top = seed.top(x, z)) == Integer.MIN_VALUE) continue;
                        String id = BuiltInRegistries.BLOCK.getKey(seed.at(x, top, z).getBlock()).toString();
                        cols[i] = QuarryRestore.pack(top, minY, into.paletteOf(id));
                        open[i] = false;
                        left--;
                        fromSeed++;
                    }
        }
        if (left > 0) {
            level(sl, pl);
            int pal = into.paletteOf(tile.levelTop);
            for (int x = part.x0(); x <= part.x1(); x++)
                for (int z = part.z0(); z <= part.z1(); z++) {
                    int i = QuarryRestore.index(x, z);
                    if (!open[i]) continue;
                    cols[i] = QuarryRestore.pack(tile.levelY, minY, pal);
                    if (cols[i] == QuarryRestore.NONE) none++;
                    else fromLevel++;
                }
        }
        if (n != null) {
            n[0] += fromSaved;
            n[1] += fromSeed;
            n[2] += fromLevel;
            n[3] += none;
        }
        return fromSaved > 0 ? ONLY_SAVED : fromSeed > 0 ? ONLY_SEED : ONLY_LEVEL;
    }

    /**
     * #589: the seed check of the area against the ring of undug columns just outside it
     * ({@link QuarryRestore#ringColumns}), once a job; null while the ring's seed copies are made.
     */
    private dev.restjack.draconicascension.laserdrill.LaserRestore.@Nullable Verdict ringVerdict(ServerLevel sl,
            dev.restjack.draconicascension.laserdrill.SeedTerrain.Source src, Plan pl) {
        if (tile.ringSeed != null) return tile.ringSeed;
        int[] b = tile.liquids.areaBox(pl);
        List<int[]> cols = QuarryRestore.ringColumns(b[0], b[2], b[3], b[5], QuarryRestore.RING_CHUNKS);
        boolean waiting = false;
        java.util.Set<Long> asked = new java.util.HashSet<>();
        for (int[] c : cols) {
            int cx = c[0] >> 4, cz = c[1] >> 4;
            if (!asked.add(chunkKey(cx, cz)) || !sl.hasChunk(cx, cz)) continue;
            if (src.copy(cx, cz) == null && !src.failed(cx, cz)) waiting = true; // asking starts it
        }
        if (waiting) return null;
        tile.ringSeed = dev.restjack.draconicascension.laserdrill.SeedTerrain.check(sl, (x, z) -> src.copy(x >> 4, z >> 4), cols);
        tile.testRingSeed = tile.ringSeed;
        return tile.ringSeed;
    }

    private static long chunkKey(int cx, int cz) {
        return (long) cx << 32 | (cz & 0xFFFFFFFFL);
    }

    /**
     * #519: a job's saved ground by chunk (a chunk's columns, from each of its pieces): the last finished job's
     * ({@link QuarryTile#lastSpec}, {@link QuarryTile#lastGround}); #527 also a stopped job's own.
     */
    it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<int[]> savedByChunk(@Nullable Spec spec, QuarryRestore.Records ground) {
        var out = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<int[]>();
        Plan last = spec == null || ground.isEmpty() ? null : tile.planOf(spec);
        if (last == null) return out;
        for (int k = 0; k < last.total(); k++) {
            int[] cols = ground.get(k);
            if (cols == null) continue;
            Part p = last.part(k);
            int[] all = out.computeIfAbsent(chunkKey(p.cx(), p.cz()), c -> new int[256]);
            for (int x = p.x0(); x <= p.x1(); x++) // #594: only the columns that job's piece really covers
                for (int z = p.z0(); z <= p.z1(); z++) {
                    int i = QuarryRestore.index(x, z);
                    if (cols[i] != QuarryRestore.NONE) all[i] = cols[i];
                }
        }
        return out;
    }

    /**
     * #519: level ground for Restore only, worked out once a job: the most common ground height on the ring of columns
     * just outside the area, and the most common top block there; with none loaded, one below the controller and grass.
     */
    void level(ServerLevel sl, Plan pl) {
        if (tile.levelTop != null) return;
        int[] b = tile.liquids.areaBox(pl);
        Map<Integer, Integer> heights = new java.util.HashMap<>();
        Map<String, Integer> tops = new java.util.HashMap<>();
        List<int[]> ring = new ArrayList<>();
        for (int x = b[0] - 1; x <= b[3] + 1; x++) {
            ring.add(new int[]{x, b[2] - 1});
            ring.add(new int[]{x, b[5] + 1});
        }
        for (int z = b[2]; z <= b[5]; z++) {
            ring.add(new int[]{b[0] - 1, z});
            ring.add(new int[]{b[3] + 1, z});
        }
        List<int[]> seen = new ArrayList<>();
        for (int[] c : ring) {
            if (!sl.isLoaded(new BlockPos(c[0], tile.getBlockPos().getY(), c[1])) || tile.ownBlock(new BlockPos(c[0], tile.getBlockPos().getY(), c[1]))) continue;
            int g = QuarryRestore.groundNow(sl, c[0], c[1]);
            if (g == Integer.MIN_VALUE) continue;
            heights.merge(g, 1, Integer::sum);
            seen.add(new int[]{c[0], g, c[1]});
        }
        if (heights.isEmpty()) {
            tile.levelY = tile.getBlockPos().getY() - 1;
            tile.levelTop = "minecraft:grass_block";
            return;
        }
        tile.levelY = heights.entrySet().stream().max(Map.Entry.<Integer, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey())).get().getKey();
        for (int[] c : seen)
            if (c[1] == tile.levelY) tops.merge(BuiltInRegistries.BLOCK.getKey(sl.getBlockState(new BlockPos(c[0], c[1], c[2])).getBlock()).toString(), 1, Integer::sum);
        tile.levelTop = tops.entrySet().stream().max(Map.Entry.<String, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey())).map(Map.Entry::getKey)
                .orElse("minecraft:grass_block");
    }

    /** #586: the Flatten fill cap on this block. */
    int flatCap() {
        return tile.testFlatCap >= 0 ? tile.testFlatCap : QuarryFlatten.CAP;
    }

    /**
     * #586: a Flatten piece's kept columns, before any of it is mined: every column at the level, with the top it gets
     * ({@link QuarryFlatten#top}, from its top now). No water is kept (none goes back over a flat site).
     */
    void recordLevel(ServerLevel sl, Part part, int i) {
        tile.records.record(sl, part, i);
        int[] was = tile.records.get(i), cols = new int[256];
        int minY = sl.getMinY(), lv = QuarryMath.flatY(tile.job, tile.getBlockPos().getY(), minY, sl.getMaxY());
        for (int x = part.x0(); x <= part.x1(); x++)
            for (int z = part.z0(); z <= part.z1(); z++) {
                int k = QuarryRestore.index(x, z), c = was == null ? QuarryRestore.NONE : was[k];
                String top = QuarryFlatten.top(c == QuarryRestore.NONE ? "minecraft:grass_block" : tile.records.id(QuarryRestore.palette(c)));
                cols[k] = QuarryRestore.pack(lv, minY, tile.records.paletteOf(top));
            }
        tile.records.remove(i);
        tile.records.put(i, cols);
        tile.setChanged();
    }

    /**
     * #586: what a Flatten piece is filled to ({@link QuarryFlatten.Level}): each column's floor read now (the dig is
     * done above the level, nothing under it has changed), the kept top on it; the columns deeper than the cap are
     * counted ({@link QuarryTile#flatDeep}).
     */
    private QuarryFlatten.Level flatLevel(ServerLevel sl, Part part, int[] cols) {
        int minY = sl.getMinY(), lv = QuarryMath.flatY(tile.job, tile.getBlockPos().getY(), minY, sl.getMaxY()), cap = flatCap();
        int[] floors = new int[256];
        Arrays.fill(floors, lv);
        BlockState[] tops = new BlockState[256];
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int x = part.x0(); x <= part.x1(); x++)
            for (int z = part.z0(); z <= part.z1(); z++) {
                int k = QuarryRestore.index(x, z), fx = x, fz = z;
                floors[k] = QuarryFlatten.floor(lv, cap, y -> y < minY || !sl.getBlockState(q.set(fx, y, fz)).isAir());
                tops[k] = tile.records.block(QuarryRestore.palette(cols[k]));
            }
        QuarryFlatten.Level l = QuarryFlatten.Level.of(lv, floors, tops);
        tile.flatDeep += l.deep(256);
        tile.testFlatDeep = tile.flatDeep;
        tile.setChanged();
        return l;
    }

    /** #586 fix: the Setup Flatten estimate is read again at most once every this many ticks for the same outline. */
    static final int FLAT_EST_TICKS = 100;

    /**
     * #586 fix: the Setup page's Flatten estimate for spec {@code s}, from the ground: for each column of a loaded piece,
     * the blocks the quarry mines from above the level up to the heightmap's top (not what it steps over: air, liquid, unbreakable, block entities), and the fill from
     * its floor ({@link QuarryFlatten#floor}, the cap as the job's) up to the level at the Restore's per-block cost; a
     * piece whose chunk is not loaded counts as solid to the sky. Null when {@code s} is not a Flatten. Kept for
     * {@link #FLAT_EST_TICKS} while the outline is the same.
     */
    QuarryFlatten.@Nullable Estimate flatEstimate(ServerLevel sl, Spec s) {
        if (s == null || s.mode() != QuarryMath.FLAT) return null;
        Plan pl = tile.planOf(s);
        if (pl == null) return null;
        int[] b = pl.bounds();
        long now = sl.getGameTime();
        if (tile.flatEst != null && Arrays.equals(b, tile.flatEstBounds) && now >= tile.flatEstAt && now - tile.flatEstAt < FLAT_EST_TICKS) return tile.flatEst;
        QuarryMath.Tuning u = tile.tuning();
        int minY = sl.getMinY(), maxY = sl.getMaxY(), lv = QuarryMath.flatY(s, tile.getBlockPos().getY(), minY, maxY), cap = flatCap();
        QuarryFlatten.Tally t = new QuarryFlatten.Tally();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int i = 0; i < pl.total(); i++) {
            Part part = pl.part(i);
            long cost = QuarryMath.cost(u, tile.tier, tile.distance(part)), fill = tile.fillCost(u, part);
            if (!sl.hasChunk(part.cx(), part.cz())) {
                t.unloaded(part.cells(), lv, maxY, cost);
                continue;
            }
            for (int x = part.x0(); x <= part.x1(); x++)
                for (int z = part.z0(); z <= part.z1(); z++) {
                    int fx = x, fz = z, top = Math.min(maxY, sl.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1);
                    long cut = QuarryFlatten.cut(lv, top, y -> !QuarryWorld.skipped(sl, q.set(fx, y, fz), sl.getBlockState(q))); // as the dig steps over
                    int floor = QuarryFlatten.floor(lv, cap, y -> y < minY || !sl.getBlockState(q.set(fx, y, fz)).isAir());
                    t.column(cut, floor, lv, cost, fill);
                }
        }
        tile.flatEst = t.done();
        tile.flatEstBounds = b;
        tile.flatEstAt = now;
        return tile.flatEst;
    }

    /**
     * What a piece is filled from: the seed's copy of its chunk when its top agrees with the ground kept before mining
     * ({@link QuarryRestore#verdict}); otherwise (the seed can't be asked, the copy failed, or they don't agree) the plain
     * shape of the kept ground. Cached per head ({@code h}; -1 the pass after the job). Null while the seed copy is made.
     */
    private dev.restjack.draconicascension.laserdrill.SeedTerrain.@Nullable Copy restoreCopy(ServerLevel sl, Part part, int piece, int[] cols, int h) {
        if (h < 0 ? tile.restoreCopy != null && tile.restoreCopyPiece == piece : tile.headCopy[h] != null && tile.headCopyPiece[h] == piece)
            return h < 0 ? tile.restoreCopy : tile.headCopy[h];
        var src = tile.testSource != null ? tile.testSource : dev.restjack.draconicascension.laserdrill.SeedTerrain.of(sl);
        int minY = sl.getMinY();
        dev.restjack.draconicascension.laserdrill.SeedTerrain.Copy shape = new QuarryRestore.Shape(cols, tile.records, minY), use = shape;
        if (tile.flatJob()) use = flatLevel(sl, part, cols); // #586: up to the level from each column's floor
        else if (tile.restoreSettings().solid()) { // #527 Fill with Dirt and stone: every gap up to the ground, grass on top (no seed)
            use = new QuarryFill.Picked(cols, minY, Blocks.GRASS_BLOCK.defaultBlockState());
            tile.testFillSolid++;
        } else if (src.supported() && !src.failed(part.cx(), part.cz())) {
            var seed = src.copy(part.cx(), part.cz());
            if (seed == null) {
                if (!src.failed(part.cx(), part.cz())) return null;
            } else {
                int[] kept = new int[part.cells()], tops = new int[part.cells()];
                int k = 0;
                for (int x = part.x0(); x <= part.x1(); x++)
                    for (int z = part.z0(); z <= part.z1(); z++, k++) {
                        kept[k] = QuarryRestore.y(cols[QuarryRestore.index(x, z)], minY);
                        tops[k] = seed.top(x, z);
                    }
                if (QuarryRestore.verdict(kept, tops) == dev.restjack.draconicascension.laserdrill.LaserRestore.Verdict.OK) use = seed;
            }
        }
        if (use == shape) tile.testRestoreShape++;
        else if (!(use instanceof QuarryFill.Picked) && !(use instanceof QuarryFlatten.Level)) tile.testRestoreSeed++;
        if (h < 0) {
            tile.restoreCopy = use;
            tile.restoreCopyPiece = piece;
        } else {
            tile.headCopy[h] = use;
            tile.headCopyPiece[h] = piece;
        }
        return use;
    }

    /** Creative: every item there, none taken. */
    private static final dev.restjack.draconicascension.laserdrill.LaserDrillRestore.Filler FREE_FILL =
            new dev.restjack.draconicascension.laserdrill.LaserDrillRestore.Filler() {
                @Override
                public net.minecraft.world.item.@Nullable Item take(List<net.minecraft.world.item.Item> items) {
                    return items.isEmpty() ? Items.AIR : items.getFirst();
                }

                @Override
                public void giveBack(net.minecraft.world.item.Item item) {}
            };

    static String idOf(net.minecraft.world.item.Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    /**
     * The restore pass's items (#527 redesign): from what it holds (mined, not yet sent out), then the storage touching
     * the casings in any mode but Off (where the mined blocks go anyway). A spot takes its own item, then the rest of
     * its kind, then the other kind ({@link QuarryFill#order}): dirt only fills with dirt, stone only with stone, both
     * give dirt on top and stone below. Cobblestone goes down as stone, cobbled deepslate as deepslate
     * ({@link QuarryFill#standIn}).
     */
    private dev.restjack.draconicascension.laserdrill.LaserDrillRestore.Filler storeFiller(ServerLevel sl) {
        return new dev.restjack.draconicascension.laserdrill.LaserDrillRestore.Filler() {
            @Override
            public net.minecraft.world.item.@Nullable Item take(List<net.minecraft.world.item.Item> items) {
                List<String> asked = new ArrayList<>(items.size());
                for (var item : items) asked.add(idOf(item));
                for (String id : QuarryFill.order(asked)) {
                    net.minecraft.world.item.Item item = BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(id));
                    if (item != Items.AIR && takeOne(sl, item)) return item;
                }
                return null;
            }

            @Override
            public void giveBack(net.minecraft.world.item.Item item) {
                tile.pending.add(new ItemStack(item));
            }

            @Override
            public @Nullable BlockState standIn(net.minecraft.world.item.Item item, BlockState wanted) {
                String id = QuarryFill.standIn(idOf(item), BuiltInRegistries.BLOCK.getKey(wanted.getBlock()).toString());
                if (id == null) return null;
                net.minecraft.world.level.block.Block b = BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse(id));
                return b == Blocks.AIR ? null : b.defaultBlockState();
            }
        };
    }

    /** Takes one {@code item}: from the held items, else the storage in any mode but Off. */
    private boolean takeOne(ServerLevel sl, net.minecraft.world.item.Item item) {
        for (int i = 0; i < tile.pending.size(); i++) {
            ItemStack s = tile.pending.get(i);
            if (!s.is(item)) continue;
            s.shrink(1);
            if (s.isEmpty()) tile.pending.remove(i);
            return true;
        }
        for (var o : tile.outputs()) {
            if (!sl.isLoaded(o.getKey()) || tile.sideMode(sl, o.getKey()) == SideControl.Mode.OFF) continue;
            ResourceHandler<ItemResource> h = sl.getCapability(Capabilities.Item.BLOCK, o.getKey(), o.getValue());
            if (h == null) continue;
            ResourceStack<ItemResource> got = ResourceHandlerUtil.extractFirst(h, r -> r.is(item), 1, null);
            if (got != null && got.amount() > 0) {
                tile.testFromStorage++;
                return true;
            }
        }
        ResourceHandler<ItemResource> rift = tile.riftTarget(sl); // #573: the Rift Output's channel, where the mined blocks went
        if (rift != null) {
            ResourceStack<ItemResource> got = ResourceHandlerUtil.extractFirst(rift, r -> r.is(item), 1, null);
            if (got != null && got.amount() > 0) {
                tile.testFromStorage++;
                return true;
            }
        }
        return false;
    }

    /** #573: the last wait message said (so it is set once, not every tick). */
    private String whySaid = "";

    /**
     * #573: the fill waits for dirt and stone: say why on the status line. A storage touching a casing that holds some
     * but whose side gives nothing out (a Team or Personal Rift Vault's sides are In at first) is named with that side
     * and how to change it; otherwise where it looked (held items, the storage next to the casings, the Rift Output's
     * vault) and which blocks count. Said again only when the reason changes.
     */
    private void sayWhyNoBlocks(ServerLevel sl) {
        Component c = whyNoBlocks(sl);
        String key = c.getString();
        if (key.equals(whySaid)) return;
        whySaid = key;
        tile.setStatus(c, false);
    }

    Component whyNoBlocks(ServerLevel sl) {
        for (var o : tile.outputs()) {
            if (!sl.isLoaded(o.getKey()) || tile.sideMode(sl, o.getKey()) == SideControl.Mode.OFF) continue;
            // #677: a vault's In side shows its items only to a machine of someone who may use the vault
            ResourceHandler<ItemResource> h = sl.getBlockEntity(o.getKey()) instanceof dev.restjack.draconicascension.vault.VaultTile v
                    ? v.readerFor(tile.owner.get(), o.getValue()) : sl.getCapability(Capabilities.Item.BLOCK, o.getKey(), o.getValue());
            if (h == null) continue;
            int size = Math.min(h.size(), QuarryTile.FILL_SLOTS);
            for (int i = 0; i < size; i++) {
                ItemResource r = h.getResource(i);
                if (r.isEmpty() || h.getAmountAsLong(i) <= 0 || QuarryRestoreSettings.haveGroup(idOf(r.getItem())) < 0) continue;
                int got;
                try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                    got = h.extract(i, r, 1, tx); // only a look: not committed
                }
                if (got > 0) break; // it gives them out (another reason, e.g. its own filter): look on
                return Component.translatable("msg.draconicascension.quarry.restore.locked", sl.getBlockState(o.getKey()).getBlock().getName(),
                        Component.translatable("ui.draconicascension.sides.face." + o.getValue().getName()));
            }
        }
        Component where = tile.riftTarget(sl) != null ? Component.translatable("msg.draconicascension.quarry.restore.looked.rift")
                : Component.translatable("msg.draconicascension.quarry.restore.looked.store");
        return Component.translatable("msg.draconicascension.quarry.restore.looked", where);
    }

    /** How many of {@code item} the storage touching the casings holds, in the places whose mode passes {@code use}. */
    long countIn(ServerLevel sl, net.minecraft.world.item.Item item, java.util.function.Predicate<SideControl.Mode> use) {
        long n = 0;
        for (var o : tile.outputs()) {
            if (!sl.isLoaded(o.getKey()) || !use.test(tile.sideMode(sl, o.getKey()))) continue;
            ResourceHandler<ItemResource> h = sl.getCapability(Capabilities.Item.BLOCK, o.getKey(), o.getValue());
            if (h == null) continue;
            int size = Math.min(h.size(), QuarryTile.FILL_SLOTS);
            for (int i = 0; i < size; i++) if (h.getResource(i).is(item)) n += h.getAmountAsLong(i);
        }
        return n;
    }
}
