package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.weave.WeaveTile.Slot;
import dev.restjack.draconicascension.weave.WeaveTile.WeaveThread;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A Weave crystal's threads (#189) as the Crystal Binder and the old cards make them (#667: moved out of
 * {@link WeaveTile}): make, copy, paste, cut and scroll a thread, and an old card put in.
 */
final class WeaveThreadOps {
    private final WeaveTile tile;

    WeaveThreadOps(WeaveTile tile) {
        this.tile = tile;
    }

    /** "Furnace (top)", "Chest (north side)". */
    private Component faceLabel(BlockPos at, int face) {
        return Component.translatable("msg.draconicascension.weave.thread.where", tile.getLevel().getBlockState(at).getBlock().getName(),
                Component.translatable("weave.draconicascension.face." + face));
    }

    /** What the block at {@code at} offers on {@code face}, for the smart default. */
    private WeaveThreads.Block offers(BlockPos at, Direction face) {
        BlockState st = tile.getLevel().getBlockState(at);
        boolean furnace = tile.getLevel().getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
        boolean items = tile.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, at, face) != null;
        boolean fluids = tile.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK, at, face) != null;
        return new WeaveThreads.Block(furnace, items, fluids, WeaveTile.guessMode(st, face.getOpposite()));
    }

    /** Every end on the network that is on, for the smart colour ({@link WeaveThreads#colour}). */
    private List<WeaveThreads.Used> usedEnds() {
        List<WeaveThreads.Used> l = new ArrayList<>();
        for (WeaveTile t : WeaveNet.collect(tile)) {
            if (!t.io) continue;
            for (int type = 0; type < WeaveSides.TYPES; type++)
                for (int i = 0; i < 6; i++)
                    for (Slot sl : t.parts[type][i])
                        if (sl.on) l.add(new WeaveThreads.Used(t.targetBlock(sl.at), WeaveThreads.faceKind(sl.face), false, type, sl.dir, sl.s.colour()));
            for (WeaveThread th : t.threads)
                for (int type = 0; type < WeaveSides.TYPES; type++)
                    for (Slot sl : th.parts[type])
                        if (sl.on) l.add(new WeaveThreads.Used(th.block, WeaveThreads.faceKind(th.face), true, type, sl.dir, sl.s.colour()));
        }
        return l;
    }

    /**
     * The Crystal Binder, after this crystal was saved on it, clicked face {@code face} of the block at {@code at}
     * (#189). A new face gets a thread: the copied thread's settings when the Binder holds a copy ({@code clip}), else
     * the smart default for the block and face. A face that has a thread already takes the copy, or is fixed when its
     * block changed. Refused: not an I/O or Tap, not the owner, a protected block, too many threads, too far.
     */
    void binderThread(ServerPlayer p, BlockPos at, Direction face, @Nullable CompoundTag clip) {
        if (!tile.io) {
            tile.tell(p, "thread.relay", Feedback.Kind.NOTICE);
            return;
        }
        if (!tile.mayEdit(p)) {
            TeamAccess.tellBlocked(p, tile.ownerName);
            return;
        }
        if (!p.mayBuild() || !tile.getLevel().mayInteract(p, at) || tile.getLevel() instanceof ServerLevel sl
                && (dev.restjack.draconicascension.pedestal.PedestalTravel.blocked(sl, at, p.getUUID(), true, false) || foreignWard(sl, at, p))) {
            tile.tell(p, "thread.protected", Feedback.Kind.FAIL, faceLabel(at, face.ordinal()));
            return;
        }
        Component where = faceLabel(at, face.ordinal());
        int dist = (int) Math.round(Math.sqrt(tile.getBlockPos().distSqr(at)));
        WeaveThread old = tile.threadOn(at, face.ordinal());
        if (old != null) {
            if (clip != null) {
                pasteThread(old, clip);
                tile.tell(p, "thread.pasted", Feedback.Kind.DONE, where);
                tile.sound(true);
            } else if (old.guarded || tile.getLevel().isLoaded(at) && !tile.getLevel().getBlockState(at).isAir() && !tile.getLevel().getBlockState(at).getBlock().getDescriptionId().equals(old.block)) {
                if (tile.getLevel().isLoaded(at) && !tile.getLevel().getBlockState(at).isAir()) old.block = tile.getLevel().getBlockState(at).getBlock().getDescriptionId();
                old.guarded = false; // #192: the player may use it now; the next timed check looks again for the owner
                tile.changed();
                tile.tell(p, "thread.fixed", Feedback.Kind.DONE, where);
                tile.sound(true);
            } else tile.tell(p, "thread.exists", Feedback.Kind.NOTICE, where);
            return;
        }
        WeaveLogic.Tuning u = tile.tuning();
        if (tile.threads.size() >= u.remotes()[tile.tier]) {
            tile.tell(p, "thread.full", Feedback.Kind.FAIL, u.remotes()[tile.tier], Component.translatable("screen.draconicascension.weave.tier." + tile.tier));
            return;
        }
        if (!WeaveLogic.remoteInRange(u, tile.tier, tile.getBlockPos().distSqr(at))) {
            tile.tell(p, "thread.far", Feedback.Kind.FAIL, dist, u.remoteRange()[tile.tier]);
            return;
        }
        String block = tile.getLevel().getBlockState(at).getBlock().getDescriptionId();
        WeaveThread th = new WeaveThread(at, face.ordinal(), block);
        Component what;
        if (clip != null) {
            pasteThread(th, clip);
            what = Component.translatable("msg.draconicascension.weave.thread.copy");
        } else {
            WeaveThreads.End e = WeaveThreads.smart(offers(at, face), face.ordinal());
            if (e == WeaveThreads.NOTHING || e.type() < 0) {
                tile.tell(p, "thread.nothing", Feedback.Kind.NOTICE, where);
                return;
            }
            if (e.equals(WeaveThreads.NEEDS_POWER)) {
                tile.tell(p, "thread.power", Feedback.Kind.NOTICE, where);
                return;
            }
            int c = WeaveThreads.colour(block, face.ordinal(), e, usedEnds(), dye -> WeaveLogic.colourAllowed(u, tile.tier, dye), tile.freeColour());
            Slot sl = th.parts[e.type()][e.dir()];
            sl.on = sl.cset = true;
            sl.s = sl.s.with(WeaveCard.Settings.WIRELESS, e.dir() == WeaveSides.OUT, c);
            if (e.fuel()) sl.flow = sl.flow.withFilterMode(1).withFilter(List.of(WeaveThreads.FUEL_TAG));
            what = Component.translatable("msg.draconicascension.weave.thread.end", WeaveCard.typeName(e.type()),
                    Component.translatable("screen.draconicascension.weave." + (e.dir() == WeaveSides.OUT ? "out" : "in")), tile.colourLabel(c),
                    e.fuel() ? Component.translatable("msg.draconicascension.weave.thread.fuel") : Component.empty());
        }
        tile.threads.add(th);
        WeaveNet.watch(tile.getLevel(), th.at, tile.getBlockPos());
        tile.changed();
        tile.tell(p, "thread.made", Feedback.Kind.DONE, where, what, dist);
        tile.sound(true);
    }

    /**
     * #189: the block sits in a chunk an active Ward Crystal guards for someone who is not the player, their team or an
     * FTB ally (the Rift Magnet's rule, #14 / #135): no thread reaches into it.
     */
    /**
     * GameTests only: while above 0, {@link #foreignWard} answers false. All GameTests run at once side by side, and an
     * unowned running Ward Crystal in another test (a creative one) protects its chunks from every player, which made the
     * built-in link tests refuse their link at random. Set and cleared around one call on the server thread.
     */
    static int ignoreWardsForTest;

    static boolean foreignWard(ServerLevel level, BlockPos at, ServerPlayer p) {
        if (ignoreWardsForTest > 0) return false;
        for (dev.restjack.draconicascension.ward.WardCrystalTile w : dev.restjack.draconicascension.ward.WardIndex.at(level, at.getX() >> 4, at.getZ() >> 4))
            if (w.active() && !TeamAccess.who(w.owner(), p).friend()) return true;
        return false;
    }

    /** #189: a thread's settings, for the Binder's copy: each type's two directions, as a side saves them. */
    @Nullable CompoundTag copyThread(BlockPos at, int face) {
        WeaveThread th = tile.threadOn(at, face);
        if (th == null) return null;
        CompoundTag t = new CompoundTag();
        for (int type = 0; type < WeaveSides.TYPES; type++) {
            CompoundTag ty = new CompoundTag();
            ty.put("in", WeaveSave.saveDir(th.parts[type][WeaveSides.IN]));
            ty.put("out", WeaveSave.saveDir(th.parts[type][WeaveSides.OUT]));
            t.put(WeaveSides.TYPE_KEYS[type], ty);
        }
        return t;
    }

    /** A copied thread's settings onto {@code th}; items and fluids keep its own face, a colour above this tier becomes a free one. */
    private void pasteThread(WeaveThread th, CompoundTag clip) {
        for (int type = 0; type < WeaveSides.TYPES; type++) {
            CompoundTag ty = clip.getCompoundOrEmpty(WeaveSides.TYPE_KEYS[type]);
            for (int dir = 0; dir < 2; dir++) {
                Slot sl = th.parts[type][dir];
                WeaveSave.loadDir(sl, ty.getCompoundOrEmpty(dir == WeaveSides.IN ? "in" : "out"), WeaveCard.Settings.WIRELESS);
                sl.face = th.face;
                sl.set = true;
                if (type == WeaveSides.REDSTONE && dir == WeaveSides.OUT) sl.on = false; // a thread can't power a block
                if (!WeaveLogic.colourAllowed(tile.tuning(), tile.tier, sl.s.colour())) sl.s = sl.s.with(sl.s.target(), sl.s.out(), tile.freeColour());
                sl.st.target = -1;
                sl.st.output = 0;
            }
        }
        tile.changed();
    }

    /** Cuts thread {@code k}. */
    void cut(int k) {
        WeaveThread th = tile.threads.remove(k);
        if (tile.threadOn(th.at, th.face) == null && tile.threads.stream().noneMatch(o -> o.at.equals(th.at))) WeaveNet.unwatch(tile.getLevel(), th.at, tile.getBlockPos());
        tile.changed();
    }

    /**
     * #189: in-world quick change while holding the Binder on a threaded face: scroll steps the thread's type that is
     * on (else the one its block offers) through Off, In and Out; sneak-scroll steps its colour. Returns the new state
     * for the action bar, or null when nothing changed.
     */
    @Nullable Component scrollThread(ServerPlayer p, BlockPos at, int face, int d, boolean colour) {
        WeaveThread th = tile.threadOn(at, face);
        if (th == null) return null;
        int type = stepThread(p, th, d, colour);
        return type < 0 ? null : threadLine(th, type);
    }

    /**
     * #191: scroll with the Binder on the crystal itself. The player picks thread {@code k} with sneak-scroll (the pick
     * stays on the client); plain scroll steps its mode as {@link #scrollThread} does on its face. {@code d} 0 only
     * shows it. Returns "Thread 2/4 · Furnace (top) · Items In · Red", or null when nothing changed.
     */
    @Nullable Component scrollPicked(ServerPlayer p, int k, int d) {
        if (!tile.io || k < 0 || k >= tile.threads.size()) return null;
        WeaveThread th = tile.threads.get(k);
        int type = d == 0 ? scrollType(th) : stepThread(p, th, d, false);
        return type < 0 ? null : pickLine(k, th, type);
    }

    /** The type scroll changes on a thread: the first that is on (items, fluids, redstone), else the one its block offers. */
    private int scrollType(WeaveThread th) {
        for (int t : new int[]{WeaveSides.ITEMS, WeaveSides.FLUIDS, WeaveSides.ENERGY, WeaveSides.REDSTONE}) if (th.mode(t) != WeaveSides.OFF) return t;
        WeaveThreads.End e = tile.getLevel().isLoaded(th.at) ? WeaveThreads.smart(offers(th.at, Direction.values()[th.face]), th.face) : WeaveThreads.NOTHING;
        return e.type() < 0 ? WeaveSides.ITEMS : e.type();
    }

    /** One scroll step on thread {@code th}: its mode, or (sneak on its face) its colour. Returns the type changed, or -1 when nothing changed. */
    private int stepThread(ServerPlayer p, WeaveThread th, int d, boolean colour) {
        if (!tile.mayEdit(p)) {
            TeamAccess.tellBlocked(p, tile.ownerName);
            return -1;
        }
        int type = scrollType(th);
        int row = 6 + tile.threads.indexOf(th);
        if (colour) {
            int m = th.mode(type);
            if (m == WeaveSides.OFF) return -1;
            Slot sl = th.parts[type][WeaveSides.hasIn(m) ? WeaveSides.IN : WeaveSides.OUT];
            int c = WeaveLogic.nextColour(tile.tuning(), tile.tier, sl.s.colour(), d);
            sl.cset = true;
            if (sl.moves()) {
                sl.s = sl.s.with(sl.s.target(), sl.s.out(), c);
                tile.changed();
            } else tile.setSlot(sl, sl.s.with(sl.s.target(), sl.s.out(), c));
        } else tile.actions.setMode(type, row, WeaveThreads.scrollMode(type, th.mode(type), d));
        return type;
    }

    /** #191: "Thread 2/4 · Furnace (top) · Items In · Red", or "... · Items Off". */
    private Component pickLine(int k, WeaveThread th, int type) {
        int m = th.mode(type);
        Component state;
        if (m == WeaveSides.OFF) state = Component.translatable("msg.draconicascension.weave.thread.off", WeaveCard.typeName(type));
        else {
            Slot sl = th.parts[type][WeaveSides.hasIn(m) ? WeaveSides.IN : WeaveSides.OUT];
            state = Component.translatable("msg.draconicascension.weave.thread.pick.on", WeaveCard.typeName(type),
                    Component.translatable("screen.draconicascension.weave." + (sl.dir == WeaveSides.OUT ? "out" : "in")), tile.colourLabel(sl.s.colour()));
        }
        return Component.translatable("msg.draconicascension.weave.thread.pick", k + 1, tile.threads.size(), faceLabel(th.at, th.face), state);
    }

    /** "Furnace (top): Items Out on Raw ore", or "...: Items Off". */
    private Component threadLine(WeaveThread th, int type) {
        int m = th.mode(type);
        Component state;
        if (m == WeaveSides.OFF) state = Component.translatable("msg.draconicascension.weave.thread.off", WeaveCard.typeName(type));
        else {
            Slot sl = th.parts[type][WeaveSides.hasIn(m) ? WeaveSides.IN : WeaveSides.OUT];
            state = Component.translatable("msg.draconicascension.weave.thread.end", WeaveCard.typeName(type),
                    Component.translatable("screen.draconicascension.weave." + (sl.dir == WeaveSides.OUT ? "out" : "in")), tile.colourLabel(sl.s.colour()), Component.empty());
        }
        return Component.translatable("msg.draconicascension.weave.thread.state", faceLabel(th.at, th.face), state);
    }

    /**
     * An old card item clicked on an I/O (#189): it makes a thread with the card's settings (the card is kept; threads
     * are made with the Crystal Binder now, and the card has no recipe).
     */
    boolean insert(ItemStack held, ServerPlayer p) {
        if (!tile.io || !(held.getItem() instanceof WeaveCard card)) return false;
        if (!tile.mayEdit(p)) {
            TeamAccess.tellBlocked(p, tile.ownerName);
            return true;
        }
        WeaveCard.Remote r = WeaveCard.remote(held);
        WeaveLogic.Tuning u = tile.tuning();
        if (r.at() == null) {
            tile.tell(p, "card_unset", Feedback.Kind.NOTICE);
            return true;
        }
        if (r.at().dimension() != tile.getLevel().dimension()) {
            tile.tell(p, "card_other_dimension", Feedback.Kind.FAIL);
            return true;
        }
        if (!WeaveLogic.remoteInRange(u, tile.tier, tile.getBlockPos().distSqr(r.at().pos()))) {
            tile.tell(p, "thread.far", Feedback.Kind.FAIL, (int) Math.round(Math.sqrt(tile.getBlockPos().distSqr(r.at().pos()))), u.remoteRange()[tile.tier]);
            return true;
        }
        if (!tile.mayThread(p, r.at().pos())) { // #664: the Binder's protection rules apply to old cards too
            tile.tell(p, "thread.protected", Feedback.Kind.FAIL, faceLabel(r.at().pos(), r.face()));
            return true;
        }
        if (tile.threads.size() >= u.remotes()[tile.tier] && tile.threadOn(r.at().pos(), r.face()) == null) {
            tile.tell(p, "thread.full", Feedback.Kind.FAIL, u.remotes()[tile.tier], Component.translatable("screen.draconicascension.weave.tier." + tile.tier));
            return true;
        }
        int c = WeaveLogic.colourAllowed(u, tile.tier, r.colour()) ? r.colour() : WeaveLogic.ORDER[0];
        WeaveThread th = cardThread(r.at().pos(), card.type, r.face(), c, r.invert(), r.flow());
        if (tile.getLevel().isLoaded(th.at) && th.block.isEmpty()) th.block = tile.targetBlock(th.at);
        WeaveNet.watch(tile.getLevel(), th.at, tile.getBlockPos());
        tile.changed();
        tile.tell(p, "card_thread", Feedback.Kind.DONE, faceLabel(th.at, th.face));
        tile.sound(true);
        return true;
    }

    /**
     * #189: an old card's settings as a thread end ({@link WeaveThreads#cardEnd}): on the thread to the same face when
     * that end is free, else on a new thread (an old save may have more than the tier allows: nothing is lost).
     */
    WeaveThread cardThread(BlockPos at, String kind, int face, int colour, boolean invert, WeaveCard.Flow flow) {
        int[] end = WeaveThreads.cardEnd(kind, flow.mode());
        int type = end[0], dir = end[1];
        WeaveThread th = null;
        for (WeaveThread o : tile.threads) if (o.at.equals(at) && o.face == face && !o.parts[type][dir].on) th = o;
        if (th == null) {
            th = new WeaveThread(at, face, "");
            tile.threads.add(th);
        }
        Slot sl = th.parts[type][dir];
        sl.on = sl.cset = sl.set = true;
        sl.s = new WeaveCard.Settings(WeaveCard.Settings.WIRELESS, dir == WeaveSides.OUT, colour, invert, 0, false, 0, 0);
        if (sl.moves()) sl.flow = dir == WeaveSides.IN ? flow.withMode(WeaveLogic.IN) : flow;
        return th;
    }
}
