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
 * Repair Station (#421): one slot, an energy store. Each tick, while the item in the slot can be repaired here and the
 * store can pay, it takes up to the tier's points of damage off the item, each point paid at its own price
 * ({@link RepairLogic#pointCost}). Only the damage value changes: no enchantment is added (no Mending) and the anvil's
 * repair cost is never read or written. Items with no vanilla durability and items that run on energy (OP or FE, Draconic
 * Evolution's and Draconic Ascension's tools too) are skipped, as are blocklisted ones and ones the tier rules give a
 * higher tier.
 * <p>
 * A redstone signal of 15 while a fully repaired item waits (the block state {@code done}). Pipes put in only items it
 * can repair and take out only finished or skipped ones. Energy in from cables and crystals (OP and FE).
 */
public class RepairStationTile extends TileBCore implements IRSSwitchable, MenuProvider, IInteractTile,
        com.brandon3055.brandonscore.lib.ITilePlaceListener, dev.restjack.draconicascension.team.Owned {
    private final int tier;
    public final ManagedItemHandler items = new ManagedItemHandler(this, 1);
    public final OPStorage energy;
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

    /** True once a point was repaired on the item now in the slot: finishing it then counts for the worn counter. */
    private boolean repairedSome;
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
        items.setContentsChangeListener(slot -> setChanged());
        automation = items.view((slot, stack) -> canInsert(stack), (slot, stack) -> canExtract(stack));
        installIOTracker(energy);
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
        long next = f == null || !s.isDamageableItem() ? 0 : RepairLogic.pointCost(u, s.getDamageValue(), s.getMaxDamage(), weight, worn(s));
        return RepairLogic.state(u, tier, f, s.isDamageableItem() ? s.getDamageValue() : 0, RepairConfig.enabled() && isTileEnabled(), next,
                energy.getOPStored(), energy.getMaxOPStored());
    }

    /** Pipes put in only an item this station can repair now. */
    private boolean canInsert(ItemStack stack) {
        RepairLogic.Item f = facts(stack);
        return f != null && stack.isDamaged() && RepairLogic.skip(tuning(), tier, f) == null;
    }

    /** Pipes take out a finished item or one this station never repairs; never one it is still working on. */
    private boolean canExtract(ItemStack stack) {
        RepairLogic.Item f = facts(stack);
        return f == null || !stack.isDamaged() || RepairLogic.skip(tuning(), tier, f) != null;
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        items.loadPending();
        super.tick();
        if (!(level instanceof ServerLevel)) return;
        RepairLogic.Tuning u = tuning();
        long cap = RepairLogic.buffer(u, tier);
        if (energy.getMaxOPStored() != cap) energy.setCapacity(Math.max(cap, energy.getOPStored()));
        long in = RepairLogic.input(u, tier);
        if (energy.maxReceive() != in) energy.setMaxReceive(in);

        ItemStack s = items.getStackInSlot(0);
        if (s.isEmpty()) repairedSome = false;
        State st = stateOf(s);
        int points = 0;
        if (st == State.REPAIRING) {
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
                items.setStackInSlot(0, c);
                s = c;
                st = stateOf(s);
            }
        }
        rate.set(points);
        dev.restjack.draconicascension.ManagedBytes.set(state, st.ordinal()); // #223: only on a change
        boolean damaged = facts != null && s.isDamageableItem() && s.isDamaged();
        cost.set(damaged ? RepairLogic.pointCost(u, s.getDamageValue(), s.getMaxDamage(), weight, worn(s)) : 0);
        if (onInterval(10) || !damaged)
            toFinish.set(damaged ? RepairLogic.fullCost(u, s.getDamageValue(), s.getMaxDamage(), weight, worn(s)) : 0);
        setLook(points > 0, st == State.DONE);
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

    /** May this player change settings (the redstone switch)? Claims an unowned station. */
    public boolean mayEdit(ServerPlayer player) {
        return owner.edit(player, this::setChanged);
    }

    /** Broken: the item drops; the stored energy is lost. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel) {
            ItemStack s = items.getStackInSlot(0);
            if (!s.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s.copy());
            items.setStackInSlot(0, ItemStack.EMPTY);
        }
        super.preRemoveSideEffects(pos, state);
    }

    // ------------------------------------------------------------------ save

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        CompoundTag t = new CompoundTag();
        t.putBoolean("some", repairedSome);
        owner.save(t);
        tag.put("repair", t);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("repair").ifPresent(t -> {
            repairedSome = t.getBooleanOr("some", false);
            owner.load(t);
        });
        dev.restjack.draconicascension.EnergyStores.clampToCapacity(energy); // buffer lowered (#165)
    }
}
