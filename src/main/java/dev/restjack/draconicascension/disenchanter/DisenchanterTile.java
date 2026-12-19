package dev.restjack.draconicascension.disenchanter;

import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.IRSSwitchable;
import com.brandon3055.brandonscore.lib.ITilePlaceListener;
import com.brandon3055.brandonscore.lib.datamanager.DataFlags;
import com.brandon3055.brandonscore.lib.datamanager.ManagedBool;
import com.brandon3055.brandonscore.lib.datamanager.ManagedByte;
import com.brandon3055.brandonscore.lib.datamanager.ManagedInt;
import com.brandon3055.brandonscore.lib.datamanager.ManagedLong;
import com.brandon3055.brandonscore.lib.datamanager.ManagedString;
import com.brandon3055.brandonscore.lib.datamanager.ManagedTextComponent;
import com.brandon3055.draconicevolution.inventory.ManagedItemHandler;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.MachineOwner;
import dev.restjack.draconicascension.MachineSides;
import dev.restjack.draconicascension.SidedItems;
import dev.restjack.draconicascension.enchanter.EnchanterRules;
import dev.restjack.draconicascension.team.Owned;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static dev.restjack.draconicascension.disenchanter.DisenchantLogic.State;

/**
 * Disenchanter (#499): pulls enchantments off the item in its item slot, each onto its own enchanted book (one plain
 * book from the book slot each). The target is "All" or one picked enchantment ({@link #target}); the rules are in
 * {@link DisenchantLogic}, read from the vanilla enchantments component, so datapack and modded enchantments need no
 * code of their own. Tiers: Drake (#602) and Wyvern wear the item down, Draconic leaves it as it was, Chaotic also sets
 * the anvil's repair cost back to 0. The Drake one takes one enchantment a press (with "All" picked: the first one it may
 * take) and has no Split level ({@link DisenchantLogic#pullsAll}, {@link DisenchantLogic#splitsAt}).
 * <p>
 * A pull costs energy from the block's store or XP levels from the player who pressed Pull (server config). Pull
 * ({@link #PKT_PULL}) works on the item now in the slot and leaves it there. Auto ({@link #PKT_AUTO}, off by default)
 * pulls by itself, one pull every few ticks (per tier), then moves the item on to the output slot; an item with
 * nothing it may pull goes on too, so nothing blocks the input. Auto waits while the cost is XP (nobody to pay; liquid
 * XP from DA tanks is #499 step 3).
 * <p>
 * Automation, the Repair Station's parts (#436): pipes put plain books into the book slot, items into the item slot
 * (only while Auto is on), and take from the outputs, on the sides set In, Out or Both ({@link MachineSides}, every
 * side Both by default). The shared Control (redstone modes) holds every pull, manual ones too, while it says off; the
 * signal is read again on the first tick and once a second ({@link dev.restjack.draconicascension.ui.SignalRecheck}).
 * <p>
 * Step 2: the {@link #mode} ({@link DisenchantLogic.Mode}): Pull, Split level (one level onto a level I book) or Drop
 * level (one level off, XP back: to the player who pressed, or as XP orbs at the block when Auto does it; orbs rather
 * than a hidden store, so no XP sits in the block where nobody can see it until step 3 links liquid XP tanks). An
 * enchanted book in the item slot is read by its stored enchantments: Pull splits it into one book per enchantment;
 * a book left with none turns back into a plain book (into the book slot when there is room).
 * <p>
 * Step 3: the liquid XP cost ({@link DisenchantLogic.CostType#LIQUID_XP}) takes the XP points of the pull's levels from
 * the block's own XP tank ({@link #xp}; pipes fill it with any {@code c:experience} fluid through {@link #xpFluid}),
 * then from Rift Tanks next to it ({@link dev.restjack.draconicascension.tank.TankTile#machineXp}, by the tank's side
 * setting; that works with no liquid XP mod, since a Rift Tank keeps XP as points and players can store XP in it). In
 * that mode Drop level puts its XP back into the tank, then a Rift Tank next to it, while there is room, and only the
 * rest goes to the player or out as orbs. The owner's filter ({@link #filter}: skip curses, a keep list) applies after
 * the server's rules, Auto too. Feed Enchanter ({@link #feed}) hands the output books to a DA Enchanter next to it,
 * which learns them into its library (#422, #434). Computers: {@code PeripheralDisenchanter}.
 */
public class DisenchanterTile extends TileBCore implements IRSSwitchable, MenuProvider, IInteractTile, ITilePlaceListener, Owned,
        dev.restjack.draconicascension.ScreenCapRate {
    /** The slots: the item, plain books, the item output, then {@link #BOOK_OUTS} book outputs. */
    public static final int SLOT_IN = 0, SLOT_BOOKS = 1, SLOT_OUT = 2, SLOT_BOOK_OUT = 3, BOOK_OUTS = 6, SLOTS = SLOT_BOOK_OUT + BOOK_OUTS;
    /** Client to server: pull now (no data), set the target (string; "" = All), Auto (bool), one pipe side (byte side, byte code). */
    public static final int PKT_PULL = 1, PKT_TARGET = 2, PKT_AUTO = 3, PKT_SIDE = 4;
    /** Client to server: the mode (byte, {@link DisenchantLogic.Mode} index) (#499 step 2). */
    public static final int PKT_MODE = 5;
    /** Client to server (#499 step 3): the filter (string, {@link DisenchantLogic.Filter#encode()}), Feed Enchanter (bool). */
    public static final int PKT_FILTER = 6, PKT_FEED = 7;
    /** Client to server (#504): Store or Take XP by hand (byte op, {@code XpMath.TAKE} / {@code STORE}; int levels, 0 = all). */
    public static final int PKT_XP = 8;
    /** Ticks between two looks for an Enchanter to feed. */
    static final int FEED_TICKS = 10;

    private final int tier;
    /** Read the redstone signal once since loading (#488). */
    private boolean signalRead;
    public final ManagedItemHandler items = new ManagedItemHandler(this, SLOTS);
    public final OPStorage energy;
    /** What pipes see, by side. */
    public final SidedItems pipes;
    /** Pipes with no side (Jade, tests): the block's own rules alone. */
    public final ResourceHandler<ItemResource> automation;
    public final MachineOwner owner = new MachineOwner();

    /** The state ({@link State} index), for the screen and Jade. */
    public final ManagedByte state = register(new ManagedByte("state", (byte) 0, DataFlags.SYNC_TILE));
    /** The target: {@link DisenchantLogic#ALL} or one enchantment id. */
    public final ManagedString target = register(new ManagedString("target", DisenchantLogic.ALL, DataFlags.SAVE_NBT_SYNC_TILE));
    /** The mode ({@link DisenchantLogic.Mode} index; Pull by default, so blocks from step 1 load as they were). */
    public final ManagedByte mode = register(new ManagedByte("mode", (byte) 0, DataFlags.SAVE_NBT_SYNC_TILE));
    /** Auto (off by default). */
    public final ManagedBool auto = register(new ManagedBool("auto", false, DataFlags.SAVE_NBT_SYNC_TILE));
    /** The pipe sides ({@link MachineSides}), every side Both by default. */
    public final ManagedInt sides = register(new ManagedInt("sides", MachineSides.ALL_BOTH, DataFlags.SAVE_NBT_SYNC_TILE));
    /** Books made here, for the screen. */
    public final ManagedLong made = register(new ManagedLong("made", 0L, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    /** True when the item in the output had something pulled; false when it was passed on untouched. */
    public final ManagedBool outPulled = register(new ManagedBool("out_pulled", false, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    /** The last reply to a Pull, for the screen's status box; {@link #statusSeq} changes with every reply. */
    public final ManagedTextComponent status = register(new ManagedTextComponent("status", DataFlags.SYNC_CONTAINER));
    public final ManagedInt statusSeq = register(new ManagedInt("status_seq", 0, DataFlags.SYNC_CONTAINER));
    public final ManagedBool statusOk = register(new ManagedBool("status_ok", false, DataFlags.SYNC_CONTAINER));
    /** XP points in the block's own liquid XP tank (#499 step 3; 0 in older saves). */
    public final ManagedLong xp = register(new ManagedLong("xp", 0L, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    /** The owner's filter, {@link DisenchantLogic.Filter#encode()} text ("" = none, as in older saves). */
    public final ManagedString filter = register(new ManagedString("filter", "", DataFlags.SAVE_NBT_SYNC_TILE));
    /** Feed Enchanter: output books go to a DA Enchanter next to it (off by default). */
    public final ManagedBool feed = register(new ManagedBool("feed", false, DataFlags.SAVE_NBT_SYNC_TILE));
    /** XP points it can reach for a liquid XP pull (its tank and the Rift Tanks next to it), for the screen. */
    public final ManagedLong liquidSeen = register(new ManagedLong("liquid_seen", 0L, DataFlags.SYNC_CONTAINER));
    /** Pipes: the liquid XP tank (any c:experience fluid in and out, 20 mB a point). */
    public final ResourceHandler<FluidResource> xpFluid = new XpTank();
    private String filterText;
    private DisenchantLogic.Filter filterNow = DisenchantLogic.Filter.NONE;

    /** Ticks until Auto may pull again. */
    private int cooldown;
    /** Ticks the block keeps glowing after a pull. */
    private int glow;
    /** True once something was pulled from the item now in the slot (the output's words). */
    private boolean pulledSome;

    /**
     * GameTests only: this block's own numbers instead of the config's, never saved. A test that needs other numbers
     * sets them here, on its own block, so it never changes the numbers another test's block runs on (#432, #484).
     */
    @Nullable DisenchantLogic.Tuning testTuning;

    public DisenchanterTile(BlockPos pos, BlockState state) {
        super(Disenchanters.TILE.get(), pos, state);
        tier = state.getBlock() instanceof DisenchanterBlock b ? b.tier : DisenchantLogic.WYVERN;
        DisenchantLogic.Tuning u = tuning();
        energy = new OPStorage(this, DisenchantLogic.buffer(u, tier), DisenchantLogic.input(u, tier), 0);
        capManager.setManaged("energy", CapabilityOP.OP, energy).saveTile().syncContainer();
        capManager.setInternalManaged("slots", Capabilities.Item.BLOCK, items).saveTile();
        items.setStackValidator(DisenchanterTile::canHold);
        items.setContentsChangeListener(slot -> setChanged());
        pipes = new SidedItems(items, sides::get, this::canInsert, this::canExtract);
        automation = pipes.side(null);
        setServerSidePacketHandler(PKT_PULL, (in, p) -> pull(p));
        setServerSidePacketHandler(PKT_TARGET, (in, p) -> setTarget(p, in.readString()));
        setServerSidePacketHandler(PKT_AUTO, (in, p) -> setAuto(p, in.readBoolean()));
        setServerSidePacketHandler(PKT_MODE, (in, p) -> setMode(p, DisenchantLogic.Mode.of(in.readByte())));
        setServerSidePacketHandler(PKT_FILTER, (in, p) -> setFilter(p, DisenchantLogic.Filter.decode(in.readString())));
        setServerSidePacketHandler(PKT_FEED, (in, p) -> setFeed(p, in.readBoolean()));
        setServerSidePacketHandler(PKT_XP, (in, p) -> xpRequest(p, in.readByte(), in.readInt()));
        setServerSidePacketHandler(PKT_SIDE, (in, p) -> {
            int side = in.readByte(), code = in.readByte();
            if (!mayEdit(p)) {
                dev.restjack.draconicascension.ui.Feedback.bar(p, dev.restjack.draconicascension.team.TeamAccess.blocked(owner.name()));
                return;
            }
            setSide(side, code);
        });
        dev.restjack.draconicascension.GameTickIO.install(energy); // #587: measured by game tick, so a Chrono speed-up shows
    }

    public int tier() {
        return tier;
    }

    public DisenchantLogic.Tuning tuning() {
        return testTuning != null ? testTuning : DisenchanterConfig.tuning();
    }

    public DisenchantLogic.Mode modeNow() {
        return DisenchantLogic.Mode.of(mode.get());
    }

    public State stateNow() {
        return State.of(state.get());
    }

    /** True while it may pull: the master switch and its redstone control. */
    public boolean running() {
        return DisenchanterConfig.enabled() && isTileEnabled();
    }

    /** Plain books in the book slot, an item (not a plain book, one to a stack) in the item slot; the outputs are the block's. */
    private static boolean canHold(int slot, ItemStack stack) {
        if (slot == SLOT_BOOKS) return stack.is(Items.BOOK);
        if (slot == SLOT_IN) return !stack.is(Items.BOOK) && stack.getMaxStackSize() == 1;
        return false;
    }

    // ------------------------------------------------------------------ reading the item

    /** True for an enchanted book: its stored enchantments are read and changed instead (the book splitter). */
    public static boolean isBook(ItemStack s) {
        return s.is(Items.ENCHANTED_BOOK);
    }

    /** The item's enchantments, or a book's stored ones. */
    public static ItemEnchantments current(ItemStack s) {
        return EnchanterRules.current(s);
    }

    /** The item's enchantments as {@link DisenchantLogic.Ench} records, in the order the item keeps them. */
    public static List<DisenchantLogic.Ench> enchants(ItemStack s) {
        List<DisenchantLogic.Ench> out = new ArrayList<>();
        holders(s).forEach((h, level) -> out.add(ench(h, level)));
        return out;
    }

    /** One enchantment's facts: id, level, normal max, anvil cost, curse, tags. Generic: any registered enchantment. */
    public static DisenchantLogic.Ench ench(Holder<Enchantment> h, int level) {
        Set<String> tags = tagsOf(h);
        return new DisenchantLogic.Ench(EnchanterRules.id(h), level, h.value().getMaxLevel(), h.value().getAnvilCost(),
                tags.contains(EnchantmentTags.CURSE.location().toString()), tags);
    }

    /** Its enchantment tags; none when the registry has no tags bound (the screen export's vanilla lookup). */
    static Set<String> tagsOf(Holder<Enchantment> h) {
        try {
            Set<String> tags = new HashSet<>();
            h.tags().forEach(k -> tags.add(k.location().toString()));
            return Set.copyOf(tags);
        } catch (IllegalStateException unbound) {
            return Set.of();
        }
    }

    /** The item's enchantments, holder to level. */
    static Map<Holder<Enchantment>, Integer> holders(ItemStack s) {
        Map<Holder<Enchantment>, Integer> out = new LinkedHashMap<>();
        for (var entry : current(s).entrySet()) out.put(entry.getKey(), entry.getIntValue());
        return out;
    }

    /** The plan for this item, the current target, the mode and the owner's filter (null for an empty slot). */
    public @Nullable DisenchantLogic.Plan planFor(ItemStack s) {
        return s.isEmpty() ? null : DisenchantLogic.plan(tuning(), tier, enchants(s), target.get(), modeNow(), isBook(s), filterNow());
    }

    /** The owner's filter (#499 step 3); on the client, the synced copy. */
    public DisenchantLogic.Filter filterNow() {
        String t = filter.get();
        if (!t.equals(filterText)) {
            filterText = t;
            filterNow = DisenchantLogic.Filter.decode(t);
        }
        return filterNow;
    }

    public int books() {
        ItemStack b = items.getStackInSlot(SLOT_BOOKS);
        return b.is(Items.BOOK) ? b.getCount() : 0;
    }

    public int freeBookOuts() {
        int n = 0;
        for (int i = 0; i < BOOK_OUTS; i++) if (items.getStackInSlot(SLOT_BOOK_OUT + i).isEmpty()) n++;
        return n;
    }

    /** The state for the item now in the slot (the server's view; the client reads {@link #state}). */
    public State stateOf(ItemStack s) {
        DisenchantLogic.Plan plan = planFor(s);
        boolean has = !s.isEmpty() && !current(s).isEmpty();
        long liquid = tuning().cost() == DisenchantLogic.CostType.LIQUID_XP && plan != null && plan.any() ? liquidReach() : 0;
        return DisenchantLogic.state(tuning(), tier, plan, has, running(), books(), freeBookOuts(), energy.getOPStored(),
                energy.getMaxOPStored(), auto.get(), liquid);
    }

    // ------------------------------------------------------------------ pipes

    /** Pipes put plain books into the book slot, and other items into the item slot only while Auto is on (else nothing moves them on). */
    private boolean canInsert(int slot, ItemStack stack) {
        if (slot == SLOT_BOOKS) return stack.is(Items.BOOK);
        return slot == SLOT_IN && auto.get() && canHold(SLOT_IN, stack);
    }

    /** Pipes take from the outputs only. */
    private boolean canExtract(int slot, ItemStack stack) {
        return slot >= SLOT_OUT;
    }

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

    // ------------------------------------------------------------------ requests (client to server)

    public void requestPull() {
        sendPacketToServer(out -> {}, PKT_PULL);
    }

    public void requestTarget(String id) {
        sendPacketToServer(out -> out.writeString(id), PKT_TARGET);
    }

    public void requestAuto(boolean on) {
        sendPacketToServer(out -> out.writeBoolean(on), PKT_AUTO);
    }

    public void requestMode(DisenchantLogic.Mode m) {
        sendPacketToServer(out -> out.writeByte(m.ordinal()), PKT_MODE);
    }

    /** Server: the mode. Null when set, else the refusal's key. A mode the server turned off can still be picked (the state says so). */
    public @Nullable String setMode(ServerPlayer p, DisenchantLogic.Mode m) {
        if (!mayEdit(p)) return reply("locked");
        mode.set((byte) m.ordinal());
        setChanged();
        return null;
    }

    /** Server: set the target ("" = All). Null when set, else the refusal's key. */
    public @Nullable String setTarget(ServerPlayer p, String id) {
        if (!mayEdit(p)) return reply("locked");
        String t = DisenchantLogic.cleanTarget(id); // #541: capped and checked like the computer path
        if (t == null) return reply("bad_target");
        target.set(t);
        setChanged();
        return null;
    }

    /** Server: the owner's filter (#499 step 3). Auto and Pull follow it from the next press. */
    public @Nullable String setFilter(ServerPlayer p, DisenchantLogic.Filter f) {
        if (!mayEdit(p)) return reply("locked");
        putFilter(f);
        return null;
    }

    private void putFilter(DisenchantLogic.Filter f) {
        filter.set((f == null ? DisenchantLogic.Filter.NONE : f).encode());
        setChanged();
    }

    /** Server: Feed Enchanter on or off. */
    public @Nullable String setFeed(ServerPlayer p, boolean on) {
        if (!mayEdit(p)) return reply("locked");
        feed.set(on);
        setChanged();
        return null;
    }

    public void requestFilter(DisenchantLogic.Filter f) {
        sendPacketToServer(out -> out.writeString(f.encode()), PKT_FILTER);
    }

    public void requestFeed(boolean on) {
        sendPacketToServer(out -> out.writeBoolean(on), PKT_FEED);
    }

    /** Store ({@code XpMath.STORE}) or Take ({@code XpMath.TAKE}) {@code levels} levels (0 = all) by hand (#504). */
    public void requestXp(int op, int levels) {
        sendPacketToServer(out -> out.writeByte(op).writeInt(levels), PKT_XP);
    }

    /**
     * Server (#504): the shared XP panel's Take / Store, as on the Rift Tank and Mob Grinder. Only players who may change
     * the block (the owner, their team or an op). Store moves the player's XP into the tank, up to its room; Take gives
     * the tank's XP to the player. Works with every cost type. Null when allowed, else the refusal's key.
     */
    public @Nullable String xpRequest(ServerPlayer p, int op, int levels) {
        if (!mayEdit(p)) return reply("locked");
        int now = (int) Math.min(Integer.MAX_VALUE, xp.get());
        int cap = (int) Math.min(Integer.MAX_VALUE, Math.max(now, xpCapacity()));
        int after = dev.restjack.draconicascension.ui.XpTanks.request(p, op, levels, now, cap);
        if (after != now) {
            xp.set(after);
            setChanged();
            if (level != null) level.playSound(null, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.3F, 1F);
        }
        return null;
    }

    // ------------------------------------------------------------------ computers (#499 step 3; rules in ComputerAccess)

    private @Nullable String computerOwner() {
        return dev.restjack.draconicascension.compat.ComputerAccess.ownerError(owner.get());
    }

    /** A computer sets the redstone control. Null when set, else the error. */
    public @Nullable String computerRedstone(String mode) {
        return dev.restjack.draconicascension.compat.ComputerAccess.setRedstone(owner.get(), mode, c -> {
            setRSMode(com.brandon3055.brandonscore.lib.IRSSwitchable.RSMode.values()[c]);
            setChanged();
        });
    }

    /** A computer sets the mode ("pull", "split" or "drop"). */
    public @Nullable String computerMode(String name) {
        String e = computerOwner();
        if (e != null) return e;
        String n = name == null ? "" : name.trim().toLowerCase(java.util.Locale.ROOT);
        for (DisenchantLogic.Mode m : DisenchantLogic.Mode.values()) {
            if (m.key().equals(n)) {
                mode.set((byte) m.ordinal());
                setChanged();
                return null;
            }
        }
        return "Mode must be pull, split or drop (got " + name + ")";
    }

    /** A computer sets the target: an enchantment id, or "" for All. */
    public @Nullable String computerTarget(String id) {
        String e = computerOwner();
        if (e != null) return e;
        String t = DisenchantLogic.cleanTarget(id);
        if (t == null) return "Not an enchantment id: " + (id.length() > DisenchantLogic.TARGET_MAX ? id.substring(0, DisenchantLogic.TARGET_MAX) + "..." : id);
        target.set(t);
        setChanged();
        return null;
    }

    /** A computer turns Auto on or off. */
    public @Nullable String computerAuto(boolean on) {
        String e = computerOwner();
        if (e != null) return e;
        auto.set(on);
        setChanged();
        if (level != null && !level.isClientSide()) invalidateCapabilities();
        return null;
    }

    /** A computer sets the whole filter: skip curses, and the keep list (ids or patterns). */
    public @Nullable String computerFilter(boolean skipCurses, List<String> keep) {
        String e = computerOwner();
        if (e != null) return e;
        putFilter(new DisenchantLogic.Filter(skipCurses, keep));
        return null;
    }

    /** Server: Auto on or off. */
    public @Nullable String setAuto(ServerPlayer p, boolean on) {
        if (!mayEdit(p)) return reply("locked");
        auto.set(on);
        setChanged();
        if (level != null && !level.isClientSide()) invalidateCapabilities(); // pipes may now put items in (or not)
        return null;
    }

    /**
     * Server: one pull on the item now in the slot, paid by {@code p} when the cost is XP. Null when done, else the
     * refusal's key (and the screen shows the reply).
     */
    public @Nullable String pull(ServerPlayer p) {
        if (!mayEdit(p)) return reply("locked");
        return pullNow(p);
    }

    /** Creative players pay no XP, as at the anvil. */
    static boolean freeXp(Player p) {
        return p.getAbilities().instabuild;
    }

    /** The pull itself (any mode); {@code payer} null for Auto (energy only; Drop level's XP goes out as orbs). */
    @Nullable String pullNow(@Nullable ServerPlayer payer) {
        if (!(level instanceof ServerLevel sl)) return "off";
        if (!running()) return reply("off");
        ItemStack s = items.getStackInSlot(SLOT_IN);
        if (s.isEmpty()) return reply("empty");
        Map<Holder<Enchantment>, Integer> on = holders(s);
        if (on.isEmpty()) return reply("nothing");
        DisenchantLogic.Tuning u = tuning();
        DisenchantLogic.Plan plan = planFor(s);
        DisenchantLogic.Mode m = plan.mode();
        if (!u.allows(m, plan.book())) return reply(plan.book() && !u.books() ? "books_off" : "mode_off");
        if (!u.allows(m, plan.book(), tier)) return reply("tier_mode_off"); // #602: no Split level on the Drake one
        if (plan.single()) return reply("single");
        if (plan.targetMissing()) return reply("not_on_item");
        if (!plan.any()) return reply(DisenchantLogic.onlyLevelOne(u, plan) ? "min_level" : "refused");
        if (books() < plan.books()) return reply("no_books", plan.books());
        if (freeBookOuts() < plan.books()) return reply("output_full", plan.books());
        DisenchantLogic.Cost cost = DisenchantLogic.cost(u, plan);
        if (u.cost() == DisenchantLogic.CostType.ENERGY) {
            if (cost.op() > energy.getOPStored()) return reply("no_power", NumberFormat.op(cost.op()));
        } else if (u.cost() == DisenchantLogic.CostType.LIQUID_XP) {
            if (cost.points() > liquidReach()) return reply("no_liquid", NumberFormat.full(cost.points()));
        } else if (cost.levels() > 0) {
            if (payer == null) return "needs_player";
            if (!freeXp(payer) && payer.experienceLevel < cost.levels()) return reply("no_xp", cost.levels());
        }

        // pay, then take the levels off: whole (Pull), one onto a level I book (Split), one for XP (Drop)
        if (u.cost() == DisenchantLogic.CostType.ENERGY) energy.modifyEnergyStored(-cost.op());
        else if (u.cost() == DisenchantLogic.CostType.LIQUID_XP) takeLiquid(cost.points());
        else if (payer != null && !freeXp(payer) && cost.levels() > 0) payer.giveExperienceLevels(-cost.levels());
        Map<String, DisenchantLogic.Ench> picked = new LinkedHashMap<>();
        for (DisenchantLogic.Ench e : plan.pulled()) picked.put(e.id(), e);
        ItemStack c = s.copy();
        EnchantmentHelper.updateEnchantments(c, mut -> {
            for (Holder<Enchantment> h : on.keySet()) {
                DisenchantLogic.Ench e = picked.get(EnchanterRules.id(h));
                if (e != null) mut.set(h, plan.left(e)); // 0 removes it
            }
        });
        if (DisenchantLogic.damages(tier) && c.isDamageableItem()) // #602: Drake drakeDamage, Wyvern wyvernDamage
            c.setDamageValue(DisenchantLogic.damageAfter(c.getDamageValue(), c.getMaxDamage(), plan.pulled().size(), DisenchantLogic.wear(u, tier)));
        if (DisenchantLogic.resetsRepairCost(tier)) c.set(DataComponents.REPAIR_COST, 0);
        ItemStack bookStack = items.getStackInSlot(SLOT_BOOKS).copy();
        bookStack.shrink(plan.books());
        items.setStackInSlot(SLOT_BOOKS, bookStack.isEmpty() ? ItemStack.EMPTY : bookStack);
        items.setStackInSlot(SLOT_IN, plan.book() && current(c).isEmpty() ? emptiedBook() : c);
        int slot = SLOT_BOOK_OUT;
        if (plan.books() > 0) {
            for (var entry : on.entrySet()) {
                DisenchantLogic.Ench e = picked.get(EnchanterRules.id(entry.getKey()));
                if (e == null) continue;
                while (!items.getStackInSlot(slot).isEmpty()) slot++;
                items.setStackInSlot(slot, book(entry.getKey(), plan.taken(e)));
            }
        }
        int xpBack = DisenchantLogic.xpBack(u, plan);
        int rest = u.cost() == DisenchantLogic.CostType.LIQUID_XP ? (int) (xpBack - putLiquid(xpBack)) : xpBack; // liquid first
        if (rest > 0) {
            if (payer != null) payer.giveExperiencePoints(rest);
            else ExperienceOrb.award(sl, Vec3.atCenterOf(worldPosition).add(0, 0.7, 0), rest);
        }
        made.set(made.get() + plan.books());
        pulledSome = true;
        glow = 10;
        setChanged();
        sl.playSound(null, worldPosition, m == DisenchantLogic.Mode.DROP ? SoundEvents.GRINDSTONE_USE : SoundEvents.ENCHANTMENT_TABLE_USE,
                SoundSource.BLOCKS, 1F, 0.8F);
        DraconicAscension.LOG.debug("Disenchanter ({}, {}): {} from {} for {} OP / {} levels, {} XP back", DisenchantLogic.TIER_NAMES[tier],
                m.key(), picked.keySet(), c.getItem(), u.cost() == DisenchantLogic.CostType.ENERGY ? cost.op() : 0,
                u.cost() == DisenchantLogic.CostType.ENERGY ? 0 : cost.levels(), xpBack);
        Component done = switch (m) {
            case PULL -> Component.translatable(plan.book() ? "msg.draconicascension.disenchanter.split_book"
                    : "msg.draconicascension.disenchanter.pulled", plan.books());
            case SPLIT -> Component.translatable("msg.draconicascension.disenchanter.split", plan.books());
            case DROP -> Component.translatable("msg.draconicascension.disenchanter.dropped", plan.pulled().size(), xpBack);
        };
        setStatus(done, true);
        return null;
    }

    // ------------------------------------------------------------------ liquid XP (#499 step 3)

    /** XP points the block's own tank holds at most. */
    public long xpCapacity() {
        return Math.max(0, tuning().xpTank());
    }

    /** The Rift Tanks next to it, with the side of the tank that faces this block. */
    private List<Map.Entry<dev.restjack.draconicascension.tank.TankTile, Direction>> tanks() {
        List<Map.Entry<dev.restjack.draconicascension.tank.TankTile, Direction>> out = new ArrayList<>();
        if (!(level instanceof ServerLevel)) return out;
        for (Direction d : Direction.values()) {
            BlockPos at = worldPosition.relative(d);
            if (!level.isLoaded(at)) continue;
            if (level.getBlockEntity(at) instanceof dev.restjack.draconicascension.tank.TankTile t) out.add(Map.entry(t, d.getOpposite()));
        }
        return out;
    }

    /** XP points a liquid XP pull can take now: the tank's, then what the Rift Tanks next to it give on their facing side. */
    public long liquidReach() {
        long n = xp.get();
        for (var e : tanks()) n += e.getKey().machineXp(e.getValue(), Long.MAX_VALUE / 4, true, true);
        return n;
    }

    /** Takes {@code points} (checked first with {@link #liquidReach}): the block's tank first, then the Rift Tanks. */
    private void takeLiquid(long points) {
        long own = Math.min(points, xp.get());
        xp.set(xp.get() - own);
        long left = points - own;
        for (var e : tanks()) {
            if (left <= 0) break;
            left -= e.getKey().machineXp(e.getValue(), left, true, false);
        }
    }

    /** Puts up to {@code points} back as liquid XP: the block's tank, then the Rift Tanks. Returns what went in. */
    long putLiquid(long points) {
        if (points <= 0) return 0;
        long in = Math.min(points, Math.max(0, xpCapacity() - xp.get()));
        xp.set(xp.get() + in);
        for (var e : tanks()) {
            if (in >= points) break;
            in += e.getKey().machineXp(e.getValue(), points - in, false, false);
        }
        return in;
    }

    /** The liquid XP tank pipes see: any c:experience fluid in and out (20 mB a point; a part point stays in the pipe). */
    private final class XpTank extends SnapshotJournal<Long> implements ResourceHandler<FluidResource> {
        @Override public int size() { return 1; }

        @Override
        public FluidResource getResource(int i) {
            return i == 0 && xp.get() > 0 && dev.restjack.draconicascension.ui.XpTanks.liquid()
                    ? FluidResource.of(dev.restjack.draconicascension.ui.XpTanks.fluid()) : FluidResource.EMPTY;
        }

        @Override public long getAmountAsLong(int i) { return i == 0 ? dev.restjack.draconicascension.ui.XpMath.mb(xp.get()) : 0; }
        @Override public long getCapacityAsLong(int i, FluidResource r) { return i == 0 ? dev.restjack.draconicascension.ui.XpMath.mb(xpCapacity()) : 0; }
        @Override public boolean isValid(int i, FluidResource r) { return i == 0 && dev.restjack.draconicascension.ui.XpTanks.isXp(r); }

        @Override
        public int insert(int i, FluidResource r, int amount, TransactionContext tx) {
            if (i != 0 || !dev.restjack.draconicascension.ui.XpTanks.isXp(r)) return 0;
            long points = Math.min(amount / dev.restjack.draconicascension.ui.XpMath.MB_PER_POINT, Math.max(0, xpCapacity() - xp.get()));
            if (points <= 0) return 0;
            updateSnapshots(tx);
            xp.set(xp.get() + points);
            return (int) (points * dev.restjack.draconicascension.ui.XpMath.MB_PER_POINT);
        }

        @Override
        public int extract(int i, FluidResource r, int amount, TransactionContext tx) {
            int points = i == 0 ? dev.restjack.draconicascension.ui.XpTanks.drainPoints((int) Math.min(Integer.MAX_VALUE, xp.get()), r, amount) : 0;
            if (points <= 0) return 0;
            updateSnapshots(tx);
            xp.set(xp.get() - points);
            return points * dev.restjack.draconicascension.ui.XpMath.MB_PER_POINT;
        }

        @Override protected Long createSnapshot() { return xp.get(); }
        @Override protected void revertToSnapshot(Long snapshot) { xp.set(snapshot); }
        @Override protected void onRootCommit(Long original) { if (xp.get() != original) setChanged(); }
    }

    // ------------------------------------------------------------------ Enchanter pairing (#499 step 3, #422)

    /**
     * Feed Enchanter: each enchanted book in the book outputs goes to a DA Enchanter next to it that learns from it
     * ({@link dev.restjack.draconicascension.enchanter.EnchanterTile#learnFromMachine}); a book that teaches nothing new
     * (a curse, a level it knows) stays for pipes. Returns the books used.
     */
    int feedEnchanters() {
        if (!(level instanceof ServerLevel)) return 0;
        List<dev.restjack.draconicascension.enchanter.EnchanterTile> near = new ArrayList<>();
        for (Direction d : Direction.values()) {
            BlockPos at = worldPosition.relative(d);
            if (level.isLoaded(at) && level.getBlockEntity(at) instanceof dev.restjack.draconicascension.enchanter.EnchanterTile e) near.add(e);
        }
        if (near.isEmpty()) return 0;
        int used = 0;
        for (int i = 0; i < BOOK_OUTS; i++) {
            ItemStack b = items.getStackInSlot(SLOT_BOOK_OUT + i);
            if (!b.is(Items.ENCHANTED_BOOK)) continue;
            for (var e : near) {
                if (e.learnFromMachine(b, owner.get())) {
                    items.setStackInSlot(SLOT_BOOK_OUT + i, ItemStack.EMPTY);
                    used++;
                    break;
                }
            }
        }
        if (used > 0) setChanged();
        return used;
    }

    /**
     * A book left with no enchantments turns back into a plain book: into the book slot when it has room (so it is used
     * again), else it stays in the item slot (Auto moves it on to the output).
     */
    private ItemStack emptiedBook() {
        ItemStack b = items.getStackInSlot(SLOT_BOOKS);
        if (b.isEmpty()) {
            items.setStackInSlot(SLOT_BOOKS, new ItemStack(Items.BOOK));
            return ItemStack.EMPTY;
        }
        if (b.is(Items.BOOK) && b.getCount() < b.getMaxStackSize()) {
            items.setStackInSlot(SLOT_BOOKS, b.copyWithCount(b.getCount() + 1));
            return ItemStack.EMPTY;
        }
        return new ItemStack(Items.BOOK);
    }

    /** An enchanted book holding one enchantment at its level (over-max levels as they were). */
    public static ItemStack book(Holder<Enchantment> h, int level) {
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        ItemEnchantments.Mutable m = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        m.set(h, level);
        book.set(DataComponents.STORED_ENCHANTMENTS, m.toImmutable());
        return book;
    }

    private String reply(String key, Object... args) {
        setStatus(Component.translatable("msg.draconicascension.disenchanter." + key, args), false);
        return key;
    }

    private void setStatus(Component c, boolean ok) {
        status.set(c);
        statusOk.set(ok);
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
        items.loadPending();
        super.tick();
        if (!(level instanceof ServerLevel)) return;
        signalRead = dev.restjack.draconicascension.ui.SignalRecheck.tick(this, signalRead); // #488
        DisenchantLogic.Tuning u = tuning();
        long cap = DisenchantLogic.buffer(u, tier);
        if (energy.getMaxOPStored() != cap) energy.setCapacity(Math.max(cap, energy.getOPStored()));
        long in = DisenchantLogic.input(u, tier);
        if (energy.maxReceive() != in) energy.setMaxReceive(in);

        ItemStack s = items.getStackInSlot(SLOT_IN);
        if (s.isEmpty()) pulledSome = false;
        if (cooldown > 0) cooldown--;
        State st = stateOf(s);
        if (auto.get() && running() && !s.isEmpty() && items.getStackInSlot(SLOT_OUT).isEmpty()) {
            if (st.skipped()) {
                // nothing (more) it may pull: on to the output, so nothing blocks the input
                items.setStackInSlot(SLOT_OUT, s);
                items.setStackInSlot(SLOT_IN, ItemStack.EMPTY);
                outPulled.set(pulledSome);
                pulledSome = false;
                st = stateOf(ItemStack.EMPTY);
            } else if (st == State.PULLING && cooldown <= 0 && pullNow(null) == null) {
                cooldown = DisenchantLogic.ticksPerPull(u, tier);
                st = stateOf(items.getStackInSlot(SLOT_IN));
            }
        }
        if (feed.get() && running() && level.getGameTime() % FEED_TICKS == Math.floorMod(worldPosition.asLong(), FEED_TICKS)) feedEnchanters();
        if (tuning().cost() == DisenchantLogic.CostType.LIQUID_XP && level.getGameTime() % 10 == 0) liquidSeen.set(liquidReach());
        dev.restjack.draconicascension.ManagedBytes.set(state, st.ordinal());
        if (glow > 0) glow--;
        setLook(glow > 0);
    }

    private void setLook(boolean active) {
        BlockState s = getBlockState();
        if (!s.hasProperty(DisenchanterBlock.ACTIVE) || s.getValue(DisenchanterBlock.ACTIVE) == active) return;
        level.setBlockAndUpdate(worldPosition, s.setValue(DisenchanterBlock.ACTIVE, active));
    }

    // ------------------------------------------------------------------ interaction

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer)) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        player.openMenu(this, worldPosition);
        return InteractionResult.CONSUME;
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new DisenchanterMenu(id, inv, this);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public void onTilePlaced(net.minecraft.world.item.context.BlockPlaceContext context, BlockState state) {
        owner.placed(context.getPlayer());
    }

    @Override public UUID accessOwner() { return owner.get(); }
    @Override public String accessOwnerName() { return owner.name(); }

    /** May this player change settings or pull? The owner, their team or an op; claims an unowned block. */
    public boolean mayEdit(ServerPlayer player) {
        return owner.edit(player, this::setChanged);
    }

    /** Broken: the items drop, the liquid XP comes out as orbs (#499 step 3); the stored energy is lost. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel sl) {
            if (xp.get() > 0) ExperienceOrb.award(sl, Vec3.atCenterOf(pos), (int) Math.min(Integer.MAX_VALUE, xp.get()));
            xp.set(0);
            for (int i = 0; i < items.getSlots(); i++) {
                ItemStack s = items.getStackInSlot(i);
                if (!s.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s.copy());
                items.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
        super.preRemoveSideEffects(pos, state);
    }

    // ------------------------------------------------------------------ save

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        CompoundTag t = new CompoundTag();
        t.putBoolean("some", pulledSome);
        t.putInt("cool", cooldown);
        owner.save(t);
        tag.put("disenchanter", t);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("disenchanter").ifPresent(t -> {
            pulledSome = t.getBooleanOr("some", false);
            cooldown = t.getIntOr("cool", 0);
            owner.load(t);
        });
        dev.restjack.draconicascension.EnergyStores.clampToCapacity(energy);
    }
}
