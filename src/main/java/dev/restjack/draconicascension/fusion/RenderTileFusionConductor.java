package dev.restjack.draconicascension.fusion;

import codechicken.lib.colour.Colour;
import codechicken.lib.math.MathHelper;
import codechicken.lib.render.CCModel;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.model.OBJParser;
import codechicken.lib.vec.Matrix4;
import codechicken.lib.vec.Vector3;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingCore;
import com.brandon3055.draconicevolution.client.handler.ClientEventHandler;
import com.brandon3055.draconicevolution.client.render.DEModelEmission;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.client.CachedGeo;
import dev.restjack.draconicascension.client.CrystalCache;
import dev.restjack.draconicascension.client.CrystalLook;
import dev.restjack.draconicascension.client.RenderLod;
import dev.restjack.draconicascension.ui.ScreenClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Fusion Conductor, "Storm Arc" look (restjack 2026-11-26): ice-white crystal with a dark rune ring that spins faster while
 * working, lightning arcs from the crystal tip to the core frame's top corners (now and then when idle, constantly while
 * crafting), and thin cyan beams to each injector it powers. Ring and beam are DA textures (Runes look); beam
 * vertices are white, so the colour comes from the texture. The crystal is DA's own too: DA's hex crystal.obj with
 * DA's crystal shader in ice blue (#174, like every DA crystal; was DE's energy-crystal shader). Far away or with
 * "Animated crystals" off it falls back to the ice-white facet texture ({@code fusion_conductor_crystal.png},
 * tools/make_de_leftover_art.py, #70) that pulses slowly. The item icon draws the same crystal and ring ({@link #body}).
 * <p>
 * Job 21 (R1): the block's crystal is built once and turned through the pose, the ring is written straight into the
 * buffer at submit time, and the arcs and injector beams are left out past {@link RenderLod#ANIMATED} blocks.
 */
public class RenderTileFusionConductor implements BlockEntityRenderer<TileFusionConductor, RenderTileFusionConductor.State> {
    /** Crystal shader colour (#174): ice blue. */
    public static final float[] ICE = {0.55F, 0.8F, 1.0F};
    /** Fallback look: DA's crystal facet texture, emissive and see-through (#70). */
    public static final RenderType CRYSTAL = RenderTypes.entityTranslucentEmissive(Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "textures/block/fusion_conductor_crystal.png"));
    /** DA's own ring band and beam (Runes look, picked 2026-12; tools/make_fusion_conductor_mockups.py set 6). */
    private static final RenderType RING = RenderTypes.entitySolid(Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "textures/block/fusion_conductor_ring.png"));
    private static final RenderType BEAM = RenderTypes.entityTranslucentEmissive(Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "textures/block/fusion_conductor_beam.png"));
    private static final int LIGHT = 0xF000F0;
    public static final float CX = 0.5F, CY = 0.5F, CZ = 0.5F;
    /** Top corners of the core frame below, relative to the Conductor's block. */
    private static final float[][] CORNERS = {{0.06F, 0.06F}, {0.94F, 0.06F}, {0.06F, 0.94F}, {0.94F, 0.94F}};

    private final CCModel crystal;
    private final CrystalCache cache;

    public RenderTileFusionConductor(BlockEntityRendererProvider.Context context) {
        crystal = crystalModel();
        cache = new CrystalCache(crystal);
    }

    /** DA's hex crystal.obj, as this renderer reads it (#361: the Decorative Crystal's Fusion style reads it the same way). */
    public static CCModel crystalModel() {
        Map<String, CCModel> map = new OBJParser(Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "models/block/crystal.obj")).quads().ignoreMtl().parse();
        return CCModel.combine(map.values());
    }

    public static class State extends BlockEntityRenderState {
        CrystalLook crystal;
        Matrix4f crystalMat;
        float ringDeg, y;
        /** arcs and injector beams; null past the LOD distance */
        ExtractedModel effects;
    }

    @Override
    public State createRenderState() { return new State(); }

    // Beams reach past this block's chunk section, so skip section occlusion; the frustum still culls by the box below.
    // (This is one answer for every Conductor, so it can't follow the beams; the box below does.)
    @Override
    public boolean shouldRenderOffScreen() { return true; }

    /**
     * #480: the Conductor is all moving parts (no body in the chunk mesh), so it is drawn as far as the chunks round it:
     * past 40 blocks that is the crystal's cached far look and the ring, without arcs or beams.
     */
    @Override
    public int getViewDistance() {
        return RenderLod.wholeBlockView(Minecraft.getInstance().options.getEffectiveRenderDistance());
    }

    /**
     * Frustum culled by this box (#265, {@link ConductorBox}): its own block, and while it powers injectors every injector
     * its beams reach. It used to be the whole injector range all the time, so it was drawn while off screen.
     */
    @Override
    public AABB getRenderBoundingBox(TileFusionConductor tile) {
        BlockPos pos = tile.getBlockPos();
        List<BlockPos> targets = tile.beamTargets();
        int[] t = new int[targets.size() * 3];
        for (int i = 0; i < targets.size(); i++) {
            BlockPos p = targets.get(i);
            t[i * 3] = p.getX();
            t[i * 3 + 1] = p.getY();
            t[i * 3 + 2] = p.getZ();
        }
        double[] b = ConductorBox.of(pos.getX(), pos.getY(), pos.getZ(), t);
        return new AABB(b[0], b[1], b[2], b[3], b[4], b[5]);
    }

    @Override
    public void extractRenderState(TileFusionConductor tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        float time = ScreenClock.ticks(ClientEventHandler.elapsedTicks) + partialTicks;
        float bob = (float) Math.sin(time / 20F) * 0.04F;
        BlockPos pos = tile.getBlockPos();

        // crystal + ring, as body() draws them for the item
        state.crystal = cache.crystal(CrystalCache.far(cameraPosition.distanceToSqr(pos.getCenter())), ICE[0], ICE[1], ICE[2], CRYSTAL, crystalTint(time));
        state.crystalMat = crystalPose(time, CY + bob);
        state.ringDeg = tile.ringAngle(partialTicks);
        state.y = CY + bob;

        state.effects = null;
        var player = Minecraft.getInstance().player;
        if (player != null && !RenderLod.within(player.distanceToSqr(pos.getCenter()), RenderLod.ANIMATED)) return;
        ExtractedModel.Capture capture = new ExtractedModel.Capture();
        VertexConsumer beam = capture.getBuffer(BEAM);
        TileFusionCraftingCore core = tile.getCore();
        if (core != null) arcs(beam, pos, core.isCrafting(), time, CY + bob - 0.22F);
        for (BlockPos target : tile.beamTargets()) {
            beam(beam, CX, CY + bob, CZ, target.getX() - pos.getX() + 0.5, target.getY() - pos.getY() + 0.5, target.getZ() - pos.getZ() + 0.5, 0.035F, time, 220);
        }
        state.effects = capture.finish();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        CachedGeo.submit(poseStack, collector, state.crystal, state.crystalMat);
        float deg = state.ringDeg, y = state.y;
        submitRing(poseStack, collector, deg, y);
        if (state.effects != null) state.effects.submit(poseStack, collector);
    }

    /** The crystal's vertex colour this frame (CCL RRGGBBAA), from {@link ConductorPulse}. */
    public static int crystalTint(float time) {
        float f = ConductorPulse.of(time);
        return Colour.packRGBA(f, f, f, 1F);
    }

    /** #361: the crystal's placement at height y as the block renderer uses it (also the Decorative Crystal's Fusion style). */
    public static Matrix4f crystalPose(float time, float y) {
        return crystalMat(time, y).toMatrix4f();
    }

    /** #361: the rune ring at {@code angleDeg} and height y, written at submit time (the block, and the Decorative Crystal's Fusion style). */
    public static void submitRing(PoseStack poseStack, SubmitNodeCollector collector, float angleDeg, float y) {
        collector.submitCustomGeometry(poseStack, RING, (pose, vc) -> ring(vc, pose, angleDeg, y));
    }

    /** Crystal placement: centred at height y, upside down, turning slowly. */
    private static Matrix4 crystalMat(float time, float y) {
        Matrix4 mat = new Matrix4();
        mat.translate(CX, y, CZ);
        mat.rotate(180 * MathHelper.torad, new Vector3(1, 0, 0));
        mat.scale(-0.3);
        mat.rotate(time / 200F, new Vector3(0, 1, 0));
        return mat;
    }

    /** Crystal + steel ring, as the block draws them, for the item icon; {@code far} 0 = crystal shader (#174), 1 = facet texture. */
    public static void body(CCModel crystal, MultiBufferSource buffers, float time, float y, float ringDeg, float far) {
        CCRenderState ccrs = CCRenderState.instance();
        ccrs.reset();
        ccrs.brightness = 240;
        ccrs.overlay = OverlayTexture.NO_OVERLAY;
        Matrix4 mat = crystalMat(time, y);
        CrystalCache.bind(ccrs, buffers, mat, far, ICE[0], ICE[1], ICE[2], CRYSTAL, crystalTint(time));
        DEModelEmission.render(crystal, ccrs, mat);
        ccrs.baseColour = -1;
        ring(buffers.getBuffer(RING), null, ringDeg, y);
    }

    /**
     * Lightning from the crystal tip to the core's top corners. Shapes come from a seed per time slot, so every frame in
     * a slot draws the same arc instead of a new one each frame. Idle: one arc for 3 ticks every 36 ticks. Crafting: two
     * arcs, a new shape every 1.5 ticks.
     */
    /** Arc shapes (render thread only, extraction). */
    private static final Random ARC_RANDOM = new Random();

    private static void arcs(VertexConsumer b, BlockPos pos, boolean crafting, float time, float tipY) {
        long slot;
        int count;
        if (crafting) {
            slot = (long) (time / 1.5F);
            count = 2;
        } else {
            if (time % 36F > 3F) return;
            slot = (long) (time / 36F);
            count = 1;
        }
        Random r = ARC_RANDOM;
        r.setSeed(pos.asLong() * 31L + slot); // #262: one Random reseeded (setSeed gives the same numbers as new Random(seed))
        double[] pts = ARC_POINTS;
        for (int n = 0; n < count; n++) {
            float[] c = CORNERS[r.nextInt(4)];
            ConductorBeams.arc(r, CX, tipY, CZ, c[0], -0.06, c[1], pts); // #294: points in one scratch array, no Vector3s
            for (int i = 1; i <= ConductorBeams.ARC_SEGS; i++) {
                int a = (i - 1) * 3, e = i * 3;
                beam(b, pts[a], pts[a + 1], pts[a + 2], pts[e], pts[e + 1], pts[e + 2], 0.035F, time, 110);
                beam(b, pts[a], pts[a + 1], pts[a + 2], pts[e], pts[e + 1], pts[e + 2], 0.012F, time, 255);
            }
        }
    }

    /**
     * Flat steel band, 24 segments, radius 0.3, tilted a little so it reads as a ring from the side. {@code pose}: written
     * through it (the block, at submit time), or null for a capture (the item).
     */
    private static void ring(VertexConsumer b, PoseStack.Pose pose, float angleDeg, float y) {
        int seg = 24;
        float rOut = 0.3F, rIn = 0.26F, h = 0.025F;
        float tilt = 0.25F;
        for (int i = 0; i < seg; i++) {
            double a0 = Math.toRadians(angleDeg) + i * Math.PI * 2 / seg, a1 = a0 + Math.PI * 2 / seg;
            float[] o0 = p(a0, rOut, y, tilt), o1 = p(a1, rOut, y, tilt), i0 = p(a0, rIn, y, tilt), i1 = p(a1, rIn, y, tilt);
            quad(b, pose, o0, o1, i1, i0, h, 0, 1, 0);          // top
            quad(b, pose, i0, i1, o1, o0, -h, 0, -1, 0);        // bottom
            side(b, pose, o0, o1, h, (float) Math.cos(a0), (float) Math.sin(a0));
            side(b, pose, i1, i0, h, (float) -Math.cos(a0), (float) -Math.sin(a0));
        }
    }

    private static float[] p(double a, float r, float y, float tilt) {
        float x = (float) Math.cos(a) * r, z = (float) Math.sin(a) * r;
        return new float[]{CX + x, y + z * tilt, CZ + z};
    }

    private static void quad(VertexConsumer b, PoseStack.Pose pose, float[] a, float[] c, float[] d, float[] e, float dy, float nx, float ny, float nz) {
        v(b, pose, a[0], a[1] + dy, a[2], 0, 0, nx, ny, nz);
        v(b, pose, c[0], c[1] + dy, c[2], 1, 0, nx, ny, nz);
        v(b, pose, d[0], d[1] + dy, d[2], 1, 1, nx, ny, nz);
        v(b, pose, e[0], e[1] + dy, e[2], 0, 1, nx, ny, nz);
    }

    private static void side(VertexConsumer b, PoseStack.Pose pose, float[] a, float[] c, float h, float nx, float nz) {
        v(b, pose, a[0], a[1] + h, a[2], 0, 0, nx, 0, nz);
        v(b, pose, a[0], a[1] - h, a[2], 0, 1, nx, 0, nz);
        v(b, pose, c[0], c[1] - h, c[2], 1, 1, nx, 0, nz);
        v(b, pose, c[0], c[1] + h, c[2], 1, 0, nx, 0, nz);
    }

    private static void v(VertexConsumer b, PoseStack.Pose pose, float x, float y, float z, float u, float vv, float nx, float ny, float nz) {
        if (pose == null) {
            b.addVertex(x, y, z).setColor(255, 255, 255, 255).setUv(u, vv).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(nx, ny, nz);
        } else {
            b.addVertex(pose, x, y, z).setColor(255, 255, 255, 255).setUv(u, vv).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(pose, nx, ny, nz);
        }
    }

    /** Arc points and beam vertices (render thread only, extraction; #294). */
    private static final double[] ARC_POINTS = new double[ConductorBeams.ARC_DOUBLES];
    private static final float[] BEAM_VERTS = new float[ConductorBeams.BEAM_FLOATS];

    /** Two crossed quads from a to b with a scrolling beam texture (both sides drawn), white with alpha {@code ca}. */
    private static void beam(VertexConsumer b, double fx, double fy, double fz, double tx, double ty, double tz, float width, float time, int ca) {
        float[] q = BEAM_VERTS;
        if (!ConductorBeams.beam(fx, fy, fz, tx, ty, tz, width, time, q)) return;
        for (int i = 0; i < ConductorBeams.BEAM_FLOATS; i += 5)
            b.addVertex(q[i], q[i + 1], q[i + 2]).setColor(255, 255, 255, ca).setUv(q[i + 3], q[i + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(0, 1, 0);
    }
}
