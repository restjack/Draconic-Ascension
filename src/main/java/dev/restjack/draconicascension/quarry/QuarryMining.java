package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static dev.restjack.draconicascension.quarry.QuarryMath.Part;
import static dev.restjack.draconicascension.quarry.QuarryMath.Plan;
import static dev.restjack.draconicascension.quarry.QuarryMath.State;

/**
 * A Crystal Quarry's mining step (#638: moved out of {@link QuarryTile}): each tick's work for every head, one head
 * mining its blocks (with the liquid, structure and edge checks before each), the ore and break effects, and how the
 * heads claim, share and follow the job's pieces.
 */
final class QuarryMining {
    private final QuarryTile tile;

    QuarryMining(QuarryTile tile) {
        this.tile = tile;
    }

    /** An ore was mined at {@code at}: a flash for the players near it, at most one every {@link QuarryFrame#ORE_GAP} ticks. */
    private void oreFx(ServerLevel sl, BlockPos at) {
        tile.testOres++;
        long now = sl.getGameTime();
        if (!QuarryFrame.due(now, tile.oreSent, QuarryFrame.ORE_GAP)) return;
        tile.oreSent = now;
        tile.testOreFx++;
        var c = at.getCenter();
        double r = QuarryFrame.FX_RANGE * QuarryFrame.FX_RANGE;
        codechicken.lib.packet.PacketCustom packet = null;
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(c) > r) continue;
            if (packet == null) packet = tile.sendPacketToClient(out -> out.writeLong(at.asLong()), QuarryTile.PKT_FX_ORE);
            packet.sendToPlayer(p);
        }
    }

    /**
     * #526: head {@code h} mines {@code state} at {@code at}: it is that head's block now ({@link QuarryTile#headsFx}), and the
     * players near hear its own break sound and see its break effect (the client plays both at the quarry's Sound
     * volume), at most once every {@link QuarryFrame#BREAK_GAP} ticks a head.
     */
    void breakFx(ServerLevel sl, int h, BlockPos at, BlockState state) {
        long now = sl.getGameTime();
        int k = Math.max(0, Math.min(h, tile.headAt.length - 1));
        tile.headAt[k] = at.asLong();
        tile.headAtTick[k] = now;
        tile.headState[k] = Block.getId(state);
        tile.headRestoring[k] = false; // #574
        // #557: a head at work gets its break effect in its heads update ({@link QuarryTile#headsFx}), on the block its beams aim at
        if (tile.jobOn.get() && k < tile.heads()) return;
        if (!QuarryFrame.due(now, tile.breakSent[k], QuarryFrame.BREAK_GAP)) return;
        tile.breakSent[k] = now;
        tile.testBreakFx++;
        var c = at.getCenter();
        double r = QuarryFrame.BREAK_RANGE * QuarryFrame.BREAK_RANGE;
        int id = Block.getId(state);
        codechicken.lib.packet.PacketCustom packet = null;
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(c) > r) continue;
            if (packet == null) packet = tile.sendPacketToClient(out -> out.writeLong(at.asLong()).writeInt(id), QuarryTile.PKT_FX_BREAK);
            packet.sendToPlayer(p);
        }
    }

    State work(ServerLevel sl, QuarryMath.Tuning u) {
        if (!tile.formed.get()) return State.NOT_FORMED;
        if (!tile.pending.isEmpty() && sl.getGameTime() % 10 == 0) tile.flush(sl);
        if (!tile.featureOn()) return State.FEATURE_OFF;
        Plan pl = tile.plan();
        if (!tile.jobOn.get() || pl == null) return tile.finished.get() ? State.FINISHED : State.IDLE;
        showChunk(pl); // #528: also while stopped or waiting, so a reloaded job names its chunk (it was 0, 0 until it mined)
        if (!tile.running.get()) return State.STOPPED;
        if (!tile.redstoneRuns() || tile.weavePause() > 0) return State.REDSTONE; // #515: paused, the job kept; the mined chunk lets go (tickets); #669: or by the Weave
        boolean online = tile.ownerOnline(sl);
        if (u.onlyOwnerOnline() && !online) {
            QuarryTickets.sleep(sl, tile.getBlockPos(), tile.owner.get());
            return State.OWNER_AWAY;
        }
        if (tile.forgotten(online, u)) {
            QuarryTickets.sleep(sl, tile.getBlockPos(), tile.owner.get());
            return State.FORGOTTEN;
        }
        QuarryTickets.awake(tile.getBlockPos(), tile.owner.get());
        if (!tile.pending.isEmpty() && !tile.flush(sl) && !tile.filling()) { // #527: a fill uses the held items first, so it never waits for room
            Arrays.fill(tile.budgets, 0);
            return State.OUTPUT_FULL;
        }
        QuarryModules.Active m = tile.activeModules();
        if (tile.jobDrain() && !m.liquidVoid()) { // #516: Liquid Void taken out or switched off: Drain only stops rather than dig
            tile.running.set(false);
            tile.reply("drain_needs_void");
            tile.setChanged();
            return State.STOPPED;
        }
        syncHeads(pl, m);
        FakePlayer as = tile.asOwner(sl);
        // #572: the heads share the quarry's speed, each one past the first adding extraHeadPercent of it
        double speed = QuarryMath.perHead(QuarryMath.speed(u, tile.tier) * QuarryModules.speedFactor(tile.effects(), m), tile.heads(), tile.extraHeadPercent());
        speed *= tile.throttleFactor(sl, speed); // #520 options 5 and 6: Auto-throttle and the Power cap slow it, never speed it up
        if (tile.allDone(pl)) {
            if (tile.onlyJob && tile.restoreWanted(m)) { // #519: Restore only: each piece's shape first
                State w = tile.pass.prepOnly(sl, pl);
                if (w != null) return w;
            }
            long plugCost = QuarryMath.cost(u, tile.tier, 0);
            if (tile.pass.clearPlugs(sl, m, as, plugCost, null) != null) {
                Arrays.fill(tile.budgets, 0);
                return State.NO_POWER;
            }
            if (tile.restoreWanted(m)) {
                if (!tile.records.isEmpty()) { // #511 follow-up: the restore pass (#517: what As it digs left), then the end
                    // #593: each head fills its own piece at its own speed, so the total is the speed the quarry digs
                    State r = tile.pass.restorePass(sl, u, pl, as, speed);
                    if (r != null) return r;
                }
                if (tile.flatJob()) tile.ok(tile.flatDeep > 0 ? "flatten.done.deep" : "flatten.done", NumberFormat.full(tile.mined.get()), NumberFormat.full(tile.restorePlaced),
                        NumberFormat.full(tile.flatDeep), tile.pass.flatCap()); // #586
                else if (tile.restorePlaced > 0) tile.ok("restore.done", NumberFormat.full(tile.restorePlaced));
            }
            if (tile.flatJob()) {} // #586: its own end message above
            else if (tile.restorePlaced == 0 && (tile.plugsMined > 0 || !tile.made.isEmpty()))
                tile.ok("plugs", NumberFormat.full(tile.plugsMined), NumberFormat.full(tile.made.size())); // #519: the rule, said once
            else if (tile.restorePlaced == 0 && tile.swept > 0) tile.ok("swept", NumberFormat.full(tile.swept)); // #570
            return tile.finish(sl);
        }
        if (!tile.onlyJob && tile.pending.isEmpty() && Math.floorMod(sl.getGameTime() + tile.getBlockPos().asLong(), QuarryMath.PICKUP_TICKS) == 0)
            tile.pass.pickUp(sl, pl, m); // #588
        int percent = QuarryModules.percent(tile.moduleCosts(), m);
        State out = null;
        boolean shown = false, shared = stripFill(); // #595: the heads fill the piece they shared, each its strip
        long missing = 0;
        boolean noBlocks = false;
        for (int h = 0; h < tile.heads(); h++) {
            QuarryMath.Cursor c = tile.head(h);
            if (c.index >= pl.total()) continue;
            if (shared && stripFillWait(h)) continue; // #595: its strip is filled: it waits for the others, says nothing
            if (!shown) { // the Jobs tab shows the first head at work
                Part p = pl.part(c.index);
                tile.chunkX.set(p.cx());
                tile.chunkZ.set(p.cz());
                shown = true;
            }
            State s = mineHead(sl, u, pl, m, c, h, as, speed, percent);
            if (s == State.NO_POWER || s == State.OUTPUT_FULL) return s; // the whole quarry waits
            if (shared && s == State.NO_BLOCKS) { // #595: that head waits for blocks, the others go on
                missing += tile.fillMissing[h];
                noBlocks = true;
            }
            if (shared) { // #595: a head putting land back wins, as in the pass after the job
                if (out == null || s == State.RESTORING || out != State.RESTORING && (s == State.RUNNING || s == State.LOADING && out != State.RUNNING)) out = s;
            } else if (out == null || s == State.RUNNING || s == State.LOADING && out != State.RUNNING) out = s;
        }
        if (noBlocks) tile.restoreMissing = (int) Math.min(Integer.MAX_VALUE, missing); // #595: the spots all heads wait on
        return out == null ? State.RUNNING : out;
    }

    /**
     * #528: the chunk the Jobs tab and the status line name: the first head's piece that is not done. Not saved: worked
     * out again from the job after loading; after the job, the restore pass's piece ({@link QuarryRestorePass#fillStep} names it while it works).
     */
    private void showChunk(Plan pl) {
        for (int h = 0; h < tile.heads(); h++) {
            QuarryMath.Cursor c = tile.head(h);
            if (c.index < 0 || c.index >= pl.total()) continue;
            Part p = pl.part(c.index);
            if (tile.chunkX.get() != p.cx()) tile.chunkX.set(p.cx());
            if (tile.chunkZ.get() != p.cz()) tile.chunkZ.set(p.cz());
            return;
        }
        if (tile.restoreIndex < 0) return;
        for (int h = 0; h < tile.heads(); h++) { // the restore pass after the job: the first head's piece (#593)
            int i = tile.passPiece[h];
            if (i < 0 || i >= pl.total()) continue;
            Part p = pl.part(i);
            if (tile.chunkX.get() != p.cx()) tile.chunkX.set(p.cx());
            if (tile.chunkZ.get() != p.cz()) tile.chunkZ.set(p.cz());
            return;
        }
    }

    /**
     * One head's work this tick on its piece: the piece's top found (with the Ore Scanner, its ores counted first and a
     * piece with none skipped), then blocks mined top down while its budget lasts. Part 4b: Clean Cut,
     * Auto-Smelt, Lava to Power, Rift Output (in {@link QuarryTile#flush}). #516: before a layer is mined, its liquid pass
     * ({@link QuarryTile#liquidPass}) makes the water and lava in it and in the layer above solid (or pumps it away), so nothing
     * pours into the pit; liquid met later (it flowed in from outside the area) is handled the same way where the head
     * reaches it. Drain only: the pass is all it does, each layer is then skipped whole.
     */
    private State mineHead(ServerLevel sl, QuarryMath.Tuning u, Plan pl, QuarryModules.Active m, QuarryMath.Cursor c, int h, FakePlayer as,
                           double speed, int percent) {
        if (tile.headRestore[h] >= 0) // #517: chunk by chunk, the piece it mined first (#595: shared, its own strip at its own speed)
            return tile.pass.restoreHead(sl, u, pl, m, c, h, as, speed);
        if (stripFillWait(h) || (tile.stripDone & 1 << h) != 0) return State.RUNNING; // #520: waits for the others
        int i = c.index;
        Part part = pl.part(i);
        Part strip = tile.headPart(part, h); // #520: its own strip of the piece the heads share
        if (strip == null) { // the piece is too narrow for this head: it waits for the next one
            tile.pass.pieceMined(sl, part, c, i, pl, m, h);
            return State.RUNNING;
        }
        c.shape(strip);
        int cx = part.cx(), cz = part.cz();
        if (!sl.hasChunk(cx, cz)) return State.LOADING;
        int bottom = part.bottom();
        if (!c.started()) {
            int top = QuarryTile.top(sl, strip);
            // part 4b: the pre-pass; #540: not in a Tunnel, whose pieces must all be dug for its floor and lights
            // #586: nor in a Flatten, whose pieces are all filled
            if (m.has(QuarryModules.Kind.ORE_SCANNER) && tile.mapOres(i) < 0 && tile.jobMode.get() != QuarryMath.TUNNEL && tile.jobMode.get() != QuarryMath.FLAT) {
                int ores = QuarryWorld.ores(sl, part, QuarryTile.top(sl, part));
                tile.setMapOres(i, ores);
                tile.testScanned++;
                if (ores == 0) {
                    tile.setMapState(i, QuarryTile.MAP_SKIPPED);
                    if (tile.extraHeads.isEmpty()) {
                        c.nextChunk();
                        claim(c, pl);
                    } else { // #520: the whole piece is skipped, for every head
                        tile.cursor.nextChunk();
                        claim(tile.cursor, pl);
                        followShared();
                    }
                    return State.RUNNING;
                }
            }
            if (tile.flatJob() && !tile.records.has(i)) tile.pass.recordLevel(sl, part, i); // #586: kept even when nothing is above the level
            if (!c.begin(top, bottom)) { // nothing above the floor: on to the next chunk
                tile.pass.pieceMined(sl, part, c, i, pl, m, h);
                return State.RUNNING;
            }
            // #511 follow-up: the ground before any of it is mined, for the restore pass (a piece given back keeps its first)
            // #519: kept for every dig of a Box or Lane, so Restore now can fill it back later
            if ((tile.restoreWanted(m) || tile.keepsGround()) && !tile.records.has(i)) tile.records.record(sl, part, i);
            tile.setMapState(i, QuarryTile.MAP_WORKING);
        }
        tile.budgets[h] = Math.min(tile.budgets[h] + speed, Math.max(20, speed + 20));
        if (tile.budgets[h] < 20) return State.RUNNING;
        BlockPos at = new BlockPos(cx << 4, 0, cz << 4);
        if (QuarryWorld.chunkGuarded(sl, at, tile.owner.get(), tile.jobSince())) return State.PROTECTED;
        long cost = QuarryModules.withPercent(QuarryMath.cost(u, tile.tier, tile.distance(part)), percent);
        boolean lavaPower = m.has(QuarryModules.Kind.LAVA_POWER), cleanCut = m.has(QuarryModules.Kind.CLEAN_CUT);
        int[] box = tile.liquids.areaBox(pl); // #516: always, for the liquid seal at the edge (#530: and the top under sand or gravel)
        // #519: the seal also goes against liquid in the area's pieces not mined yet, so none runs into this pit; those
        // inner seals are mined at the end once nothing feeds them (clearPlugs); #520: and against liquid in another
        // head's strip of this piece, which that head has not reached yet
        int[] pieceBox = {strip.x0(), box[1], strip.z0(), strip.x1(), box[4], strip.z1()};
        boolean drain = tile.jobDrain(), keep = tile.keepFinds.get();
        List<net.minecraft.world.level.levelgen.structure.BoundingBox> kept = tile.notes.keepBoxes(sl, h, i, part); // #535
        long solid = QuarryMath.solidifyCost(cost, tile.effects().solidifyPercent());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int scanned = 0; scanned < QuarryTile.SCAN_PER_TICK && tile.budgets[h] >= 20; scanned++) {
            if (behind(h, c)) return State.RUNNING; // #557: waits for a head still on a higher layer of the piece
            long layer = QuarryLiquids.layerKey(i, c.y);
            if (tile.liquidDone[h] != layer) { // #516: the layer's liquid pass first
                State w = tile.liquids.liquidPass(sl, strip, c.y, h, m, box, cost, solid, as);
                if (w != null) return w;
                tile.liquidDone[h] = layer;
                if (tile.budgets[h] < 20) return State.RUNNING;
            }
            if (drain) { // #516 Drain only: the pass cleared the layer, nothing else is mined
                if (c.skipLayer(bottom)) {
                    tile.pass.pieceMined(sl, part, c, i, pl, m, h);
                    return State.RUNNING;
                }
                continue;
            }
            pos.set((cx << 4) + c.localX(), c.y, (cz << 4) + c.localZ());
            if (!sl.getWorldBorder().isWithinBounds(pos)) return State.BORDER;
            BlockState bs = sl.getBlockState(pos);
            boolean own = tile.ownBlock(pos);
            // #516: liquid that came in after the pass (from outside the area) is handled where the head meets it
            QuarryMath.LiquidStep ls = own ? QuarryMath.LiquidStep.NONE : tile.liquids.liquidStep(sl, pos, bs, m, box);
            if (ls.solid()) {
                if (sl.getServer().isUnderSpawnProtection(sl, pos, as) || QuarryWorld.cancelled(sl, pos, bs, as)) return State.PROTECTED; // #632
                State w = tile.liquids.solidify(sl, pos.immutable(), bs, ls, m, cost, solid);
                if (w != null) return w;
                tile.budgets[h] -= 20;
                bs = sl.getBlockState(pos);
                ls = QuarryMath.LiquidStep.NONE;
                if (tile.budgets[h] < 20) return State.RUNNING; // mined next tick
            }
            boolean lava = ls == QuarryMath.LiquidStep.POWER;
            boolean liquid = lava || ls == QuarryMath.LiquidStep.VOID;
            if (!own && !liquid && !tile.besideSelf(pos)) { // #535: a spawner, storage or a geode goes on the Finds list (part 5 stopped here)
                String kind = QuarryWorld.findAt(sl, pos, bs);
                if (kind != null) tile.notes.addFind(sl, kind, QuarryJobNotes.findKey(kind, pos, cx, cz), bs.getBlock().getDescriptionId(), pos.immutable());
            }
            // #535: Keep structures and geodes leaves structure pieces, geodes and dungeon walls
            boolean skip = !liquid && (own || QuarryWorld.skipped(sl, pos, bs));
            boolean keptPart = !liquid && !skip && keep && QuarryWorld.kept(sl, pos, bs, kept, tile.keepCache);
            boolean step = skip || keptPart;
            if (keptPart && tile.flatJob()) // #586: a kept part sticks up out of the flat site: on the Finds list (once a chunk)
                tile.notes.addFind(sl, "above", "above:" + ChunkPos.pack(cx, cz), bs.getBlock().getDescriptionId(), pos.immutable());
            // #530 (was the Safe Edges module): a block on the area's top layer with sand or gravel right above it stays,
            // so nothing falls into the pit; with Clean Cut on it is mined and stone goes back under the sand instead
            if (!step && !cleanCut && QuarryWorld.underFalling(sl, pos, box)) {
                step = true;
                tile.testEdgeKept++;
            }
            // #516: a block on the edge with water or lava just outside is mined and its spot sealed with that liquid
            // made solid, so the liquid freezes where it would come in; one already sealed (frozen) stays
            BlockState seal = step ? null : QuarryWorld.sealFor(sl, pos, pieceBox);
            if (seal != null && QuarryWorld.sealBlock(bs)) {
                seal = null;
                step = true;
            }
            if (step) {
                if (c.advance(bottom)) { // chunk done: the next one loads, this one lets go
                    tile.pass.pieceMined(sl, part, c, i, pl, m, h);
                    return State.RUNNING;
                }
                continue;
            }
            // #632: Liquid Void and Lava to Power ask the protection mods too, as mining the block would
            if (sl.getServer().isUnderSpawnProtection(sl, pos, as) || QuarryWorld.cancelled(sl, pos, bs, as)) return State.PROTECTED;
            long need = seal == null ? cost : cost + solid;
            if (need > 0 && tile.energy.getOPStored() < need) {
                Arrays.fill(tile.budgets, 0);
                return State.NO_POWER;
            }
            BlockPos p = pos.immutable();
            if (liquid) { // part 4a Liquid Void: a source to a tank touching a casing when one takes it, else cleared; costs as a block
                if (lava) tile.liquids.pumpLava(sl, p); // part 4b Lava to Power
                else tile.liquids.clearLiquid(sl, p, bs);
                if (cost > 0) tile.energy.modifyEnergyStored(-cost);
                tile.budgets[h] -= 20;
                tile.setChanged();
                if (c.advance(bottom)) {
                    tile.pass.pieceMined(sl, part, c, i, pl, m, h);
                    return State.RUNNING;
                }
                continue;
            }
            ItemStack tool = QuarryWorld.tool(sl, m.fortune(), m.silk(), m.shears() && dev.restjack.draconicascension.laserdrill.LaserShears.shearable(bs));
            List<ItemStack> drops = new ArrayList<>(QuarryWorld.drops(sl, p, bs, as, tool));
            boolean ore = bs.is(Tags.Blocks.ORES);
            if (m.has(QuarryModules.Kind.XP_COLLECTOR)) tile.tank.collectXp(sl, p, bs, as, tool); // #581
            breakFx(sl, h, p, bs); // #526: the block's own break effect and sound, and the head's block
            sl.removeBlock(p, false);
            tile.made.remove(p.asLong()); // #519
            if (cost > 0) tile.energy.modifyEnergyStored(-cost);
            tile.mined.set(tile.mined.get() + 1);
            if (tile.mapMined != null && i >= 0 && i < tile.mapMined.length) { // #534
                tile.mapMined[i]++;
                tile.minedDirty = true;
            }
            tile.budgets[h] -= 20;
            if (tile.testLog != null) tile.testLog.add(p);
            if (ore) oreFx(sl, p);
            if (ore) tile.notes.tallyOre(bs); // #582
            if (ore && m.has(QuarryModules.Kind.AUTO_SMELT)) tile.testSmelted += QuarryTile.smelt(sl, drops); // part 4b Auto-Smelt
            var rules = m.filter() ? tile.filterRules() : null;
            for (ItemStack d : drops) {
                if (d.isEmpty()) continue;
                if (tile.filterVoids(rules, m, d)) { // #580: Void boxes and Trash
                    tile.testFiltered += d.getCount();
                    tile.tally.voided(d.getCount()); // #582
                    tile.tallyDirty = true;
                    continue;
                }
                tile.dropped(m, d); // to Output (#527: the fill takes its dirt and stone back from there)
            }
            if (cleanCut) tile.placing.cleanCut(sl, p); // part 4b Clean Cut
            if (seal != null && sl.getBlockState(p).isAir()) { // #516: the edge sealed
                sl.setBlock(p, seal, Block.UPDATE_ALL);
                if (solid > 0) tile.energy.modifyEnergyStored(-solid);
                tile.made.add(p.asLong()); // #519
                tile.testSealed++;
            }
            boolean room = tile.flush(sl);
            boolean done = c.advance(bottom);
            if (done) tile.pass.pieceMined(sl, part, c, i, pl, m, h);
            tile.setChanged();
            if (!room) return State.OUTPUT_FULL;
            if (done) return State.RUNNING;
        }
        return State.RUNNING;
    }

    /** #595: the heads share a piece (#520) and fill it back, each its own strip (As it digs, Flatten). */
    boolean stripFill() {
        if (tile.splitN == 0 || tile.extraHeads.isEmpty()) return false;
        for (int g = 0; g < tile.heads() && g < tile.headRestore.length; g++) if (tile.headRestore[g] >= 0) return true;
        return false;
    }

    /** #595: head {@code h} has filled its strip (or has none) while the others still fill theirs: it waits. */
    private boolean stripFillWait(int h) {
        return h < tile.headRestore.length && tile.headRestore[h] < 0 && stripFill();
    }

    /**
     * #595: every head of the shared piece {@code i} fills back the strip it mined ({@link QuarryTile#headPart}), from the bottom, at
     * its own speed with its own budget; a head with no strip waits. Only air is filled, so a strip cut again for another
     * number of heads carries on from the bottom.
     */
    void stripFillStart(Part part, int i) {
        for (int g = 0; g < tile.headRestore.length; g++) {
            boolean has = g < tile.heads() && tile.headPart(part, g) != null;
            tile.headRestore[g] = has ? i : -1;
            tile.headRestoreY[g] = Integer.MIN_VALUE;
            tile.headCopy[g] = null;
            tile.headCopyPiece[g] = -1;
            tile.fillWait[g] = false;
            if (has) tile.budgets[g] = 0;
        }
        tile.setChanged();
    }

    /**
     * #557: head {@code h} (cursor {@code c}) is a layer ahead of another head of the shared piece: it waits until that
     * one has mined down to its layer, so the heads go down together and the pit floor stays even (a head whose strip
     * starts lower waits for the others to come down to it). A head whose strip is done, or not started, holds no one up.
     */
    private boolean behind(int h, QuarryMath.Cursor c) {
        if (tile.extraHeads.isEmpty()) return false;
        for (int g = 0; g < tile.heads(); g++) {
            if (g == h || (tile.stripDone & 1 << g) != 0) continue;
            QuarryMath.Cursor o = tile.head(g);
            if (o.index == c.index && o.started() && o.y > c.y) return true;
        }
        return false;
    }

    /** #520: every head on the built-in head's piece, each to find its strip's top again; no strip done. */
    void followShared() {
        for (int h = 0; h < tile.heads(); h++) {
            QuarryMath.Cursor c = tile.head(h);
            if (c != tile.cursor) c.index = tile.cursor.index;
            c.top = QuarryMath.Cursor.UNSET;
            c.y = 0;
            c.cell = 0;
        }
        tile.stripDone = 0;
        Arrays.fill(tile.liquidDone, Long.MIN_VALUE);
    }

    /** The next piece no head has had yet (a piece given back by a removed head first). */
    private int nextFree(Plan pl) {
        if (!tile.redo.isEmpty()) return tile.redo.removeFirst();
        return tile.nextPiece < pl.total() ? tile.nextPiece++ : pl.total();
    }

    /** A head that finished its piece takes the next free one (one head: simply the next one). */
    void claim(QuarryMath.Cursor c, Plan pl) {
        c.index = nextFree(pl);
        c.top = QuarryMath.Cursor.UNSET;
    }

    /**
     * Keeps as many heads as the active modules give (the tier's {@link QuarryMath#HEADS} at most): a new head takes the
     * next free piece; a head taken away gives its piece back, to be mined again from its top. An idle head takes back a
     * given-back piece.
     */
    private void syncHeads(Plan pl, QuarryModules.Active m) {
        int want = Math.max(0, Math.min(m.heads(), QuarryMath.HEADS[QuarryMath.t(tile.tier)]) - 1);
        if (tile.splitN != 0) { // #520: the heads share the built-in head's piece, each its own strip
            if (tile.extraHeads.size() == want && tile.splitN == 1 + want) {
                if (tile.cursor.index >= pl.total() && !tile.redo.isEmpty()) {
                    claim(tile.cursor, pl);
                    followShared();
                }
                return;
            }
            while (tile.extraHeads.size() > want) tile.extraHeads.removeLast();
            while (tile.extraHeads.size() < want) tile.extraHeads.add(new QuarryMath.Cursor());
            if (tile.cursor.index >= pl.total() && !tile.redo.isEmpty()) claim(tile.cursor, pl);
            followShared(); // the strips are cut again for the heads now: each finds its strip's top (what is mined is air)
            tile.splitN = tile.heads();
            int fi = -1; // #595: a piece being filled back: its strips are cut again too, each filled from the bottom
            for (int v : tile.headRestore) if (v >= 0 && v < pl.total()) fi = v;
            if (fi >= 0) {
                tile.cursor.index = fi;
                for (int g = 1; g < tile.heads(); g++) tile.head(g).index = fi;
                stripFillStart(pl.part(fi), fi);
            }
            tile.setChanged();
            return;
        }
        // #520: a save from before, each head on its own chunk: the Extra Heads give their pieces back (as when taken
        // out), then all the heads come to the built-in head's piece
        while (!tile.extraHeads.isEmpty()) {
            int h = tile.extraHeads.size();
            QuarryMath.Cursor gone = tile.extraHeads.removeLast();
            if (tile.headRestore[h] >= 0) { // #517: mined, not yet filled: its ground stays kept for the pass at the end
                tile.setMapState(tile.headRestore[h], QuarryTile.MAP_DONE);
                tile.headRestore[h] = -1;
                tile.headCopy[h] = null;
                continue;
            }
            if (gone.index < pl.total() && gone.index != tile.cursor.index) { // mined again from its top (what is mined is air)
                tile.redo.addFirst(gone.index);
                tile.setMapState(gone.index, QuarryTile.MAP_WAITING);
            }
        }
        tile.splitN = 1; // the built-in head's walk was its whole piece: the strips are cut next, if there are Extra Heads
        syncHeads(pl, m);
    }
}
