package dev.restjack.draconicascension.laserdrill;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * #438: the Restore module's area restore (Chaotic and Creative drills). With Area on (the Restore page), use on a
 * block marks a corner; the second corner starts a job that restores the whole box between them in the background, a
 * few columns a tick, chunk by chunk, like a quarry in reverse.
 * <ul>
 *   <li>The same core rule, seed check, guards, material settings, store-then-inventory items and energy as the beam:
 *       each tick hands its columns to {@link LaserDrillRestore#fill} (Mine ores is left out: nothing is mined).</li>
 *   <li>Only loaded chunks: a chunk that is not loaded waits at the back of the list; when none is loaded the job waits.
 *       Nothing is ever loaded. The seed copies are made off the server thread as for the beam; the next chunk's copy
 *       is asked for early.</li>
 *   <li>Stops when blocks or energy run out (tries again every {@link LaserRestore#AREA_RETRY} ticks, so it goes on
 *       when refilled), when the drill is in another dimension or its Restore module is off.</li>
 *   <li>The job is saved on the drill ({@code laser_drill_restore_area}): it runs while the drill is in its holder's
 *       inventory, and goes on after a restart. One job per player at a time.</li>
 *   <li>One Undo for the whole job, up to {@code restoreAreaUndoBlocks} blocks (in memory, like every drill undo);
 *       Undo stops a running job first and takes the blocks back over a few ticks ({@link TakeBack}).</li>
 *   <li>Sneak + use cancels a job (its blocks stay; Undo still takes them back) or forgets a first corner.</li>
 * </ul>
 */
public final class LaserRestoreArea {
    private LaserRestoreArea() {}

    private static final String K = "msg.draconicascension.laser_drill.restore.area.";

    /** Is the drill in Area mode: a Restore module fitted and on, and Area on (Chaotic and up). Both sides ask it. */
    public static boolean on(ItemStack stack) {
        if (!(stack.getItem() instanceof LaserDrillItem)) return false;
        return LaserModules.active(stack).restore() && LaserDrillRestore.effective(stack).area();
    }

    /** The limits for this player: a GameTest's, else the config's. */
    static LaserRestore.Limits limits(LaserDrills.State s) {
        return (s.areaLimits != null ? s.areaLimits : LaserDrillConfig.areaLimits()).clamped();
    }

    private static String dim(ServerLevel level) {
        return level.dimension().identifier().toString();
    }

    // ------------------------------------------------------------------ marking

    /** What a corner click did. */
    public enum Mark { FIRST, STARTED, TOO_BIG, BUSY, RUNNING, UNSUPPORTED }

    /**
     * Use in Area mode (the server half): sneak cancels the job or forgets the first corner; a running job tells how far
     * it is; else the block the beam would hit is marked as a corner.
     */
    static void use(ServerPlayer p, ItemStack stack, LaserDrillItem drill) {
        if (p.isSecondaryUseActive()) {
            cancel(p, stack);
            return;
        }
        LaserRestore.Area a = LaserDrillRestore.area(stack);
        if (a != null && a.running()) {
            LaserDrills.State s = LaserDrills.of(p);
            progress(p, s.area != null && s.area.id() == a.id() ? s.area : a);
            return;
        }
        LaserModules.Fitted fitted = LaserModules.active(stack);
        int range = LaserDrillMath.range(LaserDrillConfig.tuning(), drill.tier, LaserDrills.settings(stack).range(), fitted.rangeBonus());
        Vec3 from = p.getEyePosition();
        BlockHitResult hit = LaserDrillAim.clip(p.level(), p, from, from.add(p.getLookAngle().scale(range)), false);
        if (hit.getType() != HitResult.Type.BLOCK) {
            Feedback.bar(p, Feedback.Kind.FAIL, K + "aim");
            return;
        }
        mark(p, stack, hit.getBlockPos(), limits(LaserDrills.of(p)));
    }

    /**
     * Marks {@code pos} as a corner (GameTests call it): the first corner is kept on the drill; the second starts the job
     * when the box fits {@code lim} and no other job of the player runs. A first corner in another dimension is replaced.
     */
    public static Mark mark(ServerPlayer p, ItemStack stack, BlockPos pos, LaserRestore.Limits lim) {
        ServerLevel level = p.level();
        LaserDrills.State s = LaserDrills.of(p);
        String dim = dim(level);
        long now = level.getGameTime();
        LaserRestore.Area a = LaserDrillRestore.area(stack);
        LaserRestore.Corner c = new LaserRestore.Corner(pos.getX(), pos.getY(), pos.getZ());
        if (a != null && a.running()) return Mark.RUNNING;
        if (a == null || !a.dim().equals(dim)) {
            stack.set(LaserDrills.RESTORE_AREA.get(), LaserRestore.Area.marked(dim, c));
            Feedback.bar(p, Feedback.Kind.DONE, K + "first", pos.getX(), pos.getY(), pos.getZ());
            return Mark.FIRST;
        }
        LaserRestore.Limits l = lim.clamped();
        if (!LaserRestore.fits(a.a(), c, l.maxSide())) {
            Feedback.bar(p, Feedback.Kind.FAIL, K + "too_big", LaserRestore.side(a.a(), c), l.maxSide());
            return Mark.TOO_BIG;
        }
        if (s.area != null && fresh(s, now)) {
            Feedback.bar(p, Feedback.Kind.FAIL, K + "busy");
            return Mark.BUSY;
        }
        if (!LaserDrillRestore.source(level, s).supported()) {
            Feedback.bar(p, Feedback.Kind.FAIL, "msg.draconicascension.laser_drill.restore.unsupported");
            return Mark.UNSUPPORTED;
        }
        long id = level.getRandom().nextLong() | 1L; // never 0 (0 is "none")
        LaserRestore.Area job = LaserRestore.Area.start(dim, a.a(), c, id);
        stack.set(LaserDrills.RESTORE_AREA.get(), job);
        s.area = job;
        s.areaTicked = now;
        s.areaSaved = now;
        s.areaRetry = Long.MIN_VALUE;
        newUndo(level, s, job, l);
        Feedback.chat(p, Feedback.from("laser_drill"), Feedback.Kind.DONE, K + "started", job.maxX() - job.minX() + 1, job.maxZ() - job.minZ() + 1,
                job.maxY() - job.minY() + 1);
        LaserDrillUndo.sendInfo(p, s);
        return Mark.STARTED;
    }

    /** A new Undo entry for {@code job} (the last job's goes): none while undo is off. */
    private static void newUndo(ServerLevel level, LaserDrills.State s, LaserRestore.Area job, LaserRestore.Limits l) {
        s.areaUndoId = job.id();
        s.areaUndo = l.undo() > 0 && LaserDrillConfig.undoDigs() > 0 ? new LaserUndo.Entry<>(job.dim(), level.getGameTime(), l.undo()) : null;
    }

    /** Does the player's live job still tick (its drill is with them). */
    private static boolean fresh(LaserDrills.State s, long now) {
        return s.areaTicked != Long.MIN_VALUE && now - s.areaTicked < LaserRestore.AREA_STALE && now >= s.areaTicked;
    }

    /**
     * Sneak + use: stops the drill's running job (the blocks it placed stay; Undo takes them back) or forgets its first
     * corner. False when there was neither.
     */
    public static boolean cancel(ServerPlayer p, ItemStack stack) {
        LaserRestore.Area a = LaserDrillRestore.area(stack);
        if (a == null) {
            Feedback.bar(p, Feedback.Kind.NOTICE, K + "none");
            return false;
        }
        stack.remove(LaserDrills.RESTORE_AREA.get());
        if (!a.running()) {
            Feedback.bar(p, Feedback.Kind.NOTICE, K + "cleared");
            return true;
        }
        LaserDrills.State s = LaserDrills.of(p);
        LaserRestore.Area live = s.area != null && s.area.id() == a.id() ? s.area : a;
        if (s.area != null && s.area.id() == a.id()) s.area = null;
        Feedback.chat(p, Feedback.from("laser_drill"), Feedback.Kind.NOTICE, K + "cancelled", NumberFormat.full(live.placed()), live.percent());
        return true;
    }

    /** Undo took a job back: the job stops (its drill drops it the next time it ticks, wherever it is). */
    static void stop(ServerPlayer p, LaserDrills.State s, long id) {
        if (s.area != null && s.area.id() == id) s.area = null;
        s.areaCancel = id;
        for (InteractionHand h : InteractionHand.values()) {
            ItemStack st = p.getItemInHand(h);
            LaserRestore.Area a = LaserDrillRestore.area(st);
            if (a != null && a.running() && a.id() == id) st.remove(LaserDrills.RESTORE_AREA.get());
        }
    }

    // ------------------------------------------------------------------ the job

    /**
     * One tick of the drill's job, from its inventory tick ({@code held}: in a hand, so it shows its progress now and
     * then). Returns the job as it runs now, or null when there is none (or it just ended). GameTests call it with their
     * own limits.
     */
    public static LaserRestore.@Nullable Area tick(ServerLevel level, ServerPlayer p, ItemStack stack, LaserRestore.Limits lim, boolean held) {
        LaserRestore.Area saved = LaserDrillRestore.area(stack);
        if (saved == null || !saved.running() || !(stack.getItem() instanceof LaserDrillItem drill)) return null;
        LaserDrills.State s = LaserDrills.of(p);
        long now = level.getGameTime();
        if (s.areaCancel != 0 && s.areaCancel == saved.id()) { // Undo took it back
            stack.remove(LaserDrills.RESTORE_AREA.get());
            s.areaCancel = 0;
            return null;
        }
        LaserRestore.Area a = s.area;
        if (a == null || a.id() != saved.id()) {
            if (a != null && fresh(s, now)) return null; // another drill's job runs: this one waits
            a = saved; // picked up again (after a restart or a relog, or the other job ended)
            s.area = a;
            s.areaSaved = now;
            s.areaRetry = Long.MIN_VALUE;
            if (s.areaUndo == null || s.areaUndoId != a.id()) newUndo(level, s, a, lim.clamped()); // Undo covers what it does from here
            Feedback.bar(p, Feedback.Kind.NOTICE, K + "resumed", a.percent());
        }
        s.areaTicked = now;
        LaserRestore.AreaStatus before = a.state();
        a = step(level, p, stack, drill, s, a, lim.clamped(), now);
        if (a == null || a.finished()) {
            if (a != null) finish(p, a);
            stack.remove(LaserDrills.RESTORE_AREA.get());
            s.area = null;
            return null;
        }
        s.area = a;
        if (a.state() != before) {
            tell(p, a);
            stack.set(LaserDrills.RESTORE_AREA.get(), a);
            s.areaSaved = now;
        } else if (now - s.areaSaved >= LaserRestore.AREA_SAVE || now < s.areaSaved) {
            stack.set(LaserDrills.RESTORE_AREA.get(), a); // the tooltip's progress, and what a restart goes on from
            s.areaSaved = now;
        }
        if (held && a.state() == LaserRestore.AreaStatus.RUNNING && now % 40 == 0) progress(p, a);
        return a;
    }

    /** The job's work for one tick; null when it had to end (the seed can't be asked here). */
    private static LaserRestore.@Nullable Area step(ServerLevel level, ServerPlayer p, ItemStack stack, LaserDrillItem drill, LaserDrills.State s,
                                                    LaserRestore.Area a, LaserRestore.Limits l, long now) {
        if (!a.dim().equals(dim(level))) return a.with(LaserRestore.AreaStatus.OTHER_DIMENSION, "");
        if (!LaserModules.active(stack).restore()) return a.with(LaserRestore.AreaStatus.MODULE_OFF, "");
        LaserRestore.AreaStatus st = a.state();
        boolean stopped = st != LaserRestore.AreaStatus.RUNNING && st != LaserRestore.AreaStatus.WAIT_SEED;
        if (stopped && s.areaRetry != Long.MIN_VALUE && now - s.areaRetry < LaserRestore.AREA_RETRY && now >= s.areaRetry) return a;
        s.areaRetry = now;
        SeedTerrain.Source src = LaserDrillRestore.source(level, s);
        if (!src.supported()) {
            Feedback.chat(p, Feedback.from("laser_drill"), Feedback.Kind.FAIL, "msg.draconicascension.laser_drill.restore.unsupported");
            return null;
        }
        // the first loaded chunk on the list; the others wait at the back (never loaded here)
        for (int i = 0; i < a.todo().size() && !loaded(level, s, a.todo().getFirst()); i++) a = a.rotate();
        long k = a.todo().getFirst();
        if (!loaded(level, s, k)) return a.with(LaserRestore.AreaStatus.WAIT_CHUNKS, "");
        // the next chunk's copy is asked for now (made off the server thread), so it is ready when this one is done
        if (a.todo().size() > 1) {
            long next = a.todo().get(1);
            if (loaded(level, s, next)) src.copy(LaserRestore.chunkX(next), LaserRestore.chunkZ(next));
        }
        List<int[]> cols = LaserRestore.chunkColumns(k, a, a.col(), l.columns());
        LaserRestore.Settings set = LaserDrillRestore.effective(stack);
        boolean free = p.getAbilities().instabuild || drill.everything;
        // the drill's store, the inventory, then #476 the linked Rift Vault: a job waiting for items goes on when the Vault has them
        LaserDrillRestore.Filler filler = free ? LaserDrillRestore.FREE : LaserDrillRestore.supply(p, stack, drill.tier);
        long each = free ? 0 : LaserRestore.blockCost(LaserDrillMath.workCost(LaserDrillMath.cost(LaserDrillConfig.tuning(), drill.tier, false),
                LaserDrillConfig.moduleCosts().restore(), LaserModules.active(stack).efficiency()), set.material(), LaserDrillConfig.restoreOriginalPercent());
        LaserDrillRestore.Power power = each <= 0 ? LaserDrillRestore.NO_COST : new LaserDrillRestore.Power() {
            @Override
            public boolean can() {
                return drill.getEnergyStored(stack) >= each;
            }

            @Override
            public void pay() {
                drill.extractEnergy(p, stack, each);
            }
        };
        int yLow = Math.max(level.getMinY(), a.minY()), yHigh = Math.min(level.getMaxY(), a.maxY());
        List<BlockPos> at = new ArrayList<>();
        List<LaserDrillRestore.Placed> put = new ArrayList<>();
        LaserDrillRestore.Done d = LaserDrillRestore.fill(level, p, s, src, cols, yLow, yHigh, set, filler, power,
                l.blocks(), null, 0, at, put);
        record(level, p, s, a, at, put);
        int fromVault = LaserDrillRestore.Placed.fromVault(put); // #476: counted for the progress line (never saved)
        if (s.areaVaultId != a.id()) {
            s.areaVaultId = a.id();
            s.areaFromVault = 0;
        }
        s.areaFromVault += fromVault;
        a = a.plus(d.placed());
        if (d.waiting() > 0) return a.with(LaserRestore.AreaStatus.WAIT_SEED, "");
        if (d.noPower()) return a.with(LaserRestore.AreaStatus.NO_POWER, "");
        if (d.missingItem() != null) return a.with(LaserRestore.AreaStatus.NO_ITEMS, BuiltInRegistries.ITEM.getKey(d.missingItem()).toString());
        if (d.placed() >= l.blocks()) return a.with(LaserRestore.AreaStatus.RUNNING, ""); // the same columns again next tick
        // every spot of these columns is done: the rest were skipped (guarded, not the seed's, protected, no item makes them)
        return a.advance(cols.size(), d.guarded() + d.mismatch() + d.unsure() + d.blocked() + d.missing());
    }

    /** Is chunk {@code key} loaded now (asked without loading it; a GameTest may say a loaded one is not). */
    static boolean loaded(ServerLevel level, LaserDrills.State s, long key) {
        if (s.areaLoaded != null && !s.areaLoaded.test(key)) return false;
        return level.getChunkSource().getChunkNow(LaserRestore.chunkX(key), LaserRestore.chunkZ(key)) != null;
    }

    /** The blocks one tick placed, into the job's Undo (until it is full: the player is told once). */
    private static void record(ServerLevel level, ServerPlayer p, LaserDrills.State s, LaserRestore.Area a, List<BlockPos> at,
                               List<LaserDrillRestore.Placed> put) {
        LaserUndo.Entry<LaserDrillRestore.Placed> e = s.areaUndo;
        if (at.isEmpty() || e == null || s.areaUndoId != a.id()) return;
        boolean full = e.truncated;
        for (int i = 0; i < at.size(); i++) {
            BlockPos q = at.get(i);
            e.add(q.getX(), q.getY(), q.getZ(), put.get(i));
        }
        e.last = level.getGameTime();
        if (!full && e.truncated) Feedback.chat(p, Feedback.from("laser_drill"), Feedback.Kind.NOTICE, K + "undo_full", NumberFormat.full(e.cap));
    }

    // ------------------------------------------------------------------ undo over time

    /** An area job's Undo being taken back, a share a tick ({@link #playerTick}): highest blocks first. */
    static final class TakeBack {
        final LaserUndo.Entry<LaserDrillRestore.Placed> entry;
        final List<Integer> order;
        int next, taken, changed, blocked;

        TakeBack(LaserUndo.Entry<LaserDrillRestore.Placed> entry) {
            this.entry = entry;
            this.order = new ArrayList<>(LaserUndo.order(entry));
            java.util.Collections.reverse(this.order);
        }

        boolean done() {
            return next >= order.size();
        }
    }

    /** Undo of an area job: the job stops now and its blocks go back over the next ticks. */
    static void startTakeBack(ServerPlayer p, LaserDrills.State s, LaserUndo.Entry<LaserDrillRestore.Placed> e) {
        stop(p, s, s.areaUndoId);
        s.areaUndo = null;
        s.areaTakeBack = new TakeBack(e);
        takeBack(p, s); // the first share now
    }

    /** Every server tick of a player: a share of an area Undo in progress. */
    public static void playerTick(ServerPlayer p) {
        if (!p.hasData(LaserDrills.STATE.get())) return;
        LaserDrills.State s = LaserDrills.of(p);
        if (s.areaTakeBack != null) takeBack(p, s);
    }

    /** Takes back the next share ({@code restoreAreaBlocksPerTick} times {@link LaserRestore#AREA_TAKE_BACK}); says how it went at the end. */
    static void takeBack(ServerPlayer p, LaserDrills.State s) {
        TakeBack t = s.areaTakeBack;
        if (t == null) return;
        if (!t.entry.dimension.equals(dim(p.level()))) return; // waits until the player is back in that dimension
        int budget = limits(s).blocks() * LaserRestore.AREA_TAKE_BACK;
        for (int n = 0; n < budget && !t.done(); n++) {
            switch (LaserDrillRestore.takeBackOne(p.level(), p, t.entry, t.order.get(t.next++))) {
                case 0 -> t.taken++;
                case 1 -> t.changed++;
                default -> t.blocked++;
            }
        }
        if (!t.done()) return;
        s.areaTakeBack = null;
        LaserDrillUndo.tell(p, new LaserDrillUndo.Result(LaserDrillUndo.Status.DONE, t.entry.size(), t.taken, 0, 0, t.changed, t.blocked, 0, false,
                java.util.Map.of(), java.util.Map.of(), true));
        LaserDrillUndo.sendInfo(p, s);
    }

    // ------------------------------------------------------------------ telling the player

    /** How far the job is, on the action bar. */
    static void progress(ServerPlayer p, LaserRestore.Area a) {
        LaserDrills.State s = LaserDrills.of(p);
        int fromVault = s.areaVaultId == a.id() ? s.areaFromVault : 0; // #476
        if (fromVault > 0)
            Feedback.bar(p, Feedback.Kind.INFO, K + "progress_vault", a.percent(), NumberFormat.full(a.placed()), NumberFormat.full(fromVault));
        else Feedback.bar(p, Feedback.Kind.INFO, K + "progress", a.percent(), NumberFormat.full(a.placed()));
    }

    /** The job stopped or goes on again: why, on the action bar. */
    static void tell(ServerPlayer p, LaserRestore.Area a) {
        switch (a.state()) {
            case RUNNING -> progress(p, a);
            case NO_ITEMS -> Feedback.bar(p, Feedback.Kind.NOTICE, K + "status.no_items", item(a.missing()));
            default -> Feedback.bar(p, a.state() == LaserRestore.AreaStatus.WAIT_SEED ? Feedback.Kind.NOTICE : Feedback.Kind.FAIL,
                    K + "status." + LaserRestore.AREA_STATUS_KEYS[a.state().ordinal()]);
        }
    }

    /** An item's name from its id (the id itself when it is not known). */
    static Component item(String id) {
        Identifier rl = Identifier.tryParse(id);
        if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl)) return Component.literal(id);
        return new ItemStack(BuiltInRegistries.ITEM.getValue(rl)).getHoverName();
    }

    /** The job is done: what it did, in chat. */
    private static void finish(ServerPlayer p, LaserRestore.Area a) {
        Feedback.chat(p, Feedback.from("laser_drill"), Feedback.Kind.DONE, K + "done", NumberFormat.full(a.placed()), NumberFormat.full(a.skipped()));
    }
}
