package dev.restjack.draconicascension.chaoscrop;

import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.datamanager.DataFlags;
import com.brandon3055.brandonscore.lib.datamanager.ManagedLong;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

import static dev.restjack.draconicascension.chaoscrop.CropLogic.*;

/**
 * Chaos Crux. Grows the Chaos crop two blocks above it on its own timer, once per game tick (a second tick in the same
 * game tick, from Time in a Bottle or a block entity accelerator, does nothing): each growing tick costs
 * {@code opPerTick} from the buffer and adds {@link CropLogic#SCALE} progress; the crop's age follows the progress, and
 * at full age it is ready. When the crop is harvested (age drops while the timer says ready) the harvest is taken off
 * and the rest carries on. Growth the crux did not make (age higher than the timer says) is put back. No power: the
 * timer waits, progress is kept, a dull red particle every 2 s.
 */
public class ChaosCruxTile extends TileBCore {
    public final OPStorage opStorage;
    /** Scaled ticks grown into this harvest. */
    public final ManagedLong progress = register(new ManagedLong("progress", 0L, DataFlags.SAVE_NBT));
    /** What it did last tick (server side only: Jade asks the server). */
    public int status = NO_CROP;

    private long lastTick = Long.MIN_VALUE;
    private int lastComparator = -1;
    /** #266: game time it last had power for a tick (light hold; not saved). */
    private long lastPowered = Long.MIN_VALUE;

    public ChaosCruxTile(BlockPos pos, BlockState state) {
        super(ChaosCrop.CRUX_TILE.get(), pos, state);
        long cap = CropConfig.tuning().cruxBuffer();
        opStorage = new OPStorage(this, cap, cap, 0);
        opStorage.setReceiveOnly();
        installIOTracker(opStorage);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl)) return;
        long now = sl.getGameTime();
        if (now == lastTick) return; // sped up: only one growth step per game tick
        lastTick = now;

        Tuning u = CropConfig.tuning();
        if (opStorage.getMaxOPStored() != u.cruxBuffer()) opStorage.setCapacity(Math.max(u.cruxBuffer(), opStorage.getOPStored())).setMaxReceive(u.cruxBuffer());
        long cycle = cycleScaled(u);
        int st = grow(sl, u, cycle);
        status = st;

        if (now % 10 == 0) {
            boolean p = hasPower(opStorage.getOPStored(), u.opPerTick());
            if (p) lastPowered = now;
            setPowered(lightOn(p, now, lastPowered));
            int c = comparator();
            if (c != lastComparator) {
                lastComparator = c;
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
        }
        if (st == STARVED && Math.floorMod(now + worldPosition.hashCode(), 40) == 0) starvedParticle(sl, worldPosition);
    }

    private int grow(ServerLevel sl, Tuning u, long cycle) {
        BlockPos cropPos = worldPosition.above(2);
        BlockState crop = sl.getBlockState(cropPos);
        if (!ChaosCrop.isCrop(crop) || !(crop.getBlock() instanceof CropBlock cb)) return NO_CROP;
        if (!CropConfig.enabled()) return DISABLED;
        int age = cb.getAge(crop), max = cb.getMaxAge();
        long p = progress.get();
        if (age < max && ready(p, cycle)) { // harvested (or broken and planted again): take the harvest off
            p = afterHarvest(p, cycle);
            progress.set(p);
        }
        int want = Math.min(max, stage(p, cycle));
        if (age > want) setAge(sl, cropPos, cb, want); // growth we didn't make
        if (want >= max) return READY;
        if (!hasPower(opStorage.getOPStored(), u.opPerTick())) return STARVED;
        opStorage.modifyEnergyStored(-u.opPerTick());
        p += SCALE;
        progress.set(p);
        int next = Math.min(max, stage(p, cycle));
        if (next != Math.min(age, want)) setAge(sl, cropPos, cb, next);
        return next >= max ? READY : GROWING;
    }

    private static void setAge(ServerLevel sl, BlockPos pos, CropBlock cb, int age) {
        sl.setBlock(pos, cb.getStateForAge(age), Block.UPDATE_CLIENTS);
    }

    private void setPowered(boolean on) {
        BlockState s = getBlockState();
        if (s.hasProperty(ChaosCruxBlock.POWERED) && s.getValue(ChaosCruxBlock.POWERED) != on)
            level.setBlockAndUpdate(worldPosition, s.setValue(ChaosCruxBlock.POWERED, on));
    }

    /** Dull red dust above a block that has a crop to grow but no power. */
    static void starvedParticle(ServerLevel sl, BlockPos pos) {
        sl.sendParticles(new DustParticleOptions(0x5A1010, 1.2F), pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 3, 0.25, 0.1, 0.25, 0);
    }

    public int comparator() {
        return CropLogic.comparator(opStorage.getOPStored(), opStorage.getMaxOPStored());
    }

    /** Growing ticks to the next harvest (Jade). */
    public long ticksToHarvest() {
        return ticksLeft(progress.get(), cycleScaled(CropConfig.tuning()));
    }

    public int percent() {
        return CropLogic.percent(progress.get(), cycleScaled(CropConfig.tuning()));
    }

    // ------------------------------------------------------------------ save

    @Override
    public boolean saveToItem() {
        return false; // the loot table copies our own component instead (collectImplicitComponents)
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        ChaosCrop.saveOp(components, opStorage.getOPStored());
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        long e = ChaosCrop.savedOp(components);
        if (e > 0) ChaosCrop.setOp(opStorage, e);
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.putLong("da_op", opStorage.getOPStored());
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        ChaosCrop.setOp(opStorage, tag.getLongOr("da_op", 0L));
    }
}
