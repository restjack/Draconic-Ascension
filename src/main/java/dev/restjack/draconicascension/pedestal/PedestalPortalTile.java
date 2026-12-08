package dev.restjack.draconicascension.pedestal;

import com.brandon3055.brandonscore.blocks.TileBCore;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import dev.restjack.draconicascension.tablet.TabletPortals;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * Which pedestal and which open portal a portal cell belongs to. Once a second (server) the cell checks that its
 * pedestal is loaded and still has that portal open; if not (restart, pedestal broken or unloaded) it removes itself.
 * Job 07: a cell can also belong to a tablet portal ({@code kind} 1), which {@link TabletPortals} keeps instead of a
 * pedestal. Cells saved before job 07 load as kind 0.
 * <p>
 * Job 14: the cell has an empty model. One lead cell per portal (bottom row, under the pane's centre) carries the
 * pane's geometry and picture and {@code PortalPaneRenderer} draws the whole pane from it; the other cells only trigger.
 */
public class PedestalPortalTile extends TileBCore {
    private BlockPos controller = BlockPos.ZERO;
    private int portal;
    private int check;
    /** 0 = a pedestal's portal, 1 = a tablet portal (job 07). */
    private byte kind;
    public static final byte PEDESTAL = 0, TABLET = 1;
    /** Job 08 (synced, lead cell only): the point the portal leads to and its owner (pedestal or tablet). */
    private String pic = "", owner = "";
    /**
     * Job 14 (synced): the lead cell draws the whole pane. Yaw (see {@link PortalPane}), the pane centre's offset from
     * this cell's centre, its width in px, its rows, the tier colour, and the server game time it rose, opened and
     * started to close (0 = not yet).
     */
    private boolean lead;
    private float yaw, dx, dz;
    private int widthPx, rows, tier;
    private long born, opened, closing;
    /** Client: the render box, cached from the synced geometry. */
    @Nullable private AABB box;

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
     * Makes this cell the portal's lead (job 14): it draws {@code pane} (world coordinates) and shows {@code point}'s
     * picture ({@code point} null: Back or a return portal, no picture). Sent to clients at once.
     */
    public void makeLead(PortalPane pane, int tier, @Nullable java.util.UUID owner, @Nullable java.util.UUID point, long now) {
        this.lead = true;
        this.yaw = (float) pane.yaw();
        this.dx = (float) (pane.cx() - (worldPosition.getX() + 0.5));
        this.dz = (float) (pane.cz() - (worldPosition.getZ() + 0.5));
        this.widthPx = pane.widthPx();
        this.rows = pane.rows();
        this.tier = tier;
        this.born = now;
        this.opened = 0;
        this.closing = 0;
        this.pic = point == null ? "" : point.toString();
        this.owner = owner == null ? "" : owner.toString();
        sync();
    }

    /** The lead's portal opened (server game time). */
    public void opened(long now) {
        if (!lead) return;
        opened = now;
        // #140: a soft rift charge as the portal opens (vanilla, like the Rift Vault's remote shimmer)
        if (level != null && !level.isClientSide())
            level.playSound(null, worldPosition, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 0.6F, 0.8F);
        sync();
    }

    /** The lead's portal started to sink (server game time). */
    public void closing(long now) {
        if (!lead || closing != 0) return;
        closing = now;
        if (level != null && !level.isClientSide()) // #140: and a soft fade as it sinks
            level.playSound(null, worldPosition, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 0.5F, 0.8F);
        sync();
    }

    private void sync() {
        box = null;
        setChanged();
        if (level != null && !level.isClientSide()) updateBlock();
    }

    public String pictureId() { return pic; }
    public String pictureOwner() { return owner; }
    public boolean lead() { return lead; }
    public float yaw() { return yaw; }
    public float dx() { return dx; }
    public float dz() { return dz; }
    public int widthPx() { return widthPx; }
    public int rows() { return Math.max(1, rows); }
    public int tier() { return tier; }
    public long born() { return born; }
    public long openedAt() { return opened; }
    public long closingAt() { return closing; }

    /** The lead's pane in world coordinates. */
    public PortalPane pane() {
        return new PortalPane(worldPosition.getX() + 0.5 + dx, worldPosition.getZ() + 0.5 + dz, yaw, widthPx, rows());
    }

    /** The whole turned pane with its rim, from the floor to the top of the rim (cached). */
    public AABB renderBox() {
        if (box == null) {
            double[] b = pane().box(PortalPane.RIM_DEPTH);
            int y = worldPosition.getY();
            box = new AABB(b[0], y, b[1], b[2], y + rows() + 2 / 16.0, b[3]);
        }
        return box;
    }

    public BlockPos controller() {
        return controller;
    }

    private PedestalTile pedestal() {
        if (level == null || !level.isLoaded(controller)) return null;
        return level.getBlockEntity(controller) instanceof PedestalTile t ? t : null;
    }

    /** Through the gate (job 14): the pedestal or tablet checks the entity against the pane first. */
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
        if (!lead) return;
        tag.putString("pic", pic);
        tag.putString("powner", owner);
        CompoundTag l = new CompoundTag();
        l.putFloat("yaw", yaw);
        l.putFloat("dx", dx);
        l.putFloat("dz", dz);
        l.putInt("w", widthPx);
        l.putInt("rows", rows);
        l.putInt("tier", tier);
        l.putLong("born", born);
        l.putLong("opened", opened);
        l.putLong("closing", closing);
        tag.put("lead", l);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        controller = BlockPos.of(tag.getLongOr("ctrl", 0L));
        portal = tag.getIntOr("portal", 0);
        kind = tag.getByteOr("kind", PEDESTAL);
        pic = tag.getStringOr("pic", "");
        owner = tag.getStringOr("powner", "");
        CompoundTag l = tag.getCompound("lead").orElse(null);
        lead = l != null;
        if (l != null) {
            yaw = l.getFloatOr("yaw", 0F);
            dx = l.getFloatOr("dx", 0F);
            dz = l.getFloatOr("dz", 0F);
            widthPx = l.getIntOr("w", 14);
            rows = l.getIntOr("rows", 3);
            tier = l.getIntOr("tier", 0);
            born = l.getLongOr("born", 0L);
            opened = l.getLongOr("opened", 0L);
            closing = l.getLongOr("closing", 0L);
        }
        box = null;
    }
}
