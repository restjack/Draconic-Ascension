package dev.restjack.draconicascension.chaoscrop;

import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Chaos Planter Feeder (shown name, #119; id and saved data {@code chaos_feeder}): placed next to an AgriTech planter, it pays {@code opPerTick} for each tick the planter grows Chaos
 * Seeds; without it (or without power) the planter's Chaos Seeds don't grow. Other crops in the planter don't use it.
 * <p>
 * It claims one planter next to it: the one it already has, else the first free one in the order down, up, north,
 * south, west, east (a planter between two feeders uses the one that claimed it first). The paying itself happens in
 * {@code agritech.PlanterHooks}, once per game tick at most.
 */
public class ChaosFeederTile extends TileBCore {
    public final OPStorage opStorage;
    /** Direction of the claimed planter, -1 = none. */
    private int claim = -1;
    private long lastDraw = Long.MIN_VALUE;
    /** Game time the planter last wanted power for Chaos Seeds, and last got it (Jade, particles). */
    public long lastAsk = Long.MIN_VALUE, lastFed = Long.MIN_VALUE;
    private int lastComparator = -1;
    /** #266: game time it last had power for a tick (light hold; not saved). */
    private long lastPowered = Long.MIN_VALUE;

    public ChaosFeederTile(BlockPos pos, BlockState state) {
        super(ChaosCrop.FEEDER_TILE.get(), pos, state);
        long cap = CropConfig.tuning().feederBuffer();
        opStorage = new OPStorage(this, cap, cap, 0);
        opStorage.setReceiveOnly();
        installIOTracker(opStorage);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl)) return;
        long now = sl.getGameTime();
        CropLogic.Tuning u = CropConfig.tuning();
        if (opStorage.getMaxOPStored() != u.feederBuffer()) opStorage.setCapacity(Math.max(u.feederBuffer(), opStorage.getOPStored())).setMaxReceive(u.feederBuffer());
        if (Math.floorMod(now + worldPosition.hashCode(), 20) == 0) updateClaim();
        if (now % 10 == 0) {
            boolean p = CropLogic.hasPower(opStorage.getOPStored(), u.opPerTick());
            if (p) lastPowered = now;
            setPowered(CropLogic.lightOn(p, now, lastPowered));
            int c = comparator();
            if (c != lastComparator) {
                lastComparator = c;
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
        }
        if (starved(now) && Math.floorMod(now + worldPosition.hashCode(), 40) == 0) ChaosCruxTile.starvedParticle(sl, worldPosition);
    }

    // ------------------------------------------------------------------ claim

    /** The planter this feeder feeds, or null. */
    public @Nullable BlockPos claimed() {
        return claim < 0 ? null : worldPosition.relative(Direction.from3DDataValue(claim));
    }

    public @Nullable Direction claimedSide() {
        return claim < 0 ? null : Direction.from3DDataValue(claim);
    }

    private void updateClaim() {
        BlockPos mine = claimed();
        if (mine != null && ChaosCrop.isPlanter(level.getBlockEntity(mine))) return;
        int was = claim;
        claim = -1;
        for (Direction d : Direction.values()) { // DOWN, UP, NORTH, SOUTH, WEST, EAST
            BlockPos p = worldPosition.relative(d);
            if (ChaosCrop.isPlanter(level.getBlockEntity(p)) && feederOf(level, p) == null) {
                claim = d.get3DDataValue();
                break;
            }
        }
        if (claim != was) setChanged();
    }

    /** The feeder that claimed the planter at {@code planter}, or null. */
    public static @Nullable ChaosFeederTile feederOf(Level level, BlockPos planter) {
        for (Direction d : Direction.values()) {
            if (level.getBlockEntity(planter.relative(d)) instanceof ChaosFeederTile f && planter.equals(f.claimed())) return f;
        }
        return null;
    }

    // ------------------------------------------------------------------ power

    /** Pays one growing tick: true if it had the OP and has not paid yet this game tick. */
    public boolean draw(long now, long op) {
        lastAsk = now;
        if (now == lastDraw || !CropLogic.hasPower(opStorage.getOPStored(), op)) return false;
        if (op > 0) opStorage.modifyEnergyStored(-op);
        lastDraw = now;
        lastFed = now;
        return true;
    }

    /** Its planter wants to grow Chaos Seeds but it can't pay. */
    public boolean starved(long now) {
        return now - lastAsk <= 40 && now - lastFed > 40;
    }

    public boolean feeding(long now) {
        return now - lastFed <= 40;
    }

    private void setPowered(boolean on) {
        BlockState s = getBlockState();
        if (s.hasProperty(ChaosCruxBlock.POWERED) && s.getValue(ChaosCruxBlock.POWERED) != on)
            level.setBlockAndUpdate(worldPosition, s.setValue(ChaosCruxBlock.POWERED, on));
    }

    public int comparator() {
        return CropLogic.comparator(opStorage.getOPStored(), opStorage.getMaxOPStored());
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
        tag.putInt("da_claim", claim);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        ChaosCrop.setOp(opStorage, tag.getLongOr("da_op", 0L));
        int c = tag.getIntOr("da_claim", -1);
        claim = c >= 0 && c < 6 ? c : -1;
    }
}
