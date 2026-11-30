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
    /** Job 08 (synced): the point this cell leads to, its owner (pedestal or tablet), and the cell's slice of the picture. */
    private String pic = "", owner = "";
    private byte col, row, w = 1, h = 1, look;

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

    /**
     * Job 08: which point's picture this cell shows and which slice of it. {@code point} null (Back, a return portal):
     * no picture. Sent to clients at once.
     */
    public void picture(java.util.UUID owner, java.util.UUID point, int[] cell, int look) {
        this.pic = point == null ? "" : point.toString();
        this.owner = owner == null ? "" : owner.toString();
        this.col = (byte) cell[0];
        this.row = (byte) cell[1];
        this.w = (byte) cell[2];
        this.h = (byte) cell[3];
        this.look = (byte) look;
        setChanged();
        if (level != null && !level.isClientSide()) updateBlock();
    }

    public String pictureId() { return pic; }
    public String pictureOwner() { return owner; }
    public int pictureCol() { return col; }
    public int pictureRow() { return row; }
    public int pictureW() { return w; }
    public int pictureH() { return h; }
    public int pictureLook() { return look; }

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
        tag.putString("pic", pic);
        tag.putString("powner", owner);
        tag.putByteArray("pcell", new byte[]{col, row, w, h, look});
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        controller = BlockPos.of(tag.getLongOr("ctrl", 0L));
        portal = tag.getIntOr("portal", 0);
        kind = tag.getByteOr("kind", PEDESTAL);
        pic = tag.getStringOr("pic", "");
        owner = tag.getStringOr("powner", "");
        byte[] c = tag.getByteArray("pcell").orElse(new byte[0]);
        if (c.length == 5) {
            col = c[0];
            row = c[1];
            w = c[2];
            h = c[3];
            look = c[4];
        }
    }
}
