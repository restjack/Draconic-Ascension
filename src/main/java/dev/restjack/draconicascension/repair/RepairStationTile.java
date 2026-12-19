package dev.restjack.draconicascension.repair;

import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.IRSSwitchable;
import com.brandon3055.brandonscore.lib.datamanager.DataFlags;
import com.brandon3055.brandonscore.lib.datamanager.ManagedByte;
import com.brandon3055.brandonscore.lib.datamanager.ManagedInt;
import com.brandon3055.brandonscore.lib.datamanager.ManagedLong;
import com.brandon3055.draconicevolution.inventory.ManagedItemHandler;
import dev.restjack.draconicascension.MachineOwner;
import dev.restjack.draconicascension.MachineSides;
import dev.restjack.draconicascension.SidedItems;
import codechicken.lib.data.MCDataInput;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

import static dev.restjack.draconicascension.repair.RepairLogic.State;

/**
 * Repair Station (#421): an input slot, an output slot (#436), an energy store. Each tick, while the item in the input
 * can be repaired here and the store can pay, it takes up to the tier's points of damage off the item, each point paid at its own price
 * ({@link RepairLogic#pointCost}). Only the damage value changes: no enchantment is added (no Mending) and the anvil's
 * repair cost is never read or written. Items with no vanilla durability and items that run on energy (OP or FE, Draconic
 * Evolution's and Draconic Ascension's tools too) are skipped, as are blocklisted ones and ones the tier rules give a
 * higher tier.
 * <p>
 * A comparator reads 15 while a fully repaired item waits (the block state {@code done}; #436: no direct signal). Energy
 * in from cables and crystals (OP and FE).
 * <p>
 * #436 automation: while it runs (redstone control and the master switch), a finished item and one it will never repair
 * (runs on energy, blocklisted, needs a higher tier, no durability, a point it can never pay) go on from the input slot
 * to the output slot, so nothing blocks the input. Pipes put any item into the input and take from the output (and a
 * finished or skipped item from the input), only on sides set In, Out or Both ({@link MachineSides}, all Both by
 * default and in old saves).
 */
public class RepairStationTile extends TileBCore implements IRSSwitchable, MenuProvider, IInteractTile,
        com.brandon3055.brandonscore.lib.ITilePlaceListener, dev.restjack.draconicascension.team.Owned, dev.restjack.draconicascension.ScreenCapRate {
    /** The slots (#436): the item to repair, and where finished and passed-on items wait. An old save's one slot is slot 0. */
    public static final int SLOT_IN = 0, SLOT_OUT = 1;
    /** Client to server: set one side ({@code side}, {@code code} as bytes). */
    public static final int PKT_SIDE = 60;

    private final int tier;
    /** #488: read the redstone signal once since loading ({@link dev.restjack.draconicascension.ui.SignalRecheck}). */
    private boolean signalRead;
    public final ManagedItemHandler items = new ManagedItemHandler(this, 2);
    public final OPStorage energy;
    /** What pipes see, by side (#436). */
    public final SidedItems pipes;
    /** Pipes with no side (Jade, a wrench, tests): the station's own rules alone. */
    public final ResourceHandler<ItemResource> automation;
    public final MachineOwner owner = new MachineOwner();

    /** The state ({@link State} index), for the screen and Jade. */
    public final ManagedByte state = register(new ManagedByte("state", (byte) 0, DataFlags.SYNC_TILE));
    /** Energy the next point costs (0: nothing to repair). */
    public final ManagedLong cost = register(new ManagedLong("cost", 0L, DataFlags.SYNC_CONTAINER));
    /** Energy to finish the item, worked out every 10 ticks. */
    public final ManagedLong toFinish = register(new ManagedLong("to_finish", 0L, DataFlags.SYNC_CONTAINER));
    /** Points repaired last tick. */
    public final ManagedInt rate = register(new ManagedInt("rate", 0, DataFlags.SYNC_CONTAINER));
    /** #436: the pipe sides ({@link MachineSides}); saved in our own tag, so an old station loads with all Both. */
    public final ManagedInt sides = register(new ManagedInt("sides", MachineSides.ALL_BOTH, DataFlags.SYNC_TILE));
    /** #436: why the item in the output slot is there ({@link State} index: DONE, a skip, TOO_COSTLY; EMPTY when none). */
    public final ManagedByte outState = register(new ManagedByte("out_state", (byte) 0, DataFlags.SYNC_CONTAINER));

    /** True once a point was repaired on the item now in the slot: finishing it then counts for the worn counter. */
    private boolean repairedSome;
    /** #602: ticks since the last repair step (a tier with ticksPerPoint above 1 waits between steps). Not saved. */
    private int wait;
    /** The facts of the item now in the slot, kept until the item, its enchantments or the config change. */
    private RepairLogic.Item facts;
    private int weight;
    private Object factsItem, factsEnch, factsTuning;

    public RepairStationTile(BlockPos pos, BlockState state) {
        super(RepairStations.TILE.get(), pos, state);
        tier = state.getBlock() instanceof RepairStationBlock b ? b.tier : RepairLogic.WYVERN;
        RepairLogic.Tuning u = tuning();
        energy = new OPStorage(this, RepairLogic.buffer(u, tier), RepairLogic.input(u, tier), 0);
        capManager.setManaged("energy", CapabilityOP.OP, energy).saveTile().syncContainer();
        capManager.setInternalManaged("slots", Capabilities.Item.BLOCK, items).saveTile();
        items.setSlotLimit(1);
        items.setSlotValidator(SLOT_OUT, stack -> false); // only the station puts items there
        items.setContentsChangeListener(slot -> setChanged());
        pipes = new SidedItems(items, sides::get, this::canInsert, this::canExtract);
        automation = pipes.side(null);
        dev.restjack.draconicascension.GameTickIO.install(energy); // #587: measured by game tick, so a Chrono speed-up shows
    }

    public int tier() {
        return tier;
    }

    /**
     * GameTests only (#432): this station's own numbers instead of the config's, never saved. A test that needs other
     * numbers sets them here, on its own station, so it never changes the numbers another test's station runs on.
     */
    @Nullable RepairLogic.Tuning testTuning;

    public RepairLogic.Tuning tuning() {
        return testTuning != null ? testTuning : RepairConfig.tuning();
    }

    public State stateNow() {
        return State.of(state.get());
    }

    // ------------------------------------------------------------------ the item

    /** What the station knows about a stack: id, tags, vanilla durability, and whether it runs on energy. Null when empty. */
    public static @Nullable RepairLogic.Item facts(ItemStack s) {
        if (s.isEmpty()) return null;
        String id = BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
        Set<String> tags = new HashSet<>();
        BuiltInRegistries.ITEM.wrapAsHolder(s.getItem()).tags().forEach(k -> tags.add(k.location().toString()));
        return new RepairLogic.Item(id, Set.copyOf(tags), s.isDamageableItem(), runsOnEnergy(s));
    }

    /** True when the item has an OP or FE item capability (Draconic tools, Draconic Ascension's tools, other mods' gear). */
    public static boolean runsOnEnergy(ItemStack s) {
        ItemAccess access = ItemAccess.forStack(s.copy());
        return access.getCapability(Capabilities.Energy.ITEM) != null || access.getCapability(CapabilityOP.ITEM) != null;
    }

    /** The enchantment weight: each enchantment's level times its anvil cost. */
    public static int weight(ItemStack s) {
        ItemEnchantments e = s.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        int[] lc = new int[e.size() * 2];
        int i = 0;
        for (var entry : e.entrySet()) {
            lc[i++] = entry.getIntValue();
            lc[i++] = entry.getKey().value().getAnvilCost();
        }
        return RepairLogic.enchantWeight(lc);
    }

    public static int worn(ItemStack s) {
        return s.getOrDefault(RepairStations.WORN.get(), 0);
    }

    private RepairLogic.Item factsOf(ItemStack s, RepairLogic.Tuning u) {
        if (s.isEmpty()) return facts = null;
        Object ench = s.get(DataComponents.ENCHANTMENTS);
        if (facts == null || factsItem != s.getItem() || factsEnch != ench || factsTuning != u) {
            facts = facts(s);
            weight = weight(s);
            factsItem = s.getItem();
            factsEnch = ench;
            factsTuning = u;
        }
        return facts;
    }

    /** The state for this stack now (the server's view; the client reads {@link #state}). */
    public State stateOf(ItemStack s) {
        RepairLogic.Tuning u = tuning();
        RepairLogic.Item f = factsOf(s, u);
        long next = f == null || !s.isDamageableItem() ? 0 : RepairLogic.pointCost(u, tier, s.getDamageValue(), s.getMaxDamage(), weight, worn(s));
        return RepairLogic.state(u, tier, f, s.isDamageableItem() ? s.getDamageValue() : 0, running(), next,
                energy.getOPStored(), energy.getMaxOPStored());
    }

    /** Pipes put any item into the input slot (#436: one it can't repair goes on to the output); never into the output. */
    private boolean canInsert(int slot, ItemStack stack) {
        return slot == SLOT_IN && !stack.isEmpty();
    }

    /**
     * Pipes take anything from the output; from the input only a finished item or one this station never repairs
     * (when the output is full or the station is off), never one it is still working on.
     */
    private boolean canExtract(int slot, ItemStack stack) {
        if (slot == SLOT_OUT) return true;
        RepairLogic.Item f = facts(stack);
        return f == null || !stack.isDamaged() || RepairLogic.skip(tuning(), tier, f) != null;
    }

    /** The item handler pipes see on {@code side} (#436). */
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

    public State outStateNow() {
        return State.of(outState.get());
    }

    /** True while the station may work: the master switch and its redstone control. */
    public boolean running() {
        return RepairConfig.enabled() && isTileEnabled();
    }

    // ------------------------------------------------------------------ tick

    /** #462: the open screen gets the energy store every {@link dev.restjack.draconicascension.ScreenCapRate#EVERY} ticks. */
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
        RepairLogic.Tuning u = tuning();
        long cap = RepairLogic.buffer(u, tier);
        if (energy.getMaxOPStored() != cap) energy.setCapacity(Math.max(cap, energy.getOPStored()));
        long in = RepairLogic.input(u, tier);
        if (energy.maxReceive() != in) energy.setMaxReceive(in);

        ItemStack s = items.getStackInSlot(SLOT_IN);
        if (s.isEmpty()) repairedSome = false;
        State st = stateOf(s);
        int points = 0;
        boolean waiting = false;
        if (st == State.REPAIRING && !RepairLogic.stepDue(u, tier, wait)) {
            wait++; // #602: between two steps (Drake: a point every 4 ticks)
            waiting = true;
        } else if (st == State.REPAIRING) {
            wait = 0;
            int dmg = s.getDamageValue();
            RepairLogic.Step step = RepairLogic.step(u, tier, dmg, s.getMaxDamage(), weight, worn(s), energy.getOPStored());
            if (step.points() > 0) {
                points = step.points();
                energy.modifyEnergyStored(-step.energy());
                ItemStack c = s.copy();
                c.setDamageValue(dmg - points); // only the damage: enchantments and the anvil's repair cost stay as they are
                repairedSome = true;
                if (c.getDamageValue() <= 0) {
                    if (u.worn()) c.set(RepairStations.WORN.get(), Math.min(1_000_000, worn(c) + 1));
                    repairedSome = false;
                }
                items.setStackInSlot(SLOT_IN, c);
                s = c;
                st = stateOf(s);
            }
        }
        // #436: a finished item, or one it never repairs, goes on to the output while the station runs
        if (!s.isEmpty() && RepairLogic.passes(st) && running() && items.getStackInSlot(SLOT_OUT).isEmpty()) {
            items.setStackInSlot(SLOT_OUT, s);
            items.setStackInSlot(SLOT_IN, ItemStack.EMPTY);
            dev.restjack.draconicascension.ManagedBytes.set(outState, st.ordinal());
            repairedSome = false;
            s = ItemStack.EMPTY;
            st = stateOf(s);
        }
        if (items.getStackInSlot(SLOT_OUT).isEmpty()) dev.restjack.draconicascension.ManagedBytes.set(outState, State.EMPTY.ordinal());
        if (!waiting) rate.set(points); // #602: between two steps it keeps the last step's points
        if (st != State.REPAIRING) wait = 0;
        dev.restjack.draconicascension.ManagedBytes.set(state, st.ordinal()); // #223: only on a change
        boolean damaged = facts != null && s.isDamageableItem() && s.isDamaged();
        cost.set(damaged ? RepairLogic.pointCost(u, tier, s.getDamageValue(), s.getMaxDamage(), weight, worn(s)) : 0);
        if (onInterval(10) || !damaged)
            toFinish.set(damaged ? RepairLogic.fullCost(u, tier, s.getDamageValue(), s.getMaxDamage(), weight, worn(s)) : 0);
        setLook(waiting ? rate.get() > 0 : points > 0, st == State.DONE || outStateNow() == State.DONE);
    }

    private void setLook(boolean active, boolean done) {
        BlockState s = getBlockState();
        if (!s.hasProperty(RepairStationBlock.ACTIVE)) return;
        if (s.getValue(RepairStationBlock.ACTIVE) == active && s.getValue(RepairStationBlock.DONE) == done) return;
        level.setBlockAndUpdate(worldPosition, s.setValue(RepairStationBlock.ACTIVE, active).setValue(RepairStationBlock.DONE, done));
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
        return new RepairMenu(id, inv, this);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public void onTilePlaced(net.minecraft.world.item.context.BlockPlaceContext context, BlockState state) {
        owner.placed(context.getPlayer());
    }

    @Override public java.util.UUID accessOwner() { return owner.get(); }
    @Override public String accessOwnerName() { return owner.name(); }

    /** Sides (#436) from the screen: the owner, their team or an op only. */
    @Override
    public void receivePacketFromClient(MCDataInput data, ServerPlayer client, int id) {
        if (id != PKT_SIDE) {
            super.receivePacketFromClient(data, client, id);
            return;
        }
        int side = data.readByte(), code = data.readByte();
        if (!mayEdit(client)) {
            dev.restjack.draconicascension.ui.Feedback.bar(client, dev.restjack.draconicascension.team.TeamAccess.blocked(owner.name()));
            return;
        }
        setSide(side, code);
    }

    /** May this player change settings (the redstone switch, the sides)? Claims an unowned station. */
    public boolean mayEdit(ServerPlayer player) {
        return owner.edit(player, this::setChanged);
    }

    /** #460: a computer sets the redstone control ({@link dev.restjack.draconicascension.compat.ComputerAccess}): null when set, else why not. */
    public @Nullable String computerRedstone(String mode) {
        return dev.restjack.draconicascension.compat.ComputerAccess.setRedstone(owner.get(), mode, c -> {
            setRSMode(com.brandon3055.brandonscore.lib.IRSSwitchable.RSMode.values()[c]);
            setChanged();
        });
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
        t.putBoolean("some", repairedSome);
        t.putInt("sides", sides.get());
        owner.save(t);
        tag.put("repair", t);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("repair").ifPresent(t -> {
            repairedSome = t.getBooleanOr("some", false);
            sides.set(MachineSides.load(t.getIntOr("sides", MachineSides.ALL_BOTH))); // #436: none saved = every side Both, as before
            owner.load(t);
        });
        dev.restjack.draconicascension.EnergyStores.clampToCapacity(energy); // buffer lowered (#165)
    }
}
