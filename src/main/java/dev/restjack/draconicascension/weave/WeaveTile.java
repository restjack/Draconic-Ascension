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
 * Weave Relay / Weave I/O block entity (#80). Both keep Weave links (both ends list each other). The I/O has six sides,
 * each Off, In or Out on a colour (guessed from the touching block until the player sets it: a lever is In, a lamp is
 * Out), plus wireless cards that read a block further away (In only). Redstone: In sides and cards put their power on
 * a colour, {@link WeaveNet#recompute} takes the strongest per colour across the network, Out sides give it out.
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
    private final Slot[] sides = new Slot[6];
    /** #185: each side also moves items and fluids to or from the block it touches (no card needed); Off until set. */
    private final Slot[] itemSides = new Slot[6], fluidSides = new Slot[6];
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
     * One side of the I/O (stack null) or one wireless card (reads {@code at}). A redstone card is In only; an item or
     * fluid card (#69) works on face {@code face} of {@code at} with its {@link WeaveCard.Flow}.
     */
    static final class Slot {
        final ItemStack stack;
        final BlockPos at;
        final String kind;
        int face = 1;
        WeaveCard.Flow flow = WeaveCard.Flow.DEFAULT;
        int turn; // round-robin: moves so far
        WeaveCard.Settings s;
        boolean on, set; // on: In or Out (a side can be Off); set: the player picked it (no more guessing)
        final RedstoneChannels.State st = new RedstoneChannels.State();
        int reading;
        boolean broken;

        Slot(int side) {
            stack = null;
            at = null;
            kind = WeaveCard.REDSTONE;
            s = WeaveCard.Settings.DEFAULT.with(side, false, WeaveCard.Settings.DEFAULT.colour());
        }

        /** #185: a side's item or fluid part, working on the block that side touches ({@code at}), Off until set. */
        Slot(String kind, BlockPos at, int side) {
            stack = null;
            this.at = at;
            this.kind = kind;
            face = Direction.values()[side].getOpposite().ordinal();
            s = WeaveCard.Settings.DEFAULT.with(side, false, WeaveCard.Settings.DEFAULT.colour());
        }

        Slot(ItemStack stack, BlockPos at, int colour, boolean invert) {
            this.stack = stack;
            this.at = at;
            kind = stack.getItem() instanceof WeaveCard c ? c.type : WeaveCard.REDSTONE;
            on = true;
            s = new WeaveCard.Settings(WeaveCard.Settings.WIRELESS, false, colour, invert, 0, false, 0, 0);
        }

        boolean in() { return on && !s.out(); }
        boolean out() { return on && s.out(); }
        boolean moves() { return !kind.equals(WeaveCard.REDSTONE); }
        boolean fluid() { return kind.equals(WeaveCard.FLUID); }
    }

    /** The wireless cards (item and fluid cards included). */
    List<Slot> cardSlots() {
        return cards;
    }

    /** #185: everything here that moves items or fluids: item and fluid cards, and the sides whose item or fluid part is on. */
    List<Slot> movers() {
        List<Slot> l = new ArrayList<>();
        if (!io) return l;
        for (Slot sl : cards) if (sl.moves()) l.add(sl);
        for (int i = 0; i < 6; i++) {
            if (itemSides[i].on) l.add(itemSides[i]);
            if (fluidSides[i].on) l.add(fluidSides[i]);
        }
        return l;
    }

    /** Side {@code side}'s part of {@code type} (0 redstone, 1 items, 2 fluids). */
    Slot sidePart(int side, int type) {
        return type == 1 ? itemSides[side] : type == 2 ? fluidSides[side] : sides[side];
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
        for (int i = 0; i < 6; i++) {
            sides[i] = new Slot(i);
            itemSides[i] = new Slot(WeaveCard.ITEM, pos.relative(Direction.values()[i]).immutable(), i);
            fluidSides[i] = new Slot(WeaveCard.FLUID, pos.relative(Direction.values()[i]).immutable(), i);
        }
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
            if (sl.flow.mode() != WeaveLogic.IN) continue;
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

    /** A side the player hasn't set follows the block it touches (see {@link #guessMode}). */
    private void guess(Direction d) {
        Slot sl = sides[d.ordinal()];
        if (sl.set || !sideUsable(d.ordinal()) || !(level instanceof ServerLevel) || !level.isLoaded(worldPosition.relative(d))) return;
        int m = guessMode(level.getBlockState(worldPosition.relative(d)), d);
        boolean on = m != 0, out = m == 2;
        if (on == sl.on && out == sl.s.out()) return;
        sl.on = on;
        setSlot(sl, sl.s.with(sl.s.target(), out, sl.s.colour()));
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

    private Iterable<Slot> all() {
        List<Slot> l = new ArrayList<>(6 + cards.size());
        l.addAll(Arrays.asList(sides));
        l.addAll(cards);
        return l;
    }

    /** {@link #all} plus the sides' item and fluid parts (#185). */
    private List<Slot> everything() {
        List<Slot> l = new ArrayList<>(18 + cards.size());
        l.addAll(Arrays.asList(sides));
        l.addAll(cards);
        l.addAll(Arrays.asList(itemSides));
        l.addAll(Arrays.asList(fluidSides));
        return l;
    }

    /** Puts this I/O's In sides and cards on their colours (strongest wins). */
    void offerIns(int[] ch) {
        if (!io) return;
        for (Slot sl : all()) {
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
        for (Slot sl : movers()) if (sl.flow.mode() != WeaveLogic.IN) sl.broken = level.isLoaded(sl.at) && level.getBlockState(sl.at).isAir();
        int limit = tuning().clockLimit();
        for (Slot sl : sides) {
            if (!sl.out()) continue;
            RedstoneChannels.feed(sl.s.outSettings(), sl.st, ch[sl.s.colour()], now, limit);
        }
        refresh(now);
        if (visual) updateBlock();
    }

    private void runTimers(long now) {
        int limit = tuning().clockLimit();
        for (Slot sl : sides) {
            if (!sl.out()) continue;
            RedstoneChannels.tick(sl.s.outSettings(), sl.st, now);
            RedstoneChannels.feed(sl.s.outSettings(), sl.st, channels[sl.s.colour()], now, limit); // a held card catches up
        }
        refresh(now);
    }

    /** New side outputs, the comparator, and the next timer wake-up. */
    private void refresh(long now) {
        int[] side = new int[6];
        long wake = -1;
        for (Slot sl : sides) {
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

    /** Side d's colour (dye id) when it is In or Out, else -1; for the side markers (redstone first, then items, fluids). */
    public int sideColour(Direction d) {
        if (!io) return -1;
        for (int type = 0; type < 3; type++) {
            Slot sl = sidePart(d.ordinal(), type);
            if (sl.on) return sl.s.colour();
        }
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
        boolean modeChange = s.out() != sl.s.out() || !s.outSettings().equals(sl.s.outSettings());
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
        for (BlockPos p : links)
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof WeaveTile t) t.markDirty();
    }

    /** Broken: links on the other ends go, the cards drop. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel) {
            for (Slot sl : cards) WeaveNet.unwatch(level, sl.at, worldPosition);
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
        JsonArray rows = new JsonArray();
        if (io) for (Slot sl : all()) rows.add(row(sl, all));
        // #185: each side's item and fluid parts, and which side a card's block touches
        if (io) for (int i = 0; i < 6; i++) {
            JsonObject r = rows.get(i).getAsJsonObject();
            r.add("mi", row(itemSides[i], all));
            r.add("mf", row(fluidSides[i], all));
        }
        if (io) for (int k = 0; k < cards.size(); k++) rows.get(6 + k).getAsJsonObject().addProperty("ns", touching(cards.get(k).at));
        o.add("rows", rows);
        // who sends and who takes each colour, across the whole network (the channel tooltips)
        JsonArray use = new JsonArray();
        for (WeaveTile t : WeaveNet.collect(this)) {
            if (!t.io) continue;
            for (Slot sl : t.everything()) {
                if (!sl.on) continue;
                JsonObject e = new JsonObject();
                e.addProperty("c", sl.s.colour());
                e.addProperty("o", sl.moves() ? sl.flow.mode() != WeaveLogic.IN : sl.s.out());
                e.addProperty("k", sl.kind);
                e.addProperty("b", t.targetBlock(sl));
                e.addProperty("h", t == this);
                e.addProperty("w", sl.stack != null);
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

    private JsonObject row(Slot sl, boolean all) {
        JsonObject c = new JsonObject();
        WeaveCard.Settings s = sl.s;
        c.addProperty("tg", s.target());
        c.addProperty("on", sl.on);
        c.addProperty("set", sl.set);
        c.addProperty("out", s.out());
        c.addProperty("c", s.colour());
        c.addProperty("inv", s.invert());
        c.addProperty("th", s.threshold());
        c.addProperty("tog", s.toggle());
        c.addProperty("pu", s.pulse());
        c.addProperty("de", s.delay());
        c.addProperty("v", !sl.on ? 0 : s.out() ? sl.st.output : sl.reading);
        c.addProperty("held", sl.st.held);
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
            c.addProperty("sk", f.stock());
            c.addProperty("fmo", f.filterMode());
            JsonArray fl = new JsonArray();
            for (String e : f.filter()) fl.add(e);
            c.add("fl", fl);
            c.addProperty("x", sl.at.getX());
            c.addProperty("y", sl.at.getY());
            c.addProperty("z", sl.at.getZ());
            c.addProperty("v", sl.flow.mode() == WeaveLogic.IN ? sl.reading : 0);
        }
        return c;
    }

    /** The side of this crystal that touches {@code p}, or -1. */
    private int touching(BlockPos p) {
        for (Direction d : Direction.values()) if (worldPosition.relative(d).equals(p)) return d.ordinal();
        return -1;
    }

    /** The description id of the block a side touches or a card reads ("" when it is air or not loaded). */
    private String targetBlock(Slot sl) {
        BlockPos p = sl.at != null ? sl.at : worldPosition.relative(Direction.values()[sl.s.target()]);
        if (!level.isLoaded(p)) return "";
        BlockState st = level.getBlockState(p);
        return st.isAir() ? "" : st.getBlock().getDescriptionId();
    }

    private static final Set<String> ACTIONS = Set.of("mode", "col", "inv", "th", "tog", "pu", "de", "take", "auto", "name", "cname", "cmp", "lock", "unlink",
            "pr", "rr", "sk", "fmo", "fadd", "fdel", "fclr", "face");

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
        if (i < 6 && !sideUsable(i)) return; // a Tap's other sides do nothing
        int type = msg.has("t") ? Math.clamp(msg.get("t").getAsInt(), 0, 2) : 0;
        if (i < 6 && type > 0) {
            sidePartAction(sidePart(i, type), a, msg, d, big);
            return;
        }
        Slot sl = i < 6 ? sides[i] : cards.get(i - 6);
        if (sl.moves() && flowAction(sl, a, msg, d, big)) return;
        WeaveCard.Settings s = sl.s;
        switch (a) {
            case "take" -> {
                if (sl.stack == null) return;
                cards.remove(sl);
                WeaveNet.unwatch(level, sl.at, worldPosition);
                if (!player.getInventory().add(sl.stack)) player.drop(sl.stack, false);
                changed();
                return;
            }
            case "auto" -> {
                if (sl.stack != null) return;
                sl.set = false;
                guess(Direction.values()[i]);
                changed();
                return;
            }
            case "mode" -> {
                if (sl.stack != null) return; // wireless cards read only
                int m = Math.floorMod((!sl.on ? 0 : s.out() ? 2 : 1) + d, 3); // Off, In, Out
                sl.set = true;
                sl.on = m != 0;
                s = s.with(s.target(), m == 2, s.colour());
            }
            case "col" -> s = s.with(s.target(), s.out(), WeaveLogic.nextColour(u, tier, s.colour(), d));
            case "inv" -> s = new WeaveCard.Settings(s.target(), s.out(), s.colour(), !s.invert(), s.threshold(), s.toggle(), s.pulse(), s.delay());
            case "th" -> s = new WeaveCard.Settings(s.target(), s.out(), s.colour(), s.invert(), Math.floorMod(s.threshold() + d, 16), s.toggle(), s.pulse(), s.delay());
            case "tog" -> s = new WeaveCard.Settings(s.target(), s.out(), s.colour(), s.invert(), s.threshold(), !s.toggle(), s.pulse(), s.delay());
            case "pu" -> s = new WeaveCard.Settings(s.target(), s.out(), s.colour(), s.invert(), s.threshold(), s.toggle(),
                    Math.clamp(s.pulse() + d * (big ? 10 : 1), 0, RedstoneChannels.MAX_PULSE), s.delay());
            case "de" -> s = new WeaveCard.Settings(s.target(), s.out(), s.colour(), s.invert(), s.threshold(), s.toggle(), s.pulse(),
                    Math.clamp(s.delay() + d * (big ? 10 : 1), 0, RedstoneChannels.MAX_DELAY));
            default -> {
                return;
            }
        }
        if (sl.stack == null && !a.equals("mode")) sl.set = true; // a side the player tuned keeps its mode
        setSlot(sl, s);
    }

    /**
     * #185: a side's item or fluid part. Mode steps Off, In, Out, Stock; colour as a card's; the rest as an item or
     * fluid card ({@link #flowAction}).
     */
    private void sidePartAction(Slot sl, String a, JsonObject msg, int d, boolean big) {
        switch (a) {
            case "mode" -> {
                int code = Math.floorMod(WeaveLogic.partCode(sl.on, sl.flow.mode()) + d, 4);
                sl.on = code != 0;
                if (sl.on) sl.flow = sl.flow.withMode(code - 1);
                sl.set = true;
                changed();
            }
            case "col" -> {
                sl.s = sl.s.with(sl.s.target(), sl.s.out(), WeaveLogic.nextColour(tuning(), tier, sl.s.colour(), d));
                changed();
            }
            case "take", "auto" -> {}
            default -> flowAction(sl, a, msg, d, big);
        }
    }

    /** An item or fluid card's own settings (#69); true when {@code a} was one of them. */
    private boolean flowAction(Slot sl, String a, JsonObject msg, int d, boolean big) {
        WeaveCard.Flow f = sl.flow;
        switch (a) {
            case "mode" -> f = f.withMode(Math.floorMod(f.mode() + d, 3));
            case "pr" -> f = f.withPriority(f.priority() + d);
            case "rr" -> f = f.withRoundRobin(!f.roundRobin());
            case "sk" -> {
                int step = sl.fluid() ? (big ? 10000 : 1000) : (big ? 64 : 1);
                if (!sl.fluid() && !big && f.stock() >= 64 && f.stock() % 64 == 0 && d > 0) step = 64; // stacks once at a full stack
                f = f.withStock(f.stock() + d * step);
            }
            case "fmo" -> f = f.withFilterMode(Math.floorMod(f.filterMode() + d, 3));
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
        ListTag sl6 = new ListTag();
        for (int i = 0; i < 6; i++) {
            CompoundTag c = saveState(sides[i]);
            // #185: new keys beside the old ones; an old save has none and loads them Off
            if (itemSides[i].on || itemSides[i].set) c.put("items", savePart(itemSides[i]));
            if (fluidSides[i].on || fluidSides[i].set) c.put("fluids", savePart(fluidSides[i]));
            sl6.add(c);
        }
        t.put("sides", sl6);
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
            t.getList("sides").ifPresent(l -> {
                for (int i = 0; i < Math.min(6, l.size()); i++) {
                    CompoundTag c = l.getCompoundOrEmpty(i);
                    Slot sl = new Slot(i);
                    WeaveCard.Settings s = WeaveCard.Settings.load(c.getCompoundOrEmpty("s"));
                    sl.s = s.with(i, s.out(), s.colour());
                    sl.on = c.getBooleanOr("on", false);
                    sl.set = c.getBooleanOr("set", false);
                    loadState(sl, c);
                    sides[i] = sl;
                    int side = i;
                    c.getCompound("items").ifPresent(m -> loadPart(itemSides[side], m));
                    c.getCompound("fluids").ifPresent(m -> loadPart(fluidSides[side], m));
                }
            });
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
                        Slot sl = sides[s.target()];
                        sl.s = s;
                        sl.on = sl.set = true;
                        loose.add(stack);
                    } else if (s.target() - 6 < oldRem.size()) {
                        cards.add(new Slot(stack, oldRem.get(s.target() - 6), s.colour(), s.invert()));
                    } else loose.add(stack);
                }
            });
        });
        long wake = -1;
        for (Slot sl : sides) {
            long w = sl.st.nextWake();
            if (w >= 0 && (wake < 0 || w < wake)) wake = w;
        }
        nextWake = wake;
    }

    /** #185: a side's item or fluid part: on, colour, the neighbour's face it uses, its {@link WeaveCard.Flow}. */
    static CompoundTag savePart(Slot sl) {
        CompoundTag c = new CompoundTag();
        c.putBoolean("on", sl.on);
        c.putInt("c", sl.s.colour());
        c.putInt("face", sl.face);
        c.put("fl", sl.flow.save());
        return c;
    }

    static void loadPart(Slot sl, CompoundTag c) {
        sl.on = c.getBooleanOr("on", false);
        sl.set = true;
        sl.s = sl.s.with(sl.s.target(), false, Math.clamp(c.getIntOr("c", sl.s.colour()), 0, 15));
        sl.face = Math.clamp(c.getIntOr("face", sl.face), 0, 5);
        sl.flow = WeaveCard.Flow.load(c.getCompoundOrEmpty("fl"));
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

    /** Row i's settings (0..5 the sides, then the wireless cards). */
    public WeaveCard.Settings card(int i) {
        return slot(i).s;
    }

    private Slot slot(int i) {
        return i < 6 ? sides[i] : cards.get(i - 6);
    }

    /** Row i is In or Out (a side can be Off). */
    public boolean rowOn(int i) {
        return slot(i).on;
    }

    public boolean rowSet(int i) {
        return slot(i).set;
    }

    public int cardValue(int i) {
        Slot sl = slot(i);
        return !sl.on ? 0 : sl.s.out() ? sl.st.output : sl.reading;
    }

    public boolean cardHeld(int i) {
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
        return WeaveLogic.status(io, links.isEmpty() && selfPair() ? 1 : links.size(), used, broken, held, Integer.bitCount(litMask()));
    }

    /** An item or fluid In card and an Out or Stock card of its type and colour in this I/O: it works without links. */
    boolean selfPair() {
        List<Slot> m = movers();
        for (Slot a : m)
            if (a.flow.mode() == WeaveLogic.IN)
                for (Slot b : m)
                    if (b.kind.equals(a.kind) && b.flow.mode() != WeaveLogic.IN && b.s.colour() == a.s.colour() && !b.at.equals(a.at)) return true;
        return false;
    }

    public boolean seesAll(ServerPlayer p) {
        return TeamAccess.seesAll(owner, p);
    }

    public String ownerName() {
        return ownerName;
    }

    /** Test hook: set a side as the screen does (the player picked it). */
    public void sideForTest(Direction d, boolean out, int colour) {
        Slot sl = sides[d.ordinal()];
        sl.on = sl.set = true;
        setSlot(sl, sl.s.with(d.ordinal(), out, colour));
    }

    /** Test hook: set a side's Out options. */
    public void sideForTest(Direction d, WeaveCard.Settings s) {
        Slot sl = sides[d.ordinal()];
        sl.on = sl.set = true;
        setSlot(sl, s.with(d.ordinal(), s.out(), s.colour()));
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

    /** Test hook (#185): a side's item or fluid part on, as the screen sets it. */
    public void sidePartForTest(Direction d, boolean fluid, int colour, WeaveCard.Flow flow) {
        Slot sl = sidePart(d.ordinal(), fluid ? 2 : 1);
        sl.on = sl.set = true;
        sl.flow = flow;
        sl.s = sl.s.with(sl.s.target(), false, colour);
        changed();
    }

    /** Test hook (#185): a side's item or fluid part as saved: {on, mode, colour, face}. */
    public int[] sidePartState(Direction d, boolean fluid) {
        Slot sl = sidePart(d.ordinal(), fluid ? 2 : 1);
        return new int[]{sl.on ? 1 : 0, sl.flow.mode(), sl.s.colour(), sl.face};
    }

    /** Jade (#185): each side's item and fluid part that is on: {type 1 / 2, side, mode, colour, moved, broken}. */
    public List<int[]> sideParts() {
        List<int[]> l = new ArrayList<>();
        if (!io) return l;
        for (int type = 1; type <= 2; type++)
            for (int i = 0; i < 6; i++) {
                Slot sl = sidePart(i, type);
                if (sl.on) l.add(new int[]{type, i, sl.flow.mode(), sl.s.colour(), sl.flow.mode() == WeaveLogic.IN ? sl.reading : 0, sl.broken ? 1 : 0});
            }
        return l;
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
