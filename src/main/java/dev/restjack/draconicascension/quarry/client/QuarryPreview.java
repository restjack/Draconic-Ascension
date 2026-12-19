package dev.restjack.draconicascension.quarry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.quarry.PreviewLines;
import dev.restjack.draconicascension.quarry.QuarryMath;
import dev.restjack.draconicascension.quarry.QuarryTile;
import dev.restjack.draconicascension.ui.BoxOutline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

/**
 * #511 part 2: the Crystal Quarry's preview in the world. Show area in world on the controller's screen shows the area its
 * setup would mine (the plan's outline, {@link QuarryMath.Plan#bounds}): lines in the tier's colour ({@link BoxOutline}),
 * red when the setup is refused (over the cap or the tier's box), and faint see-through faces so the box reads through
 * the ground. One quarry at a time; it stays after the screen closes, and goes when toggled off, when the controller is
 * gone, in another dimension, more than {@value #FAR} blocks away, or on logout. Client only, nothing sent.
 * <p>
 * #536: the four corner edges are drawn as thin solid columns in the world ({@value #POST} of a block across, centred on
 * the area's real corner), not as lines: a line is turned to face the camera, so a thick one seemed to move and change
 * width when walked round. The other eight edges stay lines.
 * <p>
 * #523: every chunk border inside the area is marked too, fainter and thinner than the outer edge: a line across the
 * top and the bottom along each border, and one up each wall where a border meets it. The layout is {@link PreviewLines}
 * (unit tested); the lines go through one reused sink, so nothing is made per frame for them.
 * <p>
 * Cost: one box a frame (8 lines, 6 faces and 4 thin columns) while on, and 4 lines a chunk border inside it (3 x 3
 * chunks: 24 lines; 8 x 8: 64; a 3 x 40 chunk lane: 164); nothing while off. Drawn straight after translucent particles,
 * not through a culled batch, so no cull box applies.
 */
public final class QuarryPreview {
    private QuarryPreview() {}

    static final int FAR = 512, TOO_BIG = 0xFFFF3030, FACE_ALPHA = 0x24;
    /** #523: the inner chunk borders' alpha and line width (the outer edge: opaque, {@link BoxOutline#WIDTH}). */
    static final int BORDER_ALPHA = 0x90;
    static final float BORDER_WIDTH = BoxOutline.WIDTH * 0.5F;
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
        float x0 = (float) (b[0] - cam.x - e), y0 = (float) (b[1] - cam.y - e), z0 = (float) (b[2] - cam.z - e);
        float x1 = (float) (b[3] + 1 - cam.x + e), y1 = (float) (b[4] + 1 - cam.y + e), z1 = (float) (b[5] + 1 - cam.z + e);
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource source = mc.renderBuffers().bufferSource();
        VertexConsumer faces = source.getBuffer(RenderTypes.debugQuads());
        faces(faces, pose.last(), x0, y0, z0, x1, y1, z1, FACE_ALPHA << 24 | (argb & 0xFFFFFF));
        float r = (float) (POST / 2);
        for (int i = 0; i < 4; i++) { // #536: fixed thin posts on the real corners
            float x = (i & 1) == 0 ? x0 : x1, z = (i & 2) == 0 ? z0 : z1;
            faces(faces, pose.last(), x - r, y0, z - r, x + r, y1, z + r, argb);
        }
        source.endBatch(RenderTypes.debugQuads());
        // the eight level edges and #523's inner chunk borders (the corner edges are the posts), through one reused sink
        LINES.set(source.getBuffer(RenderTypes.lines()), pose.last(), cam, argb, BORDER_ALPHA << 24 | (argb & 0xFFFFFF));
        PreviewLines.emit(b, e, LINES);
        LINES.set(null, null, Vec3.ZERO, 0, 0);
        source.endBatch(RenderTypes.lines());
    }

    /** #523: the one line sink, reused every frame so the preview makes no objects for its lines. */
    private static final LineSink LINES = new LineSink();

    /** Draws {@link PreviewLines}' world-space lines camera-relative: the outer edge opaque and wide, the inner ones fainter and thinner. */
    private static final class LineSink implements PreviewLines.Sink {
        private @Nullable VertexConsumer vc;
        private PoseStack.Pose pose;
        private Vec3 cam = Vec3.ZERO;
        private int outer, inner;

        void set(@Nullable VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, int outer, int inner) {
            this.vc = vc;
            this.pose = pose;
            this.cam = cam;
            this.outer = outer;
            this.inner = inner;
        }

        @Override
        public void line(double ax, double ay, double az, double bx, double by, double bz, boolean in) {
            if (vc == null || pose == null) return;
            dev.restjack.draconicascension.client.LineGeo.line(vc, pose, (float) (ax - cam.x), (float) (ay - cam.y), (float) (az - cam.z),
                    (float) (bx - cam.x), (float) (by - cam.y), (float) (bz - cam.z), in ? inner : outer, in ? BORDER_WIDTH : BoxOutline.WIDTH);
        }
    }

    /** The six faces of a box, each drawn both ways so it shows from inside and out. */
    private static void faces(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float z0, float x1, float y1, float z1, int c) {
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
