package dev.restjack.draconicascension.generator;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.NumberFormat;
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
 * nothing burns once it is full) with tier numbers from the config. Every tier burns items from 4 fuel slots; Draconic
 * and Chaotic also have a tank for fluid fuel (fuel value: the data map, else the bucket's burn time / 1000), filled by
 * pipes, a fuel bucket in a fuel slot (the empty stays in the slot for pipes to take) or a right-click with a bucket.
 * The tank burns first, then the slots (#117). Pushes OP into the neighbours on its Out sides (all six by default,
 * set with the shared sides picker, #87). Items and fluid go in on every side.
 * <p>
 * #117 removed the charge slot: slot 4 stays in the saved inventory so old saves load, but nothing goes in any more;
 * what an old save had there moves to the fuel slots or drops on the block on the first tick ({@link #retireChargeSlot}).
 */
public class CompactGeneratorTile extends TileBCore implements IRSSwitchable, MenuProvider, IInteractTile, com.brandon3055.brandonscore.lib.ITilePlaceListener, dev.restjack.draconicascension.team.Owned {
    /** The removed charge slot (#117): kept in the saved inventory only, so items an old save had in it are not lost. */
    public static final int OLD_CHARGE_SLOT = 4;
    /** Client to server packets: set the mode; switch one Out side (#117). */
    public static final int PKT_MODE = 40, PKT_FACE = 41;

    private final int tier;
    /** Creative Compact Generator (#181): the buffer stays full with no fuel. */
    private final boolean creative;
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
    /**
     * Out sides (#117), one bit per Direction index, all on by default. Saved in "cg" with the other settings (and on
     * the item), so an old generator, which has no "faces", loads with every side on as before.
     */
    public final ManagedByte faces = register(new ManagedByte("faces", (byte) ALL_FACES, DataFlags.SYNC_TILE));

    private double burnBuffer, makeBuffer;
    /** #462: ticks in a row with nothing made (not saved); a full buffer turns the lit look off after {@link #OFF_AFTER}. */
    private int idleTicks;
    /** #488: read the redstone signal once since loading ({@link dev.restjack.draconicascension.ui.SignalRecheck}). */
    private boolean signalRead;
    static final int OFF_AFTER = 10;
    private int lastComparator = -1;

    public CompactGeneratorTile(BlockPos pos, BlockState state) {
        super(CompactGenerators.TILE.get(), pos, state);
        tier = state.getBlock() instanceof CompactGeneratorBlock b ? b.tier : DRAKE;
        creative = state.getBlock() instanceof CompactGeneratorBlock b && b.creative;
        Tuning u = tuning();
        opStorage = new OPStorage(this, u.buffer()[tier], 0, maxExtract(u, tier));
        tank = new Tank(Math.max(1, u.tankMb()[tier]));
        capManager.setInternalManaged("slots", net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, items).saveTile();
        items.setStackValidator(this::canHold);
        items.setContentsChangeListener(slot -> setChanged());
        automation = items.view(this::canInsert, this::canExtract);
        dev.restjack.draconicascension.GameTickIO.install(opStorage); // #587: measured by game tick, so a Chrono speed-up shows
    }

    public int tier() {
        return tier;
    }

    /** Creative Compact Generator (#181): endless output, burns nothing. */
    public boolean creative() {
        return creative;
    }

    public Tuning tuning() {
        return GeneratorConfig.tuning();
    }

    public int modeIndex() {
        return clamp(mode.get(), 0, 4);
    }

    // ------------------------------------------------------------------ items

    /** Fuel slots take anything that burns, and on the fluid tiers a bucket of fuel fluid. The old charge slot takes nothing. */
    private boolean canHold(int slot, ItemStack stack) {
        if (slot >= FUEL_SLOTS) return false;
        return burnTime(stack) > 0 || burnsFluid(tier) && fluidValue(stack) > 0;
    }

    /** Hoppers and pipes: fuel (and fuel buckets on the fluid tiers) into the fuel slots. */
    private boolean canInsert(int slot, ItemStack stack) {
        return canHold(slot, stack);
    }

    /** Out: anything that is not fuel (a lava bucket's empty, a burnt-out remainder), and whatever is left in the old charge slot. */
    private boolean canExtract(int slot, ItemStack stack) {
        if (slot >= FUEL_SLOTS) return true;
        return !canHold(slot, stack);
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

    /** A fuel bucket whose fluid the tank takes (same fluid, or an empty tank); it waits to be poured, not burnt as an item. */
    private boolean pourable(ItemStack stack) {
        if (!burnsFluid(tier) || fluidValue(stack) <= 0) return false;
        Fluid now = tankFluid();
        return now == Fluids.EMPTY || now == FluidUtil.getFirstStackContained(stack).getFluid();
    }

    /** Fluid tiers: fuel buckets in the fuel slots are poured into the tank; the empty bucket stays in the slot. */
    private void pourBuckets() {
        for (int i = 0; i < FUEL_SLOTS; i++) {
            ItemStack in = items.getStackInSlot(i);
            if (!pourable(in)) continue;
            FluidStack fs = FluidUtil.getFirstStackContained(in);
            if (tank.capacity() - tankAmountNow() < fs.getAmount()) return;
            ItemStack empty = new ItemStack(Items.BUCKET);
            if (in.getCount() == 1) items.setStackInSlot(i, empty);
            else { // a stack of buckets (other mods): the empty needs a free fuel slot
                int free = emptyFuelSlot();
                if (free < 0) continue;
                items.setStackInSlot(free, empty);
                items.setStackInSlot(i, in.copyWithCount(in.getCount() - 1));
            }
            setTank(fs.getFluid(), tankAmountNow() + fs.getAmount());
        }
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        items.loadPending();
        super.tick();
        if (!(level instanceof ServerLevel)) return;
        signalRead = dev.restjack.draconicascension.ui.SignalRecheck.tick(this, signalRead); // #488
        Tuning u = tuning();
        if (opStorage.getMaxOPStored() != u.buffer()[tier]) opStorage.setCapacity(Math.max(u.buffer()[tier], opStorage.getOPStored()));
        long ext = maxExtract(u, tier);
        if (opStorage.maxExtract() != ext) opStorage.setMaxExtract(ext);
        if (burnsFluid(tier) && tank.capacity() != u.tankMb()[tier]) tank.setCapacity(Math.max(u.tankMb()[tier], tankAmountNow()));

        if (!items.getStackInSlot(OLD_CHARGE_SLOT).isEmpty()) retireChargeSlot();
        opStorage.modifyEnergyStored(-pushToFaces());
        if (burnsFluid(tier) && onInterval(5)) pourBuckets();

        int m = modeIndex();
        long stored = opStorage.getOPStored(), cap = opStorage.getMaxOPStored();
        boolean run = GeneratorConfig.enabled() && isTileEnabled() && stored < cap;
        double make = run ? production(u, tier, m, stored, cap) : 0;
        if (creative) { // #181: tops the buffer up every tick, burns no fuel
            make = run ? cap - stored : 0;
            opStorage.modifyEnergyStored((long) make);
        } else if (make > 0) {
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
        // #462: at a full buffer with a consumer that draws now and then, it made OP every few ticks and the lit look
        // (a block state change, light and a block update) flipped each time; it now stays lit through short full spells
        idleTicks = make > 0 ? 0 : idleTicks + 1;
        setActive(make > 0 || active.get() && stored >= cap && idleTicks < OFF_AFTER);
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

    /** OP pushed this tick into the blocks on the Out sides (#117), each up to the tier's push limit. */
    private long pushToFaces() {
        int mask = faces.get();
        long avail = opStorage.getOPStored(), sent = 0;
        if (mask == 0 || avail <= 0) return 0;
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
            if (!faceOn(mask, d.get3DDataValue())) continue;
            if (sent >= avail) break;
            sent += sendEnergyTo(Math.min(opStorage.maxExtract(), avail - sent), d);
        }
        return sent;
    }

    /**
     * #117: the charge slot is gone. What an old save had in it moves into the fuel slots when it is fuel and fits; the
     * rest drops on the block (Migrations, #145). Nothing is lost.
     */
    public void retireChargeSlot() {
        if (!(level instanceof ServerLevel)) return;
        ItemStack old = items.getStackInSlot(OLD_CHARGE_SLOT).copy();
        items.setStackInSlot(OLD_CHARGE_SLOT, ItemStack.EMPTY);
        dev.restjack.draconicascension.LoadMigrations.moveOrDrop(level, worldPosition, List.of(old), this::intoFuelSlots);
        setChanged();
    }

    /** Puts as much of {@code stack} as fits into the fuel slots (only fuel goes in); returns the rest. */
    public ItemStack intoFuelSlots(ItemStack stack) {
        ItemStack rest = stack.copy();
        for (int i = 0; i < FUEL_SLOTS && !rest.isEmpty(); i++) {
            if (!canHold(i, rest)) continue;
            ItemStack here = items.getStackInSlot(i);
            int room = Math.min(rest.getMaxStackSize(), items.getSlotLimit(i));
            if (here.isEmpty()) {
                int n = Math.min(room, rest.getCount());
                items.setStackInSlot(i, rest.copyWithCount(n));
                rest.shrink(n);
            } else if (ItemStack.isSameItemSameComponents(here, rest) && here.getCount() < room) {
                int n = Math.min(room - here.getCount(), rest.getCount());
                items.setStackInSlot(i, here.copyWithCount(here.getCount() + n));
                rest.shrink(n);
            }
        }
        return rest;
    }

    /** Takes fuel until at least {@code burnTicks} are on hand, or there is no more: the tank first, then the fuel slots. */
    private void refuel(double burnTicks) {
        if (burnsFluid(tier)) {
            int per = burnPerMb(tankFluid());
            int mb = per <= 0 ? 0 : Math.min(tankAmountNow(), Math.max(1, mbFor(burnTicks - fuelLeft.get(), per)));
            if (mb > 0) {
                setTank(tankFluid(), tankAmountNow() - mb);
                fuelLeft.add((long) mb * per);
                fuelSize.set(Math.max(1, (long) mb * per));
            }
        }
        for (int i = 0; i < FUEL_SLOTS && fuelLeft.get() < burnTicks; i++) {
            ItemStack stack = items.getStackInSlot(i);
            int bt = burnTime(stack);
            if (bt <= 0 || pourable(stack)) continue; // a fuel bucket the tank takes is poured, not burnt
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
        }
        for (int i = 0; i < FUEL_SLOTS; i++) {
            ItemStack s = items.getStackInSlot(i);
            int each = burnTime(s);
            if (burnsFluid(tier) && fluidValue(s) > 0) each = Math.max(each, fluidValue(s) * FluidUtil.getFirstStackContained(s).getAmount());
            total += (double) each * s.getCount();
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
            Feedback.bar(sp, Feedback.Kind.INFO, "msg.draconicascension.compact_generator.tank", NumberFormat.shortNum(tankAmountNow()),
                    NumberFormat.shortNum(tank.capacity()));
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
        } else if (id == PKT_FACE) {
            int f = data.readByte();
            if (!mayEdit(client)) {
                Feedback.bar(client, dev.restjack.draconicascension.team.TeamAccess.blocked(owner.name()));
                return;
            }
            faces.set((byte) toggleFace(faces.get(), f));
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

    /** #460: a computer sets the redstone control ({@link dev.restjack.draconicascension.compat.ComputerAccess}): null when set, else why not. */
    public @Nullable String computerRedstone(String mode) {
        return dev.restjack.draconicascension.compat.ComputerAccess.setRedstone(owner.get(), mode, c -> {
            setRSMode(com.brandon3055.brandonscore.lib.IRSSwitchable.RSMode.values()[c]);
            setChanged();
        });
    }

    /** Broken: fuel and buckets drop (energy, settings, Out sides and tank stay on the item). */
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
        list.add(Component.translatable("hud.draconicascension.compact_generator.rate", NumberFormat.shortNum(rate.get())).withStyle(ChatFormatting.GOLD));
    }

    // ------------------------------------------------------------------ save + item

    private CompoundTag settings() {
        CompoundTag t = new CompoundTag();
        t.putLong("e", opStorage.getOPStored());
        t.putByte("mode", (byte) mode.get());
        t.putInt("rs", getRSMode().index);
        if (faces.get() != ALL_FACES) t.putByte("faces", (byte) faces.get());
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
        // Brandon's Core's RSMode index is the shared redstone code (#98): 0 always on, 1 with, 2 without, 3 always off
        if (t.contains("rs")) setRSMode(RSMode.values()[RedstoneControl.STANDARD.load(t.getIntOr("rs", 0))]);
        // #117: no "faces" = saved before the sides picker (or all on): every side Out, as old generators pushed
        faces.set((byte) loadFaces(t.getByteOr("faces", (byte) ALL_FACES)));
        if (burnsFluid(tier)) {
            Identifier id = Identifier.tryParse(t.getStringOr("fluid", ""));
            Fluid f = id == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.getValue(id);
            int mb = t.getIntOr("mb", 0);
            if (mb > tank.capacity()) tank.setCapacity(mb);
            setTank(f, mb);
        }
    }

    private boolean isDefault() {
        return opStorage.getOPStored() <= 0 && mode.get() == NORMAL && getRSMode() == RSMode.ALWAYS_ACTIVE && tankAmountNow() <= 0
                && faces.get() == ALL_FACES;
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
