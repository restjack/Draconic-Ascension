package dev.restjack.draconicascension.ward.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import com.brandon3055.brandonscore.api.TimeKeeper;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.client.CachedGeo;
import dev.restjack.draconicascension.client.StatusGlow;
import dev.restjack.draconicascension.client.StatusGlowRenderer;
import dev.restjack.draconicascension.ward.WardCrystalTile;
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

/**
 * Rose crystal + gyroscope rings (shared model) and the lattice dome. Crystal, rings and dome are built once and turned
 * through the pose each frame (job 21 R1). The crystal stays Rose; the core glow shows the state (#97, {@link StatusGlow}).
 */
public class WardRenderer implements BlockEntityRenderer<WardCrystalTile, WardRenderer.State> {
    private final WardModel model = new WardModel(false);

    public WardRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        ExtractedModel ring1, ring2;
        dev.restjack.draconicascension.client.CrystalLook crystal;
        Matrix4f crystalMat, ring1Mat, ring2Mat, domeMat;
        float[] dome;
        int domeColour, glow;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(WardCrystalTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        BlockPos pos = tile.getBlockPos();
        float time = ScreenClock.ticks(TimeKeeper.getClientTick()) + ScreenClock.partialTick(partialTicks);
        var player = Minecraft.getInstance().player;
        double dx = player == null ? 0 : player.getX() - (pos.getX() + 0.5), dy = player == null ? 0 : player.getY() - (pos.getY() + 0.5),
                dz = player == null ? 0 : player.getZ() - (pos.getZ() + 0.5);
        float far = dev.restjack.draconicascension.client.CrystalCache.far(dx * dx + dy * dy + dz * dz);
        state.crystal = model.crystal(far);
        float[] rose = WardModel.ROSE;
        state.glow = StatusGlow.argb(StatusGlow.ward(tile.state()), StatusGlow.pack(rose[0] * 1.4F, rose[1] * 1.4F, rose[2] * 1.4F), time / 20F);
        state.crystalMat = WardModel.crystalPose(time);
        state.ring1 = model.ring1();
        state.ring1Mat = WardModel.ring1Mat(time);
        state.ring2 = model.ring2();
        state.ring2Mat = WardModel.ring2Mat(time);
        state.domeColour = WardModel.domeColour(tile.state(), time / 20F);
        state.dome = state.domeColour == 0 ? null : WardModel.dome();
        state.domeMat = WardModel.domePose(time);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        CachedGeo.submit(poseStack, collector, state.crystal, state.crystalMat);
        CachedGeo.submit(poseStack, collector, state.ring1, state.ring1Mat);
        CachedGeo.submit(poseStack, collector, state.ring2, state.ring2Mat);
        StatusGlowRenderer.submit(poseStack, collector, camera, 0.5F, (float) WardModel.CRYSTAL_Y, 0.5F, 0.14F, 0.1F, state.glow);
        float[] d = state.dome;
        if (d == null) return;
        int colour = state.domeColour;
        poseStack.pushPose();
        poseStack.mulPose(state.domeMat);
        collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, vc) -> {
            for (int o = 0; o < d.length; o += 6) line(vc, pose, d[o], d[o + 1], d[o + 2], d[o + 3], d[o + 4], d[o + 5], colour);
        });
        poseStack.popPose();
    }

    private static void line(VertexConsumer vc, PoseStack.Pose pose, float x1, float y1, float z1, float x2, float y2, float z2, int argb) {
        float nx = x2 - x1, ny = y2 - y1, nz = z2 - z1, len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-5F) return;
        nx /= len;
        ny /= len;
        nz /= len;
        vc.addVertex(pose, x1, y1, z1).setColor(argb).setNormal(pose, nx, ny, nz).setLineWidth(1.5F);
        vc.addVertex(pose, x2, y2, z2).setColor(argb).setNormal(pose, nx, ny, nz).setLineWidth(1.5F);
    }

    @Override
    public AABB getRenderBoundingBox(WardCrystalTile tile) {
        return new AABB(tile.getBlockPos()).inflate(0.5);
    }
}
