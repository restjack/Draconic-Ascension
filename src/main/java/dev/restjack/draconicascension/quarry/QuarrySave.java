package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.ui.RedstoneControl;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.Arrays;
import java.util.List;
import static dev.restjack.draconicascension.quarry.QuarryMath.Spec;

/**
 * A Crystal Quarry controller's save and load (#638: moved out of {@link QuarryTile}): the settings, the job, its
 * cursor and the held items, the old-save readers, and what the dropped controller keeps.
 */
final class QuarrySave {
    private final QuarryTile tile;

    QuarrySave(QuarryTile tile) {
        this.tile = tile;
    }

    private HolderLookup.Provider registries() {
        if (tile.getLevel() != null) return tile.getLevel().registryAccess();
        return tile.loadLookup != null ? tile.loadLookup : RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    /** Settings, job, cursor and held items ({@code item}: the dropped item's copy, with the OP). */
    CompoundTag data(boolean item) {
        CompoundTag t = new CompoundTag();
        // #540: a queued job being edited is not saved as Setup (the edit is not kept): Setup as it was before the edit
        Spec set = tile.queueEdit.get() >= 0 && tile.editFrom != null ? tile.editFrom : tile.setup();
        t.putInt("dir", set.dir());
        t.putInt("length", set.length());
        t.putInt("floor", set.floor());
        t.putBoolean("finished", tile.finished.get());
        t.putLong("mined", tile.mined.get());
        if (tile.xpStored > 0) t.putInt("xp", tile.xpStored); // #581
        if (!item && tile.comparatorNow > 0) t.putByte("comparator_now", (byte) tile.comparatorNow); // #636
        if (tile.trashed.get() > 0) t.putLong("trashed", tile.trashed.get()); // #580
        if (!set.equals(Spec.DEFAULT)) t.put("setup", QuarrySpecs.save(set));
        if (!tile.queue.get().isEmpty()) t.put("queue", tile.queue.get().copy());
        if (tile.ownerSeen > 0) t.putLong("seen", tile.ownerSeen);
        if (!tile.mods.get().equals(tile.modsDefault())) t.put("mods", tile.mods.get().copy());
        t.putByte("alerts", (byte) tile.alertMode.get()); // #535 (part 5 saved "muted"; a save with neither is a new quarry, see load)
        if (tile.beacon.get()) t.putBoolean("beacon", true);
        if (!tile.keepFinds.get()) t.putBoolean("no_keep", true); // #535
        if (!tile.showOnMap.get()) t.putBoolean("no_map", true); // #583
        if (!item && !tile.finds.get().isEmpty()) t.put("finds", tile.finds.get().copy());
        if (tile.oresNote) t.putBoolean("ores_note", true); // #533: Ores only removed, the note not sent yet
        if (tile.redstone.get() != 0) t.putInt("red", tile.redstone.get()); // #515
        if (tile.volume.get() != QuarryVolume.FULL) t.putInt("vol", tile.volume.get()); // #530
        if (tile.headsSet.get() != QuarryHeads.ALL) t.putInt("heads_use", tile.headsSet.get()); // #554
        if (tile.autoThrottle.get()) t.putBoolean("throttle", true); // #520 option 5
        if (tile.powerCap.get() > 0) t.putLong("power_cap", tile.powerCap.get()); // #520 option 6
        if (tile.comparatorMode.get() != QuarryComparator.JOB) t.putByte("cmp_mode", (byte) tile.comparatorMode.get()); // #520 option 8
        if (tile.access.get() != QuarryAccess.DEFAULT) t.putByte("access", (byte) tile.access.get()); // #584
        if (!tile.tally.isEmpty()) t.put("tally", tile.tally.save(0)); // #582 (small: at most QuarryReport.KINDS_MAX ores)
        if (!tile.reports.get().isEmpty()) t.put("reports", tile.reports.get().copy());
        if (set.drain()) t.putBoolean("drain_only", true); // #516 (#540: Setup's; the job keeps its own in jspec)
        t.putBoolean("restore_pass", true); // #511 follow-up: Restore is the restore pass (older saves: see load)
        if (tile.fillJob.get()) { // #527 redesign: the Jobs tab's fill progress
            t.putBoolean("fill_job", true);
            t.putLong("fill_total", tile.fillTotal.get());
        }
        if (tile.jobOn.get() && tile.job != null) {
            t.putBoolean("job", true);
            t.putBoolean("running", tile.running.get());
            t.put("jspec", QuarrySpecs.save(tile.job));
            t.putBoolean("jdrain", tile.job.drain()); // #540: Drain only went with the job (a save without it: see load)
            if (tile.lane != null) {
                t.putInt("jdir", tile.lane.dir());
                t.putInt("jwidth", tile.lane.width());
                t.putInt("jlength", tile.lane.length());
            }
            t.putInt("ox", tile.originX);
            t.putInt("oz", tile.originZ);
            t.putInt("fy", tile.floorY);
            t.putInt("index", tile.cursor.index);
            t.putInt("total", tile.total.get());
            if (tile.workTicks.get() > 0) t.putLong("wticks", tile.workTicks.get()); // #534
            if (tile.opUsed.get() > 0) t.putLong("opused", tile.opUsed.get());
            if (tile.skipped.get()) t.putBoolean("skipped", true);
            if (tile.cursor.started()) {
                t.putInt("top", tile.cursor.top);
                t.putInt("y", tile.cursor.y);
                t.putInt("cell", tile.cursor.cell);
            }
            // part 4b: the Extra Heads, the next free piece, pieces given back, the map
            t.putInt("next", tile.nextPiece);
            if (!tile.extraHeads.isEmpty()) {
                ListTag hs = new ListTag();
                for (QuarryMath.Cursor c : tile.extraHeads) hs.add(new net.minecraft.nbt.IntArrayTag(new int[]{c.index, c.top, c.y, c.cell}));
                t.put("heads", hs);
            }
            t.putInt("split", tile.splitN); // #520: the heads share a piece (a save without it: each head had its own chunk)
            if (tile.stripDone != 0) t.putInt("sdone", tile.stripDone);
            if (!tile.redo.isEmpty()) t.putIntArray("redo", tile.redo.stream().mapToInt(Integer::intValue).toArray());
            CompoundTag mt = tile.mapCx != null ? tile.mapTag() : tile.savedMap;
            if (mt != null && !mt.isEmpty()) t.put("map", mt);
            // #511 follow-up; #540: not on the dropped controller (placed elsewhere, the kept ground is not where the job is)
            if (!item && !tile.records.isEmpty()) t.put("restore", tile.records.save());
            if (!item && !tile.made.isEmpty()) t.putLongArray("made", tile.made.toLongArray()); // #519
            if (!item && tile.plugsMined > 0) t.putLong("plugs", tile.plugsMined);
            if (!item && tile.jobSince >= 0) t.putLong("job_since", tile.jobSince); // not on the dropped controller: placed again, it counts from then
            if (!item && tile.flatDeep > 0) t.putLong("fdeep", tile.flatDeep); // #586
            if (!item && tile.swept > 0) t.putLong("swept", tile.swept); // #570
            if (tile.onlyJob) t.putInt("only", tile.onlyPrep); // #519: a Restore only job, the next piece to shape
            if (tile.onlyJob && !item && tile.onlyPrep > 0) t.putIntArray("only_from", tile.onlyFrom); // #594: for the log line
            if (!item && tile.restoreIndex >= 0) {
                t.putIntArray("restoring", new int[]{tile.restoreIndex, Integer.MIN_VALUE, tile.restoreMissing, (int) Math.min(Integer.MAX_VALUE, tile.restorePlaced)});
                int[] rp = new int[tile.passPiece.length * 2]; // #593: each head's piece in the pass, and its layer
                for (int h = 0; h < tile.passPiece.length; h++) {
                    rp[2 * h] = tile.passPiece[h];
                    rp[2 * h + 1] = tile.passY[h];
                }
                t.putIntArray("rpass", rp);
            }
            else if (!item && (tile.restorePlaced > 0 || tile.restoreMissing > 0)) t.putIntArray("restoring", new int[]{-1, 0, tile.restoreMissing, (int) Math.min(Integer.MAX_VALUE, tile.restorePlaced)});
            int[] hr = new int[tile.heads() * 2]; // #517: each head's piece it fills back, and its layer
            boolean any = false;
            for (int h = 0; h < tile.heads() && h < tile.headRestore.length; h++) {
                hr[2 * h] = tile.headRestore[h];
                hr[2 * h + 1] = tile.headRestoreY[h];
                any |= tile.headRestore[h] >= 0;
            }
            if (any && !item) {
                t.putIntArray("rheads", hr);
                t.putBoolean("rstrips", true); // #595: each head fills its own strip (a save without it: the built-in head the whole piece)
            }
        }
        if (!item && tile.doneSpec != null && tile.finished.get()) t.put("done_spec", QuarrySpecs.save(tile.doneSpec)); // #527: the Jobs tab's Restore
        if (!item && !tile.jobOn.get() && tile.finished.get()) { // #534: the Jobs tab keeps the finished job's summary and map
            if (!tile.done.get().isEmpty()) t.put("done", tile.done.get().copy());
            CompoundTag mt = tile.mapCx != null ? tile.mapTag() : tile.map.get();
            if (!mt.isEmpty()) t.put("done_map", mt.copy());
        }
        if (!item && tile.lastSpec != null) { // #519: Restore now (kept in the world only: the ground is where the quarry stands)
            t.put("last_spec", QuarrySpecs.save(tile.lastSpec));
            if (!tile.lastGround.isEmpty()) t.put("last_ground", tile.lastGround.save());
            if (tile.lastDim != null) { // #594
                t.putString("last_dim", tile.lastDim);
                t.putLong("last_at", tile.lastAt);
            }
        }
        // #517: the Restore tab, the storage sides
        t.put("rset", tile.restoreSet.get().copy());
        if (!tile.sides.isEmpty()) t.put("sides", tile.sides.save());
        if (tile.sidesLegacy) t.putBoolean("sides_legacy", true);
        if (!tile.pending.isEmpty()) {
            ListTag list = new ListTag();
            var ops = RegistryOps.create(NbtOps.INSTANCE, registries());
            for (ItemStack s : tile.pending) {
                CompoundTag e = new CompoundTag();
                e.store("item", ItemStack.CODEC, ops, s);
                list.add(e);
            }
            t.put("pending", list);
        }
        if (item && tile.energy.getOPStored() > 0) t.putLong("e", tile.energy.getOPStored());
        return t;
    }

    /**
     * #532: an old Lane with Turn at the end ({@code turned}) as the Box it covered ({@link QuarryMath#turnBox}), from
     * this quarry's place and tier; any other setup as it is.
     */
    Spec unturn(Spec s, boolean turned) {
        return unturn(s, turned, QuarryMath.width(tile.tuning(), tile.tier));
    }

    /**
     * #540: {@code width} the lane's; a Box wider than the tier allows stays the Lane (Turn dropped), so it is not refused
     * or dropped from the queue. Without a level (a world loading) the heights are a guess: {@link QuarryTile#setLevel} loads again.
     */
    private Spec unturn(Spec s, boolean turned, int width) {
        if (!turned || s.mode() != QuarryMath.LANE) return s;
        if (tile.getLevel() == null) tile.turnNoLevel = true;
        int minY = tile.getLevel() == null ? -64 : tile.getLevel().getMinY(), maxY = tile.getLevel() == null ? 319 : tile.getLevel().getMaxY();
        return QuarryMath.unturn(s, width, QuarryMath.boxSide(tile.tuning(), tile.tier), tile.getBlockPos().getX(), tile.getBlockPos().getY(), tile.getBlockPos().getZ(), minY, maxY);
    }

    /** #532: a saved setup, an old Turn lane as its Box. */
    private Spec loadSpec(CompoundTag t) {
        return unturn(QuarrySpecs.load(t), QuarrySpecs.turned(t));
    }

    void load(CompoundTag t, boolean item) {
        Spec set = t.getCompound("setup").map(QuarrySpecs::load).orElse(Spec.DEFAULT);
        boolean turned = t.getBooleanOr("turn", false) || t.getCompound("setup").map(QuarrySpecs::turned).orElse(false);
        tile.apply(unturn(set.withLane(t.getIntOr("dir", QuarryMath.NORTH), Math.max(1, t.getIntOr("length", QuarryTile.DEFAULT_LENGTH)),
                t.getIntOr("floor", QuarryMath.FLOOR_BEDROCK)), turned));
        CompoundTag q = t.getCompound("queue").map(CompoundTag::copy).orElseGet(CompoundTag::new);
        ListTag jobs = new ListTag(); // #532: queued Turn lanes as their Boxes
        for (Tag e : q.getList("jobs").orElseGet(ListTag::new)) if (e instanceof CompoundTag c) jobs.add(QuarrySpecs.turned(c) ? QuarrySpecs.save(loadSpec(c)) : c);
        if (q.contains("jobs")) q.put("jobs", jobs);
        tile.queue.set(q);
        tile.ownerSeen = t.getLongOr("seen", 0L);
        tile.plan = null;
        tile.finished.set(t.getBooleanOr("finished", false));
        tile.mined.set(Math.max(0, t.getLongOr("mined", 0L)));
        tile.xpStored = Math.max(0, t.getIntOr("xp", 0)); // #581
        if (!item) tile.comparatorNow = Math.max(0, Math.min(15, t.getByteOr("comparator_now", (byte) 0))); // #636
        tile.xpShown.set(tile.xpStored);
        tile.trashed.set(Math.max(0, t.getLongOr("trashed", 0L))); // #580
        // #535: Alerts (a part 5 save keeps what it had: muted is Off, else Problems + done; a new quarry is Off).
        // A part 5 save's "no_finds" (Stop at finds off) and its "found" and "passed" (paused at a find) are dropped:
        // the job just carries on
        tile.alertMode.set((byte) QuarryInfo.loadAlertMode(t.contains("alerts") ? t.getByteOr("alerts", (byte) 0) : -1, t.contains("finished"),
                t.getBooleanOr("muted", false)));
        tile.beacon.set(t.getBooleanOr("beacon", false));
        tile.keepFinds.set(!t.getBooleanOr("no_keep", false));
        tile.showOnMap.set(!t.getBooleanOr("no_map", false)); // #583
        tile.finds.set(item ? new CompoundTag() : t.getCompound("finds").map(CompoundTag::copy).orElseGet(CompoundTag::new));
        tile.findKeys.clear();
        for (CompoundTag fd : QuarryTile.findList(tile.finds.get())) tile.findKeys.add(fd.getStringOr("key", ""));
        tile.keepBoxes.clear();
        Arrays.fill(tile.keepPiece, -1);
        tile.oresNote = t.getBooleanOr("ores_only", false) || t.getBooleanOr("ores_note", false); // #533: Ores only digs now
        tile.redstone.set((byte) RedstoneControl.STANDARD.load(t.getIntOr("red", 0))); // #515 (older saves: Always on)
        tile.access.set((byte) QuarryAccess.load(t.getByteOr("access", (byte) QuarryAccess.DEFAULT))); // #584 (older saves: Team, as before)
        tile.tally.load(t.getCompoundOrEmpty("tally")); // #582
        tile.report.set(tile.tally.isEmpty() ? new CompoundTag() : tile.tally.save(Math.max(0, t.getLongOr("mined", 0L))));
        tile.tallyDirty = false;
        tile.reports.set(t.getCompound("reports").map(CompoundTag::copy).orElseGet(CompoundTag::new));
        tile.drainOnly.set(t.getBooleanOr("drain_only", false));
        // #527 redesign: a save's "restore_only" (the Setup page's Fill, gone) is dropped; a fill job under way carries on
        tile.onlyJob = t.getBooleanOr("job", false) && t.contains("only");
        tile.fillJob.set(tile.onlyJob || t.getBooleanOr("fill_job", false)); // #527 redesign
        tile.fillTotal.set(Math.max(0, t.getLongOr("fill_total", 0L)));
        tile.onlyPrep = item ? 0 : t.getIntOr("only", 0);
        Arrays.fill(tile.onlyFrom, 0); // #594
        int[] of = item ? new int[0] : t.getIntArray("only_from").orElse(new int[0]);
        System.arraycopy(of, 0, tile.onlyFrom, 0, Math.min(of.length, tile.onlyFrom.length));
        tile.levelTop = null;
        tile.ringSeed = null; // #589
        tile.lastSpec = item ? null : t.getCompound("last_spec").map(this::loadSpec).orElse(null);
        tile.lastGround.clear();
        if (!item) t.getCompound("last_ground").ifPresent(tile.lastGround::load);
        tile.lastDim = item ? null : t.getString("last_dim").orElse(null); // #594
        tile.lastAt = item ? 0L : t.getLongOr("last_at", 0L);
        tile.hasLast.set(tile.lastSpec != null);
        tile.doneSpec = item ? null : t.getCompound("done_spec").map(this::loadSpec).orElse(null); // #527
        tile.pass.endRestore();
        if (t.getBooleanOr("job", false)) {
            // part 1 saves have no jspec: a Lane job
            tile.job = t.getCompound("jspec").map(QuarrySpecs::load).orElseGet(() -> Spec.DEFAULT.withLane(t.getIntOr("jdir", 0), t.getIntOr("jlength", 1),
                    QuarryMath.FLOOR_BEDROCK));
            // #532: a job saved as a Lane with Turn goes on as the Box it covers, from its first piece (the chunks
            // already mined are air now, so going over them again is quick and free); its map and kept ground start over
            boolean jobTurned = tile.job.mode() == QuarryMath.LANE && (t.getBooleanOr("jturn", false) || t.getCompound("jspec").map(QuarrySpecs::turned).orElse(false));
            if (jobTurned) { // #540: one too wide for the tier goes on as the plain Lane, where it was
                int w = Math.max(1, t.getIntOr("jwidth", QuarryMath.width(tile.tuning(), tile.tier)));
                Spec box = unturn(tile.job.withLane(t.getIntOr("jdir", tile.job.dir()), t.getIntOr("jlength", tile.job.length()), tile.job.floor()), true, w);
                if (box.mode() == QuarryMath.BOX) tile.job = box;
                else jobTurned = false;
            }
            // #540: a save from before Drain only went with the job: the tile's switch was the set job's
            if (!t.contains("jdrain") && t.getBooleanOr("drain_only", false) && tile.job.mode() != QuarryMath.TUNNEL) tile.job = tile.job.withDrain(true);
            tile.lane = tile.job.mode() == QuarryMath.LANE
                    ? new QuarryMath.Lane(t.getIntOr("jdir", 0), t.getIntOr("jwidth", 1), t.getIntOr("jlength", 1))
                    : null;
            tile.jobMode.set((byte) tile.job.mode());
            tile.skipped.set(t.getBooleanOr("skipped", false));
            tile.originX = t.getIntOr("ox", tile.getBlockPos().getX() >> 4);
            tile.originZ = t.getIntOr("oz", tile.getBlockPos().getZ() >> 4);
            if (item) { // placed again somewhere else: the lane starts from where the controller is now
                tile.originX = tile.getBlockPos().getX() >> 4;
                tile.originZ = tile.getBlockPos().getZ() >> 4;
            }
            tile.floorY = t.getIntOr("fy", 0);
            tile.cursor.index = Math.max(0, t.getIntOr("index", 0));
            tile.cursor.top = t.getIntOr("top", QuarryMath.Cursor.UNSET);
            tile.cursor.y = t.getIntOr("y", 0);
            tile.cursor.cell = Math.max(0, Math.min(QuarryMath.CELLS - 1, t.getIntOr("cell", 0)));
            if (item) tile.cursor.top = QuarryMath.Cursor.UNSET; // a new spot: the chunk is read again from its top
            tile.nextPiece = Math.max(tile.cursor.index + 1, t.getIntOr("next", tile.cursor.index + 1)); // part 1 to 4a saves: one head
            tile.extraHeads.clear();
            for (Tag e : t.getList("heads").orElseGet(ListTag::new)) {
                if (!(e instanceof net.minecraft.nbt.IntArrayTag a) || a.getAsIntArray().length < 4) continue;
                int[] v = a.getAsIntArray();
                QuarryMath.Cursor c = new QuarryMath.Cursor();
                c.index = Math.max(0, v[0]);
                c.top = item ? QuarryMath.Cursor.UNSET : v[1];
                c.y = v[2];
                c.cell = Math.max(0, Math.min(QuarryMath.CELLS - 1, v[3]));
                tile.extraHeads.add(c);
            }
            // #520: a save from before (no "split") with Extra Heads: each had its own chunk; syncHeads hands their pieces back
            tile.splitN = t.contains("split") ? Math.max(0, t.getIntOr("split", 1)) : tile.extraHeads.isEmpty() ? 1 : 0;
            tile.stripDone = item ? 0 : t.getIntOr("sdone", 0); // placed again somewhere else: every strip is read again from its top
            tile.redo.clear();
            for (int r : t.getIntArray("redo").orElse(new int[0])) tile.redo.add(r);
            tile.mapCx = tile.mapCz = tile.mapOre = null;
            tile.mapSt = null;
            tile.savedMap = t.getCompound("map").map(CompoundTag::copy).orElse(null);
            if (jobTurned) { // #532: the Box goes from its first piece (its pieces are in another order than the lane's)
                tile.cursor.index = 0;
                tile.cursor.top = QuarryMath.Cursor.UNSET;
                tile.cursor.y = 0;
                tile.cursor.cell = 0;
                tile.nextPiece = 1;
                tile.extraHeads.clear();
                tile.splitN = 1;
                tile.stripDone = 0;
                tile.redo.clear();
                tile.savedMap = null;
            }
            if (!item && !jobTurned) { // #511 follow-up: placed somewhere else, the kept ground is not where the job is any more
                t.getCompound("restore").ifPresent(tile.records::load);
                for (long k : t.getLongArray("made").orElse(new long[0])) tile.made.add(k); // #519
                tile.plugsMined = t.getLongOr("plugs", 0L);
                tile.flatDeep = t.getLongOr("fdeep", 0L); // #586
                tile.swept = t.getLongOr("swept", 0L); // #570
                int[] r = t.getIntArray("restoring").orElse(new int[0]);
                Arrays.fill(tile.passPiece, -1);
                Arrays.fill(tile.passY, Integer.MIN_VALUE);
                if (r.length >= 4) {
                    tile.restoreIndex = r[0];
                    tile.restoreMissing = r[2];
                    tile.restorePlaced = r[3];
                }
                int[] rp = t.getIntArray("rpass").orElse(null); // #593
                if (rp != null) {
                    for (int k = 0; k + 1 < rp.length && k / 2 < tile.passPiece.length; k += 2) {
                        tile.passPiece[k / 2] = rp[k];
                        tile.passY[k / 2] = rp[k + 1];
                    }
                } else if (tile.restoreIndex >= 0) { // a save from before #593: the built-in head was on restoreIndex, at r[1]
                    tile.passPiece[0] = tile.restoreIndex;
                    tile.passY[0] = r[1];
                }
                tile.filled.set(tile.restorePlaced); // #527 redesign
                int[] hr = t.getIntArray("rheads").orElse(new int[0]); // #517
                Arrays.fill(tile.headRestore, -1);
                Arrays.fill(tile.headCopy, null);
                Arrays.fill(tile.headCopyPiece, -1);
                for (int k = 0; k + 1 < hr.length && k / 2 < tile.headRestore.length; k += 2) {
                    tile.headRestore[k / 2] = hr[k];
                    tile.headRestoreY[k / 2] = hr[k + 1];
                }
                // #595: a save from before, the heads sharing a piece: the built-in head filled all of it; now every head
                // fills its own strip (only air is filled, so the others go from the bottom)
                if (!t.contains("rstrips") && tile.splitN != 0 && !tile.extraHeads.isEmpty() && tile.headRestore[0] >= 0)
                    for (int g = 1; g <= tile.extraHeads.size() && g < tile.headRestore.length; g++) {
                        tile.headRestore[g] = tile.headRestore[0];
                        tile.headRestoreY[g] = Integer.MIN_VALUE;
                    }
            }
            tile.jobOn.set(true);
            tile.jobSince = item ? -1 : t.getLongOr("job_since", -1L);
            tile.running.set(t.getBooleanOr("running", false));
            tile.total.set(tile.lane != null ? tile.lane.total() : Math.max(0, t.getIntOr("total", 0)));
            tile.index.set(tile.cursor.index);
            tile.jobSpec.set(QuarrySpecs.save(tile.job)); // #534 (older saves too)
            tile.workTicks.set(Math.max(0, t.getLongOr("wticks", 0L)));
            tile.opUsed.set(Math.max(0, t.getLongOr("opused", 0L)));
            tile.done.set(new CompoundTag());
        } else {
            tile.lane = null;
            tile.job = null;
            tile.jobOn.set(false);
            tile.running.set(false);
            tile.total.set(0);
            tile.index.set(0);
            tile.endHeads();
            tile.jobSpec.set(new CompoundTag()); // #534: a finished job's summary and map stay on the Jobs tab
            boolean keep = !item && tile.finished.get();
            tile.done.set(keep ? t.getCompound("done").map(CompoundTag::copy).orElseGet(CompoundTag::new) : new CompoundTag());
            if (keep) t.getCompound("done_map").ifPresent(m -> tile.map.set(m.copy()));
        }
        tile.pending.clear();
        var ops = RegistryOps.create(NbtOps.INSTANCE, registries());
        for (Tag e : t.getList("pending").orElseGet(ListTag::new)) {
            if (!(e instanceof CompoundTag c)) continue;
            ItemStack s = c.read("item", ItemStack.CODEC, ops).orElse(ItemStack.EMPTY);
            if (!s.isEmpty()) tile.pending.add(s);
        }
        tile.held.set(tile.pending.stream().mapToInt(ItemStack::getCount).sum());
        tile.mods.set(t.getCompound("mods").map(CompoundTag::copy).orElseGet(tile::modsDefault));
        // #554: the Heads setting, kept sensible for the modules loaded
        tile.headsSet.set((byte) QuarryHeads.keep(Math.max(0, Math.min(QuarryMath.HEADS[QuarryMath.CREATIVE], t.getIntOr("heads_use", QuarryHeads.ALL))), tile.maxHeads()));
        tile.autoThrottle.set(t.getBooleanOr("throttle", false)); // #520 option 5 (older saves: off)
        tile.powerCap.set(Math.max(0, Math.min(QuarryTile.POWER_CAP_MAX, t.getLongOr("power_cap", 0L)))); // #520 option 6 (older saves: no cap)
        dev.restjack.draconicascension.ManagedBytes.set(tile.comparatorMode, QuarryComparator.load(t.getByteOr("cmp_mode", (byte) QuarryComparator.JOB))); // #520 option 8
        // #530: the Sound volume; a save from before it with a Muffler in and on plays at the Muffler's fifth. #540: a
        // Creative one's Muffler was built in (present() leaves retired kinds out): on unless switched off; it is then
        // switched off, so it counts once
        boolean creativeMuffler = QuarryModules.builtIn(tile.tier) && !tile.modulesOff().contains(QuarryModules.Kind.MUFFLER);
        boolean oldMuffler = creativeMuffler || tile.fitted().stream().anyMatch(f -> f.kind() == QuarryModules.Kind.MUFFLER)
                && !tile.modulesOff().contains(QuarryModules.Kind.MUFFLER);
        tile.volume.set((byte) QuarryVolume.load(t.getIntOr("vol", oldMuffler ? QuarryVolume.MUFFLED : QuarryVolume.FULL)));
        if (creativeMuffler) {
            java.util.Set<QuarryModules.Kind> off = java.util.EnumSet.noneOf(QuarryModules.Kind.class);
            off.addAll(tile.modulesOff());
            off.add(QuarryModules.Kind.MUFFLER);
            tile.writeMods(tile.moduleItems(), off, tile.filterRules());
        }
        tile.overflowModules(); // an upgraded or changed controller: modules beyond its slots are held, never lost
        // #511 follow-up: a save from before the restore pass with Restore on had Ores only; #533: that digs now too
        if (!t.getBooleanOr("restore_pass", false) && tile.activeModules().restore()) tile.oresNote = true;
        // #517: the Restore tab; a save from before it with Restore fitted has its storage set to Both at the first look
        // (checkSides). #527 redesign: a tab saved before the redesign (Material, Timing, Take from, Reserve, item
        // switches, Original | Picked) is mapped: As it digs when the Restore module is fitted, else Off; Picked was the
        // solid fill (Dirt and stone), anything else Like before.
        boolean before517 = !t.contains("rset");
        boolean legacy = before517 && tile.activeModules().restore();
        CompoundTag rset = t.getCompound("rset").orElseGet(CompoundTag::new);
        tile.restoreSet.set(QuarryTile.restoreTag(QuarryTile.oldRestoreTag(rset) ? QuarryRestoreSettings.legacy(rset.getByteOr("fill", (byte) 0), tile.activeModules().restore()) : QuarryTile.restoreOf(rset)));
        tile.sides.load(t.getList("sides").orElseGet(ListTag::new));
        tile.sidesLegacy = legacy || t.getBooleanOr("sides_legacy", false);
        tile.sidesDirty = true;
        // #527 redesign: the buffer is gone; what an old save held in it goes to Output with the other held items
        t.getCompound("buffer").ifPresent(b -> {
            for (String k : b.keySet()) {
                net.minecraft.resources.Identifier id = net.minecraft.resources.Identifier.tryParse(k);
                net.minecraft.world.item.Item it = id == null ? Items.AIR : BuiltInRegistries.ITEM.getValue(id);
                long n = b.getLongOr(k, 0L);
                for (int max = Math.max(1, it.getDefaultMaxStackSize()); it != Items.AIR && n > 0; n -= max) tile.pending.add(new ItemStack(it, (int) Math.min(max, n)));
            }
            tile.held.set(tile.pending.stream().mapToInt(ItemStack::getCount).sum());
        });
        if (item && t.contains("e")) {
            long e = Math.max(0, t.getLongOr("e", 0L));
            tile.energy.setCapacity(Math.max(QuarryMath.buffer(tile.tuning(), tile.tier), e));
            tile.energy.modifyEnergyStored(e - tile.energy.getOPStored());
        }
    }

    static void stripLastGround(CompoundTag t, int depth) {
        if (t.contains("last_ground") && t.contains("rset")) t.remove("last_ground");
        if (depth >= 3) return;
        for (String k : List.copyOf(t.keySet())) t.getCompound(k).ifPresent(c -> stripLastGround(c, depth + 1));
    }

    /** #638: what a new controller's item data would hold, but not worth keeping on its own (when the owner was last seen). */
    private static final List<String> ITEM_PLAIN = List.of("seen");

    /** #638: {@code t} (this quarry's item data) holds anything a new controller of this tier would not. */
    boolean keepsData(CompoundTag t) {
        CompoundTag mine = t.copy(), plain = new QuarryTile(tile.getBlockPos(), tile.getBlockState()).save.data(true);
        for (String k : ITEM_PLAIN) {
            mine.remove(k);
            plain.remove(k);
        }
        return !mine.equals(plain);
    }
}
