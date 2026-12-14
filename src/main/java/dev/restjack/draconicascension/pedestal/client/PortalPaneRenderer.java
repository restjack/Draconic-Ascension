package dev.restjack.draconicascension.pedestal.client;

import dev.restjack.draconicascension.ui.CreativeLook;
import dev.restjack.draconicascension.ui.ScreenClock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.gadget.client.LookGeo;
import dev.restjack.draconicascension.gadget.client.PointPicture;
import dev.restjack.draconicascension.pedestal.PedestalPortalBlock;
import dev.restjack.draconicascension.pedestal.PedestalPortalTile;
import dev.restjack.draconicascension.pedestal.PortalPane;
import dev.restjack.draconicascension.picture.PictureConfig;
import dev.restjack.draconicascension.picture.PictureRules;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Job 14, "Riftglass": the lead cell of a pedestal or tablet portal draws the whole pane, turned to its yaw, full
 * bright and never black. The other cells draw nothing (their model is empty too).
 * <p>
 * Layers, on both faces of a pane 1 px thick (local frame: +z faces the pedestal, +x is the viewer's right seen from it):
 * <ul>
 * <li>Rim: 2 px posts, a 1 px sill, a 2 px lintel, 4 px deep, DA's foot texture, face shading baked into the colour,
 * lite crystal nubs on top ({@code entityCutout}, up normals).</li>
 * <li>Base: the tier's dark colour at 96 %, writes depth so a near pane hides a far one ({@code entityTranslucent}).</li>
 * <li>Swirl A and B: {@code portal_swirl.png}, frames stepped here (16 frames, 3 ticks each, crossfaded); B is
 * mirrored and scrolls ({@code eyes}).</li>
 * <li>Picture: one quad for the whole pane, cropped to fit, mirrored on the outer face, fading in over 0.5 s.</li>
 * <li>Extras: edge glow (one cached additive {@code energySwirl}), the loading band and the open flash ({@code eyes}).</li>
 * </ul>
 * The pane rises from its synced {@code born} time and sinks from its {@code closing} time (server game time).
 */
public class PortalPaneRenderer implements BlockEntityRenderer<PedestalPortalTile, PortalPaneRenderer.State> {
    static final Identifier SWIRL = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "textures/misc/portal_swirl.png");
    static final Identifier FOOT = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "textures/block/pedestal/foot.png");
    static final Identifier WHITE = Identifier.withDefaultNamespace("textures/block/white_concrete.png");
    static final RenderType RIM = RenderTypes.entityCutout(FOOT, false);
    static final RenderType BASE = RenderTypes.entityTranslucent(WHITE, false);
    static final RenderType SURFACE = RenderTypes.eyes(SWIRL);
    static final RenderType SHINE = RenderTypes.eyes(WHITE);
    /** One additive type, made once (energySwirl builds a new one on every call). */
    static final RenderType GLOW_EDGE = RenderTypes.energySwirl(WHITE, 0, 0);

    static final float PX = 1F / 16F;
    static final int FRAMES = 16, FRAME_TICKS = 3, RISE_TICKS = 4, SINK_TICKS = 3, FADE_TICKS = 10, FLASH_TICKS = 6, BAND_TICKS = 16;
    static final int FULL_BRIGHT = LookGeo.FULL_BRIGHT;
    static final int UP_NORMAL_LIGHT = FULL_BRIGHT;

    public PortalPaneRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        boolean draw, open;
        float yaw, dx, dz;
        int widthPx, rows, tier;
        /** Pane height now (rows, rising or sinking); time in ticks; ticks since it opened (-1 not yet) and since it began to close (-1). */
        float height, time, sinceOpen = -1, sinceClose = -1;
        @Nullable Identifier pic;
        float u0, u1, v0, v1;
        int picColour = -1;
        /**
         * Shape export only ({@link PedestalShapes}): the same pieces every frame, so every frame has the same vertex
         * count (the file stores uv and colour once). Swirl B doesn't scroll (no tile is split), a layer faded to 0 is
         * still drawn, and the loading band always draws both halves (zero high at the pane's ends). Never set in game.
         */
        boolean fixed;
    }

    /** Where each piece goes: the game's collector, or the shape export's capture ({@link PedestalShapes}). */
    interface Sink {
        void submitCustomGeometry(PoseStack pose, RenderType type, SubmitNodeCollector.CustomGeometryRenderer geometry);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PedestalPortalTile tile, State s, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, s, partialTicks, cameraPosition, breakProgress);
        s.draw = tile.lead() && tile.getLevel() != null;
        s.pic = null;
        if (!s.draw) return;
        BlockState bs = tile.getBlockState();
        s.open = bs.hasProperty(PedestalPortalBlock.OPEN) && bs.getValue(PedestalPortalBlock.OPEN);
        s.yaw = tile.yaw();
        s.dx = tile.dx();
        s.dz = tile.dz();
        s.widthPx = Math.max(4, tile.widthPx());
        s.rows = tile.rows();
        s.tier = Math.clamp(tile.tier(), 0, CreativeLook.LOOK); // the look: 0 Drake .. 3 Chaotic, 4 Creative (#503)
        long game = ScreenClock.ticks(tile.getLevel().getGameTime());
        s.time = game % 4800 + partialTicks; // kept small for float precision; 4800 is a whole number of every cycle
        float age = tile.born() > 0 ? game - tile.born() + partialTicks : Float.MAX_VALUE;
        s.sinceOpen = tile.openedAt() > 0 ? game - tile.openedAt() + partialTicks : -1;
        s.sinceClose = tile.closingAt() > 0 ? game - tile.closingAt() + partialTicks : -1;
        s.height = height(s.rows, age, s.sinceClose);
        if (!s.open || !PictureConfig.onPortals() || tile.pictureId().isEmpty()) return;
        PointPicture.Pic pic = PointPicture.get(tile.pictureOwner(), tile.pictureId());
        if (pic == null) return;
        s.pic = pic.texture();
        float[] in = inner(s.widthPx, s.rows);
        float[] c = PictureRules.cover(pic.width(), pic.height(), in[1] - in[0], in[3] - in[2]);
        s.u0 = c[0];
        s.u1 = c[1];
        s.v0 = c[2];
        s.v1 = c[3];
        int g = Math.round(255 * pic.tint());
        s.picColour = 0xFF000000 | g << 16 | g << 8 | g;
    }

    /** Pane height in rows: grows one row per 4 ticks from {@code born}, shrinks one row per 3 ticks once closing. */
    static float height(int rows, float age, float sinceClose) {
        float h = Math.min(rows, Math.max(0, age) / RISE_TICKS);
        if (sinceClose >= 0) h = Math.min(h, rows - sinceClose / SINK_TICKS);
        return Math.max(0, h);
    }

    /** The surface inside the rim, full height: {x0, x1, y0, y1} in blocks (local frame). */
    static float[] inner(int widthPx, int rows) {
        float hw = widthPx / 32F;
        return new float[]{-hw + 2 * PX, hw - 2 * PX, PX, rows - 2 * PX};
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!s.draw) return;
        pose.pushPose();
        pose.translate(0.5F + s.dx, 0, 0.5F + s.dz);
        parts(s, pose, collector::submitCustomGeometry);
        pose.popPose();
    }

    /** Every layer of the pane at the pose origin (the pane's centre on the floor), turned to its yaw. */
    static void parts(State s, PoseStack pose, Sink out) {
        float h = s.height;
        if (h < 2 * PX) return;
        int c = LookGeo.C[s.tier], lite = LookGeo.LITE[s.tier], dark = LookGeo.DARK[s.tier];
        float hw = s.widthPx / 32F;
        float x0 = -hw + 2 * PX, x1 = hw - 2 * PX, y0 = PX, y1 = Math.max(y0, h - 2 * PX);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(PortalPane.renderTurn(s.yaw)));

        // rim: posts, sill, lintel (4 px deep), crystal nubs
        out.submitCustomGeometry(pose, RIM, (p, vc) -> {
            rimBox(vc, p, -hw, 0, -2 * PX, x0, h, 2 * PX);
            rimBox(vc, p, x1, 0, -2 * PX, hw, h, 2 * PX);
            rimBox(vc, p, x0, 0, -1.5F * PX, x1, PX, 1.5F * PX);
            if (h > 3 * PX) rimBox(vc, p, x0, h - 2 * PX, -1.5F * PX, x1, h, 1.5F * PX);
        });
        int nub = LookGeo.argb(lite, 0.95F);
        out.submitCustomGeometry(pose, LookGeo.GLOW, (p, vc) -> {
            float n = 0.6F * PX;
            LookGeo.box(vc, p, -hw + PX - n, h, -n, -hw + PX + n, h + 2.4F * n, n, nub, FULL_BRIGHT);
            LookGeo.box(vc, p, hw - PX - n, h, -n, hw - PX + n, h + 2.4F * n, n, nub, FULL_BRIGHT);
        });
        if (y1 <= y0) {
            pose.popPose();
            return;
        }

        // base: the tier's dark colour, 96 %, both faces, writes depth
        int base = LookGeo.argb(dark, 0.96F);
        out.submitCustomGeometry(pose, BASE, (p, vc) -> {
            face(vc, p, x0, y0, x1, y1, 0.3F * PX, true, 0, 0, 1, 1, base);
            face(vc, p, x0, y0, x1, y1, -0.3F * PX, false, 0, 0, 1, 1, base);
        });

        // Riftglass swirl: A crossfades frame f into f + 1, B is mirrored, scrolls and runs half a cycle behind
        float ft = s.time / FRAME_TICKS;
        int f = Math.floorMod((int) Math.floor(ft), FRAMES);
        float mix = ft - (float) Math.floor(ft);
        float pictureOn = pictureAlpha(s);
        float dim = 1F - 0.85F * pictureOn;
        int a0 = LookGeo.argb(c, 0.9F * (1 - mix) * dim), a1 = LookGeo.argb(c, 0.9F * mix * dim);
        int b = LookGeo.argb(lite, 0.4F * dim);
        float scroll = s.fixed ? 0 : (s.time * 0.015F) % 1F;
        out.submitCustomGeometry(pose, SURFACE, (p, vc) -> {
            for (int side = 0; side < 2; side++) {
                boolean front = side == 0;
                float za = (front ? 1 : -1) * 0.6F * PX, zb = (front ? 1 : -1) * 0.7F * PX;
                swirl(vc, p, x0, y0, x1, y1, za, front, f, 0, false, a0, s.fixed);
                swirl(vc, p, x0, y0, x1, y1, za, front, (f + 1) % FRAMES, 0, false, a1, s.fixed);
                swirl(vc, p, x0, y0, x1, y1, zb, front, (f + FRAMES / 2) % FRAMES, scroll, true, b, s.fixed);
            }
        });

        // picture: one quad per face, mirrored on the outer face, cropped (not squeezed) while the pane is short
        if (s.pic != null && pictureOn > 0.01F) {
            float[] in = inner(s.widthPx, s.rows);
            float px0 = in[0] + PX, px1 = in[1] - PX, py0 = in[2] + PX, pyFull = in[3] - PX, py1 = Math.min(pyFull, y1 - PX);
            if (py1 > py0) {
                float vTop = s.v0 + (s.v1 - s.v0) * (1 - (py1 - py0) / (pyFull - py0));
                int col = s.picColour & 0xFFFFFF | Math.clamp(Math.round(pictureOn * 255), 0, 255) << 24;
                RenderType type = RenderTypes.entityTranslucent(s.pic);
                out.submitCustomGeometry(pose, type, (p, vc) -> {
                    face(vc, p, px0, py0, px1, py1, 0.9F * PX, true, s.u0, vTop, s.u1, s.v1, col);
                    face(vc, p, px0, py0, px1, py1, -0.9F * PX, false, s.u1, vTop, s.u0, s.v1, col);
                });
            }
        }

        // edge glow along the rim's inner edges (additive), pulsing at about 2 Hz while loading
        float pulse = s.open ? 0.7F : 0.55F + 0.45F * (float) Math.sin(s.time * 0.63F);
        int edge = LookGeo.mix(0, lite, pulse);
        out.submitCustomGeometry(pose, GLOW_EDGE, (p, vc) -> {
            for (float z : new float[]{1.1F * PX, -1.1F * PX}) {
                boolean front = z > 0;
                gradient(vc, p, x0, y0, x0 + 1.5F * PX, y1, z, front, edge, 0, true);
                gradient(vc, p, x1 - 1.5F * PX, y0, x1, y1, z, front, 0, edge, true);
                gradient(vc, p, x0, y1 - 1.5F * PX, x1, y1, z, front, 0, edge, false);
            }
        });

        // loading band sweeping up every 0.8 s; the open flash (white, 1 -> 0 over 0.3 s)
        out.submitCustomGeometry(pose, SHINE, (p, vc) -> {
            if (!s.open && s.sinceClose < 0) {
                float t = (s.time % BAND_TICKS) / BAND_TICKS, mid = y0 + (y1 - y0) * t, half = 0.25F;
                float lo = Math.max(y0, mid - half), hi = Math.min(y1, mid + half);
                int on = LookGeo.argb(lite, 0.45F), off = LookGeo.argb(lite, 0F);
                for (float z : new float[]{0.8F * PX, -0.8F * PX}) {
                    boolean front = z > 0;
                    if (s.fixed || mid > lo) vgrad(vc, p, x0, lo, x1, mid, z, front, off, on);
                    if (s.fixed || hi > mid) vgrad(vc, p, x0, mid, x1, hi, z, front, on, off);
                }
            }
            if (s.sinceOpen >= 0 && s.sinceOpen < FLASH_TICKS && s.sinceClose < 0) {
                int fl = LookGeo.argb(0xFFFFFF, 1 - s.sinceOpen / FLASH_TICKS);
                face(vc, p, x0, y0, x1, y1, PX, true, 0, 0, 1, 1, fl);
                face(vc, p, x0, y0, x1, y1, -PX, false, 0, 0, 1, 1, fl);
            }
        });
        pose.popPose();
    }

    /** The picture's opacity: 0 -> 1 over 0.5 s after opening, back to 0 over 0.3 s once closing. */
    static float pictureAlpha(State s) {
        if (s.pic == null || s.sinceOpen < 0) return 0;
        float a = Math.min(1, s.sinceOpen / FADE_TICKS);
        if (s.sinceClose >= 0) a = Math.min(a, 1 - s.sinceClose / FLASH_TICKS);
        return Math.clamp(a, 0, 1);
    }

    // ------------------------------------------------------------------ geometry

    private static void v(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, int argb, float u, float v) {
        vc.addVertex(p, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(UP_NORMAL_LIGHT).setNormal(p, 0, 1, 0);
    }

    /**
     * A flat quad on the plane z, wound to face +z ({@code front}) or -z. u runs from x0 to x1, v from the top (y1)
     * down to y0. Up normal: the entity pipelines would shade a turned normal differently at every yaw.
     */
    static void face(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float x1, float y1, float z, boolean front,
                     float u0, float v0, float u1, float v1, int argb) {
        if (front) {
            v(vc, p, x0, y0, z, argb, u0, v1);
            v(vc, p, x1, y0, z, argb, u1, v1);
            v(vc, p, x1, y1, z, argb, u1, v0);
            v(vc, p, x0, y1, z, argb, u0, v0);
        } else {
            v(vc, p, x0, y0, z, argb, u0, v1);
            v(vc, p, x0, y1, z, argb, u0, v0);
            v(vc, p, x1, y1, z, argb, u1, v0);
            v(vc, p, x1, y0, z, argb, u1, v1);
        }
    }

    /**
     * One swirl layer over the surface: a quad per block tile (the texture doesn't repeat), frame {@code frame} of the
     * 16 stacked in the texture. {@code scroll} (0-1) shifts u by splitting each tile in two; {@code mirror} flips u.
     * A layer faded to alpha 0 is skipped, unless {@code fixed} (the shape export).
     */
    private static void swirl(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float x1, float y1, float z, boolean front,
                              int frame, float scroll, boolean mirror, int argb, boolean fixed) {
        if ((argb >>> 24) == 0 && !fixed) return;
        float fv = frame / (float) FRAMES;
        for (float ty = y0; ty < y1 - 1e-4F; ty += 1) {
            float ty1 = Math.min(y1, ty + 1);
            float va = fv, vb = fv + (ty1 - ty) / FRAMES;
            for (float tx = x0; tx < x1 - 1e-4F; tx += 1) {
                float tx1 = Math.min(x1, tx + 1), w = tx1 - tx;
                // u at the tile's left edge is `scroll`; where it passes 1 the tile is split
                float cut = Math.min(w, 1 - scroll);
                tile(vc, p, tx, ty, tx + cut, ty1, z, front, scroll, scroll + cut, va, vb, mirror, argb);
                if (cut < w) tile(vc, p, tx + cut, ty, tx1, ty1, z, front, 0, w - cut, va, vb, mirror, argb);
            }
        }
    }

    private static void tile(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float x1, float y1, float z, boolean front,
                             float u0, float u1, float vTop, float vBottom, boolean mirror, int argb) {
        if (mirror) {
            u0 = 1 - u0;
            u1 = 1 - u1;
        }
        // texture v grows downwards: the top of the tile is vTop
        face(vc, p, x0, y0, x1, y1, z, front, u0, vTop, u1, vBottom, argb);
    }

    /** A quad whose colour runs from {@code a} to {@code b}: left to right ({@code across}) or bottom to top. */
    private static void gradient(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float x1, float y1, float z, boolean front,
                                 int a, int b, boolean across) {
        int ca = 0xFF000000 | a, cb = 0xFF000000 | b;
        int bl = ca, br = across ? cb : ca, tr = cb, tl = across ? ca : cb;
        corners(vc, p, x0, y0, x1, y1, z, front, bl, br, tr, tl);
    }

    /** Bottom colour {@code lo}, top colour {@code hi} (with alpha). */
    private static void vgrad(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float x1, float y1, float z, boolean front, int lo, int hi) {
        corners(vc, p, x0, y0, x1, y1, z, front, lo, lo, hi, hi);
    }

    private static void corners(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float x1, float y1, float z, boolean front,
                                int bl, int br, int tr, int tl) {
        if (front) {
            v(vc, p, x0, y0, z, bl, 0, 1);
            v(vc, p, x1, y0, z, br, 1, 1);
            v(vc, p, x1, y1, z, tr, 1, 0);
            v(vc, p, x0, y1, z, tl, 0, 0);
        } else {
            v(vc, p, x0, y0, z, bl, 0, 1);
            v(vc, p, x0, y1, z, tl, 0, 0);
            v(vc, p, x1, y1, z, tr, 1, 0);
            v(vc, p, x1, y0, z, br, 1, 1);
        }
    }

    /** A rim piece: foot texture mapped by size, shading baked in (top 1.0, faces 0.85, ends 0.55). */
    private static void rimBox(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float z0, float x1, float y1, float z1) {
        int top = 0xFFFFFFFF, faceC = shade(0.85F), endC = shade(0.55F);
        float w = x1 - x0, h = y1 - y0, d = z1 - z0;
        // front (+z) and back (-z)
        face(vc, p, x0, y0, x1, y1, z1, true, 0, 0, w, h, faceC);
        face(vc, p, x0, y0, x1, y1, z0, false, 0, 0, w, h, faceC);
        // ends (+x, -x)
        quad(vc, p, endC, 0, 0, d, h, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        quad(vc, p, endC, 0, 0, d, h, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        // top and bottom
        quad(vc, p, top, 0, 0, w, d, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
        quad(vc, p, endC, 0, 0, w, d, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
    }

    private static int shade(float f) {
        int g = Math.round(255 * f);
        return 0xFF000000 | g << 16 | g << 8 | g;
    }

    /** Four corners (x, y, z) with uv from (u0, v1) at the first corner round to (u0, v0) at the last. */
    private static void quad(VertexConsumer vc, PoseStack.Pose p, int argb, float u0, float v0, float u1, float v1, float... q) {
        v(vc, p, q[0], q[1], q[2], argb, u0, v1);
        v(vc, p, q[3], q[4], q[5], argb, u1, v1);
        v(vc, p, q[6], q[7], q[8], argb, u1, v0);
        v(vc, p, q[9], q[10], q[11], argb, u0, v0);
    }

    /** #223: only the lead cell draws the whole pane; the other cells skip their state every frame. */
    @Override
    public boolean shouldRender(PedestalPortalTile tile, Vec3 camera) {
        return tile.lead() && BlockEntityRenderer.super.shouldRender(tile, camera);
    }

    @Override
    public AABB getRenderBoundingBox(PedestalPortalTile tile) {
        return tile.lead() ? tile.renderBox() : new AABB(tile.getBlockPos());
    }
}
