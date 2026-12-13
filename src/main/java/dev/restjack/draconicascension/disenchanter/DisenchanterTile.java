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
import net.neoforged.neoforge.transfer.item.ItemResource;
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
 * code of their own. Tiers: Wyvern wears the item down, Draconic leaves it as it was, Chaotic also sets the anvil's
 * repair cost back to 0.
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
 */
public class DisenchanterTile extends TileBCore implements IRSSwitchable, MenuProvider, IInteractTile, ITilePlaceListener, Owned,
        dev.restjack.draconicascension.ScreenCapRate {
    /** The slots: the item, plain books, the item output, then {@link #BOOK_OUTS} book outputs. */
    public static final int SLOT_IN = 0, SLOT_BOOKS = 1, SLOT_OUT = 2, SLOT_BOOK_OUT = 3, BOOK_OUTS = 6, SLOTS = SLOT_BOOK_OUT + BOOK_OUTS;
    /** Client to server: pull now (no data), set the target (string; "" = All), Auto (bool), one pipe side (byte side, byte code). */
    public static final int PKT_PULL = 1, PKT_TARGET = 2, PKT_AUTO = 3, PKT_SIDE = 4;
    /** Client to server: the mode (byte, {@link DisenchantLogic.Mode} index) (#499 step 2). */
    public static final int PKT_MODE = 5;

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
        setServerSidePacketHandler(PKT_SIDE, (in, p) -> {
            int side = in.readByte(), code = in.readByte();
            if (!mayEdit(p)) {
                dev.restjack.draconicascension.ui.Feedback.bar(p, dev.restjack.draconicascension.team.TeamAccess.blocked(owner.name()));
                return;
            }
            setSide(side, code);
        });
        installIOTracker(energy);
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

    /** The plan for this item, the current target and the mode (null for an empty slot). */
    public @Nullable DisenchantLogic.Plan planFor(ItemStack s) {
        return s.isEmpty() ? null : DisenchantLogic.plan(tuning(), enchants(s), target.get(), modeNow(), isBook(s));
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
        return DisenchantLogic.state(tuning(), plan, has, running(), books(), freeBookOuts(), energy.getOPStored(),
                energy.getMaxOPStored(), auto.get());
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
        target.set(id == null ? DisenchantLogic.ALL : id.trim());
        setChanged();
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
        if (plan.single()) return reply("single");
        if (plan.targetMissing()) return reply("not_on_item");
        if (!plan.any()) return reply(DisenchantLogic.onlyLevelOne(u, plan) ? "min_level" : "refused");
        if (books() < plan.books()) return reply("no_books", plan.books());
        if (freeBookOuts() < plan.books()) return reply("output_full", plan.books());
        DisenchantLogic.Cost cost = DisenchantLogic.cost(u, plan);
        if (u.cost() == DisenchantLogic.CostType.ENERGY) {
            if (cost.op() > energy.getOPStored()) return reply("no_power", NumberFormat.op(cost.op()));
        } else if (cost.levels() > 0) {
            if (payer == null) return "needs_player";
            if (!freeXp(payer) && payer.experienceLevel < cost.levels()) return reply("no_xp", cost.levels());
        }

        // pay, then take the levels off: whole (Pull), one onto a level I book (Split), one for XP (Drop)
        if (u.cost() == DisenchantLogic.CostType.ENERGY) energy.modifyEnergyStored(-cost.op());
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
        if (DisenchantLogic.damages(tier) && c.isDamageableItem())
            c.setDamageValue(DisenchantLogic.damageAfter(c.getDamageValue(), c.getMaxDamage(), plan.pulled().size(), u.wyvernDamage()));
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
        int xp = DisenchantLogic.xpBack(u, plan);
        if (xp > 0) {
            if (payer != null) payer.giveExperiencePoints(xp);
            else ExperienceOrb.award(sl, Vec3.atCenterOf(worldPosition).add(0, 0.7, 0), xp);
        }
        made.set(made.get() + plan.books());
        pulledSome = true;
        glow = 10;
        setChanged();
        sl.playSound(null, worldPosition, m == DisenchantLogic.Mode.DROP ? SoundEvents.GRINDSTONE_USE : SoundEvents.ENCHANTMENT_TABLE_USE,
                SoundSource.BLOCKS, 1F, 0.8F);
        DraconicAscension.LOG.debug("Disenchanter ({}, {}): {} from {} for {} OP / {} levels, {} XP back", DisenchantLogic.TIER_NAMES[tier],
                m.key(), picked.keySet(), c.getItem(), u.cost() == DisenchantLogic.CostType.ENERGY ? cost.op() : 0,
                u.cost() == DisenchantLogic.CostType.XP ? cost.levels() : 0, xp);
        Component done = switch (m) {
            case PULL -> Component.translatable(plan.book() ? "msg.draconicascension.disenchanter.split_book"
                    : "msg.draconicascension.disenchanter.pulled", plan.books());
            case SPLIT -> Component.translatable("msg.draconicascension.disenchanter.split", plan.books());
            case DROP -> Component.translatable("msg.draconicascension.disenchanter.dropped", plan.pulled().size(), xp);
        };
        setStatus(done, true);
        return null;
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

    /** Broken: the items drop; the stored energy is lost. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel) {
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
