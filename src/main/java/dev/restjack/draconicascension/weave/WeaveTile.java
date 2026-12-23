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
 * side's redstone is guessed from the touching block until the player sets it (a lever is In, a lamp is Out). Threads
 * (#189, made with the Crystal Binder) work like more sides on one face of a block further away; they replaced the
 * wireless cards. Redstone: In sides and threads put their power on a colour, {@link WeaveNet#recompute} takes the
 * strongest per colour across the network, Out sides give it out. Items and fluids: {@link WeaveMover}.
 */
public class WeaveTile extends TileBCore implements IInteractTile, ITilePlaceListener, IRedstoneEmitter, IChangeListener,
        GadgetNet.Screen, dev.restjack.draconicascension.team.Owned {
    private static final int NAME_MAX = 32;
    private final int tier;
    private final boolean io;
    /** #181: a Creative Weave Relay / I/O reads the Creative numbers ({@link WeaveLogic#creative}). */
    private final boolean creative;
    /** #185: a Weave Tap, the one-sided I/O on a block's face (its one side faces that block). */
    private final boolean tap;

    // saved
    private final List<BlockPos> links = new ArrayList<>();
    /**
     * #187: each side's redstone, items and fluids ({@link WeaveSides#TYPES}), In and Out apart:
     * {@code parts[type][side][dir]}. A direction that is on is a working end; the side's mode is which are on.
     */
    private final Slot[][][] parts = new Slot[WeaveSides.TYPES][6][2];
    /** #189: the threads, rows 6 and up in the screen. */
    private final List<WeaveThread> threads = new ArrayList<>();
    private final List<ItemStack> loose = new ArrayList<>(); // old cards (#189: they became threads), dropped on the first tick
    private String name = "";
    private final String[] chanNames = new String[WeaveLogic.COLOURS];
    private UUID owner;
    private String ownerName = "";
    private boolean locked;
    private int cmpColour = DyeColor.RED.getId();
    /**
     * #487: the shared Control on an I/O ({@link dev.restjack.draconicascension.ui.RedstoneControl#STANDARD}). While it
     * stops the I/O, no item, fluid or energy goes in or out at its sides and threads; its redstone colours keep working
     * (the Weave carries redstone, so a stop there would cut signals other blocks rely on). Saved as "red"; an I/O saved
     * before has none: Always on (0). Copied with the design (Crystal Binder).
     */
    private int redstone;
    /** #487: a redstone signal reaches the block (read on each move tick; not saved). */
    private boolean signal;

    // runtime (channels and lit also go to the client for the renderer)
    private int[] channels = new int[WeaveLogic.COLOURS];
    /**
     * #462: the colours that are on ({@link #litMask}) for the client's jewels and gem. On a redstone clock they change
     * with every pulse; this one value goes instead of the whole block entity. Not saved.
     */
    private final com.brandon3055.brandonscore.lib.datamanager.ManagedInt litSync = register(new com.brandon3055.brandonscore.lib.datamanager.ManagedInt(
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
    private final int[] sideOut = new int[6];
    private boolean dirty = true;
    private long nextWake = -1;
    private int lastCmp = -1, netSize = 1;
    private long lastSound = -1;
    /** The Weave this crystal was last worked out with ({@link WeaveNet#recompute}); item and fluid cards move over it. */
    private List<WeaveTile> weave = List.of();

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

    /** #189: row {@code row}'s two directions of {@code type}: a side (0..5) or a thread (6 and up). */
    private Slot[] dirs(int row, int type) {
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

    /** Every side direction that is on, redstone first, In before Out; then each thread's (#189). */
    private List<Slot> onParts() {
        List<Slot> l = new ArrayList<>();
        if (!io) return l;
        for (Slot[][] type : parts)
            for (Slot[] side : type)
                for (Slot sl : side) if (sl.on) l.add(sl);
        for (WeaveThread th : threads)
            for (Slot[] type : th.parts)
                for (Slot sl : type) if (sl.on) l.add(sl);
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
        if (!io) return l;
        for (Slot sl : onParts()) if (sl.moves()) l.add(sl);
        return l;
    }

    /**
     * #189: a thread end can't work: its block is loaded and gone, or another block took its place (nothing goes into a
     * different block), or (#192) its block is protected now. A side end: its block is air (as before).
     */
    boolean gone(Slot sl) {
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
    private void resetParts() {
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

    /** #487 GameTests: set the Control as the screen does, and read the signal now. */
    public void redstoneForTest(int code) {
        redstone = dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.load(code);
        if (level != null) signal = level.hasNeighborSignal(worldPosition);
    }
    public List<BlockPos> links() { return links; }
    public int threadCount() { return threads.size(); }
    public int[] channels() { return channels; }
    public String networkName() { return name; }
    public String channelName(int dye) { return chanNames[dye]; }
    /** Rows: the six sides, then the threads (#189). */
    public int rowCount() { return 6 + threads.size(); }
    public int netSize() { return netSize; }

    private WeaveLogic.Tuning tuning() {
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

    /** #223 tests: waiting to recompute its network. */
    public boolean dirtyForTest() {
        return dirty;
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
        if (dirty) {
            dirty = false;
            WeaveNet.recompute(this);
        } else if (nextWake >= 0 && level.getGameTime() >= nextWake) {
            runTimers(level.getGameTime());
        }
        if (!threads.isEmpty()) checkThreads(); // #192: nothing to do without threads
        // #69: item and fluid In cards, spread over the ticks by position
        if (io && (level.getGameTime() + worldPosition.asLong()) % WeaveLogic.MOVE_TICKS == 0) {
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

    private void moveAll() {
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
            boolean g = guardedAt(th.at);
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
     * checks it). A crystal with no owner counts as a stranger to every ward.
     */
    boolean guardedAt(BlockPos at) {
        if (!(level instanceof ServerLevel sl)) return false;
        if (owner != null && dev.restjack.draconicascension.pedestal.PedestalTravel.blocked(sl, at, owner, true, false)) return true;
        for (dev.restjack.draconicascension.ward.WardCrystalTile w : dev.restjack.draconicascension.ward.WardIndex.at(sl, at.getX() >> 4, at.getZ() >> 4))
            if (w.active() && !TeamAccess.who(sl.getServer(), w.owner(), owner).friend()) return true;
        return false;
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

    /** Every working end: the side and thread directions that are on (#187, #189). */
    private List<Slot> everything() {
        return onParts();
    }

    /** Puts this I/O's redstone In sides and threads on their colours (strongest wins). */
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
        return level != null && level.isClientSide() ? litSync.get() : lit(channels);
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
        if (!mine && links.size() >= linkMax() || !theirs && other.links.size() >= other.linkMax()) {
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

    private void unlink(BlockPos p) {
        if (links.removeIf(p::equals)) changed();
    }

    /** #661: does a thread here read redstone from the block at {@code target}? */
    boolean readsRedstoneAt(BlockPos target) {
        for (WeaveThread th : threads)
            if (th.parts[WeaveSides.REDSTONE][WeaveSides.IN].on && th.at.equals(target)) return true;
        return false;
    }

    /** #658: adds a link unless it is listed already (a link is never listed twice). */
    private void addLink(BlockPos p) {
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

    // ------------------------------------------------------------------ threads (#189)

    /** The thread on face {@code face} of {@code at}, or null. */
    @Nullable WeaveThread threadOn(BlockPos at, int face) {
        for (WeaveThread th : threads) if (th.at.equals(at) && th.face == face) return th;
        return null;
    }

    /** "Furnace (top)", "Chest (north side)". */
    private Component faceLabel(BlockPos at, int face) {
        return Component.translatable("msg.draconicascension.weave.thread.where", level.getBlockState(at).getBlock().getName(),
                Component.translatable("weave.draconicascension.face." + face));
    }

    /** A colour as the player named it on this network ("Raw ore"), else its colour name. */
    Component colourLabel(int dye) {
        String n = chanNames[dye];
        return n.isEmpty() ? WeaveCard.colourName(dye) : Component.literal(n);
    }

    /** What the block at {@code at} offers on {@code face}, for the smart default. */
    private WeaveThreads.Block offers(BlockPos at, Direction face) {
        BlockState st = level.getBlockState(at);
        boolean furnace = level.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
        boolean items = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, at, face) != null;
        boolean fluids = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK, at, face) != null;
        return new WeaveThreads.Block(furnace, items, fluids, guessMode(st, face.getOpposite()));
    }

    /** Every end on the network that is on, for the smart colour ({@link WeaveThreads#colour}). */
    private List<WeaveThreads.Used> usedEnds() {
        List<WeaveThreads.Used> l = new ArrayList<>();
        for (WeaveTile t : WeaveNet.collect(this)) {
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
        if (!io) {
            tell(p, "thread.relay", Feedback.Kind.NOTICE);
            return;
        }
        if (!mayEdit(p)) {
            TeamAccess.tellBlocked(p, ownerName);
            return;
        }
        if (!p.mayBuild() || !level.mayInteract(p, at) || level instanceof ServerLevel sl
                && (dev.restjack.draconicascension.pedestal.PedestalTravel.blocked(sl, at, p.getUUID(), true, false) || foreignWard(sl, at, p))) {
            tell(p, "thread.protected", Feedback.Kind.FAIL, faceLabel(at, face.ordinal()));
            return;
        }
        Component where = faceLabel(at, face.ordinal());
        int dist = (int) Math.round(Math.sqrt(worldPosition.distSqr(at)));
        WeaveThread old = threadOn(at, face.ordinal());
        if (old != null) {
            if (clip != null) {
                pasteThread(old, clip);
                tell(p, "thread.pasted", Feedback.Kind.DONE, where);
                sound(true);
            } else if (old.guarded || level.isLoaded(at) && !level.getBlockState(at).isAir() && !level.getBlockState(at).getBlock().getDescriptionId().equals(old.block)) {
                if (level.isLoaded(at) && !level.getBlockState(at).isAir()) old.block = level.getBlockState(at).getBlock().getDescriptionId();
                old.guarded = false; // #192: the player may use it now; the next timed check looks again for the owner
                changed();
                tell(p, "thread.fixed", Feedback.Kind.DONE, where);
                sound(true);
            } else tell(p, "thread.exists", Feedback.Kind.NOTICE, where);
            return;
        }
        WeaveLogic.Tuning u = tuning();
        if (threads.size() >= u.remotes()[tier]) {
            tell(p, "thread.full", Feedback.Kind.FAIL, u.remotes()[tier], Component.translatable("screen.draconicascension.weave.tier." + tier));
            return;
        }
        if (!WeaveLogic.remoteInRange(u, tier, worldPosition.distSqr(at))) {
            tell(p, "thread.far", Feedback.Kind.FAIL, dist, u.remoteRange()[tier]);
            return;
        }
        String block = level.getBlockState(at).getBlock().getDescriptionId();
        WeaveThread th = new WeaveThread(at, face.ordinal(), block);
        Component what;
        if (clip != null) {
            pasteThread(th, clip);
            what = Component.translatable("msg.draconicascension.weave.thread.copy");
        } else {
            WeaveThreads.End e = WeaveThreads.smart(offers(at, face), face.ordinal());
            if (e == WeaveThreads.NOTHING || e.type() < 0) {
                tell(p, "thread.nothing", Feedback.Kind.NOTICE, where);
                return;
            }
            if (e.equals(WeaveThreads.NEEDS_POWER)) {
                tell(p, "thread.power", Feedback.Kind.NOTICE, where);
                return;
            }
            int c = WeaveThreads.colour(block, face.ordinal(), e, usedEnds(), dye -> WeaveLogic.colourAllowed(u, tier, dye), freeColour());
            Slot sl = th.parts[e.type()][e.dir()];
            sl.on = sl.cset = true;
            sl.s = sl.s.with(WeaveCard.Settings.WIRELESS, e.dir() == WeaveSides.OUT, c);
            if (e.fuel()) sl.flow = sl.flow.withFilterMode(1).withFilter(List.of(WeaveThreads.FUEL_TAG));
            what = Component.translatable("msg.draconicascension.weave.thread.end", WeaveCard.typeName(e.type()),
                    Component.translatable("screen.draconicascension.weave." + (e.dir() == WeaveSides.OUT ? "out" : "in")), colourLabel(c),
                    e.fuel() ? Component.translatable("msg.draconicascension.weave.thread.fuel") : Component.empty());
        }
        threads.add(th);
        WeaveNet.watch(level, th.at, worldPosition);
        changed();
        tell(p, "thread.made", Feedback.Kind.DONE, where, what, dist);
        sound(true);
    }

    /**
     * #189: the block sits in a chunk an active Ward Crystal guards for someone who is not the player, their team or an
     * FTB ally (the Rift Magnet's rule, #14 / #135): no thread reaches into it.
     */
    static boolean foreignWard(ServerLevel level, BlockPos at, ServerPlayer p) {
        for (dev.restjack.draconicascension.ward.WardCrystalTile w : dev.restjack.draconicascension.ward.WardIndex.at(level, at.getX() >> 4, at.getZ() >> 4))
            if (w.active() && !TeamAccess.who(w.owner(), p).friend()) return true;
        return false;
    }

    /** #189: a thread's settings, for the Binder's copy: each type's two directions, as a side saves them. */
    @Nullable CompoundTag copyThread(BlockPos at, int face) {
        WeaveThread th = threadOn(at, face);
        if (th == null) return null;
        CompoundTag t = new CompoundTag();
        for (int type = 0; type < WeaveSides.TYPES; type++) {
            CompoundTag ty = new CompoundTag();
            ty.put("in", saveDir(th.parts[type][WeaveSides.IN]));
            ty.put("out", saveDir(th.parts[type][WeaveSides.OUT]));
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
                loadDir(sl, ty.getCompoundOrEmpty(dir == WeaveSides.IN ? "in" : "out"), WeaveCard.Settings.WIRELESS);
                sl.face = th.face;
                sl.set = true;
                if (type == WeaveSides.REDSTONE && dir == WeaveSides.OUT) sl.on = false; // a thread can't power a block
                if (!WeaveLogic.colourAllowed(tuning(), tier, sl.s.colour())) sl.s = sl.s.with(sl.s.target(), sl.s.out(), freeColour());
                sl.st.target = -1;
                sl.st.output = 0;
            }
        }
        changed();
    }

    /** Cuts thread {@code k}. */
    private void cut(int k) {
        WeaveThread th = threads.remove(k);
        if (threadOn(th.at, th.face) == null && threads.stream().noneMatch(o -> o.at.equals(th.at))) WeaveNet.unwatch(level, th.at, worldPosition);
        changed();
    }

    /**
     * #189: in-world quick change while holding the Binder on a threaded face: scroll steps the thread's type that is
     * on (else the one its block offers) through Off, In and Out; sneak-scroll steps its colour. Returns the new state
     * for the action bar, or null when nothing changed.
     */
    @Nullable Component scrollThread(ServerPlayer p, BlockPos at, int face, int d, boolean colour) {
        WeaveThread th = threadOn(at, face);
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
        if (!io || k < 0 || k >= threads.size()) return null;
        WeaveThread th = threads.get(k);
        int type = d == 0 ? scrollType(th) : stepThread(p, th, d, false);
        return type < 0 ? null : pickLine(k, th, type);
    }

    /** The type scroll changes on a thread: the first that is on (items, fluids, redstone), else the one its block offers. */
    private int scrollType(WeaveThread th) {
        for (int t : new int[]{WeaveSides.ITEMS, WeaveSides.FLUIDS, WeaveSides.ENERGY, WeaveSides.REDSTONE}) if (th.mode(t) != WeaveSides.OFF) return t;
        WeaveThreads.End e = level.isLoaded(th.at) ? WeaveThreads.smart(offers(th.at, Direction.values()[th.face]), th.face) : WeaveThreads.NOTHING;
        return e.type() < 0 ? WeaveSides.ITEMS : e.type();
    }

    /** One scroll step on thread {@code th}: its mode, or (sneak on its face) its colour. Returns the type changed, or -1 when nothing changed. */
    private int stepThread(ServerPlayer p, WeaveThread th, int d, boolean colour) {
        if (!mayEdit(p)) {
            TeamAccess.tellBlocked(p, ownerName);
            return -1;
        }
        int type = scrollType(th);
        int row = 6 + threads.indexOf(th);
        if (colour) {
            int m = th.mode(type);
            if (m == WeaveSides.OFF) return -1;
            Slot sl = th.parts[type][WeaveSides.hasIn(m) ? WeaveSides.IN : WeaveSides.OUT];
            int c = WeaveLogic.nextColour(tuning(), tier, sl.s.colour(), d);
            sl.cset = true;
            if (sl.moves()) {
                sl.s = sl.s.with(sl.s.target(), sl.s.out(), c);
                changed();
            } else setSlot(sl, sl.s.with(sl.s.target(), sl.s.out(), c));
        } else setMode(type, row, WeaveThreads.scrollMode(type, th.mode(type), d));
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
                    Component.translatable("screen.draconicascension.weave." + (sl.dir == WeaveSides.OUT ? "out" : "in")), colourLabel(sl.s.colour()));
        }
        return Component.translatable("msg.draconicascension.weave.thread.pick", k + 1, threads.size(), faceLabel(th.at, th.face), state);
    }

    /** "Furnace (top): Items Out on Raw ore", or "...: Items Off". */
    private Component threadLine(WeaveThread th, int type) {
        int m = th.mode(type);
        Component state;
        if (m == WeaveSides.OFF) state = Component.translatable("msg.draconicascension.weave.thread.off", WeaveCard.typeName(type));
        else {
            Slot sl = th.parts[type][WeaveSides.hasIn(m) ? WeaveSides.IN : WeaveSides.OUT];
            state = Component.translatable("msg.draconicascension.weave.thread.end", WeaveCard.typeName(type),
                    Component.translatable("screen.draconicascension.weave." + (sl.dir == WeaveSides.OUT ? "out" : "in")), colourLabel(sl.s.colour()), Component.empty());
        }
        return Component.translatable("msg.draconicascension.weave.thread.state", faceLabel(th.at, th.face), state);
    }

    /**
     * An old card item clicked on an I/O (#189): it makes a thread with the card's settings (the card is kept; threads
     * are made with the Crystal Binder now, and the card has no recipe).
     */
    boolean insert(ItemStack held, ServerPlayer p) {
        if (!io || !(held.getItem() instanceof WeaveCard card)) return false;
        if (!mayEdit(p)) {
            TeamAccess.tellBlocked(p, ownerName);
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
            tell(p, "thread.far", Feedback.Kind.FAIL, (int) Math.round(Math.sqrt(worldPosition.distSqr(r.at().pos()))), u.remoteRange()[tier]);
            return true;
        }
        if (!mayThread(p, r.at().pos())) { // #664: the Binder's protection rules apply to old cards too
            tell(p, "thread.protected", Feedback.Kind.FAIL, faceLabel(r.at().pos(), r.face()));
            return true;
        }
        if (threads.size() >= u.remotes()[tier] && threadOn(r.at().pos(), r.face()) == null) {
            tell(p, "thread.full", Feedback.Kind.FAIL, u.remotes()[tier], Component.translatable("screen.draconicascension.weave.tier." + tier));
            return true;
        }
        int c = WeaveLogic.colourAllowed(u, tier, r.colour()) ? r.colour() : WeaveLogic.ORDER[0];
        WeaveThread th = cardThread(r.at().pos(), card.type, r.face(), c, r.invert(), r.flow());
        if (level.isLoaded(th.at) && th.block.isEmpty()) th.block = targetBlock(th.at);
        WeaveNet.watch(level, th.at, worldPosition);
        changed();
        tell(p, "card_thread", Feedback.Kind.DONE, faceLabel(th.at, th.face));
        sound(true);
        return true;
    }

    /**
     * #189: an old card's settings as a thread end ({@link WeaveThreads#cardEnd}): on the thread to the same face when
     * that end is free, else on a new thread (an old save may have more than the tier allows: nothing is lost).
     */
    private WeaveThread cardThread(BlockPos at, String kind, int face, int colour, boolean invert, WeaveCard.Flow flow) {
        int[] end = WeaveThreads.cardEnd(kind, flow.mode());
        int type = end[0], dir = end[1];
        WeaveThread th = null;
        for (WeaveThread o : threads) if (o.at.equals(at) && o.face == face && !o.parts[type][dir].on) th = o;
        if (th == null) {
            th = new WeaveThread(at, face, "");
            threads.add(th);
        }
        Slot sl = th.parts[type][dir];
        sl.on = sl.cset = sl.set = true;
        sl.s = new WeaveCard.Settings(WeaveCard.Settings.WIRELESS, dir == WeaveSides.OUT, colour, invert, 0, false, 0, 0);
        if (sl.moves()) sl.flow = dir == WeaveSides.IN ? flow.withMode(WeaveLogic.IN) : flow;
        return th;
    }

    private void setSlot(Slot sl, WeaveCard.Settings s) {
        setSlot(sl, s, false);
    }

    /** New settings for a redstone slot; {@code reset}: its output rules changed in another way (on / off, power level). */
    private void setSlot(Slot sl, WeaveCard.Settings s, boolean reset) {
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

    // ------------------------------------------------------------------ designs (#81)

    /** One row's types (side {@code i}): {@code [type][dir]}. */
    private Slot[][] sideTypes(int i) {
        Slot[][] l = new Slot[WeaveSides.TYPES][];
        for (int type = 0; type < WeaveSides.TYPES; type++) l[type] = parts[type][i];
        return l;
    }

    /** A row's types as the save writes them: each type's face, In and Out. */
    private static CompoundTag typesTag(Slot[][] byType) {
        CompoundTag c = new CompoundTag();
        for (int type = 0; type < byType.length; type++) {
            CompoundTag ty = new CompoundTag();
            ty.putInt("face", byType[type][WeaveSides.IN].face);
            ty.put("in", saveDir(byType[type][WeaveSides.IN]));
            ty.put("out", saveDir(byType[type][WeaveSides.OUT]));
            c.put(WeaveSides.TYPE_KEYS[type], ty);
        }
        return c;
    }

    /** Is anything on in a row's saved types? */
    private static boolean anyOn(CompoundTag row) {
        for (String k : WeaveSides.TYPE_KEYS) {
            CompoundTag ty = row.getCompoundOrEmpty(k);
            if (ty.getCompoundOrEmpty("in").getBooleanOr("on", false) || ty.getCompoundOrEmpty("out").getBooleanOr("on", false)) return true;
        }
        return false;
    }

    /**
     * #81: this crystal's design for the Crystal Binder: every side's types, the threads (as offsets from the crystal,
     * with their face and block), the colour names and the comparator colour, its name and counts. Null for a Relay, or
     * when {@code p} may not see this crystal's settings (another team's crystal).
     */
    @Nullable CompoundTag copyDesign(@Nullable ServerPlayer p) {
        if (!io || p != null && !TeamAccess.seesAll(owner, p)) return null;
        CompoundTag d = new CompoundTag();
        d.putInt("v", WeaveDesign.VERSION);
        d.putBoolean("tap", tap);
        d.putInt("fc", tap ? tapSide() : -1);
        d.putInt("pf", facingOf(p)); // #319: the way the player faces, so a paste can turn the design
        d.putString("n", name);
        d.putString("b", getBlockState().getBlock().getDescriptionId());
        ListTag sides = new ListTag();
        int ns = 0;
        for (int i = 0; i < 6; i++) {
            CompoundTag row = typesTag(sideTypes(i));
            sides.add(row);
            if (sideUsable(i) && anyOn(row)) ns++;
        }
        d.put("io", sides);
        ListTag thr = new ListTag();
        for (WeaveThread th : threads) {
            CompoundTag c = typesTag(th.parts);
            c.putIntArray("off", new int[]{th.at.getX() - worldPosition.getX(), th.at.getY() - worldPosition.getY(), th.at.getZ() - worldPosition.getZ()});
            c.putInt("face", th.face);
            c.putString("b", th.block);
            thr.add(c);
        }
        d.put("thr", thr);
        ListTag names = new ListTag();
        for (String n : chanNames) names.add(StringTag.valueOf(n));
        d.put("cn", names);
        d.putInt("cmp", cmpColour);
        d.putInt("red", redstone); // #487: the Control
        d.putInt("ns", ns);
        d.putInt("nt", threads.size());
        return d;
    }

    /** #319: the flat side {@code p} faces (north, south, west, east), or -1 without a player. */
    static int facingOf(@Nullable ServerPlayer p) {
        return p == null ? -1 : p.getDirection().get3DDataValue();
    }

    /** #81: what a paste did: sides with something on, threads pasted, threads left out. */
    public record Pasted(int sides, int threads, int leftOut) {}

    /** #81: Paste from the Binder (the screen's button): the owner and lock rules, then {@link #applyDesign}, and the action bar. */
    @Nullable Pasted pasteDesign(ServerPlayer p, CompoundTag design, boolean keep) {
        if (!io) {
            tell(p, "design.relay", Feedback.Kind.NOTICE);
            return null;
        }
        if (!mayEdit(p)) {
            TeamAccess.tellBlocked(p, ownerName);
            return null;
        }
        Pasted r = applyDesign(design, keep, p);
        if (r.leftOut() > 0) tell(p, "design.pasted.some", Feedback.Kind.DONE, r.sides(), r.threads(), r.leftOut());
        else tell(p, "design.pasted", Feedback.Kind.DONE, r.sides(), r.threads());
        sound(true);
        return r;
    }

    /**
     * #81: a design onto this I/O or Tap. Sides go where {@link WeaveDesign#sideMap} says; threads only where the same
     * block sits at the same offset (turned with a Tap), within reach, the thread count and (with a player) the Binder's
     * protection rules; the rest are left out. {@code keep}: "keep my colours". Colour names only fill unnamed colours.
     * #319: with an I/O on either end the design turns by the player's facing at copy and now.
     */
    Pasted applyDesign(CompoundTag d, boolean keep, @Nullable ServerPlayer p) {
        return applyDesign(d, keep, p, facingOf(p));
    }

    /** {@link #applyDesign(CompoundTag, boolean, ServerPlayer)} with the paste facing given (#319; -1: no turn). */
    Pasted applyDesign(CompoundTag d, boolean keep, @Nullable ServerPlayer p, int pasteFacing) {
        boolean fromTap = d.getBooleanOr("tap", false);
        int fromFc = Math.clamp(d.getIntOr("fc", 0), 0, 5), toFc = tap ? tapSide() : 0;
        ListTag sides = d.getList("io").orElse(new ListTag());
        int used = 0;
        for (int i = 0; i < Math.min(6, sides.size()); i++) if (anyOn(sides.getCompoundOrEmpty(i))) used |= 1 << i;
        int pTurns = WeaveDesign.playerTurns(d.getIntOr("pf", -1), pasteFacing); // a design from before #319 has no pf: 0
        int[] map = WeaveDesign.sideMap(fromTap, fromFc, tap, toFc, used, pTurns);
        int turns = WeaveDesign.threadTurns(fromTap, fromFc, tap, toFc, pTurns);
        int nSides = 0;
        for (int t = 0; t < 6; t++) {
            int s = map[t];
            if (s < 0 || s >= sides.size() || !sideUsable(t)) continue;
            CompoundTag row = sides.getCompoundOrEmpty(s);
            boolean any = false;
            for (int type = 0; type < WeaveSides.TYPES; type++) {
                CompoundTag ty = row.getCompoundOrEmpty(WeaveSides.TYPE_KEYS[type]);
                int face = WeaveDesign.face(Math.clamp(ty.getIntOr("face", WeaveDesign.opposite(s)), 0, 5), s, t, turns);
                for (int dir = 0; dir < 2; dir++) {
                    Slot sl = parts[type][t][dir];
                    any |= pasteDir(sl, ty.getCompoundOrEmpty(dir == WeaveSides.IN ? "in" : "out"), t, keep);
                    sl.face = face;
                }
            }
            if (any) nSides++;
        }
        guessAll = true; // a pasted redstone side the player never set follows its own block here
        WeaveLogic.Tuning u = tuning();
        int nThreads = 0, left = 0;
        ListTag thr = d.getList("thr").orElse(new ListTag());
        for (int k = 0; k < thr.size(); k++) {
            CompoundTag c = thr.getCompoundOrEmpty(k);
            int[] off = c.getIntArray("off").orElse(new int[0]);
            String b = c.getStringOr("b", "");
            if (off.length != 3 || b.isEmpty()) {
                left++;
                continue;
            }
            int[] o = WeaveDesign.turnOffset(off[0], off[1], off[2], turns);
            BlockPos at = worldPosition.offset(o[0], o[1], o[2]);
            int face = WeaveDesign.turnSide(Math.clamp(c.getIntOr("face", 1), 0, 5), turns);
            if (at.equals(worldPosition) || !level.isLoaded(at) || !b.equals(targetBlock(at)) || !WeaveLogic.remoteInRange(u, tier, worldPosition.distSqr(at))
                    || p != null && !mayThread(p, at)) {
                left++;
                continue;
            }
            WeaveThread th = threadOn(at, face);
            boolean made = th == null;
            if (made) {
                if (threads.size() >= u.remotes()[tier]) {
                    left++;
                    continue;
                }
                th = new WeaveThread(at, face, b);
            }
            for (int type = 0; type < WeaveSides.TYPES; type++) {
                CompoundTag ty = c.getCompoundOrEmpty(WeaveSides.TYPE_KEYS[type]);
                int tf = WeaveDesign.turnSide(Math.clamp(ty.getIntOr("face", face), 0, 5), turns);
                for (int dir = 0; dir < 2; dir++) {
                    Slot sl = th.parts[type][dir];
                    pasteDir(sl, ty.getCompoundOrEmpty(dir == WeaveSides.IN ? "in" : "out"), WeaveCard.Settings.WIRELESS, keep);
                    sl.face = tf;
                    sl.set = true;
                    if (type == WeaveSides.REDSTONE && dir == WeaveSides.OUT) sl.on = false; // a thread can't power a block
                }
            }
            if (made) {
                threads.add(th);
                WeaveNet.watch(level, th.at, worldPosition);
            }
            nThreads++;
        }
        if (!keep) {
            ListTag names = d.getList("cn").orElse(new ListTag());
            for (int i = 0; i < Math.min(names.size(), WeaveLogic.COLOURS); i++) {
                String n = names.getStringOr(i, "");
                if (!WeaveDesign.fillName(false, chanNames[i], n)) continue;
                for (WeaveTile t : level instanceof ServerLevel ? WeaveNet.collect(this) : List.of(this)) {
                    if (!t.chanNames[i].isEmpty()) continue;
                    t.chanNames[i] = n.length() > NAME_MAX ? n.substring(0, NAME_MAX) : n;
                    t.setChanged();
                }
            }
            // #487: the Control (a design from before has none: this I/O keeps its own)
            d.getInt("red").ifPresent(v -> redstone = dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.load(v));
            int cmp = d.getIntOr("cmp", cmpColour);
            if (cmp >= 0 && cmp < WeaveLogic.COLOURS && WeaveLogic.colourAllowed(u, tier, cmp)) {
                cmpColour = cmp;
                lastCmp = -1;
            }
        }
        changed();
        return new Pasted(nSides, nThreads, left);
    }

    /**
     * #81: one direction from a design: every setting as saved, the colour by "keep my colours" (a colour above this
     * tier becomes a free one), and the running state cleared (timers, toggles, readings). Returns whether it is on.
     */
    private boolean pasteDir(Slot sl, CompoundTag tag, int target, boolean keep) {
        int oldColour = sl.s.colour();
        boolean picked = sl.cset;
        loadDir(sl, tag, target);
        int c = WeaveDesign.colour(keep, picked, oldColour, sl.s.colour());
        if (!WeaveLogic.colourAllowed(tuning(), tier, c)) c = freeColour();
        sl.s = sl.s.with(sl.s.target(), sl.s.out(), c);
        if (keep && picked) sl.cset = true;
        if (sl.thread) sl.speed = WeaveThreads.speed(sl.speed, tuning().threadSpeed());
        RedstoneChannels.State st = sl.st;
        st.output = st.lastLevel = st.pendingValue = 0;
        st.target = -1;
        st.toggled = st.held = false;
        st.pendingAt = st.pulseEnd = -1;
        sl.reading = sl.turn = sl.got = 0;
        sl.gotWin = -1;
        sl.broken = false;
        return sl.on;
    }

    /** #81: may {@code p} make a thread to {@code at} (the Binder's rules: build rights, spawn and claim protection, Ward Crystals)? */
    private boolean mayThread(ServerPlayer p, BlockPos at) {
        return p.mayBuild() && level.mayInteract(p, at) && !(level instanceof ServerLevel sl
                && (dev.restjack.draconicascension.pedestal.PedestalTravel.blocked(sl, at, p.getUUID(), true, false) || foreignWard(sl, at, p)));
    }

    /**
     * #81: the screen's design buttons: Copy to Binder, Paste from Binder, and the Binder's "keep my colours" toggle.
     * #318: a design card in either hand comes first: Copy writes it, Paste and the toggle read it.
     */
    private void designAction(ServerPlayer p, String a) {
        ItemStack binder = a.equals("dcopy") ? Weave.copyTarget(p) : Weave.designSource(p);
        if (binder.isEmpty()) {
            tell(p, a.equals("dcopy") ? "design.no_binder" : "design.none", Feedback.Kind.FAIL);
            return;
        }
        boolean card = WeaveDesignCardItem.isCard(binder);
        switch (a) {
            case "dcopy" -> {
                CompoundTag d = copyDesign(p);
                if (d == null) {
                    tell(p, io ? "design.hidden" : "design.relay", Feedback.Kind.NOTICE);
                    return;
                }
                if (card) WeaveDesignCardItem.write(p, binder, d);
                else Weave.putDesign(binder, d);
                tell(p, card ? "design.copied.card" : "design.copied", Feedback.Kind.DONE, d.getIntOr("ns", 0), d.getIntOr("nt", 0));
            }
            case "dpaste" -> {
                CompoundTag d = Weave.design(binder);
                if (d != null && readable(p, d)) pasteDesign(p, d, Weave.keepColours(binder));
            }
            case "dkeep" -> {
                CompoundTag d = Weave.design(binder);
                if (d == null) return;
                d.putBoolean("keep", !d.getBooleanOr("keep", false));
                binder.set(Weave.DESIGN.get(), net.minecraft.world.item.component.CustomData.of(d));
            }
            default -> {}
        }
    }

    /** #318: may this version paste {@code d}? A design from a newer version is refused, with a message. */
    private boolean readable(ServerPlayer p, CompoundTag d) {
        if (WeaveDesignCard.readable(new WeaveDesignCardItem.Nbt(d))) return true;
        tell(p, "card.newer", Feedback.Kind.FAIL);
        return false;
    }

    /**
     * #318: the Saved designs window: the player's Crystal Binder holds up to {@link WeaveDesignCard#LIST_MAX} named
     * designs. {@code lsave}: this crystal's design under the typed name ({@code v}); {@code lpaste}, {@code lren},
     * {@code ldel}, {@code lcard}: row {@code i} (its name as the screen showed it in {@code n}); {@code lfrom}: a written
     * card's design onto the list. Only Save and Paste touch this crystal (Paste checks the edit rights itself).
     */
    private void listAction(ServerPlayer p, String a, JsonObject msg) {
        ItemStack binder = Weave.binderOf(p, false);
        if (binder.isEmpty()) {
            tell(p, "design.no_binder", Feedback.Kind.FAIL);
            return;
        }
        List<WeaveDesignCardItem.Nbt> list = Weave.designList(binder);
        int i = msg.has("i") ? msg.get("i").getAsInt() : -1;
        String shown = msg.has("n") ? msg.get("n").getAsString() : "";
        String typed = msg.has("v") ? msg.get("v").getAsString() : "";
        switch (a) {
            case "lsave" -> {
                CompoundTag d = copyDesign(p);
                if (d == null) {
                    tell(p, io ? "design.hidden" : "design.relay", Feedback.Kind.NOTICE);
                    return;
                }
                var data = new WeaveDesignCardItem.Nbt(d);
                String name = WeaveDesignCard.nameFor(typed, data, list);
                listDone(p, binder, list, WeaveDesignCard.save(list, data, name), name);
            }
            case "lren" -> listDone(p, binder, list, WeaveDesignCard.rename(list, i, shown, typed), WeaveDesignCard.cleanName(typed));
            case "ldel" -> listDone(p, binder, list, WeaveDesignCard.delete(list, i, shown), shown);
            case "lpaste", "lcard" -> {
                if (!WeaveDesignCard.same(list, i, shown)) {
                    tell(p, "list.gone", Feedback.Kind.FAIL);
                    return;
                }
                CompoundTag d = list.get(i).t().copy();
                if (a.equals("lpaste")) {
                    if (readable(p, d)) pasteDesign(p, d, Weave.keepColours(binder));
                    return;
                }
                ItemStack card = WeaveDesignCardItem.cardToWrite(p);
                if (card.isEmpty()) {
                    tell(p, "card.none", Feedback.Kind.FAIL);
                    return;
                }
                WeaveDesignCardItem.write(p, card, d);
                tell(p, "card.written", Feedback.Kind.DONE, shown, d.getIntOr("ns", 0), d.getIntOr("nt", 0));
            }
            case "lfrom" -> {
                ItemStack card = WeaveDesignCardItem.cardToRead(p);
                CompoundTag d = card.isEmpty() ? null : WeaveDesignCardItem.design(card);
                if (d == null) {
                    tell(p, "card.none_written", Feedback.Kind.FAIL);
                    return;
                }
                var data = new WeaveDesignCardItem.Nbt(d);
                String name = WeaveDesignCard.nameFor(data.str(WeaveDesignCard.NAME, ""), data, list);
                listDone(p, binder, list, WeaveDesignCard.save(list, data, name), name);
            }
            default -> {}
        }
    }

    /** #318: stores the list when the change worked, and says what happened. */
    private void listDone(ServerPlayer p, ItemStack binder, List<WeaveDesignCardItem.Nbt> list, WeaveDesignCard.Result r, String name) {
        if (r.ok()) Weave.setDesignList(binder, list);
        tell(p, "list." + r.key, r.ok() ? Feedback.Kind.DONE : Feedback.Kind.FAIL, name, list.size(), WeaveDesignCard.LIST_MAX);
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
    }

    /** Broken: links on the other ends go, the threads with it; old card items not yet dropped drop. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel) {
            for (WeaveThread th : threads) WeaveNet.unwatch(level, th.at, worldPosition);
            WeaveStrands.forget(level, worldPosition); // #188
            for (BlockPos p : links)
                if (level.isLoaded(p) && level.getBlockEntity(p) instanceof WeaveTile t) t.unlink(worldPosition);
            for (ItemStack it : loose) Block.popResource(level, worldPosition, it);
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
        o.addProperty("rmax", u.remotes()[tier]);
        o.addProperty("rrange", u.remoteRange()[tier]);
        o.addProperty("cmp", cmpColour);
        o.addProperty("red", redstone); // #487: the Control
        o.addProperty("run", running());
        o.addProperty("epm", WeaveConfig.energyPerMove(tier, creative)); // #81: energy per move at Max
        JsonArray lk = new JsonArray();
        for (BlockPos p : links) {
            JsonObject l = new JsonObject();
            boolean loaded = level.isLoaded(p);
            BlockEntity be = loaded ? level.getBlockEntity(p) : null;
            l.addProperty("d", (int) Math.round(Math.sqrt(worldPosition.distSqr(p))));
            l.addProperty("ok", !loaded || be instanceof WeaveTile w && w.links.contains(worldPosition)); // #658: it links back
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
        // #189: the threads, as rows 6 and up in the same shape, with where they go
        if (io) for (WeaveThread th : threads) {
            JsonObject side = new JsonObject();
            side.addProperty("thr", true);
            side.addProperty("b", th.block);
            side.addProperty("now", targetBlock(th.at));
            side.addProperty("fc", th.face);
            side.addProperty("d", (int) Math.round(Math.sqrt(worldPosition.distSqr(th.at))));
            side.addProperty("loaded", level.isLoaded(th.at));
            side.addProperty("p", all ? th.at.toShortString() : "");
            side.addProperty("can", threadCan(th));
            JsonArray types = new JsonArray();
            for (int type = 0; type < WeaveSides.TYPES; type++) {
                JsonObject t = new JsonObject();
                Slot in = th.parts[type][WeaveSides.IN], out = th.parts[type][WeaveSides.OUT];
                t.addProperty("m", th.mode(type));
                t.addProperty("set", true);
                t.addProperty("face", in.face);
                t.add("in", dirJson(in));
                t.add("out", dirJson(out));
                types.add(t);
            }
            side.add("t", types);
            sd.add(side);
        }
        o.add("sd", sd);
        o.addProperty("tspeed", u.threadSpeed());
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
                e.addProperty("w", sl.thread);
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
        // #81: the viewer's Crystal Binder and its design, for the Settings window's Design rows
        ItemStack bound = Weave.binderOf(viewer, false);
        o.addProperty("bind", !bound.isEmpty());
        ItemStack source = Weave.designSource(viewer); // #318: a design card in a hand first
        CompoundTag dz = Weave.design(source);
        if (dz != null) {
            JsonObject dj = new JsonObject();
            dj.addProperty("n", WeaveDesignCard.shownName(new WeaveDesignCardItem.Nbt(dz)));
            dj.addProperty("card", WeaveDesignCardItem.isCard(source));
            dj.addProperty("b", dz.getStringOr("b", ""));
            dj.addProperty("ns", dz.getIntOr("ns", 0));
            dj.addProperty("nt", dz.getIntOr("nt", 0));
            dj.addProperty("keep", dz.getBooleanOr("keep", false));
            o.add("dz", dj);
        }
        // #318: the Binder's saved designs, and the design cards the viewer carries
        JsonArray dl = new JsonArray();
        for (WeaveDesignCardItem.Nbt e : Weave.designList(bound)) {
            JsonObject r = new JsonObject();
            r.addProperty("dn", e.str(WeaveDesignCard.NAME, ""));
            r.addProperty("b", e.str("b", ""));
            r.addProperty("ns", e.num("ns", 0));
            r.addProperty("nt", e.num("nt", 0));
            dl.add(r);
        }
        o.add("dl", dl);
        o.addProperty("cw", !WeaveDesignCardItem.cardToRead(viewer).isEmpty());
        o.addProperty("cb", !WeaveDesignCardItem.cardToWrite(viewer).isEmpty());
        return o;
    }

    /** #187: one direction of a side's type for the screen. */
    private JsonObject dirJson(Slot sl) {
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
        c.addProperty("sp", sl.pace());
        c.addProperty("v", !sl.on ? 0 : sl.moves() ? (sl.takes() ? sl.reading : 0) : s.out() ? sl.st.output : sl.reading);
        c.addProperty("held", sl.st.held);
        c.addProperty("broken", sl.broken);
        c.addProperty("prot", sl.broken && sl.guarded()); // #192
        c.addProperty("lone", lone(sl));
        c.addProperty("far", energyFar(sl)); // #228: its partner is over a link, and energy is local now
        c.addProperty("vblock", vaultRefuses(sl));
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

    /**
     * #187: which types the block on side {@code side} can take part in, as bits ({@link WeaveSides#REDSTONE} ...):
     * items or fluids when it has a handler on the face the side uses; redstone when it is air, gives or takes power,
     * or is a plain solid block (power goes through it). A type already on stays usable whatever the block.
     */
    int canBits(int side) {
        Direction d = Direction.values()[side];
        BlockPos p = worldPosition.relative(d);
        if (!level.isLoaded(p)) return WeaveSides.ALL_TYPES;
        BlockState st = level.getBlockState(p);
        int bits = 0;
        if (level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, p, Direction.values()[parts[WeaveSides.ITEMS][side][0].face]) != null)
            bits |= 1 << WeaveSides.ITEMS;
        if (level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK, p, Direction.values()[parts[WeaveSides.FLUIDS][side][0].face]) != null)
            bits |= 1 << WeaveSides.FLUIDS;
        if (energyAt(p, parts[WeaveSides.ENERGY][side][0].face)) bits |= 1 << WeaveSides.ENERGY; // #81
        if (st.isAir() || st.isSignalSource() || guessMode(st, d) != 0 || bits == 0 && st.isRedstoneConductor(level, p)) bits |= 1 << WeaveSides.REDSTONE;
        for (int type = 0; type < WeaveSides.TYPES; type++) if (sideMode(type, side) != WeaveSides.OFF) bits |= 1 << type;
        return bits;
    }

    /**
     * #189: the types a thread's block can take part in, as bits: items or fluids when it has a handler on the face the
     * type uses; redstone when it gives power or carries it (a thread only reads). A type already on stays usable.
     */
    int threadCan(WeaveThread th) {
        if (!level.isLoaded(th.at)) return WeaveSides.ALL_TYPES;
        BlockState st = level.getBlockState(th.at);
        int bits = 0;
        if (level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, th.at, Direction.values()[th.parts[WeaveSides.ITEMS][0].face]) != null)
            bits |= 1 << WeaveSides.ITEMS;
        if (level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK, th.at, Direction.values()[th.parts[WeaveSides.FLUIDS][0].face]) != null)
            bits |= 1 << WeaveSides.FLUIDS;
        if (energyAt(th.at, th.parts[WeaveSides.ENERGY][0].face)) bits |= 1 << WeaveSides.ENERGY; // #81
        if (st.isSignalSource() || bits == 0 && st.isRedstoneConductor(level, th.at)) bits |= 1 << WeaveSides.REDSTONE;
        for (int type = 0; type < WeaveSides.TYPES; type++) if (th.mode(type) != WeaveSides.OFF) bits |= 1 << type;
        return bits;
    }

    /** #81: the block at {@code p} has energy storage (DE's OP or Forge Energy) on face {@code face}. */
    private boolean energyAt(BlockPos p, int face) {
        BlockEntity be = level.getBlockEntity(p);
        return be != null && com.brandon3055.brandonscore.utils.EnergyUtils.getStorage(be, Direction.values()[face]) != null;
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
            "pr", "rr", "sk", "fmo", "fadd", "fdel", "fclr", "face", "sp", "pw", "keep", "paste", "cut", "dcopy", "dpaste", "dkeep",
            "lsave", "lpaste", "lren", "ldel", "lcard", "lfrom", "red");

    /**
     * A click from the screen. Rows: {@code i} 0..5 a side, then the threads (#189). A row's message also names the type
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
        if (a.equals("dcopy") || a.equals("dpaste") || a.equals("dkeep")) { // #81: designs (Paste checks the edit rights itself)
            designAction(player, a);
            return;
        }
        if (a.startsWith("l") && !a.equals("lock")) { // #318: the Binder's saved designs (Save and Paste check their own rights)
            listAction(player, a, msg);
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
            case "red" -> { // #487: the Control (a panel pick is several steps)
                if (!io) return;
                redstone = dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.step(redstone, msg.has("d") ? msg.get("d").getAsInt() : 1);
                setChanged();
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
        if (i >= 6 && a.equals("cut")) {
            cut(i - 6);
            return;
        }
        if (i < 6 && !sideUsable(i)) return; // a Tap's other sides do nothing
        int type = msg.has("t") ? Math.clamp(msg.get("t").getAsInt(), 0, WeaveSides.TYPES - 1) : WeaveSides.REDSTONE;
        switch (a) {
            case "mode" -> {
                int now = i < 6 ? sideMode(type, i) : threads.get(i - 6).mode(type);
                int m = msg.has("m") ? WeaveSides.mode(msg.get("m").getAsInt()) : WeaveSides.step(now, d);
                setMode(type, i, m);
                return;
            }
            case "auto" -> {
                if (type != WeaveSides.REDSTONE || i >= 6) return;
                for (Slot sl : parts[type][i]) sl.set = false;
                guess(Direction.values()[i]);
                changed();
                return;
            }
            case "face" -> {
                int k = msg.has("k") ? msg.get("k").getAsInt() : -1;
                if (k < 0 || k > 5 || type == WeaveSides.REDSTONE) return;
                for (Slot sl : dirs(i, type)) sl.face = k; // one face for both directions
                changed();
                return;
            }
            default -> {}
        }
        int dir = msg.has("dir") && msg.get("dir").getAsInt() == WeaveSides.OUT ? WeaveSides.OUT : WeaveSides.IN;
        dirAction(dirs(i, type)[dir], a, msg, d, big);
    }

    /**
     * #187: row {@code side}'s {@code type} to mode {@code m}: a direction turned on without a picked colour gets a free
     * one. #189: a thread's redstone is Off or In only (it can't power a block).
     */
    private void setMode(int type, int side, int m) {
        if (side >= 6 && !WeaveThreads.modeAllowed(type, m)) return;
        for (int dir = 0; dir < 2; dir++) {
            Slot sl = dirs(side, type)[dir];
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
                if (sl.thread) sl.speed = WeaveThreads.speed(sl.speed, tuning().threadSpeed()); // #189: never above the thread speed
                changed();
                return;
            }
            case "keep" -> {
                if (red || !out || sl.energy()) return; // #81: no Stock for energy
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
            if (p.has("fmo") && !sl.energy()) f = f.withFilterMode(p.get("fmo").getAsInt());
            if (p.has("fl") && p.get("fl").isJsonArray() && !sl.energy()) {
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

    /** An item or fluid direction's own settings (#69); true when {@code a} was one of them. */
    private boolean flowAction(Slot sl, String a, JsonObject msg, int d, boolean big) {
        WeaveCard.Flow f = sl.flow;
        if (sl.energy() && Set.of("sk", "fmo", "fadd", "fdel", "fclr").contains(a)) return true; // #81: energy has no filter or Stock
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
        if (redstone != 0) t.putInt("red", redstone); // #487: the Control; none = Always on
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
        // #189: the threads (an old save has "wireless" cards instead; they load as threads)
        ListTag tl = new ListTag();
        for (WeaveThread th : threads) {
            CompoundTag c = new CompoundTag();
            c.putLong("at", th.at.asLong());
            c.putInt("face", th.face);
            c.putString("b", th.block);
            for (int type = 0; type < WeaveSides.TYPES; type++) {
                CompoundTag ty = new CompoundTag();
                ty.putInt("face", th.parts[type][WeaveSides.IN].face);
                ty.put("in", saveDir(th.parts[type][WeaveSides.IN]));
                ty.put("out", saveDir(th.parts[type][WeaveSides.OUT]));
                c.put(WeaveSides.TYPE_KEYS[type], ty);
            }
            tl.add(c);
        }
        t.put("threads", tl);
        if (!loose.isEmpty()) { // old card items not dropped yet (saved before the first tick): kept until they drop
            ListTag ll = new ListTag();
            for (ItemStack it : loose) ll.add(StringTag.valueOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(it.getItem()) + "*" + it.getCount()));
            t.put("loose", ll);
        }
        tag.put("weave", t);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("weave").ifPresent(t -> {
            links.clear();
            t.getLongArray("links").ifPresent(a -> { for (long l : a) addLink(BlockPos.of(l)); }); // #658: an old save's twice-listed link counts once
            t.getIntArray("ch").filter(a -> a.length == WeaveLogic.COLOURS).ifPresent(a -> channels = a.clone());
            if (level == null || !level.isClientSide()) litSync.set(lit(channels)); // #462
            t.getIntArray("side").filter(a -> a.length == 6).ifPresent(a -> System.arraycopy(a, 0, sideOut, 0, 6));
            name = t.getStringOr("name", "");
            t.getList("cn").ifPresent(l -> { for (int i = 0; i < Math.min(l.size(), chanNames.length); i++) chanNames[i] = l.getStringOr(i, ""); });
            UUID o = parse(t.getStringOr("own", ""));
            if (o != null) owner = o;
            ownerName = t.getStringOr("ownn", ownerName);
            locked = t.getBooleanOr("lock", false);
            cmpColour = Math.clamp(t.getIntOr("cmp", cmpColour), 0, 15);
            redstone = dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.load(t.getIntOr("red", 0)); // #487
            resetParts();
            if (t.getList("io").isPresent()) readSides(t.getList("io").get());
            else t.getList("sides").ifPresent(this::readOldSides); // #187: a save from before the new side model
            threads.clear();
            loose.clear();
            t.getList("threads").ifPresent(l -> {
                for (int i = 0; i < l.size(); i++) {
                    CompoundTag c = l.getCompoundOrEmpty(i);
                    WeaveThread th = new WeaveThread(BlockPos.of(c.getLongOr("at", 0)), Math.clamp(c.getIntOr("face", 1), 0, 5), c.getStringOr("b", ""));
                    for (int type = 0; type < WeaveSides.TYPES; type++) {
                        CompoundTag ty = c.getCompoundOrEmpty(WeaveSides.TYPE_KEYS[type]);
                        for (int dir = 0; dir < 2; dir++) {
                            Slot sl = th.parts[type][dir];
                            loadDir(sl, ty.getCompoundOrEmpty(dir == WeaveSides.IN ? "in" : "out"), WeaveCard.Settings.WIRELESS);
                            sl.face = Math.clamp(ty.getIntOr("face", th.face), 0, 5);
                            sl.set = true;
                        }
                    }
                    threads.add(th);
                }
            });
            t.getList("loose").ifPresent(l -> {
                for (int i = 0; i < l.size(); i++) {
                    String[] e = l.getStringOr(i, "").split("\\*");
                    var id = net.minecraft.resources.Identifier.tryParse(e[0]);
                    var item = id == null ? null : net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id);
                    if (item != null && item != net.minecraft.world.item.Items.AIR)
                        loose.add(new ItemStack(item, e.length > 1 ? Math.max(1, parseInt(e[1])) : 1));
                }
            });
            // #189: wireless, item and fluid cards (before threads) become threads; the card items drop on the first tick
            t.getList("wireless").ifPresent(l -> {
                for (int i = 0; i < l.size(); i++) {
                    CompoundTag c = l.getCompoundOrEmpty(i);
                    WeaveCard.Settings s = WeaveCard.Settings.load(c.getCompoundOrEmpty("s"));
                    ItemStack stack = cardStack(c);
                    String kind = stack.getItem() instanceof WeaveCard wc ? wc.type : WeaveCard.REDSTONE;
                    cardThread(BlockPos.of(c.getLongOr("at", 0)), kind, Math.clamp(c.getIntOr("face", 1), 0, 5), s.colour(), s.invert(),
                            WeaveCard.Flow.load(c.getCompoundOrEmpty("fl")));
                    loose.add(stack);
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
                    } else if (s.target() - 6 < oldRem.size()) { // #189: a thread now
                        cardThread(oldRem.get(s.target() - 6), WeaveCard.REDSTONE, 1, s.colour(), s.invert(), WeaveCard.Flow.DEFAULT);
                        loose.add(stack);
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
                    loadDir(sl, ty.getCompoundOrEmpty(dir == WeaveSides.IN ? "in" : "out"), i);
                    sl.face = face;
                }
            }
        }
    }

    /** One direction as {@link #saveDir} wrote it, for side {@code target} (or {@link WeaveCard.Settings#WIRELESS} for a thread). */
    private static void loadDir(Slot sl, CompoundTag d, int target) {
        int dir = sl.dir;
        WeaveCard.Settings s = WeaveCard.Settings.load(d.getCompoundOrEmpty("s"));
        sl.s = s.with(target, dir == WeaveSides.OUT, s.colour());
        sl.on = d.getBooleanOr("on", false);
        sl.set = d.getBooleanOr("set", false);
        sl.cset = d.getBooleanOr("cs", false);
        loadState(sl, d);
        if (sl.moves()) {
            WeaveCard.Flow f = WeaveCard.Flow.load(d.getCompoundOrEmpty("fl"));
            sl.flow = dir == WeaveSides.IN ? f.withMode(WeaveLogic.IN) : f.mode() == WeaveLogic.IN ? f.withMode(WeaveLogic.OUT) : f;
            sl.speed = WeaveSides.speed(d.getIntOr("sp", sl.thread ? WeaveSides.HALF : WeaveSides.MAX));
        } else sl.power = WeaveSides.power(d.getIntOr("pw", WeaveSides.POWER_SAME));
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 1;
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
        return WeaveLogic.status(io, links.isEmpty() && selfPair() ? 1 : links.size(), used, broken, guarded, held, lone,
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

    /** Test hook: the owner (normally the first player to use the screen). */
    public void ownerForTest(UUID who) {
        owner = who;
        changed();
    }

    /** Test hook: link two crystals without a binder (no range check). */
    public void linkForTest(WeaveTile other) {
        addLink(other.worldPosition);
        other.addLink(worldPosition);
        changed();
        other.changed();
    }

    /** Test hook (#189): a thread to face {@code face} of {@code target} moving items or fluids with {@code flow}, without a player. */
    public void moverForTest(boolean fluid, BlockPos target, Direction face, int colour, WeaveCard.Flow flow) {
        WeaveThread th = cardThread(target.immutable(), fluid ? WeaveCard.FLUID : WeaveCard.ITEM, face.ordinal(), colour, false, flow);
        if (th.block.isEmpty()) th.block = targetBlock(th.at);
        WeaveNet.watch(level, th.at, worldPosition);
        changed();
    }

    /** WeaveThread k's target, face and one direction (#189 tests). */
    public BlockPos threadTarget(int k) {
        return threads.get(k).at;
    }

    public int threadFace(int k) {
        return threads.get(k).face;
    }

    public DirState threadDir(int k, int type, int dir) {
        Slot sl = threads.get(k).parts[type][dir];
        return new DirState(sl.on, sl.s.colour(), sl.s.invert(), sl.pace(), sl.pace(), sl.face, sl.set, sl.flow, sl.s);
    }

    /** Old card items waiting to drop on the first tick (#189 tests). */
    public int looseCount() {
        return loose.stream().mapToInt(ItemStack::getCount).sum();
    }

    /** Test hook (#189): the Binder's click on a face, as a player. */
    public void binderForTest(ServerPlayer p, BlockPos at, Direction face, @Nullable CompoundTag clip) {
        binderThread(p, at, face, clip);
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

    /** Test hook (#228): an energy thread to face {@code face} of {@code target}, In (takes from the block) or Out, on {@code colour}. */
    public void energyThreadForTest(BlockPos target, Direction face, int colour, boolean in) {
        int dir = in ? WeaveSides.IN : WeaveSides.OUT;
        WeaveThread th = null;
        for (WeaveThread o : threads) if (o.at.equals(target) && o.face == face.ordinal() && !o.parts[WeaveSides.ENERGY][dir].on) th = o;
        if (th == null) {
            th = new WeaveThread(target.immutable(), face.ordinal(), "");
            threads.add(th);
        }
        Slot sl = th.parts[WeaveSides.ENERGY][dir];
        sl.on = sl.cset = sl.set = true;
        sl.s = new WeaveCard.Settings(WeaveCard.Settings.WIRELESS, !in, colour, false, 0, false, 0, 0);
        sl.flow = WeaveCard.Flow.DEFAULT.withMode(in ? WeaveLogic.IN : WeaveLogic.OUT);
        if (th.block.isEmpty()) th.block = targetBlock(th.at);
        WeaveNet.watch(level, th.at, worldPosition);
        changed();
    }

    /** Test hook (#228): {@link #lone} and {@link #energyFar} of a side's energy direction. */
    public boolean[] energyLoneFarForTest(Direction d, int dir) {
        Slot sl = parts[WeaveSides.ENERGY][d.ordinal()][dir];
        return new boolean[]{lone(sl), energyFar(sl)};
    }

    /** Test hook: run every item and fluid In card now. */
    public void moveForTest() {
        moveAll();
    }

    /** Test hook (#189): a redstone In thread reading {@code target} without a player. */
    public void wirelessForTest(BlockPos target, int colour) {
        WeaveThread th = cardThread(target.immutable(), WeaveCard.REDSTONE, Direction.UP.ordinal(), colour, false, WeaveCard.Flow.DEFAULT);
        if (th.block.isEmpty()) th.block = targetBlock(th.at);
        WeaveNet.watch(level, target, worldPosition);
        changed();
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
