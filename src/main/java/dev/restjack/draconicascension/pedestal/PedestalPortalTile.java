package dev.restjack.draconicascension.pedestal;

import com.brandon3055.brandonscore.blocks.TileBCore;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Which pedestal and which open portal a portal cell belongs to. Once a second (server) the cell checks that its
 * pedestal is loaded and still has that portal open; if not (restart, pedestal broken or unloaded) it removes itself.
 */
public class PedestalPortalTile extends TileBCore {
    private BlockPos controller = BlockPos.ZERO;
    private int portal;
    private int check;

    public PedestalPortalTile(BlockPos pos, BlockState state) {
        super(Pedestals.PORTAL_TILE.get(), pos, state);
    }

    void link(BlockPos controller, int portal) {
        this.controller = controller;
        this.portal = portal;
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
        PedestalTile t = pedestal();
        if (t != null) t.entered(entity, portal);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide() || ++check < 20) return;
        check = 0;
        PedestalTile t = pedestal();
        if (t == null || !t.holds(portal, worldPosition)) level.removeBlock(worldPosition, false);
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.putLong("ctrl", controller.asLong());
        tag.putInt("portal", portal);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        controller = BlockPos.of(tag.getLongOr("ctrl", 0L));
        portal = tag.getIntOr("portal", 0);
    }
}
