package dev.restjack.draconicascension.weave;

import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.IChangeListener;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.IRedstoneEmitter;
import com.brandon3055.brandonscore.lib.ITilePlaceListener;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.gadget.GadgetNet;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.UiSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Weave Relay / Weave I/O block entity (#80). Both keep Weave links (both ends list each other). The I/O has six sides;
 * each side has, for redstone, items and fluids (#185), a mode (Off, In, Out or Both) with an In colour and an Out
 * colour, and each direction its own settings (#187: filter, speed, priority, order; redstone Invert and power). A
 * side's redstone is guessed from the touching block until the player sets it (a lever is In, a lamp is Out). Threads
 * (#189, made with the Crystal Binder) work like more sides on one face of a block further away; they replaced the
 * wireless cards. Redstone: In sides and threads put their power on a colour, {@link WeaveNet#recompute} takes the
 * strongest per colour across the network, Out sides give it out. Items and fluids: {@link WeaveMover}.
 */
public class WeaveTile extends TileBCore implements IInteractTile, ITilePlaceListener, IRedstoneEmitter, IChangeListener,
        GadgetNet.Screen, dev.restjack.draconicascension.team.Owned {
    static final int NAME_MAX = 32;
    final int tier;
    final boolean io;
    /** #181: a Creative Weave Relay / I/O reads the Creative numbers ({@link WeaveLogic#creative}). */
    final boolean creative;
    /** #185: a Weave Tap, the one-sided I/O on a block's face (its one side faces that block). */
    final boolean tap;

    // saved
    final List<BlockPos> links = new ArrayList<>();
    /**
     * #187: each side's redstone, items and fluids ({@link WeaveSides#TYPES}), In and Out apart:
     * {@code parts[type][side][dir]}. A direction that is on is a working end; the side's mode is which are on.
     */
    final Slot[][][] parts = new Slot[WeaveSides.TYPES][6][2];
    /** #189: the threads, rows 6 and up in the screen. */
    final List<WeaveThread> threads = new ArrayList<>();
    final List<ItemStack> loose = new ArrayList<>(); // old cards (#189: they became threads), dropped on the first tick
    String name = "";
    final String[] chanNames = new String[WeaveLogic.COLOURS];
    UUID owner;
    String ownerName = "";
    boolean locked;
    int cmpColour = DyeColor.RED.getId();
    /**
     * #487: the shared Control on an I/O ({@link dev.restjack.draconicascension.ui.RedstoneControl#STANDARD}). While it
     * stops the I/O, no item, fluid or energy goes in or out at its sides and threads; its redstone colours keep working
     * (the Weave carries redstone, so a stop there would cut signals other blocks rely on). Saved as "red"; an I/O saved
     * before has none: Always on (0). Copied with the design (Crystal Binder).
     */
    int redstone;
    /** #487: a redstone signal reaches the block (read on each move tick; not saved). */
    boolean signal;

    // runtime (channels and lit also go to the client for the renderer)
    int[] channels = new int[WeaveLogic.COLOURS];
    /**
     * #462: the colours that are on ({@link #litMask}) for the client's jewels and gem. On a redstone clock they change
     * with every pulse; this one value goes instead of the whole block entity. Not saved.
     */
    final com.brandon3055.brandonscore.lib.datamanager.ManagedInt litSync = register(new com.brandon3055.brandonscore.lib.datamanager.ManagedInt(
            "lit", 0, com.brandon3055.brandonscore.lib.datamanager.DataFlags.SYNC_TILE, com.brandon3055.brandonscore.lib.datamanager.DataFlags.DONT_DIRTY));
    /**
     * #565: the channel jewels ({@link WeaveJewels}): the use word (colours a side, thread or link uses, and whether
     * the Control stops the I/O) and the colours that moved in the last second. Worked out every
     * {@link WeaveJewels#STEP} ticks and sent only when they change. Not saved.
     */
    private final com.brandon3055.brandonscore.lib.datamanager.ManagedInt jewelUse = register(new com.brandon3055.brandonscore.lib.datamanager.ManagedInt(
            "juse", 0, com.brandon3055.brandonscore.lib.datamanager.DataFlags.SYNC_TILE, com.brandon3055.brandonscore.lib.datamanager.DataFlags.DONT_DIRTY));
    private final com.brandon3055.brandonscore.lib.datamanager.ManagedInt jewelTraffic = register(new com.brandon3055.brandonscore.lib.datamanager.ManagedInt(
            "jtraffic", 0, com.brandon3055.brandonscore.lib.datamanager.DataFlags.SYNC_TILE, com.brandon3055.brandonscore.lib.datamanager.DataFlags.DONT_DIRTY));
    private final WeaveJewels.Traffic traffic = new WeaveJewels.Traffic();
    /** #565: the colours on this crystal's links ({@link WeaveStrands#update}). */
    private int linkColours;
    /** #661: what the last link-channel pass over this crystal's network saw ({@link WeaveStrands#update}); not saved. */
    Object strandSig;
    final int[] sideOut = new int[6];
    boolean dirty = true;
    long nextWake = -1;
    int lastCmp = -1, netSize = 1;
    private long lastSound = -1;
    /** The Weave this crystal was last worked out with ({@link WeaveNet#recompute}); item and fluid cards move over it. */
    private List<WeaveTile> weave = List.of();
    /** #667: the Binder's thread work ({@link WeaveThreadOps}). */
    final WeaveThreadOps threadOps = new WeaveThreadOps(this);
    /** #667: copy, paste and the saved list ({@link WeaveDesigns}). */
    final WeaveDesigns designs = new WeaveDesigns(this);
    /** #667: the screen's state and clicks ({@link WeaveScreenState}, {@link WeaveActions}). */
    final WeaveScreenState screen = new WeaveScreenState(this);
    final WeaveActions actions = new WeaveActions(this);
    /** #670: the logic slots ({@link WeaveLogicCards}). */
    final WeaveLogicCards logic = new WeaveLogicCards(this);
    /** #667: save and load ({@link WeaveSave}). */
    private final WeaveSave save = new WeaveSave(this);
    /** #667: the GameTest hooks ({@link WeaveTestAccess}). */
    private final WeaveTestAccess test = new WeaveTestAccess(this);

    /**
     * One direction of one side's or thread's type (#187, #189), or (only while an old save loads) one wireless card.
     * It works on face {@code face} of {@code at} with its {@link WeaveCard.Flow}. Its flow mode is always In for its
     * In direction, Out or Stock for its Out direction.
     */
    static final class Slot {
        final BlockPos at;
        /** #189: part of a thread (its block is further away; redstone In only; at most the thread speed). */
        boolean thread;
        /** #189: the thread it is part of, or null. */
        @Nullable WeaveThread home;
        /** #669: the built-in block whose port this is (on a Relay), or null; {@link #port} is its port number. */
        @Nullable BuiltInLink node;
        int port;
        final String kind;
        /** {@link WeaveSides#IN} or {@link WeaveSides#OUT}. */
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
            this.at = at;
            this.kind = kind;
            this.dir = dir;
            face = Direction.values()[side].getOpposite().ordinal();
            s = WeaveCard.Settings.DEFAULT.with(side, dir == WeaveSides.OUT, WeaveCard.Settings.DEFAULT.colour());
            flow = WeaveCard.Flow.DEFAULT.withMode(dir == WeaveSides.IN ? WeaveLogic.IN : WeaveLogic.OUT);
        }

        boolean in() { return on && !s.out(); }
        boolean out() { return on && s.out(); }
        boolean moves() { return !kind.equals(WeaveCard.REDSTONE); }
        boolean fluid() { return kind.equals(WeaveCard.FLUID); }
        /** #81: an energy end (no filter, no Stock). */
        boolean energy() { return kind.equals(WeaveCard.ENERGY); }
        /** An item or fluid end that takes from its block (In). */
        boolean takes() { return on && moves() && flow.mode() == WeaveLogic.IN; }
        /** #189: the speed it moves at: a thread never faster than the server's thread speed. */
        int pace() { return thread ? WeaveThreads.speed(speed, WeaveConfig.tuning().threadSpeed()) : speed; }
        /** #192: part of a thread whose block is protected now (another team's claim or Ward Crystal). */
        boolean guarded() { return home != null && home.guarded; }
        /** For Jade and the Binder lines: 0 works, 1 broken (block gone or changed), 2 protected (#192). */
        int badCode() { return !broken ? 0 : guarded() ? 2 : 1; }
        /** #189: the type index ({@link WeaveSides#REDSTONE} ...). */
        int type() {
            return kind.equals(WeaveCard.ITEM) ? WeaveSides.ITEMS : kind.equals(WeaveCard.FLUID) ? WeaveSides.FLUIDS
                    : kind.equals(WeaveCard.ENERGY) ? WeaveSides.ENERGY : WeaveSides.REDSTONE;
        }

        /** #189: one direction of a thread's type, on face {@code face} of {@code at}, Off until set. */
        static Slot thread(String kind, BlockPos at, int face, int dir) {
            Slot sl = new Slot(kind, at, 0, dir);
            sl.thread = true;
            sl.face = face;
            sl.s = sl.s.with(WeaveCard.Settings.WIRELESS, dir == WeaveSides.OUT, sl.s.colour());
            sl.speed = WeaveSides.HALF;
            sl.set = true;
            return sl;
        }

        /** #669: port {@code k} of a built-in block linked to a Relay: Off until the player turns it on in the Relay's screen. */
        static Slot port(BuiltInLink link, int k) {
            WeaveBuiltIns.Port p = link.kind.port(k);
            Slot sl = thread(KINDS[p.type()], link.at, 1, p.dir());
            sl.thread = false;
            sl.node = link;
            sl.port = k;
            return sl;
        }

        /** The redstone Out rules, with the power level. */
        RedstoneChannels.Out outRules() {
            return new RedstoneChannels.Out(s.invert(), s.threshold(), s.toggle(), s.pulse(), s.delay(), power);
        }
    }

    private static final String[] KINDS = {WeaveCard.REDSTONE, WeaveCard.ITEM, WeaveCard.FLUID, WeaveCard.ENERGY};

    /**
     * #189: a Weave WeaveThread: one face of a block nearby, worked like a side ({@code parts[type][dir]}, the same settings).
     * {@code block} is the block it was made on (description id): another block there, or none, stops it (nothing goes
     * into a different block) until the thread is cut or made again with the Binder.
     */
    static final class WeaveThread {
        final BlockPos at;
        final int face;
        String block;
        /**
         * #192: the block is protected now (another team's FTB claim, or an active Ward Crystal of someone who is not
         * the owner's team or ally): the thread stops, as if broken. Checked on a slow timer, not saved.
         */
        boolean guarded;
        /**
         * When the thread was made (game time; -1: not known yet, set on the next tick): a stranger's Ward Crystal
         * painted after that does not stop it ({@link WeaveTile#guardedAt}). Saved; a thread from an older save counts from its
         * first tick after loading.
         */
        long since = -1;
        final Slot[][] parts = new Slot[WeaveSides.TYPES][2];

        WeaveThread(BlockPos at, int face, String block) {
            this.at = at.immutable();
            this.face = face;
            this.block = block;
            for (int type = 0; type < WeaveSides.TYPES; type++)
                for (int dir = 0; dir < 2; dir++) {
                    parts[type][dir] = Slot.thread(KINDS[type], this.at, face, dir);
                    parts[type][dir].home = this;
                }
        }

        int mode(int type) {
            return WeaveSides.mode(parts[type][WeaveSides.IN].on, parts[type][WeaveSides.OUT].on);
        }

        boolean any() {
            for (Slot[] t : parts) for (Slot sl : t) if (sl.on) return true;
            return false;
        }
    }

    /**
     * #669: a block with a built-in crystal ({@link WeaveBuiltIn}) linked to this Relay: where it is, its kind and one
     * slot per fixed port ({@link Slot#port}). It takes one of the Relay's link slots. The ports work like a thread's
     * ends on that block, but reach only the block's own contents ({@link WeaveBuiltIn#weaveItems} and its redstone).
     */
    static final class BuiltInLink {
        final BlockPos at;
        final WeaveBuiltIns.Kind kind;
        final Slot[] ports;
        /** What each redstone Out port last gave the block (-1: not yet), so the block hears only changes. */
        final int[] given;
        /** #685: this link's row id for the screen (not saved; never reused while the server runs), so a click names it, not its place. */
        final int id = IDS.incrementAndGet();
        private static final java.util.concurrent.atomic.AtomicInteger IDS = new java.util.concurrent.atomic.AtomicInteger();

        BuiltInLink(BlockPos at, WeaveBuiltIns.Kind kind) {
            this.at = at.immutable();
            this.kind = kind;
            ports = new Slot[kind.ports().size()];
            given = new int[ports.length];
            Arrays.fill(given, -1);
            for (int k = 0; k < ports.length; k++) ports[k] = Slot.port(this, k);
        }
    }

    /** #669: the built-in blocks linked to this Relay (saved; always empty on an I/O or Tap). */
    final List<BuiltInLink> builtIns = new ArrayList<>();
    /** #669: the switch as the last network pass saw it (a change makes a new pass). */
    private boolean builtInOn;

    /** #189: row {@code row}'s two directions of {@code type}: a side (0..5) or a thread (6 and up). */
    Slot[] dirs(int row, int type) {
        return row < 6 ? parts[type][row] : threads.get(row - 6).parts[type];
    }

    /** One direction of side {@code side}'s {@code type} (#187). */
    Slot part(int type, int side, int dir) {
        return parts[type][side][dir];
    }

    /** Side {@code side}'s mode for {@code type}: which directions are on. */
    public int sideMode(int type, int side) {
        return WeaveSides.mode(parts[type][side][WeaveSides.IN].on, parts[type][side][WeaveSides.OUT].on);
    }

    /** Every side direction that is on, redstone first, In before Out; then each thread's (#189); then (#669) each built-in port's. */
    private List<Slot> onParts() {
        List<Slot> l = new ArrayList<>();
        if (io) {
            for (Slot[][] type : parts)
                for (Slot[] side : type)
                    for (Slot sl : side) if (sl.on) l.add(sl);
            for (WeaveThread th : threads)
                for (Slot[] type : th.parts)
                    for (Slot sl : type) if (sl.on) l.add(sl);
        }
        for (BuiltInLink b : builtIns)
            for (Slot sl : b.ports) if (sl.on) l.add(sl);
        return l;
    }

    /**
     * An item or fluid end with nothing on the Weave to work with: an In with no Out or Stock end of its type and colour
     * (on another block), or an Out / Stock with no In. Nothing moves through it, so the status line must not say Working.
     * #228: an energy end looks only on this crystal (its sides and threads), since energy never crosses a link.
     */
    boolean lone(Slot sl) {
        if (!sl.on || !sl.moves()) return false;
        return !pairsOn(sl, sl.energy() || weave.isEmpty() ? List.of(this) : weave);
    }

    /**
     * #228: an energy end whose only partner is on another crystal, over a link (an old save or design from before
     * Weave energy went local). It keeps its settings but moves nothing; the screen and Jade say why.
     */
    boolean energyFar(Slot sl) {
        return sl.on && sl.energy() && lone(sl) && !weave.isEmpty() && pairsOn(sl, weave);
    }

    /** #228: how many energy ends here wait for a partner that is over a link ({@link #energyFar}), for Jade. */
    public int energyFarCount() {
        int n = 0;
        for (Slot sl : everything()) if (energyFar(sl)) n++;
        return n;
    }

    /** An end of {@code sl}'s type and colour going the other way, on another block, on one of {@code crystals}. */
    private static boolean pairsOn(Slot sl, List<WeaveTile> crystals) {
        for (WeaveTile t : crystals) {
            if (t.isRemoved()) continue;
            for (Slot o : t.movers())
                if (o.kind.equals(sl.kind) && o.s.colour() == sl.s.colour() && o.takes() != sl.takes() && !o.at.equals(sl.at)) return true;
        }
        return false;
    }

    /**
     * A Rift Vault at this end whose side (the vault's own setting) refuses it: an In needs the side on Extract or Both,
     * an Out on Insert or Both. The vault answers pipes with nothing then, so the end looks set but never moves.
     */
    boolean vaultRefuses(Slot sl) {
        if (!sl.on || !sl.moves() || sl.fluid() || sl.energy() || level == null || !level.isLoaded(sl.at)) return false;
        if (!(level.getBlockEntity(sl.at) instanceof dev.restjack.draconicascension.vault.VaultTile v)) return false;
        if (v.mayUse(owner)) return false; // the I/O works as its owner's hand: the side setting doesn't stop it
        int mode = v.sideMode(Direction.values()[sl.face]);
        return sl.takes() ? !dev.restjack.draconicascension.vault.VaultLogic.mayExtract(mode)
                : !dev.restjack.draconicascension.vault.VaultLogic.mayInsert(mode, true);
    }

    /** #185 / #187 / #189: everything here that moves items or fluids: the side and thread directions that are on. */
    List<Slot> movers() {
        List<Slot> l = new ArrayList<>();
        for (Slot sl : onParts()) if (sl.moves()) l.add(sl); // #669: on a Relay, its built-in ports only
        return l;
    }

    /**
     * #189: a thread end can't work: its block is loaded and gone, or another block took its place (nothing goes into a
     * different block), or (#192) its block is protected now. A side end: its block is air (as before).
     */
    boolean gone(Slot sl) {
        if (sl.node != null) return level.isLoaded(sl.at) && nodeOf(sl.node) == null; // #669: the block is gone, unlinked or the switch is off
        if (sl.guarded()) return true; // #192: protected now: nothing goes in or out
        if (!level.isLoaded(sl.at)) return false;
        BlockState st = level.getBlockState(sl.at);
        if (st.isAir()) return true;
        if (sl.home == null) return false;
        if (sl.home.block.isEmpty()) { // a thread from an old card: it takes the block it finds the first time
            sl.home.block = st.getBlock().getDescriptionId();
            setChanged();
        }
        return !st.getBlock().getDescriptionId().equals(sl.home.block);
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
        creative = state.getBlock() instanceof WeaveBlock b && b.creative;
        tap = state.getBlock() instanceof WeaveTapBlock;
        Arrays.fill(chanNames, "");
        resetParts();
    }

    /** Every side direction back to Off with the default settings. */
    void resetParts() {
        for (int type = 0; type < WeaveSides.TYPES; type++)
            for (int i = 0; i < 6; i++)
                for (int dir = 0; dir < 2; dir++)
                    parts[type][i][dir] = new Slot(KINDS[type], worldPosition.relative(Direction.values()[i]).immutable(), i, dir);
    }

    public int tier() { return tier; }
    public boolean io() { return io; }

    /** #487: the saved Control (redstone control) int, {@link dev.restjack.draconicascension.ui.RedstoneControl#STANDARD}. */
    public int redstone() { return redstone; }

    /** #487: true while the Control lets this I/O move items, fluids and energy (a Relay moves nothing: always true). */
    public boolean running() {
        return !io || dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.runs(redstone, signal);
    }

    /** #487: a computer sets an I/O's Control (refused on a Relay, or an I/O no player owns). */
    public @Nullable String computerRedstone(String mode) {
        if (!io) return "Only a Weave I/O or Weave Tap has a Control";
        return dev.restjack.draconicascension.compat.ComputerAccess.setRedstone(owner, mode, c -> {
            redstone = c;
            setChanged();
        });
    }

    public List<BlockPos> links() { return links; }
    public int threadCount() { return threads.size(); }
    public int[] channels() { return channels; }
    public String networkName() { return name; }
    public String channelName(int dye) { return chanNames[dye]; }
    /** Rows: the six sides, then the threads (#189). */
    public int rowCount() { return 6 + threads.size(); }
    public int netSize() { return netSize; }
    /** #667: the GameTest hooks, also used by the dev showcase and the screen shots. */
    public WeaveTestAccess test() { return test; }

    WeaveLogic.Tuning tuning() {
        return creative ? WeaveLogic.creative(WeaveConfig.tuning()) : WeaveConfig.tuning(); // #181
    }

    /** #181: a Creative Weave Relay / I/O. */
    public boolean creative() {
        return creative;
    }

    /** Recompute the network on this crystal's next tick (neighbour, remote target, card or link change). */
    public void markDirty() {
        dirty = true;
    }

    /** #223: a network pass ({@link WeaveNet#recompute}) has just read this crystal; no pass of its own is needed. */
    void clearDirty() {
        dirty = false;
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel)) return;
        if (!loose.isEmpty()) { // #189: old cards became threads; the card items drop here (nothing is lost)
            dev.restjack.draconicascension.LoadMigrations.moveOrDrop(level, worldPosition, new ArrayList<>(loose), it -> it);
            loose.clear();
        }
        if (guessAll) {
            guessAll = false;
            for (Direction d : Direction.values()) guess(d);
        }
        if (logic.due(level.getGameTime())) dirty = true; // #670: a Timer's turn, a held card, a switch change
        if (dirty) {
            dirty = false;
            WeaveNet.recompute(this);
        } else if (nextWake >= 0 && level.getGameTime() >= nextWake) {
            runTimers(level.getGameTime());
        }
        if (stampThreads) {
            stampThreads = false;
            for (WeaveThread th : threads) if (th.since < 0) {
                th.since = level.getGameTime();
                setChanged();
            }
        }
        if (!threads.isEmpty()) checkThreads(); // #192: nothing to do without threads
        if (!builtIns.isEmpty() && (level.getGameTime() + worldPosition.asLong()) % 20 == 0) checkBuiltIns(); // #669
        // #69: item and fluid In cards, spread over the ticks by position (#669: and a Relay's built-in item ports)
        if ((io || !builtIns.isEmpty()) && (level.getGameTime() + worldPosition.asLong()) % WeaveLogic.MOVE_TICKS == 0) {
            signal = level.hasNeighborSignal(worldPosition); // #487: the Control
            if (running()) moveAll();
        }
        if (io && WeaveJewels.due(level.getGameTime(), worldPosition.asLong())) updateJewels(level.getGameTime()); // #565
    }

    /** #565: the jewels' two masks; the data manager sends a value only when it changed. */
    private void updateJewels(long now) {
        jewelUse.set(WeaveJewels.useWord(cardMask(), linkColours, !running()));
        jewelTraffic.set(traffic.mask(now));
    }

    /** #565: something moved on colour {@code dye} through an end of this I/O (the jewel pulses for a second). */
    void noteTraffic(int dye) {
        if (io && level != null) traffic.note(dye, level.getGameTime());
    }

    /** #565: the colours this crystal's links carry ({@link WeaveStrands#update}). */
    void linkColours(int mask) {
        linkColours = mask;
    }

    /** #565: the jewels' use word ({@link WeaveJewels#useWord}), as last sent to the client. */
    public int jewelUse() {
        return jewelUse.get();
    }

    /** #565: the colours that moved in the last second, as last sent to the client. */
    public int jewelTraffic() {
        return jewelTraffic.get();
    }

    void moveAll() {
        for (Slot sl : movers()) {
            if (!sl.takes()) continue;
            sl.broken = gone(sl);
            sl.reading = sl.broken ? 0 : WeaveMover.move((ServerLevel) level, this, sl, weave.isEmpty() ? List.of(this) : weave);
            if (sl.reading > 0) noteTraffic(sl.s.colour()); // #565
        }
    }

    /** #192: next timed protection check (-1: not planned yet), the last check, and the Ward Crystal changes it saw. */
    private long checkAt = -1, checkedAt = Long.MIN_VALUE / 2, wardsSeen;

    /**
     * #192: re-checks each thread's block for claims and Ward Crystals ({@link #guardedAt}) on a slow timer
     * ({@link WeaveConfig#threadCheckTicks}), and within a second of a Ward Crystal changing ({@link WeaveThreads#checkDue}).
     * Only blocks in loaded chunks are checked; an unloaded one keeps its last state. A thread that turns protected
     * stops (its ends show as broken with a "protected" note); it works again at the first check that finds it free.
     */
    private void checkThreads() {
        long now = level.getGameTime(), wards = dev.restjack.draconicascension.ward.WardIndex.changes();
        if (checkAt < 0) {
            checkAt = WeaveThreads.firstCheck(now, worldPosition.asLong());
            wardsSeen = wards;
        }
        if (!WeaveThreads.checkDue(now, checkAt, checkedAt, wardsSeen, wards)) return;
        checkAt = now + WeaveConfig.threadCheckTicks();
        checkedAt = now;
        wardsSeen = wards;
        boolean flip = false;
        for (WeaveThread th : threads) {
            if (!level.isLoaded(th.at)) continue;
            boolean g = guardedAt(th.at, th.since < 0 ? Long.MAX_VALUE : th.since);
            if (g == th.guarded) continue;
            th.guarded = g;
            flip = true;
            for (Slot[] t : th.parts) for (Slot sl : t) sl.broken = sl.on && gone(sl);
        }
        if (flip) changed(); // recompute on the next tick (a redstone In reads 0 while protected), save, send the new look
    }

    /**
     * #192: is the block at {@code at} protected from this crystal's owner now? Another team's FTB claim, or an active
     * Ward Crystal of someone who is not the owner, their team or an FTB ally (the make-time rules of #189 / #191,
     * with the owner in place of the player who clicked; spawn protection needs a player online, so only the Binder
     * checks it). A crystal with no owner counts as a stranger to every ward. A ward counts only when it warded the
     * chunk at or before game time {@code from}, when the thread was made: a thread that was there first keeps working.
     */
    boolean guardedAt(BlockPos at, long from) {
        if (!(level instanceof ServerLevel sl)) return false;
        if (owner != null && dev.restjack.draconicascension.pedestal.PedestalTravel.blocked(sl, at, owner, true, false)) return true;
        int cx = at.getX() >> 4, cz = at.getZ() >> 4;
        for (dev.restjack.draconicascension.ward.WardCrystalTile w : dev.restjack.draconicascension.ward.WardIndex.at(sl, cx, cz))
            if (w.active() && w.guardsSince(cx, cz, from) && !TeamAccess.who(sl.getServer(), w.owner(), owner).friend()) return true;
        return false;
    }

    @Override
    public void onNeighborChange(BlockPos neighbor) {
        if (!io) return;
        dirty = true;
        for (Direction d : Direction.values()) if (worldPosition.relative(d).equals(neighbor)) guess(d);
    }

    boolean guessAll = true;

    /** A side's redstone the player hasn't set follows the block it touches (see {@link #guessMode}). */
    void guess(Direction d) {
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
    List<Slot> redOuts() {
        List<Slot> l = new ArrayList<>(6);
        for (Slot[] side : parts[WeaveSides.REDSTONE]) l.add(side[WeaveSides.OUT]);
        return l;
    }

    /** Every working end: the side and thread directions that are on (#187, #189). */
    List<Slot> everything() {
        return onParts();
    }

    /** Puts this I/O's redstone In sides and threads on their colours (strongest wins). */
    void offerIns(int[] ch) {
        for (Slot sl : everything()) { // #669: on a Relay, its built-in ports only
            if (!sl.in() || sl.moves()) continue;
            sl.reading = readIn(sl);
            RedstoneChannels.offer(ch, sl.s.colour(), RedstoneChannels.in(sl.reading, sl.s.invert()));
        }
    }

    /** The network's colours, worked out by {@link WeaveNet#recompute}. */
    void apply(int[] ch, long now, List<WeaveTile> net) {
        boolean visual = lit(channels) != lit(ch);
        if (visual && io) traffic.noteAll(lit(channels) ^ lit(ch), now); // #565: a redstone colour switched
        channels = ch.clone();
        this.weave = net;
        netSize = net.size();
        for (Slot sl : movers()) if (!sl.takes()) sl.broken = gone(sl);
        int limit = tuning().clockLimit();
        for (Slot sl : redOuts()) {
            if (!sl.out()) continue;
            RedstoneChannels.feed(sl.outRules(), sl.st, ch[sl.s.colour()], now, limit);
        }
        for (Slot sl : portOuts()) RedstoneChannels.feed(sl.outRules(), sl.st, ch[sl.s.colour()], now, limit); // #669
        refresh(now);
        if (visual) litSync.set(lit(channels)); // #462: was updateBlock(), the whole block entity
    }

    private void runTimers(long now) {
        int limit = tuning().clockLimit();
        for (Slot sl : redOuts()) {
            if (!sl.out()) continue;
            RedstoneChannels.tick(sl.outRules(), sl.st, now);
            RedstoneChannels.feed(sl.outRules(), sl.st, channels[sl.s.colour()], now, limit); // a held card catches up
        }
        for (Slot sl : portOuts()) {
            RedstoneChannels.tick(sl.outRules(), sl.st, now);
            RedstoneChannels.feed(sl.outRules(), sl.st, channels[sl.s.colour()], now, limit);
        }
        refresh(now);
    }

    /** New side outputs, the comparator, and the next timer wake-up. */
    void refresh(long now) {
        int[] side = new int[6];
        long wake = -1;
        for (Slot sl : redOuts()) {
            if (!sl.out()) continue;
            side[sl.s.target()] = sl.st.output;
            long w = sl.st.nextWake();
            if (w >= 0 && (wake < 0 || w < wake)) wake = w;
        }
        for (Slot sl : portOuts()) {
            long w = sl.st.nextWake();
            if (w >= 0 && (wake < 0 || w < wake)) wake = w;
        }
        nextWake = wake;
        givePorts(); // #669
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
    static int lit(int[] ch) {
        int m = 0;
        for (int i = 0; i < ch.length; i++) if (ch[i] > 0) m |= 1 << i;
        return m;
    }

    public int litMask() {
        return level != null && level.isClientSide() ? litSync.get() : lit(channels);
    }

    /** Colours this I/O uses (a side that is In or Out, or a card), as a bit mask (its jewels light only for these). */
    public int cardMask() {
        int m = 0;
        if (io) for (Slot sl : everything()) if (sl.on) m |= 1 << sl.s.colour();
        return m | logic.mask(); // #670: the logic cards' colours
    }

    /** #670: logic slots and the cards in them, for Jade: per card {gate, a, b, out, n, op, readA, readB, output, count, state}. */
    public int logicSlots() {
        return logic.slots();
    }

    public int[] logicParts() {
        return logic.jade();
    }

    /** #669: the colours this Relay's built-in ports use. */
    int portMask() {
        int m = 0;
        for (BuiltInLink b : builtIns) for (Slot sl : b.ports) if (sl.on) m |= 1 << sl.s.colour();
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
        if (sl.node != null) { // #669: what the built-in block gives on this port
            if (!level.isLoaded(sl.at)) return 0;
            WeaveBuiltIn b = nodeOf(sl.node);
            sl.broken = b == null;
            return b == null ? 0 : Math.clamp(b.weaveSignal(sl.port), 0, 15);
        }
        int tg = sl.s.target();
        if (tg < 6) return readSide(Direction.values()[tg]);
        BlockPos p = sl.at;
        if (!level.isLoaded(p)) return 0;
        BlockState s = level.getBlockState(p);
        if (gone(sl)) { // #189: gone, or another block there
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
    void tell(ServerPlayer p, String key, Feedback.Kind kind, Object... args) {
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
        boolean mine = links.contains(other.worldPosition), theirs = other.links.contains(worldPosition);
        if (mine && theirs) {
            unlink(other.worldPosition);
            other.unlink(worldPosition);
            tell(p, "unlinked", Feedback.Kind.DONE);
            sound(false);
            return;
        }
        // #658: a one-way link (left by a crystal broken while this end's chunk was not loaded) is made whole, not unlinked
        WeaveLogic.Tuning u = tuning();
        if (!mine && linkCount() >= linkMax() || !theirs && other.linkCount() >= other.linkMax()) { // #669: built-in links take slots too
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
        addLink(other.worldPosition);
        other.addLink(worldPosition);
        changed();
        other.changed();
        tell(p, "linked", Feedback.Kind.DONE, other.worldPosition.toShortString());
        sound(true);
        dev.restjack.draconicascension.advancement.DATriggers.fire(dev.restjack.draconicascension.advancement.DATriggers.WEAVE_LINKED, p); // #444
    }

    /** Links this crystal may have: the tier's, or {@link WeaveLogic#TAP_LINKS} for a Tap (#185). */
    public int linkMax() {
        return tap ? WeaveLogic.TAP_LINKS : tuning().links()[tier];
    }

    void unlink(BlockPos p) {
        if (links.removeIf(p::equals)) changed();
    }

    /** #669: the link slots in use: crystal links and built-in blocks. */
    public int linkCount() {
        return links.size() + builtIns.size();
    }

    // ------------------------------------------------------------------ built-in blocks (#669)

    /** #669: the built-in blocks linked here, as positions (for Jade, the screen and tests). */
    public List<BlockPos> builtInLinks() {
        return builtIns.stream().map(b -> b.at).toList();
    }

    /** #669: does this Relay list the built-in block at {@code at}? */
    public boolean listsBuiltIn(BlockPos at) {
        return builtInAt(at) != null;
    }

    @Nullable BuiltInLink builtInAt(BlockPos at) {
        for (BuiltInLink b : builtIns) if (b.at.equals(at)) return b;
        return null;
    }

    /**
     * #669: the block of {@code link} when its ports may work now: the switch is on, the block is loaded, is still a
     * built-in block of the same kind and lists this Relay back. Else null (its ports read 0 and move nothing).
     */
    @Nullable WeaveBuiltIn nodeOf(BuiltInLink link) {
        if (!WeaveBuiltIns.enabled() || level == null || !level.isLoaded(link.at)) return null;
        WeaveBuiltIn b = WeaveBuiltIns.at(level, link.at);
        return b != null && b.weaveKind() == link.kind && worldPosition.equals(b.weaveRelay()) ? b : null;
    }

    /** #669: the store behind an item port ({@link WeaveMover}), or null. */
    net.neoforged.neoforge.transfer.@Nullable ResourceHandler<net.neoforged.neoforge.transfer.item.ItemResource> portItems(Slot sl) {
        WeaveBuiltIn b = sl.node == null ? null : nodeOf(sl.node);
        return b == null ? null : b.weaveItems(sl.port);
    }

    /** #669: the redstone Out ports that are on. */
    private List<Slot> portOuts() {
        List<Slot> l = new ArrayList<>();
        for (BuiltInLink b : builtIns)
            for (Slot sl : b.ports) if (sl.out() && !sl.moves()) l.add(sl);
        return l;
    }

    /** #669: each built-in block's redstone Out ports get their power (0 when off or the block can't take it), changes only. */
    private void givePorts() {
        for (BuiltInLink b : builtIns) {
            WeaveBuiltIn node = nodeOf(b);
            for (Slot sl : b.ports) {
                if (sl.moves() || sl.dir != WeaveSides.OUT) continue;
                int v = node != null && sl.out() ? sl.st.output : 0;
                sl.broken = sl.on && level.isLoaded(b.at) && node == null;
                if (node == null) {
                    // #682: the block is there and still lists this Relay, but the switch is off: give it 0 once
                    WeaveBuiltIn off = switchedOff(b);
                    if (off != null && b.given[sl.port] != 0) {
                        b.given[sl.port] = 0;
                        off.weavePower(sl.port, 0);
                    } else if (off == null) b.given[sl.port] = -1; // given again once it works
                    continue;
                }
                if (b.given[sl.port] == v) continue;
                b.given[sl.port] = v;
                node.weavePower(sl.port, v);
            }
        }
    }

    /** #682: the block of {@code link} when it is loaded, of the same kind and lists this Relay, but the switch is off; else null. */
    private @Nullable WeaveBuiltIn switchedOff(BuiltInLink link) {
        if (WeaveBuiltIns.enabled() || level == null || !level.isLoaded(link.at)) return null;
        WeaveBuiltIn b = WeaveBuiltIns.at(level, link.at);
        return b != null && b.weaveKind() == link.kind && worldPosition.equals(b.weaveRelay()) ? b : null;
    }

    /** #682: the built-in block at {@code at} loaded again with no Weave power: what it was given is forgotten. */
    void forgetGiven(BlockPos at) {
        BuiltInLink b = builtInAt(at);
        if (b != null) Arrays.fill(b.given, -1);
    }

    /** #669: tells every loaded built-in block linked here that its Weave power is 0 (this Relay goes or unloads). */
    private void zeroPorts(boolean forget) {
        for (BuiltInLink b : builtIns) {
            WeaveBuiltIn node = level.isLoaded(b.at) ? WeaveBuiltIns.at(level, b.at) : null;
            if (node == null || !worldPosition.equals(node.weaveRelay())) continue;
            if (!forget && node.weaveKeepsPower()) continue; // #683: it keeps its power until this Relay says otherwise
            for (int k = 0; k < b.ports.length; k++)
                if (b.kind.port(k).type() == WeaveSides.REDSTONE && b.kind.port(k).dir() == WeaveSides.OUT) node.weavePower(k, 0);
            if (forget) node.setWeaveRelay(null);
            Arrays.fill(b.given, -1);
        }
    }

    /**
     * #669: the slow check (every second, and on each network pass): a built-in block that is loaded and no longer lists
     * this Relay (broken, or relinked while this Relay was not loaded) is dropped (#658's rule); a change of the switch
     * starts a new pass.
     */
    void checkBuiltIns() {
        if (builtIns.isEmpty() || !(level instanceof ServerLevel)) return;
        boolean drop = builtIns.removeIf(b -> {
            if (!level.isLoaded(b.at)) return false;
            WeaveBuiltIn n = WeaveBuiltIns.at(level, b.at);
            return n == null || n.weaveKind() != b.kind || !worldPosition.equals(n.weaveRelay());
        });
        boolean on = WeaveBuiltIns.enabled();
        if (on != builtInOn) {
            builtInOn = on;
            dirty = true;
        }
        if (drop) changed();
    }

    /** #669: unlinks a built-in block on both ends (the Binder, or Unlink in the screen); its Weave power goes to 0. */
    void cutBuiltIn(BuiltInLink b) {
        if (!builtIns.remove(b)) return;
        WeaveBuiltIn node = WeaveBuiltIns.at(level, b.at);
        if (node != null && worldPosition.equals(node.weaveRelay())) {
            for (int k = 0; k < b.ports.length; k++)
                if (b.kind.port(k).type() == WeaveSides.REDSTONE && b.kind.port(k).dir() == WeaveSides.OUT) node.weavePower(k, 0);
            node.setWeaveRelay(null);
        }
        changed();
    }

    /** #669: the built-in block at {@code at} was broken or unlinked: this Relay drops it. */
    void dropBuiltIn(BlockPos at) {
        if (builtIns.removeIf(b -> b.at.equals(at))) changed();
    }

    /** #669: the Binder clicked a built-in block with this Relay saved: link or unlink it ({@link WeaveBuiltIns#decide}). */
    void toggleBuiltIn(BlockPos at, WeaveBuiltIn node, ServerPlayer p) {
        if (!mayEdit(p) || !node.weaveMayEdit(p)) {
            TeamAccess.tellBlocked(p, mayEdit(p) ? node.weaveOwnerName() : ownerName);
            return;
        }
        BuiltInLink mine = builtInAt(at);
        boolean both = mine != null && worldPosition.equals(node.weaveRelay());
        BlockPos old = node.weaveRelay();
        boolean other = old != null && !old.equals(worldPosition) && level.isLoaded(old)
                && level.getBlockEntity(old) instanceof WeaveTile t && t.listsBuiltIn(at);
        if (!mayThread(p, at)) { // the Binder's protection rule (claims, spawn, foreign Ward Crystals)
            tell(p, "builtin.protected", Feedback.Kind.FAIL);
            return;
        }
        WeaveLogic.Tuning u = tuning();
        WeaveBuiltIns.Link r = WeaveBuiltIns.decide(WeaveBuiltIns.enabled(), !io, both, mine != null, other, linkCount(), linkMax(),
                WeaveBuiltIns.inRange(u, node.weaveTier(), tier, worldPosition.distSqr(at)));
        Component what = level.getBlockState(at).getBlock().getName();
        switch (r) {
            case OFF -> tell(p, "builtin.off", Feedback.Kind.FAIL);
            case OTHER -> tell(p, "builtin.other", Feedback.Kind.FAIL, what);
            case FULL -> tell(p, "links_full", Feedback.Kind.FAIL);
            case FAR -> tell(p, "too_far", Feedback.Kind.FAIL, Math.min(u.range()[WeaveLogic.tier(tier)], u.range()[WeaveLogic.tier(node.weaveTier())]));
            case UNLINK -> {
                cutBuiltIn(mine);
                tell(p, "builtin.unlinked", Feedback.Kind.DONE, what);
                sound(false);
            }
            case MAKE -> {
                if (mine == null || mine.kind != node.weaveKind()) {
                    if (mine != null) builtIns.remove(mine);
                    builtIns.add(new BuiltInLink(at, node.weaveKind()));
                }
                node.setWeaveRelay(worldPosition.immutable());
                changed();
                tell(p, "builtin.linked", Feedback.Kind.DONE, what);
                sound(true);
            }
            case THREAD -> {}
        }
    }

    /** #661: does a thread here read redstone from the block at {@code target}? */
    boolean readsRedstoneAt(BlockPos target) {
        for (WeaveThread th : threads)
            if (th.parts[WeaveSides.REDSTONE][WeaveSides.IN].on && th.at.equals(target)) return true;
        return false;
    }

    /** #658: adds a link unless it is listed already (a link is never listed twice). */
    void addLink(BlockPos p) {
        if (!links.contains(p)) links.add(p.immutable());
    }

    /**
     * #658: drops links whose far end is loaded and is not a Weave crystal that lists this one back (it was broken or
     * unlinked while this end was not loaded). Called by {@link WeaveNet#collect}; links to unloaded ends stay.
     */
    void dropOneWay(List<BlockPos> stale) {
        if (stale.isEmpty()) return;
        if (links.removeAll(stale)) changed();
    }

    /**
     * The Weave chime (#140, {@link UiSounds#weave}): a link or card goes in ({@code made}), or a link comes out. A held
     * right-click repeats the binder click every few ticks, so this crystal plays it at most once per
     * {@link UiSounds#WEAVE_GAP_TICKS}.
     */
    void sound(boolean made) {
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

    /** A thread may be new (or loaded without its time): give it the time now on the next tick. */
    private boolean stampThreads = true;

    void changed() {
        dirty = true;
        stampThreads = true;
        setChanged();
        updateBlock();
    }

    // ------------------------------------------------------------------ threads (#189; the Binder's work on them: WeaveThreadOps)

    /** The thread on face {@code face} of {@code at}, or null. */
    @Nullable WeaveThread threadOn(BlockPos at, int face) {
        for (WeaveThread th : threads) if (th.at.equals(at) && th.face == face) return th;
        return null;
    }

    /** A colour as the player named it on this network ("Raw ore"), else its colour name. */
    Component colourLabel(int dye) {
        String n = chanNames[dye];
        return n.isEmpty() ? WeaveCard.colourName(dye) : Component.literal(n);
    }

    void setSlot(Slot sl, WeaveCard.Settings s) {
        setSlot(sl, s, false);
    }

    /** New settings for a redstone slot; {@code reset}: its output rules changed in another way (on / off, power level). */
    void setSlot(Slot sl, WeaveCard.Settings s, boolean reset) {
        boolean modeChange = reset || s.out() != sl.s.out() || !s.outSettings().equals(sl.s.outSettings());
        sl.s = s;
        if (modeChange || !sl.on) {
            int out = sl.st.output;
            sl.st.target = -1; // re-read from the channel with the new rules
            sl.st.pendingAt = sl.st.pulseEnd = -1;
            sl.st.output = sl.out() ? out : 0;
        }
        changed();
    }

    // ------------------------------------------------------------------ designs (#81: WeaveDesigns) and the Binder's protection rule

    /** #81: may {@code p} make a thread to {@code at} (the Binder's rules: build rights, spawn and claim protection, Ward Crystals)? */
    boolean mayThread(ServerPlayer p, BlockPos at) {
        return p.mayBuild() && level.mayInteract(p, at) && !(level instanceof ServerLevel sl
                && (dev.restjack.draconicascension.pedestal.PedestalTravel.blocked(sl, at, p.getUUID(), true, false) || WeaveThreadOps.foreignWard(sl, at, p)));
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
        if (held.getItem() instanceof WeaveLogicCardItem) { // #670: into a logic slot
            if (!io) return InteractionResult.PASS;
            if (player instanceof ServerPlayer sp) logic.insert(held, sp);
            return InteractionResult.SUCCESS;
        }
        if (held.getItem() instanceof WeaveCard) {
            if (!io) return InteractionResult.PASS;
            if (player instanceof ServerPlayer sp) threadOps.insert(held, sp);
            return InteractionResult.SUCCESS;
        }
        if (level.isClientSide()) Gadgets.openScreen.accept(worldPosition);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) for (WeaveThread th : threads) WeaveNet.watch(level, th.at, worldPosition);
        dirty = true;
        guessAll = true;
    }

    /** Chunk unload: off the watch list; the linked crystals still loaded recompute without this one (it reads 0). */
    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (!(level instanceof ServerLevel)) return;
        for (WeaveThread th : threads) WeaveNet.unwatch(level, th.at, worldPosition);
        WeaveStrands.forget(level, worldPosition); // #188
        for (BlockPos p : links)
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof WeaveTile t) t.markDirty();
        zeroPorts(false); // #669: an unloaded Relay gives its built-in blocks 0 (#683: not those that keep it)
    }

    /** Broken: links on the other ends go, the threads with it; old card items not yet dropped drop. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel) {
            for (WeaveThread th : threads) WeaveNet.unwatch(level, th.at, worldPosition);
            WeaveStrands.forget(level, worldPosition); // #188
            for (BlockPos p : links)
                if (level.isLoaded(p) && level.getBlockEntity(p) instanceof WeaveTile t) t.unlink(worldPosition);
            zeroPorts(true); // #669: the built-in blocks forget this Relay (an unloaded one does when it next looks)
            builtIns.clear();
            for (ItemStack it : loose) Block.popResource(level, worldPosition, it);
            logic.dropAll(); // #670: the logic cards drop with their settings
            threads.clear();
            loose.clear();
        }
        super.preRemoveSideEffects(pos, state);
    }

    // ------------------------------------------------------------------ Weave Upgrade Kit (#320)

    /**
     * #320: this crystal's whole saved state, for the next tier's block entity at the same spot. Its threads leave the
     * watch list here ({@link #upgradedFrom} puts them back). The links stay: the other ends list this position.
     */
    CompoundTag takeForKit() {
        CompoundTag tag = new CompoundTag();
        writeExtraNBT(tag);
        if (level instanceof ServerLevel) for (WeaveThread th : threads) WeaveNet.unwatch(level, th.at, worldPosition);
        return tag;
    }

    /**
     * #320: the old tier's state goes into this new block entity. Its threads go back on the watch list, its neighbours
     * read its outputs again, and the whole network recomputes now, so every crystal on it sees the new tier and none
     * keeps the old block entity.
     */
    void upgradedFrom(CompoundTag tag) {
        readExtraNBT(tag);
        if (!(level instanceof ServerLevel)) return;
        for (WeaveThread th : threads) WeaveNet.watch(level, th.at, worldPosition);
        Block block = getBlockState().getBlock();
        level.updateNeighborsAt(worldPosition, block);
        for (Direction d : Direction.values()) level.updateNeighborsAt(worldPosition.relative(d), block);
        level.updateNeighbourForOutputSignal(worldPosition, block);
        WeaveNet.recompute(this);
        changed();
    }

    // ------------------------------------------------------------------ screen

    /** What the screen shows ({@link WeaveScreenState}). */
    @Override
    public JsonObject screenState(ServerPlayer viewer) {
        return screen.screenState(viewer);
    }

    /** A click from the screen ({@link WeaveActions}). */
    @Override
    public void action(ServerPlayer player, JsonObject msg) {
        actions.action(player, msg);
    }

    @Override
    public boolean knows(String a) {
        return WeaveActions.knows(a); // lock and designs check their own rights, so no screen-wide edit check
    }

    /** The description id of the block a side touches or a card reads ("" when it is air or not loaded). */
    String targetBlock(Slot sl) {
        return targetBlock(sl.at != null ? sl.at : worldPosition.relative(Direction.values()[sl.s.target()]));
    }

    String targetBlock(BlockPos p) {
        if (!level.isLoaded(p)) return "";
        BlockState st = level.getBlockState(p);
        return st.isAir() ? "" : st.getBlock().getDescriptionId();
    }

    /** #187: the first colour of this tier that nothing on the network uses yet (a direction turned on gets it), else the first colour. */
    int freeColour() {
        int used = 0;
        for (WeaveTile t : level instanceof ServerLevel ? WeaveNet.collect(this) : List.of(this)) used |= t.cardMask() | t.portMask();
        int n = tuning().colours()[tier];
        for (int k = 0; k < n; k++) if ((used >> WeaveLogic.ORDER[k] & 1) == 0) return WeaveLogic.ORDER[k];
        return WeaveLogic.ORDER[0];
    }

    // ------------------------------------------------------------------ save and sync (WeaveSave)

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        save.write(tag);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        save.read(tag);
    }

    // ------------------------------------------------------------------ for GameTests, Jade and computers

    /** Row i's settings (0..5 a side's redstone: its In direction when on, else its Out one; then each thread's first end that is on, #189). */
    public WeaveCard.Settings card(int i) {
        return slot(i).s;
    }

    private Slot slot(int i) {
        if (i < 6) return sidePart(i, WeaveSides.REDSTONE);
        WeaveThread th = threads.get(i - 6);
        for (Slot[] type : th.parts) for (Slot sl : type) if (sl.on) return sl;
        return th.parts[WeaveSides.REDSTONE][WeaveSides.IN];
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

    /** The status line, as the screen shows it (#138: Jade's first line); {@link WeaveLogic#status}. */
    public dev.restjack.draconicascension.ui.StatusLine statusLine() {
        int used = 0, broken = 0, guarded = 0, held = 0, lone = 0;
        for (Slot sl : everything()) {
            if (!sl.on) continue;
            used++;
            if (sl.broken) broken++;
            if (sl.broken && sl.guarded()) guarded++;
            if (sl.st.held) held++;
            if (lone(sl) || vaultRefuses(sl)) lone++; // nothing can move through it either way
        }
        // #487: stopped by the Control first, in the Control panel's words
        if (!running()) return dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.stopLine(redstone);
        // #187: an I/O counts the colours it uses (redstone, items and fluids), a Relay the colours that are on
        return WeaveLogic.status(io, linkCount() == 0 && selfPair() ? 1 : linkCount(), used, broken, guarded, held, lone,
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

    /**
     * #188: every end here that is on (side and thread directions), as type, colour and In or Out, for the Binder
     * strands. An item or fluid end that takes is In; one that gives or stocks is Out. A redstone end is In when it reads.
     */
    List<WeaveLinkChannels.End> channelEnds() {
        List<WeaveLinkChannels.End> l = new ArrayList<>();
        if (!io) return l;
        for (Slot sl : onParts()) {
            int type = sl.type();
            boolean in = sl.moves() ? sl.flow.mode() == WeaveLogic.IN : !sl.s.out();
            l.add(new WeaveLinkChannels.End(type, sl.s.colour(), in));
        }
        logic.ends(l); // #670
        return l;
    }

    /**
     * #189: each thread for the Binder lines: {x, y, z, face, broken (1, or 2 protected, #192), then type, colour, flags per channel}. Flags as a
     * link's strands with this crystal first: 1 Out (from the crystal to the block), 2 In, 3 both.
     */
    List<int[]> threadRows() {
        List<int[]> l = new ArrayList<>();
        for (WeaveThread th : threads) {
            List<Integer> r = new ArrayList<>(List.of(th.at.getX(), th.at.getY(), th.at.getZ(), th.face, 0));
            boolean bad = false;
            for (int type : new int[]{WeaveSides.ITEMS, WeaveSides.FLUIDS, WeaveSides.ENERGY, WeaveSides.REDSTONE}) {
                Slot in = th.parts[type][WeaveSides.IN], out = th.parts[type][WeaveSides.OUT];
                bad |= in.on && in.broken || out.on && out.broken;
                if (in.on && out.on && in.s.colour() == out.s.colour()) r.addAll(List.of(type, in.s.colour(), 3));
                else {
                    if (in.on) r.addAll(List.of(type, in.s.colour(), 2));
                    if (out.on) r.addAll(List.of(type, out.s.colour(), 1));
                }
            }
            if (bad) r.set(4, th.guarded ? 2 : 1); // #192: 2 protected
            l.add(r.stream().mapToInt(Integer::intValue).toArray());
        }
        return l;
    }

    /** Jade on a machine (#189): each thread end onto {@code pos} that is on: {from a Tap, type, dir, colour, face, broken (2 protected, #192)}. */
    public static List<int[]> threadsOnto(net.minecraft.world.level.Level level, BlockPos pos) {
        List<int[]> l = new ArrayList<>();
        for (BlockPos io : WeaveNet.watchers(level, pos)) {
            if (!level.isLoaded(io) || !(level.getBlockEntity(io) instanceof WeaveTile t)) continue;
            for (WeaveThread th : t.threads) {
                if (!th.at.equals(pos)) continue;
                for (int type : new int[]{WeaveSides.ITEMS, WeaveSides.FLUIDS, WeaveSides.ENERGY, WeaveSides.REDSTONE})
                    for (Slot sl : th.parts[type])
                        if (sl.on) l.add(new int[]{t.tap ? 1 : 0, type, sl.dir, sl.s.colour(), th.face, sl.badCode()});
            }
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

    /**
     * Jade (#189): each thread end that is on: {type, thread, dir, colour, value, broken (2 protected, #192), speed, face, dx, dy, dz}
     * (the target from this crystal).
     */
    public List<int[]> threadParts() {
        List<int[]> l = new ArrayList<>();
        for (int k = 0; k < threads.size(); k++) {
            WeaveThread th = threads.get(k);
            for (int type = 0; type < WeaveSides.TYPES; type++)
                for (Slot sl : th.parts[type])
                    if (sl.on) l.add(new int[]{type, k, sl.dir, sl.s.colour(), cardValueOf(sl), sl.badCode(), sl.pace(), th.face,
                            th.at.getX() - worldPosition.getX(), th.at.getY() - worldPosition.getY(), th.at.getZ() - worldPosition.getZ()});
        }
        return l;
    }
}
