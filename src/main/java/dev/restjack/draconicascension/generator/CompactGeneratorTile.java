package dev.restjack.draconicascension.generator;

import codechicken.lib.data.MCDataInput;
import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.IRSSwitchable;
import com.brandon3055.brandonscore.lib.datamanager.DataFlags;
import com.brandon3055.brandonscore.lib.datamanager.ManagedBool;
import com.brandon3055.brandonscore.lib.datamanager.ManagedByte;
import com.brandon3055.brandonscore.lib.datamanager.ManagedInt;
import com.brandon3055.brandonscore.lib.datamanager.ManagedLong;
import com.brandon3055.brandonscore.lib.datamanager.ManagedString;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.inventory.ManagedItemHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static dev.restjack.draconicascension.generator.GeneratorLogic.*;

/**
 * Compact Generator. Works like Draconic Evolution's Generator (same throttle: full rate until the buffer is 75% full,
 * nothing burns once it is full) with tier numbers from the config. Drake and Wyvern burn items from 4 fuel slots;
 * Draconic and Chaotic burn fluid from a tank (fuel value: the data map, else the bucket's burn time / 1000), filled by
 * pipes, buckets in slot 0 (empties come out in slot 1) or a right-click with a bucket. Pushes OP into every
 * neighbour that takes it; slot 4 charges an item. Items and fluid go in on every side.
 */
public class CompactGeneratorTile extends TileBCore implements IRSSwitchable, MenuProvider, IInteractTile, com.brandon3055.brandonscore.lib.ITilePlaceListener, dev.restjack.draconicascension.team.Owned {
    public static final int CHARGE_SLOT = 4, BUCKET_IN = 0, BUCKET_OUT = 1;
    /** Client to server packet: set the mode. */
    public static final int PKT_MODE = 40;

    private final int tier;
    public final ManagedItemHandler items = new ManagedItemHandler(this, 5);
    public final OPStorage opStorage;
    public final ResourceHandler<ItemResource> automation;
    private final Tank tank;

    public final ManagedByte mode = register(new ManagedByte("mode", (byte) NORMAL, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedBool active = register(new ManagedBool("active", false, DataFlags.SAVE_NBT_SYNC_TILE));
    /** Audit L4: who may change the mode and redstone switch (saved with the block, not on the item). */
    public final dev.restjack.draconicascension.MachineOwner owner = new dev.restjack.draconicascension.MachineOwner();
    /** Burn ticks left from the last fuel taken, and the size of that fuel (for the flame gauge). */
    public final ManagedLong fuelLeft = register(new ManagedLong("fuel_left", 0L, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    public final ManagedLong fuelSize = register(new ManagedLong("fuel_size", 1L, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    /** OP made last tick (screen, Jade). */
    public final ManagedLong rate = register(new ManagedLong("rate", 0L, DataFlags.SYNC_CONTAINER));
    /** Tank contents for the screen (the tank itself is saved in writeExtraNBT). */
    public final ManagedString tankFluid = register(new ManagedString("tank_fluid", "", DataFlags.SYNC_CONTAINER));
    public final ManagedInt tankAmount = register(new ManagedInt("tank_amount", 0, DataFlags.SYNC_CONTAINER));

    private double burnBuffer, makeBuffer;
    private int lastComparator = -1;
    /** Client: fan angle and speed for the renderer (DE's speeds per mode). */
    public static final float[] FAN_SPEED = {0.3F, 0.4F, 0.6F, 0.8F, 1.0F};
    public float fanAngle, fanSpeed;

    public CompactGeneratorTile(BlockPos pos, BlockState state) {
        super(CompactGenerators.TILE.get(), pos, state);
        tier = state.getBlock() instanceof CompactGeneratorBlock b ? b.tier : DRAKE;
        Tuning u = tuning();
        opStorage = new OPStorage(this, u.buffer()[tier], 0, maxExtract(u, tier));
        tank = new Tank(Math.max(1, u.tankMb()[tier]));
        capManager.setInternalManaged("slots", net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, items).saveTile();
        items.setStackValidator(this::canHold);
        items.setContentsChangeListener(slot -> setChanged());
        setupPowerSlot(items, CHARGE_SLOT, opStorage, true);
        automation = items.view(this::canInsert, this::canExtract);
        installIOTracker(opStorage);
    }

    public int tier() {
        return tier;
    }

    public Tuning tuning() {
        return GeneratorConfig.tuning();
    }

    public int modeIndex() {
        return clamp(mode.get(), 0, 4);
    }

    // ------------------------------------------------------------------ items

    private boolean canHold(int slot, ItemStack stack) {
        if (slot == CHARGE_SLOT) return EnergyUtils.canReceiveEnergy(stack);
        if (burnsFluid(tier)) return slot == BUCKET_IN ? fluidValue(stack) > 0 : slot == BUCKET_OUT;
        return slot < FUEL_SLOTS && burnTime(stack) > 0;
    }

    /** Hoppers and pipes: fuel into the fuel slots, a filled bucket into the bucket slot, chargeable items into slot 4. */
    private boolean canInsert(int slot, ItemStack stack) {
        if (burnsFluid(tier) && slot == BUCKET_OUT) return false;
        return canHold(slot, stack);
    }

    /** Out: charged items, empty buckets, and anything in a fuel slot that no longer burns (a lava bucket's empty). */
    private boolean canExtract(int slot, ItemStack stack) {
        if (slot == CHARGE_SLOT) return EnergyUtils.isFullyOrInvalid(stack);
        if (burnsFluid(tier)) return slot == BUCKET_OUT;
        return burnTime(stack) <= 0;
    }

    int burnTime(ItemStack stack) {
        return level == null || stack.isEmpty() ? 0 : stack.getBurnTime(null, level.fuelValues());
    }

    /** Burn ticks per mB of a fluid; 0 = not a fuel. */
    public int burnPerMb(Fluid fluid) {
        if (fluid == null || fluid == Fluids.EMPTY) return 0;
        CompactGenerators.FluidFuel f = fluid.builtInRegistryHolder().getData(CompactGenerators.FLUID_FUELS);
        int bucket = level == null ? 0 : burnTime(new ItemStack(fluid.getBucket()));
        return fluidBurnPerMb(f == null ? null : f.burnTicksPerMb(), bucket);
    }

    /** Burn ticks per mB of the fluid in a bucket stack, 0 when it is not a fuel bucket. */
    private int fluidValue(ItemStack stack) {
        if (!(stack.getItem() instanceof BucketItem)) return 0;
        FluidStack fs = FluidUtil.getFirstStackContained(stack);
        return fs.isEmpty() ? 0 : burnPerMb(fs.getFluid());
    }

    // ------------------------------------------------------------------ tank

    /** One-slot tank that only takes fluids with a fuel value. */
    private final class Tank extends FluidStacksResourceHandler {
        Tank(int capacity) {
            super(1, capacity);
        }

        void setCapacity(int c) {
            capacity = c;
        }

        int capacity() {
            return capacity;
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return !resource.isEmpty() && burnPerMb(resource.getFluid()) > 0;
        }

        @Override
        protected void onContentsChanged(int index, FluidStack previous) {
            setChanged();
        }
    }

    /** Fluid capability: only the fluid tiers have a tank. */
    public @Nullable ResourceHandler<FluidResource> fluidHandler() {
        return burnsFluid(tier) ? tank : null;
    }

    public Fluid tankFluid() {
        return tank.getResource(0).isEmpty() ? Fluids.EMPTY : tank.getResource(0).getFluid();
    }

    public int tankAmountNow() {
        return (int) tank.getAmountAsLong(0);
    }

    public int tankCapacity() {
        return burnsFluid(tier) ? tank.capacity() : 0;
    }

    /** Client copy of the tank for the screen. */
    public FluidStack clientTank() {
        Identifier id = Identifier.tryParse(tankFluid.get());
        if (id == null || tankAmount.get() <= 0) return FluidStack.EMPTY;
        Fluid f = BuiltInRegistries.FLUID.getValue(id);
        return f == null || f == Fluids.EMPTY ? FluidStack.EMPTY : stack(f, tankAmount.get());
    }

    /**
     * {@code new FluidStack(fluid, amount)}, also before a world has loaded: at the title screen (the screen export's
     * sample tile) the fluid's registry components aren't bound yet and that constructor throws. Then the stack holds
     * the fluid directly with no components, which is enough to draw it. In a world the components are always bound,
     * so this is the plain stack.
     */
    static FluidStack stack(Fluid fluid, int amount) {
        Holder<Fluid> holder = fluid.builtInRegistryHolder();
        return holder.areComponentsBound() ? new FluidStack(holder, amount) : new FluidStack(Holder.direct(fluid), amount);
    }

    private void setTank(Fluid fluid, int amount) {
        if (fluid == null || fluid == Fluids.EMPTY || amount <= 0) tank.set(0, FluidResource.EMPTY, 0);
        else tank.set(0, FluidResource.of(fluid), Math.min(amount, tank.capacity()));
    }

    /** Bucket in slot 0 into the tank, the empty bucket into slot 1. */
    private void drainBucket() {
        ItemStack in = items.getStackInSlot(BUCKET_IN);
        if (in.isEmpty() || fluidValue(in) <= 0) return;
        FluidStack fs = FluidUtil.getFirstStackContained(in);
        Fluid now = tankFluid();
        if (now != Fluids.EMPTY && now != fs.getFluid()) return;
        if (tank.capacity() - tankAmountNow() < fs.getAmount()) return;
        ItemStack out = items.getStackInSlot(BUCKET_OUT);
        ItemStack empty = new ItemStack(Items.BUCKET);
        if (!out.isEmpty() && (!ItemStack.isSameItemSameComponents(out, empty) || out.getCount() >= out.getMaxStackSize())) return;
        setTank(fs.getFluid(), tankAmountNow() + fs.getAmount());
        in.shrink(1);
        items.setStackInSlot(BUCKET_IN, in.isEmpty() ? ItemStack.EMPTY : in);
        if (out.isEmpty()) items.setStackInSlot(BUCKET_OUT, empty);
        else {
            out.grow(1);
            items.setStackInSlot(BUCKET_OUT, out);
        }
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        items.loadPending();
        super.tick();
        if (!(level instanceof ServerLevel)) {
            fanSpeed = active.get() ? FAN_SPEED[modeIndex()] : 0F;
            fanAngle += fanSpeed;
            return;
        }
        Tuning u = tuning();
        if (opStorage.getMaxOPStored() != u.buffer()[tier]) opStorage.setCapacity(Math.max(u.buffer()[tier], opStorage.getOPStored()));
        long ext = maxExtract(u, tier);
        if (opStorage.maxExtract() != ext) opStorage.setMaxExtract(ext);
        if (burnsFluid(tier) && tank.capacity() != u.tankMb()[tier]) tank.setCapacity(Math.max(u.tankMb()[tier], tankAmountNow()));

        opStorage.modifyEnergyStored(-sendEnergyToAll(opStorage.maxExtract(), opStorage.getOPStored()));
        if (burnsFluid(tier) && onInterval(5)) drainBucket();

        int m = modeIndex();
        long stored = opStorage.getOPStored(), cap = opStorage.getMaxOPStored();
        boolean run = GeneratorConfig.enabled() && isTileEnabled() && stored < cap;
        double make = run ? production(u, tier, m, stored, cap) : 0;
        if (make > 0) {
            double perBurn = opPerBurnTick(u, tier, m);
            double need = make / perBurn;
            if (fuelLeft.get() < burnBuffer + need) refuel(burnBuffer + need);
            double have = fuelLeft.get() - burnBuffer;
            if (have < need) {
                need = Math.max(0, have);
                make = need * perBurn;
            }
            burnBuffer += need;
            if (burnBuffer >= 1) {
                long whole = (long) burnBuffer;
                fuelLeft.set(Math.max(0, fuelLeft.get() - whole));
                burnBuffer -= whole;
            }
            makeBuffer += make;
            if (makeBuffer >= 1) {
                long whole = (long) makeBuffer;
                opStorage.modifyEnergyStored(Math.min(whole, cap - opStorage.getOPStored()));
                makeBuffer -= whole;
            }
        }
        rate.set((long) make);
        setActive(make > 0);
        if (burnsFluid(tier)) {
            Fluid f = tankFluid();
            tankFluid.set(f == Fluids.EMPTY ? "" : BuiltInRegistries.FLUID.getKey(f).toString());
            tankAmount.set(tankAmountNow());
        }
        if (onInterval(10)) {
            int c = comparator();
            if (c != lastComparator) {
                lastComparator = c;
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
        }
    }

    /** Takes fuel until at least {@code burnTicks} are on hand, or there is no more. */
    private void refuel(double burnTicks) {
        if (burnsFluid(tier)) {
            int per = burnPerMb(tankFluid());
            if (per <= 0) return;
            int mb = Math.min(tankAmountNow(), Math.max(1, mbFor(burnTicks - fuelLeft.get(), per)));
            if (mb <= 0) return;
            setTank(tankFluid(), tankAmountNow() - mb);
            fuelLeft.add((long) mb * per);
            fuelSize.set(Math.max(1, (long) mb * per));
            return;
        }
        for (int i = 0; i < FUEL_SLOTS && fuelLeft.get() < burnTicks; i++) {
            ItemStack stack = items.getStackInSlot(i);
            int bt = burnTime(stack);
            if (bt <= 0) continue;
            var remainder = stack.getItem().getCraftingRemainder(stack);
            ItemStack rest = remainder == null ? ItemStack.EMPTY : remainder.create();
            if (stack.getCount() == 1) stack = rest;
            else {
                if (!rest.isEmpty()) { // audit L21: a stacked fuel's remainder goes in an empty fuel slot, or the slot waits
                    int free = emptyFuelSlot();
                    if (free < 0) continue;
                    items.setStackInSlot(free, rest);
                }
                stack = stack.copyWithCount(stack.getCount() - 1);
            }
            items.setStackInSlot(i, stack);
            fuelLeft.add(bt);
            fuelSize.set(bt);
            i--; // the same slot may hold more of it
        }
    }

    private int emptyFuelSlot() {
        for (int i = 0; i < FUEL_SLOTS; i++) if (items.getStackInSlot(i).isEmpty()) return i;
        return -1;
    }

    private void setActive(boolean on) {
        if (active.get() == on) return;
        active.set(on);
        BlockState s = getBlockState();
        if (s.hasProperty(CompactGeneratorBlock.ACTIVE)) level.setBlockAndUpdate(worldPosition, s.setValue(CompactGeneratorBlock.ACTIVE, on));
    }

    public int comparator() {
        return GeneratorLogic.comparator(opStorage.getOPStored(), opStorage.getMaxOPStored());
    }

    /** Fuel on hand in burn ticks: the burning one plus what waits in the slots or the tank. */
    public double fuelOnHand() {
        double total = Math.max(0, fuelLeft.get() - burnBuffer);
        if (burnsFluid(tier)) {
            int amount = level != null && level.isClientSide() ? tankAmount.get() : tankAmountNow();
            Fluid f = level != null && level.isClientSide() ? clientTank().getFluid() : tankFluid();
            total += (double) amount * burnPerMb(f);
        } else for (int i = 0; i < FUEL_SLOTS; i++) {
            ItemStack s = items.getStackInSlot(i);
            total += (double) burnTime(s) * s.getCount();
        }
        return total;
    }

    // ------------------------------------------------------------------ interaction

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        // Right-click with a bucket on a fluid tier: pour it into the tank.
        if (burnsFluid(tier) && player.getItemInHand(hand).getItem() instanceof BucketItem
                && FluidUtil.interactWithFluidHandler(player, hand, worldPosition, tank)) {
            sp.sendOverlayMessage(Component.translatable("msg.draconicascension.compact_generator.tank", GeneratorLogic.num(tankAmountNow()),
                    GeneratorLogic.num(tank.capacity())).withStyle(ChatFormatting.GOLD));
            return InteractionResult.CONSUME;
        }
        player.openMenu(this, worldPosition);
        return InteractionResult.CONSUME;
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new GeneratorMenu(id, inv, this);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public void receivePacketFromClient(MCDataInput data, ServerPlayer client, int id) {
        if (id == PKT_MODE) {
            int m = data.readByte();
            if (!mayEdit(client)) return; // L4: owner, their team or an op
            mode.set((byte) clamp(m, 0, 4));
            setChanged();
        } else super.receivePacketFromClient(data, client, id);
    }

    @Override
    public void onTilePlaced(net.minecraft.world.item.context.BlockPlaceContext context, BlockState state) {
        owner.placed(context.getPlayer());
    }

    // issue #14: the shared owner model (settings: owner.edit, which also claims an unowned machine)
    @Override public java.util.UUID accessOwner() { return owner.get(); }
    @Override public String accessOwnerName() { return owner.name(); }

    /** May this player change settings? Claims an unowned generator. */
    public boolean mayEdit(ServerPlayer player) {
        return owner.edit(player, this::setChanged);
    }

    /** Broken: fuel, buckets and the charging item drop (energy, settings and tank stay on the item). */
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

    public void addDisplayData(List<Component> list) {
        list.add(Component.translatable("hud.draconicascension.compact_generator.rate", GeneratorLogic.num(rate.get())).withStyle(ChatFormatting.GOLD));
    }

    // ------------------------------------------------------------------ save + item

    private CompoundTag settings() {
        CompoundTag t = new CompoundTag();
        t.putLong("e", opStorage.getOPStored());
        t.putByte("mode", (byte) mode.get());
        t.putInt("rs", getRSMode().index);
        if (burnsFluid(tier) && tankAmountNow() > 0) {
            t.putString("fluid", BuiltInRegistries.FLUID.getKey(tankFluid()).toString());
            t.putInt("mb", tankAmountNow());
        }
        return t;
    }

    private void readSettings(CompoundTag t) {
        long e = Math.max(0, t.getLongOr("e", 0L));
        opStorage.setCapacity(Math.max(tuning().buffer()[tier], e));
        opStorage.modifyEnergyStored(e - opStorage.getOPStored());
        mode.set((byte) clamp(t.getByteOr("mode", (byte) NORMAL), 0, 4));
        int rs = t.getIntOr("rs", -1);
        if (rs >= 0 && rs < RSMode.values().length) setRSMode(RSMode.values()[rs]);
        if (burnsFluid(tier)) {
            Identifier id = Identifier.tryParse(t.getStringOr("fluid", ""));
            Fluid f = id == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.getValue(id);
            int mb = t.getIntOr("mb", 0);
            if (mb > tank.capacity()) tank.setCapacity(mb);
            setTank(f, mb);
        }
    }

    private boolean isDefault() {
        return opStorage.getOPStored() <= 0 && mode.get() == NORMAL && getRSMode() == RSMode.ALWAYS_ACTIVE && tankAmountNow() <= 0;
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
        if (!isDefault()) components.set(CompactGenerators.GEN_DATA.get(), CustomData.of(settings()));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(CompactGenerators.GEN_DATA.get());
        if (d != null) readSettings(d.copyTag());
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        CompoundTag t = settings();
        t.putDouble("burn", burnBuffer);
        owner.save(t);
        tag.put("cg", t);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("cg").ifPresent(t -> {
            readSettings(t);
            burnBuffer = t.getDoubleOr("burn", 0);
            owner.load(t);
        });
    }
}
