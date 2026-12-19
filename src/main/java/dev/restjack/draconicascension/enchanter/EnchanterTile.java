package dev.restjack.draconicascension.enchanter;

import codechicken.lib.data.MCDataInput;
import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.IRSSwitchable;
import com.brandon3055.brandonscore.lib.ITilePlaceListener;
import com.brandon3055.brandonscore.lib.datamanager.DataFlags;
import com.brandon3055.brandonscore.lib.datamanager.ManagedBool;
import com.brandon3055.brandonscore.lib.datamanager.ManagedInt;
import com.brandon3055.brandonscore.lib.datamanager.ManagedLong;
import com.brandon3055.brandonscore.lib.datamanager.ManagedString;
import com.brandon3055.brandonscore.lib.datamanager.ManagedTextComponent;
import com.brandon3055.draconicevolution.inventory.ManagedItemHandler;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.MachineOwner;
import dev.restjack.draconicascension.MachineSides;
import dev.restjack.draconicascension.SidedItems;
import dev.restjack.draconicascension.team.Owned;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.XpMath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Draconic Enchanter, Drake (#602) / Wyvern / Draconic / Chaotic (#422): one block entity. The Drake one adds no new
 * enchantment past {@code maxEnchantments} (3) and learns no books, so it has no Auto. Three slots: the item to enchant, an
 * enchanted book to merge into it, and a Battery slot (a capacitor drained into the buffer, as the Mob Grinder's).
 * The screen asks for "this enchantment at this level" ({@link #PKT_ENCHANT}) or "merge the book" ({@link #PKT_MERGE});
 * the server checks everything again ({@link EnchanterRules}) and takes the XP points from the player who pressed the
 * button.
 * <p>
 * #434: the OP is paid over time. A request starts an {@link EnchanterJob}; each tick the job takes what the buffer
 * holds until the price is paid, then the item changes (the rules are checked once more). While it works the slots
 * it uses are locked; Cancel ({@link #PKT_CANCEL}) gives the OP back to the buffer and the XP to the player. Learn
 * book ({@link #PKT_LEARN}) uses the book up and teaches the Enchanter its enchantments ({@link EnchanterLibrary});
 * learned levels cost no XP.
 * <p>
 * Who may use it: the owner, their team or an op (the shared owner model, #14); the slots follow the same rule. The
 * Broken (or blown up), the items drop; the stored OP (with what a running job had paid) and the learned library stay
 * on the block item, the job's XP drops as orbs.
 * <p>
 * #435 automation, the Repair Station's parts (#436): an output slot; a job list ({@link EnchanterQueue}) and an Auto
 * switch (off by default). With Auto on, the item in the Item slot gets every list step that fits it, one job at a time,
 * each only up to the level the Enchanter has learned, so automation never takes XP (it is paid in OP alone); then the
 * item goes on to the output slot, also when no step fits (refused items are passed on). Pipes put items into the Item
 * slot (only while Auto is on) and take them from the output, on the sides set In, Out or Both ({@link MachineSides};
 * every side Off by default and in old saves, so pipes see nothing until a side is set). Redstone control (always on
 * by default) holds every job, manual ones too, while it says off; Cancel on an Auto job also switches Auto off.
 */
public class EnchanterTile extends TileBCore implements IRSSwitchable, MenuProvider, IInteractTile, ITilePlaceListener, Owned {
    /** The slots; #435 OUTPUT_SLOT: finished and passed-on items (an old save's three slots keep their places). */
    public static final int TARGET_SLOT = 0, BOOK_SLOT = 1, BATTERY_SLOT = 2, OUTPUT_SLOT = 3;
    /**
     * Client to server: enchant (string enchantment id, int level); merge the book, learn the book, cancel the job (no
     * data). #435: Auto (bool), add to the job list (string id, int level), remove from it (int index), one pipe side
     * (byte side, byte code).
     */
    public static final int PKT_ENCHANT = 1, PKT_MERGE = 2, PKT_LEARN = 3, PKT_CANCEL = 4, PKT_AUTO = 5, PKT_LIST_ADD = 6,
            PKT_LIST_REMOVE = 7, PKT_SIDE = 8;

    private final int tier;
    public final OPStorage opStorage;
    public final ManagedItemHandler items = new ManagedItemHandler(this, 4);
    /** #435: what pipes see, by side. */
    public final SidedItems pipes;
    /** #435: pipes with no side (Jade, tests): the Enchanter's own rules alone. */
    public final ResourceHandler<ItemResource> automation;
    public final MachineOwner owner = new MachineOwner();
    /** The last reply, for the screen's status box; {@link #statusSeq} changes with every reply so the screen shows it again. */
    public final ManagedTextComponent status = register(new ManagedTextComponent("status", DataFlags.SYNC_CONTAINER));
    public final ManagedInt statusSeq = register(new ManagedInt("status_seq", 0, DataFlags.SYNC_CONTAINER));
    /** True when the last reply was a success (the screen paints it green, else red). */
    public final ManagedBool statusOk = register(new ManagedBool("status_ok", false, DataFlags.SYNC_CONTAINER));
    /** Enchantments and merges done here, for the screen. */
    public final ManagedLong done = register(new ManagedLong("done", 0L, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    /** #434: the running job ({@link #job()}); kind 0 = none, so an old save loads idle. */
    private final ManagedInt jobKind = register(new ManagedInt("job_kind", 0, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    /** #488: read the redstone signal once since loading ({@link dev.restjack.draconicascension.ui.SignalRecheck}). */
    private boolean signalRead;
    private final ManagedString jobId = register(new ManagedString("job_id", "", DataFlags.SAVE_NBT_SYNC_CONTAINER));
    private final ManagedInt jobLevel = register(new ManagedInt("job_level", 0, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    private final ManagedLong jobTotal = register(new ManagedLong("job_total", 0L, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    private final ManagedLong jobPaid = register(new ManagedLong("job_paid", 0L, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    private final ManagedLong jobXp = register(new ManagedLong("job_xp", 0L, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    /** #434: the learned library as {@link EnchanterLibrary#encode()} text (empty in an old save). */
    private final ManagedString learned = register(new ManagedString("learned", "", DataFlags.SAVE_NBT_SYNC_CONTAINER));
    private String libraryText;
    private EnchanterLibrary library = EnchanterLibrary.EMPTY;
    /** #435: the Auto switch (off by default, and in an old save). */
    public final ManagedBool auto = register(new ManagedBool("auto", false, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    /** #435: the job list as {@link EnchanterQueue#encode()} text (empty in an old save). */
    private final ManagedString jobList = register(new ManagedString("job_list", "", DataFlags.SAVE_NBT_SYNC_CONTAINER));
    private String queueText;
    private EnchanterQueue queue = EnchanterQueue.EMPTY;
    /** #435: the pipe sides ({@link MachineSides}); every side Off by default and in an old save (pipes saw nothing before). */
    public final ManagedInt sides = register(new ManagedInt("sides", MachineSides.ALL_OFF, DataFlags.SAVE_NBT_SYNC_TILE));
    /** #435: true when the item in the output was enchanted by Auto, false when it was passed on untouched (the screen's words). */
    public final ManagedBool outDone = register(new ManagedBool("out_done", false, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    /**
     * GameTests only (#432): this Enchanter's own numbers instead of the config's, never saved, so a test never changes
     * what another test's Enchanter runs on.
     */
    @Nullable EnchanterLogic.Tuning testTuning;

    public EnchanterTile(BlockPos pos, BlockState state) {
        super(Enchanters.TILE.get(), pos, state);
        tier = state.getBlock() instanceof EnchanterBlock b ? b.tier : EnchanterLogic.WYVERN;
        EnchanterLogic.Tuning u = tuning();
        opStorage = new OPStorage(this, u.buffer()[tier], u.input()[tier], 0);
        capManager.setManaged("energy", com.brandon3055.brandonscore.capability.CapabilityOP.OP, opStorage).syncContainer();
        capManager.setInternalManaged("slots", Capabilities.Item.BLOCK, items).saveTile();
        items.setSlotLimit(1);
        items.setStackValidator(this::canHold);
        items.setContentsChangeListener(slot -> setChanged());
        setupPowerSlot(items, BATTERY_SLOT, opStorage, false);
        items.setSlotValidator(OUTPUT_SLOT, stack -> false); // #435: only the Enchanter puts items there
        pipes = new SidedItems(items, sides::get, this::pipeInsert, this::pipeExtract);
        automation = pipes.side(null);
        setServerSidePacketHandler(PKT_ENCHANT, (in, p) -> enchant(p, in.readString(), in.readInt()));
        setServerSidePacketHandler(PKT_MERGE, (in, p) -> merge(p));
        setServerSidePacketHandler(PKT_LEARN, (in, p) -> learn(p));
        setServerSidePacketHandler(PKT_CANCEL, (in, p) -> cancel(p));
        setServerSidePacketHandler(PKT_AUTO, (in, p) -> setAuto(p, in.readBoolean()));
        setServerSidePacketHandler(PKT_LIST_ADD, (in, p) -> listAdd(p, in.readString(), in.readInt()));
        setServerSidePacketHandler(PKT_LIST_REMOVE, (in, p) -> listRemove(p, in.readInt()));
        setServerSidePacketHandler(PKT_SIDE, (in, p) -> {
            int side = in.readByte(), code = in.readByte();
            if (!mayEdit(p)) {
                dev.restjack.draconicascension.ui.Feedback.bar(p, dev.restjack.draconicascension.team.TeamAccess.blocked(owner.name()));
                return;
            }
            setSide(side, code);
        });
    }

    public int tier() {
        return tier;
    }

    /** #602: the refusal key when this tier learns no books (Learn book, Auto). */
    public static final String NO_LEARNING = "no_learning";

    /** #602: may this tier learn books ({@code learnBooks}; Drake false)? Also gates Auto and the job list. */
    public boolean learnsBooks() {
        return EnchanterLogic.learnsBooks(tuning(), tier);
    }

    public EnchanterLogic.Tuning tuning() {
        return testTuning != null ? testTuning : EnchanterConfig.tuning();
    }

    private boolean canHold(int slot, ItemStack stack) {
        if (slot == BOOK_SLOT) return stack.is(Items.ENCHANTED_BOOK);
        return true; // the Battery slot's check is set by setupPowerSlot
    }

    @Override
    public void setLevel(net.minecraft.world.level.Level level) {
        super.setLevel(level);
        items.loadPending();
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide()) return;
        signalRead = dev.restjack.draconicascension.ui.SignalRecheck.tick(this, signalRead); // #488
        EnchanterLogic.Tuning u = tuning();
        if (opStorage.getMaxOPStored() != u.buffer()[tier]) opStorage.setCapacity(Math.max(u.buffer()[tier], opStorage.getOPStored()));
        if (opStorage.maxReceive() != u.input()[tier]) opStorage.setMaxReceive(u.input()[tier]);
        if (items.getStackInSlot(TARGET_SLOT).isEmpty()) autoTouched = false;
        work();
        autoStep();
    }

    /** True while jobs may be paid: the master switch and (#435) the redstone control. */
    public boolean running() {
        return EnchanterConfig.enabled() && isTileEnabled();
    }

    // ------------------------------------------------------------------ automation (#435)

    /** The job list; on the client, the synced copy. */
    public EnchanterQueue queue() {
        String t = jobList.get();
        if (!t.equals(queueText)) {
            queueText = t;
            queue = EnchanterQueue.decode(t);
        }
        return queue;
    }

    /** Replaces the job list (the server's own steps, tests, the screen export). */
    public void setQueue(EnchanterQueue q) {
        queue = q;
        queueText = q.encode();
        jobList.set(queueText);
        setChanged();
    }

    /** Client: switch Auto on or off. */
    public void requestAuto(boolean on) {
        sendPacketToServer(out -> out.writeBoolean(on), PKT_AUTO);
    }

    /** Client: add {@code id} at {@code level} to the job list (or change its level). */
    public void requestListAdd(String id, int level) {
        sendPacketToServer(out -> out.writeString(id).writeInt(level), PKT_LIST_ADD);
    }

    /** Client: remove entry {@code index} from the job list. */
    public void requestListRemove(int index) {
        sendPacketToServer(out -> out.writeInt(index), PKT_LIST_REMOVE);
    }

    /** Server: Auto on or off. Null when set, else the refusal's key. */
    public @Nullable String setAuto(ServerPlayer p, boolean on) {
        if (!mayEdit(p)) return "locked";
        if (on && !learnsBooks()) return reply(NO_LEARNING); // #602: Auto runs learned levels only; Drake learns none
        auto.set(on);
        setChanged();
        setStatus(Component.translatable(on ? "msg.draconicascension.enchanter.jobs.auto_on" : "msg.draconicascension.enchanter.jobs.auto_off"), true);
        return null;
    }

    /** Server: add to the job list. Null when done, else the refusal's key. */
    public @Nullable String listAdd(ServerPlayer p, String id, int wanted) {
        if (!(level instanceof ServerLevel sl) || !mayEdit(p)) return "locked";
        Holder<Enchantment> h = EnchanterRules.byId(sl.registryAccess(), id);
        if (h == null || EnchanterRules.curse(h)) return reply(EnchanterRules.NOT_OFFERED);
        EnchanterQueue before = queue(), after = before.with(EnchanterRules.id(h), wanted);
        if (after == before) return reply(before.full() ? "jobs.full" : "jobs.same");
        setQueue(after);
        setStatus(Component.translatable("msg.draconicascension.enchanter.jobs.added", EnchanterRules.name(h, wanted)), true);
        return null;
    }

    /** Server: remove entry {@code index} from the job list. Null when done, else the refusal's key. */
    public @Nullable String listRemove(ServerPlayer p, int index) {
        if (!mayEdit(p)) return "locked";
        EnchanterQueue before = queue(), after = before.without(index);
        if (after == before) return reply("jobs.none");
        setQueue(after);
        setStatus(Component.translatable("msg.draconicascension.enchanter.jobs.removed"), true);
        return null;
    }

    /**
     * Server, each tick with Auto on: an idle Enchanter starts the next list step that fits the item in the Item slot
     * (learned levels only: no XP), or, when none fits, moves the item on to the output slot (when that is free).
     */
    void autoStep() {
        if (!(level instanceof ServerLevel sl) || !auto.get() || !running() || working() || !learnsBooks()) return;
        ItemStack item = items.getStackInSlot(TARGET_SLOT);
        if (item.isEmpty()) return;
        EnchanterLogic.Tuning u = tuning();
        EnchanterLibrary lib = library();
        for (EnchanterQueue.Entry e : queue().entries()) {
            Holder<Enchantment> h = EnchanterRules.byId(sl.registryAccess(), e.id());
            if (h == null) continue;
            int to = EnchanterQueue.target(e.level(), EnchanterRules.current(item).getLevel(h), lib.level(e.id()), EnchanterRules.cap(u, tier, h));
            if (to == 0 || EnchanterRules.refusal(item, h, to, u, tier) != null) continue;
            EnchanterLogic.Cost cost = EnchanterRules.enchantCost(item, h, to, u, lib, tier);
            if (cost.xp() > 0) continue; // never: every level is learned; automation has no one to take XP from
            start(sl, EnchanterJob.enchant(e.id(), to, cost.op(), 0), EnchanterRules.name(h, to));
            return;
        }
        if (!items.getStackInSlot(OUTPUT_SLOT).isEmpty()) return;
        items.setStackInSlot(OUTPUT_SLOT, item);
        items.setStackInSlot(TARGET_SLOT, ItemStack.EMPTY);
        outDone.set(autoTouched);
        autoTouched = false;
    }

    /** True once Auto finished a step on the item now in the Item slot (the output's words: done or passed on). */
    private boolean autoTouched;

    /** Pipes put items into the Item slot only, and only while Auto is on (else nothing would move it on). */
    private boolean pipeInsert(int slot, ItemStack stack) {
        return slot == TARGET_SLOT && auto.get() && learnsBooks() && !stack.isEmpty();
    }

    /** Pipes take from the output slot only. */
    private boolean pipeExtract(int slot, ItemStack stack) {
        return slot == OUTPUT_SLOT;
    }

    /** The item handler pipes see on {@code side}. */
    public ResourceHandler<ItemResource> itemsFor(@Nullable Direction side) {
        return pipes.side(side);
    }

    public int side(int side) {
        return MachineSides.code(sides.get(), side);
    }

    /** Sets one pipe side (0 to 5, {@link MachineSides} code); pipes next to it look again. */
    public void setSide(int side, int code) {
        int now = MachineSides.with(sides.get(), side, code);
        if (now == sides.get()) return;
        sides.set(now);
        setChanged();
        if (level != null && !level.isClientSide()) invalidateCapabilities();
    }

    // ------------------------------------------------------------------ job and library (#434)

    /** The running job ({@link EnchanterJob#IDLE} when none); on the client, the synced copy. */
    public EnchanterJob job() {
        return new EnchanterJob(jobKind.get(), jobId.get(), jobLevel.get(), jobTotal.get(), jobPaid.get(), jobXp.get());
    }

    /** Sets the job as it is (the server's own steps; the screen export's fake tile). */
    public void setJob(EnchanterJob j) {
        jobKind.set(j.kind());
        jobId.set(j.id());
        jobLevel.set(j.level());
        jobTotal.set(j.total());
        jobPaid.set(j.paid());
        jobXp.set(j.xp());
        setChanged();
    }

    /** Is a job running (its slots are locked)? */
    public boolean working() {
        return jobKind.get() != EnchanterJob.NONE;
    }

    /**
     * May the player take out of / put into this slot now? A running job locks the Item slot, a merge also the Book
     * slot; the Battery and (#435) output slots are always free.
     */
    public boolean slotFree(int slot) {
        int k = jobKind.get();
        return k == EnchanterJob.NONE || slot == BATTERY_SLOT || slot == OUTPUT_SLOT || (slot == BOOK_SLOT && k != EnchanterJob.MERGE);
    }

    /** What this Enchanter has learned; on the client, the synced copy. */
    public EnchanterLibrary library() {
        String t = learned.get();
        if (!t.equals(libraryText)) {
            libraryText = t;
            library = EnchanterLibrary.decode(t);
        }
        return library;
    }

    /** Replaces the learned library (learning, placing a block item, the screen export). */
    public void setLibrary(EnchanterLibrary l) {
        library = l;
        libraryText = l.encode();
        learned.set(libraryText);
        setChanged();
    }

    /**
     * Server, each tick: the job takes what the buffer holds, up to what it still needs; paid up, the item changes. A
     * switched-off Enchanter (config, or #435 its redstone control) holds the job as it is.
     */
    void work() {
        if (!(level instanceof ServerLevel sl)) return;
        EnchanterJob j = job();
        if (!j.active() || !running()) return;
        long take = j.take(opStorage.getOPStored());
        if (take > 0) {
            opStorage.modifyEnergyStored(-take);
            j = j.pay(take);
            setJob(j);
        }
        if (j.paidUp()) finish(sl, j);
    }

    /** The job is paid: check the rules once more and change the item, or give everything back. */
    private void finish(ServerLevel sl, EnchanterJob j) {
        ItemStack item = items.getStackInSlot(TARGET_SLOT);
        EnchanterLogic.Tuning u = tuning();
        if (j.kind() == EnchanterJob.ENCHANT) {
            Holder<Enchantment> h = EnchanterRules.byId(sl.registryAccess(), j.id());
            String why = h == null ? EnchanterRules.NOT_OFFERED : EnchanterRules.refusal(item, h, j.level(), u, tier);
            if (why != null) {
                refund(sl, j, null);
                reply(why);
                return;
            }
            setJob(EnchanterJob.IDLE);
            items.setStackInSlot(TARGET_SLOT, EnchanterRules.enchanted(item, h, j.level()));
            if (auto.get()) autoTouched = true;
            done(sl, Component.translatable("msg.draconicascension.enchanter.done", EnchanterRules.name(h, j.level()),
                    NumberFormat.shortNum(j.total()), NumberFormat.shortNum(j.xp())));
            return;
        }
        ItemStack book = items.getStackInSlot(BOOK_SLOT);
        EnchanterRules.Merge plan = EnchanterRules.merge(item, book, u, tier);
        if (plan.empty()) {
            refund(sl, j, null);
            reply(EnchanterRules.NOTHING_TO_MERGE);
            return;
        }
        setJob(EnchanterJob.IDLE);
        items.setStackInSlot(TARGET_SLOT, EnchanterRules.merged(item, plan));
        items.setStackInSlot(BOOK_SLOT, ItemStack.EMPTY); // the book is used up, as at the anvil
        done(sl, Component.translatable("msg.draconicascension.enchanter.merged", plan.steps().size(),
                NumberFormat.shortNum(j.total()), NumberFormat.shortNum(j.xp())));
    }

    /**
     * Ends the job and gives back what it took: the OP into the buffer (over its size if need be, as a broken one
     * keeps it), the XP points to {@code to}, or as orbs at the block when nobody pressed Cancel.
     */
    private void refund(ServerLevel sl, EnchanterJob j, @Nullable ServerPlayer to) {
        setJob(EnchanterJob.IDLE);
        if (j.paid() > 0) setEnergy(EnchanterLogic.satAdd(opStorage.getOPStored(), j.paid()));
        if (j.xp() > 0) {
            int xp = (int) Math.min(Integer.MAX_VALUE, j.xp());
            if (to != null) to.giveExperiencePoints(xp);
            else ExperienceOrb.award(sl, Vec3.atCenterOf(worldPosition), xp);
        }
    }

    // ------------------------------------------------------------------ requests

    /** Client: ask for this enchantment at this level on the item in the slot. */
    public void requestEnchant(String id, int level) {
        sendPacketToServer(out -> out.writeString(id).writeInt(level), PKT_ENCHANT);
    }

    /** Client: ask to merge the book into the item. */
    public void requestMerge() {
        sendPacketToServer(out -> {}, PKT_MERGE);
    }

    /** Client: ask to learn the book (#434). */
    public void requestLearn() {
        sendPacketToServer(out -> {}, PKT_LEARN);
    }

    /** Client: ask to cancel the running job (#434). */
    public void requestCancel() {
        sendPacketToServer(out -> {}, PKT_CANCEL);
    }

    /** May this player use it (and change its slots)? The owner, their team or an op; claims an unowned one. */
    public boolean mayEdit(ServerPlayer player) {
        return owner.edit(player, this::setChanged);
    }

    /**
     * Server: raise {@code id} on the item in the slot to {@code wanted}. Returns null when done, else the refusal's
     * key (also shown on the screen). Every check runs here, whatever the screen showed.
     */
    public @Nullable String enchant(ServerPlayer p, String id, int wanted) {
        if (!(level instanceof ServerLevel sl) || !mayEdit(p)) return "locked";
        if (!EnchanterConfig.enabled()) return reply("disabled");
        if (working()) return reply("busy");
        Holder<Enchantment> h = EnchanterRules.byId(sl.registryAccess(), id);
        if (h == null) return reply(EnchanterRules.NOT_OFFERED);
        ItemStack item = items.getStackInSlot(TARGET_SLOT);
        EnchanterLogic.Tuning u = tuning();
        String why = EnchanterRules.refusal(item, h, wanted, u, tier);
        if (why != null) return reply(why);
        EnchanterLogic.Cost cost = EnchanterRules.enchantCost(item, h, wanted, u, library(), tier);
        String pay = takeXp(p, cost);
        if (pay != null) return reply(pay, NumberFormat.shortNum(cost.op()), NumberFormat.shortNum(cost.xp()));
        DraconicAscension.LOG.debug("Draconic Enchanter ({}): {} started {} {} on {} for {} OP and {} XP points", EnchanterLogic.TIER_NAMES[tier],
                p.getName().getString(), id, wanted, item.getItem(), cost.op(), cost.xp());
        start(sl, EnchanterJob.enchant(id, wanted, cost.op(), freeXp(p) ? 0 : cost.xp()), EnchanterRules.name(h, wanted));
        return null;
    }

    /** Starts the job, pays what the buffer holds now (so a full buffer finishes at once), and says so. */
    private void start(ServerLevel sl, EnchanterJob j, Component what) {
        setJob(j);
        work();
        EnchanterJob now = job();
        if (now.active()) {
            sl.playSound(null, worldPosition, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 0.6F, 0.8F);
            setStatus(Component.translatable("msg.draconicascension.enchanter.started", what, NumberFormat.shortNum(now.remaining())), true);
        }
    }

    /** Server: merge the book into the item. Null when done, else the refusal's key. */
    public @Nullable String merge(ServerPlayer p) {
        if (!(level instanceof ServerLevel sl) || !mayEdit(p)) return "locked";
        if (!EnchanterConfig.enabled()) return reply("disabled");
        ItemStack item = items.getStackInSlot(TARGET_SLOT), book = items.getStackInSlot(BOOK_SLOT);
        if (working()) return reply("busy");
        if (item.isEmpty() || item.getCount() != 1 || EnchanterRules.isPlainBook(item)) return reply(EnchanterRules.NO_ITEM);
        if (!book.is(Items.ENCHANTED_BOOK)) return reply(EnchanterRules.NO_BOOK);
        EnchanterRules.Merge plan = EnchanterRules.merge(item, book, tuning(), tier);
        if (plan.empty()) return reply(EnchanterRules.NOTHING_TO_MERGE);
        String pay = takeXp(p, plan.cost());
        if (pay != null) return reply(pay, NumberFormat.shortNum(plan.cost().op()), NumberFormat.shortNum(plan.cost().xp()));
        DraconicAscension.LOG.debug("Draconic Enchanter ({}): {} started a book merge ({} changes) into {} for {} OP and {} XP points", EnchanterLogic.TIER_NAMES[tier],
                p.getName().getString(), plan.steps().size(), item.getItem(), plan.cost().op(), plan.cost().xp());
        start(sl, EnchanterJob.merge(plan.cost().op(), freeXp(p) ? 0 : plan.cost().xp()),
                Component.translatable("msg.draconicascension.enchanter.merge_job"));
        return null;
    }

    /**
     * #434, server: the book in the Book slot teaches the Enchanter its enchantments (curses left out), each up to the
     * book's level when that is higher than the one learned. The book is used up; a book that teaches nothing new stays.
     * Null when done, else the refusal's key.
     */
    public @Nullable String learn(ServerPlayer p) {
        if (!(level instanceof ServerLevel sl) || !mayEdit(p)) return "locked";
        if (!EnchanterConfig.enabled()) return reply("disabled");
        if (!learnsBooks()) return reply(NO_LEARNING); // #602: the Drake Enchanter learns no books
        if (!slotFree(BOOK_SLOT)) return reply("busy");
        ItemStack book = items.getStackInSlot(BOOK_SLOT);
        if (!book.is(Items.ENCHANTED_BOOK)) return reply(EnchanterRules.NO_BOOK);
        EnchanterLibrary before = library(), after = before.learnAll(EnchanterRules.teaches(book));
        if (after == before) return reply("nothing_to_learn");
        setLibrary(after);
        items.setStackInSlot(BOOK_SLOT, ItemStack.EMPTY);
        sl.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1F, 1F);
        setStatus(Component.translatable(dev.restjack.draconicascension.ui.Plural.key("msg.draconicascension.enchanter.learned", before.raisedIn(after)), before.raisedIn(after), after.size()), true);
        DraconicAscension.LOG.debug("Draconic Enchanter ({}): {} taught it a book; it knows {}", EnchanterLogic.TIER_NAMES[tier],
                p.getName().getString(), after.encode());
        return null;
    }

    /**
     * #499 step 3, server: a Disenchanter next to it with Feed Enchanter on hands it an output book. The book teaches
     * the library as Learn book does ({@link EnchanterRules#teaches}: curses left out, each up to the book's level);
     * true when it taught something, and the Disenchanter then uses the book up. Only when the master switch is on and
     * both blocks belong to one player or team ({@code by}: the Disenchanter's owner).
     */
    public boolean learnFromMachine(ItemStack book, @Nullable UUID by) {
        if (!(level instanceof ServerLevel sl) || !EnchanterConfig.enabled() || !book.is(Items.ENCHANTED_BOOK) || !learnsBooks()) return false;
        UUID own = owner.get();
        if (own == null || by == null || !dev.restjack.draconicascension.team.TeamAccess.sameTeam(sl.getServer(), own, by)) return false;
        EnchanterLibrary before = library(), after = before.learnAll(EnchanterRules.teaches(book));
        if (after == before) return false;
        setLibrary(after);
        sl.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.6F, 1F);
        DraconicAscension.LOG.debug("Draconic Enchanter ({}): a Disenchanter fed it a book; it knows {}", EnchanterLogic.TIER_NAMES[tier], after.encode());
        return true;
    }

    /**
     * #434, server: stops the running job; the OP goes back to the buffer, the XP points to the player. #435: with Auto
     * on, Auto switches off too (else it would start the same step again next tick).
     */
    public @Nullable String cancel(ServerPlayer p) {
        if (!(level instanceof ServerLevel sl) || !mayEdit(p)) return "locked";
        EnchanterJob j = job();
        if (!j.active()) return reply("not_working");
        refund(sl, j, p);
        if (auto.get()) {
            auto.set(false);
            setStatus(Component.translatable("msg.draconicascension.enchanter.cancelled_auto", NumberFormat.shortNum(j.paid())), true);
            return null;
        }
        setStatus(Component.translatable("msg.draconicascension.enchanter.cancelled", NumberFormat.shortNum(j.paid()),
                NumberFormat.shortNum(j.xp())), true);
        return null;
    }

    /** XP paid: points, from the player who pressed the button; creative-mode players pay none (as at the anvil). */
    static boolean freeXp(Player p) {
        return p.getAbilities().instabuild;
    }

    /** Points the player has now (level plus progress). */
    static long points(Player p) {
        return XpMath.playerPoints(p.experienceLevel, p.experienceProgress);
    }

    /** Takes the XP points now (the OP comes over time); null when paid, else "no_xp" and nothing taken. */
    private @Nullable String takeXp(ServerPlayer p, EnchanterLogic.Cost cost) {
        if (freeXp(p) || cost.xp() <= 0) return null;
        if (points(p) < cost.xp()) return "no_xp";
        XpMath.After after = XpMath.afterStore(p.experienceLevel, p.experienceProgress, cost.xp());
        p.experienceProgress = after.progress();
        p.totalExperience = (int) Math.max(0, p.totalExperience - cost.xp());
        p.setExperienceLevels(after.level()); // also re-syncs the XP bar
        return null;
    }

    private void done(ServerLevel sl, MutableComponent line) {
        done.set(done.get() + 1);
        setChanged();
        sl.playSound(null, worldPosition, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1F, 1F);
        setStatus(line, true);
    }

    private String reply(String key, Object... args) {
        setStatus(Component.translatable("msg.draconicascension.enchanter." + key, args), false);
        return key;
    }

    private void setStatus(Component c, boolean ok) {
        status.set(c);
        statusOk.set(ok);
        statusSeq.set(statusSeq.get() + 1);
    }

    // ------------------------------------------------------------------ owner, menu

    @Override
    public void onTilePlaced(net.minecraft.world.item.context.BlockPlaceContext context, BlockState state) {
        owner.placed(context.getPlayer());
    }

    @Override public @Nullable UUID accessOwner() { return owner.get(); }
    @Override public String accessOwnerName() { return owner.name(); }

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer) player.openMenu(this, worldPosition);
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new EnchanterMenu(id, inv, this);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    /** Broken: a running job gives its OP back (kept on the block item) and drops its XP as orbs; the items drop. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel sl) {
            EnchanterJob j = job();
            if (j.active()) refund(sl, j, null);
            for (int i = 0; i < items.getSlots(); i++) {
                ItemStack s = items.getStackInSlot(i);
                if (!s.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s.copy());
                items.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
        super.preRemoveSideEffects(pos, state);
    }

    // ------------------------------------------------------------------ save + item

    @Override
    public boolean saveToItem() {
        return false; // the loot table copies our own component instead (collectImplicitComponents)
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    /**
     * The block item's data: the stored OP ("e", with what a running job has paid: an explosion reads this before the
     * block is gone) and #434 the learned library ({@link EnchanterLibrary#KEY}, id to level).
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        long e = EnchanterLogic.satAdd(opStorage.getOPStored(), job().paid());
        EnchanterLibrary lib = library();
        if (e > 0 || !lib.isEmpty()) {
            CompoundTag t = new CompoundTag();
            if (e > 0) t.putLong("e", e);
            if (!lib.isEmpty()) t.put(EnchanterLibrary.KEY, libraryTag(lib));
            components.set(Enchanters.DATA.get(), CustomData.of(t));
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(Enchanters.DATA.get());
        if (d == null) return;
        CompoundTag t = d.copyTag();
        setEnergy(t.getLongOr("e", 0L));
        setLibrary(library(t));
    }

    /** #434: the library as a tag, id to level. */
    public static CompoundTag libraryTag(EnchanterLibrary lib) {
        CompoundTag l = new CompoundTag();
        lib.levels().forEach(l::putInt);
        return l;
    }

    /** #434: the library in an item's data tag (empty when none). */
    public static EnchanterLibrary library(CompoundTag data) {
        Map<String, Integer> m = new TreeMap<>();
        data.getCompound(EnchanterLibrary.KEY).ifPresent(l -> {
            for (String k : l.keySet()) m.put(k, l.getIntOr(k, 0));
        });
        return EnchanterLibrary.of(m);
    }

    private void setEnergy(long e) {
        long v = Math.max(0, e);
        opStorage.setCapacity(Math.max(tuning().buffer()[tier], v));
        opStorage.modifyEnergyStored(v - opStorage.getOPStored());
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        CompoundTag t = new CompoundTag();
        t.putLong("e", opStorage.getOPStored());
        t.putBoolean("touched", autoTouched);
        owner.save(t);
        tag.put("en", t);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("en").ifPresent(t -> {
            setEnergy(t.getLongOr("e", 0L));
            autoTouched = t.getBooleanOr("touched", false);
            owner.load(t);
        });
    }
}
