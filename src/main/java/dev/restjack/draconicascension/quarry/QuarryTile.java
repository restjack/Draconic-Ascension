package dev.restjack.draconicascension.quarry;

import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.ITilePlaceListener;
import com.brandon3055.brandonscore.lib.datamanager.DataFlags;
import com.brandon3055.brandonscore.lib.datamanager.ManagedBool;
import com.brandon3055.brandonscore.lib.datamanager.ManagedByte;
import com.brandon3055.brandonscore.lib.datamanager.ManagedInt;
import com.brandon3055.brandonscore.lib.datamanager.ManagedLong;
import com.brandon3055.brandonscore.lib.datamanager.ManagedTextComponent;
import dev.restjack.draconicascension.MachineOwner;
import dev.restjack.draconicascension.team.Owned;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.SideControl;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.restjack.draconicascension.quarry.QuarryMath.Part;
import static dev.restjack.draconicascension.quarry.QuarryMath.Plan;
import static dev.restjack.draconicascension.quarry.QuarryMath.Spec;
import static dev.restjack.draconicascension.quarry.QuarryMath.State;

/**
 * Quarry Controller (#511 part 1): the heart of the Crystal Quarry. It checks its 3x3 multiblock every tick (eight
 * Quarry Casings round it, the Quarry Crystal on top) and works only while it stands; a part broken pauses the job, which
 * is kept (also on the dropped controller, with the items it holds and its OP).
 * <p>
 * Lane mode: the owner picks a direction, how many chunks along it ("stop after") and the floor
 * Y (default: down to bedrock, which is never mined), then presses Start. The job's lane and floor are
 * fixed when it starts ({@link QuarryMath.Lane}); it mines one chunk at a time from its highest block down, layer by
 * layer ({@link QuarryMath.Cursor}), at the tier's speed. Each block costs the tier's OP plus the distance fee
 * ({@link QuarryMath#cost}). The world rules (where it waits, what it steps over) are {@link QuarryWorld}.
 * <p>
 * Output: what a block drops goes into inventories touching any casing (item handler capability, so other mods'
 * storage and Rift Vaults too). What doesn't fit is held here ({@link #pending}) and the quarry waits until there is
 * room: it never drops items in the world. Power goes into any casing ({@link Quarries#controllerOf}) or the controller.
 * <p>
 * Chunk loading ({@link QuarryTickets}, server config): its own chunk and the chunk it mines; finished chunks let go at
 * once; out of power only its own chunk stays. A finished job stops, lets its chunks go and tells the owner in chat.
 * The {@code crystalQuarry} feature switch off stops placed quarries too.
 * <p>
 * Part 2: the setup is a {@link Spec} (Lane, Box or Tunnel; {@link #setup()}); Start turns it into a {@link Plan} of
 * chunk pieces ({@link QuarryMath#plan}), each mined top down like a Lane chunk. A Box sits on a side of the controller,
 * typed, or marked with two Laser Drill corners ({@link QuarryMarker}); a Tunnel lays a floor and torches from the
 * storage next to it after each piece ({@link #afterPart}; none there: it skips them and says so). The job queue
 * ({@link #queued}) starts the next job when one finishes, each checked against the cap on its own. The forgotten
 * quarry check pauses a job and lets every chunk go once the owner has been away {@code forgottenAfterDays}.
 * <p>
 * Part 3: the frame animation's state for the client ({@link QuarryFrame}): the piece being mined ({@link #frame}, once
 * a piece), its progress in {@value QuarryFrame#FILL_STEPS} steps ({@link #fill}) and a low-power flag ({@link #lowPower}),
 * both at most once every {@value QuarryFrame#SYNC_GAP} ticks; and two events sent only to players nearby: an ore found
 * (at most one every {@value QuarryFrame#ORE_GAP} ticks) and the job finished. Nothing else is sent for the look.
 * <p>
 * Part 5, the info features ({@link QuarryInfo}): a {@link QuarryInfo.Readout} for the Quarry Remote, the overlay and
 * Jade ({@link #readout}); chat alerts to the owner when it stops (no power, storage full, blocked, waiting for blocks)
 * and when the job is done, one per cause until it changes, as the owner picked ({@link #alertMode}, #535: Off by
 * default); a beacon over the working chunk for the client ({@link #beacon}). #535: finds no longer stop the job.
 * Spawners and storage are always stepped over, structures, geodes and dungeons are left whole while Keep structures and
 * geodes is on ({@link #keepFinds}, the default), and each find goes on the job's Finds list ({@link #finds}).
 */
public class QuarryTile extends TileBCore implements MenuProvider, IInteractTile, ITilePlaceListener, Owned,
        dev.restjack.draconicascension.ScreenCapRate, dev.restjack.draconicascension.weave.WeaveBuiltIn {
    /**
     * Client to server: Start / resume (no data), Stop, Cancel job. 4 stays unused: it was the old lane settings
     * (#542 removed it; the whole setup goes as {@link #PKT_SETUP}).
     */
    public static final int PKT_START = 1, PKT_STOP = 2, PKT_CLEAR = 3;
    /** Part 2: the whole setup (a {@link Spec} tag); add the setup to the queue; remove a queued job (int); move one (int, int). */
    public static final int PKT_SETUP = 5, PKT_QUEUE_ADD = 6, PKT_QUEUE_REMOVE = 7, PKT_QUEUE_MOVE = 8;
    /** Part 4a: take module {@code i} out (int); switch a module kind on or off (string key, bool); copy the Laser Drill's filter in the main hand. */
    public static final int PKT_MOD_TAKE = 9, PKT_MOD_SWITCH = 10, PKT_FILTER_COPY = 11;
    /** Part 5: an info switch (byte {@link #INFO_BEACON} ..., bool on). 12 was Continue past a find (#535 took the pause out). */
    public static final int PKT_INFO = 13;
    /** #515: step the redstone Control (int steps: 1 next, -1 back, more for a pick in the Control panel). */
    public static final int PKT_REDSTONE = 14;
    /** #517: the Restore tab's settings (a {@link #restoreTag} tag); step a storage side (int key, int steps: 1 next, -1 back). */
    public static final int PKT_RESTORE_SET = 15, PKT_SIDE = 16;
    /**
     * #527: the Restore button on the Jobs tab and the Restore tab (no data): the first press shows the cost, a second
     * one starts the fill ({@link #fillArea}). 17 was #519's Restore now, which this replaced.
     */
    public static final int PKT_FILL = 18;
    /** #534: load queued job {@code i} (int) into Setup for editing, or stop editing it (the same {@code i} again). */
    public static final int PKT_QUEUE_EDIT = 30;
    /** #534: the Jobs tab's Start: with no job set and jobs waiting, the first queued job starts; else as {@link #PKT_START}. */
    public static final int PKT_START_QUEUE = 31;
    /** #535: the Alerts choice (byte: {@link QuarryInfo#ALERTS_OFF}, {@link QuarryInfo#ALERTS_PROBLEMS}, {@link QuarryInfo#ALERTS_ALL}). */
    public static final int PKT_ALERTS = 32;
    /** #538: the Setup page's Mark: links the Laser Drill in the player's hand to this quarry ({@link QuarryMarker#link}). 40 is #530's Sound volume. */
    public static final int PKT_MARK = 41;
    /**
     * Part 5: the info switches: the beacon over the working chunk. #516: the Setup page's Drain only
     * ({@link #drainOnly}, shown as Mine: Drain only). #535: Keep structures and geodes ({@link #keepFinds}). (0 was
     * alerts muted and 2 stop at finds, both gone with #535; 3 was Ores only, removed in #533; 5 was #519's Restore only,
     * the Setup page's Fill, which the #527 redesign replaced with the Restore button.)
     */
    public static final int INFO_BEACON = 1, INFO_DRAIN = 4, INFO_KEEP = 6;
    /** #583: Show on map ({@link #showOnMap}). */
    public static final int INFO_MAP = 7;
    /** #535: the most finds a job's list keeps (the rest are counted). */
    public static final int FINDS_MAX = 32;
    /**
     * Part 3, server to client: an ore was mined (long: its position); the job finished (no data); #527 redesign: a block
     * was put back (long: its position; at most one every {@link QuarryFill#FX_GAP} ticks a head).
     */
    public static final int PKT_FX_ORE = 20, PKT_FX_FINISH = 21, PKT_FX_PLACE = 22;
    /** #526: each head's block (to players near, {@link QuarryFrame#HEAD_GAP}), and a mined block's break effect and sound. */
    public static final int PKT_FX_HEADS = 23, PKT_FX_BREAK = 24;
    /** #540, server to client: a refusal's status line for the player whose press it answers (component, bool ok). */
    public static final int PKT_STATUS = 25;
    /** #530: step the Sound volume (int steps: 1 quieter, -1 louder; {@link QuarryVolume}). */
    public static final int PKT_VOLUME = 40;
    /** #554: the Heads setting (int: the heads wanted, clamped to 1 .. {@link #maxHeads}). */
    public static final int PKT_HEADS = 42;
    /** #580: the Filter's Trash switch (bool). */
    public static final int PKT_TRASH = 61;
    /** #581: take levels from the XP tank (int: levels, 0 all). */
    public static final int PKT_XP_TAKE = 62;
    /** #584: the access level (byte, {@link QuarryAccess}). */
    public static final int PKT_ACCESS = 60;
    /** #520 option 5: Auto-throttle (bool). Option 6: the Power cap (long: OP a tick, 0 none). */
    public static final int PKT_THROTTLE = 63, PKT_POWER_CAP = 64;
    /** #520 option 8: the comparator mode (byte, {@link QuarryComparator}). */
    public static final int PKT_COMPARATOR = 65;
    /** Positions it looks at in one tick at most (air and stepped-over blocks), so a tall empty chunk is cheap. */
    static final int SCAN_PER_TICK = 1024;
    /** Lane length a new controller starts with. */
    public static final int DEFAULT_LENGTH = 4;

    private final int tier;
    public final OPStorage energy;
    public final MachineOwner owner = new MachineOwner();

    // ------------------------------------------------------------------ synced for the screen and Jade (saved in writeExtraNBT)
    public final ManagedBool formed = register(new ManagedBool("formed", false, DataFlags.SYNC_TILE));
    public final ManagedByte state = register(new ManagedByte("state", (byte) 0, DataFlags.SYNC_TILE));
    public final ManagedByte dir = register(new ManagedByte("dir", (byte) QuarryMath.NORTH, DataFlags.SYNC_TILE));
    public final ManagedInt length = register(new ManagedInt("length", DEFAULT_LENGTH, DataFlags.SYNC_TILE));
    public final ManagedInt floor = register(new ManagedInt("floor", QuarryMath.FLOOR_BEDROCK, DataFlags.SYNC_TILE));
    /** A job is set (running or stopped). */
    public final ManagedBool jobOn = register(new ManagedBool("job", false, DataFlags.SYNC_TILE));
    public final ManagedBool running = register(new ManagedBool("running", false, DataFlags.SYNC_TILE));
    /** The last job ran to its end (until a new one starts or it is cleared). */
    public final ManagedBool finished = register(new ManagedBool("finished", false, DataFlags.SYNC_TILE));
    public final ManagedInt index = register(new ManagedInt("index", 0, DataFlags.SYNC_TILE));
    public final ManagedInt total = register(new ManagedInt("total", 0, DataFlags.SYNC_TILE));
    public final ManagedInt layer = register(new ManagedInt("layer", 0, DataFlags.SYNC_CONTAINER));
    public final ManagedInt chunkX = register(new ManagedInt("cx", 0, DataFlags.SYNC_CONTAINER));
    public final ManagedInt chunkZ = register(new ManagedInt("cz", 0, DataFlags.SYNC_CONTAINER));
    public final ManagedLong mined = register(new ManagedLong("mined", 0L, DataFlags.SYNC_CONTAINER));
    public final ManagedLong costNow = register(new ManagedLong("cost", 0L, DataFlags.SYNC_CONTAINER));
    public final ManagedInt held = register(new ManagedInt("held", 0, DataFlags.SYNC_TILE));
    /** The last reply to a button, for the screen's status box; {@link #statusSeq} changes with every reply. */
    public final ManagedTextComponent status = register(new ManagedTextComponent("status", DataFlags.SYNC_CONTAINER));
    public final ManagedInt statusSeq = register(new ManagedInt("status_seq", 0, DataFlags.SYNC_CONTAINER));
    public final ManagedBool statusOk = register(new ManagedBool("status_ok", false, DataFlags.SYNC_CONTAINER));
    // part 2: the rest of the setup ({@link #setup()}), the running job's mode, the queue, floor and lights skipped
    public final ManagedByte mode = register(new ManagedByte("mode", (byte) QuarryMath.LANE, DataFlags.SYNC_TILE));
    public final ManagedByte side = register(new ManagedByte("side", (byte) Spec.DEFAULT.side(), DataFlags.SYNC_TILE));
    public final ManagedInt bx = register(new ManagedInt("bx", Spec.DEFAULT.bx(), DataFlags.SYNC_TILE));
    public final ManagedInt by = register(new ManagedInt("by", Spec.DEFAULT.by(), DataFlags.SYNC_TILE));
    public final ManagedInt bz = register(new ManagedInt("bz", Spec.DEFAULT.bz(), DataFlags.SYNC_TILE));
    public final ManagedInt bw = register(new ManagedInt("bw", Spec.DEFAULT.bw(), DataFlags.SYNC_TILE));
    public final ManagedInt bh = register(new ManagedInt("bh", Spec.DEFAULT.bh(), DataFlags.SYNC_TILE));
    public final ManagedInt bl = register(new ManagedInt("bl", Spec.DEFAULT.bl(), DataFlags.SYNC_TILE));
    public final ManagedByte tsize = register(new ManagedByte("tsize", (byte) Spec.DEFAULT.tsize(), DataFlags.SYNC_TILE));
    public final ManagedInt tlength = register(new ManagedInt("tlength", Spec.DEFAULT.tlength(), DataFlags.SYNC_TILE));
    public final ManagedInt ty = register(new ManagedInt("ty", Spec.DEFAULT.ty(), DataFlags.SYNC_TILE));
    public final ManagedBool lights = register(new ManagedBool("lights", Spec.DEFAULT.lights(), DataFlags.SYNC_TILE));
    /** #537: the Tunnel's Start after (blocks past the casings), and its start marked with the Laser Drill (relative x, z). */
    public final ManagedInt after = register(new ManagedInt("after", 0, DataFlags.SYNC_TILE));
    public final ManagedBool tmark = register(new ManagedBool("tmark", false, DataFlags.SYNC_TILE));
    public final ManagedInt tx = register(new ManagedInt("tmark_x", 0, DataFlags.SYNC_TILE));
    public final ManagedInt tz = register(new ManagedInt("tmark_z", 0, DataFlags.SYNC_TILE));
    public final ManagedByte jobMode = register(new ManagedByte("job_mode", (byte) QuarryMath.LANE, DataFlags.SYNC_TILE));
    /** The queue: {@code jobs}, a list of {@link Spec} tags, first to start first. */
    public final QuarrySyncTag queue = register(new QuarrySyncTag("queue", new CompoundTag(), DataFlags.SYNC_TILE));
    /** The tunnel's floor or a light was left out for want of blocks or torches next to it (this job). */
    public final ManagedBool skipped = register(new ManagedBool("skipped", false, DataFlags.SYNC_TILE));
    // part 3: the frame animation ({@link QuarryFrame}); not saved, worked out again as it runs
    /** The piece being mined: x0, z0, x1, z1, top, bottom and its number {@code i}; empty without a job. Changes once a piece. */
    public final QuarrySyncTag frame = register(new QuarrySyncTag("frame", new CompoundTag(), DataFlags.SYNC_TILE));
    /** The piece's progress, 0 to {@link QuarryFrame#FILL_STEPS}. */
    public final ManagedByte fill = register(new ManagedByte("fill", (byte) 0, DataFlags.SYNC_TILE));
    /** Under a few seconds of mining in store: the scan slows. */
    public final ManagedBool lowPower = register(new ManagedBool("low_power", false, DataFlags.SYNC_TILE));
    /** #520 option 5: Auto-throttle (off by default): it slows to the power coming in instead of stopping and starting. */
    public final ManagedBool autoThrottle = register(new ManagedBool("auto_throttle", false, DataFlags.SYNC_TILE));
    /** #520 option 6: the Power cap, the most OP a tick it may draw (0: no cap, the default). */
    public final ManagedLong powerCap = register(new ManagedLong("power_cap", 0L, DataFlags.SYNC_TILE));
    /** #520 option 8: what a comparator reads ({@link QuarryComparator}: Job progress, the default, or Power store). */
    public final ManagedByte comparatorMode = register(new ManagedByte("cmp_mode", (byte) QuarryComparator.JOB, DataFlags.SYNC_TILE));
    /** #520 options 5 and 6: the speed in percent it mines at (100: full), set once a second; {@link #slowByCap}: the cap slows it. */
    public final ManagedByte slowPct = register(new ManagedByte("slow_pct", (byte) 100, DataFlags.SYNC_CONTAINER));
    public final ManagedBool slowByCap = register(new ManagedBool("slow_by_cap", false, DataFlags.SYNC_CONTAINER));
    /**
     * Part 4b: the job's map for the Jobs tab ({@link #mapTag}): {cx, cz: each piece's chunk; st: its state; ore: its ore
     * count, -1 not scanned}, set once a piece starts, ends or is scanned.
     */
    public final QuarrySyncTag map = register(new QuarrySyncTag("map", new CompoundTag(), DataFlags.SYNC_TILE));
    /** Map states of a piece. */
    public static final byte MAP_WAITING = QuarryJobCard.MAP_WAITING, MAP_WORKING = QuarryJobCard.MAP_WORKING, MAP_DONE = QuarryJobCard.MAP_DONE,
            MAP_SKIPPED = QuarryJobCard.MAP_SKIPPED; // #534: one set, shared with the Jobs tab's card
    // part 4a: the modules ({@link QuarryModules}); saved in writeExtraNBT and on the dropped controller
    /** {items: [module item ids], off: [kind keys switched off], filter: the Filter's rules}. */
    public final QuarrySyncTag mods = register(new QuarrySyncTag("mods", new CompoundTag(), DataFlags.SYNC_TILE));
    /**
     * #530: the Sound volume in percent ({@link QuarryVolume#STEPS}): the frame's sounds and the quarry's own sounds. It
     * took the place of the Muffler module (an old save with a Muffler on loads at {@link QuarryVolume#MUFFLED}).
     */
    public final ManagedByte volume = register(new ManagedByte("volume", (byte) QuarryVolume.FULL, DataFlags.SYNC_TILE));
    /** #584: who may use it ({@link QuarryAccess}: Owner only, Team, Anyone). Saved in {@link #data}. */
    public final ManagedByte access = register(new ManagedByte("access", (byte) QuarryAccess.DEFAULT, DataFlags.SYNC_TILE));
    /** #584: the owner's name, for the Info window ("" when nobody owns it). Kept from {@link #owner} each second. */
    public final com.brandon3055.brandonscore.lib.datamanager.ManagedString ownerShown =
            register(new com.brandon3055.brandonscore.lib.datamanager.ManagedString("owner_shown", "", DataFlags.SYNC_TILE));
    /**
     * #554: the Heads setting ({@link QuarryHeads}): {@link QuarryHeads#ALL} (the default) or how many heads to use, below
     * the most; saved in writeExtraNBT and on the dropped controller.
     */
    public final ManagedByte headsSet = register(new ManagedByte("heads_set", (byte) QuarryHeads.ALL, DataFlags.SYNC_TILE));
    // part 5: the info features; saved in writeExtraNBT and on the dropped controller
    /** #535: Alerts, {@link QuarryInfo#ALERTS_OFF} (the default) .. {@link QuarryInfo#ALERTS_ALL}. */
    public final ManagedByte alertMode = register(new ManagedByte("alert_mode", (byte) QuarryInfo.ALERTS_OFF, DataFlags.SYNC_TILE));
    /** A beacon over the working chunk (drawn by the client, {@code QuarryFrameFx}). */
    public final ManagedBool beacon = register(new ManagedBool("beacon", false, DataFlags.SYNC_TILE));
    /** #535: Keep structures and geodes (and dungeons): their blocks are left alone; on by default. */
    public final ManagedBool keepFinds = register(new ManagedBool("keep_finds", true, DataFlags.SYNC_TILE));
    /** #583: show this quarry on a map mod (JourneyMap): a waypoint and the job area's outline. On by default; without the map mod nothing shows. */
    public final ManagedBool showOnMap = register(new ManagedBool("show_on_map", true, DataFlags.SYNC_TILE));
    /**
     * #535: the job's Finds list: {l: [{kind, key, name (a lang key, or "#" and a structure id), x, y, z}], more: finds
     * past {@link #FINDS_MAX}}; kept after the job ends, until the next job or Cancel job.
     */
    public final QuarrySyncTag finds = register(new QuarrySyncTag("finds", new CompoundTag(), DataFlags.SYNC_TILE));
    /**
     * #533: Ores only was removed (it took the ores and left the land whole for almost nothing). A save that had it on
     * loads as a plain dig, and the owner gets one chat line saying so ({@link #oresNote}) the next time they are online.
     */
    private boolean oresNote;
    /** #515: the redstone Control ({@link RedstoneControl#STANDARD}'s saved int; Always on at first). */
    public final ManagedByte redstone = register(new ManagedByte("redstone", (byte) 0, DataFlags.SYNC_TILE));
    /** #515: the strongest redstone signal on the controller or a casing (0-15), read when a neighbour changes. */
    public final ManagedByte signal = register(new ManagedByte("signal", (byte) 0, DataFlags.SYNC_TILE));
    /**
     * #516: Drain only (the Setup page, needs Liquid Void): the job only clears the water and lava in its area into a
     * tank (or away) and mines nothing else, to empty a lake or a lava pool.
     */
    public final ManagedBool drainOnly = register(new ManagedBool("drain_only", false, DataFlags.SYNC_TILE));
    /**
     * #527 redesign: the job is a fill (the Restore button: it mines nothing, it fills the area back), so the Jobs tab
     * shows {@link #filled} of {@link #fillTotal} instead of the mined count.
     */
    public final ManagedBool fillJob = register(new ManagedBool("fill_job", false, DataFlags.SYNC_TILE));
    /** #527 redesign: blocks this job has put back, and (a fill) the blocks the cost said it would put down (0: not known). */
    public final ManagedLong filled = register(new ManagedLong("filled", 0L, DataFlags.SYNC_CONTAINER));
    public final ManagedLong fillTotal = register(new ManagedLong("fill_total", 0L, DataFlags.SYNC_CONTAINER));
    /** #519: a finished Box or Lane job to fill back with Restore now ({@link #lastSpec}). */
    public final ManagedBool hasLast = register(new ManagedBool("has_last", false, DataFlags.SYNC_TILE));
    // #534: the Jobs tab's card and queue editing
    /** The set job's setup ({@link QuarrySpecs} tag), for the Jobs tab's job name; empty without a job. */
    public final QuarrySyncTag jobSpec = register(new QuarrySyncTag("job_spec", new CompoundTag(), DataFlags.SYNC_TILE));
    /** Ticks this job has worked (state painted as working), and the OP it has used; for time left and the summary. */
    public final ManagedLong workTicks = register(new ManagedLong("work_ticks", 0L, DataFlags.SYNC_CONTAINER));
    public final ManagedLong opUsed = register(new ManagedLong("op_used", 0L, DataFlags.SYNC_CONTAINER));
    /**
     * The finished job's summary ({@link #doneTag}): its setup, chunks, blocks mined (or filled), time and
     * OP; kept until the next job starts or it is cleared. Empty when none.
     */
    public final QuarrySyncTag done = register(new QuarrySyncTag("done", new CompoundTag(), DataFlags.SYNC_TILE));
    /** #582: the ore report of the job now (or the one just done), {@link QuarryReport#save}; synced about once a second. */
    public final QuarrySyncTag report = register(new QuarrySyncTag("report", new CompoundTag(), DataFlags.SYNC_TILE));
    /** #582: the last finished jobs' reports, newest first ({@link QuarryReport#push}), for the Job reports window. */
    public final QuarrySyncTag reports = register(new QuarrySyncTag("reports", new CompoundTag(), DataFlags.SYNC_TILE));
    /** #582: the report being counted ({@link #report} is its synced copy). */
    private final QuarryReport tally = new QuarryReport();
    private boolean tallyDirty;
    /** The queued job loaded into Setup for editing (Add to queue then saves it in its place); -1 when none. Not saved. */
    public final ManagedInt queueEdit = register(new ManagedInt("queue_edit", -1, DataFlags.SYNC_TILE));
    /** #580: items the Filter destroyed this job (its Void boxes and Trash), for the Jobs card; saved in {@link #data}. */
    public final ManagedLong trashed = register(new ManagedLong("trashed", 0L, DataFlags.SYNC_CONTAINER));
    /** #581: XP points in the tank, for the screen, the overlay and Jade (the tank itself is {@link #xpStored}, saved in {@link #data}). */
    public final ManagedInt xpShown = register(new ManagedInt("xp_shown", 0, DataFlags.SYNC_TILE));
    /** #517: the Restore tab's settings ({@link #restoreTag}); saved in writeExtraNBT and on the dropped controller. */
    public final QuarrySyncTag restoreSet = register(new QuarrySyncTag("restore_set", restoreTag(QuarryRestoreSettings.DEFAULT), DataFlags.SYNC_TILE));
    /**
     * #517, only to an open screen: the storage touching the multiblock ({@code n}: a list of {p: {@link QuarrySides#key},
     * b: block id, k: 1 items 2 liquids, m: mode}), and the Restore tab's numbers ({@code need}, {@code have} by
     * {@link QuarryRestoreSettings#NEED_KEYS} group, the last {@code need} entry: chunks not loaded).
     */
    public final QuarrySyncTag screenData = register(new QuarrySyncTag("screen_517", new CompoundTag(), DataFlags.SYNC_CONTAINER));

    // ------------------------------------------------------------------ the job (saved, server side)
    private @Nullable QuarryMath.Lane lane;
    /** The running job's setup (part 2); its plan is worked out again from it after a load. */
    private @Nullable Spec job;
    private @Nullable Plan plan;
    private int originX, originZ, floorY;
    /** When the owner was last seen online (wall clock, ms; 0: not yet), for the forgotten quarry check. */
    long ownerSeen;
    private final QuarryMath.Cursor cursor = new QuarryMath.Cursor();
    /** Items mined that found no room yet: they wait here, never dropped. */
    private final List<ItemStack> pending = new ArrayList<>();
    /** Mining budget per head: blocks per second added each tick, a block costs 20. */
    private final double[] budgets = new double[QuarryMath.HEADS[QuarryMath.CREATIVE]];
    /** #516: per head, the piece and layer whose liquid pass is done ({@link #layerKey}); not saved (the pass runs again, it finds nothing). */
    private final long[] liquidDone = newLiquidDone();
    /** Part 4b: the Extra Heads' cursors (the built-in head is {@link #cursor}), the next piece no head has had, and pieces given back by a removed head. */
    private final List<QuarryMath.Cursor> extraHeads = new ArrayList<>();
    private int nextPiece;
    /**
     * #520: the heads share one piece, each mining its own strip of it ({@link QuarryMath#strip}): the heads the strips
     * were cut for (0: a save from before, when each head had its own chunk) and the heads whose strip is done (bits).
     */
    private int splitN = 1, stripDone;
    /** The map from the save, read once the plan is known again. */
    private @Nullable CompoundTag savedMap;
    private final java.util.ArrayDeque<Integer> redo = new java.util.ArrayDeque<>();
    /** Part 4b: the job's map: each piece's chunk, state ({@link #MAP_WAITING} ...) and ore count (-1: not scanned). Null without a job. */
    private int @Nullable [] mapCx, mapCz, mapOre;
    /** #534: blocks mined in each piece (the map's tooltip); synced with the map, and every {@link #MINED_SYNC} ticks while it changes. */
    private int @Nullable [] mapMined;
    private boolean minedDirty;
    static final int MINED_SYNC = 40;
    private byte @Nullable [] mapSt;
    private boolean mapDirty;
    private static final long[] NO_TICKETS = new long[0];
    /** The chunks last handed to {@link QuarryTickets#sync}; null until the first tick (#540: a restart's tickets are synced then). */
    private long @Nullable [] ticketsNow;
    private @Nullable List<Map.Entry<BlockPos, Direction>> outputs;
    /** Part 3: the piece {@link #frame} shows, and when the frame state and the last ore flash were last sent (game time). */
    private @Nullable Part framePart;
    private long frameSent = Long.MIN_VALUE, oreSent = Long.MIN_VALUE;
    /** #535: the keys of the finds on the list ({@link #findKey}), so each is listed once; rebuilt from {@link #finds}. */
    private final java.util.Set<String> findKeys = new java.util.HashSet<>();
    /** #535: the structure pieces each head's piece holds (Keep structures and geodes), for the piece in {@link #keepPiece}. */
    private final java.util.Map<Integer, List<net.minecraft.world.level.levelgen.structure.BoundingBox>> keepBoxes = new java.util.HashMap<>();
    private final int[] keepPiece = {-1, -1, -1, -1, -1, -1, -1, -1};
    /** #535: the looks around for geodes and dungeons ({@link QuarryWorld#kept}), per 4 x 4 x 4 cell; cleared when big. */
    private final Map<Long, Byte> keepCache = new java.util.HashMap<>();
    /** #535: when a find was last named in chat (game time). */
    private long findAlerted = Long.MIN_VALUE;
    /** #511 follow-up, the Restore module's pass: the ground kept before mining, the piece and layer being restored (-1 and unset: not started), blocks put back and spots left open. */
    private final QuarryRestore.Records records = new QuarryRestore.Records();
    /**
     * #519: where this job made a liquid solid (packed ice, obsidian, cobblestone) and it is still there: each one no
     * liquid feeds any more is mined at the end ({@link #clearPlugs}), so only the edge seal stays.
     */
    private final it.unimi.dsi.fastutil.longs.LongOpenHashSet made = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
    /** #519: the ground the last finished Box or Lane job kept before mining, by its piece, and its area (Restore now). */
    private final QuarryRestore.Records lastGround = new QuarryRestore.Records();
    private @Nullable Spec lastSpec;
    /**
     * #594: where {@link #lastGround} was saved: the dimension and the controller's block (a copy of the block's data
     * somewhere else, by a mod that moves blocks, does not bring the ground of another place). Null: an older save.
     */
    private @Nullable String lastDim;
    private long lastAt;
    /** #594: this Restore only job's columns from the saved ground, the seed, level ground, none (the log line). */
    private final int[] onlyFrom = new int[4];
    /** #594: the Restore button's estimate for the screen (no job set), and when it was worked out. */
    private QuarryFill.@Nullable Estimate screenFill;
    private long screenFillAt = Long.MIN_VALUE;
    /** #527: the job that just finished (any kind), while the Jobs tab still shows it: the Jobs tab's Restore fills its area. */
    private @Nullable Spec doneSpec;
    /** #519: this job is Restore only; the next piece {@link #prepOnly} gives a shape; level ground (y, top block). */
    private boolean onlyJob;
    private int onlyPrep, levelY;
    private @Nullable String levelTop;
    /** #589: the seed check of the area against the undug ring round it, worked out once a job (null: not yet). */
    private dev.restjack.draconicascension.laserdrill.LaserRestore.@Nullable Verdict ringSeed;
    /** #519: Restore only pieces shaped from the saved ground, the seed, level ground (GameTests). */
    public int testOnlySaved, testOnlySeed, testOnlyLevel;
    /** The restore pass after the job: -1 not started, else the lowest piece whose ground is still kept (#593). */
    private int restoreIndex = -1, restoreMissing;
    /**
     * #593: the restore pass after the job, per head: the piece it fills (-1: none) and the layer it is at. Each head
     * fills its own piece at its own speed (and holds that piece's chunk ticket) until it is filled.
     */
    private final int[] passPiece = newHeadRestore(), passY = newPassY();
    /**
     * #595: each head that waits for dirt or stone in a fill, and the spots it waits on: it says so while its budget
     * builds up again, so the heads' waits line up whatever tick each ran out on (not saved).
     */
    private final boolean[] fillWait = new boolean[QuarryMath.HEADS[QuarryMath.CREATIVE]];
    private final int[] fillMissing = new int[QuarryMath.HEADS[QuarryMath.CREATIVE]];
    private long restorePlaced;
    /** #586: a Flatten job's columns left open as deeper than the cap ({@link QuarryFlatten#CAP}), for the end message. */
    private long flatDeep;
    /** GameTests only (#586): the Flatten fill cap on this block (-1: {@link QuarryFlatten#CAP}). */
    public int testFlatCap = -1;
    /** The copy the piece being restored is filled from (the seed's or the plain shape), worked out once a piece. */
    private dev.restjack.draconicascension.laserdrill.SeedTerrain.@Nullable Copy restoreCopy;
    private int restoreCopyPiece = -1;
    /**
     * #517 chunk by chunk: per head, the piece it fills back now that it is mined (-1: none) and the layer it is at; the
     * piece's copy is cached per head. The head keeps its piece (and the piece's chunk ticket) until it is filled.
     */
    private final int[] headRestore = newHeadRestore(), headRestoreY = new int[QuarryMath.HEADS[QuarryMath.CREATIVE]];
    private final dev.restjack.draconicascension.laserdrill.SeedTerrain.@Nullable Copy[] headCopy =
            new dev.restjack.draconicascension.laserdrill.SeedTerrain.Copy[QuarryMath.HEADS[QuarryMath.CREATIVE]];
    private final int[] headCopyPiece = newHeadRestore();
    /** #517: the storage sides ({@link QuarrySides}). {@link #sidesLegacy}: a save from before #517 with Restore fitted (see {@link #checkSides}). */
    private final QuarrySides sides = new QuarrySides();
    private boolean sidesLegacy, sidesDirty = true;
    /** #526: each head's last mined block and when (game time), what was last sent of them, when, and each head's last break effect. */
    private final long[] headAt = newFxSent(), headAtTick = newFxSent(), breakSent = newFxSent();
    /** #557: the state id of the block each head last mined (0 none), for its break effect in the heads update. */
    private final int[] headState = new int[QuarryMath.HEADS[QuarryMath.CREATIVE]];
    /** #574: each head's block is one it put back (Restore), not one it mined. */
    private final boolean[] headRestoring = new boolean[QuarryMath.HEADS[QuarryMath.CREATIVE]];
    private boolean[] restoringNow = new boolean[0];
    private long[] headsNow = new long[0];
    private long headsSent = Long.MIN_VALUE;
    /** GameTests only (#526): break effects sent, and head updates sent (to whoever was near, maybe nobody). */
    public int testBreakFx, testHeadsSent;
    /** #527 redesign: when each head last sent the fill's beam and sound (game time). */
    private final long[] fillFxSent = newFxSent();
    /** #514: the parts' formed look (block states only). */
    private final QuarryLook look = new QuarryLook();
    /** Part 5: the alert state (not saved); a GameTest may put in one with shorter times. */
    public QuarryInfo.Tracker alerts = new QuarryInfo.Tracker();

    /** GameTests only: this block's own numbers, never saved, so no test changes the shared config (#484). */
    public @Nullable QuarryMath.Tuning testTuning;
    /** GameTests only: the feature switch for this block (null: the config's). */
    public @Nullable Boolean testFeature;
    /** GameTests only: every block mined, in order (null: not kept). */
    public @Nullable List<BlockPos> testLog;
    /** GameTests only: ore flash and finish events sent (to whoever was near, maybe nobody), and ores mined. */
    public int testOreFx, testFinishFx, testOres;
    /** GameTests only: module costs for this block (null: the config's); liquids cleared, of them sent to a tank; drops voided. */
    public @Nullable QuarryModules.Costs testCosts;
    public int testVoided, testTanked, testFiltered;
    /** GameTests only (#576): liquid sources sent to the Rift Output's Rift Tank channel. */
    public int testRiftTanked;
    /** GameTests only (#588): loose items picked up from the pieces worked on. */
    public int testPickedUp;
    /** GameTests only (#589): the last seed check against the ring round the area. */
    public dev.restjack.draconicascension.laserdrill.LaserRestore.@Nullable Verdict testRingSeed;
    /** GameTests only (#577): water sources put back by Restore, and of them edge seals turned back into water. */
    public int testWaterPut, testSealsJoined;
    /** GameTests only (part 4b): module effects for this block (null: the config's); pieces scanned, edge blocks kept, ore drops smelted, lava pumped, stone put back, torches set, Ward links, items sent by Rift Output. */
    public QuarryModules.@Nullable Effects testEffects;
    public int testScanned, testEdgeKept, testSmelted, testLava, testCleanCut, testTorches, testWardLinked, testRiftSent;
    /** GameTests only (#516): liquid blocks made solid (frozen, turned to obsidian or cobblestone), waterlogged blocks drained, edge spots sealed. */
    public int testSolid, testDrained, testSealed;
    /** #635 GameTests: pieces whose needs were read from the ground (not from the cache). */
    public int testNeedScans;
    /** #519: plugs mined at the end, plugs kept as the edge seal (GameTests). */
    public int testPlugsMined, testPlugsKept;
    /** GameTests only (part 5): the alerts sent, in order (null: not kept). Kept whether or not the owner is online. */
    public @Nullable List<QuarryInfo.Cause> testAlerts;
    /** GameTests only (#535): finds named in chat (counted while {@link #testAlerts} is kept). */
    public int testFinds;
    /** GameTests only (#511 follow-up): where the seed copies come from (null: the level's own); pieces filled from the seed copy and from the plain shape. */
    public dev.restjack.draconicascension.laserdrill.SeedTerrain.@Nullable Source testSource;
    public int testRestoreSeed, testRestoreShape;
    /** GameTests only (#517): items the pass took from the held items and the storage; #527: beams and sounds sent for blocks put back. */
    public int testFromStorage, testFillFx;
    /** GameTests only (#527): pieces filled with Fill with Dirt and stone (solid); the Restore button's cost asks. */
    public int testFillSolid, testFillAsks;
    /** GameTests only (#517): pieces each head filled back chunk by chunk. */
    public final int[] testPiecesRestored = new int[QuarryMath.HEADS[QuarryMath.CREATIVE]];

    /** Part 3: the client's frame animation gets the events here (set by {@code QuarryClient}; nothing on a server). */
    public interface FxHook {
        FxHook NONE = new FxHook() {};

        default void tick(QuarryTile t) {}

        default void ore(QuarryTile t, BlockPos at) {}

        default void finish(QuarryTile t) {}

        /** #527 redesign: a block was put back at {@code at}: the head's beam on it. */
        default void place(QuarryTile t, BlockPos at) {}

        /** #526: the block each head mines now ({@link QuarryFrame#NO_HEAD}: none), built-in head first. */
        default void heads(QuarryTile t, long[] at) {}

        /** #574: which heads put land back now (teal), built-in head first; sent with {@link #heads}. */
        default void restoring(QuarryTile t, boolean[] restoring) {}

        /** #526: a head mined {@code state} at {@code at}: its break effect and sound (at most one a head every {@link QuarryFrame#BREAK_GAP} ticks). */
        default void broke(QuarryTile t, BlockPos at, BlockState state) {}

        /** #578: the player used this unformed controller (or a part of it): the build helper's outline shows. */
        default void ghost(QuarryTile t) {}
    }

    public static FxHook clientFx = FxHook.NONE;

    public QuarryTile(BlockPos pos, BlockState state) {
        super(Quarries.TILE.get(), pos, state);
        tier = state.getBlock() instanceof QuarryControllerBlock b ? b.tier : QuarryMath.DRAKE;
        QuarryMath.Tuning u = tuning();
        energy = new OPStorage(this, QuarryMath.buffer(u, tier), QuarryMath.input(u, tier), 0);
        capManager.setManaged("energy", CapabilityOP.OP, energy).saveTile().syncContainer();
        serverPacket(PKT_START, (in, p) -> start(p));
        serverPacket(PKT_STOP, (in, p) -> stop(p));
        serverPacket(PKT_CLEAR, (in, p) -> clear(p));
        serverPacket(PKT_SETUP, (in, p) -> setup(p, QuarrySpecs.load(in.readCompoundNBT())));
        serverPacket(PKT_QUEUE_ADD, (in, p) -> queueAdd(p));
        serverPacket(PKT_QUEUE_REMOVE, (in, p) -> queueRemove(p, in.readInt()));
        serverPacket(PKT_QUEUE_MOVE, (in, p) -> queueMove(p, in.readInt(), in.readInt()));
        serverPacket(PKT_MOD_TAKE, (in, p) -> takeModule(p, in.readInt()));
        serverPacket(PKT_MOD_SWITCH, (in, p) -> {
            QuarryModules.Kind k = QuarryModules.Kind.ofKey(in.readString());
            boolean on = in.readBoolean();
            if (k != null) switchModule(p, k, on);
        });
        serverPacket(PKT_FILTER_COPY, (in, p) -> copyFilter(p));
        serverPacket(PKT_TRASH, (in, p) -> setTrash(p, in.readBoolean())); // #580
        serverPacket(PKT_XP_TAKE, (in, p) -> takeXp(p, in.readInt())); // #581
        serverPacket(PKT_ALERTS, (in, p) -> setAlerts(p, in.readByte()));
        serverPacket(PKT_INFO, (in, p) -> setInfo(p, in.readByte(), in.readBoolean()));
        serverPacket(PKT_REDSTONE, (in, p) -> stepRedstone(p, in.readInt()));
        serverPacket(PKT_RESTORE_SET, (in, p) -> setRestore(p, restoreOf(in.readCompoundNBT())));
        serverPacket(PKT_SIDE, (in, p) -> stepSide(p, in.readInt(), in.readInt()));
        serverPacket(PKT_FILL, (in, p) -> fillArea(p));
        serverPacket(PKT_QUEUE_EDIT, (in, p) -> queueEdit(p, in.readInt())); // #534
        serverPacket(PKT_START_QUEUE, (in, p) -> startQueued(p));
        serverPacket(PKT_MARK, (in, p) -> markWithDrill(p));
        serverPacket(PKT_VOLUME, (in, p) -> stepVolume(p, in.readInt()));
        serverPacket(PKT_HEADS, (in, p) -> setHeads(p, in.readInt())); // #554
        serverPacket(PKT_ACCESS, (in, p) -> setAccess(p, in.readByte())); // #584
        serverPacket(PKT_THROTTLE, (in, p) -> setAutoThrottle(p, in.readBoolean())); // #520 option 5
        serverPacket(PKT_POWER_CAP, (in, p) -> setPowerCap(p, in.readLong())); // #520 option 6
        serverPacket(PKT_COMPARATOR, (in, p) -> setComparatorMode(p, in.readByte())); // #520 option 8
        mods.set(modsDefault());
        setClientSidePacketHandler(PKT_FX_ORE, in -> clientFx.ore(this, BlockPos.of(in.readLong())));
        setClientSidePacketHandler(PKT_FX_FINISH, in -> clientFx.finish(this));
        setClientSidePacketHandler(PKT_FX_PLACE, in -> clientFx.place(this, BlockPos.of(in.readLong())));
        setClientSidePacketHandler(PKT_FX_HEADS, in -> { // #526
            int n = Math.min(in.readByte(), QuarryMath.HEADS[QuarryMath.CREATIVE]);
            long[] at = new long[Math.max(0, n)];
            int[] broke = new int[at.length];
            boolean[] rest = new boolean[at.length];
            for (int k = 0; k < at.length; k++) {
                at[k] = in.readLong();
                broke[k] = in.readInt();
                rest[k] = in.readBoolean();
            }
            clientFx.heads(this, at);
            clientFx.restoring(this, rest);
            for (int k = 0; k < at.length; k++) // #557: the break effect on the block the beams now aim at
                if (broke[k] != 0 && at[k] != QuarryFrame.NO_HEAD) clientFx.broke(this, BlockPos.of(at[k]), Block.stateById(broke[k]));
        });
        setClientSidePacketHandler(PKT_FX_BREAK, in -> clientFx.broke(this, BlockPos.of(in.readLong()), Block.stateById(in.readInt())));
        setClientSidePacketHandler(PKT_STATUS, in -> { // #540: a refusal for this player only
            Component c = in.readTextComponent();
            boolean good = in.readBoolean();
            status.set(c);
            statusOk.set(good);
            statusSeq.set(statusSeq.get() + 1);
        });
        dev.restjack.draconicascension.GameTickIO.install(energy); // #587: measured by game tick, so a Chrono speed-up shows
    }

    /**
     * #540: a server packet's handler; while it runs, a refusal ({@link #reply}) goes to the player who sent it only, not
     * to the status line every open screen shares.
     */
    private void serverPacket(int id, java.util.function.BiConsumer<codechicken.lib.data.MCDataInput, ServerPlayer> h) {
        setServerSidePacketHandler(id, (in, p) -> {
            ServerPlayer was = replyTo;
            replyTo = p;
            try {
                h.accept(in, p);
            } finally {
                replyTo = was;
            }
        });
    }

    /** #540: the player whose packet is being handled (refusals go to them only); null otherwise. */
    private @Nullable ServerPlayer replyTo;

    public int tier() {
        return tier;
    }

    public QuarryMath.Tuning tuning() {
        return testTuning != null ? testTuning : QuarryConfig.tuning();
    }

    public boolean featureOn() {
        return testFeature != null ? testFeature : QuarryConfig.featureOn();
    }

    public State stateNow() {
        return State.of(state.get());
    }

    public boolean isFormed() {
        return formed.get();
    }

    /** GameTests only (#540): holds {@code stack} as if it had found no room. */
    void testHold(ItemStack stack) {
        pending.add(stack.copy());
        held.set(pending.stream().mapToInt(ItemStack::getCount).sum());
    }

    /** The items it holds for want of room (a copy). */
    public List<ItemStack> pending() {
        return pending.stream().map(ItemStack::copy).toList();
    }

    /** The running job's lane, or null. */
    public @Nullable QuarryMath.Lane lane() {
        return lane;
    }

    /** OP of one block in the chunk being mined, with the active modules (0 for Creative or when no job). */
    public long costPerBlock() {
        Plan pl = plan();
        if (pl == null || cursor.index >= pl.total()) return 0;
        Part part = pl.part(cursor.index);
        return QuarryModules.withPercent(QuarryMath.cost(tuning(), tier, distance(part)), modulePercent());
    }

    /**
     * #631, #633: OP a block of what the heads do now. A head in the restore pass, in a Restore fill, or filling its piece
     * back as it digs pays the fill cost ({@code moduleCost.restore} percent of a mined block); a head that mines pays
     * the mining cost with the active modules. The mean over the heads at work; 0 with no job.
     */
    public long workCost() {
        Plan pl = plan();
        if (pl == null) return 0;
        QuarryMath.Tuning u = tuning();
        int n = pl.total(), count = 0;
        long sum = 0;
        if (allDone(pl)) { // the restore pass after the job, or a Restore fill
            for (int h = 0; h < Math.min(heads(), passPiece.length); h++) {
                int i = passPiece[h];
                if (i < 0 || i >= n) continue;
                sum += fillCost(u, pl.part(i));
                count++;
            }
            if (count > 0) return sum / count;
            for (int i = Math.max(0, restoreIndex); i < n; i++) // between pieces, or before the pass: the next piece it fills
                if (records.has(i)) return fillCost(u, pl.part(i));
            return 0;
        }
        int percent = modulePercent();
        for (int h = 0; h < heads(); h++) {
            QuarryMath.Cursor c = head(h);
            if (c.index < 0 || c.index >= n) continue;
            int r = h < headRestore.length ? headRestore[h] : -1;
            sum += r >= 0 && r < n ? fillCost(u, pl.part(r)) // As it digs: this head fills its piece back
                    : QuarryModules.withPercent(QuarryMath.cost(u, tier, distance(pl.part(c.index))), percent);
            count++;
        }
        return count == 0 ? 0 : sum / count;
    }

    /** #587: the speed a Chrono Crystal (or burst) runs it at (1: none), checked once a second; the screen's card says it. */
    public final ManagedByte chronoX = register(new ManagedByte("chrono_x", (byte) 1, DataFlags.SYNC_CONTAINER));

    /** #587: the Chrono tag, once a second (only on a change it syncs). */
    private void chronoTick(ServerLevel sl) {
        if (Math.floorMod(sl.getGameTime() + worldPosition.asLong(), 20) != 0) return;
        int x = Math.min(127, dev.restjack.draconicascension.chrono.ChronoSpeed.at(sl, worldPosition));
        if (chronoX.get() != x) chronoX.set((byte) x);
    }

    /**
     * #519: the live draw, OP a tick: what left the energy store, averaged over the last second (the store's I/O tracker,
     * synced to an open screen with the store). The energy bar's tooltip, the Jobs tab and the status line show it.
     */
    public long drawNow() {
        var io = energy.getIOInfo();
        return io == null ? 0 : Math.max(0, io.currentOutput());
    }

    /** #519: the OP that came in a tick, averaged over the last second (as {@link #drawNow}). */
    public long inputNow() {
        var io = energy.getIOInfo();
        return io == null ? 0 : Math.max(0, io.currentInput());
    }

    // ------------------------------------------------------------------ part 4a: modules

    public QuarryModules.Costs moduleCosts() {
        return testCosts != null ? testCosts : QuarryConfig.moduleCosts();
    }

    /** Part 4b: the module effects (server config {@code [crystalQuarry.moduleEffect]}, or a GameTest's). */
    public QuarryModules.Effects effects() {
        return testEffects != null ? testEffects : QuarryConfig.moduleEffects();
    }

    /** GameTests only (#572): this quarry's extra-head percent instead of the config's; -1: the config's. */
    public int testExtraHeadPercent = -1;

    /** #572: how much each head past the first adds, in percent of one head's speed (config {@code extraHeadPercent}). */
    public int extraHeadPercent() {
        return testExtraHeadPercent >= 0 ? testExtraHeadPercent : QuarryConfig.extraHeadPercent();
    }

    /** What a new controller of this tier has: nothing; Creative: every built-in module switched off. */
    private CompoundTag modsDefault() {
        CompoundTag t = new CompoundTag();
        if (QuarryModules.builtIn(tier)) t.put("off", strings(QuarryModules.keys(QuarryModules.creativeDefaultOff())));
        return t;
    }

    private static ListTag strings(List<String> list) {
        ListTag l = new ListTag();
        for (String s : list) l.add(net.minecraft.nbt.StringTag.valueOf(s));
        return l;
    }

    private static List<String> strings(CompoundTag t, String key) {
        List<String> out = new ArrayList<>();
        for (Tag e : t.getList(key).orElseGet(ListTag::new)) e.asString().ifPresent(out::add);
        return out;
    }

    private @Nullable CompoundTag modsFrom;
    private List<ItemStack> modItems = List.of();
    private List<QuarryModules.Fit> modFits = List.of();
    private java.util.Set<QuarryModules.Kind> modOff = java.util.Set.of();
    private dev.restjack.draconicascension.laserdrill.LaserFilter.Filter modFilter = dev.restjack.draconicascension.laserdrill.LaserFilter.Filter.DEFAULT;

    /** Reads {@link #mods} once per change. */
    private void readMods() {
        CompoundTag now = mods.get();
        if (now == modsFrom) return;
        List<ItemStack> items = new ArrayList<>();
        List<QuarryModules.Fit> fits = new ArrayList<>();
        for (String id : strings(now, "items")) {
            var rid = net.minecraft.resources.Identifier.tryParse(id);
            var item = rid == null ? null : BuiltInRegistries.ITEM.getOptional(rid).orElse(null);
            if (item == null) continue;
            ItemStack st = new ItemStack(item);
            QuarryModules.Fit f = fitOf(st);
            if (f == null) continue;
            items.add(st);
            fits.add(f);
        }
        modItems = List.copyOf(items);
        modFits = List.copyOf(fits);
        modOff = QuarryModules.kinds(strings(now, "off"));
        modFilter = now.get("filter") instanceof Tag ft
                ? dev.restjack.draconicascension.laserdrill.LaserFilters.CODEC.parse(NbtOps.INSTANCE, ft).result()
                .orElse(dev.restjack.draconicascension.laserdrill.LaserFilter.Filter.DEFAULT)
                : dev.restjack.draconicascension.laserdrill.LaserFilter.Filter.DEFAULT;
        modsFrom = now;
    }

    private void writeMods(List<ItemStack> items, java.util.Set<QuarryModules.Kind> off, dev.restjack.draconicascension.laserdrill.LaserFilter.Filter filter) {
        writeMods(items, off, filter, riftLink());
    }

    /** {@code rift}: the Rift Output's channel ({id, name}; null: none). */
    private void writeMods(List<ItemStack> items, java.util.Set<QuarryModules.Kind> off, dev.restjack.draconicascension.laserdrill.LaserFilter.Filter filter,
                           @Nullable CompoundTag rift) {
        CompoundTag t = new CompoundTag();
        if (rift != null && !rift.isEmpty()) t.put("rift", rift.copy());
        List<String> ids = new ArrayList<>();
        for (ItemStack s : items) ids.add(BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
        if (!ids.isEmpty()) t.put("items", strings(ids));
        if (!off.isEmpty()) t.put("off", strings(QuarryModules.keys(off)));
        if (!filter.equals(dev.restjack.draconicascension.laserdrill.LaserFilter.Filter.DEFAULT))
            dev.restjack.draconicascension.laserdrill.LaserFilters.CODEC.encodeStart(NbtOps.INSTANCE, filter).result().ifPresent(f -> t.put("filter", f));
        if (mods.get().getBooleanOr("trash", false)) t.putBoolean("trash", true); // #580: the Trash switch stays
        mods.set(t);
        keepHeads();
        setChanged();
    }

    /** #554: the Heads setting kept sensible for the modules now (at or over the new most: all of them). */
    private void keepHeads() {
        dev.restjack.draconicascension.ManagedBytes.set(headsSet, QuarryHeads.keep(headsSet.get(), maxHeads()));
    }

    /**
     * The module kind and level of an item, or null when the quarry doesn't take it: any of the Laser Drill's modules
     * listed in {@link QuarryModules.Kind}, or one of the quarry's own ({@link QuarryModuleItem}, part 4b).
     */
    public static QuarryModules.@Nullable Fit fitOf(ItemStack stack) {
        if (stack.getItem() instanceof QuarryModuleItem q) return new QuarryModules.Fit(q.kind, 1);
        if (!(stack.getItem() instanceof com.brandon3055.draconicevolution.api.modules.items.ModuleItem<?> mi)) return null;
        var m = mi.getModule();
        QuarryModules.Kind k = QuarryModules.Kind.ofType(m.getType().getName());
        if (k == null || k.own()) return null;
        int level = m.getData() instanceof dev.restjack.draconicascension.laserdrill.LaserModules.FortuneData f ? f.level() : 1;
        return new QuarryModules.Fit(k, level);
    }

    /** The module items in the slots (copies), first slot first. */
    public List<ItemStack> moduleItems() {
        readMods();
        return modItems.stream().map(ItemStack::copy).toList();
    }

    /** The fitted modules (none on Creative, whose are built in). */
    public List<QuarryModules.Fit> fitted() {
        readMods();
        return modFits;
    }

    /** The kinds switched off. */
    public java.util.Set<QuarryModules.Kind> modulesOff() {
        readMods();
        return modOff;
    }

    /** The Filter module's rules (copied from a Laser Drill). */
    public dev.restjack.draconicascension.laserdrill.LaserFilter.Filter filterRules() {
        readMods();
        return modFilter;
    }

    /** Part 4b: the Rift Output's linked Vault channel {id, name}, or null when it has none. */
    public @Nullable CompoundTag riftLink() {
        CompoundTag r = mods.get().getCompound("rift").orElse(null);
        return r == null || r.isEmpty() ? null : r;
    }

    /** What it uses now (#554: only the Extra Heads the Heads setting uses). */
    public QuarryModules.Active activeModules() {
        readMods();
        int hs = headsSet.get();
        boolean xp = xpOn();
        if (activeCache == null || activeFrom != modsFrom || activeHeadsSet != hs || activeXpOn != xp) { // worked out once per change (asked for every block)
            switchedCache = QuarryModules.active(modFits, modOff, tier);
            activeCache = QuarryHeads.limit(switchedCache, QuarryHeads.use(hs, QuarryHeads.max(switchedCache, tier)));
            if (!xp) activeCache = QuarryModules.without(activeCache, QuarryModules.Kind.XP_COLLECTOR); // #599: XP off here: no work, no cost
            activeFrom = modsFrom;
            activeHeadsSet = hs;
            activeXpOn = xp;
        }
        return activeCache;
    }

    /** #554: the modules fitted and switched on, every Extra Head counted (the Modules page's switches, the most heads). */
    public QuarryModules.Active switchedModules() {
        activeModules();
        return switchedCache;
    }

    /** #554: the most heads it may use now: the built-in one and each Extra Head fitted and on, the tier's most at most. */
    public int maxHeads() {
        return QuarryHeads.max(switchedModules(), tier);
    }

    private QuarryModules.@Nullable Active activeCache;
    private QuarryModules.Active switchedCache = QuarryModules.Active.NONE;
    private @Nullable CompoundTag activeFrom;
    private int activeHeadsSet;
    private boolean activeXpOn;

    /** Percent the active modules add to a block's cost. */
    public int modulePercent() {
        return QuarryModules.percent(moduleCosts(), activeModules());
    }

    /** Server: puts one of {@code stack} in a slot (taken from the stack). Null when it went in, else the refusal's key. */
    public @Nullable String insertModule(@Nullable ServerPlayer p, ItemStack stack) {
        if (p != null && !mayEdit(p)) return reply("locked");
        QuarryModules.Fit f = fitOf(stack);
        if (f == null) return reply("module.not_module");
        CompoundTag link = QuarryModuleItem.link(stack);
        // part 4b: a linked Rift Output on a quarry that has one (or Creative's built-in one) only passes on its channel
        if (f.kind() == QuarryModules.Kind.RIFT_OUTPUT && link != null
                && (QuarryModules.builtIn(tier) || QuarryModules.count(fitted(), f.kind()) > 0)) {
            writeMods(moduleItems(), modulesOff(), filterRules(), QuarryModuleItem.merge(riftLink(), link)); // #576: each link it has
            return ok("module.rift_linked", QuarryModuleItem.linkName(link));
        }
        String no = QuarryModules.refusal(fitted(), f.kind(), tier);
        if ("retired".equals(no)) return reply("module.retired." + f.kind().key, stack.getHoverName()); // #530
        if ("tier".equals(no)) return reply("module.tier", stack.getHoverName(),
                Component.translatable("tooltip.draconicascension.quarry.tier." + QuarryMath.TIER_NAMES[f.kind().minTier]));
        if ("stack_full".equals(no)) return reply("module.stack_full", stack.getHoverName(), f.kind().stackLimit(tier));
        if (no != null) return reply("module." + no, stack.getHoverName(), QuarryModules.slots(tier));
        List<ItemStack> items = new ArrayList<>(moduleItems());
        items.add(stack.copyWithCount(1));
        writeMods(items, modulesOff(), filterRules(), f.kind() == QuarryModules.Kind.RIFT_OUTPUT && link != null ? link : riftLink());
        Component name = stack.getHoverName();
        stack.shrink(1);
        return ok("module.in", name, items.size(), QuarryModules.slots(tier));
    }

    /** Server: takes the module in slot {@code i} out into the player's inventory (at their feet when it is full). */
    public @Nullable String takeModule(@Nullable ServerPlayer p, int i) {
        if (p != null && !mayEdit(p)) return reply("locked");
        List<ItemStack> items = new ArrayList<>(moduleItems());
        if (i < 0 || i >= items.size()) return reply("module.none");
        ItemStack out = items.remove(i);
        CompoundTag rift = riftLink();
        boolean lastRift = fitOf(out) != null && fitOf(out).kind() == QuarryModules.Kind.RIFT_OUTPUT && !QuarryModules.builtIn(tier)
                && items.stream().noneMatch(s -> fitOf(s) != null && fitOf(s).kind() == QuarryModules.Kind.RIFT_OUTPUT);
        if (lastRift && rift != null) QuarryModuleItem.setLink(out, rift); // the channel goes out with the module
        writeMods(items, modulesOff(), filterRules(), lastRift ? null : rift);
        if (p != null && !p.getInventory().add(out.copy())) p.drop(out.copy(), false);
        return ok("module.out", out.getHoverName());
    }

    /** Server: switches a kind on or off (a fitted one, or a Creative built-in one). On Creative, Fortune on turns Silk Touch off and back. */
    public @Nullable String switchModule(@Nullable ServerPlayer p, QuarryModules.Kind k, boolean on) {
        if (p != null && !mayEdit(p)) return reply("locked");
        List<QuarryModules.Fit> present = QuarryModules.present(fitted(), tier);
        if (present.stream().noneMatch(f -> f.kind() == k)) return reply("module.none");
        boolean both = present.stream().anyMatch(f -> f.kind() == QuarryModules.Kind.FORTUNE) && present.stream().anyMatch(f -> f.kind() == QuarryModules.Kind.SILK);
        writeMods(moduleItems(), QuarryModules.switched(modulesOff(), k, on, both), filterRules());
        return ok(on ? "module.on" : "module.off", Component.translatable("screen.draconicascension.quarry.module." + k.key));
    }

    /** #580: the Filter's Trash switch is on (it works only while the Filter module is on). */
    public boolean trashOn() {
        return mods.get().getBooleanOr("trash", false);
    }

    /** #580, server (GameTests too): switches the Filter's Trash on or off. */
    public @Nullable String setTrash(@Nullable ServerPlayer p, boolean on) {
        if (p != null && !mayEdit(p)) return reply("locked");
        CompoundTag t = mods.get().copy();
        if (on) t.putBoolean("trash", true);
        else t.remove("trash");
        mods.set(t);
        setChanged();
        return ok(on ? "module.trash_on" : "module.trash_off");
    }

    public void requestTrash(boolean on) {
        sendPacketToServer(out -> out.writeBoolean(on), PKT_TRASH);
    }

    /**
     * #580: the Filter destroys {@code d}: a Void box names it, or no box names it and Trash takes it ({@link QuarryTrash};
     * never dirt or stone while Restore is on). {@code rules}: null without the Filter on. Counts it as trashed.
     */
    private boolean filterVoids(dev.restjack.draconicascension.laserdrill.LaserFilter.@Nullable Filter rules, QuarryModules.Active m, ItemStack d) {
        if (rules == null || d.isEmpty()) return false;
        int t = Math.min(tier, QuarryMath.CHAOTIC);
        boolean out = dev.restjack.draconicascension.laserdrill.LaserFilters.decide(rules, t, d) == dev.restjack.draconicascension.laserdrill.LaserFilter.VOID;
        if (!out && trashOn()) {
            int slots = dev.restjack.draconicascension.laserdrill.LaserFilter.slots(t);
            boolean named = false;
            for (var r : rules.rules()) named |= r.slot() < slots && dev.restjack.draconicascension.laserdrill.LaserFilters.matches(r, d);
            out = !named && QuarryTrash.trashes(BuiltInRegistries.ITEM.getKey(d.getItem()).toString(), m.restore());
        }
        if (out) trashed.set(trashed.get() + d.getCount());
        return out;
    }

    /** Server: copies the filter of the Laser Drill in the player's main hand (its Keep / Void / Chest boxes). */
    public @Nullable String copyFilter(@Nullable ServerPlayer p) {
        if (p == null) return reply("module.filter_no_drill");
        ItemStack drill = p.getMainHandItem();
        if (!(drill.getItem() instanceof dev.restjack.draconicascension.laserdrill.LaserDrillItem)) return reply("module.filter_no_drill");
        return useFilter(p, dev.restjack.draconicascension.laserdrill.LaserFilters.filter(drill));
    }

    /** Server (GameTests too): uses these Filter rules. */
    public @Nullable String useFilter(@Nullable ServerPlayer p, dev.restjack.draconicascension.laserdrill.LaserFilter.Filter f) {
        if (p != null && !mayEdit(p)) return reply("locked");
        writeMods(moduleItems(), modulesOff(), f.withOn(true));
        return ok("module.filter_copied", f.rules().size());
    }

    /**
     * A loaded controller holds modules its tier can't (more than its slots, below a kind's tier, over a stack limit; a
     * Creative one: any; #530: a retired kind): those go to the held items, never lost.
     */
    private void overflowModules() {
        List<ItemStack> items = new ArrayList<>(moduleItems());
        if (items.isEmpty()) return;
        boolean[] keep = QuarryModules.keep(fitted(), tier);
        if (QuarryModules.builtIn(tier)) Arrays.fill(keep, false);
        List<ItemStack> kept = new ArrayList<>(), out = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) (keep[i] ? kept : out).add(items.get(i).copy());
        if (out.isEmpty()) return;
        // #540: the last Rift Output moved out takes the channel with it (as taking it out does); Creative keeps it built in
        CompoundTag rift = riftLink();
        boolean riftOut = rift != null && !QuarryModules.builtIn(tier) && kept.stream().noneMatch(QuarryTile::isRiftOutput);
        boolean linked = false;
        for (ItemStack st : out) {
            if (riftOut && !linked && isRiftOutput(st)) {
                QuarryModuleItem.setLink(st, rift);
                linked = true;
            }
            pending.add(st);
        }
        writeMods(kept, modulesOff(), filterRules(), riftOut && linked ? null : rift);
        held.set(pending.stream().mapToInt(ItemStack::getCount).sum());
    }

    private static boolean isRiftOutput(ItemStack st) {
        QuarryModules.Fit f = fitOf(st);
        return f != null && f.kind() == QuarryModules.Kind.RIFT_OUTPUT;
    }

    public void requestTakeModule(int i) {
        sendPacketToServer(out -> out.writeInt(i), PKT_MOD_TAKE);
    }

    public void requestSwitchModule(QuarryModules.Kind k, boolean on) {
        sendPacketToServer(out -> out.writeString(k.key).writeBoolean(on), PKT_MOD_SWITCH);
    }

    public void requestCopyFilter() {
        sendPacketToServer(out -> {}, PKT_FILTER_COPY);
    }

    /** Chunks from the controller's chunk to a piece's chunk. */
    private int distance(Part part) {
        return QuarryMath.distance(part.cx() - (worldPosition.getX() >> 4), part.cz() - (worldPosition.getZ() >> 4));
    }

    /** The setup the screen shows: Lane, Box and Tunnel settings and the mode picked. */
    public Spec setup() {
        return new Spec(mode.get(), dir.get(), length.get(), floor.get(), side.get(), bx.get(), by.get(), bz.get(),
                bw.get(), bh.get(), bl.get(), tsize.get(), tlength.get(), ty.get(), lights.get(), after.get(), tmark.get(), tx.get(), tz.get(),
                drainOnly.get());
    }

    private void apply(Spec s) {
        mode.set((byte) s.mode());
        dir.set((byte) s.dir());
        length.set(s.length());
        floor.set(s.floor());
        side.set((byte) s.side());
        bx.set(s.bx());
        by.set(s.by());
        bz.set(s.bz());
        bw.set(s.bw());
        bh.set(s.bh());
        bl.set(s.bl());
        tsize.set((byte) s.tsize());
        tlength.set(s.tlength());
        ty.set(s.ty());
        lights.set(s.lights());
        after.set(s.after()); // #537
        tmark.set(s.tmark());
        tx.set(s.tx());
        tz.set(s.tz());
        drainOnly.set(s.drain()); // #540
    }

    /** The plan a setup makes here (null without a level). */
    public @Nullable Plan planOf(Spec s) {
        int minY = level == null ? -64 : level.getMinY(), maxY = level == null ? 319 : level.getMaxY(); // no level: the screen export
        return QuarryMath.plan(s, tuning(), tier, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), minY, maxY);
    }

    /** The running job's plan, or null. */
    public @Nullable Plan plan() {
        if (plan != null || job == null || level == null) return plan;
        if (job.mode() == QuarryMath.LANE && lane != null) plan = new QuarryMath.LanePlan(lane, originX, originZ, floorY, level.getMaxY());
        else plan = planOf(job);
        if (plan != null) {
            total.set(plan.total());
            if (mapCx == null || mapCx.length != plan.total()) { // after a load: the saved map, or one worked out from the cursor
                loadMap(savedMap == null ? new CompoundTag() : savedMap, plan, cursor.index);
                savedMap = null;
            }
        }
        return plan;
    }

    /** The running job's setup, or null. */
    public @Nullable Spec job() {
        return job;
    }

    /** The jobs waiting in the queue, first to start first (client and server). */
    public List<Spec> queued() {
        CompoundTag now = queue.get();
        if (now != queuedFrom) { // read once per change (the screen asks many times a frame)
            List<Spec> out = new ArrayList<>();
            for (Tag e : now.getList("jobs").orElseGet(ListTag::new)) if (e instanceof CompoundTag c) out.add(QuarrySpecs.load(c));
            queuedCache = List.copyOf(out);
            queuedFrom = now;
        }
        return new ArrayList<>(queuedCache);
    }

    private @Nullable CompoundTag queuedFrom;
    private List<Spec> queuedCache = List.of();

    private void setQueue(List<Spec> jobs) {
        CompoundTag t = new CompoundTag();
        ListTag list = new ListTag();
        for (Spec s : jobs) list.add(QuarrySpecs.save(s));
        if (!list.isEmpty()) t.put("jobs", list);
        queue.set(t);
        setChanged();
    }

    // ------------------------------------------------------------------ the multiblock

    /** True when the eight casings and the crystal are in place. Null when a part's chunk is not loaded (no change). */
    private @Nullable Boolean structure() {
        if (level == null) return null;
        BlockPos up = worldPosition.above();
        if (!level.isLoaded(up)) return null;
        boolean ok = level.getBlockState(up).is(Quarries.CRYSTAL.get());
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos p = worldPosition.offset(dx, 0, dz);
                if (!level.isLoaded(p)) return null;
                ok &= level.getBlockState(p).is(Quarries.CASING.get());
            }
        return ok;
    }

    /**
     * #511 build hint: what is missing, in plain words ("Needs 8 Quarry Casings around the controller on the same level
     * (5 of 8 placed) and the Quarry Crystal on top (missing)."). Shown when the controller (or a part) is used unformed.
     */
    public Component buildHint() {
        int casings = 0;
        if (level != null)
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    if ((dx != 0 || dz != 0) && level.getBlockState(worldPosition.offset(dx, 0, dz)).is(Quarries.CASING.get())) casings++;
        boolean crystal = level != null && level.getBlockState(worldPosition.above()).is(Quarries.CRYSTAL.get());
        return Component.translatable("msg.draconicascension.quarry.build_hint", casings,
                Component.translatable("msg.draconicascension.quarry.build_hint." + (crystal ? "placed" : "missing")));
    }

    /** Looks at the multiblock: forms (particles and a sound) or unforms (the job pauses, nothing is lost). */
    public void checkFormed() {
        if (!(level instanceof ServerLevel sl)) return;
        Boolean now = structure();
        if (now == null || now == formed.get()) return;
        formed.set(now);
        outputs = null;
        setChanged();
        // #540: the casings and the crystal give power capabilities only while formed: a cable that looked before must look again
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) sl.invalidateCapabilities(worldPosition.offset(dx, 0, dz));
        sl.invalidateCapabilities(worldPosition.above());
        BlockState s = getBlockState();
        if (s.hasProperty(QuarryControllerBlock.FORMED) && s.getValue(QuarryControllerBlock.FORMED) != now)
            sl.setBlockAndUpdate(worldPosition, s.setValue(QuarryControllerBlock.FORMED, now));
        look.formed(sl, worldPosition, now); // #514: the casings' ring and the crystal light up or go dark
        readSignal(); // #515: a casing's signal counts only while it is part of the quarry
        comparatorsTold(sl); // #636: a casing reads the controller only while formed
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 1.5, z = worldPosition.getZ() + 0.5;
        if (now) {
            sl.sendParticles(ParticleTypes.END_ROD, x, y, z, 40, 1.2, 0.6, 1.2, 0.02);
            sl.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, volume(0.8F), 1.2F);
        } else {
            sl.sendParticles(ParticleTypes.SMOKE, x, y, z, 20, 1.0, 0.4, 1.0, 0.01);
            sl.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, volume(0.8F), 1.0F);
        }
    }

    /** #530: a sound's volume at the Sound volume setting ({@link #volume}). */
    public float volume(float v) {
        return QuarryVolume.scale(v, volume.get());
    }

    /** Server: #530, steps the Sound volume ({@code steps} 1: quieter, -1: louder, wrapping round). */
    public @Nullable String stepVolume(@Nullable ServerPlayer p, int steps) {
        if (p != null && !mayEdit(p)) return reply("locked");
        int v = QuarryVolume.step(volume.get(), steps);
        dev.restjack.draconicascension.ManagedBytes.set(volume, v);
        setChanged();
        return ok("volume", v);
    }

    public void requestVolume(int steps) {
        sendPacketToServer(out -> out.writeInt(steps), PKT_VOLUME);
    }

    /** Server: #554, the Heads setting: use {@code want} heads (clamped to 1 .. {@link #maxHeads}; the most saves as all). */
    public @Nullable String setHeads(@Nullable ServerPlayer p, int want) {
        if (p != null && !mayEdit(p)) return reply("locked");
        int max = maxHeads();
        dev.restjack.draconicascension.ManagedBytes.set(headsSet, QuarryHeads.store(want, max));
        setChanged();
        return ok("heads", activeHeads(), max);
    }

    public void requestHeads(int want) {
        sendPacketToServer(out -> out.writeInt(want), PKT_HEADS);
    }

    // ------------------------------------------------------------------ #520 options 5 and 6: Auto-throttle, Power cap

    /** #520 option 6: the most a Power cap may be (OP a tick); the server clamps to it. */
    public static final long POWER_CAP_MAX = 1_000_000_000_000L;

    /** Server: #520 option 5, Auto-throttle on or off. */
    public @Nullable String setAutoThrottle(@Nullable ServerPlayer p, boolean on) {
        if (p != null && !mayEdit(p)) return reply("locked");
        autoThrottle.set(on);
        setChanged();
        return ok(on ? "throttle.on" : "throttle.off");
    }

    public void requestAutoThrottle(boolean on) {
        sendPacketToServer(out -> out.writeBoolean(on), PKT_THROTTLE);
    }

    /** Server: #520 option 6, the Power cap in OP a tick (0 or less: no cap). */
    public @Nullable String setPowerCap(@Nullable ServerPlayer p, long cap) {
        if (p != null && !mayEdit(p)) return reply("locked");
        long c = Math.max(0, Math.min(POWER_CAP_MAX, cap));
        powerCap.set(c);
        setChanged();
        return c == 0 ? ok("power_cap.none") : ok("power_cap", QuarryOp.opt(c));
    }

    public void requestPowerCap(long cap) {
        sendPacketToServer(out -> out.writeLong(cap), PKT_POWER_CAP);
    }

    /** #520 options 5 and 6: the speed factor now (1: full speed), stepped once a game tick ({@link QuarryThrottle#step}). */
    private QuarryThrottle.Step throttle = QuarryThrottle.Step.FULL;
    private long throttleAt = Long.MIN_VALUE;

    /**
     * #520 options 5 and 6: the factor the heads' speed ({@code headSpeed}, blocks a second each) is multiplied by this
     * tick: 1 with neither setting, or for Creative. Worked out once a game tick (a Chrono speed-up runs the tick more often).
     */
    private double throttleFactor(ServerLevel sl, double headSpeed) {
        if (QuarryMath.creative(tier) || !autoThrottle.get() && powerCap.get() <= 0) {
            throttle = QuarryThrottle.Step.FULL;
            return 1;
        }
        long now = sl.getGameTime();
        if (now != throttleAt) {
            throttleAt = now;
            long cost = workCost(); // #631: a fill's cost while it fills, not 0
            int n = heads();
            double full = QuarryThrottle.fullDraw(cost, headSpeed, n, Math.max(1, chronoX.get()));
            long reserve = QuarryThrottle.reserve(cost, n, energy.getMaxOPStored());
            throttle = QuarryThrottle.step(throttle.factor(), autoThrottle.get(), powerCap.get(), full, inputNow(), energy.getOPStored(), reserve);
        }
        return throttle.factor();
    }

    /** #520 options 5 and 6: the shown speed, once a second (and at once back to full when it stops or the settings go off). */
    private void slowShown(ServerLevel sl, State st) {
        boolean working = QuarryMath.colour(st) == 0;
        int pct = working ? throttle.percent() : 100;
        boolean cap = working && throttle.limit() == QuarryThrottle.Limit.CAP;
        boolean due = Math.floorMod(sl.getGameTime() + worldPosition.asLong(), 20) == 0 || pct == 100;
        if (!due) return;
        if (slowPct.get() != pct) slowPct.set((byte) pct);
        if (slowByCap.get() != cap) slowByCap.set(cap);
    }

    /** One of the multiblock's own blocks (the 3x3 base and the crystal): never mined. */
    boolean ownBlock(BlockPos p) {
        int dx = p.getX() - worldPosition.getX(), dy = p.getY() - worldPosition.getY(), dz = p.getZ() - worldPosition.getZ();
        if (dy == 1) return dx == 0 && dz == 0;
        return dy == 0 && Math.abs(dx) <= 1 && Math.abs(dz) <= 1;
    }

    /** Part 5: next to the multiblock (where its own storage stands): never a find. */
    boolean besideSelf(BlockPos p) {
        int dx = p.getX() - worldPosition.getX(), dy = p.getY() - worldPosition.getY(), dz = p.getZ() - worldPosition.getZ();
        return Math.abs(dx) <= 2 && Math.abs(dz) <= 2 && dy >= -1 && dy <= 2;
    }

    /** Every block touching a casing (not part of the quarry), with the face that touches it. */
    private List<Map.Entry<BlockPos, Direction>> outputs() {
        if (outputs != null) return outputs;
        Map<BlockPos, Direction> out = new LinkedHashMap<>();
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos c = worldPosition.offset(dx, 0, dz);
                for (Direction d : Direction.values()) {
                    BlockPos n = c.relative(d);
                    if (!ownBlock(n)) out.putIfAbsent(n.immutable(), d.getOpposite());
                }
            }
        outputs = List.copyOf(out.entrySet());
        return outputs;
    }

    /** Puts held items into the inventories touching the casings; returns true when none are left. */
    boolean flush(ServerLevel sl) {
        if (pending.isEmpty()) return true;
        ResourceHandler<ItemResource> rift = riftTarget(sl);
        if (rift != null) { // part 4b Rift Output: straight to the linked channel first
            for (int i = 0; i < pending.size(); i++) {
                ItemStack s = pending.get(i);
                int moved = ResourceHandlerUtil.insertStacking(rift, ItemResource.of(s), s.getCount(), null);
                if (moved > 0) {
                    pending.set(i, s.copyWithCount(s.getCount() - moved));
                    testRiftSent += moved;
                }
            }
            pending.removeIf(ItemStack::isEmpty);
        }
        for (var o : outputs()) {
            if (pending.isEmpty()) break;
            ResourceHandler<ItemResource> h = outputHandler(sl, o.getKey(), o.getValue()); // null when not loaded
            if (h == null || !sideMode(sl, o.getKey()).out()) continue; // #517: drops go only to Output or Both
            for (int i = 0; i < pending.size(); i++) {
                ItemStack s = pending.get(i);
                int moved = ResourceHandlerUtil.insertStacking(h, ItemResource.of(s), s.getCount(), null);
                if (moved > 0) pending.set(i, s.copyWithCount(s.getCount() - moved));
            }
            pending.removeIf(ItemStack::isEmpty);
        }
        int n = 0;
        for (ItemStack s : pending) n += s.getCount();
        held.set(n);
        setChanged();
        return pending.isEmpty();
    }

    /**
     * The item store at {@code p} (a place touching a casing) seen from {@code face}, through a capability cache per
     * place: NeoForge clears a cache when its block entity is placed or removed or its chunk loads or unloads, so storage
     * put down or broken next to the quarry is seen at once, and a place with nothing is not looked up again every block.
     */
    private @Nullable ResourceHandler<ItemResource> outputHandler(ServerLevel sl, BlockPos p, Direction face) {
        var c = outCaps.get(p);
        if (c == null || c.level() != sl || c.context() != face) {
            c = net.neoforged.neoforge.capabilities.BlockCapabilityCache.create(Capabilities.Item.BLOCK, sl, p, face);
            outCaps.put(p, c);
        }
        return c.getCapability();
    }

    private final Map<BlockPos, net.neoforged.neoforge.capabilities.BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction>> outCaps =
            new java.util.HashMap<>();

    // ------------------------------------------------------------------ requests (client to server)

    public void requestStart() {
        sendPacketToServer(out -> {}, PKT_START);
    }

    public void requestStop() {
        sendPacketToServer(out -> {}, PKT_STOP);
    }

    public void requestClear() {
        sendPacketToServer(out -> {}, PKT_CLEAR);
    }

    public void requestSetup(Spec s) {
        sendPacketToServer(out -> out.writeCompoundNBT(QuarrySpecs.save(s)), PKT_SETUP);
    }

    public void requestQueueAdd() {
        sendPacketToServer(out -> {}, PKT_QUEUE_ADD);
    }

    public void requestQueueRemove(int i) {
        sendPacketToServer(out -> out.writeInt(i), PKT_QUEUE_REMOVE);
    }

    public void requestQueueMove(int i, int by) {
        sendPacketToServer(out -> out.writeInt(i).writeInt(by), PKT_QUEUE_MOVE);
    }

    public void requestStartQueued() {
        sendPacketToServer(out -> {}, PKT_START_QUEUE);
    }

    /**
     * #534 server: the Jobs tab's Start. No job set and jobs waiting: the first one that fits starts (one that no longer
     * fits is dropped, as when a job ends). Else as {@link #start}. Null when started, else the refusal's key.
     */
    public @Nullable String startQueued(@Nullable ServerPlayer p) {
        if (jobOn.get() || queued().isEmpty()) return start(p);
        if (p != null && !mayEdit(p)) return reply("locked");
        if (!formed.get()) return reply("not_formed");
        if (!featureOn()) return reply("feature_off");
        if (next()) return null;
        return reply("queue_none");
    }

    public void requestQueueEdit(int i) {
        sendPacketToServer(out -> out.writeInt(i), PKT_QUEUE_EDIT);
    }

    /** #540: Setup can't change now: a job is set and Setup is not holding a queued job for editing (as {@link #setup(ServerPlayer, Spec)}). */
    private boolean setupLocked() {
        return jobOn.get() && queueEdit.get() < 0;
    }

    /**
     * May this player change it? As the access level allows ({@link QuarryAccess}; Team, the default: the owner, their
     * team or an op); claims an unowned block. Refused: a red line on their action bar only.
     */
    public boolean mayEdit(ServerPlayer player) {
        if (QuarryAccess.load(access.get()) == QuarryAccess.TEAM) return owner.edit(player, this::setChanged); // as before #584
        if (!mayUse(player)) {
            Feedback.bar(player, accessRefusal());
            return false;
        }
        if (owner.get() == null) {
            owner.placed(player);
            setChanged();
        }
        return true;
    }

    /** #584: may this player open the screen and see the details? As {@link #mayEdit}, without claiming or a message. */
    public boolean mayUse(ServerPlayer player) {
        return QuarryAccess.allows(TeamAccess.who(owner.get(), player), access.get());
    }

    /** #584: the refusal for a player the access level keeps out: Owner only names the owner, else the owner's team. */
    public Component accessRefusal() {
        return TeamAccess.blocked(QuarryAccess.scope(access.get()), owner.name());
    }

    /** Server: #584, the access level. Only the owner or an op (nobody owns it: the player claims it). */
    public @Nullable String setAccess(@Nullable ServerPlayer p, int level) {
        if (p != null) {
            if (!QuarryAccess.mayChangeLevel(TeamAccess.who(owner.get(), p))) {
                Feedback.bar(p, TeamAccess.blockedPersonal(owner.name()));
                return reply("access.owner_only");
            }
            if (owner.get() == null) owner.placed(p);
        }
        int lv = QuarryAccess.load(level);
        dev.restjack.draconicascension.ManagedBytes.set(access, lv);
        setChanged();
        if (this.level instanceof ServerLevel sl) toBoard(sl); // #634: the offline reading and the map follow the new level at once
        return ok("access", Component.translatable("screen.draconicascension.quarry.access." + QuarryAccess.KEYS[lv]));
    }

    public void requestAccess(int level) {
        sendPacketToServer(out -> out.writeByte(level), PKT_ACCESS);
    }

    /** Server: the lane settings. Only while no job is set. Null when set, else the refusal's key. */
    public @Nullable String settings(@Nullable ServerPlayer p, int d, int len, int fl) {
        return setup(p, setup().withLane(d, len, fl));
    }

    /**
     * Server: the whole setup (part 2), cut to what the tier and the world allow: the lane's length to the cap, a box's
     * sides to the tier's largest and its Y to the world, a tunnel's Y to the world. Only while no job is set.
     */
    public @Nullable String setup(@Nullable ServerPlayer p, Spec s) {
        if (p != null && !mayEdit(p)) return reply("locked");
        if (setupLocked()) return reply("job_set"); // #534: a queued job being edited may change
        apply(fit(s));
        setChanged();
        return null;
    }

    /** A setup cut to the tier and the world. */
    Spec fit(Spec s) {
        QuarryMath.Tuning u = tuning();
        int max = Math.max(1, QuarryMath.maxLength(u, tier));
        int fl = level == null || s.floor() == QuarryMath.FLOOR_BEDROCK || s.floor() <= level.getMinY() ? QuarryMath.FLOOR_BEDROCK
                : Math.min(level.getMaxY(), s.floor());
        s = s.withLane(s.dir(), Math.min(max, s.length()), fl);
        int side = QuarryMath.boxSide(u, tier), py = worldPosition.getY();
        int minRel = level == null ? -4096 : level.getMinY() - py, maxRel = level == null ? 4096 : level.getMaxY() - py;
        int w = Math.min(side, s.bw()), l = Math.min(side, s.bl());
        int top = Math.max(minRel, Math.min(maxRel, s.boxTop())), bottom = Math.max(minRel, Math.min(top, s.by()));
        if (w != s.bw() || l != s.bl()) s = s.resized(w, s.bh(), l);
        s = s.withBox(s.side(), s.bx(), bottom, s.bz(), w, top - bottom + 1, l);
        if (s.mode() == QuarryMath.FLAT && s.by() > maxRel - 1) s = s.withBox(s.side(), s.bx(), maxRel - 1, s.bz(), w, s.bh(), l); // #586: under the world's top
        int tyMax = maxRel - s.tsize() + 1;
        s = s.withTunnel(s.tsize(), s.tlength(), Math.max(minRel + 1, Math.min(tyMax, s.ty())), s.lights());
        int range = QuarryMath.tunnelRange(u, tier); // #537: Start after up to the tier's range
        boolean marked = s.tmark() && Math.max(Math.abs(s.tx()), Math.abs(s.tz())) <= range; // a mark out of range is dropped
        s = s.withStart(Math.min(range, s.after()), marked, marked ? s.tx() : 0, marked ? s.tz() : 0);
        // #538: a Box on a side sits Start after blocks out (worked out here, so a sent corner can't put it further)
        return s.side() == QuarryMath.SIDE_MARKED ? s : s.onSide(s.side());
    }

    /** Server: Start a new job from the settings, or carry on with a stopped one. Null when started, else the refusal's key. */
    public @Nullable String start(@Nullable ServerPlayer p) {
        if (p != null && !mayEdit(p)) return reply("locked");
        if (!formed.get()) return reply("not_formed");
        if (!featureOn()) return reply("feature_off");
        // #516; #540: a stopped job's own Drain only (a new one: begin checks it)
        if (jobOn.get() && jobDrain() && !activeModules().liquidVoid()) return reply("drain_needs_void");
        if (jobOn.get()) {
            if (running.get()) return reply("running");
            running.set(true);
            ownerSeen = System.currentTimeMillis();
            setChanged();
            return ok("resumed");
        }
        if (queueEdit.get() >= 0) return reply("queue_edit.start"); // #534: Setup holds a queued job being edited
        return begin(setup());
    }

    /** #519: why a fill (the Restore button) can't start ({@code s}: its area), or null. */
    private @Nullable String onlyRefusal(Spec s) {
        if (!activeModules().restore()) return "restore_only.module";
        if (s.mode() == QuarryMath.TUNNEL) return "restore_only.tunnel";
        if (s.mode() == QuarryMath.FLAT) return "restore_only.flatten"; // #586: a Flatten fills as it goes
        return null;
    }

    /** #519: the job just begun mines nothing: every piece counts as mined, and the restore pass does the work. */
    private void startOnly(long total) {
        Plan pl = plan();
        onlyJob = true;
        fillJob.set(true);
        fillTotal.set(Math.max(0, total));
        onlyPrep = 0;
        Arrays.fill(onlyFrom, 0); // #594
        levelTop = null;
        ringSeed = null; // #589
        if (pl != null) {
            cursor.index = pl.total();
            nextPiece = pl.total();
        }
        setChanged();
    }

    // ------------------------------------------------------------------ #527: the Restore button ({@link QuarryFill})

    /** #527: when the cost was last shown (game time; none: {@link Long#MIN_VALUE}), for which press, and that cost. */
    private long fillAsked = Long.MIN_VALUE;
    private int fillAskKey;
    private QuarryFill.@Nullable Estimate fillAsk;
    /** #540: when the cost was last worked out (game time), for {@link QuarryFill#tooSoon}. */
    private long fillEstimated = Long.MIN_VALUE;

    /**
     * #527 server: the Restore button (the Jobs tab and the Restore tab; the redesign made Restore now and the Setup
     * page's Fill this same action), a fill-only pass (the #519 Restore only job) over the stopped job's area, the
     * finished job's, or the Setup area ({@link QuarryFill#area}); a stopped fill carries on. The first press shows the
     * cost (blocks, OP, items missing) and a second press within {@link QuarryFill#ASK_TICKS} starts it; a stopped dig's
     * saved ground goes to the fill. Null when started (or resumed), {@code "fill.ask"} when the cost was shown, else the
     * refusal's key. Stop and Start work on it like on any job.
     */
    public @Nullable String fillArea(@Nullable ServerPlayer p) {
        if (p != null && !mayEdit(p)) return reply("locked");
        if (!formed.get() || !(level instanceof ServerLevel sl)) return reply("not_formed");
        if (!featureOn()) return reply("feature_off");
        QuarryFill.Area a = QuarryFill.area(running.get(), jobOn.get(), onlyJob, finished.get() && doneSpec != null);
        if (a == QuarryFill.Area.RUNNING) return reply("fill.stop_first");
        if (a == QuarryFill.Area.RESUME) return start(p);
        Spec s = a == QuarryFill.Area.JOB ? job : a == QuarryFill.Area.DONE ? doneSpec : setup();
        Plan pl = s == null ? null : planOf(s);
        if (pl == null) return reply("not_formed");
        String no = onlyRefusal(s);
        if (no != null) return reply(no);
        int key = java.util.Objects.hash(s, a, restoreSettings().fillWith());
        long now = sl.getGameTime();
        if (!QuarryFill.confirmed(fillAsked, now, fillAskKey, key)) {
            // #540: the cost looks at the whole area: at most one look every QuarryFill.ESTIMATE_GAP ticks
            if (QuarryFill.tooSoon(fillEstimated, now)) return reply("fill.wait");
            fillEstimated = now;
            QuarryFill.Estimate e = fillEstimate(sl, pl, a == QuarryFill.Area.JOB);
            fillAsked = now;
            fillAskKey = key;
            fillAsk = e;
            testFillAsks++;
            screenData.set(screenTag(sl));
            Object op = QuarryMath.creative(tier) ? Component.translatable("screen.draconicascension.quarry.power.creative") : QuarryOp.fullOp(e.op());
            if (e.little()) // #594: almost nothing to put back: say so, and where the ground comes from
                setStatus(Component.translatable("msg.draconicascension.quarry.fill.ask.little", NumberFormat.full(e.filled()), NumberFormat.full(e.open()),
                        NumberFormat.full(e.from()[0]), NumberFormat.full(e.from()[1]), NumberFormat.full(e.from()[2])), false);
            else if (e.missing() > 0)
                setStatus(Component.translatable("msg.draconicascension.quarry.fill.ask.short", NumberFormat.full(e.blocks()), op, NumberFormat.full(e.missing())), false);
            else setStatus(Component.translatable("msg.draconicascension.quarry.fill.ask", NumberFormat.full(e.blocks()), op), true);
            return "fill.ask";
        }
        long total = fillAsk == null ? 0 : fillAsk.blocks();
        fillAsked = Long.MIN_VALUE;
        fillAsk = null;
        if (a == QuarryFill.Area.JOB && keepsGround() && !records.isEmpty()) { // the stopped dig's saved ground: the fill uses it
            lastGround.load(records.save());
            lastSpec = job;
            stampLast();
            hasLast.set(true);
        }
        String r = begin(s.withDrain(false)); // a fill digs nothing (#540: Setup's Drain only is left as it was)
        if (r == null) startOnly(total);
        return r;
    }

    /** #527: the cost the last Restore press showed while a second press still starts it (GameTests), or null. */
    public QuarryFill.@Nullable Estimate fillAskNow() {
        return fillAsk;
    }

    public void requestFill() {
        sendPacketToServer(out -> {}, PKT_FILL);
    }

    /**
     * #527: what a fill of {@code pl} would put down, from the same ground as the fill ({@link #onlyCols}; a seed copy
     * not made yet counts as level ground): every empty spot under each column's ground, its power, and the items
     * missing after the dirt and stone to hand (Creative: none). {@code ownGround}: a stopped dig's own saved ground.
     */
    QuarryFill.Estimate fillEstimate(ServerLevel sl, Plan pl, boolean ownGround) {
        var src = testSource != null ? testSource : dev.restjack.draconicascension.laserdrill.SeedTerrain.of(sl);
        var saved = ownGround ? savedByChunk(job, records) : savedLast(sl);
        QuarryRestore.Records pal = ownGround ? records : lastGround, tmp = new QuarryRestore.Records();
        QuarryRestoreSettings set = restoreSettings();
        QuarryMath.Tuning u = tuning();
        long[] need = new long[QuarryRestoreSettings.NEEDS];
        long blocks = 0, op = 0;
        int unloaded = 0, minY = sl.getMinY();
        int[] fromN = new int[4]; // #589: saved, seed, level (#594: columns), seed copy still being made (pieces)
        int[] colN = new int[4]; // #594: columns from the saved ground, the seed, level ground, none
        int filledCols = 0, openCols = 0; // #594: columns that get a block, columns open now (under the land round it)
        levelTop = null; // level ground worked out for this area (no fill job runs now)
        ringSeed = null; // #589
        level(sl, pl);
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int i = 0; i < pl.total(); i++) {
            Part part = pl.part(i);
            if (!sl.hasChunk(part.cx(), part.cz())) {
                unloaded++;
                continue;
            }
            int[] cols = new int[256];
            int from = onlyCols(sl, src, saved, pal, pl, part, cols, tmp, colN);
            if (from < 0) {
                onlyCols(sl, QuarryRestore.NO_SEED, saved, pal, pl, part, cols, tmp, colN);
                fromN[3]++; // #589: the seed copy is still being made: level ground for now
            }
            long each = fillCost(u, part);
            for (int x = part.x0(); x <= part.x1(); x++)
                for (int z = part.z0(); z <= part.z1(); z++) {
                    int c = cols[QuarryRestore.index(x, z)], g = QuarryRestore.y(c, minY), fx = x, fz = z;
                    int now = QuarryRestore.groundNow(sl, x, z); // #594: an open column: under the land round the area
                    if (now == Integer.MIN_VALUE || dev.restjack.draconicascension.laserdrill.LaserRestore.compare(now, levelY) < 0) openCols++;
                    if (g == Integer.MIN_VALUE) continue;
                    String top = set.solid() ? "minecraft:grass_block" : tmp.id(QuarryRestore.palette(c));
                    long n = QuarryFill.column(need, top, g, part.bottom(), part.top(), y -> sl.getBlockState(q.set(fx, y, fz)).isAir());
                    if (n > 0) filledCols++;
                    blocks += n;
                    op += n * each;
                }
        }
        levelTop = null;
        ringSeed = null; // #589
        long missing = QuarryMath.creative(tier) ? 0 : QuarryFill.missing(need, restoreHave(sl));
        System.arraycopy(colN, 0, fromN, 0, 3);
        return new QuarryFill.Estimate(blocks, op, missing, unloaded, fromN, filledCols, openCols, need);
    }

    /** The power one block put back costs in {@code part} (#511 follow-up): {@code moduleCost.restore} percent of a mined block. */
    private long fillCost(QuarryMath.Tuning u, Part part) {
        return QuarryRestore.blockCost(QuarryMath.cost(u, tier, distance(part)), moduleCosts().restore());
    }

    /** #527 client: the cost the last Restore press showed, while a second press still starts it: {blocks, op, missing, unloaded}; else null. */
    public long @Nullable [] fillAskShown() {
        CompoundTag f = screenData.get().getCompound("fill").orElse(null);
        if (f == null || level == null || level.getGameTime() > f.getLongOr("until", 0L)) return null;
        return new long[]{f.getLongOr("b", 0L), f.getLongOr("op", 0L), f.getLongOr("miss", 0L), f.getIntOr("unl", 0)};
    }

    /** #586 fix, client: the server's Flatten estimate from the ground when it is for plan {@code p}'s outline; else null. */
    public QuarryFlatten.@Nullable Estimate flatShown(@Nullable Plan p) {
        if (p == null) return null;
        CompoundTag d = screenData.get();
        if (!Arrays.equals(d.getIntArray("flatAt").orElse(new int[0]), p.bounds())) return null;
        return QuarryFlatten.Estimate.load(d.getLongArray("flat").orElse(null));
    }

    /** #589 client: where the pieces of the cost shown take their ground from: {saved, seed, level, being checked}; else null. */
    public int @Nullable [] fillAskFrom() {
        CompoundTag f = screenData.get().getCompound("fill").orElse(null);
        if (f == null || level == null || level.getGameTime() > f.getLongOr("until", 0L)) return null;
        int[] a = f.getIntArray("from").orElse(new int[0]);
        return a.length == 4 ? a : null;
    }

    /** #594 client: where the Restore button's ground comes from with no job set (columns saved, seed, level), or null. */
    public int @Nullable [] screenFrom() {
        int[] a = screenData.get().getIntArray("rfrom").orElse(new int[0]);
        return a.length == 4 ? a : null;
    }

    /** #594 client: the last press found almost nothing to put back: {filled columns, open columns}; else null. */
    public int @Nullable [] fillAskLittle() {
        CompoundTag f = screenData.get().getCompound("fill").orElse(null);
        if (f == null || level == null || level.getGameTime() > f.getLongOr("until", 0L)) return null;
        int[] a = f.getIntArray("little").orElse(new int[0]);
        return a.length == 2 ? a : null;
    }

    /** A {@link QuarryMath#refusal} said in words. */
    private String refused(String no, Plan pl, QuarryMath.Tuning u) {
        if ("box_too_wide".equals(no)) return reply(no, QuarryMath.boxSide(u, tier));
        if ("box_far".equals(no)) return reply(no, QuarryMath.boxRange(u, tier)); // #540
        return reply(no, pl.chunks(), u.maxChunks());
    }

    /** #540: the set job is Drain only (its own setting, kept with it in the queue). */
    private boolean jobDrain() {
        return job != null && job.drain();
    }

    /** #586: the set job is a Flatten ({@link QuarryMath#FLAT}). */
    private boolean flatJob() {
        return job != null && job.mode() == QuarryMath.FLAT;
    }

    /**
     * #586: the highest ground in a plan's area (the Restore's ground scan, so trees and plants on it do not count), in
     * the loaded chunks only; {@link Integer#MIN_VALUE} when none is loaded. A column whose highest block is not above the
     * best found so far is not scanned.
     */
    private int highestGround(ServerLevel sl, Plan pl) {
        int best = Integer.MIN_VALUE;
        for (int i = 0; i < pl.total(); i++) {
            Part part = pl.part(i);
            if (!sl.hasChunk(part.cx(), part.cz())) continue;
            for (int x = part.x0(); x <= part.x1(); x++)
                for (int z = part.z0(); z <= part.z1(); z++) {
                    if (sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1 <= best) continue;
                    best = Math.max(best, QuarryRestore.groundNow(sl, x, z));
                }
        }
        return best;
    }

    /** Starts a job from a setup when it fits (the cap, the tier's box). Null when started, else the refusal's key. */
    private @Nullable String begin(Spec s) {
        Plan pl = planOf(s);
        if (pl == null) return reply("not_formed");
        QuarryMath.Tuning u = tuning();
        String no = QuarryMath.refusal(s, pl, u, tier);
        if (no != null) return refused(no, pl, u);
        if ((s.mode() == QuarryMath.TUNNEL || s.mode() == QuarryMath.FLAT) && s.drain()) s = s.withDrain(false); // #538: a Tunnel always digs (#586: a Flatten too)
        if (s.mode() == QuarryMath.FLAT && level instanceof ServerLevel fl) { // #586: no level above the land
            int lv = QuarryMath.flatY(s, worldPosition.getY(), fl.getMinY(), fl.getMaxY()), high = highestGround(fl, pl);
            if (high != Integer.MIN_VALUE && lv > high) return reply("flatten.above", lv, high);
        }
        // #540: Drain only is the job's own; a queued one is checked when it starts too
        if (s.drain() && !activeModules().liquidVoid()) return reply("drain_needs_void");
        job = s;
        plan = pl;
        originX = worldPosition.getX() >> 4;
        originZ = worldPosition.getZ() >> 4;
        if (pl instanceof QuarryMath.LanePlan lp) {
            lane = lp.lane();
            floorY = lp.floor();
        } else {
            lane = null;
            floorY = pl.part(0).bottom();
        }
        jobMode.set((byte) s.mode());
        ownerSeen = System.currentTimeMillis(); // a job just set counts as the owner's side being here
        cursor.index = 0;
        cursor.top = QuarryMath.Cursor.UNSET;
        nextPiece = 1;
        extraHeads.clear();
        splitN = 1; // #520
        stripDone = 0;
        redo.clear();
        newMap(pl);
        endRestore();
        restorePlaced = 0;
        restoreMissing = 0;
        mined.set(0);
        trashed.set(0); // #580
        clearReport(); // #582
        plugsMined = 0; // #519
        flatDeep = 0; // #586
        swept = 0; // #570
        onlyJob = false;
        fillJob.set(false); // #527 redesign: startOnly sets it for a fill
        filled.set(0);
        fillTotal.set(0);
        doneSpec = null; // #527
        jobSpec.set(QuarrySpecs.save(s)); // #534: the Jobs tab's card
        workTicks.set(0);
        opUsed.set(0);
        if (!done.get().isEmpty()) done.set(new CompoundTag());
        total.set(pl.total());
        index.set(0);
        jobOn.set(true);
        running.set(true);
        finished.set(false);
        skipped.set(false);
        clearFinds();
        Arrays.fill(budgets, 0);
        Arrays.fill(liquidDone, Long.MIN_VALUE);
        setChanged();
        return ok("started", pl.total());
    }

    // ------------------------------------------------------------------ the queue (part 2)

    /** Server: adds the setup to the end of the queue, when it fits on its own. Null when added, else the refusal's key. */
    public @Nullable String queueAdd(@Nullable ServerPlayer p) {
        if (p != null && !mayEdit(p)) return reply("locked");
        List<Spec> q = queued();
        int e = queueEdit.get();
        boolean editing = e >= 0 && e < q.size();
        if (!editing && q.size() >= QuarryMath.QUEUE_MAX) return reply("queue_full", QuarryMath.QUEUE_MAX); // #540: Save #n still works
        Spec s = setup();
        Plan pl = planOf(s);
        if (pl == null) return reply("not_formed");
        QuarryMath.Tuning u = tuning();
        String no = QuarryMath.refusal(s, pl, u, tier);
        if (no != null) return refused(no, pl, u);
        if (editing) { // #534: the edited job is saved in its place; Setup shows the set job again
            q.set(e, s);
            setQueue(q);
            endQueueEdit();
            return ok("queue_saved", e + 1);
        }
        q.add(s);
        setQueue(q);
        return ok("queued", q.size());
    }

    /**
     * #534 server: loads queued job {@code i} into Setup for editing (also while a job is set: Setup then changes only
     * for it), so Add to queue saves it in its place; the same {@code i} again stops editing. Null when done, else the
     * refusal's key.
     */
    public @Nullable String queueEdit(@Nullable ServerPlayer p, int i) {
        if (p != null && !mayEdit(p)) return reply("locked");
        List<Spec> q = queued();
        if (i < 0 || i >= q.size()) return reply("queue_none");
        if (queueEdit.get() == i) {
            endQueueEdit();
            return ok("queue_edit.off");
        }
        if (queueEdit.get() < 0) editFrom = setup();
        queueEdit.set(i);
        apply(fit(q.get(i)));
        setChanged();
        return ok("queue_edit.on", i + 1);
    }

    /** #534: the finished job's summary: its setup ({@link QuarrySpecs} tag), chunks, blocks mined or filled, ticks worked, OP used. */
    public static CompoundTag doneTag(CompoundTag spec, int chunks, long blocks, boolean fill, long ticks, long op) {
        CompoundTag t = new CompoundTag();
        t.put("spec", spec.copy());
        t.putInt("chunks", chunks);
        t.putLong("blocks", blocks);
        if (fill) t.putBoolean("fill", true);
        t.putLong("ticks", ticks);
        t.putLong("op", op);
        return t;
    }

    /** The setup before a queued job was loaded for editing (put back when the edit ends while a job is set). */
    private @Nullable Spec editFrom;

    /** #534: stops editing a queued job; Setup shows what it showed before the edit again. */
    private void endQueueEdit() {
        if (queueEdit.get() < 0) return;
        queueEdit.set(-1);
        if (editFrom != null) apply(editFrom);
        editFrom = null;
        setChanged();
    }

    /** Server: takes job {@code i} (0 first) out of the queue. */
    public @Nullable String queueRemove(@Nullable ServerPlayer p, int i) {
        if (p != null && !mayEdit(p)) return reply("locked");
        List<Spec> q = queued();
        if (i < 0 || i >= q.size()) return reply("queue_none");
        endQueueEdit(); // #534
        q.remove(i);
        setQueue(q);
        return ok("unqueued", i + 1);
    }

    /** Server: moves job {@code i} up ({@code by} -1) or down (+1) the queue. */
    public @Nullable String queueMove(@Nullable ServerPlayer p, int i, int by) {
        if (p != null && !mayEdit(p)) return reply("locked");
        List<Spec> q = queued();
        int to = i + Integer.signum(by);
        if (i < 0 || i >= q.size() || to < 0 || to >= q.size()) return reply("queue_none");
        endQueueEdit(); // #534
        q.add(to, q.remove(i));
        setQueue(q);
        return ok("moved", i + 1, to + 1);
    }

    /** Starts the first queued job that fits (a job that no longer fits is dropped and said so). True when one started. */
    private boolean next() {
        endQueueEdit(); // #534: the queue moves on
        List<Spec> q = queued();
        while (!q.isEmpty()) {
            Spec s = q.remove(0);
            setQueue(q);
            if (begin(s) == null) {
                ok("next", total.get(), q.size());
                return true;
            }
        }
        return false;
    }

    /** Server: marks a box with two corners (world positions; the Laser Drill). Null when set, else the refusal's key. */
    public @Nullable String markBox(@Nullable ServerPlayer p, BlockPos a, BlockPos b) {
        if (p != null && !mayEdit(p)) return reply("locked");
        if (setupLocked()) return reply("job_set"); // #540: a queued job being edited may be marked
        int w = Math.abs(a.getX() - b.getX()) + 1, h = Math.abs(a.getY() - b.getY()) + 1, l = Math.abs(a.getZ() - b.getZ()) + 1;
        int max = QuarryMath.boxSide(tuning(), tier);
        if (w > max || l > max) return reply("box_too_wide", max);
        BlockPos o = worldPosition;
        Spec s = setup().withMode(QuarryMath.BOX).withBox(QuarryMath.SIDE_MARKED, Math.min(a.getX(), b.getX()) - o.getX(),
                Math.min(a.getY(), b.getY()) - o.getY(), Math.min(a.getZ(), b.getZ()) - o.getZ(), w, h, l);
        if (mode.get() == QuarryMath.FLAT) // #586: a Flatten keeps its shape and level; the marks give the area
            s = s.withMode(QuarryMath.FLAT).withBox(QuarryMath.SIDE_MARKED, s.bx(), by.get(), s.bz(), w, bh.get(), l);
        int range = QuarryMath.boxRange(tuning(), tier); // #540: a box far away would load and mine chunks out there
        if (QuarryMath.boxDistance(s) > range) return reply("box_far", range);
        apply(fit(s));
        setChanged();
        return ok("marked", w, l, h);
    }

    /**
     * #537 server: a Tunnel's start marked with the Laser Drill: {@code a} the start block, {@code b} a second block whose
     * strongest level axis from {@code a} sets the way. The start may be anywhere within the tier's range
     * ({@link QuarryMath#tunnelRange}); its Y is the tunnel's floor. Null when set, else the refusal's key.
     */
    public @Nullable String markTunnel(@Nullable ServerPlayer p, BlockPos a, BlockPos b) {
        if (p != null && !mayEdit(p)) return reply("locked");
        if (setupLocked()) return reply("job_set"); // #540
        int ddx = b.getX() - a.getX(), ddz = b.getZ() - a.getZ();
        if (ddx == 0 && ddz == 0) return reply("tunnel_way");
        int d = Math.abs(ddx) >= Math.abs(ddz) ? (ddx > 0 ? QuarryMath.EAST : QuarryMath.WEST) : (ddz > 0 ? QuarryMath.SOUTH : QuarryMath.NORTH);
        BlockPos o = worldPosition;
        int x = a.getX() - o.getX(), z = a.getZ() - o.getZ(), range = QuarryMath.tunnelRange(tuning(), tier);
        if (Math.max(Math.abs(x), Math.abs(z)) > range) return reply("tunnel_far", range);
        Spec s = setup();
        apply(fit(s.withMode(QuarryMath.TUNNEL).withLane(d, s.length(), s.floor()).withTunnel(s.tsize(), s.tlength(), a.getY() - o.getY(), s.lights())
                .withStart(s.after(), true, x, z)));
        setChanged();
        Component way = Component.translatable("screen.draconicascension.quarry.dir." + QuarryMath.DIR_NAMES[d]);
        if (p != null) dev.restjack.draconicascension.ui.Feedback.chat(p, getBlockState().getBlock().getName(), dev.restjack.draconicascension.ui.Feedback.Kind.DONE,
                "msg.draconicascension.quarry.tunnel_marked", a.getX(), o.getY() + ty.get(), a.getZ(), way);
        return ok("tunnel_marked", a.getX(), o.getY() + ty.get(), a.getZ(), way);
    }

    /**
     * #538 server: the Setup page's Mark: the Laser Drill in the player's main or off hand is linked to this quarry for
     * marking (pressed again: unlinked), as sneak + use on the controller does. Null when linked, else the refusal's key.
     */
    public @Nullable String markWithDrill(@Nullable ServerPlayer p) {
        if (p == null) return reply("mark.no_drill");
        if (!mayEdit(p)) return reply("locked");
        if (setupLocked()) return reply("job_set"); // #540: also while editing a queued job during a running one
        for (net.minecraft.world.InteractionHand hand : net.minecraft.world.InteractionHand.values()) {
            ItemStack st = p.getItemInHand(hand);
            if (!(st.getItem() instanceof dev.restjack.draconicascension.laserdrill.LaserDrillItem)) continue;
            QuarryMarker.Mark m = QuarryMarker.link(p, st, worldPosition);
            return m == QuarryMarker.Mark.CANCELLED ? reply("mark.cancelled")
                    : ok(mode.get() == QuarryMath.TUNNEL ? "mark.linked.tunnel" : "mark.linked");
        }
        return reply("mark.no_drill");
    }

    public void requestMark() {
        sendPacketToServer(out -> {}, PKT_MARK);
    }

    /** Server: Stop (the job is kept; Start carries on). */
    public @Nullable String stop(@Nullable ServerPlayer p) {
        if (p != null && !mayEdit(p)) return reply("locked");
        if (!running.get()) return reply("not_running");
        running.set(false);
        setChanged();
        return ok("stopped");
    }

    /** Server: Clear a stopped or finished job, so the settings can change. Held items stay held. */
    public @Nullable String clear(@Nullable ServerPlayer p) {
        if (p != null && !mayEdit(p)) return reply("locked");
        if (running.get()) return reply("stop_first");
        lane = null;
        job = null;
        plan = null;
        jobOn.set(false);
        finished.set(false);
        cursor.index = 0;
        cursor.top = QuarryMath.Cursor.UNSET;
        endHeads();
        endRestore();
        onlyJob = false; // #519
        fillJob.set(false);
        doneSpec = null; // #527
        if (!jobSpec.get().isEmpty()) jobSpec.set(new CompoundTag()); // #534
        if (!done.get().isEmpty()) done.set(new CompoundTag());
        clearFinds();
        clearReport(); // #582
        index.set(0);
        total.set(0);
        frameOff();
        setChanged();
        return ok("cleared");
    }

    /** No job: no extra heads, nothing given back, no map. */
    private void endHeads() {
        extraHeads.clear();
        splitN = 1; // #520
        stripDone = 0;
        redo.clear();
        nextPiece = 0;
        mapCx = mapCz = mapOre = null;
        mapMined = null;
        mapSt = null;
        savedMap = null;
        if (!map.get().isEmpty()) map.set(new CompoundTag());
        mapDirty = false;
    }

    private String reply(String key, Object... args) {
        Component c = Component.translatable("msg.draconicascension.quarry." + key, args);
        ServerPlayer to = replyTo;
        if (to != null) { // #540: answering a player's press: only they see the refusal
            if (testReplies != null) testReplies.add(key);
            if (!(to instanceof FakePlayer)) sendPacketToClient(out -> out.writeTextComponent(c).writeBoolean(false), PKT_STATUS).sendToPlayer(to);
        } else setStatus(c, false);
        return key;
    }

    /** GameTests only (#540): refusals sent to one player rather than the shared status line (null: not kept). */
    public @Nullable List<String> testReplies;

    /** GameTests only (#540): runs {@code r} as if {@code p} had sent a packet (refusals go to them only). */
    public void testAsPacket(ServerPlayer p, Runnable r) {
        ServerPlayer was = replyTo;
        replyTo = p;
        try {
            r.run();
        } finally {
            replyTo = was;
        }
    }

    private @Nullable String ok(String key, Object... args) {
        setStatus(Component.translatable("msg.draconicascension.quarry." + key, args), true);
        return null;
    }

    private void setStatus(Component c, boolean good) {
        status.set(c);
        statusOk.set(good);
        statusSeq.set(statusSeq.get() + 1);
    }

    // ------------------------------------------------------------------ tick

    /** The open screen gets the energy store every few ticks (#462). */
    @Override
    public void detectAndSendChanges(boolean containerListeners) {
        if (!dev.restjack.draconicascension.ScreenCapRate.holdCaps(this, containerListeners)) super.detectAndSendChanges(containerListeners);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl)) {
            if (level != null) clientFx.tick(this);
            return;
        }
        QuarryMath.Tuning u = tuning();
        long cap = QuarryMath.buffer(u, tier);
        if (energy.getMaxOPStored() != cap) energy.setCapacity(Math.max(cap, energy.getOPStored()));
        long in = QuarryMath.input(u, tier);
        if (energy.maxReceive() != in) energy.setMaxReceive(in);
        checkFormed();
        if (jobOn.get() && sl.getGameTime() % 20 == Math.floorMod(worldPosition.asLong(), 20) && (tallyDirty || running.get())) { // #582
            report.set(tally.save(mined.get()));
            tallyDirty = false;
        }
        String shown = owner.get() == null ? "" : owner.name(); // #584: the Info window's owner
        if (!shown.equals(ownerShown.get())) ownerShown.set(shown);
        if (sl.getGameTime() % 40 == Math.floorMod(worldPosition.asLong(), 40)) outputs = null; // a new chest next to it
        if (!signalRead) readSignal(); // #515: after loading; then only when a neighbour changes
        if (sidesDirty || sidesLegacy) checkSides(sl); // #517: after loading, and when a neighbour of a casing changes
        // #517: only for an open screen; #635: a click marks it, built at most every SCREEN_GAP ticks
        boolean screenDue = Math.floorMod(sl.getGameTime() + worldPosition.asLong(), SCREEN_TICKS) == 0
                || screenDirty && sl.getGameTime() - screenBuilt >= SCREEN_GAP;
        if (screenDue && !getAccessingPlayers().isEmpty()) {
            screenData.set(screenTag(sl));
            screenDirty = false;
            screenBuilt = sl.getGameTime();
        }
        long before = energy.getOPStored();
        boolean had = jobOn.get();
        State st = work(sl, u);
        if (had) { // #534: the job's OP and the ticks it worked, for the Jobs tab
            long used = before - energy.getOPStored();
            if (used > 0 && jobOn.get()) opUsed.set(opUsed.get() + used);
            if (jobOn.get() && QuarryMath.colour(st) == 0) workTicks.set(workTicks.get() + 1);
        }
        dev.restjack.draconicascension.ManagedBytes.set(state, st.ordinal());
        weaveTick(sl, st); // #669
        look.tick(sl, worldPosition, formed.get(), st); // #514: the crystal's status (only on a change)
        if (Math.floorMod(sl.getGameTime() + worldPosition.asLong(), COMPARATOR_TICKS) == 0) comparatorTick(sl); // #515
        alert(sl, st);
        slowShown(sl, st); // #520 options 5 and 6
        chronoTick(sl); // #587
        if (oresNote && sl.getGameTime() % 20 == 0) oresNote(sl);
        if (Math.floorMod(sl.getGameTime() + worldPosition.asLong(), BOARD_TICKS) == 0) toBoard(sl);
        index.set(pieceNow());
        if (minedDirty && sl.getGameTime() % MINED_SYNC == 0) mapDirty = true; // #534: the blocks mined per chunk
        if (mapDirty) {
            mapDirty = false;
            minedDirty = false;
            map.set(mapTag());
        }
        layer.set(cursor.started() ? cursor.y : 0);
        costNow.set(costPerBlock());
        frameState(sl, u);
        xpTick(sl); // #581
        headsFx(sl);
        tickets(sl, u, st);
    }

    // ------------------------------------------------------------------ part 3: the frame animation's state and events

    /**
     * The frame's state for the client: the piece at once when it changes (fill back to 0); the fill step and the power
     * flag at most every {@link QuarryFrame#SYNC_GAP} ticks. No job: the frame is cleared (a finished job keeps its last
     * piece, so the client folds it into the controller).
     */
    private void frameState(ServerLevel sl, QuarryMath.Tuning u) {
        Plan pl = plan;
        if (!jobOn.get()) {
            if (!finished.get()) frameOff();
            return;
        }
        if (pl == null || cursor.index >= pl.total() && extraHeads.isEmpty()) return; // the last piece just done: kept until it finishes
        long now = sl.getGameTime();
        Part part = cursor.index < pl.total() ? pl.part(cursor.index) : framePart;
        if (part == null) part = firstExtraStrip(pl); // the built-in head done before it named a piece: an Extra Head's strip
        if (part == null) return;
        boolean due = QuarryFrame.due(now, frameSent, QuarryFrame.SYNC_GAP);
        boolean newMain = !samePart(part, framePart);
        if (newMain || cursor.index != frameIndex) {
            framePart = part;
            frameIndex = cursor.index;
            CompoundTag t = new CompoundTag();
            t.putInt("x0", part.x0());
            t.putInt("z0", part.z0());
            t.putInt("x1", part.x1());
            t.putInt("z1", part.z1());
            t.putInt("top", part.top());
            t.putInt("bottom", part.bottom());
            t.putInt("i", cursor.index);
            frame.set(t);
            if (newMain) {
                dev.restjack.draconicascension.ManagedBytes.set(fill, 0);
                frameSent = now;
                return;
            }
        }
        if (!due) return;
        Part mine = cursor.index < pl.total() ? headPart(pl.part(cursor.index), 0) : null; // #520: the built-in head's strip
        int f = cursor.started() && mine != null ? QuarryFrame.fillStep(cursor.top, mine.bottom(), cursor.y, cursor.cell, mine.cells()) : fill.get();
        double speed = QuarryMath.speed(u, tier) * QuarryModules.speedFactor(effects(), activeModules());
        boolean low = QuarryFrame.lowPower(lowPower.get(), energy.getOPStored(), costPerBlock(), speed);
        if (f == fill.get() && low == lowPower.get()) return;
        dev.restjack.draconicascension.ManagedBytes.set(fill, f);
        if (low != lowPower.get()) lowPower.set(low);
        frameSent = now;
    }

    /** {@code a.equals(b)} for a piece, field by field (a record's own equals is slow to call every tick). */
    private static boolean samePart(Part a, @Nullable Part b) {
        return a == b || b != null && a.x0() == b.x0() && a.z0() == b.z0() && a.x1() == b.x1() && a.z1() == b.z1()
                && a.top() == b.top() && a.bottom() == b.bottom() && a.cx() == b.cx() && a.cz() == b.cz();
    }

    /** The built-in head's piece index the frame tag names now. */
    private int frameIndex = -1;

    /** The first Extra Head's strip of the piece it works on (the frame's piece once the built-in head is done); null: none. */
    private @Nullable Part firstExtraStrip(Plan pl) {
        for (int h = 1; h < heads(); h++) {
            QuarryMath.Cursor c = head(h);
            Part o = c.index < pl.total() ? headPart(pl.part(c.index), h) : null;
            if (o != null) return o;
        }
        return null;
    }

    /** GameTests: head {@code h}'s strip of the piece it works on now (the whole piece with one head); null: none. */
    @Nullable Part headStrip(int h) {
        Plan pl = plan;
        QuarryMath.Cursor c = head(h);
        return pl == null || c.index >= pl.total() ? null : headPart(pl.part(c.index), h);
    }

    private void frameOff() {
        framePart = null;
        frameIndex = -1;
        if (!frame.get().isEmpty()) frame.set(new CompoundTag());
        dev.restjack.draconicascension.ManagedBytes.set(fill, 0);
        if (lowPower.get()) lowPower.set(false);
    }

    /** The piece the client's frame shows: {x0, z0, x1, z1, top, bottom, i}, or null without one. */
    public static int @Nullable [] framePiece(CompoundTag t) {
        if (t.isEmpty()) return null;
        return new int[]{t.getIntOr("x0", 0), t.getIntOr("z0", 0), t.getIntOr("x1", 0), t.getIntOr("z1", 0), t.getIntOr("top", 0),
                t.getIntOr("bottom", 0), t.getIntOr("i", 0)};
    }

    /** An ore was mined at {@code at}: a flash for the players near it, at most one every {@link QuarryFrame#ORE_GAP} ticks. */
    private void oreFx(ServerLevel sl, BlockPos at) {
        testOres++;
        long now = sl.getGameTime();
        if (!QuarryFrame.due(now, oreSent, QuarryFrame.ORE_GAP)) return;
        oreSent = now;
        testOreFx++;
        var c = at.getCenter();
        double r = QuarryFrame.FX_RANGE * QuarryFrame.FX_RANGE;
        codechicken.lib.packet.PacketCustom packet = null;
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(c) > r) continue;
            if (packet == null) packet = sendPacketToClient(out -> out.writeLong(at.asLong()), PKT_FX_ORE);
            packet.sendToPlayer(p);
        }
    }

    /**
     * #526: head {@code h} mines {@code state} at {@code at}: it is that head's block now ({@link #headsFx}), and the
     * players near hear its own break sound and see its break effect (the client plays both at the quarry's Sound
     * volume), at most once every {@link QuarryFrame#BREAK_GAP} ticks a head.
     */
    private void breakFx(ServerLevel sl, int h, BlockPos at, BlockState state) {
        long now = sl.getGameTime();
        int k = Math.max(0, Math.min(h, headAt.length - 1));
        headAt[k] = at.asLong();
        headAtTick[k] = now;
        headState[k] = Block.getId(state);
        headRestoring[k] = false; // #574
        // #557: a head at work gets its break effect in its heads update ({@link #headsFx}), on the block its beams aim at
        if (jobOn.get() && k < heads()) return;
        if (!QuarryFrame.due(now, breakSent[k], QuarryFrame.BREAK_GAP)) return;
        breakSent[k] = now;
        testBreakFx++;
        var c = at.getCenter();
        double r = QuarryFrame.BREAK_RANGE * QuarryFrame.BREAK_RANGE;
        int id = Block.getId(state);
        codechicken.lib.packet.PacketCustom packet = null;
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(c) > r) continue;
            if (packet == null) packet = sendPacketToClient(out -> out.writeLong(at.asLong()).writeInt(id), PKT_FX_BREAK);
            packet.sendToPlayer(p);
        }
    }

    /**
     * #526: each head's block ({@link QuarryFrame#headBlocks}) to the players near the controller or a head, when it
     * changed and at most every {@link QuarryFrame#HEAD_GAP} ticks: one packet with a block a head (3 at most).
     */
    private void headsFx(ServerLevel sl) {
        long now = sl.getGameTime();
        if (!QuarryFrame.due(now, headsSent, QuarryFrame.HEAD_GAP)) return;
        long[] at = QuarryFrame.headBlocks(headAt, headAtTick, jobOn.get() ? heads() : 0, now);
        int[] breaks = QuarryFrame.breaksWith(at, headState, breakSent, now); // #557
        boolean anyBreak = false;
        for (int k = 0; k < breaks.length; k++)
            if (breaks[k] != 0) {
                breakSent[k] = now;
                headState[k] = 0; // played once
                testBreakFx++;
                anyBreak = true;
            }
        boolean[] rest = new boolean[at.length]; // #574
        for (int k = 0; k < at.length; k++) rest[k] = at[k] != QuarryFrame.NO_HEAD && headRestoring[k];
        if (Arrays.equals(at, headsNow) && Arrays.equals(rest, restoringNow) && !anyBreak) return;
        headsNow = at;
        restoringNow = rest;
        headsSent = now;
        testHeadsSent++;
        double r = QuarryFrame.FX_RANGE * QuarryFrame.FX_RANGE;
        codechicken.lib.packet.PacketCustom packet = null;
        for (ServerPlayer p : sl.players()) {
            boolean near = p.distanceToSqr(worldPosition.getCenter()) <= r;
            for (int k = 0; k < at.length && !near; k++)
                near = at[k] != QuarryFrame.NO_HEAD && p.distanceToSqr(BlockPos.of(at[k]).getCenter()) <= r;
            if (!near) continue;
            if (packet == null) packet = sendPacketToClient(out -> {
                out.writeByte(at.length);
                for (int k = 0; k < at.length; k++) // #557: and its break effect (0 none); #574: and whether it puts land back
                    out.writeLong(at[k]).writeInt(breaks[k]).writeBoolean(rest[k]);
            }, PKT_FX_HEADS);
            packet.sendToPlayer(p);
        }
    }

    /** #574: which heads were last said to put land back (GameTests). */
    public boolean[] headsRestoringNow() {
        return restoringNow.clone();
    }

    /** #526: the blocks the heads were last said to mine (GameTests). */
    public long[] headBlocksNow() {
        return headsNow.clone();
    }

    /** The job finished: the green fold and the beacon for the players near the controller (once a job). */
    private void finishFx(ServerLevel sl) {
        testFinishFx++;
        var c = worldPosition.getCenter();
        double r = 4 * QuarryFrame.FX_RANGE * QuarryFrame.FX_RANGE; // twice the range: the beacon is seen from far
        codechicken.lib.packet.PacketCustom packet = null;
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(c) > r) continue;
            if (packet == null) packet = sendPacketToClient(out -> {}, PKT_FX_FINISH);
            packet.sendToPlayer(p);
        }
    }

    private State work(ServerLevel sl, QuarryMath.Tuning u) {
        if (!formed.get()) return State.NOT_FORMED;
        if (!pending.isEmpty() && sl.getGameTime() % 10 == 0) flush(sl);
        if (!featureOn()) return State.FEATURE_OFF;
        Plan pl = plan();
        if (!jobOn.get() || pl == null) return finished.get() ? State.FINISHED : State.IDLE;
        showChunk(pl); // #528: also while stopped or waiting, so a reloaded job names its chunk (it was 0, 0 until it mined)
        if (!running.get()) return State.STOPPED;
        if (!redstoneRuns() || weavePause > 0) return State.REDSTONE; // #515: paused, the job kept; the mined chunk lets go (tickets); #669: or by the Weave
        boolean online = ownerOnline(sl);
        if (u.onlyOwnerOnline() && !online) {
            QuarryTickets.sleep(sl, worldPosition, owner.get());
            return State.OWNER_AWAY;
        }
        if (forgotten(online, u)) {
            QuarryTickets.sleep(sl, worldPosition, owner.get());
            return State.FORGOTTEN;
        }
        QuarryTickets.awake(worldPosition, owner.get());
        if (!pending.isEmpty() && !flush(sl) && !filling()) { // #527: a fill uses the held items first, so it never waits for room
            Arrays.fill(budgets, 0);
            return State.OUTPUT_FULL;
        }
        QuarryModules.Active m = activeModules();
        if (jobDrain() && !m.liquidVoid()) { // #516: Liquid Void taken out or switched off: Drain only stops rather than dig
            running.set(false);
            reply("drain_needs_void");
            setChanged();
            return State.STOPPED;
        }
        syncHeads(pl, m);
        FakePlayer as = asOwner(sl);
        // #572: the heads share the quarry's speed, each one past the first adding extraHeadPercent of it
        double speed = QuarryMath.perHead(QuarryMath.speed(u, tier) * QuarryModules.speedFactor(effects(), m), heads(), extraHeadPercent());
        speed *= throttleFactor(sl, speed); // #520 options 5 and 6: Auto-throttle and the Power cap slow it, never speed it up
        if (allDone(pl)) {
            if (onlyJob && restoreWanted(m)) { // #519: Restore only: each piece's shape first
                State w = prepOnly(sl, pl);
                if (w != null) return w;
            }
            long plugCost = QuarryMath.cost(u, tier, 0);
            if (clearPlugs(sl, m, as, plugCost, null) != null) {
                Arrays.fill(budgets, 0);
                return State.NO_POWER;
            }
            if (restoreWanted(m)) {
                if (!records.isEmpty()) { // #511 follow-up: the restore pass (#517: what As it digs left), then the end
                    // #593: each head fills its own piece at its own speed, so the total is the speed the quarry digs
                    State r = restorePass(sl, u, pl, as, speed);
                    if (r != null) return r;
                }
                if (flatJob()) ok(flatDeep > 0 ? "flatten.done.deep" : "flatten.done", NumberFormat.full(mined.get()), NumberFormat.full(restorePlaced),
                        NumberFormat.full(flatDeep), flatCap()); // #586
                else if (restorePlaced > 0) ok("restore.done", NumberFormat.full(restorePlaced));
            }
            if (flatJob()) {} // #586: its own end message above
            else if (restorePlaced == 0 && (plugsMined > 0 || !made.isEmpty()))
                ok("plugs", NumberFormat.full(plugsMined), NumberFormat.full(made.size())); // #519: the rule, said once
            else if (restorePlaced == 0 && swept > 0) ok("swept", NumberFormat.full(swept)); // #570
            return finish(sl);
        }
        if (!onlyJob && pending.isEmpty() && Math.floorMod(sl.getGameTime() + worldPosition.asLong(), QuarryMath.PICKUP_TICKS) == 0)
            pickUp(sl, pl, m); // #588
        int percent = QuarryModules.percent(moduleCosts(), m);
        State out = null;
        boolean shown = false, shared = stripFill(); // #595: the heads fill the piece they shared, each its strip
        long missing = 0;
        boolean noBlocks = false;
        for (int h = 0; h < heads(); h++) {
            QuarryMath.Cursor c = head(h);
            if (c.index >= pl.total()) continue;
            if (shared && stripFillWait(h)) continue; // #595: its strip is filled: it waits for the others, says nothing
            if (!shown) { // the Jobs tab shows the first head at work
                Part p = pl.part(c.index);
                chunkX.set(p.cx());
                chunkZ.set(p.cz());
                shown = true;
            }
            State s = mineHead(sl, u, pl, m, c, h, as, speed, percent);
            if (s == State.NO_POWER || s == State.OUTPUT_FULL) return s; // the whole quarry waits
            if (shared && s == State.NO_BLOCKS) { // #595: that head waits for blocks, the others go on
                missing += fillMissing[h];
                noBlocks = true;
            }
            if (shared) { // #595: a head putting land back wins, as in the pass after the job
                if (out == null || s == State.RESTORING || out != State.RESTORING && (s == State.RUNNING || s == State.LOADING && out != State.RUNNING)) out = s;
            } else if (out == null || s == State.RUNNING || s == State.LOADING && out != State.RUNNING) out = s;
        }
        if (noBlocks) restoreMissing = (int) Math.min(Integer.MAX_VALUE, missing); // #595: the spots all heads wait on
        return out == null ? State.RUNNING : out;
    }

    /**
     * #528: the chunk the Jobs tab and the status line name: the first head's piece that is not done. Not saved: worked
     * out again from the job after loading; after the job, the restore pass's piece ({@link #fillStep} names it while it works).
     */
    private void showChunk(Plan pl) {
        for (int h = 0; h < heads(); h++) {
            QuarryMath.Cursor c = head(h);
            if (c.index < 0 || c.index >= pl.total()) continue;
            Part p = pl.part(c.index);
            if (chunkX.get() != p.cx()) chunkX.set(p.cx());
            if (chunkZ.get() != p.cz()) chunkZ.set(p.cz());
            return;
        }
        if (restoreIndex < 0) return;
        for (int h = 0; h < heads(); h++) { // the restore pass after the job: the first head's piece (#593)
            int i = passPiece[h];
            if (i < 0 || i >= pl.total()) continue;
            Part p = pl.part(i);
            if (chunkX.get() != p.cx()) chunkX.set(p.cx());
            if (chunkZ.get() != p.cz()) chunkZ.set(p.cz());
            return;
        }
    }

    /**
     * One head's work this tick on its piece: the piece's top found (with the Ore Scanner, its ores counted first and a
     * piece with none skipped), then blocks mined top down while its budget lasts. Part 4b: Clean Cut,
     * Auto-Smelt, Lava to Power, Rift Output (in {@link #flush}). #516: before a layer is mined, its liquid pass
     * ({@link #liquidPass}) makes the water and lava in it and in the layer above solid (or pumps it away), so nothing
     * pours into the pit; liquid met later (it flowed in from outside the area) is handled the same way where the head
     * reaches it. Drain only: the pass is all it does, each layer is then skipped whole.
     */
    private State mineHead(ServerLevel sl, QuarryMath.Tuning u, Plan pl, QuarryModules.Active m, QuarryMath.Cursor c, int h, FakePlayer as,
                           double speed, int percent) {
        if (headRestore[h] >= 0) // #517: chunk by chunk, the piece it mined first (#595: shared, its own strip at its own speed)
            return restoreHead(sl, u, pl, m, c, h, as, speed);
        if (stripFillWait(h) || (stripDone & 1 << h) != 0) return State.RUNNING; // #520: waits for the others
        int i = c.index;
        Part part = pl.part(i);
        Part strip = headPart(part, h); // #520: its own strip of the piece the heads share
        if (strip == null) { // the piece is too narrow for this head: it waits for the next one
            pieceMined(sl, part, c, i, pl, m, h);
            return State.RUNNING;
        }
        c.shape(strip);
        int cx = part.cx(), cz = part.cz();
        if (!sl.hasChunk(cx, cz)) return State.LOADING;
        int bottom = part.bottom();
        if (!c.started()) {
            int top = top(sl, strip);
            // part 4b: the pre-pass; #540: not in a Tunnel, whose pieces must all be dug for its floor and lights
            // #586: nor in a Flatten, whose pieces are all filled
            if (m.has(QuarryModules.Kind.ORE_SCANNER) && mapOres(i) < 0 && jobMode.get() != QuarryMath.TUNNEL && jobMode.get() != QuarryMath.FLAT) {
                int ores = QuarryWorld.ores(sl, part, top(sl, part));
                setMapOres(i, ores);
                testScanned++;
                if (ores == 0) {
                    setMapState(i, MAP_SKIPPED);
                    if (extraHeads.isEmpty()) {
                        c.nextChunk();
                        claim(c, pl);
                    } else { // #520: the whole piece is skipped, for every head
                        cursor.nextChunk();
                        claim(cursor, pl);
                        followShared();
                    }
                    return State.RUNNING;
                }
            }
            if (flatJob() && !records.has(i)) recordLevel(sl, part, i); // #586: kept even when nothing is above the level
            if (!c.begin(top, bottom)) { // nothing above the floor: on to the next chunk
                pieceMined(sl, part, c, i, pl, m, h);
                return State.RUNNING;
            }
            // #511 follow-up: the ground before any of it is mined, for the restore pass (a piece given back keeps its first)
            // #519: kept for every dig of a Box or Lane, so Restore now can fill it back later
            if ((restoreWanted(m) || keepsGround()) && !records.has(i)) records.record(sl, part, i);
            setMapState(i, MAP_WORKING);
        }
        budgets[h] = Math.min(budgets[h] + speed, Math.max(20, speed + 20));
        if (budgets[h] < 20) return State.RUNNING;
        BlockPos at = new BlockPos(cx << 4, 0, cz << 4);
        if (QuarryWorld.chunkGuarded(sl, at, owner.get())) return State.PROTECTED;
        long cost = QuarryModules.withPercent(QuarryMath.cost(u, tier, distance(part)), percent);
        boolean lavaPower = m.has(QuarryModules.Kind.LAVA_POWER), cleanCut = m.has(QuarryModules.Kind.CLEAN_CUT);
        int[] box = areaBox(pl); // #516: always, for the liquid seal at the edge (#530: and the top under sand or gravel)
        // #519: the seal also goes against liquid in the area's pieces not mined yet, so none runs into this pit; those
        // inner seals are mined at the end once nothing feeds them (clearPlugs); #520: and against liquid in another
        // head's strip of this piece, which that head has not reached yet
        int[] pieceBox = {strip.x0(), box[1], strip.z0(), strip.x1(), box[4], strip.z1()};
        boolean drain = jobDrain(), keep = keepFinds.get();
        List<net.minecraft.world.level.levelgen.structure.BoundingBox> kept = keepBoxes(sl, h, i, part); // #535
        long solid = QuarryMath.solidifyCost(cost, effects().solidifyPercent());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int scanned = 0; scanned < SCAN_PER_TICK && budgets[h] >= 20; scanned++) {
            if (behind(h, c)) return State.RUNNING; // #557: waits for a head still on a higher layer of the piece
            long layer = layerKey(i, c.y);
            if (liquidDone[h] != layer) { // #516: the layer's liquid pass first
                State w = liquidPass(sl, strip, c.y, h, m, box, cost, solid, as);
                if (w != null) return w;
                liquidDone[h] = layer;
                if (budgets[h] < 20) return State.RUNNING;
            }
            if (drain) { // #516 Drain only: the pass cleared the layer, nothing else is mined
                if (c.skipLayer(bottom)) {
                    pieceMined(sl, part, c, i, pl, m, h);
                    return State.RUNNING;
                }
                continue;
            }
            pos.set((cx << 4) + c.localX(), c.y, (cz << 4) + c.localZ());
            if (!sl.getWorldBorder().isWithinBounds(pos)) return State.BORDER;
            BlockState bs = sl.getBlockState(pos);
            boolean own = ownBlock(pos);
            // #516: liquid that came in after the pass (from outside the area) is handled where the head meets it
            QuarryMath.LiquidStep ls = own ? QuarryMath.LiquidStep.NONE : liquidStep(sl, pos, bs, m, box);
            if (ls.solid()) {
                if (sl.getServer().isUnderSpawnProtection(sl, pos, as) || QuarryWorld.cancelled(sl, pos, bs, as)) return State.PROTECTED; // #632
                State w = solidify(sl, pos.immutable(), bs, ls, m, cost, solid);
                if (w != null) return w;
                budgets[h] -= 20;
                bs = sl.getBlockState(pos);
                ls = QuarryMath.LiquidStep.NONE;
                if (budgets[h] < 20) return State.RUNNING; // mined next tick
            }
            boolean lava = ls == QuarryMath.LiquidStep.POWER;
            boolean liquid = lava || ls == QuarryMath.LiquidStep.VOID;
            if (!own && !liquid && !besideSelf(pos)) { // #535: a spawner, storage or a geode goes on the Finds list (part 5 stopped here)
                String kind = QuarryWorld.findAt(sl, pos, bs);
                if (kind != null) addFind(sl, kind, findKey(kind, pos, cx, cz), bs.getBlock().getDescriptionId(), pos.immutable());
            }
            // #535: Keep structures and geodes leaves structure pieces, geodes and dungeon walls
            boolean skip = !liquid && (own || QuarryWorld.skipped(sl, pos, bs));
            boolean keptPart = !liquid && !skip && keep && QuarryWorld.kept(sl, pos, bs, kept, keepCache);
            boolean step = skip || keptPart;
            if (keptPart && flatJob()) // #586: a kept part sticks up out of the flat site: on the Finds list (once a chunk)
                addFind(sl, "above", "above:" + ChunkPos.pack(cx, cz), bs.getBlock().getDescriptionId(), pos.immutable());
            // #530 (was the Safe Edges module): a block on the area's top layer with sand or gravel right above it stays,
            // so nothing falls into the pit; with Clean Cut on it is mined and stone goes back under the sand instead
            if (!step && !cleanCut && QuarryWorld.underFalling(sl, pos, box)) {
                step = true;
                testEdgeKept++;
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
                    pieceMined(sl, part, c, i, pl, m, h);
                    return State.RUNNING;
                }
                continue;
            }
            // #632: Liquid Void and Lava to Power ask the protection mods too, as mining the block would
            if (sl.getServer().isUnderSpawnProtection(sl, pos, as) || QuarryWorld.cancelled(sl, pos, bs, as)) return State.PROTECTED;
            long need = seal == null ? cost : cost + solid;
            if (need > 0 && energy.getOPStored() < need) {
                Arrays.fill(budgets, 0);
                return State.NO_POWER;
            }
            BlockPos p = pos.immutable();
            if (liquid) { // part 4a Liquid Void: a source to a tank touching a casing when one takes it, else cleared; costs as a block
                if (lava) pumpLava(sl, p); // part 4b Lava to Power
                else clearLiquid(sl, p, bs);
                if (cost > 0) energy.modifyEnergyStored(-cost);
                budgets[h] -= 20;
                setChanged();
                if (c.advance(bottom)) {
                    pieceMined(sl, part, c, i, pl, m, h);
                    return State.RUNNING;
                }
                continue;
            }
            ItemStack tool = QuarryWorld.tool(sl, m.fortune(), m.silk(), m.shears() && dev.restjack.draconicascension.laserdrill.LaserShears.shearable(bs));
            List<ItemStack> drops = new ArrayList<>(QuarryWorld.drops(sl, p, bs, as, tool));
            boolean ore = bs.is(Tags.Blocks.ORES);
            if (m.has(QuarryModules.Kind.XP_COLLECTOR)) collectXp(sl, p, bs, as, tool); // #581
            breakFx(sl, h, p, bs); // #526: the block's own break effect and sound, and the head's block
            sl.removeBlock(p, false);
            made.remove(p.asLong()); // #519
            if (cost > 0) energy.modifyEnergyStored(-cost);
            mined.set(mined.get() + 1);
            if (mapMined != null && i >= 0 && i < mapMined.length) { // #534
                mapMined[i]++;
                minedDirty = true;
            }
            budgets[h] -= 20;
            if (testLog != null) testLog.add(p);
            if (ore) oreFx(sl, p);
            if (ore) tallyOre(bs); // #582
            if (ore && m.has(QuarryModules.Kind.AUTO_SMELT)) testSmelted += smelt(sl, drops); // part 4b Auto-Smelt
            var rules = m.filter() ? filterRules() : null;
            for (ItemStack d : drops) {
                if (d.isEmpty()) continue;
                if (filterVoids(rules, m, d)) { // #580: Void boxes and Trash
                    testFiltered += d.getCount();
                    tally.voided(d.getCount()); // #582
                    tallyDirty = true;
                    continue;
                }
                dropped(m, d); // to Output (#527: the fill takes its dirt and stone back from there)
            }
            if (cleanCut) cleanCut(sl, p); // part 4b Clean Cut
            if (seal != null && sl.getBlockState(p).isAir()) { // #516: the edge sealed
                sl.setBlock(p, seal, Block.UPDATE_ALL);
                if (solid > 0) energy.modifyEnergyStored(-solid);
                made.add(p.asLong()); // #519
                testSealed++;
            }
            boolean room = flush(sl);
            boolean done = c.advance(bottom);
            if (done) pieceMined(sl, part, c, i, pl, m, h);
            setChanged();
            if (!room) return State.OUTPUT_FULL;
            if (done) return State.RUNNING;
        }
        return State.RUNNING;
    }

    // ------------------------------------------------------------------ part 4b: heads

    /** The lowest piece a head still works on (the Jobs tab's "chunk n of m"). */
    private int pieceNow() {
        int i = cursor.index;
        for (QuarryMath.Cursor c : extraHeads) i = Math.min(i, c.index);
        return i;
    }

    /** Heads in use (#554: the Heads setting, 1 to {@link #maxHeads}): the built-in one and each Extra Head used (client and server). */
    public int activeHeads() {
        return Math.max(1, Math.min(activeModules().heads(), QuarryMath.HEADS[QuarryMath.t(tier)]));
    }

    /** Heads at work now: the built-in one and the extra ones. */
    public int heads() {
        return 1 + extraHeads.size();
    }

    /** Head {@code h}'s cursor (0: the built-in one). */
    QuarryMath.Cursor head(int h) {
        return h == 0 ? cursor : extraHeads.get(h - 1);
    }

    /** The piece each head works on, built-in head first ({@code total} for one with nothing left). GameTests and the frame. */
    public int[] headPieces() {
        int[] out = new int[heads()];
        for (int h = 0; h < out.length; h++) out[h] = head(h).index;
        return out;
    }

    /** #520: head {@code h}'s strip of piece {@code part} (the whole piece with one head); null when it has none. */
    private @Nullable Part headPart(Part part, int h) {
        return extraHeads.isEmpty() ? h == 0 ? part : null : QuarryMath.strip(part, h, heads());
    }

    /** #595: the piece each head fills back As it digs (-1: none), for the heads at work (GameTests). */
    public int[] stripFillPieces() {
        return Arrays.copyOf(headRestore, Math.min(heads(), headRestore.length));
    }

    /** #595: the heads share a piece (#520) and fill it back, each its own strip (As it digs, Flatten). */
    private boolean stripFill() {
        if (splitN == 0 || extraHeads.isEmpty()) return false;
        for (int g = 0; g < heads() && g < headRestore.length; g++) if (headRestore[g] >= 0) return true;
        return false;
    }

    /** #595: head {@code h} has filled its strip (or has none) while the others still fill theirs: it waits. */
    private boolean stripFillWait(int h) {
        return h < headRestore.length && headRestore[h] < 0 && stripFill();
    }

    /**
     * #595: every head of the shared piece {@code i} fills back the strip it mined ({@link #headPart}), from the bottom, at
     * its own speed with its own budget; a head with no strip waits. Only air is filled, so a strip cut again for another
     * number of heads carries on from the bottom.
     */
    private void stripFillStart(Part part, int i) {
        for (int g = 0; g < headRestore.length; g++) {
            boolean has = g < heads() && headPart(part, g) != null;
            headRestore[g] = has ? i : -1;
            headRestoreY[g] = Integer.MIN_VALUE;
            headCopy[g] = null;
            headCopyPiece[g] = -1;
            fillWait[g] = false;
            if (has) budgets[g] = 0;
        }
        setChanged();
    }

    /**
     * #557: head {@code h} (cursor {@code c}) is a layer ahead of another head of the shared piece: it waits until that
     * one has mined down to its layer, so the heads go down together and the pit floor stays even (a head whose strip
     * starts lower waits for the others to come down to it). A head whose strip is done, or not started, holds no one up.
     */
    private boolean behind(int h, QuarryMath.Cursor c) {
        if (extraHeads.isEmpty()) return false;
        for (int g = 0; g < heads(); g++) {
            if (g == h || (stripDone & 1 << g) != 0) continue;
            QuarryMath.Cursor o = head(g);
            if (o.index == c.index && o.started() && o.y > c.y) return true;
        }
        return false;
    }

    /** #520: every head on the built-in head's piece, each to find its strip's top again; no strip done. */
    private void followShared() {
        for (int h = 0; h < heads(); h++) {
            QuarryMath.Cursor c = head(h);
            if (c != cursor) c.index = cursor.index;
            c.top = QuarryMath.Cursor.UNSET;
            c.y = 0;
            c.cell = 0;
        }
        stripDone = 0;
        Arrays.fill(liquidDone, Long.MIN_VALUE);
    }

    /** The next piece no head has had yet (a piece given back by a removed head first). */
    private int nextFree(Plan pl) {
        if (!redo.isEmpty()) return redo.removeFirst();
        return nextPiece < pl.total() ? nextPiece++ : pl.total();
    }

    /** A head that finished its piece takes the next free one (one head: simply the next one). */
    private void claim(QuarryMath.Cursor c, Plan pl) {
        c.index = nextFree(pl);
        c.top = QuarryMath.Cursor.UNSET;
    }

    /**
     * Keeps as many heads as the active modules give (the tier's {@link QuarryMath#HEADS} at most): a new head takes the
     * next free piece; a head taken away gives its piece back, to be mined again from its top. An idle head takes back a
     * given-back piece.
     */
    private void syncHeads(Plan pl, QuarryModules.Active m) {
        int want = Math.max(0, Math.min(m.heads(), QuarryMath.HEADS[QuarryMath.t(tier)]) - 1);
        if (splitN != 0) { // #520: the heads share the built-in head's piece, each its own strip
            if (extraHeads.size() == want && splitN == 1 + want) {
                if (cursor.index >= pl.total() && !redo.isEmpty()) {
                    claim(cursor, pl);
                    followShared();
                }
                return;
            }
            while (extraHeads.size() > want) extraHeads.removeLast();
            while (extraHeads.size() < want) extraHeads.add(new QuarryMath.Cursor());
            if (cursor.index >= pl.total() && !redo.isEmpty()) claim(cursor, pl);
            followShared(); // the strips are cut again for the heads now: each finds its strip's top (what is mined is air)
            splitN = heads();
            int fi = -1; // #595: a piece being filled back: its strips are cut again too, each filled from the bottom
            for (int v : headRestore) if (v >= 0 && v < pl.total()) fi = v;
            if (fi >= 0) {
                cursor.index = fi;
                for (int g = 1; g < heads(); g++) head(g).index = fi;
                stripFillStart(pl.part(fi), fi);
            }
            setChanged();
            return;
        }
        // #520: a save from before, each head on its own chunk: the Extra Heads give their pieces back (as when taken
        // out), then all the heads come to the built-in head's piece
        while (!extraHeads.isEmpty()) {
            int h = extraHeads.size();
            QuarryMath.Cursor gone = extraHeads.removeLast();
            if (headRestore[h] >= 0) { // #517: mined, not yet filled: its ground stays kept for the pass at the end
                setMapState(headRestore[h], MAP_DONE);
                headRestore[h] = -1;
                headCopy[h] = null;
                continue;
            }
            if (gone.index < pl.total() && gone.index != cursor.index) { // mined again from its top (what is mined is air)
                redo.addFirst(gone.index);
                setMapState(gone.index, MAP_WAITING);
            }
        }
        splitN = 1; // the built-in head's walk was its whole piece: the strips are cut next, if there are Extra Heads
        syncHeads(pl, m);
    }

    private boolean allDone(Plan pl) {
        if (!redo.isEmpty() || nextPiece < pl.total()) return false;
        for (int h = 0; h < heads(); h++) if (head(h).index < pl.total()) return false;
        return true;
    }

    /** A head finished piece {@code i}: the tunnel's floor and lights, Mob Guard, the map; then the head takes the next piece. */
    private void pieceDone(ServerLevel sl, Part part, QuarryMath.Cursor c, int i, Plan pl, QuarryModules.Active m) {
        if (!jobDrain()) { // #516: Drain only digs nothing, so it lays no floor and lights nothing
            afterPart(sl, part);
            if (m.has(QuarryModules.Kind.MOB_GUARD)) mobGuard(sl, part);
        }
        setMapState(i, MAP_DONE);
        claim(c, pl);
        if (c == cursor && !extraHeads.isEmpty()) followShared(); // #520: the heads go on to the next piece together
    }

    // ------------------------------------------------------------------ #511 follow-up: the restore pass

    /**
     * The Restore module is on and this job puts the land back: a fill (the Restore button), or a dig with Put land back
     * As it digs (#527 redesign); not with Drain only (nothing is dug out) or in a Tunnel.
     */
    private boolean restoreWanted(QuarryModules.Active m) {
        if (flatJob()) return !onlyJob && !jobDrain(); // #586: a Flatten's fill is built in (no Restore module)
        return m.restore() && (onlyJob || restoreSettings().asItDigs()) && !jobDrain() && job != null
                && job.mode() != QuarryMath.TUNNEL;
    }

    /** #527: a fill is under way (a fill job, a head filling its piece back, or the pass at the end). */
    private boolean filling() {
        if (onlyJob || restoreIndex >= 0) return true;
        for (int h : headRestore) if (h >= 0) return true;
        return false;
    }

    /** #519: a job that digs a Box or a Lane (not Drain only, Restore only or a Tunnel): its ground is kept. */
    private boolean keepsGround() {
        return job != null && job.mode() != QuarryMath.TUNNEL && job.mode() != QuarryMath.FLAT && !jobDrain() && !onlyJob; // #586: a Flatten keeps its level, not the ground
    }

    /** #517: the Restore tab's settings. */
    public QuarryRestoreSettings restoreSettings() {
        return restoreOf(restoreSet.get());
    }

    /**
     * #527 redesign: the settings as a tag: put (Put land back), with (Fill with). Older tags (#517 and #527 before the
     * redesign) had mat, sw, src, res, time and fill instead; {@link #load} maps them ({@link QuarryRestoreSettings#legacy}).
     */
    public static CompoundTag restoreTag(QuarryRestoreSettings s) {
        CompoundTag t = new CompoundTag();
        t.putByte("put", (byte) s.putBack());
        t.putByte("with", (byte) s.fillWith());
        return t;
    }

    public static QuarryRestoreSettings restoreOf(CompoundTag t) {
        QuarryRestoreSettings d = QuarryRestoreSettings.DEFAULT;
        return new QuarryRestoreSettings(t.getByteOr("put", (byte) d.putBack()), t.getByteOr("with", (byte) d.fillWith()));
    }

    /** #527 redesign: a settings tag from before the redesign (no {@code put}). */
    static boolean oldRestoreTag(CompoundTag t) {
        return !t.contains("put");
    }

    /** #517 server: new Restore tab settings (any time; they take effect from the next block put back). Null when set. */
    public @Nullable String setRestore(@Nullable ServerPlayer p, QuarryRestoreSettings s) {
        if (p != null && !mayEdit(p)) return reply("locked");
        restoreSet.set(restoreTag(s));
        setChanged();
        return null;
    }

    public void requestRestore(QuarryRestoreSettings s) {
        sendPacketToServer(out -> out.writeCompoundNBT(restoreTag(s)), PKT_RESTORE_SET);
    }

    /** #517, #527 As it digs: each piece of a dig is filled right after it is mined, before the head moves on. */
    private boolean chunkRestore(QuarryModules.Active m) {
        return restoreWanted(m) && !onlyJob;
    }

    private static long[] newFxSent() {
        long[] a = new long[QuarryMath.HEADS[QuarryMath.CREATIVE]];
        Arrays.fill(a, Long.MIN_VALUE);
        return a;
    }

    private static int[] newPassY() {
        int[] a = new int[QuarryMath.HEADS[QuarryMath.CREATIVE]];
        Arrays.fill(a, Integer.MIN_VALUE);
        return a;
    }

    private static int[] newHeadRestore() {
        int[] a = new int[QuarryMath.HEADS[QuarryMath.CREATIVE]];
        Arrays.fill(a, -1);
        return a;
    }

    /** #519: the plugs mined in this job (for the end message). */
    private long plugsMined;
    /** #570: the blocks the end-of-piece sweeps mined in this job (for the end message). */
    private long swept;
    /** GameTests only (#570): sweeps run. */
    public int testSweeps;

    /**
     * #570: piece {@code i} is mined: one more look over it, top to bottom, and every block still standing that the dig
     * would have taken is mined (sand or gravel that fell in from above the area or off a kept structure, and strays).
     * What the dig leaves on purpose stays: kept structures and geodes, skipped blocks (block entities, unbreakable,
     * liquid), the quarry's own blocks and seals, a block with sand or gravel on it (the area's top layer, or Clean
     * Cut's stone) and an edge block holding back liquid. Each costs as a mined block, drops go to Output with the filter, with the break
     * effect. Stops when the store can't pay (what is left stays). Not for Drain only or a Restore only job.
     */
    private void sweep(ServerLevel sl, Part part, int i, Plan pl, QuarryModules.Active m) {
        if (jobDrain() || onlyJob || !sl.hasChunk(part.cx(), part.cz())) return;
        testSweeps++;
        FakePlayer as = asOwner(sl);
        long cost = QuarryModules.withPercent(QuarryMath.cost(tuning(), tier, distance(part)), QuarryModules.percent(moduleCosts(), m));
        boolean keep = keepFinds.get();
        List<net.minecraft.world.level.levelgen.structure.BoundingBox> kept = keepBoxes(sl, 0, i, part);
        int[] box = areaBox(pl);
        var chunk = sl.getChunk(part.cx(), part.cz());
        var rules = m.filter() ? filterRules() : null;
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
                    if (bs.isAir() || ownBlock(pos) || made.contains(pos.asLong()) || QuarryWorld.skipped(sl, pos, bs)) continue;
                    if (keep && QuarryWorld.kept(sl, pos, bs, kept, keepCache)) continue;
                    // under sand or gravel (the area's top layer, or what Clean Cut put back): it stays, so nothing falls; a
                    // stack that fell in goes from the top, so each one has air over it by the time the sweep gets to it
                    if (sl.getBlockState(pos.above()).getBlock() instanceof net.minecraft.world.level.block.FallingBlock) continue;
                    if (QuarryWorld.sealFor(sl, pos, box) != null) continue;
                    if (sl.getServer().isUnderSpawnProtection(sl, pos, as) || QuarryWorld.cancelled(sl, pos, bs, as)) continue;
                    if (cost > 0 && energy.getOPStored() < cost) {
                        flush(sl);
                        return;
                    }
                    BlockPos p = pos.immutable();
                    ItemStack tool = QuarryWorld.tool(sl, m.fortune(), m.silk(), m.shears() && dev.restjack.draconicascension.laserdrill.LaserShears.shearable(bs));
                    List<ItemStack> drops = new ArrayList<>(QuarryWorld.drops(sl, p, bs, as, tool));
                    breakFx(sl, 0, p, bs);
                    sl.removeBlock(p, false);
                    if (cost > 0) energy.modifyEnergyStored(-cost);
                    mined.set(mined.get() + 1);
                    if (mapMined != null && i >= 0 && i < mapMined.length) {
                        mapMined[i]++;
                        minedDirty = true;
                    }
                    swept++;
                    if (testLog != null) testLog.add(p);
                    if (bs.is(Tags.Blocks.ORES)) tallyOre(bs); // #582
                    for (ItemStack d : drops) {
                        if (d.isEmpty()) continue;
                        if (filterVoids(rules, m, d)) { // #580: Void boxes and Trash
                            tally.voided(d.getCount()); // #582
                            tallyDirty = true;
                            continue;
                        }
                        dropped(m, d);
                    }
                }
        }
        flush(sl);
        setChanged();
    }

    /**
     * #519: mines each plug this job made ({@link #made}) that no water or lava feeds any more (beside or above it,
     * {@link QuarryWorld#fed}): ice frozen inside the pit, or a seal whose liquid went away. A plug still holding back
     * liquid stays: that is the edge seal. Each costs {@code cost} like a mined block; drops go to Output. Only the plugs
     * in {@code only} when given. Returns NO_POWER when the store can't pay (the rest waits), else null.
     */
    private @Nullable State clearPlugs(ServerLevel sl, QuarryModules.Active m, FakePlayer as, long cost, @Nullable Part only) {
        if (made.isEmpty()) return null;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        var it = made.iterator();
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
            if (cost > 0 && energy.getOPStored() < cost) return State.NO_POWER;
            BlockPos p = q.immutable();
            for (ItemStack d : QuarryWorld.drops(sl, p, bs, as, QuarryWorld.tool(sl, m.fortune(), m.silk(), false))) dropped(m, d);
            breakFx(sl, 0, p, bs); // #526
            sl.removeBlock(p, false);
            if (cost > 0) energy.modifyEnergyStored(-cost);
            it.remove();
            plugsMined++;
            testPlugsMined++;
        }
        testPlugsKept = made.size();
        setChanged();
        return null;
    }

    /**
     * #588 (built in, the owner's pick): the loose items lying in each piece a head works on, inside the frame from the
     * piece's top down, go to Output like mined drops (the Filter's Void rules apply), about once a second. An item
     * still under its pickup delay, or only just dropped ({@link QuarryMath#pickable}), is left, so a player can still
     * throw things in on purpose.
     */
    private void pickUp(ServerLevel sl, Plan pl, QuarryModules.Active m) {
        var rules = m.filter() ? filterRules() : null;
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int h = 0; h < heads(); h++) {
            int i = head(h).index;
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
                testPickedUp += d.getCount();
                if (filterVoids(rules, m, d)) continue; // #580
                dropped(m, d);
            }
        }
        if (!pending.isEmpty()) flush(sl);
    }

    /** No restore pass: the kept ground and the pass's place go (the last pass's counts stay for the status until a new job). */
    private void endRestore() {
        records.clear();
        made.clear(); // #519: the plugs of the job go with it
        restoreIndex = -1;
        Arrays.fill(passPiece, -1);
        Arrays.fill(passY, Integer.MIN_VALUE);
        restoreCopy = null;
        restoreCopyPiece = -1;
        Arrays.fill(headRestore, -1);
        Arrays.fill(headCopy, null);
        Arrays.fill(headCopyPiece, -1);
    }

    /** The ground kept before mining (GameTests). */
    QuarryRestore.Records records() {
        return records;
    }

    /** Blocks the restore pass has put back this job (GameTests and the status). */
    public long restored() {
        return restorePlaced;
    }

    /** Spots the restore pass left open for want of dirt or stone this job (GameTests and the status). */
    public int restoreMissing() {
        return restoreMissing;
    }

    /**
     * #517: a head mined the last block of piece {@code i}. Chunk by chunk (with its ground kept), the head now fills the
     * piece back before it takes the next ({@link #restoreHead}); else on as before ({@link #pieceDone}).
     */
    private void pieceMined(ServerLevel sl, Part part, QuarryMath.Cursor c, int i, Plan pl, QuarryModules.Active m, int h) {
        if (!extraHeads.isEmpty()) { // #520: a head's strip is done; the piece is done once every head's is
            c.index = i;
            c.top = QuarryMath.Cursor.UNSET;
            stripDone |= 1 << h;
            setChanged();
            if (stripDone != (1 << heads()) - 1) return;
            stripDone = 0;
            c = cursor; // the built-in head carries the piece on (fills it back, or takes the next for them all)
            h = 0;
            c.index = i;
            c.top = QuarryMath.Cursor.UNSET;
        }
        sweep(sl, part, i, pl, m); // #570: what fell in or was left, before the piece is filled back or done
        if (chunkRestore(m) && records.has(i)) {
            // #519: the piece's plugs go before it is filled back (what the store can't pay for stays in the ground)
            clearPlugs(sl, m, asOwner(sl), QuarryMath.cost(tuning(), tier, distance(part)), part);
            // #577: the edge seals left stay known until the piece is filled back (where the water was, they go then)
            c.index = i; // the cursor stepped on (Cursor.nextChunk): it stays on the piece, so its chunk stays held
            c.top = QuarryMath.Cursor.UNSET;
            if (!extraHeads.isEmpty()) stripFillStart(part, i); // #595: each head fills back the strip it mined
            else {
                headRestore[h] = i;
                headRestoreY[h] = Integer.MIN_VALUE;
            }
            setChanged();
            return;
        }
        pieceDone(sl, part, c, i, pl, m);
    }

    /**
     * #517 chunk by chunk: head {@code h} fills back the piece it just mined, layer by layer from the bottom, at its own
     * mining speed and with its own budget, then the piece is done (Mob Guard's torches go on the filled ground) and the
     * head takes the next one. The piece's chunk ticket stays held all the while (the head still points at it).
     */
    private State restoreHead(ServerLevel sl, QuarryMath.Tuning u, Plan pl, QuarryModules.Active m, QuarryMath.Cursor c, int h, FakePlayer as, double speed) {
        int i = headRestore[h];
        Part part = pl.part(i);
        int[] cols = records.get(i);
        boolean shared = stripFill();
        if (cols == null) { // nothing kept (the controller moved): on
            if (shared) { // #595: for every head of the piece, once
                for (int g = 0; g < headRestore.length; g++) if (headRestore[g] == i) headRestore[g] = -1;
                c = cursor;
            }
            headRestore[h] = -1;
            pieceDone(sl, part, c, i, pl, m);
            return State.RUNNING;
        }
        Part mine = shared ? headPart(part, h) : part; // #595: its own strip of the piece the heads share
        if (mine == null) mine = part;
        int[] y = {headRestoreY[h]};
        State s = fillStep(sl, u, as, speed, mine, i, cols, h, y);
        headRestoreY[h] = y[0];
        if (s != null) return s;
        if (shared) { // #595: its strip is filled; the piece is done once every head's is
            headRestore[h] = -1;
            headCopy[h] = null;
            headCopyPiece[h] = -1;
            setChanged();
            for (int g = 0; g < heads() && g < headRestore.length; g++)
                if (headRestore[g] == i) {
                    testPiecesRestored[h]++;
                    return State.RESTORING;
                }
            c = cursor; // the last strip: the built-in head carries the piece on
        }
        putWater(sl, part, i, cols); // #577
        made.removeIf(k -> part.cx() == BlockPos.getX(k) >> 4 && part.cz() == BlockPos.getZ(k) >> 4); // the seals that stay
        records.remove(i);
        testPiecesRestored[h]++;
        headRestore[h] = -1;
        headCopy[h] = null;
        headCopyPiece[h] = -1;
        pieceDone(sl, part, c, i, pl, m);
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
    private @Nullable State restorePass(ServerLevel sl, QuarryMath.Tuning u, Plan pl, FakePlayer as, double perHead) {
        if (restoreIndex < 0) {
            restoreIndex = 0;
            Arrays.fill(passPiece, -1);
            Arrays.fill(passY, Integer.MIN_VALUE);
            Arrays.fill(budgets, 0);
            setChanged();
        }
        while (restoreIndex < pl.total() && !records.has(restoreIndex)) restoreIndex++;
        int n = Math.min(heads(), passPiece.length);
        for (int h = n; h < passPiece.length; h++) passGive(h); // #554: heads taken away give their piece back
        State out = null;
        long missing = 0;
        for (int h = 0; h < n; h++) {
            if (passPiece[h] >= pl.total() || passPiece[h] >= 0 && !records.has(passPiece[h])) passGive(h);
            if (passPiece[h] < 0 && !passTake(pl, h)) continue; // nothing left for this head: it waits for the others
            int i = passPiece[h];
            Part part = pl.part(i);
            if (onlyJob) setMapState(i, MAP_WORKING); // #527: the map shows the fill
            int[] y = {passY[h]};
            State s = fillStep(sl, u, as, perHead, part, i, records.get(i), h, y);
            passY[h] = y[0];
            if (s == State.NO_POWER) return s; // the whole quarry waits
            if (s == State.NO_BLOCKS) missing += fillMissing[h]; // #595: what this head waits on
            if (s == null) { // the piece is filled
                putWater(sl, part, i, records.get(i)); // #577
                records.remove(i);
                if (onlyJob) setMapState(i, MAP_DONE);
                testPiecesRestored[h]++;
                passGive(h);
                s = State.RESTORING;
            }
            if (out == null || s == State.RESTORING) out = s;
        }
        restoreMissing = (int) Math.min(Integer.MAX_VALUE, missing); // #593: the spots all heads wait on
        while (restoreIndex < pl.total() && !records.has(restoreIndex)) restoreIndex++;
        if (out == null && restoreIndex >= pl.total()) return null;
        return out == null ? State.RESTORING : out;
    }

    /** #593: head {@code h} takes the lowest piece whose ground is still kept that no other head fills; false: none left. */
    private boolean passTake(Plan pl, int h) {
        for (int i = Math.max(0, restoreIndex); i < pl.total(); i++) {
            if (!records.has(i)) continue;
            boolean taken = false;
            for (int k = 0; k < passPiece.length && !taken; k++) taken = k != h && passPiece[k] == i;
            if (taken) continue;
            passPiece[h] = i;
            passY[h] = Integer.MIN_VALUE;
            headCopy[h] = null;
            headCopyPiece[h] = -1;
            budgets[h] = 0;
            fillWait[h] = false; // #595
            setChanged();
            return true;
        }
        return false;
    }

    /** #593: head {@code h} has no piece in the pass now (filled, or given back). */
    private void passGive(int h) {
        if (passPiece[h] < 0) return;
        passPiece[h] = -1;
        passY[h] = Integer.MIN_VALUE;
        headCopy[h] = null;
        headCopyPiece[h] = -1;
        setChanged();
    }

    /** #593: the piece each head fills in the restore pass after the job (-1: none), for the heads at work (GameTests). */
    public int[] passPieces() {
        return Arrays.copyOf(passPiece, Math.min(heads(), passPiece.length));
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
            chunkX.set(part.cx());
            chunkZ.set(part.cz());
        }
        if (!sl.hasChunk(part.cx(), part.cz())) return State.LOADING;
        if (QuarryWorld.chunkGuarded(sl, new BlockPos(part.cx() << 4, 0, part.cz() << 4), owner.get())) return State.PROTECTED;
        int minY = sl.getMinY(), maxTop = Integer.MIN_VALUE;
        for (int x = part.x0(); x <= part.x1(); x++)
            for (int z = part.z0(); z <= part.z1(); z++) maxTop = Math.max(maxTop, QuarryRestore.y(cols[QuarryRestore.index(x, z)], minY));
        maxTop = Math.min(maxTop, part.top());
        dev.restjack.draconicascension.laserdrill.SeedTerrain.Copy copy = null;
        if (y[0] == Integer.MIN_VALUE && flatJob()) { // #586: a Flatten's piece lies under the dig: from the lowest floor up
            copy = restoreCopy(sl, part, piece, cols, h);
            y[0] = copy instanceof QuarryFlatten.Level lv ? lv.lowest() + 1 : part.bottom();
        }
        if (y[0] == Integer.MIN_VALUE) y[0] = part.bottom();
        if (y[0] > maxTop) {
            fillWait[b] = false; // #595
            return null;
        }
        if (copy == null) copy = restoreCopy(sl, part, piece, cols, h);
        if (copy == null) return State.LOADING; // the seed copy is being made
        budgets[b] = Math.min(budgets[b] + speed, Math.max(20, speed + 20));
        if (budgets[b] < 20) return fillWait[b] ? State.NO_BLOCKS : State.RESTORING; // #595: still waiting for blocks
        long each = fillCost(u, part);
        if (each > 0 && energy.getOPStored() < each) {
            Arrays.fill(budgets, 0);
            return State.NO_POWER;
        }
        var filler = QuarryMath.creative(tier) ? FREE_FILL : storeFiller(sl);
        var power = new dev.restjack.draconicascension.laserdrill.LaserDrillRestore.Power() {
            @Override
            public boolean can() {
                return each <= 0 || energy.getOPStored() >= each;
            }

            @Override
            public void pay() {
                if (each > 0) energy.modifyEnergyStored(-each);
            }
        };
        var fill = new dev.restjack.draconicascension.laserdrill.LaserRestore.Settings(dev.restjack.draconicascension.laserdrill.LaserRestore.DIRT_STONE);
        var src = new QuarryRestore.Fixed(copy);
        var drillState = dev.restjack.draconicascension.laserdrill.LaserDrills.of(as);
        List<BlockPos> at = new ArrayList<>();
        List<dev.restjack.draconicascension.laserdrill.LaserDrillRestore.Placed> put = new ArrayList<>();
        try {
            for (int layers = 0; layers < QuarryRestore.LAYERS_PER_TICK && y[0] <= maxTop; layers++) {
                int blocks = (int) (budgets[b] / 20);
                if (blocks <= 0) break;
                List<int[]> here = new ArrayList<>();
                for (int x = part.x0(); x <= part.x1(); x++)
                    for (int z = part.z0(); z <= part.z1(); z++)
                        if (QuarryRestore.y(cols[QuarryRestore.index(x, z)], minY) >= y[0]) here.add(new int[]{x, z});
                var d = here.isEmpty() ? dev.restjack.draconicascension.laserdrill.LaserDrillRestore.Done.NONE
                        : dev.restjack.draconicascension.laserdrill.LaserDrillRestore.fill(sl, as, drillState, src, here, y[0], y[0], fill, filler, power,
                        blocks, null, 0, at, put);
                restorePlaced += d.placed();
                if (d.placed() > 0) { // #595: blocks came: no longer waiting
                    fillWait[b] = false;
                    fillMissing[b] = 0;
                }
                budgets[b] = Math.max(0, budgets[b] - d.placed() * 20.0);
                if (d.noPower()) {
                    Arrays.fill(budgets, 0);
                    return State.NO_POWER;
                }
                if (d.placed() >= blocks) break; // the budget ran out in this layer: the rest of it next tick
                if (d.missing() > 0) { // #527 redesign: out of dirt and stone: it waits on this layer for more
                    restoreMissing = d.missing();
                    fillWait[b] = true; // #595
                    fillMissing[b] = d.missing();
                    budgets[b] = 0;
                    sayWhyNoBlocks(sl); // #573: where it looked, or the storage whose side keeps them in
                    return State.NO_BLOCKS;
                }
                restoreMissing = 0;
                whySaid = ""; // #573: a new wait is said again
                y[0]++;
            }
        } finally {
            if (!at.isEmpty()) fillFx(sl, b, at.getLast(), put.getLast().state());
            filled.set(restorePlaced);
            held.set(pending.stream().mapToInt(ItemStack::getCount).sum());
            setChanged();
        }
        if (y[0] <= maxTop) return State.RESTORING;
        fillWait[b] = false; // #595
        return null;
    }

    /**
     * #577: piece {@code piece} is filled back: water sources go back where the world had water when the piece was started
     * ({@link QuarryRestore#waterAt}), from the bottom of each column up, free (no tank or bucket needed). Only into air,
     * or into one of this job's edge seals ({@link #made}), which goes then, so the lake joins up again. Lava is never
     * put back. Skips spawn protection and a seal a claim keeps (the fill already waits on a guarded chunk).
     */
    private void putWater(ServerLevel sl, Part part, int piece, int @Nullable [] cols) {
        int[] wet = records.water(piece);
        if (cols == null || wet == null) return;
        int minY = sl.getMinY();
        FakePlayer as = asOwner(sl);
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
                    boolean seal = made.contains(q.asLong()) && QuarryWorld.sealBlock(bs) && !bs.is(Blocks.OBSIDIAN);
                    if (!bs.isAir() && !seal) continue;
                    if (sl.getServer().isUnderSpawnProtection(sl, q, as) || seal && QuarryWorld.cancelled(sl, q, bs, as)) continue;
                    sl.setBlock(q, water, Block.UPDATE_ALL);
                    testWaterPut++;
                    if (seal) {
                        made.remove(q.asLong());
                        testSealsJoined++;
                    }
                }
            }
        setChanged();
    }

    /**
     * #527 redesign: a block was put back at {@code at}: the head's beam on it for the players near it, and the block's
     * place sound (at the Sound volume); at most once every {@link QuarryFill#FX_GAP} ticks for head {@code h}.
     */
    private void fillFx(ServerLevel sl, int h, BlockPos at, BlockState state) {
        long now = sl.getGameTime();
        int k = Math.min(h, fillFxSent.length - 1);
        if (k < headAt.length) { // #574: the head's swarm works over the block it puts back, as when it mines (headsFx)
            headAt[k] = at.asLong();
            headAtTick[k] = now;
            headState[k] = 0;
            headRestoring[k] = true;
        }
        if (!QuarryFrame.due(now, fillFxSent[k], QuarryFill.FX_GAP)) return;
        fillFxSent[k] = now;
        testFillFx++;
        var sound = state.getSoundType();
        sl.playSound(null, at, sound.getPlaceSound(), SoundSource.BLOCKS, volume((sound.getVolume() + 1.0F) / 4.0F), sound.getPitch() * 0.8F);
        var c = at.getCenter();
        double r = QuarryFrame.FX_RANGE * QuarryFrame.FX_RANGE;
        codechicken.lib.packet.PacketCustom packet = null;
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(c) > r) continue;
            if (packet == null) packet = sendPacketToClient(out -> out.writeLong(at.asLong()), PKT_FX_PLACE);
            packet.sendToPlayer(p);
        }
    }

    /**
     * #519 Restore only: gives each piece of the job the ground to fill up to, in this order: this quarry's saved ground
     * (the last finished job's, by chunk), else the seed's copy when its #437 check agrees, else level ground (the usual
     * height and top block just outside the area). The restore pass then fills them as after a job. Null when all are
     * done; LOADING while a seed copy is made.
     */
    private @Nullable State prepOnly(ServerLevel sl, Plan pl) {
        if (onlyPrep >= pl.total()) return null;
        var src = testSource != null ? testSource : dev.restjack.draconicascension.laserdrill.SeedTerrain.of(sl);
        it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<int[]> saved = savedLast(sl);
        for (; onlyPrep < pl.total(); onlyPrep++) {
            int[] cols = new int[256];
            int from = onlyCols(sl, src, saved, lastGround, pl, pl.part(onlyPrep), cols, records, onlyFrom);
            if (from < 0) return State.LOADING;
            if (from == ONLY_SAVED) testOnlySaved++;
            else if (from == ONLY_SEED) testOnlySeed++;
            else testOnlyLevel++;
            records.put(onlyPrep, cols);
            setChanged();
        }
        // #594: one line a Restore only job, so a short restore can be checked from the server log
        dev.restjack.draconicascension.DraconicAscension.LOG.info("Crystal Quarry at {} {}: Restore only of {} pieces, ground columns: {} saved, {} from the world seed, {} level, {} none; seed check of the ring round the area: {}",
                sl.dimension().identifier(), worldPosition.toShortString(), pl.total(), onlyFrom[0], onlyFrom[1], onlyFrom[2], onlyFrom[3],
                ringSeed == null ? "not needed" : ringSeed);
        testOnlyFrom = onlyFrom.clone();
        return null;
    }

    /** #594: the last Restore only job's columns by ground source when its shapes were made: saved, seed, level, none (GameTests). */
    public int @Nullable [] testOnlyFrom;

    /** #594: {@link #lastGround} saved here and now ({@link #lastDim}, {@link #lastAt}). */
    private void stampLast() {
        lastDim = level == null ? null : level.dimension().identifier().toString();
        lastAt = worldPosition.asLong();
    }

    /**
     * #594: the last job's saved ground by chunk ({@link #savedByChunk}), only when it was saved in this dimension by this
     * controller where it stands now; else none (the seed copy, then level ground, take over).
     */
    private it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<int[]> savedLast(ServerLevel sl) {
        if (lastDim != null && (!lastDim.equals(sl.dimension().identifier().toString()) || lastAt != worldPosition.asLong()))
            return new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
        return savedByChunk(lastSpec, lastGround);
    }

    /** #594 GameTests: sets the saved ground as a finished job would, saved in {@code dim} at {@code at}. */
    public void testSetLast(Spec spec, QuarryRestore.Records ground, @Nullable String dim, long at) {
        lastSpec = spec;
        lastGround.load(ground.save());
        lastDim = dim;
        lastAt = at;
        hasLast.set(true);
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
    private int onlyCols(ServerLevel sl, dev.restjack.draconicascension.laserdrill.SeedTerrain.Source src,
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
            int pal = into.paletteOf(levelTop);
            for (int x = part.x0(); x <= part.x1(); x++)
                for (int z = part.z0(); z <= part.z1(); z++) {
                    int i = QuarryRestore.index(x, z);
                    if (!open[i]) continue;
                    cols[i] = QuarryRestore.pack(levelY, minY, pal);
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
        if (ringSeed != null) return ringSeed;
        int[] b = areaBox(pl);
        List<int[]> cols = QuarryRestore.ringColumns(b[0], b[2], b[3], b[5], QuarryRestore.RING_CHUNKS);
        boolean waiting = false;
        java.util.Set<Long> asked = new java.util.HashSet<>();
        for (int[] c : cols) {
            int cx = c[0] >> 4, cz = c[1] >> 4;
            if (!asked.add(chunkKey(cx, cz)) || !sl.hasChunk(cx, cz)) continue;
            if (src.copy(cx, cz) == null && !src.failed(cx, cz)) waiting = true; // asking starts it
        }
        if (waiting) return null;
        ringSeed = dev.restjack.draconicascension.laserdrill.SeedTerrain.check(sl, (x, z) -> src.copy(x >> 4, z >> 4), cols);
        testRingSeed = ringSeed;
        return ringSeed;
    }

    private static long chunkKey(int cx, int cz) {
        return (long) cx << 32 | (cz & 0xFFFFFFFFL);
    }

    /**
     * #519: a job's saved ground by chunk (a chunk's columns, from each of its pieces): the last finished job's
     * ({@link #lastSpec}, {@link #lastGround}); #527 also a stopped job's own.
     */
    private it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<int[]> savedByChunk(@Nullable Spec spec, QuarryRestore.Records ground) {
        var out = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<int[]>();
        Plan last = spec == null || ground.isEmpty() ? null : planOf(spec);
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
    private void level(ServerLevel sl, Plan pl) {
        if (levelTop != null) return;
        int[] b = areaBox(pl);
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
            if (!sl.isLoaded(new BlockPos(c[0], worldPosition.getY(), c[1])) || ownBlock(new BlockPos(c[0], worldPosition.getY(), c[1]))) continue;
            int g = QuarryRestore.groundNow(sl, c[0], c[1]);
            if (g == Integer.MIN_VALUE) continue;
            heights.merge(g, 1, Integer::sum);
            seen.add(new int[]{c[0], g, c[1]});
        }
        if (heights.isEmpty()) {
            levelY = worldPosition.getY() - 1;
            levelTop = "minecraft:grass_block";
            return;
        }
        levelY = heights.entrySet().stream().max(Map.Entry.<Integer, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey())).get().getKey();
        for (int[] c : seen)
            if (c[1] == levelY) tops.merge(BuiltInRegistries.BLOCK.getKey(sl.getBlockState(new BlockPos(c[0], c[1], c[2])).getBlock()).toString(), 1, Integer::sum);
        levelTop = tops.entrySet().stream().max(Map.Entry.<String, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey())).map(Map.Entry::getKey)
                .orElse("minecraft:grass_block");
    }

    /** #586: the Flatten fill cap on this block. */
    private int flatCap() {
        return testFlatCap >= 0 ? testFlatCap : QuarryFlatten.CAP;
    }

    /**
     * #586: a Flatten piece's kept columns, before any of it is mined: every column at the level, with the top it gets
     * ({@link QuarryFlatten#top}, from its top now). No water is kept (none goes back over a flat site).
     */
    private void recordLevel(ServerLevel sl, Part part, int i) {
        records.record(sl, part, i);
        int[] was = records.get(i), cols = new int[256];
        int minY = sl.getMinY(), lv = QuarryMath.flatY(job, worldPosition.getY(), minY, sl.getMaxY());
        for (int x = part.x0(); x <= part.x1(); x++)
            for (int z = part.z0(); z <= part.z1(); z++) {
                int k = QuarryRestore.index(x, z), c = was == null ? QuarryRestore.NONE : was[k];
                String top = QuarryFlatten.top(c == QuarryRestore.NONE ? "minecraft:grass_block" : records.id(QuarryRestore.palette(c)));
                cols[k] = QuarryRestore.pack(lv, minY, records.paletteOf(top));
            }
        records.remove(i);
        records.put(i, cols);
        setChanged();
    }

    /**
     * #586: what a Flatten piece is filled to ({@link QuarryFlatten.Level}): each column's floor read now (the dig is
     * done above the level, nothing under it has changed), the kept top on it; the columns deeper than the cap are
     * counted ({@link #flatDeep}).
     */
    private QuarryFlatten.Level flatLevel(ServerLevel sl, Part part, int[] cols) {
        int minY = sl.getMinY(), lv = QuarryMath.flatY(job, worldPosition.getY(), minY, sl.getMaxY()), cap = flatCap();
        int[] floors = new int[256];
        Arrays.fill(floors, lv);
        BlockState[] tops = new BlockState[256];
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int x = part.x0(); x <= part.x1(); x++)
            for (int z = part.z0(); z <= part.z1(); z++) {
                int k = QuarryRestore.index(x, z), fx = x, fz = z;
                floors[k] = QuarryFlatten.floor(lv, cap, y -> y < minY || !sl.getBlockState(q.set(fx, y, fz)).isAir());
                tops[k] = records.block(QuarryRestore.palette(cols[k]));
            }
        QuarryFlatten.Level l = QuarryFlatten.Level.of(lv, floors, tops);
        flatDeep += l.deep(256);
        testFlatDeep = flatDeep;
        setChanged();
        return l;
    }

    /** GameTests only (#586): the columns a Flatten left as too deep. */
    public long testFlatDeep;

    /** #586 fix: the Setup Flatten estimate last worked out, for which outline ({@link Plan#bounds}) and when (game time). */
    private QuarryFlatten.@Nullable Estimate flatEst;
    private int @Nullable [] flatEstBounds;
    private long flatEstAt = Long.MIN_VALUE;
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
        Plan pl = planOf(s);
        if (pl == null) return null;
        int[] b = pl.bounds();
        long now = sl.getGameTime();
        if (flatEst != null && Arrays.equals(b, flatEstBounds) && now >= flatEstAt && now - flatEstAt < FLAT_EST_TICKS) return flatEst;
        QuarryMath.Tuning u = tuning();
        int minY = sl.getMinY(), maxY = sl.getMaxY(), lv = QuarryMath.flatY(s, worldPosition.getY(), minY, maxY), cap = flatCap();
        QuarryFlatten.Tally t = new QuarryFlatten.Tally();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int i = 0; i < pl.total(); i++) {
            Part part = pl.part(i);
            long cost = QuarryMath.cost(u, tier, distance(part)), fill = fillCost(u, part);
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
        flatEst = t.done();
        flatEstBounds = b;
        flatEstAt = now;
        return flatEst;
    }

    /**
     * What a piece is filled from: the seed's copy of its chunk when its top agrees with the ground kept before mining
     * ({@link QuarryRestore#verdict}); otherwise (the seed can't be asked, the copy failed, or they don't agree) the plain
     * shape of the kept ground. Cached per head ({@code h}; -1 the pass after the job). Null while the seed copy is made.
     */
    private dev.restjack.draconicascension.laserdrill.SeedTerrain.@Nullable Copy restoreCopy(ServerLevel sl, Part part, int piece, int[] cols, int h) {
        if (h < 0 ? restoreCopy != null && restoreCopyPiece == piece : headCopy[h] != null && headCopyPiece[h] == piece)
            return h < 0 ? restoreCopy : headCopy[h];
        var src = testSource != null ? testSource : dev.restjack.draconicascension.laserdrill.SeedTerrain.of(sl);
        int minY = sl.getMinY();
        dev.restjack.draconicascension.laserdrill.SeedTerrain.Copy shape = new QuarryRestore.Shape(cols, records, minY), use = shape;
        if (flatJob()) use = flatLevel(sl, part, cols); // #586: up to the level from each column's floor
        else if (restoreSettings().solid()) { // #527 Fill with Dirt and stone: every gap up to the ground, grass on top (no seed)
            use = new QuarryFill.Picked(cols, minY, Blocks.GRASS_BLOCK.defaultBlockState());
            testFillSolid++;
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
        if (use == shape) testRestoreShape++;
        else if (!(use instanceof QuarryFill.Picked) && !(use instanceof QuarryFlatten.Level)) testRestoreSeed++;
        if (h < 0) {
            restoreCopy = use;
            restoreCopyPiece = piece;
        } else {
            headCopy[h] = use;
            headCopyPiece[h] = piece;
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

    private static String idOf(net.minecraft.world.item.Item item) {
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
                pending.add(new ItemStack(item));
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
        for (int i = 0; i < pending.size(); i++) {
            ItemStack s = pending.get(i);
            if (!s.is(item)) continue;
            s.shrink(1);
            if (s.isEmpty()) pending.remove(i);
            return true;
        }
        for (var o : outputs()) {
            if (!sl.isLoaded(o.getKey()) || sideMode(sl, o.getKey()) == SideControl.Mode.OFF) continue;
            ResourceHandler<ItemResource> h = sl.getCapability(Capabilities.Item.BLOCK, o.getKey(), o.getValue());
            if (h == null) continue;
            ResourceStack<ItemResource> got = ResourceHandlerUtil.extractFirst(h, r -> r.is(item), 1, null);
            if (got != null && got.amount() > 0) {
                testFromStorage++;
                return true;
            }
        }
        ResourceHandler<ItemResource> rift = riftTarget(sl); // #573: the Rift Output's channel, where the mined blocks went
        if (rift != null) {
            ResourceStack<ItemResource> got = ResourceHandlerUtil.extractFirst(rift, r -> r.is(item), 1, null);
            if (got != null && got.amount() > 0) {
                testFromStorage++;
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
        setStatus(c, false);
    }

    Component whyNoBlocks(ServerLevel sl) {
        for (var o : outputs()) {
            if (!sl.isLoaded(o.getKey()) || sideMode(sl, o.getKey()) == SideControl.Mode.OFF) continue;
            ResourceHandler<ItemResource> h = sl.getCapability(Capabilities.Item.BLOCK, o.getKey(), o.getValue());
            if (h == null) continue;
            int size = Math.min(h.size(), FILL_SLOTS);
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
        Component where = riftTarget(sl) != null ? Component.translatable("msg.draconicascension.quarry.restore.looked.rift")
                : Component.translatable("msg.draconicascension.quarry.restore.looked.store");
        return Component.translatable("msg.draconicascension.quarry.restore.looked", where);
    }

    /** How many of {@code item} the storage touching the casings holds, in the places whose mode passes {@code use}. */
    long countIn(ServerLevel sl, net.minecraft.world.item.Item item, java.util.function.Predicate<SideControl.Mode> use) {
        long n = 0;
        for (var o : outputs()) {
            if (!sl.isLoaded(o.getKey()) || !use.test(sideMode(sl, o.getKey()))) continue;
            ResourceHandler<ItemResource> h = sl.getCapability(Capabilities.Item.BLOCK, o.getKey(), o.getValue());
            if (h == null) continue;
            int size = Math.min(h.size(), FILL_SLOTS);
            for (int i = 0; i < size; i++) if (h.getResource(i).is(item)) n += h.getAmountAsLong(i);
        }
        return n;
    }

    /** A drop the quarry just mined goes to Output (#527 redesign: no buffer; the fill takes from the storage). */
    private void dropped(QuarryModules.Active m, ItemStack d) {
        if (!d.isEmpty()) pending.add(d.copy());
    }

    // ------------------------------------------------------------------ #517: the storage sides

    /** The mode of the storage at {@code p} (a place touching a casing). */
    SideControl.Mode sideMode(ServerLevel sl, BlockPos p) {
        BlockState st = sl.getBlockState(p);
        int key = QuarrySides.key(p.getX() - worldPosition.getX(), p.getY() - worldPosition.getY(), p.getZ() - worldPosition.getZ());
        if (sidesLegacy && !st.isAir()) return SideControl.Mode.BOTH; // until checkSides makes it so for good
        if (sides.isEmpty()) return QuarrySides.defaultOf(vault(st)); // the usual case: no id looked up
        return sides.mode(key, BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString(), vault(st));
    }

    private static boolean vault(BlockState st) {
        return st.getBlock() instanceof dev.restjack.draconicascension.vault.VaultBlock;
    }

    /** A neighbour of a casing changed: the storage sides are looked at again next tick. */
    void sidesChanged() {
        sidesDirty = true;
    }

    /**
     * Forgets the modes of places whose block changed (a new block there starts at its default). A save from before #517
     * with Restore fitted sets the storage there now to Both, so its restore pass still takes from it and drops still go
     * to it, as before.
     */
    private void checkSides(ServerLevel sl) {
        sidesDirty = false;
        boolean changed = false;
        if (sidesLegacy) {
            sidesLegacy = false;
            for (var o : outputs()) {
                if (!sl.isLoaded(o.getKey())) continue;
                BlockState st = sl.getBlockState(o.getKey());
                if (storage(sl, o.getKey(), o.getValue()) == 0) continue;
                BlockPos p = o.getKey();
                changed |= sides.put(QuarrySides.key(p.getX() - worldPosition.getX(), p.getY() - worldPosition.getY(), p.getZ() - worldPosition.getZ()),
                        BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString(), vault(st), SideControl.Mode.BOTH);
            }
        }
        if (!sides.isEmpty()) changed |= sides.check(k -> {
            BlockPos p = worldPosition.offset(QuarrySides.dx(k), QuarrySides.dy(k), QuarrySides.dz(k));
            if (!sl.isLoaded(p)) return sides.entries().get(k).block(); // not loaded: kept
            BlockState st = sl.getBlockState(p);
            return st.isAir() ? "" : BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString();
        });
        if (changed) setChanged();
    }

    /** 1: an inventory, 2: a tank, 3: both; 0: no storage. */
    private int storage(ServerLevel sl, BlockPos p, Direction face) {
        int k = 0;
        if (sl.getCapability(Capabilities.Item.BLOCK, p, face) != null) k |= 1;
        if (sl.getCapability(Capabilities.Fluid.BLOCK, p, face) != null) k |= 2;
        return k;
    }

    /** #517 server: steps the mode of the storage at place {@code key} ({@code steps} 1 next, -1 back, in the shared Off / In / Out / Both order). */
    public @Nullable String stepSide(@Nullable ServerPlayer p, int key, int steps) {
        if (p != null && !mayEdit(p)) return reply("locked");
        if (!(level instanceof ServerLevel sl)) return null;
        BlockPos at = worldPosition.offset(QuarrySides.dx(key), QuarrySides.dy(key), QuarrySides.dz(key));
        Direction face = null;
        for (var o : outputs()) if (o.getKey().equals(at)) face = o.getValue();
        if (face == null || !sl.isLoaded(at) || storage(sl, at, face) == 0) return reply("side.none");
        if (sidesDirty || sidesLegacy) checkSides(sl);
        BlockState st = sl.getBlockState(at);
        SideControl.Mode now = sideMode(sl, at);
        SideControl.Mode[] all = SideControl.Mode.values();
        SideControl.Mode next = all[Math.floorMod(now.ordinal() + steps, all.length)];
        sides.put(key, BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString(), vault(st), next);
        setChanged();
        screenDirty = true; // #635: the next tick's screen numbers show it (at most every SCREEN_GAP ticks)
        return null;
    }

    public void requestSide(int key, int steps) {
        sendPacketToServer(out -> out.writeInt(key).writeInt(steps), PKT_SIDE);
    }

    /** The storage sides kept away from their default (GameTests). */
    public QuarrySides sides() {
        return sides;
    }

    // ------------------------------------------------------------------ #517: the open screen's numbers

    /** The storage list and the Restore tab's numbers, for an open screen (see {@link #screenData}). */
    CompoundTag screenTag(ServerLevel sl) {
        CompoundTag t = new CompoundTag();
        ListTag n = new ListTag();
        if (formed.get())
            for (var o : outputs()) {
                if (!sl.isLoaded(o.getKey())) continue;
                int k = storage(sl, o.getKey(), o.getValue());
                if (k == 0) continue;
                BlockPos p = o.getKey();
                CompoundTag e = new CompoundTag();
                e.putInt("p", QuarrySides.key(p.getX() - worldPosition.getX(), p.getY() - worldPosition.getY(), p.getZ() - worldPosition.getZ()));
                e.putString("b", BuiltInRegistries.BLOCK.getKey(sl.getBlockState(p).getBlock()).toString());
                e.putByte("k", (byte) k);
                e.putByte("m", (byte) sideMode(sl, p).ordinal());
                n.add(e);
            }
        t.put("n", n);
        QuarryFill.Estimate rf = screenFill(sl); // #594: where the Restore button's ground comes from, before any press
        if (rf != null) t.putIntArray("rfrom", rf.from());
        if (activeModules().restore()) { // #635: the Restore tab's needs and has only mean something with Restore fitted
            t.putLongArray("need", restoreNeed(sl));
            t.putLongArray("have", restoreHave(sl));
        }
        if (mode.get() == QuarryMath.TUNNEL) t.putLongArray("tstock", tunnelStock(sl)); // #538: the Setup page's floor and lights line
        QuarryFlatten.Estimate fe = mode.get() == QuarryMath.FLAT ? flatEstimate(sl, setup()) : null; // #586 fix: the Setup estimate from the ground
        if (fe != null && flatEstBounds != null) {
            t.putLongArray("flat", fe.save());
            t.putIntArray("flatAt", flatEstBounds);
        }
        if (fillAsk != null && sl.getGameTime() - fillAsked <= QuarryFill.ASK_TICKS) { // #527: the cost the Restore press showed
            CompoundTag f = new CompoundTag();
            f.putLong("b", fillAsk.blocks());
            f.putLong("op", fillAsk.op());
            f.putLong("miss", fillAsk.missing());
            f.putInt("unl", fillAsk.unloaded());
            f.putIntArray("from", fillAsk.from()); // #589
            if (fillAsk.little()) f.putIntArray("little", new int[]{fillAsk.filled(), fillAsk.open()}); // #594
            f.putLong("until", fillAsked + QuarryFill.ASK_TICKS);
            t.put("fill", f);
        }
        return t;
    }

    /**
     * The estimate of what the restore pass needs, by {@link QuarryRestoreSettings#NEED_KEYS} group, from the plain shape:
     * the ground kept for each piece mined and not yet filled, and the ground now (its heightmap) for each piece still to
     * mine (a chunk not loaded is left out). The job's pieces, or the setup's when no job is set. The last entry counts the
     * pieces left out.
     */
    long[] restoreNeed(ServerLevel sl) {
        long[] out = new long[QuarryRestoreSettings.NEEDS + 1];
        QuarryFill.Estimate rf = finished.get() && doneSpec != null && !jobOn.get() ? screenFill(sl) : null;
        if (rf != null) { // #594: after a job, the needs are what the Restore button fills (the same ground as the fill)
            System.arraycopy(rf.need(), 0, out, 0, Math.min(rf.need().length, QuarryRestoreSettings.NEEDS));
            out[QuarryRestoreSettings.NEEDS] = rf.unloaded();
            return out;
        }
        Plan pl = jobOn.get() ? plan() : setupPlanHere();
        if (pl == null) return out;
        int minY = sl.getMinY();
        for (int i = 0; i < pl.total(); i++) {
            Part part = pl.part(i);
            int[] cols = records.get(i);
            if (cols == null && jobOn.get() && mapSt != null && i < mapSt.length && mapSt[i] != MAP_WAITING) continue; // mined and filled (or skipped)
            if (cols == null && !sl.hasChunk(part.cx(), part.cz())) {
                out[QuarryRestoreSettings.NEEDS]++;
                continue;
            }
            if (cols == null) { // #635: the ground now, kept for a while per piece (a column scan of each of its 256 columns)
                long[] g = groundNeed(sl, pl, i, part);
                for (int k = 0; k < QuarryRestoreSettings.NEEDS; k++) out[k] += g[k];
                continue;
            }
            for (int x = part.x0(); x <= part.x1(); x++) // the ground kept for a piece mined and not yet filled
                for (int z = part.z0(); z <= part.z1(); z++) {
                    int c = cols[QuarryRestore.index(x, z)], g = QuarryRestore.y(c, minY);
                    if (g == Integer.MIN_VALUE) continue;
                    String top = restoreSettings().solid() ? "minecraft:grass_block" // Fill with Dirt and stone: grass on every column
                            : BuiltInRegistries.BLOCK.getKey(records.block(QuarryRestore.palette(c)).getBlock()).toString();
                    QuarryRestoreSettings.column(out, top, g, part.bottom(), part.top());
                }
        }
        return out;
    }

    /** #635: ticks a piece's needs from the ground now are kept before they are read again. */
    static final int NEED_TICKS = 200;
    private long @Nullable [][] needCache;
    private long[] needCacheAt = new long[0];
    private int @Nullable [] needCacheKey;

    /**
     * #635: what a piece still to mine needs by group, from the ground now (its heightmap), as the restore pass would keep
     * it. Kept per piece for {@link #NEED_TICKS}; worked out again for a new plan or a new Fill with.
     */
    private long[] groundNeed(ServerLevel sl, Plan pl, int i, Part part) {
        int[] b = pl.bounds();
        int[] key = Arrays.copyOf(b, b.length + 2);
        key[b.length] = pl.total();
        key[b.length + 1] = restoreSettings().solid() ? 1 : 0;
        if (needCache == null || !Arrays.equals(key, needCacheKey)) {
            needCache = new long[pl.total()][];
            needCacheAt = new long[pl.total()];
            needCacheKey = key;
        }
        long now = sl.getGameTime();
        long[] got = needCache[i];
        if (got != null && now >= needCacheAt[i] && now - needCacheAt[i] < NEED_TICKS) return got;
        testNeedScans++;
        long[] out = new long[QuarryRestoreSettings.NEEDS + 1];
        boolean solid = restoreSettings().solid();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int x = part.x0(); x <= part.x1(); x++)
            for (int z = part.z0(); z <= part.z1(); z++) {
                int g = QuarryRestore.groundNow(sl, x, z);
                if (g == Integer.MIN_VALUE) continue;
                String top = solid ? "minecraft:grass_block" // Fill with Dirt and stone: grass on every column
                        : BuiltInRegistries.BLOCK.getKey(sl.getBlockState(q.set(x, g, z)).getBlock()).toString();
                QuarryRestoreSettings.column(out, top, g, part.bottom(), part.top());
            }
        needCache[i] = out;
        needCacheAt[i] = now;
        return out;
    }

    /** #594: ticks between two of the screen's Restore estimates ({@link #screenFill}). */
    static final int SCREEN_FILL_TICKS = 100;

    /**
     * #594: the Restore button's estimate for an open screen while no job is set (the finished job's area, else the
     * Setup area), from the same ground as the fill ({@link #fillEstimate}), worked out at most every
     * {@link #SCREEN_FILL_TICKS}; null while a job is set or the area can't be filled.
     */
    private QuarryFill.@Nullable Estimate screenFill(ServerLevel sl) {
        if (jobOn.get() || running.get()) {
            screenFill = null;
            return null;
        }
        long now = sl.getGameTime();
        if (screenFill != null && now >= screenFillAt && now - screenFillAt < SCREEN_FILL_TICKS) return screenFill;
        Spec s = finished.get() && doneSpec != null ? doneSpec : setupPlanHere() == null ? null : setup();
        Plan pl = s == null ? null : planOf(s);
        screenFill = pl == null || onlyRefusal(s) != null ? null : fillEstimate(sl, pl, false);
        screenFillAt = now;
        return screenFill;
    }

    /** The plan of the setup on the Setup page (for the estimate before a job is set). */
    private @Nullable Plan setupPlanHere() {
        try {
            return planOf(setup());
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * What the pass has to hand, by group (dirt, stone): the held items and the storage in any mode but Off, as
     * {@link #takeOne} takes them.
     */
    /** #538: plain floor blocks and torches in the storage a Tunnel takes them from (Off sides left out): {blocks, torches}. */
    long[] tunnelStock(ServerLevel sl) {
        long[] out = new long[2];
        for (var o : outputs()) {
            if (!sl.isLoaded(o.getKey()) || sideMode(sl, o.getKey()) == SideControl.Mode.OFF) continue;
            ResourceHandler<ItemResource> h = sl.getCapability(Capabilities.Item.BLOCK, o.getKey(), o.getValue());
            if (h == null) continue;
            int size = Math.min(h.size(), FILL_SLOTS);
            for (int i = 0; i < size; i++) {
                ItemResource r = h.getResource(i);
                if (r.isEmpty()) continue;
                if (r.is(Items.TORCH)) out[1] += h.getAmountAsLong(i);
                else if (floorItem(r)) out[0] += h.getAmountAsLong(i);
            }
        }
        return out;
    }

    long[] restoreHave(ServerLevel sl) {
        long[] out = new long[QuarryRestoreSettings.NEEDS];
        java.util.function.ObjLongConsumer<net.minecraft.world.item.Item> add = (item, n) -> {
            int g = QuarryRestoreSettings.haveGroup(idOf(item));
            if (g >= 0) out[g] += n;
        };
        for (ItemStack s : pending) add.accept(s.getItem(), s.getCount());
        ResourceHandler<ItemResource> rift = riftTarget(sl); // #573: the Rift Output's channel counts too
        if (rift != null) {
            int size = Math.min(rift.size(), FILL_SLOTS);
            for (int i = 0; i < size; i++) {
                ItemResource r = rift.getResource(i);
                if (!r.isEmpty()) add.accept(r.getItem(), rift.getAmountAsLong(i));
            }
        }
        for (var o : outputs()) {
            if (!sl.isLoaded(o.getKey()) || sideMode(sl, o.getKey()) == SideControl.Mode.OFF) continue;
            ResourceHandler<ItemResource> h = sl.getCapability(Capabilities.Item.BLOCK, o.getKey(), o.getValue());
            if (h == null) continue;
            int size = Math.min(h.size(), FILL_SLOTS);
            for (int i = 0; i < size; i++) {
                ItemResource r = h.getResource(i);
                if (!r.isEmpty()) add.accept(r.getItem(), h.getAmountAsLong(i));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ part 4b: the job's map

    /** A new job's map: every piece waiting, none scanned. */
    private void newMap(Plan pl) {
        int n = pl.total();
        mapCx = new int[n];
        mapCz = new int[n];
        mapOre = new int[n];
        mapMined = new int[n]; // #534
        mapSt = new byte[n];
        for (int i = 0; i < n; i++) {
            Part p = pl.part(i);
            mapCx[i] = p.cx();
            mapCz[i] = p.cz();
            mapOre[i] = -1;
        }
        mapDirty = true;
    }

    private int mapOres(int i) {
        return mapOre == null || i < 0 || i >= mapOre.length ? -1 : mapOre[i];
    }

    private void setMapOres(int i, int ores) {
        if (mapOre == null || i < 0 || i >= mapOre.length || mapOre[i] == ores) return;
        mapOre[i] = ores;
        mapDirty = true;
    }

    private void setMapState(int i, byte st) {
        if (mapSt == null || i < 0 || i >= mapSt.length || mapSt[i] == st) return;
        mapSt[i] = st;
        mapDirty = true;
    }

    /** The map as the client gets it (and the save keeps it). */
    private CompoundTag mapTag() {
        CompoundTag t = new CompoundTag();
        if (mapCx == null || mapCz == null || mapSt == null || mapOre == null) return t;
        t.putIntArray("cx", mapCx.clone());
        t.putIntArray("cz", mapCz.clone());
        t.putByteArray("st", mapSt.clone());
        t.putIntArray("ore", mapOre.clone());
        if (mapMined != null && mapMined.length == mapCx.length) t.putIntArray("mn", mapMined.clone()); // #534
        return t;
    }

    /** Reads a saved map back when it matches the plan; else a fresh one with the pieces before {@code done} done. */
    private void loadMap(CompoundTag t, Plan pl, int done) {
        int[] cx = t.getIntArray("cx").orElse(new int[0]), cz = t.getIntArray("cz").orElse(new int[0]), ore = t.getIntArray("ore").orElse(new int[0]);
        byte[] st = t.getByteArray("st").orElse(new byte[0]);
        int n = pl.total();
        if (cx.length == n && cz.length == n && ore.length == n && st.length == n) {
            mapCx = cx;
            mapCz = cz;
            mapOre = ore;
            mapSt = st;
            int[] mn = t.getIntArray("mn").orElse(new int[0]); // #534 (older saves: none counted)
            mapMined = mn.length == n ? mn : new int[n];
            mapDirty = true;
            return;
        }
        newMap(pl);
        for (int i = 0; i < Math.min(done, n); i++) mapSt[i] = MAP_DONE;
    }

    /** The map the client shows: per piece {chunk x, chunk z, state, ores}; empty without a job (client). */
    public static int[][] mapOf(CompoundTag t) {
        int[] cx = t.getIntArray("cx").orElse(new int[0]), cz = t.getIntArray("cz").orElse(new int[0]), ore = t.getIntArray("ore").orElse(new int[0]);
        byte[] st = t.getByteArray("st").orElse(new byte[0]);
        int[] mn = t.getIntArray("mn").orElse(new int[0]);
        int n = Math.min(Math.min(cx.length, cz.length), Math.min(ore.length, st.length));
        int[][] out = new int[n][];
        for (int i = 0; i < n; i++) out[i] = new int[]{cx[i], cz[i], st[i], ore[i], i < mn.length ? mn[i] : 0}; // #534: blocks mined
        return out;
    }

    // ------------------------------------------------------------------ part 4b: module effects

    /** Lava to Power: a lava source pumped away for {@code lavaOP} OP (what the store has room for). */
    private void pumpLava(ServerLevel sl, BlockPos p) {
        long room = Math.max(0, energy.getMaxOPStored() - energy.getOPStored());
        long gain = Math.min(room, Math.max(0, effects().lavaOP()));
        if (gain > 0) energy.modifyEnergyStored(gain);
        testLava++;
        sl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    // ------------------------------------------------------------------ #516: liquids made solid before mining

    private static long[] newLiquidDone() {
        long[] a = new long[QuarryMath.HEADS[QuarryMath.CREATIVE]];
        Arrays.fill(a, Long.MIN_VALUE);
        return a;
    }

    /** #516: the job's outline ({@link Plan#bounds}), kept while the plan stays the same. */
    private int[] areaBox(Plan pl) {
        if (boxOf != pl || box == null) {
            box = pl.bounds();
            boxOf = pl;
        }
        return box;
    }

    private @Nullable Plan boxOf;
    private int @Nullable [] box;

    /** #516: a piece and a layer in one number, for {@link #liquidDone}. */
    private static long layerKey(int piece, int y) {
        return (long) piece << 32 | (y & 0xFFFFFFFFL);
    }

    /**
     * #516: what happens to the liquid at {@code pos} ({@link QuarryMath#liquidStep}). On the area's edge with liquid just
     * outside it is always made solid and kept as the wall.
     */
    private QuarryMath.LiquidStep liquidStep(ServerLevel sl, BlockPos pos, BlockState bs, QuarryModules.Active m, int[] box) {
        QuarryMath.Liquid l = QuarryWorld.liquid(bs);
        if (l == QuarryMath.Liquid.NONE || l == QuarryMath.Liquid.OTHER) return QuarryMath.LiquidStep.NONE;
        boolean wall = QuarryWorld.sealFor(sl, pos, box) != null;
        return QuarryMath.liquidStep(l, m.has(QuarryModules.Kind.LAVA_POWER), m.liquidVoid(), wall);
    }

    /**
     * #516: the liquid pass of layer {@code y} of a piece, and of the layer above it while that is inside the piece:
     * every water and lava block there is made solid, or pumped away by Lava to Power or Liquid Void, before a block of
     * the layer is mined, so nothing flows into the pit. Liquid outside the area is never touched. Each block costs one
     * block's time, and power as a block (Lava to Power, Liquid Void) or {@code solid} OP (made solid). Returns null when
     * the pass is done, RUNNING when the head's time ran out (it goes on next tick; what is done stays done), or the
     * state it waits in. Sections with no fluid at all are passed over at once.
     */
    private @Nullable State liquidPass(ServerLevel sl, Part part, int y, int h, QuarryModules.Active m, int[] box, long cost,
                                       long solid, FakePlayer as) {
        LevelChunk ch = sl.getChunk(part.cx(), part.cz());
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int ly = y + 1; ly >= y; ly--) {
            if (ly > part.top() || ly > sl.getMaxY() || ly < sl.getMinY()) continue;
            int si = sl.getSectionIndex(ly);
            if (si < 0 || si >= ch.getSections().length) continue;
            var sec = ch.getSections()[si];
            if (sec == null || sec.hasOnlyAir() || !sec.maybeHas(b -> !b.getFluidState().isEmpty())) continue;
            for (int z = part.z0(); z <= part.z1(); z++)
                for (int x = part.x0(); x <= part.x1(); x++) {
                    BlockState bs = sec.getBlockState(x & 15, ly & 15, z & 15);
                    if (bs.getFluidState().isEmpty()) continue;
                    q.set(x, ly, z);
                    if (ownBlock(q)) continue;
                    QuarryMath.LiquidStep step = liquidStep(sl, q, bs, m, box);
                    if (step == QuarryMath.LiquidStep.NONE) continue;
                    if (budgets[h] < 20) return State.RUNNING;
                    if (sl.getServer().isUnderSpawnProtection(sl, q, as)) continue; // the head waits there when it gets to it
                    if (QuarryWorld.cancelled(sl, q, bs, as)) return State.PROTECTED; // #632: a claim mod's water stays as it is
                    State w = solidify(sl, q.immutable(), bs, step, m, cost, solid);
                    if (w != null) return w;
                    budgets[h] -= 20;
                }
        }
        return null;
    }

    /**
     * #516: one liquid block's step: pumped (Lava to Power), to the tank or cleared (Liquid Void), or made solid (a
     * waterlogged block drained, its water to the tank with Liquid Void). Null when done, NO_POWER when the store
     * can't pay for it.
     */
    private @Nullable State solidify(ServerLevel sl, BlockPos p, BlockState bs, QuarryMath.LiquidStep step, QuarryModules.Active m, long cost, long solid) {
        boolean asBlock = step == QuarryMath.LiquidStep.POWER || step == QuarryMath.LiquidStep.VOID
                || step == QuarryMath.LiquidStep.DRAIN && m.liquidVoid();
        long price = asBlock ? cost : solid;
        if (price > 0 && energy.getOPStored() < price) {
            Arrays.fill(budgets, 0);
            return State.NO_POWER;
        }
        switch (step) {
            case POWER -> pumpLava(sl, p);
            case VOID -> clearLiquid(sl, p, bs);
            case DRAIN -> {
                if (m.liquidVoid()) toTank(sl, bs.getFluidState());
                BlockState to = QuarryWorld.solidOf(step, bs);
                sl.setBlock(p, to, Block.UPDATE_ALL);
                if (QuarryWorld.sealBlock(to)) made.add(p.asLong()); // #519
                testDrained++;
            }
            default -> {
                BlockState to = QuarryWorld.solidOf(step, bs);
                if (to == null) return null;
                sl.setBlock(p, to, Block.UPDATE_ALL);
                if (QuarryWorld.sealBlock(to)) made.add(p.asLong()); // #519
                testSolid++;
            }
        }
        if (price > 0) energy.modifyEnergyStored(-price);
        setChanged();
        return null;
    }

    /** Auto-Smelt: an ore's drops smelted by the furnace recipes (in place); returns how many items were smelted. */
    private static int smelt(ServerLevel sl, List<ItemStack> drops) {
        int before = 0;
        for (ItemStack d : drops) before += d.getCount();
        List<ItemStack> copy = new ArrayList<>(drops);
        dev.restjack.draconicascension.laserdrill.LaserDrillDrops.smelt(sl, drops, () -> 0.0);
        int same = 0;
        for (ItemStack d : drops) for (ItemStack c : copy) if (ItemStack.isSameItemSameComponents(d, c)) same += d.getCount();
        return Math.max(0, before - same);
    }

    /** Stone-like blocks Clean Cut puts back: cobblestone or stone (the {@code c:cobblestones} and {@code c:stones} tags). */
    static boolean cleanCutItem(ItemStack s) {
        return !s.isEmpty() && s.getItem() instanceof BlockItem && (s.is(Tags.Items.COBBLESTONES) || s.is(Tags.Items.STONES));
    }

    /**
     * Clean Cut: sand or gravel (any falling block) right above a block just mined would fall in; a stone block goes in its
     * place, taken from what the quarry holds (what it just mined) first, then from the storage touching a casing. None:
     * nothing is put back.
     */
    private void cleanCut(ServerLevel sl, BlockPos p) {
        if (!(sl.getBlockState(p.above()).getBlock() instanceof FallingBlock)) return;
        BlockState put = null;
        for (int i = pending.size() - 1; i >= 0 && put == null; i--) {
            ItemStack s = pending.get(i);
            if (!cleanCutItem(s)) continue;
            put = ((BlockItem) s.getItem()).getBlock().defaultBlockState();
            s.shrink(1);
            if (s.isEmpty()) pending.remove(i);
        }
        if (put == null) {
            for (var o : outputs()) {
                if (!sl.isLoaded(o.getKey()) || sideMode(sl, o.getKey()) == SideControl.Mode.OFF) continue; // #517: Off is left alone
                ResourceHandler<ItemResource> h = sl.getCapability(Capabilities.Item.BLOCK, o.getKey(), o.getValue());
                if (h == null) continue;
                ResourceStack<ItemResource> got = ResourceHandlerUtil.extractFirst(h, r -> cleanCutItem(r.toStack(1)), 1, null);
                if (got == null || got.amount() <= 0 || !(got.resource().getItem() instanceof BlockItem bi)) continue;
                put = bi.getBlock().defaultBlockState();
                break;
            }
        }
        if (put == null) return;
        sl.setBlock(p, put, Block.UPDATE_ALL);
        testCleanCut++;
    }

    /** Mob Guard: torches on the floor every this many blocks (world grid), so no spot on it is dark enough for mobs. */
    public static final int GUARD_EVERY = 8;

    /**
     * Mob Guard after a piece: when an active Ward Crystal of the owner or a friend over the chunk keeps hostile mobs from
     * spawning, it links to that ward and lights nothing; else a torch on the floor every {@link #GUARD_EVERY} blocks,
     * from the storage touching a casing (none there: skipped, and the status says so once a job).
     */
    private void mobGuard(ServerLevel sl, Part part) {
        if (QuarryWorld.friendlyWard(sl, part.cx(), part.cz(), owner.get())) {
            testWardLinked++;
            return;
        }
        boolean short_ = false;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = part.x0(); x <= part.x1(); x++)
            for (int z = part.z0(); z <= part.z1(); z++) {
                if (Math.floorMod(x, GUARD_EVERY) != GUARD_EVERY / 2 || Math.floorMod(z, GUARD_EVERY) != GUARD_EVERY / 2) continue;
                pos.set(x, part.bottom(), z);
                if (ownBlock(pos) || !sl.getBlockState(pos).isAir() || !Blocks.TORCH.defaultBlockState().canSurvive(sl, pos)) continue;
                if (take(sl, false) == null) short_ = true;
                else {
                    sl.setBlockAndUpdate(pos.immutable(), Blocks.TORCH.defaultBlockState());
                    testTorches++;
                }
            }
        if (short_ && !skipped.get()) {
            skipped.set(true);
            reply("guard_short");
        }
    }

    /**
     * Rift Output: the Rift Vault channel the module was linked to, when it is on and the owner may still send to it
     * (the channel's scope, as for pipes); null otherwise.
     */
    private @Nullable ResourceHandler<ItemResource> riftTarget(ServerLevel sl) {
        if (!activeModules().has(QuarryModules.Kind.RIFT_OUTPUT)) return null;
        CompoundTag r = riftLink();
        if (r == null) return null;
        UUID id;
        try {
            id = UUID.fromString(r.getStringOr("id", ""));
        } catch (IllegalArgumentException e) {
            return null;
        }
        var server = sl.getServer();
        var ch = dev.restjack.draconicascension.vault.VaultNetwork.indexOf(server).channel(id);
        if (ch == null || !dev.restjack.draconicascension.vault.VaultNetwork.ownerMayUse(server, owner.get(), ch.key)) return null;
        return dev.restjack.draconicascension.vault.VaultNetwork.storage(server, id);
    }

    /** Part 4a Liquid Void: a source goes into the first fluid store touching a casing that takes a whole bucket (a Rift Tank); then the block is cleared. */
    private void clearLiquid(ServerLevel sl, BlockPos p, BlockState bs) {
        testVoided++;
        tally.liquid(); // #582
        tallyDirty = true;
        toTank(sl, bs.getFluidState());
        sl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    /**
     * #576 Rift Output: the Rift Tank channel the module was linked to, when it is on, the channel is there, the owner
     * may still send to it (the channel's scope, as for pipes) and a one-dimension channel is this quarry's dimension;
     * null otherwise.
     */
    private dev.restjack.draconicascension.tank.TankChannels.@Nullable Channel riftTank(ServerLevel sl) {
        if (!activeModules().has(QuarryModules.Kind.RIFT_OUTPUT)) return null;
        CompoundTag r = riftLink();
        String key = r == null ? "" : r.getStringOr("tank", "");
        if (key.isEmpty()) return null;
        int at = key.indexOf('@');
        if (at >= 0 && !key.substring(at + 1).equals(sl.dimension().identifier().toString())) return null;
        var ch = dev.restjack.draconicascension.tank.TankChannels.get(sl.getServer()).find(key);
        if (ch == null) return null;
        var k = dev.restjack.draconicascension.vault.VaultKey.parse(at < 0 ? key : key.substring(0, at));
        return k != null && dev.restjack.draconicascension.vault.VaultNetwork.ownerMayUse(sl.getServer(), owner.get(), k) ? ch : null;
    }

    // ------------------------------------------------------------------ #581: the XP tank

    /** #581: XP points in the tank (kept on the dropped controller). */
    private int xpStored;
    /** GameTests only (#581): XP on or off for this quarry (null: the server config), and its tank size (-1: the config's). */
    public @Nullable Boolean testXpOn;
    public int testXpTank = -1;
    /** GameTests only (#581): XP points sent to the Rift Tank, pushed out as liquid, and lost for want of room. */
    public int testXpRift, testXpPushed, testXpLost;

    /** #581: XP is kept on this server ({@link QuarryXp#enabled}). */
    public boolean xpOn() {
        return testXpOn != null ? testXpOn : QuarryXp.enabled();
    }

    /** #581: the tank's size in points (0 with XP off). */
    public int xpTank() {
        if (!xpOn()) return 0;
        return testXpTank >= 0 ? testXpTank : QuarryXp.tank(tier);
    }

    /** #581: points in the tank (client: the synced number). */
    public int xp() {
        return level != null && level.isClientSide() ? xpShown.get() : xpStored;
    }

    /** #581: the XP of a block about to be mined with {@code tool}: to the Rift Tank, then the tank; the rest is lost. */
    private void collectXp(ServerLevel sl, BlockPos p, BlockState bs, FakePlayer as, ItemStack tool) {
        if (!xpOn()) return;
        int pts = bs.getExpDrop(sl, p, null, as, tool);
        if (pts > 0) addXp(sl, pts);
    }

    /** #581 (GameTests too): {@code pts} XP points in: the Rift Output's Rift Tank first, then the tank. */
    public void addXp(ServerLevel sl, int pts) {
        var rift = riftTank(sl);
        if (rift != null && pts > 0) {
            long in = dev.restjack.draconicascension.laserdrill.LaserDrillMath.xpToTank(pts, rift.xp,
                    dev.restjack.draconicascension.tank.TankLogic.xpCap(dev.restjack.draconicascension.tank.TankConfig.tuning(), rift.tier));
            if (in > 0) {
                rift.xp += in;
                rift.changed();
                testXpRift += (int) in;
                pts -= (int) in;
            }
        }
        int in = QuarryXp.fits(xpStored, pts, xpTank());
        xpStored += in;
        testXpLost += pts - in;
        if (in > 0) setChanged();
    }

    /** #581: once a tick: the synced number; every {@link QuarryXp#PUSH_TICKS} liquid XP into a store on an Output or Both side. */
    private void xpTick(ServerLevel sl) {
        if (xpShown.get() != xpStored) xpShown.set(xpStored);
        if (xpStored <= 0 || Math.floorMod(sl.getGameTime() + worldPosition.asLong(), QuarryXp.PUSH_TICKS) != 0) return;
        var fluid = dev.restjack.draconicascension.ui.XpTanks.fluid();
        if (fluid == null) return;
        var res = net.neoforged.neoforge.transfer.fluid.FluidResource.of(fluid);
        for (var o : outputs()) {
            if (xpStored <= 0) break;
            if (!sl.isLoaded(o.getKey()) || !sideMode(sl, o.getKey()).out()) continue;
            ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource> h = sl.getCapability(Capabilities.Fluid.BLOCK, o.getKey(), o.getValue());
            if (h == null) continue;
            int mb = dev.restjack.draconicascension.ui.XpMath.mb(xpStored);
            long took;
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                took = h.insert(res, mb, tx); // a look only: not committed
            }
            int pts = QuarryXp.pointsFor(took); // whole points only
            if (pts <= 0) continue;
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                int moved = QuarryXp.pointsFor(h.insert(res, pts * dev.restjack.draconicascension.ui.XpMath.MB_PER_POINT, tx));
                if (moved <= 0) continue;
                tx.commit();
                xpStored -= moved;
                testXpPushed += moved;
                setChanged();
            }
        }
    }

    /** #581, server (GameTests too): {@code levels} levels (0 all) from the tank into the player. */
    public @Nullable String takeXp(@Nullable ServerPlayer p, int levels) {
        if (p == null) return reply("xp.empty");
        if (!mayEdit(p)) return reply("locked");
        if (xpStored <= 0) return reply("xp.empty");
        int now = dev.restjack.draconicascension.ui.XpTanks.request(p, dev.restjack.draconicascension.ui.XpMath.TAKE, levels, xpStored, Math.max(xpTank(), xpStored));
        if (now == xpStored) return reply("xp.empty");
        int took = xpStored - now;
        xpStored = now;
        xpShown.set(xpStored);
        setChanged();
        return ok("xp.took", NumberFormat.full(took));
    }

    public void requestTakeXp(int levels) {
        sendPacketToServer(out -> out.writeInt(levels), PKT_XP_TAKE);
    }

    /**
     * Part 4a Liquid Void: a source's bucket into (#576) the Rift Output's Rift Tank channel, else the first fluid store
     * touching a casing that takes all of it, else nowhere (voided); nothing for flowing liquid.
     */
    private void toTank(ServerLevel sl, net.minecraft.world.level.material.FluidState fs) {
        if (!fs.isSource()) return;
        var res = net.neoforged.neoforge.transfer.fluid.FluidResource.of(fs.getType());
        var rift = riftTank(sl);
        if (rift != null) {
            var h = dev.restjack.draconicascension.tank.TankTile.channelHandler(rift, sl);
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                if (h.insert(res, dev.restjack.draconicascension.laserdrill.LaserDrillTank.BUCKET, tx) == dev.restjack.draconicascension.laserdrill.LaserDrillTank.BUCKET) {
                    tx.commit();
                    rift.changed();
                    testRiftTanked++;
                    return;
                }
            }
        }
        for (var o : outputs()) {
            if (!sl.isLoaded(o.getKey()) || !sideMode(sl, o.getKey()).out()) continue; // #517: liquids go only to Output or Both
            ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource> h = sl.getCapability(Capabilities.Fluid.BLOCK, o.getKey(), o.getValue());
            if (h == null) continue;
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                if (h.insert(res, dev.restjack.draconicascension.laserdrill.LaserDrillTank.BUCKET, tx) < dev.restjack.draconicascension.laserdrill.LaserDrillTank.BUCKET)
                    continue; // not committed: nothing went in
                tx.commit();
            }
            testTanked++;
            return;
        }
    }

    /** The forgotten quarry check: the owner away (offline) for the server's number of days. Keeps the last time seen. */
    private boolean forgotten(boolean online, QuarryMath.Tuning u) {
        if (u.forgottenDays() <= 0 || owner.get() == null) return false;
        long now = System.currentTimeMillis();
        if (online || ownerSeen <= 0) {
            if (now - ownerSeen > 60_000) setChanged(); // saved about once a minute, not every tick
            ownerSeen = now;
            return false;
        }
        return QuarryMath.forgotten(now, ownerSeen, u.forgottenDays());
    }

    /** The highest block of a piece (no higher than its top; the world's lowest Y less one when it is empty). */
    static int top(ServerLevel sl, Part part) {
        LevelChunk c = sl.getChunk(part.cx(), part.cz());
        int top = sl.getMinY() - 1;
        for (int x = part.x0(); x <= part.x1(); x++)
            for (int z = part.z0(); z <= part.z1(); z++) top = Math.max(top, c.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15));
        return Math.min(top, Math.min(part.top(), sl.getMaxY()));
    }

    /**
     * A piece is done. A Tunnel with floor and lights on: the floor under it is filled where it is open (air, liquid,
     * plants) and a torch goes on the left wall every {@link QuarryMath#LIGHT_EVERY} blocks, from blocks and torches in
     * the storage touching the casings. None there: that part is skipped, {@link #skipped} is set and the status says so
     * once a job.
     */
    void afterPart(ServerLevel sl, Part part) {
        Spec s = job;
        if (s == null || s.mode() != QuarryMath.TUNNEL || !s.lights()) return;
        FakePlayer as = asOwner(sl);
        int d = s.dir(), dx = QuarryMath.dx(d), dz = QuarryMath.dz(d), rx = -dz, rz = dx, wall = -(s.tsize() - 1) / 2;
        int[] o = QuarryMath.tunnelOrigin(s); // #537: along and across count from where the tunnel starts
        int px = worldPosition.getX() + o[0], pz = worldPosition.getZ() + o[1];
        boolean short_ = false;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = part.x0(); x <= part.x1(); x++)
            for (int z = part.z0(); z <= part.z1(); z++) {
                pos.set(x, part.bottom() - 1, z);
                if (open(sl, pos) && sl.getWorldBorder().isWithinBounds(pos) && !sl.getServer().isUnderSpawnProtection(sl, pos, as)) {
                    BlockState floorBlock = take(sl, true);
                    if (floorBlock == null) short_ = true;
                    else sl.setBlockAndUpdate(pos.immutable(), floorBlock);
                }
                int along = (x - px) * dx + (z - pz) * dz, across = (x - px) * rx + (z - pz) * rz;
                if (across != wall || !QuarryMath.lightAt(s, along)) continue;
                pos.set(x, part.bottom(), z);
                if (!sl.getBlockState(pos).isAir() || !Blocks.TORCH.defaultBlockState().canSurvive(sl, pos)) continue;
                if (take(sl, false) == null) short_ = true;
                else sl.setBlockAndUpdate(pos.immutable(), Blocks.TORCH.defaultBlockState());
            }
        if (short_ && !skipped.get()) {
            skipped.set(true);
            reply("tunnel_short");
        }
    }

    /** Open for the floor: air, a liquid or a block that may be replaced (grass, snow). */
    private static boolean open(ServerLevel sl, BlockPos pos) {
        BlockState b = sl.getBlockState(pos);
        return b.isAir() || b.getBlock() instanceof LiquidBlock || b.canBeReplaced();
    }

    /** A plain full block for a floor: no block entity, does not fall, a full cube; never a quarry part. */
    static boolean floorItem(ItemResource r) {
        if (!(r.getItem() instanceof BlockItem bi)) return false;
        Block b = bi.getBlock();
        if (b instanceof FallingBlock || b instanceof QuarryControllerBlock || b instanceof QuarryPartBlock) return false;
        BlockState st = b.defaultBlockState();
        return !st.hasBlockEntity() && Block.isShapeFullBlock(st.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
    }

    /** Takes one floor block ({@code floorBlock}) or one torch from the storage touching the casings; null when there is none. */
    private @Nullable BlockState take(ServerLevel sl, boolean floorBlock) {
        for (var o : outputs()) {
            if (!sl.isLoaded(o.getKey()) || sideMode(sl, o.getKey()) == SideControl.Mode.OFF) continue; // #517: Off is left alone
            ResourceHandler<ItemResource> h = sl.getCapability(Capabilities.Item.BLOCK, o.getKey(), o.getValue());
            if (h == null) continue;
            ResourceStack<ItemResource> got = ResourceHandlerUtil.extractFirst(h, floorBlock ? QuarryTile::floorItem : r -> r.is(Items.TORCH), 1, null);
            if (got == null || got.amount() <= 0) continue;
            return floorBlock && got.resource().getItem() instanceof BlockItem bi ? bi.getBlock().defaultBlockState() : Blocks.TORCH.defaultBlockState();
        }
        return null;
    }

    private boolean ownerOnline(ServerLevel sl) {
        UUID o = owner.get();
        return o != null && sl.getServer().getPlayerList().getPlayer(o) != null;
    }

    /**
     * The owner's stand-in ({@link QuarryWorld#as}), kept while the level, the owner and the name stay the same, so the
     * tick does not build a profile and look it up again each time.
     */
    private FakePlayer asOwner(ServerLevel sl) {
        UUID o = owner.get();
        String n = owner.name();
        FakePlayer p = asPlayer;
        if (p == null || p.level() != sl || !java.util.Objects.equals(o, asId) || !java.util.Objects.equals(n, asName)) {
            p = asPlayer = QuarryWorld.as(sl, o, n);
            asId = o;
            asName = n;
        }
        return p;
    }

    private @Nullable FakePlayer asPlayer;
    private @Nullable UUID asId;
    private @Nullable String asName;

    /** The job ran to its end: it stops, lets its chunks go and tells the owner; the next queued job starts. */
    private State finish(ServerLevel sl) {
        if (keepsGround()) { // #519: what Restore now fills back (pieces the Restore module already filled are not kept)
            lastGround.load(records.save());
            lastSpec = job;
            stampLast();
            hasLast.set(true);
        }
        doneSpec = job; // #527
        if (job != null && !fillJob.get()) { // #582: the report goes in the history (a fill mines nothing)
            CompoundTag r = tally.save(mined.get());
            report.set(r);
            tallyDirty = false;
            reports.set(QuarryReport.push(reports.get(), r, QuarrySpecs.save(job), workTicks.get()));
        }
        if (job != null) done.set(doneTag(QuarrySpecs.save(job), total.get(), fillJob.get() ? filled.get() : mined.get(), fillJob.get(),
                workTicks.get(), opUsed.get())); // #534: the Jobs tab's summary
        if (job != null && trashed.get() > 0) { // #580: what the Filter destroyed
            CompoundTag d = done.get().copy();
            d.putLong("trashed", trashed.get());
            done.set(d);
        }
        if (!jobSpec.get().isEmpty()) jobSpec.set(new CompoundTag());
        onlyJob = false; // fillJob stays: the finished page still shows what the fill put down
        endRestore();
        jobOn.set(false);
        running.set(false);
        finished.set(true);
        extraHeads.clear();
        splitN = 1; // #520
        stripDone = 0;
        redo.clear();
        lane = null;
        job = null;
        plan = null;
        setChanged();
        UUID o = owner.get();
        ServerPlayer p = o == null ? null : sl.getServer().getPlayerList().getPlayer(o);
        if (alerts.event(QuarryInfo.Cause.FINISHED, sl.getGameTime(), !QuarryInfo.doneAlerts(alertMode.get()))) { // part 5: the finished alert (#535: Problems + done only)
            if (testAlerts != null) testAlerts.add(QuarryInfo.Cause.FINISHED);
            if (p != null) Feedback.chat(p, getBlockState().getBlock().getName(), Feedback.Kind.DONE, "msg.draconicascension.quarry.finished",
                    total.get(), NumberFormat.full(mined.get()), worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
            Component ores = fillJob.get() ? null : reportChat(report.get()); // #582: the ores mined, after the done line
            if (p != null && ores != null) Feedback.chat(p, getBlockState().getBlock().getName(), Feedback.line(Feedback.Kind.DONE, ores));
        }
        sl.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, volume(0.6F), 1.4F);
        finishFx(sl);
        if (next()) {
            if (p != null && QuarryInfo.doneAlerts(alertMode.get())) Feedback.chat(p, getBlockState().getBlock().getName(), Feedback.Kind.NOTICE, "msg.draconicascension.quarry.next_chat",
                    worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), queued().size());
            return State.RUNNING;
        }
        return State.FINISHED;
    }

    /** Holds the chunks this state needs ({@link QuarryMath#loadedChunks}); nothing when chunk loading is off. */
    private void tickets(ServerLevel sl, QuarryMath.Tuning u, State st) {
        int n = u.chunkLoading() ? QuarryMath.loadedChunks(st) : 0;
        long[] want;
        Plan pl = plan;
        if (n == 0) want = NO_TICKETS;
        else if (n == 1 || pl == null) {
            long own = ChunkPos.pack(worldPosition);
            if (ticketsNow != null && ticketsNow.length == 1 && ticketsNow[0] == own) return; // no array made each tick
            want = new long[]{own};
        }
        else { // part 4b: its own chunk and one for each head at work
            long own = ChunkPos.pack(worldPosition);
            long[] w = new long[1 + heads()];
            int k = 0;
            w[k++] = own;
            for (int h = 0; h < heads(); h++) {
                QuarryMath.Cursor c = head(h);
                int i = c.index < pl.total() ? c.index : restoreIndex >= 0 && passPiece[h] >= 0 ? passPiece[h] : pl.total(); // #593: the restore pass, each head's piece
                if (i >= pl.total()) continue;
                Part part = pl.part(i);
                long mine = ChunkPos.pack(part.cx(), part.cz());
                boolean dup = false;
                for (int j = 0; j < k; j++) dup |= w[j] == mine;
                if (!dup) w[k++] = mine;
            }
            want = Arrays.copyOf(w, k);
        }
        if (Arrays.equals(want, ticketsNow)) return;
        ticketsNow = want;
        QuarryTickets.sync(sl, worldPosition, want);
    }

    /** Chunks it holds now (GameTests). */
    public int heldChunks() {
        return level instanceof ServerLevel sl ? QuarryTickets.heldBy(sl, worldPosition) : 0;
    }

    // ------------------------------------------------------------------ part 5: info features

    /** The key of a find: a spawner or storage by its block, a geode by its chunk (a structure's: {@link #keepBoxes}). */
    static String findKey(String kind, BlockPos pos, int cx, int cz) {
        return switch (kind) {
            case "geode" -> kind + ":" + ChunkPos.pack(cx, cz);
            default -> "b:" + pos.asLong();
        };
    }

    /**
     * #535: puts a find on the job's list once ({@code key}); past {@link #FINDS_MAX} it is only counted. With Alerts on,
     * the owner hears of it in chat, at most once every {@link QuarryInfo#FIND_GAP} ticks.
     */
    private void addFind(ServerLevel sl, String kind, String key, String name, BlockPos at) {
        if (!findKeys.add(key)) return;
        CompoundTag all = finds.get().copy();
        ListTag l = all.getListOrEmpty("l");
        CompoundTag t = new CompoundTag();
        if (l.size() < FINDS_MAX) {
            t.putString("kind", kind);
            t.putString("key", key);
            t.putString("name", name);
            t.putInt("x", at.getX());
            t.putInt("y", at.getY());
            t.putInt("z", at.getZ());
            l.add(t);
            all.put("l", l);
        } else all.putInt("more", all.getIntOr("more", 0) + 1);
        finds.set(all);
        setChanged();
        long now = sl.getGameTime();
        if (!QuarryInfo.problems(alertMode.get()) || t.isEmpty()) return;
        if (findAlerted != Long.MIN_VALUE && now >= findAlerted && now - findAlerted < QuarryInfo.FIND_GAP) return;
        findAlerted = now;
        if (testAlerts != null) testFinds++;
        UUID o = owner.get();
        if (o == null) return;
        Component watched = Component.translatable(QuarryInfoText.L + "alert.at", worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
        dev.restjack.draconicascension.ui.AlertSender.send(sl.getServer(), o, dev.restjack.draconicascension.ui.Alerts.Channel.CHAT.bit,
                getBlockState().getBlock().getName(), watched, Component.translatable(QuarryInfoText.L + "alert.find", findLine(t)),
                net.minecraft.ChatFormatting.GOLD);
    }

    /** #582: an ore block mined, by its block id. */
    private void tallyOre(BlockState bs) {
        tally.ore(BuiltInRegistries.BLOCK.getKey(bs.getBlock()).toString());
        tallyDirty = true;
    }

    /** #582: a new job (or Cancel job) starts an empty report; the history stays. */
    private void clearReport() {
        tally.clear();
        tallyDirty = false;
        if (!report.get().isEmpty()) report.set(new CompoundTag());
    }

    /** #582: the chat line at a job's end: the ores mined, most first ({@link QuarryReport#CHAT_ORES} named); null with none. */
    static @Nullable Component reportChat(CompoundTag r) {
        List<QuarryReport.Line> ores = QuarryReport.ores(r);
        if (ores.isEmpty()) return null;
        net.minecraft.network.chat.MutableComponent list = Component.empty();
        int n = 0;
        for (QuarryReport.Line l : ores) {
            if (n == QuarryReport.CHAT_ORES) break;
            if (n++ > 0) list.append(", ");
            list.append(Component.translatable("msg.draconicascension.quarry.report.ore", oreName(l.id()), NumberFormat.full(l.count())));
        }
        long rest = QuarryReport.oreTotal(r);
        for (int k = 0; k < n; k++) rest -= ores.get(k).count();
        if (rest > 0) list.append(Component.translatable("msg.draconicascension.quarry.report.more", NumberFormat.full(rest)));
        return Component.translatable("msg.draconicascension.quarry.report", list);
    }

    /** #582: a block id's name ("Diamond Ore"); an id that is gone as it is. */
    public static Component oreName(String id) {
        var rid = net.minecraft.resources.Identifier.tryParse(id);
        var b = rid == null ? null : BuiltInRegistries.BLOCK.getOptional(rid).orElse(null);
        return b == null ? Component.literal(id) : b.getName();
    }

    /** #535: a new job (or Cancel job) starts an empty Finds list. */
    private void clearFinds() {
        findKeys.clear();
        keepBoxes.clear();
        Arrays.fill(keepPiece, -1);
        keepCache.clear();
        if (!finds.get().isEmpty()) finds.set(new CompoundTag());
    }

    /**
     * #535: the structure pieces in head {@code h}'s piece {@code i}, found once a piece; each structure goes on the
     * Finds list. With Keep structures and geodes off the list still gets them, and nothing is kept.
     */
    private List<net.minecraft.world.level.levelgen.structure.BoundingBox> keepBoxes(ServerLevel sl, int h, int i, Part part) {
        int slot = Math.min(h, keepPiece.length - 1);
        if (keepPiece[slot] == i) return keepBoxes.getOrDefault(slot, List.of());
        keepPiece[slot] = i;
        if (keepCache.size() > 4096) keepCache.clear();
        List<net.minecraft.world.level.levelgen.structure.BoundingBox> boxes = new ArrayList<>();
        for (QuarryWorld.Structure st : QuarryWorld.structures(sl, part.cx(), part.cz())) {
            boolean inPiece = false;
            for (var b : st.boxes())
                if (b.maxX() >= part.x0() && b.minX() <= part.x1() && b.maxZ() >= part.z0() && b.minZ() <= part.z1()) {
                    boxes.add(b);
                    inPiece = true;
                }
            if (inPiece) addFind(sl, "structure", "structure:" + st.id() + ":" + st.at().asLong(), "#" + st.id(), st.at());
        }
        keepBoxes.put(slot, boxes);
        return boxes;
    }

    /** The finds on the list (the client reads it from {@link #finds}). */
    public static List<CompoundTag> findList(CompoundTag all) {
        List<CompoundTag> out = new ArrayList<>();
        for (var e : all.getListOrEmpty("l")) if (e instanceof CompoundTag c) out.add(c);
        return out;
    }

    /** #535: finds past {@link #FINDS_MAX}, counted only. */
    public static int findsMore(CompoundTag all) {
        return all.getIntOr("more", 0);
    }

    /** The find's name: "Spawner", "Geode", a storage block's name, or a structure's id ("#" and the id in the tag), "Stronghold". Client and server. */
    public static Component findName(CompoundTag f) {
        String kind = f.getStringOr("kind", "");
        if (kind.equals("geode") || kind.equals("spawner")) return Component.translatable(QuarryInfoText.L + "find." + kind); // "Geode", "Spawner"
        String n = f.getStringOr("name", "");
        if (kind.equals("above")) return Component.translatable(QuarryInfoText.L + "find.above", Component.translatable(n)); // #586: "Stone Bricks above the level"
        if (n.startsWith("#")) {
            String id = n.substring(1).replace('_', ' ');
            return Component.literal(id.isEmpty() ? id : Character.toUpperCase(id.charAt(0)) + id.substring(1));
        }
        return Component.translatable(n);
    }

    /** A find in words: "Spawner at 10 -20 33". */
    public static Component findLine(CompoundTag f) {
        if (f.isEmpty()) return Component.empty();
        return Component.translatable(QuarryInfoText.L + "find", findName(f), f.getIntOr("x", 0), f.getIntOr("y", 0), f.getIntOr("z", 0));
    }

    /** Server: an info switch: {@link #INFO_BEACON}, {@link #INFO_KEEP} (#535), or the Setup page's {@link #INFO_DRAIN}. */
    public @Nullable String setInfo(@Nullable ServerPlayer p, int which, boolean on) {
        if (p != null && !mayEdit(p)) return reply("locked");
        switch (which) {
            case INFO_BEACON -> beacon.set(on);
            case INFO_KEEP -> keepFinds.set(on); // #535: from the next block on
            case INFO_MAP -> { // #583: the map hears it on its next ask
                showOnMap.set(on);
                if (level instanceof ServerLevel sl) mapEntry(sl); // #635: only the map entry (the remote's readout does not change)
            }
            case INFO_DRAIN -> { // #516: a Setup switch too; needs Liquid Void fitted and on (#540: the job set up keeps it)
                if (setupLocked()) return reply("job_set");
                if (on && !activeModules().liquidVoid()) return reply("drain_needs_void");
                drainOnly.set(on);
            }
            default -> {
                return reply("info_none");
            }
        }
        setChanged();
        String k = which == INFO_BEACON ? "beacon" : which == INFO_DRAIN ? "drain" : which == INFO_MAP ? "map" : "keep";
        return ok("info." + k + (on ? ".on" : ".off"));
    }

    /** Server: #535, the Alerts choice ({@link QuarryInfo#ALERTS_OFF} ..). */
    public @Nullable String setAlerts(@Nullable ServerPlayer p, int mode) {
        if (p != null && !mayEdit(p)) return reply("locked");
        int m = QuarryInfo.alertMode(mode);
        alertMode.set((byte) m);
        setChanged();
        return ok("alerts." + m);
    }

    public void requestAlerts(int mode) {
        sendPacketToServer(out -> out.writeByte(mode), PKT_ALERTS);
    }

    public void requestInfo(int which, boolean on) {
        sendPacketToServer(out -> out.writeByte(which).writeBoolean(on), PKT_INFO);
    }

    // ------------------------------------------------------------------ #515: redstone control and comparator

    /** Ticks between two comparator readings (the job's percent moves slowly). */
    static final int COMPARATOR_TICKS = 20;
    private boolean signalRead;
    private int comparatorNow;

    /** True when the redstone Control lets it run now. */
    public boolean redstoneRuns() {
        return RedstoneControl.STANDARD.runs(redstone.get(), signal.get() > 0);
    }

    /** Client: step the Control (1 next, -1 back, or the steps to a mode picked in the panel). */
    public void requestRedstone(int steps) {
        sendPacketToServer(out -> out.writeInt(steps), PKT_REDSTONE);
    }

    /** Steps the Control (owner, team or op only); null when taken, else the refusal key. */
    public @Nullable String stepRedstone(@Nullable ServerPlayer p, int steps) {
        if (p != null && !mayEdit(p)) return reply("locked");
        redstone.set((byte) RedstoneControl.STANDARD.step(redstone.get(), steps));
        setChanged();
        return ok("redstone", Component.translatable(RedstoneControl.STANDARD.choice(redstone.get()).key()));
    }

    /**
     * Reads the strongest signal on the controller or any of its casings. Called after loading and when a neighbour of
     * the controller or a casing changes ({@link QuarryControllerBlock}, {@link QuarryPartBlock}), never every tick.
     */
    public void readSignal() {
        if (!(level instanceof ServerLevel sl)) return;
        signalRead = true;
        int best = sl.getBestNeighborSignal(worldPosition);
        for (int dx = -1; dx <= 1 && best < 15; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos p = worldPosition.offset(dx, 0, dz);
                if (sl.isLoaded(p) && sl.getBlockState(p).is(Quarries.CASING.get())) best = Math.max(best, sl.getBestNeighborSignal(p));
            }
        dev.restjack.draconicascension.ManagedBytes.set(signal, best);
    }

    /**
     * What a comparator on the controller or a casing reads: Job progress (0 no job, 1-14 the job's percent, 15 done) or,
     * #520 option 8, Power store (the store's fill, {@link QuarryComparator#store}).
     */
    public int comparator() {
        return comparatorNow;
    }

    /** Server: #520 option 8, the comparator mode; the comparators read the new mode at once. */
    public @Nullable String setComparatorMode(@Nullable ServerPlayer p, int mode) {
        if (p != null && !mayEdit(p)) return reply("locked");
        int m = QuarryComparator.load(mode);
        dev.restjack.draconicascension.ManagedBytes.set(comparatorMode, m);
        setChanged();
        if (level instanceof ServerLevel sl) comparatorTick(sl);
        return ok("comparator", Component.translatable("screen.draconicascension.quarry.comparator." + QuarryComparator.KEYS[m]));
    }

    public void requestComparatorMode(int mode) {
        sendPacketToServer(out -> out.writeByte(mode), PKT_COMPARATOR);
    }

    private void comparatorTick(ServerLevel sl) {
        int now;
        if (QuarryComparator.load(comparatorMode.get()) == QuarryComparator.STORE) { // #520 option 8
            now = QuarryComparator.store(energy.getOPStored(), energy.getMaxOPStored());
        } else {
            Plan pl = jobOn.get() ? plan() : null;
            now = QuarryMath.comparator(pl != null, finished.get(), pl == null ? 0 : jobPercent(pl));
        }
        if (now == comparatorNow) return;
        comparatorNow = now;
        setChanged(); // #636: saved, so a comparator does not read 0 after a load
        comparatorsTold(sl);
    }

    /** Tells the comparators beside the controller and its casings to read again. */
    private void comparatorsTold(ServerLevel sl) {
        sl.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos p = worldPosition.offset(dx, 0, dz);
                if ((dx != 0 || dz != 0) && sl.isLoaded(p) && sl.getBlockState(p).is(Quarries.CASING.get()))
                    sl.updateNeighbourForOutputSignal(p, Quarries.CASING.get());
            }
    }

    /** The job's percent (0-99 until done): pieces done plus the share of the pieces being mined, as the Readout counts it. */
    private int jobPercent(Plan pl) {
        return progress(pl, false).percent();
    }

    /** #638: the job's percent, and (with {@code withBlocks}) the blocks it has still to mine at most. */
    private record Progress(int percent, long blocks) {}

    /** #638: one count for the comparator and the Readout: pieces done plus each head's share of the piece it mines. */
    private Progress progress(Plan pl, boolean withBlocks) {
        int n = pl.total(), done = 0, py = worldPosition.getY();
        double partial = 0;
        long blocks = 0;
        boolean[] working = withBlocks ? new boolean[n] : null;
        for (int h = 0; h < heads(); h++) {
            QuarryMath.Cursor c = head(h);
            if (c.index < 0 || c.index >= n) continue;
            if (working != null) working[c.index] = true;
            Part piece = pl.part(c.index), p = headPart(piece, h); // #520: each head's strip, its share of the piece
            if (p == null) continue;
            double share = (double) p.cells() / piece.cells();
            if ((stripDone & 1 << h) != 0) partial += share;
            else if (c.started()) {
                long all = (long) Math.max(0, c.top - p.bottom() + 1) * p.cells();
                long gone = Math.min(all, (long) (c.top - c.y) * p.cells() + c.cell);
                if (all > 0) partial += (double) gone / all * share;
                blocks += Math.max(0, all - gone);
            } else if (withBlocks) blocks += pieceBlocks(pl, p, py);
        }
        for (int i = 0; i < n; i++) {
            boolean isDone = mapSt != null && i < mapSt.length ? mapSt[i] == MAP_DONE || mapSt[i] == MAP_SKIPPED : i < pieceNow();
            if (isDone) done++;
            else if (working != null && !working[i]) blocks += pieceBlocks(pl, pl.part(i), py);
        }
        return new Progress(QuarryInfo.percent(done, partial, n), withBlocks ? blocks : 0);
    }

    /**
     * #633: blocks the restore pass (or a Restore fill) has still to put down at most: each kept column from the layer
     * its head is on (or the piece's bottom) up to the ground kept. Worked out at most once a second.
     */
    private long passLeft(Plan pl) {
        long now = level == null ? 0 : level.getGameTime();
        if (passLeftAt != Long.MIN_VALUE && now - passLeftAt < 20 && now >= passLeftAt) return passLeftNow;
        int n = pl.total(), minY = level == null ? 0 : level.getMinY();
        long left = 0;
        for (int i = Math.max(0, restoreIndex); i < n; i++) {
            int[] cols = records.get(i);
            if (cols == null) continue;
            Part part = pl.part(i);
            int from = part.bottom();
            for (int h = 0; h < Math.min(heads(), passPiece.length); h++)
                if (passPiece[h] == i && passY[h] != Integer.MIN_VALUE) from = Math.max(from, passY[h]);
            for (int x = part.x0(); x <= part.x1(); x++)
                for (int z = part.z0(); z <= part.z1(); z++) {
                    int g = QuarryRestore.y(cols[QuarryRestore.index(x, z)], minY);
                    if (g != Integer.MIN_VALUE) left += Math.max(0, Math.min(g, part.top()) - from + 1);
                }
        }
        passLeftAt = now;
        passLeftNow = left;
        return left;
    }

    private long passLeftAt = Long.MIN_VALUE, passLeftNow;

    /** Feeds the state to the alert tracker; sends the alert it gives (chat to the owner, when online). */
    private void alert(ServerLevel sl, State st) {
        QuarryInfo.Cause c = alerts.feed(QuarryInfo.Cause.of(st), sl.getGameTime(), !QuarryInfo.problems(alertMode.get()));
        if (c == null) return;
        if (testAlerts != null) testAlerts.add(c);
        UUID o = owner.get();
        if (o == null) return;
        Component what = Component.translatable(QuarryInfoText.L + "alert." + c.key);
        Component watched = Component.translatable(QuarryInfoText.L + "alert.at", worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
        dev.restjack.draconicascension.ui.AlertSender.send(sl.getServer(), o, dev.restjack.draconicascension.ui.Alerts.Channel.CHAT.bit,
                getBlockState().getBlock().getName(), watched, what, net.minecraft.ChatFormatting.RED);
    }

    /** #533: tells the owner (once, when online) that Ores only was removed and this quarry's job digs now. */
    private void oresNote(ServerLevel sl) {
        UUID o = owner.get();
        ServerPlayer p = o == null ? null : sl.getServer().getPlayerList().getPlayer(o);
        if (o != null && p == null) return; // wait until the owner is online
        oresNote = false;
        setChanged();
        if (p != null) dev.restjack.draconicascension.ui.Feedback.chat(p, getBlockState().getBlock().getName(), dev.restjack.draconicascension.ui.Feedback.Kind.NOTICE,
                "msg.draconicascension.quarry.ores_removed", worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
    }

    /** #533 GameTests: the Ores only note is still to be sent. */
    public boolean oresNoteDue() {
        return oresNote;
    }

    /** How the Readout looks at this quarry now; {@code full}: with the details (the reader may see them). Server. */
    public QuarryInfo.Readout readout(boolean full) {
        State st = stateNow();
        if (!full) return QuarryInfo.Readout.NONE.limited().withState(st.ordinal());
        int pct = -1, cx = chunkX.get(), cz = chunkZ.get();
        long left = -1, opt = 0;
        Plan pl = jobOn.get() ? plan() : null;
        if (pl != null) {
            Progress pr = progress(pl, true);
            pct = pr.percent();
            long blocks = pr.blocks();
            if (fillJob.get() || allDone(pl)) { // #633: a Restore fill, or the restore pass after the job
                blocks = fillJob.get() && fillTotal.get() > 0 ? Math.max(0, fillTotal.get() - filled.get()) : passLeft(pl);
                if (fillJob.get() && fillTotal.get() > 0)
                    pct = QuarryInfo.percent(0, (double) Math.min(filled.get(), fillTotal.get()) / fillTotal.get(), 1);
            }
            QuarryModules.Active m = activeModules();
            double speed = QuarryMath.perHead(QuarryMath.speed(tuning(), tier) * QuarryModules.speedFactor(effects(), m), heads(), extraHeadPercent()); // #572
            int chrono = dev.restjack.draconicascension.chrono.ChronoSpeed.at(level, worldPosition); // #587: a Chrono speed-up
            double slow = slowPct.get() / 100.0; // #520 options 5 and 6: slowed or capped
            left = QuarryInfo.secondsLeft(blocks, speed * heads() * chrono * slow);
            opt = QuarryInfo.opPerTick(workCost(), speed * chrono * slow, heads()); // #633: a fill's cost while it fills
        } else if (finished.get()) {
            pct = 100;
            left = 0;
        }
        long[] use = level instanceof ServerLevel sl ? storageUse(sl) : new long[]{0, 0};
        return new QuarryInfo.Readout(st.ordinal(), pct, left, opt, QuarryInfo.fill(use[0], use[1]), held.get(), cx, cz, true, 0, powerStatus());
    }

    /** #520 option 4: the store now (draw, input, stored, size, the low flag); none for Creative. */
    public QuarryPower.Status powerStatus() {
        if (QuarryMath.creative(tier)) return QuarryPower.Status.NONE;
        return new QuarryPower.Status(drawNow(), inputNow(), energy.getOPStored(), energy.getMaxOPStored(), lowPower.get(), slowPct.get(),
                powerCap.get(), slowByCap.get()); // #520 options 5 and 6
    }

    /** Blocks a piece holds at most (a lane: from the controller's level down; the ground is not known before). */
    private static long pieceBlocks(Plan pl, Part p, int py) {
        int top = pl instanceof QuarryMath.LanePlan ? Math.min(p.top(), py) : p.top();
        return (long) p.cells() * Math.max(0, top - p.bottom() + 1);
    }

    /** Slots in use and slots in all, of the storage touching the casings (at most {@value #FILL_SLOTS} slots a store looked at). */
    long[] storageUse(ServerLevel sl) {
        long used = 0, slots = 0;
        for (var o : outputs()) {
            if (!sl.isLoaded(o.getKey()) || !sideMode(sl, o.getKey()).out()) continue; // #517: the storage drops go to
            ResourceHandler<ItemResource> h = sl.getCapability(Capabilities.Item.BLOCK, o.getKey(), o.getValue());
            if (h == null) continue;
            int n = Math.min(h.size(), FILL_SLOTS);
            slots += n;
            for (int i = 0; i < n; i++) if (!h.getResource(i).isEmpty() && h.getAmountAsLong(i) > 0) used++;
        }
        return new long[]{used, slots};
    }

    static final int FILL_SLOTS = 4096;
    /** #517: how often an open screen's storage list and Restore numbers are worked out again. */
    static final int SCREEN_TICKS = 20;
    /** #635: the least ticks between two screen (or board) rebuilds a packet asked for. */
    static final int SCREEN_GAP = 5;
    /** #635: a packet changed what the open screen shows, and when the screen's numbers were last built. */
    private boolean screenDirty;
    private long screenBuilt = Long.MIN_VALUE / 2;
    /** Every this many ticks a quarry leaves its readout on the board, for remotes when its chunk is not loaded. */
    static final int BOARD_TICKS = 200;

    /** The last readout of each quarry (server, not saved), with when and whose: what a remote shows of an unloaded quarry. */
    /** #634: {@code access} is the quarry's access level then, for the offline Remote reading. */
    public record Seen(QuarryInfo.Readout readout, long at, @Nullable UUID owner, int access) {}

    private static final Map<String, Seen> BOARD = new java.util.concurrent.ConcurrentHashMap<>();

    public static String boardKey(String dim, BlockPos pos) {
        return dim + "|" + pos.asLong();
    }

    /** The last readout of the quarry at {@code pos} in {@code dim}, or null. */
    public static @Nullable Seen seen(String dim, BlockPos pos) {
        return BOARD.get(boardKey(dim, pos));
    }

    /** #545 ({@code /da quarry list}): every quarry on the board, by {@link #boardKey} (a copy). */
    public static Map<String, Seen> board() {
        return Map.copyOf(BOARD);
    }

    /** #634 test hook: puts (or with null removes) a board reading, as an unloaded quarry leaves one. */
    static void seenForTest(String dim, BlockPos pos, @Nullable Seen s) {
        if (s == null) BOARD.remove(boardKey(dim, pos));
        else BOARD.put(boardKey(dim, pos), s);
    }

    public static void clearBoard() {
        BOARD.clear();
        QuarryMapNet.clear(); // #583
    }

    void toBoard(ServerLevel sl) {
        BOARD.put(boardKey(sl.dimension().identifier().toString(), worldPosition), new Seen(readout(true), System.currentTimeMillis(), owner.get(), access.get()));
        mapEntry(sl);
    }

    /** #583: this quarry's entry in the map list. */
    private void mapEntry(ServerLevel sl) {
        QuarryMapNet.put(new QuarryMapMarks.Entry(mapMark(sl), owner.get(), showOnMap.get(), access.get()));
    }

    /** #583: this quarry on the map: the running job's area, or the finished job's while it shows as done. */
    QuarryMapMarks.Mark mapMark(ServerLevel sl) {
        Spec s = job != null ? job : finished.get() ? doneSpec : null;
        Plan pl = job != null ? plan() : s == null ? null : planOf(s);
        return new QuarryMapMarks.Mark(sl.dimension().identifier().toString(), worldPosition.asLong(), stateNow().ordinal(),
                pl == null ? null : QuarryMapMarks.area(pl.bounds()));
    }

    /** #630: set while the chunk unloads, so {@link #setRemoved} keeps the tickets (the quarry is still there). */
    private boolean unloading;

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel sl) dev.restjack.draconicascension.weave.WeaveBuiltIns.changed(sl, worldPosition.above(), this); // #669: its Relay reads it again
    }

    @Override
    public void onChunkUnloaded() {
        unloading = true;
        if (level instanceof ServerLevel sl) toBoard(sl);
        super.onChunkUnloaded();
    }

    /**
     * #630: removed without {@link #preRemoveSideEffects} (/setblock, /fill, or a mod placing with the "no side
     * effects" flag): let the chunks, the board and the map entry go here too. Not on a chunk unload.
     */
    @Override
    public void setRemoved() {
        super.setRemoved();
        if (!unloading && level instanceof ServerLevel sl) forget(sl, worldPosition);
    }

    /** Lets go of everything that names this quarry outside the block: chunks, the sleeping entry, board and map. */
    private void forget(ServerLevel sl, BlockPos pos) {
        QuarryTickets.releaseAll(sl, pos);
        QuarryTickets.awake(pos, owner.get());
        BOARD.remove(boardKey(sl.dimension().identifier().toString(), pos)); // part 5: a remote no longer finds it
        QuarryMapNet.remove(boardKey(sl.dimension().identifier().toString(), pos)); // #583: off the map
        ticketsNow = new long[0];
    }

    // ------------------------------------------------------------------ interaction

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer)) {
            if (!formed.get() && hand == InteractionHand.MAIN_HAND && (player.isShiftKeyDown() || fitOf(player.getMainHandItem()) == null))
                clientFx.ghost(this); // #578: the build helper's outline
            return InteractionResult.SUCCESS;
        }
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ItemStack held = player.getMainHandItem();
        if (!player.isShiftKeyDown() && fitOf(held) != null) { // part 4a: a module goes in a slot
            String no = insertModule((ServerPlayer) player, held);
            Feedback.bar(player, Feedback.line(no == null ? Feedback.Kind.DONE : Feedback.Kind.FAIL, status.get()));
            return InteractionResult.CONSUME;
        }
        if (!mayUse((ServerPlayer) player)) { // #584: the access level keeps them out
            Feedback.bar(player, accessRefusal());
            return InteractionResult.CONSUME;
        }
        if (!formed.get()) { // #511: say what is missing to build it (bar and the screen's status line)
            Component hint = buildHint();
            setStatus(hint, false);
            Feedback.bar(player, Feedback.line(Feedback.Kind.NOTICE, hint));
        }
        player.openMenu(this, worldPosition);
        return InteractionResult.CONSUME;
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new QuarryMenu(id, inv, this);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public void onTilePlaced(net.minecraft.world.item.context.BlockPlaceContext context, BlockState state) {
        owner.placed(context.getPlayer());
    }

    // ------------------------------------------------------------------ #669: the crystal on the Crystal Weave

    /** #669: the Weave Relay the quarry's crystal is linked to (saved on the controller, not on the dropped item), or null. */
    private @Nullable BlockPos weaveRelay;
    /** #669: the Weave's pause power (not saved: the Relay gives it again when it loads) and the status port last told. */
    private int weavePause, weaveSent = -1;

    /** Each tick after the state is set: its Relay hears when running / stopped changes; once a second the link is checked. */
    private void weaveTick(ServerLevel sl, State st) {
        if (weaveRelay == null) return;
        BlockPos node = worldPosition.above();
        if (Math.floorMod(sl.getGameTime() + worldPosition.asLong(), 20) == 0) {
            dev.restjack.draconicascension.weave.WeaveBuiltIns.check(sl, node, this);
            if (weaveRelay == null) return;
        }
        int now = dev.restjack.draconicascension.weave.WeaveBuiltIns.quarryStatus(st);
        if (now == weaveSent) return;
        weaveSent = now;
        dev.restjack.draconicascension.weave.WeaveBuiltIns.changed(sl, node, this);
    }

    @Override
    public dev.restjack.draconicascension.weave.WeaveBuiltIns.Kind weaveKind() {
        return dev.restjack.draconicascension.weave.WeaveBuiltIns.QUARRY;
    }

    @Override
    public int weaveTier() {
        return tier;
    }

    @Override
    public @Nullable BlockPos weaveRelay() {
        return weaveRelay;
    }

    @Override
    public void setWeaveRelay(@Nullable BlockPos relay) {
        weaveRelay = relay == null ? null : relay.immutable();
        weaveSent = -1;
        if (relay == null) weavePause = 0;
        setChanged();
    }

    @Override
    public boolean weaveMayEdit(ServerPlayer p) {
        return mayEdit(p);
    }

    @Override
    public String weaveOwnerName() {
        return owner.name();
    }

    @Override
    public int weaveSignal(int port) {
        return port == dev.restjack.draconicascension.weave.WeaveBuiltIns.QUARRY_STATUS ? dev.restjack.draconicascension.weave.WeaveBuiltIns.quarryStatus(stateNow()) : 0;
    }

    @Override
    public void weavePower(int port, int power) {
        if (port != dev.restjack.draconicascension.weave.WeaveBuiltIns.QUARRY_PAUSE || weavePause == power) return;
        weavePause = power;
        setChanged();
    }

    /** #669: the Weave's pause power now (0: not paused by the Weave). */
    public int weavePause() {
        return weavePause;
    }

    @Override
    public @Nullable ResourceHandler<ItemResource> weaveItems(int port) {
        return port == dev.restjack.draconicascension.weave.WeaveBuiltIns.QUARRY_ITEMS ? heldOut : null;
    }

    /** #669: the held drops ({@link #pending}) for the Weave's items port: take only, nothing goes in. */
    private final ResourceHandler<ItemResource> heldOut = new HeldOut();

    private final class HeldOut extends net.neoforged.neoforge.transfer.transaction.SnapshotJournal<List<ItemStack>> implements ResourceHandler<ItemResource> {
        @Override public int size() { return pending.size(); }
        @Override public ItemResource getResource(int i) { return i >= 0 && i < pending.size() ? ItemResource.of(pending.get(i)) : ItemResource.EMPTY; }
        @Override public long getAmountAsLong(int i) { return i >= 0 && i < pending.size() ? pending.get(i).getCount() : 0; }
        @Override public long getCapacityAsLong(int i, ItemResource r) { return i >= 0 && i < pending.size() ? pending.get(i).getMaxStackSize() : 0; }
        @Override public boolean isValid(int i, ItemResource r) { return false; }
        @Override public int insert(int i, ItemResource r, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext tx) { return 0; }

        @Override
        public int extract(int i, ItemResource r, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext tx) {
            if (i < 0 || i >= pending.size() || amount <= 0 || r.isEmpty()) return 0;
            ItemStack s = pending.get(i);
            if (s.isEmpty() || !r.matches(s)) return 0;
            int n = Math.min(amount, s.getCount());
            updateSnapshots(tx);
            pending.set(i, s.copyWithCount(s.getCount() - n)); // emptied stacks stay until the commit, so the slots keep their places
            return n;
        }

        @Override protected List<ItemStack> createSnapshot() { return pending.stream().map(ItemStack::copy).toList(); }

        @Override
        protected void revertToSnapshot(List<ItemStack> snap) {
            pending.clear();
            for (ItemStack s : snap) pending.add(s.copy());
        }

        @Override
        protected void onRootCommit(List<ItemStack> original) {
            pending.removeIf(ItemStack::isEmpty);
            held.set(pending.stream().mapToInt(ItemStack::getCount).sum());
            setChanged();
        }
    }

    @Override public UUID accessOwner() { return owner.get(); }
    @Override public String accessOwnerName() { return owner.name(); }

    /** Broken: its chunks let go. The job, the held items and the OP go onto the dropped item (never into the world). */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel sl) {
            dev.restjack.draconicascension.weave.WeaveBuiltIns.broken(sl, pos.above(), this); // #669: its crystal's Weave link goes on both ends
            forget(sl, pos);
            look.removed(sl, pos); // #514: its parts go dark
            if (!dev.restjack.draconicascension.Dismantle.wrenching()) dropModules(sl, pos); // #579
        }
        super.preRemoveSideEffects(pos, state);
    }

    /**
     * #579: broken without a wrench, the modules drop as items (the Rift Output with its channel); the job, settings,
     * queue, held items and OP stay on the dropped controller. The wrench pick-up keeps the modules on it too.
     */
    private void dropModules(ServerLevel sl, BlockPos pos) {
        List<ItemStack> items = moduleItems();
        if (items.isEmpty()) return;
        CompoundTag rift = riftLink();
        boolean linked = false;
        for (ItemStack st : items) {
            if (rift != null && !linked && isRiftOutput(st)) {
                QuarryModuleItem.setLink(st, rift);
                linked = true;
            }
            net.minecraft.world.Containers.dropItemStack(sl, pos.getX(), pos.getY(), pos.getZ(), st);
        }
        writeMods(List.of(), modulesOff(), filterRules(), linked ? null : rift);
    }

    /**
     * #579: the dropped controller's data when it was not picked up with a wrench: no module items (they drop on their
     * own, {@link #dropModules}), and no Rift Output channel when that went with its module.
     */
    private void stripModuleItems(CompoundTag t) {
        CompoundTag m = t.getCompound("mods").orElse(null);
        if (m == null || !m.contains("items")) return;
        boolean rift = moduleItems().stream().anyMatch(QuarryTile::isRiftOutput);
        m = m.copy();
        m.remove("items");
        if (rift) m.remove("rift");
        if (m.equals(modsDefault())) t.remove("mods");
        else t.put("mods", m);
    }

    // ------------------------------------------------------------------ save + item

    private HolderLookup.Provider registries() {
        if (level != null) return level.registryAccess();
        return loadLookup != null ? loadLookup : RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    /** #540: a world loading gives the registries with the save (data-pack ones too, e.g. enchantments); kept for {@link #load}. */
    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput input) {
        loadLookup = input.lookup();
        try {
            super.loadAdditional(input);
        } finally {
            loadLookup = null;
        }
    }

    /** #540: a save with an old Turn setup loaded before the level was known is loaded again with the world's heights. */
    @Override
    public void setLevel(net.minecraft.world.level.Level l) {
        super.setLevel(l);
        CompoundTag t = loadLater;
        loadLater = null;
        if (t != null) load(t, false);
    }

    /** Settings, job, cursor and held items ({@code item}: the dropped item's copy, with the OP). */
    CompoundTag data(boolean item) {
        CompoundTag t = new CompoundTag();
        // #540: a queued job being edited is not saved as Setup (the edit is not kept): Setup as it was before the edit
        Spec set = queueEdit.get() >= 0 && editFrom != null ? editFrom : setup();
        t.putInt("dir", set.dir());
        t.putInt("length", set.length());
        t.putInt("floor", set.floor());
        t.putBoolean("finished", finished.get());
        t.putLong("mined", mined.get());
        if (xpStored > 0) t.putInt("xp", xpStored); // #581
        if (!item && comparatorNow > 0) t.putByte("comparator_now", (byte) comparatorNow); // #636
        if (trashed.get() > 0) t.putLong("trashed", trashed.get()); // #580
        if (!set.equals(Spec.DEFAULT)) t.put("setup", QuarrySpecs.save(set));
        if (!queue.get().isEmpty()) t.put("queue", queue.get().copy());
        if (ownerSeen > 0) t.putLong("seen", ownerSeen);
        if (!mods.get().equals(modsDefault())) t.put("mods", mods.get().copy());
        t.putByte("alerts", (byte) alertMode.get()); // #535 (part 5 saved "muted"; a save with neither is a new quarry, see load)
        if (beacon.get()) t.putBoolean("beacon", true);
        if (!keepFinds.get()) t.putBoolean("no_keep", true); // #535
        if (!showOnMap.get()) t.putBoolean("no_map", true); // #583
        if (!item && !finds.get().isEmpty()) t.put("finds", finds.get().copy());
        if (oresNote) t.putBoolean("ores_note", true); // #533: Ores only removed, the note not sent yet
        if (redstone.get() != 0) t.putInt("red", redstone.get()); // #515
        if (volume.get() != QuarryVolume.FULL) t.putInt("vol", volume.get()); // #530
        if (headsSet.get() != QuarryHeads.ALL) t.putInt("heads_use", headsSet.get()); // #554
        if (autoThrottle.get()) t.putBoolean("throttle", true); // #520 option 5
        if (powerCap.get() > 0) t.putLong("power_cap", powerCap.get()); // #520 option 6
        if (comparatorMode.get() != QuarryComparator.JOB) t.putByte("cmp_mode", (byte) comparatorMode.get()); // #520 option 8
        if (access.get() != QuarryAccess.DEFAULT) t.putByte("access", (byte) access.get()); // #584
        if (!tally.isEmpty()) t.put("tally", tally.save(0)); // #582 (small: at most QuarryReport.KINDS_MAX ores)
        if (!reports.get().isEmpty()) t.put("reports", reports.get().copy());
        if (set.drain()) t.putBoolean("drain_only", true); // #516 (#540: Setup's; the job keeps its own in jspec)
        t.putBoolean("restore_pass", true); // #511 follow-up: Restore is the restore pass (older saves: see load)
        if (fillJob.get()) { // #527 redesign: the Jobs tab's fill progress
            t.putBoolean("fill_job", true);
            t.putLong("fill_total", fillTotal.get());
        }
        if (jobOn.get() && job != null) {
            t.putBoolean("job", true);
            t.putBoolean("running", running.get());
            t.put("jspec", QuarrySpecs.save(job));
            t.putBoolean("jdrain", job.drain()); // #540: Drain only went with the job (a save without it: see load)
            if (lane != null) {
                t.putInt("jdir", lane.dir());
                t.putInt("jwidth", lane.width());
                t.putInt("jlength", lane.length());
            }
            t.putInt("ox", originX);
            t.putInt("oz", originZ);
            t.putInt("fy", floorY);
            t.putInt("index", cursor.index);
            t.putInt("total", total.get());
            if (workTicks.get() > 0) t.putLong("wticks", workTicks.get()); // #534
            if (opUsed.get() > 0) t.putLong("opused", opUsed.get());
            if (skipped.get()) t.putBoolean("skipped", true);
            if (cursor.started()) {
                t.putInt("top", cursor.top);
                t.putInt("y", cursor.y);
                t.putInt("cell", cursor.cell);
            }
            // part 4b: the Extra Heads, the next free piece, pieces given back, the map
            t.putInt("next", nextPiece);
            if (!extraHeads.isEmpty()) {
                ListTag hs = new ListTag();
                for (QuarryMath.Cursor c : extraHeads) hs.add(new net.minecraft.nbt.IntArrayTag(new int[]{c.index, c.top, c.y, c.cell}));
                t.put("heads", hs);
            }
            t.putInt("split", splitN); // #520: the heads share a piece (a save without it: each head had its own chunk)
            if (stripDone != 0) t.putInt("sdone", stripDone);
            if (!redo.isEmpty()) t.putIntArray("redo", redo.stream().mapToInt(Integer::intValue).toArray());
            CompoundTag mt = mapCx != null ? mapTag() : savedMap;
            if (mt != null && !mt.isEmpty()) t.put("map", mt);
            // #511 follow-up; #540: not on the dropped controller (placed elsewhere, the kept ground is not where the job is)
            if (!item && !records.isEmpty()) t.put("restore", records.save());
            if (!item && !made.isEmpty()) t.putLongArray("made", made.toLongArray()); // #519
            if (!item && plugsMined > 0) t.putLong("plugs", plugsMined);
            if (!item && flatDeep > 0) t.putLong("fdeep", flatDeep); // #586
            if (!item && swept > 0) t.putLong("swept", swept); // #570
            if (onlyJob) t.putInt("only", onlyPrep); // #519: a Restore only job, the next piece to shape
            if (onlyJob && !item && onlyPrep > 0) t.putIntArray("only_from", onlyFrom); // #594: for the log line
            if (!item && restoreIndex >= 0) {
                t.putIntArray("restoring", new int[]{restoreIndex, Integer.MIN_VALUE, restoreMissing, (int) Math.min(Integer.MAX_VALUE, restorePlaced)});
                int[] rp = new int[passPiece.length * 2]; // #593: each head's piece in the pass, and its layer
                for (int h = 0; h < passPiece.length; h++) {
                    rp[2 * h] = passPiece[h];
                    rp[2 * h + 1] = passY[h];
                }
                t.putIntArray("rpass", rp);
            }
            else if (!item && (restorePlaced > 0 || restoreMissing > 0)) t.putIntArray("restoring", new int[]{-1, 0, restoreMissing, (int) Math.min(Integer.MAX_VALUE, restorePlaced)});
            int[] hr = new int[heads() * 2]; // #517: each head's piece it fills back, and its layer
            boolean any = false;
            for (int h = 0; h < heads() && h < headRestore.length; h++) {
                hr[2 * h] = headRestore[h];
                hr[2 * h + 1] = headRestoreY[h];
                any |= headRestore[h] >= 0;
            }
            if (any && !item) {
                t.putIntArray("rheads", hr);
                t.putBoolean("rstrips", true); // #595: each head fills its own strip (a save without it: the built-in head the whole piece)
            }
        }
        if (!item && doneSpec != null && finished.get()) t.put("done_spec", QuarrySpecs.save(doneSpec)); // #527: the Jobs tab's Restore
        if (!item && !jobOn.get() && finished.get()) { // #534: the Jobs tab keeps the finished job's summary and map
            if (!done.get().isEmpty()) t.put("done", done.get().copy());
            CompoundTag mt = mapCx != null ? mapTag() : map.get();
            if (!mt.isEmpty()) t.put("done_map", mt.copy());
        }
        if (!item && lastSpec != null) { // #519: Restore now (kept in the world only: the ground is where the quarry stands)
            t.put("last_spec", QuarrySpecs.save(lastSpec));
            if (!lastGround.isEmpty()) t.put("last_ground", lastGround.save());
            if (lastDim != null) { // #594
                t.putString("last_dim", lastDim);
                t.putLong("last_at", lastAt);
            }
        }
        // #517: the Restore tab, the storage sides
        t.put("rset", restoreSet.get().copy());
        if (!sides.isEmpty()) t.put("sides", sides.save());
        if (sidesLegacy) t.putBoolean("sides_legacy", true);
        if (!pending.isEmpty()) {
            ListTag list = new ListTag();
            var ops = RegistryOps.create(NbtOps.INSTANCE, registries());
            for (ItemStack s : pending) {
                CompoundTag e = new CompoundTag();
                e.store("item", ItemStack.CODEC, ops, s);
                list.add(e);
            }
            t.put("pending", list);
        }
        if (item && energy.getOPStored() > 0) t.putLong("e", energy.getOPStored());
        return t;
    }

    /**
     * #532: an old Lane with Turn at the end ({@code turned}) as the Box it covered ({@link QuarryMath#turnBox}), from
     * this quarry's place and tier; any other setup as it is.
     */
    Spec unturn(Spec s, boolean turned) {
        return unturn(s, turned, QuarryMath.width(tuning(), tier));
    }

    /**
     * #540: {@code width} the lane's; a Box wider than the tier allows stays the Lane (Turn dropped), so it is not refused
     * or dropped from the queue. Without a level (a world loading) the heights are a guess: {@link #setLevel} loads again.
     */
    private Spec unturn(Spec s, boolean turned, int width) {
        if (!turned || s.mode() != QuarryMath.LANE) return s;
        if (level == null) turnNoLevel = true;
        int minY = level == null ? -64 : level.getMinY(), maxY = level == null ? 319 : level.getMaxY();
        return QuarryMath.unturn(s, width, QuarryMath.boxSide(tuning(), tier), worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), minY, maxY);
    }

    /** #540: a Turn setup was converted with no level (heights guessed), and the save to load again once it has one. */
    private boolean turnNoLevel;
    private @Nullable CompoundTag loadLater;
    /** #540: the registries the world is loading with (a block entity has no level yet then), for the held items. */
    private HolderLookup.@Nullable Provider loadLookup;

    /** #532: a saved setup, an old Turn lane as its Box. */
    private Spec loadSpec(CompoundTag t) {
        return unturn(QuarrySpecs.load(t), QuarrySpecs.turned(t));
    }

    void load(CompoundTag t, boolean item) {
        Spec set = t.getCompound("setup").map(QuarrySpecs::load).orElse(Spec.DEFAULT);
        boolean turned = t.getBooleanOr("turn", false) || t.getCompound("setup").map(QuarrySpecs::turned).orElse(false);
        apply(unturn(set.withLane(t.getIntOr("dir", QuarryMath.NORTH), Math.max(1, t.getIntOr("length", DEFAULT_LENGTH)),
                t.getIntOr("floor", QuarryMath.FLOOR_BEDROCK)), turned));
        CompoundTag q = t.getCompound("queue").map(CompoundTag::copy).orElseGet(CompoundTag::new);
        ListTag jobs = new ListTag(); // #532: queued Turn lanes as their Boxes
        for (Tag e : q.getList("jobs").orElseGet(ListTag::new)) if (e instanceof CompoundTag c) jobs.add(QuarrySpecs.turned(c) ? QuarrySpecs.save(loadSpec(c)) : c);
        if (q.contains("jobs")) q.put("jobs", jobs);
        queue.set(q);
        ownerSeen = t.getLongOr("seen", 0L);
        plan = null;
        finished.set(t.getBooleanOr("finished", false));
        mined.set(Math.max(0, t.getLongOr("mined", 0L)));
        xpStored = Math.max(0, t.getIntOr("xp", 0)); // #581
        if (!item) comparatorNow = Math.max(0, Math.min(15, t.getByteOr("comparator_now", (byte) 0))); // #636
        xpShown.set(xpStored);
        trashed.set(Math.max(0, t.getLongOr("trashed", 0L))); // #580
        // #535: Alerts (a part 5 save keeps what it had: muted is Off, else Problems + done; a new quarry is Off).
        // A part 5 save's "no_finds" (Stop at finds off) and its "found" and "passed" (paused at a find) are dropped:
        // the job just carries on
        alertMode.set((byte) QuarryInfo.loadAlertMode(t.contains("alerts") ? t.getByteOr("alerts", (byte) 0) : -1, t.contains("finished"),
                t.getBooleanOr("muted", false)));
        beacon.set(t.getBooleanOr("beacon", false));
        keepFinds.set(!t.getBooleanOr("no_keep", false));
        showOnMap.set(!t.getBooleanOr("no_map", false)); // #583
        finds.set(item ? new CompoundTag() : t.getCompound("finds").map(CompoundTag::copy).orElseGet(CompoundTag::new));
        findKeys.clear();
        for (CompoundTag fd : findList(finds.get())) findKeys.add(fd.getStringOr("key", ""));
        keepBoxes.clear();
        Arrays.fill(keepPiece, -1);
        oresNote = t.getBooleanOr("ores_only", false) || t.getBooleanOr("ores_note", false); // #533: Ores only digs now
        redstone.set((byte) RedstoneControl.STANDARD.load(t.getIntOr("red", 0))); // #515 (older saves: Always on)
        access.set((byte) QuarryAccess.load(t.getByteOr("access", (byte) QuarryAccess.DEFAULT))); // #584 (older saves: Team, as before)
        tally.load(t.getCompoundOrEmpty("tally")); // #582
        report.set(tally.isEmpty() ? new CompoundTag() : tally.save(Math.max(0, t.getLongOr("mined", 0L))));
        tallyDirty = false;
        reports.set(t.getCompound("reports").map(CompoundTag::copy).orElseGet(CompoundTag::new));
        drainOnly.set(t.getBooleanOr("drain_only", false));
        // #527 redesign: a save's "restore_only" (the Setup page's Fill, gone) is dropped; a fill job under way carries on
        onlyJob = t.getBooleanOr("job", false) && t.contains("only");
        fillJob.set(onlyJob || t.getBooleanOr("fill_job", false)); // #527 redesign
        fillTotal.set(Math.max(0, t.getLongOr("fill_total", 0L)));
        onlyPrep = item ? 0 : t.getIntOr("only", 0);
        Arrays.fill(onlyFrom, 0); // #594
        int[] of = item ? new int[0] : t.getIntArray("only_from").orElse(new int[0]);
        System.arraycopy(of, 0, onlyFrom, 0, Math.min(of.length, onlyFrom.length));
        levelTop = null;
        ringSeed = null; // #589
        lastSpec = item ? null : t.getCompound("last_spec").map(this::loadSpec).orElse(null);
        lastGround.clear();
        if (!item) t.getCompound("last_ground").ifPresent(lastGround::load);
        lastDim = item ? null : t.getString("last_dim").orElse(null); // #594
        lastAt = item ? 0L : t.getLongOr("last_at", 0L);
        hasLast.set(lastSpec != null);
        doneSpec = item ? null : t.getCompound("done_spec").map(this::loadSpec).orElse(null); // #527
        endRestore();
        if (t.getBooleanOr("job", false)) {
            // part 1 saves have no jspec: a Lane job
            job = t.getCompound("jspec").map(QuarrySpecs::load).orElseGet(() -> Spec.DEFAULT.withLane(t.getIntOr("jdir", 0), t.getIntOr("jlength", 1),
                    QuarryMath.FLOOR_BEDROCK));
            // #532: a job saved as a Lane with Turn goes on as the Box it covers, from its first piece (the chunks
            // already mined are air now, so going over them again is quick and free); its map and kept ground start over
            boolean jobTurned = job.mode() == QuarryMath.LANE && (t.getBooleanOr("jturn", false) || t.getCompound("jspec").map(QuarrySpecs::turned).orElse(false));
            if (jobTurned) { // #540: one too wide for the tier goes on as the plain Lane, where it was
                int w = Math.max(1, t.getIntOr("jwidth", QuarryMath.width(tuning(), tier)));
                Spec box = unturn(job.withLane(t.getIntOr("jdir", job.dir()), t.getIntOr("jlength", job.length()), job.floor()), true, w);
                if (box.mode() == QuarryMath.BOX) job = box;
                else jobTurned = false;
            }
            // #540: a save from before Drain only went with the job: the tile's switch was the set job's
            if (!t.contains("jdrain") && t.getBooleanOr("drain_only", false) && job.mode() != QuarryMath.TUNNEL) job = job.withDrain(true);
            lane = job.mode() == QuarryMath.LANE
                    ? new QuarryMath.Lane(t.getIntOr("jdir", 0), t.getIntOr("jwidth", 1), t.getIntOr("jlength", 1))
                    : null;
            jobMode.set((byte) job.mode());
            skipped.set(t.getBooleanOr("skipped", false));
            originX = t.getIntOr("ox", worldPosition.getX() >> 4);
            originZ = t.getIntOr("oz", worldPosition.getZ() >> 4);
            if (item) { // placed again somewhere else: the lane starts from where the controller is now
                originX = worldPosition.getX() >> 4;
                originZ = worldPosition.getZ() >> 4;
            }
            floorY = t.getIntOr("fy", 0);
            cursor.index = Math.max(0, t.getIntOr("index", 0));
            cursor.top = t.getIntOr("top", QuarryMath.Cursor.UNSET);
            cursor.y = t.getIntOr("y", 0);
            cursor.cell = Math.max(0, Math.min(QuarryMath.CELLS - 1, t.getIntOr("cell", 0)));
            if (item) cursor.top = QuarryMath.Cursor.UNSET; // a new spot: the chunk is read again from its top
            nextPiece = Math.max(cursor.index + 1, t.getIntOr("next", cursor.index + 1)); // part 1 to 4a saves: one head
            extraHeads.clear();
            for (Tag e : t.getList("heads").orElseGet(ListTag::new)) {
                if (!(e instanceof net.minecraft.nbt.IntArrayTag a) || a.getAsIntArray().length < 4) continue;
                int[] v = a.getAsIntArray();
                QuarryMath.Cursor c = new QuarryMath.Cursor();
                c.index = Math.max(0, v[0]);
                c.top = item ? QuarryMath.Cursor.UNSET : v[1];
                c.y = v[2];
                c.cell = Math.max(0, Math.min(QuarryMath.CELLS - 1, v[3]));
                extraHeads.add(c);
            }
            // #520: a save from before (no "split") with Extra Heads: each had its own chunk; syncHeads hands their pieces back
            splitN = t.contains("split") ? Math.max(0, t.getIntOr("split", 1)) : extraHeads.isEmpty() ? 1 : 0;
            stripDone = item ? 0 : t.getIntOr("sdone", 0); // placed again somewhere else: every strip is read again from its top
            redo.clear();
            for (int r : t.getIntArray("redo").orElse(new int[0])) redo.add(r);
            mapCx = mapCz = mapOre = null;
            mapSt = null;
            savedMap = t.getCompound("map").map(CompoundTag::copy).orElse(null);
            if (jobTurned) { // #532: the Box goes from its first piece (its pieces are in another order than the lane's)
                cursor.index = 0;
                cursor.top = QuarryMath.Cursor.UNSET;
                cursor.y = 0;
                cursor.cell = 0;
                nextPiece = 1;
                extraHeads.clear();
                splitN = 1;
                stripDone = 0;
                redo.clear();
                savedMap = null;
            }
            if (!item && !jobTurned) { // #511 follow-up: placed somewhere else, the kept ground is not where the job is any more
                t.getCompound("restore").ifPresent(records::load);
                for (long k : t.getLongArray("made").orElse(new long[0])) made.add(k); // #519
                plugsMined = t.getLongOr("plugs", 0L);
                flatDeep = t.getLongOr("fdeep", 0L); // #586
                swept = t.getLongOr("swept", 0L); // #570
                int[] r = t.getIntArray("restoring").orElse(new int[0]);
                Arrays.fill(passPiece, -1);
                Arrays.fill(passY, Integer.MIN_VALUE);
                if (r.length >= 4) {
                    restoreIndex = r[0];
                    restoreMissing = r[2];
                    restorePlaced = r[3];
                }
                int[] rp = t.getIntArray("rpass").orElse(null); // #593
                if (rp != null) {
                    for (int k = 0; k + 1 < rp.length && k / 2 < passPiece.length; k += 2) {
                        passPiece[k / 2] = rp[k];
                        passY[k / 2] = rp[k + 1];
                    }
                } else if (restoreIndex >= 0) { // a save from before #593: the built-in head was on restoreIndex, at r[1]
                    passPiece[0] = restoreIndex;
                    passY[0] = r[1];
                }
                filled.set(restorePlaced); // #527 redesign
                int[] hr = t.getIntArray("rheads").orElse(new int[0]); // #517
                Arrays.fill(headRestore, -1);
                Arrays.fill(headCopy, null);
                Arrays.fill(headCopyPiece, -1);
                for (int k = 0; k + 1 < hr.length && k / 2 < headRestore.length; k += 2) {
                    headRestore[k / 2] = hr[k];
                    headRestoreY[k / 2] = hr[k + 1];
                }
                // #595: a save from before, the heads sharing a piece: the built-in head filled all of it; now every head
                // fills its own strip (only air is filled, so the others go from the bottom)
                if (!t.contains("rstrips") && splitN != 0 && !extraHeads.isEmpty() && headRestore[0] >= 0)
                    for (int g = 1; g <= extraHeads.size() && g < headRestore.length; g++) {
                        headRestore[g] = headRestore[0];
                        headRestoreY[g] = Integer.MIN_VALUE;
                    }
            }
            jobOn.set(true);
            running.set(t.getBooleanOr("running", false));
            total.set(lane != null ? lane.total() : Math.max(0, t.getIntOr("total", 0)));
            index.set(cursor.index);
            jobSpec.set(QuarrySpecs.save(job)); // #534 (older saves too)
            workTicks.set(Math.max(0, t.getLongOr("wticks", 0L)));
            opUsed.set(Math.max(0, t.getLongOr("opused", 0L)));
            done.set(new CompoundTag());
        } else {
            lane = null;
            job = null;
            jobOn.set(false);
            running.set(false);
            total.set(0);
            index.set(0);
            endHeads();
            jobSpec.set(new CompoundTag()); // #534: a finished job's summary and map stay on the Jobs tab
            boolean keep = !item && finished.get();
            done.set(keep ? t.getCompound("done").map(CompoundTag::copy).orElseGet(CompoundTag::new) : new CompoundTag());
            if (keep) t.getCompound("done_map").ifPresent(m -> map.set(m.copy()));
        }
        pending.clear();
        var ops = RegistryOps.create(NbtOps.INSTANCE, registries());
        for (Tag e : t.getList("pending").orElseGet(ListTag::new)) {
            if (!(e instanceof CompoundTag c)) continue;
            ItemStack s = c.read("item", ItemStack.CODEC, ops).orElse(ItemStack.EMPTY);
            if (!s.isEmpty()) pending.add(s);
        }
        held.set(pending.stream().mapToInt(ItemStack::getCount).sum());
        mods.set(t.getCompound("mods").map(CompoundTag::copy).orElseGet(this::modsDefault));
        // #554: the Heads setting, kept sensible for the modules loaded
        headsSet.set((byte) QuarryHeads.keep(Math.max(0, Math.min(QuarryMath.HEADS[QuarryMath.CREATIVE], t.getIntOr("heads_use", QuarryHeads.ALL))), maxHeads()));
        autoThrottle.set(t.getBooleanOr("throttle", false)); // #520 option 5 (older saves: off)
        powerCap.set(Math.max(0, Math.min(POWER_CAP_MAX, t.getLongOr("power_cap", 0L)))); // #520 option 6 (older saves: no cap)
        dev.restjack.draconicascension.ManagedBytes.set(comparatorMode, QuarryComparator.load(t.getByteOr("cmp_mode", (byte) QuarryComparator.JOB))); // #520 option 8
        // #530: the Sound volume; a save from before it with a Muffler in and on plays at the Muffler's fifth. #540: a
        // Creative one's Muffler was built in (present() leaves retired kinds out): on unless switched off; it is then
        // switched off, so it counts once
        boolean creativeMuffler = QuarryModules.builtIn(tier) && !modulesOff().contains(QuarryModules.Kind.MUFFLER);
        boolean oldMuffler = creativeMuffler || fitted().stream().anyMatch(f -> f.kind() == QuarryModules.Kind.MUFFLER)
                && !modulesOff().contains(QuarryModules.Kind.MUFFLER);
        volume.set((byte) QuarryVolume.load(t.getIntOr("vol", oldMuffler ? QuarryVolume.MUFFLED : QuarryVolume.FULL)));
        if (creativeMuffler) {
            java.util.Set<QuarryModules.Kind> off = java.util.EnumSet.noneOf(QuarryModules.Kind.class);
            off.addAll(modulesOff());
            off.add(QuarryModules.Kind.MUFFLER);
            writeMods(moduleItems(), off, filterRules());
        }
        overflowModules(); // an upgraded or changed controller: modules beyond its slots are held, never lost
        // #511 follow-up: a save from before the restore pass with Restore on had Ores only; #533: that digs now too
        if (!t.getBooleanOr("restore_pass", false) && activeModules().restore()) oresNote = true;
        // #517: the Restore tab; a save from before it with Restore fitted has its storage set to Both at the first look
        // (checkSides). #527 redesign: a tab saved before the redesign (Material, Timing, Take from, Reserve, item
        // switches, Original | Picked) is mapped: As it digs when the Restore module is fitted, else Off; Picked was the
        // solid fill (Dirt and stone), anything else Like before.
        boolean before517 = !t.contains("rset");
        boolean legacy = before517 && activeModules().restore();
        CompoundTag rset = t.getCompound("rset").orElseGet(CompoundTag::new);
        restoreSet.set(restoreTag(oldRestoreTag(rset) ? QuarryRestoreSettings.legacy(rset.getByteOr("fill", (byte) 0), activeModules().restore()) : restoreOf(rset)));
        sides.load(t.getList("sides").orElseGet(ListTag::new));
        sidesLegacy = legacy || t.getBooleanOr("sides_legacy", false);
        sidesDirty = true;
        // #527 redesign: the buffer is gone; what an old save held in it goes to Output with the other held items
        t.getCompound("buffer").ifPresent(b -> {
            for (String k : b.keySet()) {
                net.minecraft.resources.Identifier id = net.minecraft.resources.Identifier.tryParse(k);
                net.minecraft.world.item.Item it = id == null ? Items.AIR : BuiltInRegistries.ITEM.getValue(id);
                long n = b.getLongOr(k, 0L);
                for (int max = Math.max(1, it.getDefaultMaxStackSize()); it != Items.AIR && n > 0; n -= max) pending.add(new ItemStack(it, (int) Math.min(max, n)));
            }
            held.set(pending.stream().mapToInt(ItemStack::getCount).sum());
        });
        if (item && t.contains("e")) {
            long e = Math.max(0, t.getLongOr("e", 0L));
            energy.setCapacity(Math.max(QuarryMath.buffer(tuning(), tier), e));
            energy.modifyEnergyStored(e - energy.getOPStored());
        }
    }

    @Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        CompoundTag t = super.getUpdateTag(registries);
        stripLastGround(t, 0); // #519: the screen never needs the saved ground; it can be large
        return t;
    }

    private static void stripLastGround(CompoundTag t, int depth) {
        if (t.contains("last_ground") && t.contains("rset")) t.remove("last_ground");
        if (depth >= 3) return;
        for (String k : List.copyOf(t.keySet())) t.getCompound(k).ifPresent(c -> stripLastGround(c, depth + 1));
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        CompoundTag t = data(false);
        t.putBoolean("formed", formed.get());
        owner.save(t);
        if (weaveRelay != null) t.putLong("weave", weaveRelay.asLong()); // #669: not on the dropped item
        tag.put("quarry", t);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("quarry").ifPresent(t -> {
            turnNoLevel = false;
            load(t, false);
            loadLater = level == null && turnNoLevel ? t.copy() : null; // #540
            formed.set(t.getBooleanOr("formed", false));
            owner.load(t);
            weaveRelay = t.getLong("weave").map(BlockPos::of).orElse(null); // #669
        });
        dev.restjack.draconicascension.EnergyStores.clampToCapacity(energy);
    }

    @Override
    public boolean saveToItem() {
        return false; // the loot table copies our own component instead (collectImplicitComponents)
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        CompoundTag t = data(true);
        if (!dev.restjack.draconicascension.Dismantle.wrenching()) stripModuleItems(t); // #579
        if (keepsData(t)) // #638: anything that differs from a new controller's, so no new setting can be missed here
            components.set(Quarries.DATA.get(), CustomData.of(t));
    }

    /** #638: what a new controller's item data would hold, but not worth keeping on its own (when the owner was last seen). */
    private static final List<String> ITEM_PLAIN = List.of("seen");

    /** #638: {@code t} (this quarry's item data) holds anything a new controller of this tier would not. */
    private boolean keepsData(CompoundTag t) {
        CompoundTag mine = t.copy(), plain = new QuarryTile(worldPosition, getBlockState()).data(true);
        for (String k : ITEM_PLAIN) {
            mine.remove(k);
            plain.remove(k);
        }
        return !mine.equals(plain);
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(Quarries.DATA.get());
        if (d != null) load(d.copyTag(), true);
    }
}
