package dev.restjack.draconicascension.weave;

import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.IChangeListener;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.IRedstoneEmitter;
import com.brandon3055.brandonscore.lib.ITilePlaceListener;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.gadget.GadgetNet;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.UiSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Weave Relay / Weave I/O block entity (#80). Both keep Weave links (both ends list each other). The I/O has six sides;
 * each side has, for redstone, items and fluids (#185), a mode (Off, In, Out or Both) with an In colour and an Out
 * colour, and each direction its own settings (#187: filter, speed, priority, order; redstone Invert and power). A
 * side's redstone is guessed from the touching block until the player sets it (a lever is In, a lamp is Out). Wireless
 * cards read a block further away. Redstone: In sides and cards put their power on a colour, {@link WeaveNet#recompute}
 * takes the strongest per colour across the network, Out sides give it out. Items and fluids: {@link WeaveMover}.
 */
public class WeaveTile extends TileBCore implements IInteractTile, ITilePlaceListener, IRedstoneEmitter, IChangeListener,
        GadgetNet.Screen, dev.restjack.draconicascension.team.Owned {
    private static final int NAME_MAX = 32;
    private final int tier;
    private final boolean io;
    /** #185: a Weave Tap, the one-sided I/O on a block's face (its one side faces that block). */
    private final boolean tap;

    // saved
    private final List<BlockPos> links = new ArrayList<>();
    /**
     * #187: each side's redstone, items and fluids ({@link WeaveSides#TYPES}), In and Out apart:
     * {@code parts[type][side][dir]}. A direction that is on is a working end; the side's mode is which are on.
     */
    private final Slot[][][] parts = new Slot[WeaveSides.TYPES][6][2];
    private final List<Slot> cards = new ArrayList<>();
    private final List<ItemStack> loose = new ArrayList<>(); // old side cards (before sides had settings), dropped on the first tick
    private String name = "";
    private final String[] chanNames = new String[WeaveLogic.COLOURS];
    private UUID owner;
    private String ownerName = "";
    private boolean locked;
    private int cmpColour = DyeColor.RED.getId();

    // runtime (channels and lit also go to the client for the renderer)
    private int[] channels = new int[WeaveLogic.COLOURS];
    private final int[] sideOut = new int[6];
    private boolean dirty = true;
    private long nextWake = -1;
    private int lastCmp = -1, netSize = 1;
    private long lastSound = -1;
    /** The Weave this crystal was last worked out with ({@link WeaveNet#recompute}); item and fluid cards move over it. */
    private List<WeaveTile> weave = List.of();

    /**
     * One direction of one side's type (#187; stack null) or one wireless card (reads {@code at}). A redstone card is
     * In only; an item or fluid card (#69) works on face {@code face} of {@code at} with its {@link WeaveCard.Flow}. A
     * side part's flow mode is always In for its In direction, Out or Stock for its Out direction.
     */
    static final class Slot {
        final ItemStack stack;
        final BlockPos at;
        final String kind;
        /** {@link WeaveSides#IN} or {@link WeaveSides#OUT} for a side part, -1 for a card. */
        final int dir;
        int face = 1;
        WeaveCard.Flow flow = WeaveCard.Flow.DEFAULT;
        int turn; // round-robin: moves so far
        WeaveCard.Settings s;
        boolean on, set; // on: this direction works; set: the player picked the side's mode (no more guessing)
        /** The player picked this direction's colour (a direction turned on without one gets a free colour). */
        boolean cset;
        /** #187: speed ({@link WeaveSides#MAX}..SLOW), and a redstone Out's power level (0 = the strength as it is). */
        int speed, power;
        /** What this Out end took in the current move window (only counted below Max speed). */
        int got;
        long gotWin = -1;
        final RedstoneChannels.State st = new RedstoneChannels.State();
        int reading;
        boolean broken;

        /** #187: one direction of side {@code side}'s {@code kind} part, working on the block it touches ({@code at}), Off until set. */
        Slot(String kind, BlockPos at, int side, int dir) {
            stack = null;
            this.at = at;
            this.kind = kind;
            this.dir = dir;
            face = Direction.values()[side].getOpposite().ordinal();
            s = WeaveCard.Settings.DEFAULT.with(side, dir == WeaveSides.OUT, WeaveCard.Settings.DEFAULT.colour());
            flow = WeaveCard.Flow.DEFAULT.withMode(dir == WeaveSides.IN ? WeaveLogic.IN : WeaveLogic.OUT);
        }

        Slot(ItemStack stack, BlockPos at, int colour, boolean invert) {
            this.stack = stack;
            this.at = at;
            kind = stack.getItem() instanceof WeaveCard c ? c.type : WeaveCard.REDSTONE;
            dir = -1;
            on = true;
            s = new WeaveCard.Settings(WeaveCard.Settings.WIRELESS, false, colour, invert, 0, false, 0, 0);
        }

        boolean in() { return on && !s.out(); }
        boolean out() { return on && s.out(); }
        boolean moves() { return !kind.equals(WeaveCard.REDSTONE); }
        boolean fluid() { return kind.equals(WeaveCard.FLUID); }
        /** An item or fluid end that takes from its block (In). */
        boolean takes() { return on && moves() && flow.mode() == WeaveLogic.IN; }

        /** The redstone Out rules, with the power level. */
        RedstoneChannels.Out outRules() {
            return new RedstoneChannels.Out(s.invert(), s.threshold(), s.toggle(), s.pulse(), s.delay(), power);
        }
    }

    private static final String[] KINDS = {WeaveCard.REDSTONE, WeaveCard.ITEM, WeaveCard.FLUID};

    /** The wireless cards (item and fluid cards included). */
    List<Slot> cardSlots() {
        return cards;
    }

    /** One direction of side {@code side}'s {@code type} (#187). */
    Slot part(int type, int side, int dir) {
        return parts[type][side][dir];
    }

    /** Side {@code side}'s mode for {@code type}: which directions are on. */
    public int sideMode(int type, int side) {
        return WeaveSides.mode(parts[type][side][WeaveSides.IN].on, parts[type][side][WeaveSides.OUT].on);
    }

    /** Every side direction that is on, redstone first, In before Out. */
    private List<Slot> onParts() {
        List<Slot> l = new ArrayList<>();
        if (!io) return l;
        for (Slot[][] type : parts)
            for (Slot[] side : type)
                for (Slot sl : side) if (sl.on) l.add(sl);
        return l;
    }

    /** #185 / #187: everything here that moves items or fluids: item and fluid cards, and the side directions that are on. */
    List<Slot> movers() {
        List<Slot> l = new ArrayList<>();
        if (!io) return l;
        for (Slot sl : cards) if (sl.moves()) l.add(sl);
        for (Slot sl : onParts()) if (sl.moves()) l.add(sl);
        return l;
    }

    /** Side {@code side}'s part of {@code type} (0 redstone, 1 items, 2 fluids) as one slot: the In direction when it is on, else the Out one. */
    Slot sidePart(int side, int type) {
        Slot in = parts[type][side][WeaveSides.IN], out = parts[type][side][WeaveSides.OUT];
        return in.on || !out.on ? in : out;
    }

    /** The side a Weave Tap faces (its block), or -1 for a Relay or I/O. */
    public int tapSide() {
        if (!tap) return -1;
        BlockState st = getBlockState();
        return st.hasProperty(WeaveTapBlock.FACING) ? st.getValue(WeaveTapBlock.FACING).ordinal() : Direction.DOWN.ordinal();
    }

    public boolean tap() {
        return tap;
    }

    /** A side the player may set: every side of an I/O, only the facing side of a Tap. */
    boolean sideUsable(int side) {
        return io && (!tap || side == tapSide());
    }

    public WeaveTile(BlockPos pos, BlockState state) {
        super(Weave.TILE.get(), pos, state);
        tier = state.getBlock() instanceof WeaveBlock b ? b.tier : 0;
        io = state.getBlock() instanceof WeaveBlock b && b.io;
        tap = state.getBlock() instanceof WeaveTapBlock;
        Arrays.fill(chanNames, "");
        resetParts();
    }

    /** Every side direction back to Off with the default settings. */
    private void resetParts() {
        for (int type = 0; type < WeaveSides.TYPES; type++)
            for (int i = 0; i < 6; i++)
                for (int dir = 0; dir < 2; dir++)
                    parts[type][i][dir] = new Slot(KINDS[type], worldPosition.relative(Direction.values()[i]).immutable(), i, dir);
    }

    public int tier() { return tier; }
    public boolean io() { return io; }
    public List<BlockPos> links() { return links; }
    public int wirelessCount() { return cards.size(); }
    public int[] channels() { return channels; }
    public String networkName() { return name; }
    public String channelName(int dye) { return chanNames[dye]; }
    /** Rows: the six sides, then the wireless cards. */
    public int rowCount() { return 6 + cards.size(); }
    public int netSize() { return netSize; }

    private WeaveLogic.Tuning tuning() {
        return WeaveConfig.tuning();
    }

    /** Recompute the network on this crystal's next tick (neighbour, remote target, card or link change). */
    public void markDirty() {
        dirty = true;
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel)) return;
        if (!loose.isEmpty()) {
            for (ItemStack it : loose) Block.popResource(level, worldPosition, it);
            loose.clear();
        }
        if (guessAll) {
            guessAll = false;
            for (Direction d : Direction.values()) guess(d);
        }
        if (dirty) {
            dirty = false;
            WeaveNet.recompute(this);
        } else if (nextWake >= 0 && level.getGameTime() >= nextWake) {
            runTimers(level.getGameTime());
        }
        // #69: item and fluid In cards, spread over the ticks by position
        if (io && (level.getGameTime() + worldPosition.asLong()) % WeaveLogic.MOVE_TICKS == 0) moveAll();
    }

    private void moveAll() {
        for (Slot sl : movers()) {
            if (!sl.takes()) continue;
            sl.broken = level.isLoaded(sl.at) && level.getBlockState(sl.at).isAir();
            sl.reading = sl.broken ? 0 : WeaveMover.move((ServerLevel) level, this, sl, weave.isEmpty() ? List.of(this) : weave);
        }
    }

    @Override
    public void onNeighborChange(BlockPos neighbor) {
        if (!io) return;
        dirty = true;
        for (Direction d : Direction.values()) if (worldPosition.relative(d).equals(neighbor)) guess(d);
    }

    private boolean guessAll = true;

    /** A side's redstone the player hasn't set follows the block it touches (see {@link #guessMode}). */
    private void guess(Direction d) {
        int i = d.ordinal();
        Slot in = parts[WeaveSides.REDSTONE][i][WeaveSides.IN], out = parts[WeaveSides.REDSTONE][i][WeaveSides.OUT];
        if (in.set || !sideUsable(i) || !(level instanceof ServerLevel) || !level.isLoaded(worldPosition.relative(d))) return;
        int m = guessMode(level.getBlockState(worldPosition.relative(d)), d);
        if (in.on == (m == 1) && out.on == (m == 2)) return;
        in.on = m == 1;
        out.on = m == 2;
        setSlot(in, in.s);
        setSlot(out, out.s);
    }

    /**
     * 0 Off, 1 In, 2 Out for the block on side {@code d}: a repeater or comparator by the way it faces, anything that
     * gives power (lever, button, dust, torch, sensor) In, anything that takes power (lamp, door, piston, dispenser,
     * note block, rail, TNT) Out, the rest Off.
     */
    static int guessMode(BlockState s, Direction d) {
        if (s.isAir()) return 0;
        if (s.getBlock() instanceof net.minecraft.world.level.block.DiodeBlock && s.hasProperty(net.minecraft.world.level.block.DiodeBlock.FACING)) {
            Direction f = s.getValue(net.minecraft.world.level.block.DiodeBlock.FACING);
            return f == d ? 1 : f == d.getOpposite() ? 2 : 0;
        }
        if (s.isSignalSource()) return 1;
        if (s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED)
                || s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.TRIGGERED)
                || s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.EXTENDED)
                || s.getBlock() instanceof net.minecraft.world.level.block.RedstoneLampBlock
                || s.getBlock() instanceof net.minecraft.world.level.block.TntBlock) return 2;
        return 0;
    }

    /** The redstone Out directions (on or not). */
    private List<Slot> redOuts() {
        List<Slot> l = new ArrayList<>(6);
        for (Slot[] side : parts[WeaveSides.REDSTONE]) l.add(side[WeaveSides.OUT]);
        return l;
    }

    /** Every working end: the side directions that are on, and the cards (#187). */
    private List<Slot> everything() {
        List<Slot> l = onParts();
        if (io) l.addAll(cards);
        return l;
    }

    /** Puts this I/O's redstone In sides and cards on their colours (strongest wins). */
    void offerIns(int[] ch) {
        if (!io) return;
        for (Slot sl : everything()) {
            if (!sl.in() || sl.moves()) continue;
            sl.reading = readIn(sl);
            RedstoneChannels.offer(ch, sl.s.colour(), RedstoneChannels.in(sl.reading, sl.s.invert()));
        }
    }

    /** The network's colours, worked out by {@link WeaveNet#recompute}. */
    void apply(int[] ch, long now, List<WeaveTile> net) {
        boolean visual = lit(channels) != lit(ch);
        channels = ch.clone();
        this.weave = net;
        netSize = net.size();
        for (Slot sl : movers()) if (!sl.takes()) sl.broken = level.isLoaded(sl.at) && level.getBlockState(sl.at).isAir();
        int limit = tuning().clockLimit();
        for (Slot sl : redOuts()) {
            if (!sl.out()) continue;
            RedstoneChannels.feed(sl.outRules(), sl.st, ch[sl.s.colour()], now, limit);
        }
        refresh(now);
        if (visual) updateBlock();
    }

    private void runTimers(long now) {
        int limit = tuning().clockLimit();
        for (Slot sl : redOuts()) {
            if (!sl.out()) continue;
            RedstoneChannels.tick(sl.outRules(), sl.st, now);
            RedstoneChannels.feed(sl.outRules(), sl.st, channels[sl.s.colour()], now, limit); // a held card catches up
        }
        refresh(now);
    }

    /** New side outputs, the comparator, and the next timer wake-up. */
    private void refresh(long now) {
        int[] side = new int[6];
        long wake = -1;
        for (Slot sl : redOuts()) {
            if (!sl.out()) continue;
            side[sl.s.target()] = sl.st.output;
            long w = sl.st.nextWake();
            if (w >= 0 && (wake < 0 || w < wake)) wake = w;
        }
        nextWake = wake;
        if (!Arrays.equals(side, sideOut)) {
            System.arraycopy(side, 0, sideOut, 0, 6);
            Block block = getBlockState().getBlock();
            level.updateNeighborsAt(worldPosition, block);
            for (Direction d : Direction.values()) level.updateNeighborsAt(worldPosition.relative(d), block); // strong power reaches one block further
            setChanged();
        }
        int c = comparator();
        if (c != lastCmp) {
            lastCmp = c;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    /** Colours that are on (strength above 0), as a bit mask; what the jewels and the gem show. */
    private static int lit(int[] ch) {
        int m = 0;
        for (int i = 0; i < ch.length; i++) if (ch[i] > 0) m |= 1 << i;
        return m;
    }

    public int litMask() {
        return lit(channels);
    }

    /** Colours this I/O uses (a side that is In or Out, or a card), as a bit mask (its jewels light only for these). */
    public int cardMask() {
        int m = 0;
        if (io) for (Slot sl : everything()) if (sl.on) m |= 1 << sl.s.colour();
        return m;
    }

    /** Side d's colour (dye id) when something on it is on, else -1; for the side markers (redstone first, then items, fluids; In first). */
    public int sideColour(Direction d) {
        if (!io) return -1;
        for (int type = 0; type < WeaveSides.TYPES; type++)
            for (Slot sl : parts[type][d.ordinal()]) if (sl.on) return sl.s.colour();
        return -1;
    }

    // ------------------------------------------------------------------ reading targets

    private int readIn(Slot sl) {
        sl.broken = false;
        int tg = sl.s.target();
        if (tg < 6) return readSide(Direction.values()[tg]);
        BlockPos p = sl.at;
        if (!level.isLoaded(p)) return 0;
        BlockState s = level.getBlockState(p);
        if (s.isAir()) {
            sl.broken = true;
            return 0;
        }
        int best = level.getBestNeighborSignal(p);
        for (Direction d : Direction.values()) best = Math.max(best, s.getSignal(level, p, d));
        return Math.min(15, best);
    }

    /** The power coming into this I/O from side {@code d}, leaving out its own output (no latch through a block). */
    private int readSide(Direction d) {
        BlockPos np = worldPosition.relative(d);
        if (!level.isLoaded(np)) return 0;
        BlockState ns = level.getBlockState(np);
        if (ns.isRedstoneConductor(level, np)) {
            int best = 0;
            for (Direction e : Direction.values())
                if (e != d.getOpposite()) best = Math.max(best, level.getDirectSignal(np.relative(e), e));
            return best;
        }
        return ns.getSignal(level, np, d);
    }

    @Override
    public int getWeakPower(BlockState state, Direction side) {
        return sideOut[side.getOpposite().ordinal()];
    }

    @Override
    public int getStrongPower(BlockState state, Direction side) {
        return sideOut[side.getOpposite().ordinal()];
    }

    public int sideOutput(Direction d) {
        return sideOut[d.ordinal()];
    }

    /** Comparator (#7): the picked colour's strength on the network. */
    public int comparator() {
        return io ? channels[cmpColour] : 0;
    }

    // ------------------------------------------------------------------ links and remote targets (Crystal Binder)

    boolean mayEdit(ServerPlayer p) {
        if (locked && !p.getUUID().equals(owner) && !TeamAccess.isOp(p)) return false;
        return TeamAccess.mayEdit(owner, p);
    }

    /** Action-bar feedback for a binder or card click (#133: through {@link Feedback}). */
    private void tell(ServerPlayer p, String key, Feedback.Kind kind, Object... args) {
        Feedback.bar(p, kind, "msg.draconicascension.weave." + key, args);
    }

    /** Binder: link this crystal to {@code other}, or unlink them if linked. */
    void toggleLink(WeaveTile other, ServerPlayer p) {
        if (!mayEdit(p) || !other.mayEdit(p)) {
            TeamAccess.tellBlocked(p, mayEdit(p) ? other.ownerName : ownerName);
            return;
        }
        if (other == this) {
            tell(p, "self", Feedback.Kind.FAIL);
            return;
        }
        if (links.contains(other.worldPosition)) {
            unlink(other.worldPosition);
            other.unlink(worldPosition);
            tell(p, "unlinked", Feedback.Kind.DONE);
            sound(false);
            return;
        }
        WeaveLogic.Tuning u = tuning();
        if (links.size() >= linkMax() || other.links.size() >= other.linkMax()) {
            tell(p, "links_full", Feedback.Kind.FAIL);
            return;
        }
        if (!WeaveLogic.linkInRange(u, tier, other.tier, worldPosition.distSqr(other.worldPosition))) {
            tell(p, "too_far", Feedback.Kind.FAIL, Math.min(u.range()[tier], u.range()[other.tier]));
            return;
        }
        // one name for the whole Weave: a network without a name takes the other one's
        if (other.name.isEmpty() && !name.isEmpty()) for (WeaveTile t : WeaveNet.collect(other)) t.copyNames(this);
        else if (name.isEmpty() && !other.name.isEmpty()) for (WeaveTile t : WeaveNet.collect(this)) t.copyNames(other);
        links.add(other.worldPosition.immutable());
        other.links.add(worldPosition.immutable());
        changed();
        other.changed();
        tell(p, "linked", Feedback.Kind.DONE, other.worldPosition.toShortString());
        sound(true);
    }

    /** Links this crystal may have: the tier's, or {@link WeaveLogic#TAP_LINKS} for a Tap (#185). */
    public int linkMax() {
        return tap ? WeaveLogic.TAP_LINKS : tuning().links()[tier];
    }

    private void unlink(BlockPos p) {
        if (links.remove(p)) changed();
    }

    /**
     * The Weave chime (#140, {@link UiSounds#weave}): a link or card goes in ({@code made}), or a link comes out. A held
     * right-click repeats the binder click every few ticks, so this crystal plays it at most once per
     * {@link UiSounds#WEAVE_GAP_TICKS}.
     */
    private void sound(boolean made) {
        long now = level.getGameTime();
        if (!UiSounds.due(now, lastSound, UiSounds.WEAVE_GAP_TICKS)) return;
        lastSound = now;
        UiSounds.weave(level, worldPosition, made);
    }

    private void copyNames(WeaveTile from) {
        name = from.name;
        System.arraycopy(from.chanNames, 0, chanNames, 0, chanNames.length);
        setChanged();
    }

    private void changed() {
        dirty = true;
        setChanged();
        updateBlock();
    }

    // ------------------------------------------------------------------ cards

    /** Right-click with a card that reads a block: it goes in as a wireless In. */
    boolean insert(ItemStack held, ServerPlayer p) {
        if (!io || !(held.getItem() instanceof WeaveCard)) return false;
        if (!mayEdit(p)) {
            TeamAccess.tellBlocked(p, ownerName);
            return true;
        }
        if (tap) { // #185: a Tap works on its block only; wireless cards go in an I/O
            tell(p, "tap_no_cards", Feedback.Kind.NOTICE);
            return true;
        }
        WeaveCard.Remote r = WeaveCard.remote(held);
        WeaveLogic.Tuning u = tuning();
        if (r.at() == null) {
            tell(p, "card_unset", Feedback.Kind.NOTICE);
            return true;
        }
        if (r.at().dimension() != level.dimension()) {
            tell(p, "card_other_dimension", Feedback.Kind.FAIL);
            return true;
        }
        if (!WeaveLogic.remoteInRange(u, tier, worldPosition.distSqr(r.at().pos()))) {
            tell(p, "too_far", Feedback.Kind.FAIL, u.remoteRange()[tier]);
            return true;
        }
        if (cards.size() >= u.remotes()[tier]) {
            tell(p, "remotes_full", Feedback.Kind.FAIL, u.remotes()[tier]);
            return true;
        }
        int c = WeaveLogic.colourAllowed(u, tier, r.colour()) ? r.colour() : WeaveLogic.ORDER[0];
        ItemStack one = held.split(1);
        Slot sl = new Slot(one, r.at().pos().immutable(), c, r.invert());
        sl.face = r.face();
        sl.flow = r.flow();
        cards.add(sl);
        WeaveNet.watch(level, sl.at, worldPosition);
        changed();
        tell(p, "card_in", Feedback.Kind.DONE, level.getBlockState(sl.at).getBlock().getName(), WeaveCard.colourName(c));
        sound(true);
        return true;
    }

    private void setSlot(Slot sl, WeaveCard.Settings s) {
        setSlot(sl, s, false);
    }

    /** New settings for a redstone slot; {@code reset}: its output rules changed in another way (on / off, power level). */
    private void setSlot(Slot sl, WeaveCard.Settings s, boolean reset) {
        boolean modeChange = reset || s.out() != sl.s.out() || !s.outSettings().equals(sl.s.outSettings());
        sl.s = s;
        saveCard(sl);
        if (modeChange || !sl.on) {
            int out = sl.st.output;
            sl.st.target = -1; // re-read from the channel with the new rules
            sl.st.pendingAt = sl.st.pulseEnd = -1;
            sl.st.output = sl.out() ? out : 0;
        }
        changed();
    }

    /** The card item keeps what was set on it, so it goes back to the player as it was. */
    private void saveCard(Slot sl) {
        if (sl.stack != null)
            WeaveCard.setRemote(sl.stack, new WeaveCard.Remote(net.minecraft.core.GlobalPos.of(level.dimension(), sl.at), sl.s.colour(), sl.s.invert(), sl.face, sl.flow));
    }

    // ------------------------------------------------------------------ owner, use, removal

    @Override public UUID accessOwner() { return owner; }
    @Override public String accessOwnerName() { return ownerName; }
    @Override public boolean allowsEdit(ServerPlayer p) { return mayEdit(p); }

    @Override
    public void onTilePlaced(BlockPlaceContext context, BlockState state) {
        if (context.getPlayer() != null) {
            owner = context.getPlayer().getUUID();
            ownerName = context.getPlayer().getGameProfile().name();
        }
    }

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ItemStack held = player.getMainHandItem();
        if (held.getItem() instanceof WeaveCard) {
            if (!io) return InteractionResult.PASS;
            if (player instanceof ServerPlayer sp) insert(held, sp);
            return InteractionResult.SUCCESS;
        }
        if (level.isClientSide()) Gadgets.openScreen.accept(worldPosition);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) for (Slot sl : cards) WeaveNet.watch(level, sl.at, worldPosition);
        dirty = true;
        guessAll = true;
    }

    /** Chunk unload: off the watch list; the linked crystals still loaded recompute without this one (it reads 0). */
    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (!(level instanceof ServerLevel)) return;
        for (Slot sl : cards) WeaveNet.unwatch(level, sl.at, worldPosition);
        WeaveStrands.forget(level, worldPosition); // #188
        for (BlockPos p : links)
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof WeaveTile t) t.markDirty();
    }

    /** Broken: links on the other ends go, the cards drop. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel) {
            for (Slot sl : cards) WeaveNet.unwatch(level, sl.at, worldPosition);
            WeaveStrands.forget(level, worldPosition); // #188
            for (BlockPos p : links)
                if (level.isLoaded(p) && level.getBlockEntity(p) instanceof WeaveTile t) t.unlink(worldPosition);
            for (Slot sl : cards) Block.popResource(level, worldPosition, sl.stack.copy());
            for (ItemStack it : loose) Block.popResource(level, worldPosition, it);
            cards.clear();
            loose.clear();
        }
        super.preRemoveSideEffects(pos, state);
    }

    // ------------------------------------------------------------------ screen

    @Override
    public JsonObject screenState(ServerPlayer viewer) {
        WeaveLogic.Tuning u = tuning();
        boolean all = TeamAccess.seesAll(owner, viewer);
        JsonObject o = new JsonObject();
        o.addProperty("x", worldPosition.getX());
        o.addProperty("y", worldPosition.getY());
        o.addProperty("z", worldPosition.getZ());
        o.addProperty("t", tier);
        o.addProperty("io", io);
        o.addProperty("tap", tapSide());
        o.addProperty("edit", mayEdit(viewer));
        o.addProperty("lock", locked);
        o.addProperty("own", viewer.getUUID().equals(owner) || TeamAccess.isOp(viewer));
        o.addProperty("owner", ownerName);
        o.addProperty("all", all);
        o.addProperty("name", all ? name : "");
        o.addProperty("links", links.size());
        o.addProperty("pair", selfPair());
        o.addProperty("lmax", linkMax());
        o.addProperty("range", u.range()[tier]);
        o.addProperty("net", netSize);
        o.addProperty("cols", u.colours()[tier]);
        o.addProperty("rmax", tap ? 0 : u.remotes()[tier]);
        o.addProperty("rrange", u.remoteRange()[tier]);
        o.addProperty("cmp", cmpColour);
        JsonArray lk = new JsonArray();
        for (BlockPos p : links) {
            JsonObject l = new JsonObject();
            boolean loaded = level.isLoaded(p);
            BlockEntity be = loaded ? level.getBlockEntity(p) : null;
            l.addProperty("d", (int) Math.round(Math.sqrt(worldPosition.distSqr(p))));
            l.addProperty("ok", !loaded || be instanceof WeaveTile);
            l.addProperty("loaded", loaded);
            l.addProperty("b", be instanceof WeaveTile ? be.getBlockState().getBlock().getDescriptionId() : "");
            l.addProperty("n", be instanceof WeaveTile w && all ? w.name : "");
            l.addProperty("p", all ? p.toShortString() : "");
            lk.add(l);
        }
        o.add("lk", lk);
        // #187: the six sides, each with its three types, each with its In and Out direction
        JsonArray sd = new JsonArray();
        if (io) for (int i = 0; i < 6; i++) {
            JsonObject side = new JsonObject();
            BlockPos at = worldPosition.relative(Direction.values()[i]);
            side.addProperty("b", targetBlock(at));
            side.addProperty("can", canBits(i));
            JsonArray types = new JsonArray();
            for (int type = 0; type < WeaveSides.TYPES; type++) {
                JsonObject t = new JsonObject();
                Slot in = parts[type][i][WeaveSides.IN], out = parts[type][i][WeaveSides.OUT];
                t.addProperty("m", sideMode(type, i));
                t.addProperty("set", in.set);
                t.addProperty("face", in.face);
                t.add("in", dirJson(in));
                t.add("out", dirJson(out));
                types.add(t);
            }
            side.add("t", types);
            sd.add(side);
        }
        o.add("sd", sd);
        JsonArray cr = new JsonArray();
        if (io) for (Slot sl : cards) {
            JsonObject c = row(sl, all);
            c.addProperty("ns", touching(sl.at));
            cr.add(c);
        }
        o.add("cards", cr);
        // who sends and who takes each colour, across the whole network (the Network view and the status line)
        JsonArray use = new JsonArray();
        for (WeaveTile t : WeaveNet.collect(this)) {
            if (!t.io) continue;
            for (Slot sl : t.everything()) {
                JsonObject e = new JsonObject();
                e.addProperty("c", sl.s.colour());
                e.addProperty("o", sl.moves() ? !sl.takes() : sl.s.out());
                e.addProperty("k", sl.kind);
                e.addProperty("b", t.targetBlock(sl));
                e.addProperty("h", t == this);
                e.addProperty("w", sl.stack != null);
                e.addProperty("v", sl.moves() ? (sl.takes() ? sl.reading : 0) : sl.s.out() ? sl.st.output : sl.reading);
                e.addProperty("bad", sl.broken);
                use.add(e);
            }
        }
        o.add("use", use);
        JsonArray ch = new JsonArray(), cn = new JsonArray();
        for (int i = 0; i < WeaveLogic.COLOURS; i++) {
            ch.add(channels[i]);
            cn.add(all ? chanNames[i] : "");
        }
        o.add("ch", ch);
        o.add("cn", cn);
        return o;
    }

    /** #187: one direction of a side's type for the screen. */
    private static JsonObject dirJson(Slot sl) {
        JsonObject c = new JsonObject();
        WeaveCard.Settings s = sl.s;
        c.addProperty("on", sl.on);
        c.addProperty("c", s.colour());
        c.addProperty("inv", s.invert());
        c.addProperty("th", s.threshold());
        c.addProperty("tog", s.toggle());
        c.addProperty("pu", s.pulse());
        c.addProperty("de", s.delay());
        c.addProperty("pw", sl.power);
        c.addProperty("sp", sl.speed);
        c.addProperty("v", !sl.on ? 0 : sl.moves() ? (sl.takes() ? sl.reading : 0) : s.out() ? sl.st.output : sl.reading);
        c.addProperty("held", sl.st.held);
        c.addProperty("broken", sl.broken);
        if (sl.moves()) {
            WeaveCard.Flow f = sl.flow;
            c.addProperty("pr", f.priority());
            c.addProperty("rr", f.roundRobin());
            c.addProperty("keep", f.mode() == WeaveLogic.STOCK);
            c.addProperty("sk", f.stock());
            c.addProperty("fmo", f.filterMode());
            JsonArray fl = new JsonArray();
            for (String e : f.filter()) fl.add(e);
            c.add("fl", fl);
        }
        return c;
    }

    /** A wireless card for the screen. */
    private JsonObject row(Slot sl, boolean all) {
        JsonObject c = new JsonObject();
        WeaveCard.Settings s = sl.s;
        c.addProperty("on", sl.on);
        c.addProperty("c", s.colour());
        c.addProperty("inv", s.invert());
        c.addProperty("v", sl.reading);
        c.addProperty("broken", sl.broken);
        c.addProperty("b", targetBlock(sl));
        c.addProperty("p", sl.at != null && all ? sl.at.toShortString() : "");
        c.addProperty("k", sl.kind);
        if (sl.moves()) {
            WeaveCard.Flow f = sl.flow;
            c.addProperty("face", sl.face);
            c.addProperty("fm", f.mode());
            c.addProperty("pr", f.priority());
            c.addProperty("rr", f.roundRobin());
            c.addProperty("keep", f.mode() == WeaveLogic.STOCK);
            c.addProperty("sk", f.stock());
            c.addProperty("fmo", f.filterMode());
            JsonArray fl = new JsonArray();
            for (String e : f.filter()) fl.add(e);
            c.add("fl", fl);
            c.addProperty("x", sl.at.getX());
            c.addProperty("y", sl.at.getY());
            c.addProperty("z", sl.at.getZ());
            c.addProperty("v", sl.takes() ? sl.reading : 0);
        }
        return c;
    }

    /**
     * #187: which types the block on side {@code side} can take part in, as bits ({@link WeaveSides#REDSTONE} ...):
     * items or fluids when it has a handler on the face the side uses; redstone when it is air, gives or takes power,
     * or is a plain solid block (power goes through it). A type already on stays usable whatever the block.
     */
    int canBits(int side) {
        Direction d = Direction.values()[side];
        BlockPos p = worldPosition.relative(d);
        if (!level.isLoaded(p)) return 7;
        BlockState st = level.getBlockState(p);
        int bits = 0;
        if (level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, p, Direction.values()[parts[WeaveSides.ITEMS][side][0].face]) != null)
            bits |= 1 << WeaveSides.ITEMS;
        if (level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK, p, Direction.values()[parts[WeaveSides.FLUIDS][side][0].face]) != null)
            bits |= 1 << WeaveSides.FLUIDS;
        if (st.isAir() || st.isSignalSource() || guessMode(st, d) != 0 || bits == 0 && st.isRedstoneConductor(level, p)) bits |= 1 << WeaveSides.REDSTONE;
        for (int type = 0; type < WeaveSides.TYPES; type++) if (sideMode(type, side) != WeaveSides.OFF) bits |= 1 << type;
        return bits;
    }

    /** The side of this crystal that touches {@code p}, or -1. */
    private int touching(BlockPos p) {
        for (Direction d : Direction.values()) if (worldPosition.relative(d).equals(p)) return d.ordinal();
        return -1;
    }

    /** The description id of the block a side touches or a card reads ("" when it is air or not loaded). */
    private String targetBlock(Slot sl) {
        return targetBlock(sl.at != null ? sl.at : worldPosition.relative(Direction.values()[sl.s.target()]));
    }

    private String targetBlock(BlockPos p) {
        if (!level.isLoaded(p)) return "";
        BlockState st = level.getBlockState(p);
        return st.isAir() ? "" : st.getBlock().getDescriptionId();
    }

    /** #187: the first colour of this tier that nothing on the network uses yet (a direction turned on gets it), else the first colour. */
    int freeColour() {
        int used = 0;
        for (WeaveTile t : level instanceof ServerLevel ? WeaveNet.collect(this) : List.of(this)) used |= t.cardMask();
        int n = tuning().colours()[tier];
        for (int k = 0; k < n; k++) if ((used >> WeaveLogic.ORDER[k] & 1) == 0) return WeaveLogic.ORDER[k];
        return WeaveLogic.ORDER[0];
    }

    private static final Set<String> ACTIONS = Set.of("mode", "col", "inv", "th", "tog", "pu", "de", "take", "auto", "name", "cname", "cmp", "lock", "unlink",
            "pr", "rr", "sk", "fmo", "fadd", "fdel", "fclr", "face", "sp", "pw", "keep", "paste");

    /**
     * A click from the screen. Rows: {@code i} 0..5 a side, then the wireless cards. A side's message also names the type
     * ({@code t}: 0 redstone, 1 items, 2 fluids) and the direction ({@code dir}: 0 In, 1 Out). A step goes by {@code d}
     * (1 or -1); a picked value comes as {@code m} (mode), {@code c} (colour) or {@code v}.
     */
    @Override
    public void action(ServerPlayer player, JsonObject msg) {
        String a = msg.get("a").getAsString();
        if (!ACTIONS.contains(a)) return;
        if (a.equals("lock")) {
            if (player.getUUID().equals(owner) || TeamAccess.isOp(player)) {
                locked = !locked;
                setChanged();
            }
            return;
        }
        if (!mayEdit(player)) return;
        if (owner == null) {
            owner = player.getUUID();
            ownerName = player.getGameProfile().name();
        }
        int d = msg.has("d") && msg.get("d").getAsInt() < 0 ? -1 : 1;
        int i = msg.has("i") ? msg.get("i").getAsInt() : -1;
        boolean big = msg.has("big") && msg.get("big").getAsBoolean();
        WeaveLogic.Tuning u = tuning();
        switch (a) {
            case "name" -> {
                String v = clean(msg);
                for (WeaveTile t : WeaveNet.collect(this)) {
                    t.name = v;
                    t.setChanged();
                }
                return;
            }
            case "cname" -> {
                if (i < 0 || i >= WeaveLogic.COLOURS) return;
                String v = clean(msg);
                for (WeaveTile t : WeaveNet.collect(this)) {
                    t.chanNames[i] = v;
                    t.setChanged();
                }
                return;
            }
            case "cmp" -> {
                cmpColour = WeaveLogic.nextColour(u, tier, cmpColour, d);
                setChanged();
                lastCmp = -1;
                refresh(level.getGameTime());
                return;
            }
            case "unlink" -> {
                if (i < 0 || i >= links.size()) return;
                BlockPos p = links.get(i);
                unlink(p);
                if (level.isLoaded(p) && level.getBlockEntity(p) instanceof WeaveTile t) t.unlink(worldPosition);
                return;
            }
            default -> {}
        }
        if (!io || i < 0 || i >= rowCount()) return;
        if (i >= 6) {
            cardAction(cards.get(i - 6), a, msg, d, big, player);
            return;
        }
        if (!sideUsable(i)) return; // a Tap's other sides do nothing
        int type = msg.has("t") ? Math.clamp(msg.get("t").getAsInt(), 0, WeaveSides.TYPES - 1) : WeaveSides.REDSTONE;
        switch (a) {
            case "mode" -> {
                int m = msg.has("m") ? WeaveSides.mode(msg.get("m").getAsInt()) : WeaveSides.step(sideMode(type, i), d);
                setMode(type, i, m);
                return;
            }
            case "auto" -> {
                if (type != WeaveSides.REDSTONE) return;
                for (Slot sl : parts[type][i]) sl.set = false;
                guess(Direction.values()[i]);
                changed();
                return;
            }
            case "face" -> {
                int k = msg.has("k") ? msg.get("k").getAsInt() : -1;
                if (k < 0 || k > 5 || type == WeaveSides.REDSTONE) return;
                for (Slot sl : parts[type][i]) sl.face = k; // one face for both directions
                changed();
                return;
            }
            default -> {}
        }
        int dir = msg.has("dir") && msg.get("dir").getAsInt() == WeaveSides.OUT ? WeaveSides.OUT : WeaveSides.IN;
        dirAction(parts[type][i][dir], a, msg, d, big);
    }

    /** #187: side {@code side}'s {@code type} to mode {@code m}: a direction turned on without a picked colour gets a free one. */
    private void setMode(int type, int side, int m) {
        for (int dir = 0; dir < 2; dir++) {
            Slot sl = parts[type][side][dir];
            boolean want = WeaveSides.has(m, dir);
            WeaveCard.Settings s = sl.s;
            if (want && !sl.on && !sl.cset) {
                s = s.with(s.target(), s.out(), freeColour());
                sl.cset = true;
            }
            boolean was = sl.on;
            sl.on = want;
            sl.set = true;
            if (type == WeaveSides.REDSTONE) setSlot(sl, s, was != want);
            else sl.s = s;
            if (want && !was) sl.reading = 0;
        }
        changed();
    }

    /** #187: one direction's own settings. */
    private void dirAction(Slot sl, String a, JsonObject msg, int d, boolean big) {
        WeaveCard.Settings s = sl.s;
        boolean red = !sl.moves(), out = sl.dir == WeaveSides.OUT;
        switch (a) {
            case "col" -> {
                int c = msg.has("c") ? msg.get("c").getAsInt() : WeaveLogic.nextColour(tuning(), tier, s.colour(), d);
                if (!WeaveLogic.colourAllowed(tuning(), tier, c)) return;
                sl.cset = true;
                if (red) setSlot(sl, s.with(s.target(), s.out(), c));
                else {
                    sl.s = s.with(s.target(), s.out(), c);
                    changed();
                }
                return;
            }
            case "inv" -> {
                if (!red) return;
                setSlot(sl, new WeaveCard.Settings(s.target(), s.out(), s.colour(), msg.has("v") ? msg.get("v").getAsBoolean() : !s.invert(),
                        s.threshold(), s.toggle(), s.pulse(), s.delay()));
                return;
            }
            case "th", "tog", "pu", "de" -> {
                if (!red || !out) return;
                setSlot(sl, switch (a) {
                    case "th" -> new WeaveCard.Settings(s.target(), s.out(), s.colour(), s.invert(), Math.floorMod(s.threshold() + d, 16), s.toggle(), s.pulse(), s.delay());
                    case "tog" -> new WeaveCard.Settings(s.target(), s.out(), s.colour(), s.invert(), s.threshold(), !s.toggle(), s.pulse(), s.delay());
                    case "pu" -> new WeaveCard.Settings(s.target(), s.out(), s.colour(), s.invert(), s.threshold(), s.toggle(),
                            Math.clamp(s.pulse() + d * (big ? 10 : 1), 0, RedstoneChannels.MAX_PULSE), s.delay());
                    default -> new WeaveCard.Settings(s.target(), s.out(), s.colour(), s.invert(), s.threshold(), s.toggle(), s.pulse(),
                            Math.clamp(s.delay() + d * (big ? 10 : 1), 0, RedstoneChannels.MAX_DELAY));
                });
                return;
            }
            case "pw" -> {
                if (!red || !out) return;
                sl.power = msg.has("v") ? WeaveSides.power(msg.get("v").getAsInt()) : WeaveSides.nextPower(sl.power, d);
                setSlot(sl, s, true);
                return;
            }
            case "sp" -> {
                if (red) return;
                sl.speed = msg.has("v") ? WeaveSides.speed(msg.get("v").getAsInt()) : Math.floorMod(sl.speed + d, WeaveSides.SPEEDS);
                changed();
                return;
            }
            case "keep" -> {
                if (red || !out) return;
                sl.flow = sl.flow.withMode(sl.flow.mode() == WeaveLogic.STOCK ? WeaveLogic.OUT : WeaveLogic.STOCK);
                changed();
                return;
            }
            case "paste" -> {
                paste(sl, msg);
                return;
            }
            case "mode", "take" -> {
                return; // the side's mode is set above; side directions are not cards
            }
            default -> {
                if (!red) flowAction(sl, a, msg, d, big);
            }
        }
    }

    /** #187: Paste in the More window: the copied direction's filter, speed, priority and order (redstone: Invert and power). */
    private void paste(Slot sl, JsonObject msg) {
        if (!msg.has("p") || !msg.get("p").isJsonObject()) return;
        JsonObject p = msg.getAsJsonObject("p");
        if (sl.moves()) {
            WeaveCard.Flow f = sl.flow;
            if (p.has("fmo")) f = f.withFilterMode(p.get("fmo").getAsInt());
            if (p.has("fl") && p.get("fl").isJsonArray()) {
                List<String> l = new ArrayList<>();
                for (var e : p.getAsJsonArray("fl")) {
                    var parsed = dev.restjack.draconicascension.ui.FilterList.parse(e.getAsString(), dev.restjack.draconicascension.ui.FilterList.ITEMS);
                    if (parsed.entry() != null && !l.contains(parsed.entry())) l.add(parsed.entry());
                }
                f = f.withFilter(l);
            }
            if (p.has("pr")) f = f.withPriority(p.get("pr").getAsInt());
            if (p.has("rr")) f = f.withRoundRobin(p.get("rr").getAsBoolean());
            sl.flow = f;
            if (p.has("sp")) sl.speed = WeaveSides.speed(p.get("sp").getAsInt());
            changed();
            return;
        }
        WeaveCard.Settings s = sl.s;
        if (p.has("inv")) s = new WeaveCard.Settings(s.target(), s.out(), s.colour(), p.get("inv").getAsBoolean(), s.threshold(), s.toggle(), s.pulse(), s.delay());
        if (p.has("pw") && sl.dir == WeaveSides.OUT) sl.power = WeaveSides.power(p.get("pw").getAsInt());
        setSlot(sl, s, true);
    }

    /** A wireless card's settings (the card item keeps them). */
    private void cardAction(Slot sl, String a, JsonObject msg, int d, boolean big, ServerPlayer player) {
        if (a.equals("take")) {
            cards.remove(sl);
            WeaveNet.unwatch(level, sl.at, worldPosition);
            if (!player.getInventory().add(sl.stack)) player.drop(sl.stack, false);
            changed();
            return;
        }
        if (sl.moves() && flowAction(sl, a, msg, d, big)) return;
        WeaveCard.Settings s = sl.s;
        switch (a) {
            case "col" -> {
                int c = msg.has("c") ? msg.get("c").getAsInt() : WeaveLogic.nextColour(tuning(), tier, s.colour(), d);
                if (!WeaveLogic.colourAllowed(tuning(), tier, c)) return;
                s = s.with(s.target(), s.out(), c);
            }
            case "inv" -> s = new WeaveCard.Settings(s.target(), s.out(), s.colour(), !s.invert(), s.threshold(), s.toggle(), s.pulse(), s.delay());
            default -> {
                return;
            }
        }
        setSlot(sl, s);
    }

    /** An item or fluid card's own settings (#69); true when {@code a} was one of them. */
    private boolean flowAction(Slot sl, String a, JsonObject msg, int d, boolean big) {
        WeaveCard.Flow f = sl.flow;
        switch (a) {
            case "mode" -> f = f.withMode(Math.floorMod(f.mode() + d, 3));
            case "pr" -> f = f.withPriority(msg.has("v") ? msg.get("v").getAsInt() : f.priority() + d);
            case "rr" -> f = f.withRoundRobin(msg.has("v") ? msg.get("v").getAsBoolean() : !f.roundRobin());
            case "sk" -> {
                int step = sl.fluid() ? (big ? 10000 : 1000) : (big ? 64 : 1);
                if (!sl.fluid() && !big && f.stock() >= 64 && f.stock() % 64 == 0 && d > 0) step = 64; // stacks once at a full stack
                f = f.withStock(f.stock() + d * step);
            }
            case "fmo" -> f = f.withFilterMode(msg.has("v") ? msg.get("v").getAsInt() : Math.floorMod(f.filterMode() + d, 3));
            case "fadd" -> {
                String e = msg.has("v") ? msg.get("v").getAsString().strip() : "";
                var parsed = dev.restjack.draconicascension.ui.FilterList.parse(e, dev.restjack.draconicascension.ui.FilterList.ITEMS);
                if (parsed.entry() == null || f.filter().contains(parsed.entry()) || f.filter().size() >= WeaveLogic.CARD_FILTER_MAX) return true;
                List<String> l = new ArrayList<>(f.filter());
                l.add(parsed.entry());
                f = f.withFilter(l);
                if (f.filterMode() == 0) f = f.withFilterMode(1); // the first entry turns the list on (Allow)
            }
            case "fdel" -> {
                int k = msg.has("k") ? msg.get("k").getAsInt() : -1;
                if (k < 0 || k >= f.filter().size()) return true;
                List<String> l = new ArrayList<>(f.filter());
                l.remove(k);
                f = f.withFilter(l);
            }
            case "fclr" -> f = f.withFilter(List.of());
            case "face" -> {
                int k = msg.has("k") ? msg.get("k").getAsInt() : -1;
                if (k < 0 || k > 5) return true;
                sl.face = k;
            }
            case "col", "take" -> {
                return false;
            }
            default -> {
                return true;
            }
        }
        sl.flow = f;
        saveCard(sl);
        changed();
        return true;
    }

    private static String clean(JsonObject msg) {
        String v = msg.has("v") ? msg.get("v").getAsString() : "";
        v = v.replaceAll("\\p{Cntrl}", "").strip();
        return v.length() > NAME_MAX ? v.substring(0, NAME_MAX) : v;
    }

    // ------------------------------------------------------------------ save and sync

    private static CompoundTag saveState(Slot sl) {
        CompoundTag c = new CompoundTag();
        c.put("s", sl.s.save());
        c.putBoolean("on", sl.on);
        c.putBoolean("set", sl.set);
        RedstoneChannels.State st = sl.st;
        c.putIntArray("st", new int[]{st.output, st.target, st.lastLevel, st.toggled ? 1 : 0, st.pendingValue});
        c.putLongArray("tm", new long[]{st.pendingAt, st.pulseEnd});
        return c;
    }

    private static void loadState(Slot sl, CompoundTag c) {
        int[] st = c.getIntArray("st").orElse(new int[0]);
        if (st.length == 5) {
            sl.st.output = Math.clamp(st[0], 0, 15);
            sl.st.target = st[1];
            sl.st.lastLevel = st[2];
            sl.st.toggled = st[3] != 0;
            sl.st.pendingValue = st[4];
        }
        long[] tm = c.getLongArray("tm").orElse(new long[0]);
        if (tm.length == 2) {
            sl.st.pendingAt = tm[0];
            sl.st.pulseEnd = tm[1];
        }
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        CompoundTag t = new CompoundTag();
        t.putLongArray("links", links.stream().mapToLong(BlockPos::asLong).toArray());
        t.putIntArray("ch", channels);
        t.putIntArray("side", sideOut);
        t.putString("name", name);
        ListTag names = new ListTag();
        for (String n : chanNames) names.add(StringTag.valueOf(n));
        t.put("cn", names);
        if (owner != null) t.putString("own", owner.toString());
        t.putString("ownn", ownerName);
        t.putBoolean("lock", locked);
        t.putInt("cmp", cmpColour);
        // #187: "io" holds the sides in the new model (an old save has "sides" instead, read by readOldSides)
        ListTag sl6 = new ListTag();
        for (int i = 0; i < 6; i++) {
            CompoundTag c = new CompoundTag();
            for (int type = 0; type < WeaveSides.TYPES; type++) {
                CompoundTag ty = new CompoundTag();
                ty.putInt("face", parts[type][i][WeaveSides.IN].face);
                ty.put("in", saveDir(parts[type][i][WeaveSides.IN]));
                ty.put("out", saveDir(parts[type][i][WeaveSides.OUT]));
                c.put(WeaveSides.TYPE_KEYS[type], ty);
            }
            sl6.add(c);
        }
        t.put("io", sl6);
        ListTag wl = new ListTag();
        for (Slot sl : cards) {
            CompoundTag c = saveState(sl);
            c.putLong("at", sl.at.asLong());
            c.putInt("face", sl.face);
            c.put("fl", sl.flow.save());
            c.putString("item", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(sl.stack.getItem()).toString());
            wl.add(c);
        }
        t.put("wireless", wl);
        tag.put("weave", t);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("weave").ifPresent(t -> {
            links.clear();
            t.getLongArray("links").ifPresent(a -> { for (long l : a) links.add(BlockPos.of(l)); });
            t.getIntArray("ch").filter(a -> a.length == WeaveLogic.COLOURS).ifPresent(a -> channels = a.clone());
            t.getIntArray("side").filter(a -> a.length == 6).ifPresent(a -> System.arraycopy(a, 0, sideOut, 0, 6));
            name = t.getStringOr("name", "");
            t.getList("cn").ifPresent(l -> { for (int i = 0; i < Math.min(l.size(), chanNames.length); i++) chanNames[i] = l.getStringOr(i, ""); });
            UUID o = parse(t.getStringOr("own", ""));
            if (o != null) owner = o;
            ownerName = t.getStringOr("ownn", ownerName);
            locked = t.getBooleanOr("lock", false);
            cmpColour = Math.clamp(t.getIntOr("cmp", cmpColour), 0, 15);
            resetParts();
            if (t.getList("io").isPresent()) readSides(t.getList("io").get());
            else t.getList("sides").ifPresent(this::readOldSides); // #187: a save from before the new side model
            cards.clear();
            t.getList("wireless").ifPresent(l -> {
                for (int i = 0; i < l.size(); i++) {
                    CompoundTag c = l.getCompoundOrEmpty(i);
                    WeaveCard.Settings s = WeaveCard.Settings.load(c.getCompoundOrEmpty("s"));
                    BlockPos at = BlockPos.of(c.getLongOr("at", 0));
                    Slot sl = new Slot(cardStack(c), at, s.colour(), s.invert());
                    sl.face = Math.clamp(c.getIntOr("face", 1), 0, 5);
                    sl.flow = WeaveCard.Flow.load(c.getCompoundOrEmpty("fl"));
                    loadState(sl, c);
                    cards.add(sl);
                }
            });
            // before sides had settings (first Weave test builds): side cards become side settings and drop as items
            List<BlockPos> oldRem = new ArrayList<>();
            t.getLongArray("rem").ifPresent(a -> { for (long l : a) oldRem.add(BlockPos.of(l)); });
            t.getList("cards").ifPresent(l -> {
                for (int i = 0; i < l.size(); i++) {
                    CompoundTag c = l.getCompoundOrEmpty(i);
                    WeaveCard.Settings s = WeaveCard.Settings.load(c.getCompoundOrEmpty("s"));
                    ItemStack stack = cardStack(c);
                    if (s.target() < 6) {
                        int dir = WeaveSides.oldDirection(true, s.out(), 0);
                        Slot sl = parts[WeaveSides.REDSTONE][s.target()][dir];
                        sl.s = s;
                        sl.on = sl.set = sl.cset = true;
                        loose.add(stack);
                    } else if (s.target() - 6 < oldRem.size()) {
                        cards.add(new Slot(stack, oldRem.get(s.target() - 6), s.colour(), s.invert()));
                    } else loose.add(stack);
                }
            });
        });
        long wake = -1;
        for (Slot sl : redOuts()) {
            long w = sl.st.nextWake();
            if (w >= 0 && (wake < 0 || w < wake)) wake = w;
        }
        nextWake = wake;
    }

    /** #187: one direction of a side's type: its settings, on, colour picked, state, flow and speed (items, fluids) or power (redstone). */
    private static CompoundTag saveDir(Slot sl) {
        CompoundTag c = saveState(sl);
        c.putBoolean("cs", sl.cset);
        if (sl.moves()) {
            c.put("fl", sl.flow.save());
            c.putInt("sp", sl.speed);
        } else c.putInt("pw", sl.power);
        return c;
    }

    /** #187: the sides as saved by {@link #writeExtraNBT}. A direction's flow mode is kept In for In, Out or Stock for Out. */
    private void readSides(ListTag l) {
        for (int i = 0; i < Math.min(6, l.size()); i++) {
            CompoundTag c = l.getCompoundOrEmpty(i);
            for (int type = 0; type < WeaveSides.TYPES; type++) {
                CompoundTag ty = c.getCompoundOrEmpty(WeaveSides.TYPE_KEYS[type]);
                int face = Math.clamp(ty.getIntOr("face", parts[type][i][0].face), 0, 5);
                for (int dir = 0; dir < 2; dir++) {
                    Slot sl = parts[type][i][dir];
                    CompoundTag d = ty.getCompoundOrEmpty(dir == WeaveSides.IN ? "in" : "out");
                    WeaveCard.Settings s = WeaveCard.Settings.load(d.getCompoundOrEmpty("s"));
                    sl.s = s.with(i, dir == WeaveSides.OUT, s.colour());
                    sl.on = d.getBooleanOr("on", false);
                    sl.set = d.getBooleanOr("set", false);
                    sl.cset = d.getBooleanOr("cs", false);
                    sl.face = face;
                    loadState(sl, d);
                    if (sl.moves()) {
                        WeaveCard.Flow f = WeaveCard.Flow.load(d.getCompoundOrEmpty("fl"));
                        sl.flow = dir == WeaveSides.IN ? f.withMode(WeaveLogic.IN) : f.mode() == WeaveLogic.IN ? f.withMode(WeaveLogic.OUT) : f;
                        sl.speed = WeaveSides.speed(d.getIntOr("sp", WeaveSides.MAX));
                    } else sl.power = WeaveSides.power(d.getIntOr("pw", WeaveSides.POWER_SAME));
                }
            }
        }
    }

    /**
     * #187: sides saved before the new model (#185 and older): one redstone setting per side, and (#185) one item and one
     * fluid part. Each goes to the direction {@link WeaveSides#oldDirection} gives, with every value it had; the other
     * direction keeps the same colour and face, Off.
     */
    private void readOldSides(ListTag l) {
        for (int i = 0; i < Math.min(6, l.size()); i++) {
            CompoundTag c = l.getCompoundOrEmpty(i);
            WeaveCard.Settings s = WeaveCard.Settings.load(c.getCompoundOrEmpty("s"));
            boolean on = c.getBooleanOr("on", false), set = c.getBooleanOr("set", false);
            int dir = WeaveSides.oldDirection(true, s.out(), 0);
            Slot sl = parts[WeaveSides.REDSTONE][i][dir], other = parts[WeaveSides.REDSTONE][i][1 - dir];
            sl.s = s.with(i, dir == WeaveSides.OUT, s.colour());
            sl.on = on;
            sl.set = other.set = set;
            sl.cset = on || set;
            loadState(sl, c);
            other.s = other.s.with(i, dir != WeaveSides.OUT, s.colour());
            int side = i;
            c.getCompound("items").ifPresent(m -> readOldPart(WeaveSides.ITEMS, side, m));
            c.getCompound("fluids").ifPresent(m -> readOldPart(WeaveSides.FLUIDS, side, m));
        }
    }

    /** #185's item or fluid part (on, colour, face, flow) into its direction. */
    private void readOldPart(int type, int side, CompoundTag c) {
        WeaveCard.Flow f = WeaveCard.Flow.load(c.getCompoundOrEmpty("fl"));
        int dir = WeaveSides.oldDirection(false, false, f.mode());
        int colour = Math.clamp(c.getIntOr("c", WeaveCard.Settings.DEFAULT.colour()), 0, 15);
        int face = Math.clamp(c.getIntOr("face", parts[type][side][0].face), 0, 5);
        for (int d = 0; d < 2; d++) {
            Slot sl = parts[type][side][d];
            sl.set = true;
            sl.face = face;
            sl.s = sl.s.with(side, d == WeaveSides.OUT, colour);
        }
        Slot sl = parts[type][side][dir];
        sl.on = c.getBooleanOr("on", false);
        sl.cset = true;
        sl.flow = f;
    }

    private static ItemStack cardStack(CompoundTag c) {
        var id = net.minecraft.resources.Identifier.tryParse(c.getStringOr("item", ""));
        var item = id == null ? null : net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id);
        return item instanceof WeaveCard ? new ItemStack(item) : new ItemStack(Weave.REDSTONE_CARD.get());
    }

    @Nullable
    private static UUID parse(String s) {
        try {
            return s.isEmpty() ? null : UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ for GameTests, Jade and computers

    /** Row i's settings (0..5 a side's redstone: its In direction when on, else its Out one; then the wireless cards). */
    public WeaveCard.Settings card(int i) {
        return slot(i).s;
    }

    private Slot slot(int i) {
        return i < 6 ? sidePart(i, WeaveSides.REDSTONE) : cards.get(i - 6);
    }

    /** Row i is on (a side: its redstone In or Out). */
    public boolean rowOn(int i) {
        return i < 6 ? sideMode(WeaveSides.REDSTONE, i) != WeaveSides.OFF : slot(i).on;
    }

    public boolean rowSet(int i) {
        return slot(i).set;
    }

    public int cardValue(int i) {
        Slot sl = slot(i);
        return !sl.on ? 0 : sl.s.out() ? sl.st.output : sl.reading;
    }

    public boolean cardHeld(int i) {
        if (i < 6) return parts[WeaveSides.REDSTONE][i][WeaveSides.OUT].st.held;
        return slot(i).st.held;
    }

    public boolean cardBroken(int i) {
        return slot(i).broken;
    }

    /** The status line, as the screen shows it (#138: Jade's first line); {@link WeaveLogic#status}. */
    public dev.restjack.draconicascension.ui.StatusLine statusLine() {
        int used = 0, broken = 0, held = 0;
        for (Slot sl : everything()) {
            if (!sl.on) continue;
            used++;
            if (sl.broken) broken++;
            if (sl.st.held) held++;
        }
        // #187: an I/O counts the colours it uses (redstone, items and fluids), a Relay the colours that are on
        return WeaveLogic.status(io, links.isEmpty() && selfPair() ? 1 : links.size(), used, broken, held,
                Integer.bitCount(io ? cardMask() : litMask()));
    }

    /** An item or fluid In end and an Out or Stock end of its type and colour in this I/O: it works without links. */
    boolean selfPair() {
        List<Slot> m = movers();
        for (Slot a : m)
            if (a.takes())
                for (Slot b : m)
                    if (b.kind.equals(a.kind) && !b.takes() && b.s.colour() == a.s.colour() && !b.at.equals(a.at)) return true;
        return false;
    }

    public boolean seesAll(ServerPlayer p) {
        return TeamAccess.seesAll(owner, p);
    }

    public String ownerName() {
        return ownerName;
    }

    /** Test hook: set a side's redstone as the screen does (the player picked it): In, or Out. */
    public void sideForTest(Direction d, boolean out, int colour) {
        int i = d.ordinal();
        setMode(WeaveSides.REDSTONE, i, out ? WeaveSides.MODE_OUT : WeaveSides.MODE_IN);
        Slot sl = parts[WeaveSides.REDSTONE][i][out ? WeaveSides.OUT : WeaveSides.IN];
        sl.cset = true;
        setSlot(sl, sl.s.with(i, out, colour));
    }

    /** Test hook: set a side's redstone Out options. */
    public void sideForTest(Direction d, WeaveCard.Settings s) {
        int i = d.ordinal();
        setMode(WeaveSides.REDSTONE, i, s.out() ? WeaveSides.MODE_OUT : WeaveSides.MODE_IN);
        Slot sl = parts[WeaveSides.REDSTONE][i][s.out() ? WeaveSides.OUT : WeaveSides.IN];
        sl.cset = true;
        setSlot(sl, s.with(i, s.out(), s.colour()));
    }

    /** Test hook (#187): a side's type to a mode with its In and Out colours, as the screen sets them. */
    public void sideModeForTest(int type, Direction d, int mode, int inColour, int outColour) {
        int i = d.ordinal();
        for (int dir = 0; dir < 2; dir++) {
            Slot sl = parts[type][i][dir];
            sl.cset = true;
            sl.s = sl.s.with(i, dir == WeaveSides.OUT, dir == WeaveSides.IN ? inColour : outColour);
        }
        setMode(type, i, mode);
    }

    /** What one direction of a side's type holds (#187 tests). */
    public record DirState(boolean on, int colour, boolean invert, int power, int speed, int face, boolean set, WeaveCard.Flow flow, WeaveCard.Settings settings) {}

    public DirState dirState(int type, Direction d, int dir) {
        Slot sl = parts[type][d.ordinal()][dir];
        return new DirState(sl.on, sl.s.colour(), sl.s.invert(), sl.power, sl.speed, sl.face, sl.set, sl.flow, sl.s);
    }

    /** Test hook (#187): a direction's speed, or a redstone Out's power level. */
    public void speedForTest(int type, Direction d, int dir, int speed) {
        parts[type][d.ordinal()][dir].speed = WeaveSides.speed(speed);
        changed();
    }

    /** Test hook: link two crystals without a binder (no range check). */
    public void linkForTest(WeaveTile other) {
        links.add(other.worldPosition.immutable());
        other.links.add(worldPosition.immutable());
        changed();
        other.changed();
    }

    /** Test hook: an item or fluid card (#69) on face {@code face} of {@code target}, without a player. */
    public void moverForTest(boolean fluid, BlockPos target, Direction face, int colour, WeaveCard.Flow flow) {
        Slot sl = new Slot(new ItemStack(fluid ? Weave.FLUID_CARD.get() : Weave.ITEM_CARD.get()), target.immutable(), colour, false);
        sl.face = face.ordinal();
        sl.flow = flow;
        cards.add(sl);
        changed();
    }

    /** Wireless card k's flow, face and item (#185 save tests). */
    public WeaveCard.Flow cardFlow(int k) {
        return cards.get(k).flow;
    }

    public int cardFace(int k) {
        return cards.get(k).face;
    }

    public ItemStack cardItem(int k) {
        return cards.get(k).stack;
    }

    /** Test hook (#185): a side's item or fluid part on, as the screen sets it: an In flow on the In direction, else on Out. */
    public void sidePartForTest(Direction d, boolean fluid, int colour, WeaveCard.Flow flow) {
        int type = fluid ? WeaveSides.FLUIDS : WeaveSides.ITEMS, dir = WeaveSides.oldDirection(false, false, flow.mode());
        Slot sl = parts[type][d.ordinal()][dir];
        sl.on = sl.set = sl.cset = true;
        sl.flow = flow;
        sl.s = sl.s.with(sl.s.target(), sl.s.out(), colour);
        changed();
    }

    /** Test hook (#185): a side's item or fluid part as one: {on, flow mode, colour, face} of its In direction when on, else Out. */
    public int[] sidePartState(Direction d, boolean fluid) {
        Slot sl = sidePart(d.ordinal(), fluid ? WeaveSides.FLUIDS : WeaveSides.ITEMS);
        return new int[]{sl.on ? 1 : 0, sl.flow.mode(), sl.s.colour(), sl.face};
    }

    /**
     * #188: every end here that is on (side directions and cards), as type, colour and In or Out, for the Binder
     * strands. An item or fluid end that takes is In; one that gives or stocks is Out. A redstone end is In when it reads.
     */
    List<WeaveLinkChannels.End> channelEnds() {
        List<WeaveLinkChannels.End> l = new ArrayList<>();
        if (!io) return l;
        List<Slot> all = new ArrayList<>(cards);
        all.addAll(onParts());
        for (Slot sl : all) {
            if (!sl.on) continue;
            int type = sl.kind.equals(WeaveCard.ITEM) ? WeaveSides.ITEMS : sl.kind.equals(WeaveCard.FLUID) ? WeaveSides.FLUIDS : WeaveSides.REDSTONE;
            boolean in = sl.moves() ? sl.flow.mode() == WeaveLogic.IN : !sl.s.out();
            l.add(new WeaveLinkChannels.End(type, sl.s.colour(), in));
        }
        return l;
    }

    /** Jade (#187): each side direction that is on: {type, side, dir, colour, value (moved or power), broken, held, speed}. */
    public List<int[]> sideParts() {
        List<int[]> l = new ArrayList<>();
        if (!io) return l;
        for (int type = 0; type < WeaveSides.TYPES; type++)
            for (int i = 0; i < 6; i++)
                for (Slot sl : parts[type][i])
                    if (sl.on) l.add(new int[]{type, i, sl.dir, sl.s.colour(), cardValueOf(sl), sl.broken ? 1 : 0, sl.st.held ? 1 : 0, sl.speed});
        return l;
    }

    private static int cardValueOf(Slot sl) {
        if (sl.moves()) return sl.takes() ? sl.reading : 0;
        return sl.s.out() ? sl.st.output : sl.reading;
    }

    /** Test hook: run every item and fluid In card now. */
    public void moveForTest() {
        moveAll();
    }

    /** Test hook: a wireless card reading {@code target} without a player. */
    public void wirelessForTest(BlockPos target, int colour) {
        Slot sl = new Slot(new ItemStack(Weave.REDSTONE_CARD.get()), target.immutable(), colour, false);
        cards.add(sl);
        WeaveNet.watch(level, target, worldPosition);
        changed();
    }
}
