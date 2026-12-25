package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.weave.WeaveTile.Slot;
import dev.restjack.draconicascension.weave.WeaveTile.WeaveThread;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The Weave crystal's GameTest hooks (#667: moved out of {@link WeaveTile}). They set or read a crystal's state as the
 * screen, the Binder or a player would, without a player. The dev showcase and screen shots use them too.
 */
public final class WeaveTestAccess {
    private final WeaveTile tile;

    WeaveTestAccess(WeaveTile tile) {
        this.tile = tile;
    }

    /** #487 GameTests: set the Control as the screen does, and read the signal now. */
    public void redstoneForTest(int code) {
        tile.redstone = dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.load(code);
        if (tile.getLevel() != null) tile.signal = tile.getLevel().hasNeighborSignal(tile.getBlockPos());
    }

    /** #670 GameTests: put a logic card with settings {@code s} in, as a right-click with the card does. */
    public void logicForTest(ServerPlayer p, WeaveGates.Settings s) {
        ItemStack it = new ItemStack(Weave.LOGIC_CARD.get());
        WeaveLogicCardItem.setSettings(it, s);
        tile.logic.insert(it, p);
    }

    /** #670 GameTests: the logic cards in slot order (the live list). */
    public java.util.List<WeaveGates.Card> logicCards() {
        return tile.logic.cards;
    }

    /** #670 GameTests: a Logic view click on card {@code i} ({@code ggate}, {@code gn}, {@code gtake} ...). */
    public void logicClick(ServerPlayer p, String a, int i, int d) {
        logicClickId(p, a, i >= 0 && i < tile.logic.cards.size() ? tile.logic.cards.get(i).id : -1, d);
    }

    /** #685 GameTests: a Logic view click naming the card by its id, as the screen sends it. */
    public void logicClickId(ServerPlayer p, String a, int id, int d) {
        com.google.gson.JsonObject m = new com.google.gson.JsonObject();
        m.addProperty("a", a);
        m.addProperty("id", id);
        m.addProperty("d", d);
        tile.action(p, m);
    }

    /** #223 tests: waiting to recompute its network. */
    public boolean dirtyForTest() {
        return tile.dirty;
    }

    /** Test hook: set a side's redstone as the screen does (the player picked it): In, or Out. */
    public void sideForTest(Direction d, boolean out, int colour) {
        int i = d.ordinal();
        tile.actions.setMode(WeaveSides.REDSTONE, i, out ? WeaveSides.MODE_OUT : WeaveSides.MODE_IN);
        Slot sl = tile.parts[WeaveSides.REDSTONE][i][out ? WeaveSides.OUT : WeaveSides.IN];
        sl.cset = true;
        tile.setSlot(sl, sl.s.with(i, out, colour));
    }

    /** Test hook: set a side's redstone Out options. */
    public void sideForTest(Direction d, WeaveCard.Settings s) {
        int i = d.ordinal();
        tile.actions.setMode(WeaveSides.REDSTONE, i, s.out() ? WeaveSides.MODE_OUT : WeaveSides.MODE_IN);
        Slot sl = tile.parts[WeaveSides.REDSTONE][i][s.out() ? WeaveSides.OUT : WeaveSides.IN];
        sl.cset = true;
        tile.setSlot(sl, s.with(i, s.out(), s.colour()));
    }

    /** Test hook (#187): a side's type to a mode with its In and Out colours, as the screen sets them. */
    public void sideModeForTest(int type, Direction d, int mode, int inColour, int outColour) {
        int i = d.ordinal();
        for (int dir = 0; dir < 2; dir++) {
            Slot sl = tile.parts[type][i][dir];
            sl.cset = true;
            sl.s = sl.s.with(i, dir == WeaveSides.OUT, dir == WeaveSides.IN ? inColour : outColour);
        }
        tile.actions.setMode(type, i, mode);
    }

    /** What one direction of a side's type holds (#187 tests). */
    public record DirState(boolean on, int colour, boolean invert, int power, int speed, int face, boolean set, WeaveCard.Flow flow, WeaveCard.Settings settings) {}

    public DirState dirState(int type, Direction d, int dir) {
        Slot sl = tile.parts[type][d.ordinal()][dir];
        return new DirState(sl.on, sl.s.colour(), sl.s.invert(), sl.power, sl.speed, sl.face, sl.set, sl.flow, sl.s);
    }

    /** Test hook (#187): a direction's speed, or a redstone Out's power level. */
    public void speedForTest(int type, Direction d, int dir, int speed) {
        tile.parts[type][d.ordinal()][dir].speed = WeaveSides.speed(speed);
        tile.changed();
    }

    /** Test hook: the owner (normally the first player to use the screen). */
    public void ownerForTest(UUID who) {
        tile.owner = who;
        tile.changed();
    }

    /** Test hook: link two crystals without a binder (no range check). */
    public void linkForTest(WeaveTile other) {
        tile.addLink(other.getBlockPos());
        other.addLink(tile.getBlockPos());
        tile.changed();
        other.changed();
    }

    /** Test hook (#189): a thread to face {@code face} of {@code target} moving items or fluids with {@code flow}, without a player. */
    public void moverForTest(boolean fluid, BlockPos target, Direction face, int colour, WeaveCard.Flow flow) {
        WeaveThread th = tile.threadOps.cardThread(target.immutable(), fluid ? WeaveCard.FLUID : WeaveCard.ITEM, face.ordinal(), colour, false, flow);
        if (th.block.isEmpty()) th.block = tile.targetBlock(th.at);
        WeaveNet.watch(tile.getLevel(), th.at, tile.getBlockPos());
        tile.changed();
    }

    /** WeaveThread k's target, face and one direction (#189 tests). */
    public BlockPos threadTarget(int k) {
        return tile.threads.get(k).at;
    }

    public int threadFace(int k) {
        return tile.threads.get(k).face;
    }

    public DirState threadDir(int k, int type, int dir) {
        Slot sl = tile.threads.get(k).parts[type][dir];
        return new DirState(sl.on, sl.s.colour(), sl.s.invert(), sl.pace(), sl.pace(), sl.face, sl.set, sl.flow, sl.s);
    }

    /** Old card items waiting to drop on the first tick (#189 tests). */
    public int looseCount() {
        return tile.loose.stream().mapToInt(ItemStack::getCount).sum();
    }

    /** Test hook (#669): the Binder's click on a block with a built-in crystal, with this Relay saved, as a player. */
    public void builtInForTest(ServerPlayer p, BlockPos at) {
        WeaveBuiltIn node = WeaveBuiltIns.at(tile.getLevel(), at);
        if (node == null) return;
        // another test's unowned running Ward Crystal next to this test's area must not refuse the link
        WeaveThreadOps.ignoreWardsForTest++;
        try {
            tile.toggleBuiltIn(at.immutable(), node, p);
        } finally {
            WeaveThreadOps.ignoreWardsForTest--;
        }
    }

    /** Test hook (#669): built-in block {@code bi}'s port {@code k} on with colour {@code colour}, as the screen's clicks do. */
    public void portForTest(ServerPlayer p, int bi, int k, int colour) {
        com.google.gson.JsonObject m = new com.google.gson.JsonObject();
        m.addProperty("a", "bon");
        m.addProperty("id", builtInId(bi));
        m.addProperty("k", k);
        m.addProperty("v", true);
        tile.action(p, m);
        m.addProperty("a", "bcol");
        m.addProperty("c", colour);
        tile.action(p, m);
    }

    /** #685: the row id of built-in block {@code bi} (the screen's clicks name it by this). */
    public int builtInId(int bi) {
        return tile.builtIns.get(bi).id;
    }

    /** #685 GameTests: a Relay screen click on a built-in block by its row id ({@code bunlink}, {@code bon}, {@code bcol}). */
    public void builtInClick(ServerPlayer p, String a, int id, int k) {
        com.google.gson.JsonObject m = new com.google.gson.JsonObject();
        m.addProperty("a", a);
        m.addProperty("id", id);
        m.addProperty("k", k);
        tile.action(p, m);
    }

    /** #669: port {@code k} of built-in block {@code bi}: what it reads or gives, and whether it is broken. */
    public int[] portState(int bi, int k) {
        Slot sl = tile.builtIns.get(bi).ports[k];
        return new int[]{sl.on ? 1 : 0, sl.s.colour(), sl.moves() ? sl.reading : sl.s.out() ? sl.st.output : sl.reading, sl.broken ? 1 : 0};
    }

    /** Test hook (#189): the Binder's click on a face, as a player. */
    public void binderForTest(ServerPlayer p, BlockPos at, Direction face, @Nullable CompoundTag clip) {
        tile.threadOps.binderThread(p, at, face, clip);
    }

    /** Test hook (#185): a side's item or fluid part on, as the screen sets it: an In flow on the In direction, else on Out. */
    public void sidePartForTest(Direction d, boolean fluid, int colour, WeaveCard.Flow flow) {
        int type = fluid ? WeaveSides.FLUIDS : WeaveSides.ITEMS, dir = WeaveSides.oldDirection(false, false, flow.mode());
        Slot sl = tile.parts[type][d.ordinal()][dir];
        sl.on = sl.set = sl.cset = true;
        sl.flow = flow;
        sl.s = sl.s.with(sl.s.target(), sl.s.out(), colour);
        tile.changed();
    }

    /** Test hook (#185): a side's item or fluid part as one: {on, flow mode, colour, face} of its In direction when on, else Out. */
    public int[] sidePartState(Direction d, boolean fluid) {
        Slot sl = tile.sidePart(d.ordinal(), fluid ? WeaveSides.FLUIDS : WeaveSides.ITEMS);
        return new int[]{sl.on ? 1 : 0, sl.flow.mode(), sl.s.colour(), sl.face};
    }

    /** Test hook (#228): an energy thread to face {@code face} of {@code target}, In (takes from the block) or Out, on {@code colour}. */
    public void energyThreadForTest(BlockPos target, Direction face, int colour, boolean in) {
        int dir = in ? WeaveSides.IN : WeaveSides.OUT;
        WeaveThread th = null;
        for (WeaveThread o : tile.threads) if (o.at.equals(target) && o.face == face.ordinal() && !o.parts[WeaveSides.ENERGY][dir].on) th = o;
        if (th == null) {
            th = new WeaveThread(target.immutable(), face.ordinal(), "");
            tile.threads.add(th);
        }
        Slot sl = th.parts[WeaveSides.ENERGY][dir];
        sl.on = sl.cset = sl.set = true;
        sl.s = new WeaveCard.Settings(WeaveCard.Settings.WIRELESS, !in, colour, false, 0, false, 0, 0);
        sl.flow = WeaveCard.Flow.DEFAULT.withMode(in ? WeaveLogic.IN : WeaveLogic.OUT);
        if (th.block.isEmpty()) th.block = tile.targetBlock(th.at);
        WeaveNet.watch(tile.getLevel(), th.at, tile.getBlockPos());
        tile.changed();
    }

    /** Test hook (#228): {@link WeaveTile#lone} and {@link WeaveTile#energyFar} of a side's energy direction. */
    public boolean[] energyLoneFarForTest(Direction d, int dir) {
        Slot sl = tile.parts[WeaveSides.ENERGY][d.ordinal()][dir];
        return new boolean[]{tile.lone(sl), tile.energyFar(sl)};
    }

    /** Test hook (#682): the Relay's slow check and a network pass now, as its next ticks would run them. */
    public void passForTest() {
        tile.checkBuiltIns();
        WeaveNet.recompute(tile);
    }

    /** Test hook: run every item and fluid In card now. */
    public void moveForTest() {
        tile.moveAll();
    }

    /** Test hook (#189): a redstone In thread reading {@code target} without a player. */
    public void wirelessForTest(BlockPos target, int colour) {
        WeaveThread th = tile.threadOps.cardThread(target.immutable(), WeaveCard.REDSTONE, Direction.UP.ordinal(), colour, false, WeaveCard.Flow.DEFAULT);
        if (th.block.isEmpty()) th.block = tile.targetBlock(th.at);
        WeaveNet.watch(tile.getLevel(), target, tile.getBlockPos());
        tile.changed();
    }
}
