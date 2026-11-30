package dev.restjack.draconicascension.pedestal;

import com.brandon3055.brandonscore.blocks.TileBCore;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import dev.restjack.draconicascension.tablet.TabletPortals;

/**
 * Which pedestal and which open portal a portal cell belongs to. Once a second (server) the cell checks that its
 * pedestal is loaded and still has that portal open; if not (restart, pedestal broken or unloaded) it removes itself.
 * Job 07: a cell can also belong to a tablet portal ({@code kind} 1), which {@link TabletPortals} keeps instead of a
 * pedestal. Cells saved before job 07 load as kind 0.
 */
public class PedestalPortalTile extends TileBCore {
    private BlockPos controller = BlockPos.ZERO;
    private int portal;
    private int check;
    /** 0 = a pedestal's portal, 1 = a tablet portal (job 07). */
    private byte kind;
    public static final byte PEDESTAL = 0, TABLET = 1;

    public PedestalPortalTile(BlockPos pos, BlockState state) {
        super(Pedestals.PORTAL_TILE.get(), pos, state);
    }

    void link(BlockPos controller, int portal) {
        this.controller = controller;
        this.portal = portal;
        this.kind = PEDESTAL;
        setChanged();
    }

    /** A tablet portal's cell: {@code portal} is the tablet portal's id in {@link TabletPortals}. */
    public void linkTablet(int portal) {
        this.controller = BlockPos.ZERO;
        this.portal = portal;
        this.kind = TABLET;
        setChanged();
    }

    public BlockPos controller() {
        return controller;
    }

    private PedestalTile pedestal() {
        if (level == null || !level.isLoaded(controller)) return null;
        return level.getBlockEntity(controller) instanceof PedestalTile t ? t : null;
    }

    void entered(Entity entity) {
        if (kind == TABLET) {
            TabletPortals.entered(entity, portal);
            return;
        }
        PedestalTile t = pedestal();
        if (t != null) t.entered(entity, portal);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide() || ++check < 20) return;
        check = 0;
        if (kind == TABLET) {
            if (!TabletPortals.holds(portal, worldPosition)) level.removeBlock(worldPosition, false);
            return;
        }
        PedestalTile t = pedestal();
        if (t == null || !t.holds(portal, worldPosition)) level.removeBlock(worldPosition, false);
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.putLong("ctrl", controller.asLong());
        tag.putInt("portal", portal);
        tag.putByte("kind", kind);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        controller = BlockPos.of(tag.getLongOr("ctrl", 0L));
        portal = tag.getIntOr("portal", 0);
        kind = tag.getByteOr("kind", PEDESTAL);
    }
}
