package dev.restjack.draconicascension.laserdrill.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.laserdrill.LaserDrillItem;
import dev.restjack.draconicascension.laserdrill.LaserDrillNet;
import dev.restjack.draconicascension.laserdrill.LaserRestoreArea;
import dev.restjack.draconicascension.ui.ScreenClock;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * #437 part 2 (437b): the Restore hole highlight. While the local player holds a Laser Drill with the Restore module on,
 * the server sends the spots the drill would fill where it aims ({@link LaserDrillNet.Holes}, every half second); they
 * glow faintly: the outer faces of the missing volume, see-through, depth tested, so the hole reads as a soft ghost of
 * the ground that was there. A spot that is no longer empty (just filled) stops showing at once; the whole set goes
 * when the drill leaves the hand, after {@link #STALE} ticks without news, on another dimension or on logout. Client only.
 * #486: nothing glows in Area mode (a use marks box corners there; {@link RestoreAreaMarks} draws the box).
 * <p>
 * Cost: at most {@code LaserDrillRestore.HOLE_MAX} spots, only their outer faces (24 vertices a lone spot), one batch
 * a frame; nothing while the list is empty.
 */
public final class RestoreHoleMarks {
    private RestoreHoleMarks() {}

    /** Ticks after the last packet before the highlight goes (the server sends every 10 while it has spots). */
    static final int STALE = 30;
    /** The glow: a pale green, faint. */
    static final int RGB = 0x7CE07C, ALPHA = 0x38;

    private static final LongOpenHashSet SPOTS = new LongOpenHashSet();
    private static String dim = "";
    private static long at;

    private static long now() {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : ScreenClock.ticks(level.getGameTime());
    }

    /** The server's list arrived: it replaces the last one (empty clears it). */
    static void receive(LaserDrillNet.Holes holes) {
        var level = Minecraft.getInstance().level;
        SPOTS.clear();
        if (level == null) return;
        for (long l : holes.spots()) SPOTS.add(l);
        dim = level.dimension().identifier().toString();
        at = now();
    }

    static void clear() {
        SPOTS.clear();
    }

    /** Still empty, as the drill needs it (air, or a fluid that is not a source). */
    private static boolean open(BlockState s) {
        return s.isAir() || s.getBlock() instanceof LiquidBlock && !s.getFluidState().isSource();
    }

    static void render(RenderLevelStageEvent.AfterTranslucentParticles event) {
        if (SPOTS.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !mc.level.dimension().identifier().toString().equals(dim) || now() - at > STALE
                || !(mc.player.getMainHandItem().getItem() instanceof LaserDrillItem || mc.player.getOffhandItem().getItem() instanceof LaserDrillItem)) {
            SPOTS.clear();
            return;
        }
        // #486: Area mode marks box corners, not the hand grid: its box outline is the only mark (the server sends none)
        ItemStack held = mc.player.getMainHandItem().getItem() instanceof LaserDrillItem ? mc.player.getMainHandItem() : mc.player.getOffhandItem();
        if (LaserRestoreArea.on(held)) {
            SPOTS.clear();
            return;
        }
        PoseStack pose = event.getPoseStack();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        MultiBufferSource.BufferSource source = mc.renderBuffers().bufferSource();
        VertexConsumer vc = source.getBuffer(RenderTypes.debugQuads());
        int argb = ALPHA << 24 | RGB;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        PoseStack.Pose p = pose.last();
        for (long l : SPOTS) {
            q.set(BlockPos.getX(l), BlockPos.getY(l), BlockPos.getZ(l));
            if (!open(mc.level.getBlockState(q))) continue; // filled since
            float x = (float) (q.getX() - cam.x), y = (float) (q.getY() - cam.y), z = (float) (q.getZ() - cam.z);
            for (Direction d : Direction.values()) {
                if (SPOTS.contains(BlockPos.offset(l, d))) continue; // inside the hole: only its outer faces glow
                face(vc, p, x, y, z, d, argb);
            }
        }
        source.endBatch(RenderTypes.debugQuads());
    }

    /** One face of the unit box at (x, y, z), pulled in a little so it never fights the ground beside it. */
    private static void face(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, Direction d, int c) {
        float a = 0.01F, b = 0.99F;
        float x0 = x + a, x1 = x + b, y0 = y + a, y1 = y + b, z0 = z + a, z1 = z + b;
        switch (d) {
            case DOWN -> quad(vc, p, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, c);
            case UP -> quad(vc, p, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, c);
            case NORTH -> quad(vc, p, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, c);
            case SOUTH -> quad(vc, p, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, c);
            case WEST -> quad(vc, p, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, c);
            case EAST -> quad(vc, p, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, c);
        }
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose p, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
                             float dx, float dy, float dz, int c) {
        vc.addVertex(p, ax, ay, az).setColor(c);
        vc.addVertex(p, bx, by, bz).setColor(c);
        vc.addVertex(p, cx, cy, cz).setColor(c);
        vc.addVertex(p, dx, dy, dz).setColor(c);
    }
}
