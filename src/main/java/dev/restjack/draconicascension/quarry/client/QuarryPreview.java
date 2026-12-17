package dev.restjack.draconicascension.quarry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.quarry.QuarryMath;
import dev.restjack.draconicascension.quarry.QuarryTile;
import dev.restjack.draconicascension.ui.BoxOutline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

/**
 * #511 part 2: the Crystal Quarry's preview in the world. The Preview toggle on the controller's screen shows the area its
 * setup would mine (the plan's outline, {@link QuarryMath.Plan#bounds}): lines in the tier's colour ({@link BoxOutline}),
 * red when the setup is refused (over the cap or the tier's box), and faint see-through faces so the box reads through
 * the ground. One quarry at a time; it stays after the screen closes, and goes when toggled off, when the controller is
 * gone, in another dimension, more than {@value #FAR} blocks away, or on logout. Client only, nothing sent.
 * <p>
 * #536: the four corner edges are drawn as thin solid columns in the world ({@value #POST} of a block across, centred on
 * the area's real corner), not as lines: a line is turned to face the camera, so a thick one seemed to move and change
 * width when walked round. The other eight edges stay lines.
 * <p>
 * Cost: one box a frame (8 lines, 6 faces and 4 thin columns) while on; nothing while off.
 */
public final class QuarryPreview {
    private QuarryPreview() {}

    static final int FAR = 512, TOO_BIG = 0xFFFF3030, FACE_ALPHA = 0x24;
    /** #536: a corner post's width in blocks. */
    static final double POST = 0.08;
    private static @Nullable BlockPos at;
    private static @Nullable ResourceKey<Level> dim;

    /** Is the preview on for the quarry at {@code pos}? */
    public static boolean on(BlockPos pos) {
        return pos.equals(at);
    }

    /** Turns the preview on for this quarry (off for any other), or off when it is the one shown. */
    public static boolean toggle(QuarryTile t) {
        if (on(t.getBlockPos())) {
            clear();
            return false;
        }
        at = t.getBlockPos().immutable();
        dim = t.getLevel() == null ? null : t.getLevel().dimension();
        return true;
    }

    public static void clear() {
        at = null;
        dim = null;
    }

    static void render(RenderLevelStageEvent.AfterTranslucentParticles event) {
        if (at == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.level.dimension() != dim || mc.player.blockPosition().distManhattan(at) > FAR * 3) {
            clear();
            return;
        }
        if (!mc.level.isLoaded(at)) return;
        if (!(mc.level.getBlockEntity(at) instanceof QuarryTile t)) {
            clear();
            return;
        }
        QuarryMath.Spec s = t.setup();
        QuarryMath.Plan p = t.planOf(s);
        if (p == null || p.total() <= 0) return;
        int[] b = p.bounds();
        boolean refused = QuarryMath.refusal(s, p, t.tuning(), t.tier()) != null;
        int argb = refused ? TOO_BIG : BoxOutline.colour(t.tier());
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        double e = 0.004;
        AABB box = new AABB(b[0] - cam.x - e, b[1] - cam.y - e, b[2] - cam.z - e, b[3] + 1 - cam.x + e, b[4] + 1 - cam.y + e, b[5] + 1 - cam.z + e);
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource source = mc.renderBuffers().bufferSource();
        VertexConsumer faces = source.getBuffer(RenderTypes.debugQuads());
        faces(faces, pose.last(), box, FACE_ALPHA << 24 | (argb & 0xFFFFFF));
        double r = POST / 2;
        for (double x : new double[]{box.minX, box.maxX})
            for (double z : new double[]{box.minZ, box.maxZ}) // #536: fixed thin posts on the real corners
                faces(faces, pose.last(), new AABB(x - r, box.minY, z - r, x + r, box.maxY, z + r), argb);
        source.endBatch(RenderTypes.debugQuads());
        VertexConsumer lines = source.getBuffer(RenderTypes.lines());
        float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ, x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;
        for (float y : new float[]{y0, y1}) { // the eight level edges; the corners are the posts
            dev.restjack.draconicascension.client.LineGeo.line(lines, pose.last(), x0, y, z0, x1, y, z0, argb, BoxOutline.WIDTH);
            dev.restjack.draconicascension.client.LineGeo.line(lines, pose.last(), x0, y, z1, x1, y, z1, argb, BoxOutline.WIDTH);
            dev.restjack.draconicascension.client.LineGeo.line(lines, pose.last(), x0, y, z0, x0, y, z1, argb, BoxOutline.WIDTH);
            dev.restjack.draconicascension.client.LineGeo.line(lines, pose.last(), x1, y, z0, x1, y, z1, argb, BoxOutline.WIDTH);
        }
        source.endBatch(RenderTypes.lines());
    }

    /** The six faces of the box, each drawn both ways so it shows from inside and out. */
    private static void faces(VertexConsumer vc, PoseStack.Pose p, AABB b, int c) {
        float x0 = (float) b.minX, y0 = (float) b.minY, z0 = (float) b.minZ, x1 = (float) b.maxX, y1 = (float) b.maxY, z1 = (float) b.maxZ;
        both(vc, p, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, c);
        both(vc, p, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, c);
        both(vc, p, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, c);
        both(vc, p, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, c);
        both(vc, p, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, c);
        both(vc, p, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, c);
    }

    private static void both(VertexConsumer vc, PoseStack.Pose p, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
                             float dx, float dy, float dz, int c) {
        vc.addVertex(p, ax, ay, az).setColor(c);
        vc.addVertex(p, bx, by, bz).setColor(c);
        vc.addVertex(p, cx, cy, cz).setColor(c);
        vc.addVertex(p, dx, dy, dz).setColor(c);
        vc.addVertex(p, dx, dy, dz).setColor(c);
        vc.addVertex(p, cx, cy, cz).setColor(c);
        vc.addVertex(p, bx, by, bz).setColor(c);
        vc.addVertex(p, ax, ay, az).setColor(c);
    }
}
