package dev.restjack.draconicascension.fieldcrystal.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import com.brandon3055.brandonscore.api.TimeKeeper;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.client.CachedGeo;
import dev.restjack.draconicascension.client.RenderLod;
import dev.restjack.draconicascension.client.StatusGlow;
import dev.restjack.draconicascension.client.StatusGlowRenderer;
import dev.restjack.draconicascension.fieldcrystal.FieldCrystalTile;
import dev.restjack.draconicascension.fieldcrystal.FieldLogic;
import dev.restjack.draconicascension.ui.BoxOutline;
import dev.restjack.draconicascension.ui.CreativeLook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

/**
 * Socket crystal + steel ring (shared model), plus the optional area box and power arcs. The crystal and ring are built
 * once and turned through the pose (job 21 R1); arcs go past {@link RenderLod#ANIMATED} blocks, and above
 * {@value #ARC_LIMIT} machines only the nearest {@value #ARC_LIMIT} get one (R3). The crystal keeps its tier colour; the
 * core glow shows the state (#97, {@link StatusGlow}).
 */
public class FieldCrystalRenderer implements BlockEntityRenderer<FieldCrystalTile, FieldCrystalRenderer.State> {
    private static final int ARC_LIMIT = 32;
    private final FieldCrystalModel model = new FieldCrystalModel(false);

    public FieldCrystalRenderer(BlockEntityRendererProvider.Context context) {}

    /** Per targets array (the tile keeps one until its targets change): which of them get an arc. */
    private static final Map<long[], int[]> PICKED = new WeakHashMap<>();
    private static final Random JITTER = new Random();

    public static class State extends BlockEntityRenderState {
        ExtractedModel ring;
        dev.restjack.draconicascension.client.CrystalLook crystal;
        Matrix4f crystalMat, ringMat;
        AABB box;
        int look, glow;
        float[] arcs; // packed x1,y1,z1,x2,y2,z2 per segment, block-local
        int[] arcAlpha;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    /** The arcs' colour (0xRRGGBB): teal, or the Creative pink on the Creative Field Crystal (#503). */
    static int arcRgb(int look) {
        return look == CreativeLook.LOOK ? CreativeLook.RGB : 0x5FF3E6;
    }

    @Override
    public void extractRenderState(FieldCrystalTile tile, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        BlockPos pos = tile.getBlockPos();
        float time = ScreenClock.ticks(TimeKeeper.getClientTick()) + ScreenClock.partialTick(partialTicks);
        var player = Minecraft.getInstance().player;
        double dx = (player == null ? 0 : player.getX() - (pos.getX() + 0.5)), dy = (player == null ? 0 : player.getY() - (pos.getY() + 0.5)),
                dz = (player == null ? 0 : player.getZ() - (pos.getZ() + 0.5));
        float far = dev.restjack.draconicascension.client.CrystalCache.far(dx * dx + dy * dy + dz * dz);

        int look = CreativeLook.look(tile.creative(), tile.getTier()); // #503: the Creative pink, still Chaotic numbers
        state.crystal = model.crystal(look, far);
        state.crystalMat = FieldCrystalModel.crystalPose(time);
        state.ring = model.ring();
        state.ringMat = FieldCrystalModel.ringPose(time);
        StatusGlow.Glow glow = StatusGlow.field(tile.redstoneStopped(), tile.blocked() && !tile.redstoneStopped(), !tile.getLinks().isEmpty());
        state.glow = StatusGlow.argb(glow, FieldCrystalModel.crystalRgb(look), time / 20F);

        // the shared outline (#109): only while "Show area" is on (#166)
        state.box = BoxOutline.shown(tile.showArea()) ? BoxOutline.local(FieldLogic.box(tile.radius(), tile.offset())) : null;
        state.look = look;
        state.arcs = null;
        long[] targets = tile.targets();
        boolean near = RenderLod.within(dx * dx + dy * dy + dz * dz, RenderLod.ANIMATED);
        if (near && tile.showArcs() && !tile.blocked() && targets.length > 0) {
            int[] pick = PICKED.computeIfAbsent(targets, t -> pick(t, pos));
            int segs = 4;
            state.arcs = new float[pick.length * segs * 6];
            state.arcAlpha = new int[pick.length];
            float sx = 0.5F, sy = (float) FieldCrystalModel.CRYSTAL_Y, sz = 0.5F;
            for (int k = 0; k < pick.length; k++) {
                int t = pick[k]; // the target's own index: same jitter and pulse as before for 32 or fewer
                BlockPos p = BlockPos.of(targets[t]);
                float ex = p.getX() - pos.getX() + 0.5F, ey = p.getY() - pos.getY() + 0.5F, ez = p.getZ() - pos.getZ() + 0.5F;
                // New jitter four times a second; cheap flicker without per-frame noise.
                Random r = JITTER;
                r.setSeed(targets[t] * 31 + (long) (time / 5));
                float px = sx, py = sy, pz = sz;
                for (int s = 1; s <= segs; s++) {
                    float f = s / (float) segs, j = s == segs ? 0 : 0.18F;
                    float nx = sx + (ex - sx) * f + (r.nextFloat() - 0.5F) * j, ny = sy + (ey - sy) * f + (r.nextFloat() - 0.5F) * j,
                            nz = sz + (ez - sz) * f + (r.nextFloat() - 0.5F) * j;
                    int o = (k * segs + s - 1) * 6;
                    state.arcs[o] = px; state.arcs[o + 1] = py; state.arcs[o + 2] = pz;
                    state.arcs[o + 3] = nx; state.arcs[o + 4] = ny; state.arcs[o + 5] = nz;
                    px = nx; py = ny; pz = nz;
                }
                state.arcAlpha[k] = (int) (150 + 100 * Math.abs(Math.sin(time * 0.3 + t)));
            }
        }
    }

    /** R3: the {@value #ARC_LIMIT} targets nearest the crystal (all of them when there are no more), in their own order. */
    private static int[] pick(long[] targets, BlockPos pos) {
        double[] d = new double[targets.length];
        for (int i = 0; i < targets.length; i++) d[i] = BlockPos.of(targets[i]).distSqr(pos);
        return RenderLod.nearest(d, ARC_LIMIT);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        CachedGeo.submit(poseStack, collector, state.crystal, state.crystalMat);
        CachedGeo.submit(poseStack, collector, state.ring, state.ringMat);
        StatusGlowRenderer.submit(poseStack, collector, camera, 0.5F, (float) FieldCrystalModel.CRYSTAL_Y, 0.5F, 0.14F, 0.1F, state.glow);
        if (state.box != null) BoxOutline.submit(poseStack, collector, state.box, state.look);
        float[] arcs = state.arcs;
        if (arcs != null) {
            int[] alpha = state.arcAlpha;
            int perTarget = arcs.length / alpha.length;
            int arcRgb = arcRgb(state.look);
            collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, vc) -> {
                for (int o = 0; o < arcs.length; o += 6) {
                    int colour = alpha[o / perTarget] << 24 | arcRgb;
                    line(vc, pose, arcs[o], arcs[o + 1], arcs[o + 2], arcs[o + 3], arcs[o + 4], arcs[o + 5], colour, 1.5F);
                }
            });
        }
    }

    private static void line(VertexConsumer vc, PoseStack.Pose pose, float x1, float y1, float z1, float x2, float y2, float z2, int argb, float width) {
        dev.restjack.draconicascension.client.LineGeo.line(vc, pose, x1, y1, z1, x2, y2, z2, argb, width);
    }

    @Override
    public AABB getRenderBoundingBox(FieldCrystalTile tile) {
        BlockPos p = tile.getBlockPos();
        AABB own = new AABB(p).inflate(0.5);
        if (!BoxOutline.shown(tile.showArea()) && !tile.showArcs()) return own;
        return own.minmax(BoxOutline.world(p, FieldLogic.box(tile.radius(), tile.offset())));
    }
}
